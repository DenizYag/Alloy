package de.studienplaner.service;

import de.studienplaner.model.Notiz;
import de.studienplaner.model.ToDo;
import de.studienplaner.repository.NotizRepository;
import de.studienplaner.repository.ToDoRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bereich Produktivität (Block G): To-dos und Notizen eines Profils. Ein To-do hat Text, Haken, optional Fälligkeit und Modul; fällige und
 * überfällige stehen in der Heute-Box. Eine Notiz hat Titel, Text und optional ein Modul; die Suche sucht in Titel und Text.
 */
@Service
@Transactional
public class ProduktivService {

    public static final int TEXT_MAX = 500;
    public static final int TITEL_MAX = 200;

    public record ToDoZeile(Long id, String text, boolean erledigt, LocalDate faellig, Long modulId, boolean ueberfaellig, boolean heuteFaellig) { }

    public record NotizZeile(Long id, String titel, String text, Long modulId, LocalDateTime geaendert) { }

    /** Der Überblick neben der To-do-Liste. */
    public record ToDoZahlen(int offen, int ueberfaellig, int heute, int erledigt) {
        public static ToDoZahlen aus(List<ToDoZeile> todos) {
            int offen = (int) todos.stream().filter(t -> !t.erledigt()).count();
            return new ToDoZahlen(offen, (int) todos.stream().filter(t -> !t.erledigt() && t.ueberfaellig()).count(),
                    (int) todos.stream().filter(t -> !t.erledigt() && t.heuteFaellig()).count(), todos.size() - offen);
        }
    }

    /** Filter der To-do-Liste: 0 = alle, 1 = offen, 2 = erledigt; Modul null = alle Module. */
    public static List<ToDoZeile> gefiltert(List<ToDoZeile> todos, int filter, Long modulId) {
        return todos.stream().filter(t -> filter == 0 || (filter == 2) == t.erledigt())
                .filter(t -> modulId == null || modulId.equals(t.modulId())).toList();
    }

    private final ToDoRepository todos;
    private final NotizRepository notizen;
    private final Clock uhr;

    public ProduktivService(ToDoRepository todos, NotizRepository notizen, ObjectProvider<Clock> uhr) {
        this.todos = todos;
        this.notizen = notizen;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS)
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    // ---------- To-dos

    /** Offene zuerst (nach Fälligkeit, ohne Fälligkeit danach), erledigte am Ende. */
    @Transactional(readOnly = true)
    public List<ToDoZeile> todos(Long profilId) {
        LocalDate heute = heute();
        return todos.findByStudiengangId(profilId).stream().map(t -> zeile(t, heute)).sorted(ORDNUNG).toList();
    }

    static final Comparator<ToDoZeile> ORDNUNG = Comparator.comparing(ToDoZeile::erledigt)
            .thenComparing(ToDoZeile::faellig, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(ToDoZeile::id, Comparator.nullsLast(Comparator.naturalOrder()));

    /** Die Heute-Box: offene To-dos, die heute oder früher fällig sind. */
    @Transactional(readOnly = true)
    public List<ToDoZeile> faellige(Long profilId) {
        return todos(profilId).stream().filter(t -> !t.erledigt() && (t.heuteFaellig() || t.ueberfaellig())).toList();
    }

    private static ToDoZeile zeile(ToDo t, LocalDate heute) {
        LocalDate f = t.getFaellig();
        return new ToDoZeile(t.getId(), t.getText(), t.isErledigt(), f, t.getModulId(), f != null && f.isBefore(heute) && !t.isErledigt(),
                f != null && f.equals(heute));
    }

    /** Legt an (id null) oder ändert. @throws IllegalArgumentException ohne Text oder bei zu langem Text */
    public Long todoSpeichern(Long profilId, Long id, String text, LocalDate faellig, Long modulId) {
        String t = text == null ? "" : text.strip();
        if (t.isEmpty()) {
            throw new IllegalArgumentException(ProduktivText.TODO_TEXT_FEHLT);
        }
        if (t.length() > TEXT_MAX) {
            throw new IllegalArgumentException(ProduktivText.zuLang(TEXT_MAX));
        }
        ToDo todo = id == null ? new ToDo(profilId) : todos.findById(id).orElseThrow(() -> new IllegalArgumentException(ProduktivText.NICHT_GEFUNDEN));
        todo.setText(t);
        todo.setFaellig(faellig);
        todo.setModulId(modulId);
        todo.setGeaendert(java.time.LocalDateTime.now(uhr));
        return todos.save(todo).getId();
    }

    public void todoErledigt(Long id, boolean erledigt) {
        ToDo t = todos.findById(id).orElseThrow(() -> new IllegalArgumentException(ProduktivText.NICHT_GEFUNDEN));
        t.setErledigt(erledigt);
        t.setGeaendert(java.time.LocalDateTime.now(uhr));
    }

    /**
     * Die Module mit To-dos, das mit dem zuletzt angelegten oder geänderten To-do zuerst (ohne Zeitstempel zählt die Reihenfolge des Anlegens),
     * für den Modul-Filter.
     */
    @Transactional(readOnly = true)
    public List<Long> moduleNachLetzterAenderung(Long profilId) {
        List<ToDo> liste = new java.util.ArrayList<>(todos.findByStudiengangId(profilId).stream().filter(t -> t.getModulId() != null).toList());
        liste.sort(Comparator.comparing(ToDo::getGeaendert, Comparator.nullsFirst(Comparator.naturalOrder())).thenComparing(ToDo::getId).reversed());
        return liste.stream().map(ToDo::getModulId).distinct().toList();
    }

    /** Offene To-dos je Modul (Module ohne offene fehlen). */
    public static Map<Long, Integer> offeneJeModul(List<ToDoZeile> todos) {
        Map<Long, Integer> zahl = new java.util.HashMap<>();
        todos.stream().filter(t -> !t.erledigt() && t.modulId() != null).forEach(t -> zahl.merge(t.modulId(), 1, Integer::sum));
        return zahl;
    }

    public void todoLoeschen(Long id) {
        todos.deleteById(id);
    }

    // ---------- Notizen

    /** Notizen, die zur Suche passen (Titel oder Text, Groß- und Kleinschreibung egal), zuletzt geänderte zuerst. */
    @Transactional(readOnly = true)
    public List<NotizZeile> notizen(Long profilId, String suche) {
        return notizen(profilId, suche, null);
    }

    /** Wie oben; mit {@code modulId} nur die Notizen dieses Moduls (null = alle). */
    @Transactional(readOnly = true)
    public List<NotizZeile> notizen(Long profilId, String suche, Long modulId) {
        return notizen.findByStudiengangId(profilId).stream().filter(n -> modulId == null || modulId.equals(n.getModulId()))
                .filter(n -> passt(n.getTitel(), n.getText(), suche))
                .map(n -> new NotizZeile(n.getId(), n.getTitel(), n.getText(), n.getModulId(), n.getGeaendert()))
                .sorted(Comparator.comparing(NotizZeile::geaendert, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }

    /** Passt eine Notiz zur Suche? Leere Suche passt immer; mehrere Wörter müssen alle vorkommen. */
    public static boolean passt(String titel, String text, String suche) {
        if (suche == null || suche.isBlank()) {
            return true;
        }
        String inhalt = ((titel == null ? "" : titel) + " " + (text == null ? "" : text)).toLowerCase(Locale.GERMAN);
        for (String wort : suche.toLowerCase(Locale.GERMAN).strip().split("\\s+")) {
            if (!inhalt.contains(wort)) {
                return false;
            }
        }
        return true;
    }

    public Long notizSpeichern(Long profilId, Long id, String titel, String text, Long modulId) {
        String t = titel == null ? "" : titel.strip();
        if (t.isEmpty()) {
            throw new IllegalArgumentException(ProduktivText.NOTIZ_TITEL_FEHLT);
        }
        if (t.length() > TITEL_MAX) {
            throw new IllegalArgumentException(ProduktivText.zuLang(TITEL_MAX));
        }
        Notiz notiz = id == null ? new Notiz(profilId) : notizen.findById(id).orElseThrow(() -> new IllegalArgumentException(ProduktivText.NICHT_GEFUNDEN));
        notiz.setTitel(t);
        notiz.setText(text == null ? "" : text);
        notiz.setModulId(modulId);
        notiz.setGeaendert(LocalDateTime.now(uhr));
        return notizen.save(notiz).getId();
    }

    /** Zahl der Notizen dieses Moduls (für „Notizen (n) ›“ im Modul-Panel). */
    @Transactional(readOnly = true)
    public int notizAnzahl(Long profilId, Long modulId) {
        return notizen(profilId, "", modulId).size();
    }

    public void notizLoeschen(Long id) {
        notizen.deleteById(id);
    }

    /** Für Tests und Anzeigen: Modulnamen bleiben Sache der Aufrufer (ModulService.anzeigeNamen). */
    public static String modulText(Long modulId, Map<Long, String> namen) {
        return modulId == null ? "–" : namen.getOrDefault(modulId, "–");
    }
}
