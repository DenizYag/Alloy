package de.studienplaner.service;

import de.studienplaner.model.Gewohnheit;
import de.studienplaner.model.GewohnheitHaken;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Reflexion;
import de.studienplaner.model.Ziel;
import de.studienplaner.model.ZielArt;
import de.studienplaner.model.ZielSchritt;
import de.studienplaner.repository.GewohnheitHakenRepository;
import de.studienplaner.repository.GewohnheitRepository;
import de.studienplaner.repository.ReflexionRepository;
import de.studienplaner.repository.ZielRepository;
import de.studienplaner.repository.ZielSchrittRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Runde 15: Bereich Ziele und Gewohnheiten. Die Regeln (fällig, Serie, Heatmap, Fortschritt, Verlauf) stehen in {@link ZieleRechnung}; hier
 * nur Laden, Prüfen und Speichern. Die Tagesreflexion ist gesundheitsnah: nur lokal, nie in Logs oder Meldungen mit Werten.
 */
@Service
@Transactional
public class ZieleService {

    public static final int NAME_MAX = 100;
    public static final int TITEL_MAX = 200;
    public static final int TEXT_MAX = 500;

    /** Eine Gewohnheit, wie die Liste sie zeigt. */
    public record GewohnheitZeile(Long id, String name, Set<DayOfWeek> tage, boolean heuteFaellig, boolean heuteErledigt, int serie, int rekord,
                                  Integer proWoche, int wocheErledigt) {
        /** Serie und Rekord zählen bei „X-mal pro Woche“ Wochen, sonst Tage. */
        public boolean inWochen() {
            return proWoche != null;
        }
    }

    /** Der Stand von heute über alle Gewohnheiten. */
    public record HeuteStand(int erledigt, int faellig) {
        public static HeuteStand aus(List<GewohnheitZeile> zeilen) {
            return new HeuteStand((int) zeilen.stream().filter(GewohnheitZeile::heuteErledigt).count(),
                    (int) zeilen.stream().filter(GewohnheitZeile::heuteFaellig).count());
        }
    }

    /** Ein Teilschritt eines Ziels. */
    public record SchrittZeile(Long id, String text, boolean erledigt) { }

    /** Ein Ziel mit Fortschritt; {@code erreicht} = 100 % (von Hand, Modul bestanden oder alle Teilschritte erledigt). */
    public record ZielZeile(Long id, String titel, LocalDate zieldatum, Long modulId, Long sparplanId, boolean handErreicht, boolean modulBestanden,
                            int prozent, List<SchrittZeile> schritte, ZielArt art, int ist, int soll, int manuell, String rechnung) {
        public boolean erreicht() {
            return prozent >= 100;
        }

        public int erledigteSchritte() {
            return (int) schritte.stream().filter(SchrittZeile::erledigt).count();
        }
    }

    /** Ein Eintrag der Tagesreflexion. */
    public record ReflexionZeile(Long id, LocalDate tag, int stimmung, String gut, String schwach, String morgen) { }

    private final GewohnheitRepository gewohnheiten;
    private final GewohnheitHakenRepository haken;
    private final ZielRepository ziele;
    private final ZielSchrittRepository schritte;
    private final ReflexionRepository reflexionen;
    private final Clock uhr;
    private final ObjectProvider<LebenService> leben;
    private final ObjectProvider<LernplanService> lernplaene;

    public ZieleService(GewohnheitRepository gewohnheiten, GewohnheitHakenRepository haken, ZielRepository ziele,
                        ZielSchrittRepository schritte, ReflexionRepository reflexionen, ObjectProvider<Clock> uhr, ObjectProvider<LebenService> leben,
                        ObjectProvider<LernplanService> lernplaene) {
        this.leben = leben;
        this.lernplaene = lernplaene;
        this.gewohnheiten = gewohnheiten;
        this.haken = haken;
        this.ziele = ziele;
        this.schritte = schritte;
        this.reflexionen = reflexionen;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS)
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    // ---------- Gewohnheiten

    @Transactional(readOnly = true)
    public List<GewohnheitZeile> gewohnheiten(Long profilId) {
        LocalDate heute = heute();
        Map<Long, Set<LocalDate>> hakenJe = hakenJeGewohnheit(profilId);
        return gewohnheiten.findByStudiengangIdOrderByIdAsc(profilId).stream().map(g -> {
            Set<LocalDate> h = hakenJe.getOrDefault(g.getId(), Set.of());
            ZieleRechnung.Plan plan = plan(g, h);
            return new GewohnheitZeile(g.getId(), g.getName(), ZieleRechnung.tage(g.getWochentage()), plan.faellig(heute), h.contains(heute),
                    plan.serie(heute), plan.rekord(), g.getProWoche(), ZieleRechnung.hakenDieseWoche(h, heute));
        }).toList();
    }

    /** Legt einen Habit mit festen Wochentagen an (id null) oder ändert ihn; gibt die Nummer zurück. */
    public Long gewohnheitSpeichern(Long profilId, Long id, String name, Collection<DayOfWeek> tage) {
        return gewohnheitSpeichern(profilId, id, name, tage, null);
    }

    /**
     * Wie oben; mit {@code proWoche} (1 bis 7) gilt „X-mal pro Woche“ an beliebigen Tagen und {@code tage} bleibt unbeachtet. Täglich = alle
     * sieben Wochentage.
     */
    public Long gewohnheitSpeichern(Long profilId, Long id, String name, Collection<DayOfWeek> tage, Integer proWoche) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty()) {
            throw new IllegalArgumentException(ZieleText.NAME_FEHLT);
        }
        if (n.length() > NAME_MAX) {
            throw new IllegalArgumentException(ZieleText.zuLang(NAME_MAX));
        }
        if (proWoche != null && (proWoche < 1 || proWoche > 7)) {
            throw new IllegalArgumentException(ZieleText.PRO_WOCHE_UNGUELTIG);
        }
        if (proWoche == null && (tage == null || tage.isEmpty())) {
            throw new IllegalArgumentException(ZieleText.TAGE_FEHLEN);
        }
        Gewohnheit g = id == null ? new Gewohnheit(profilId) : gewohnheiten.findById(id).orElseThrow(() -> new IllegalArgumentException(ZieleText.NICHT_GEFUNDEN));
        if (id == null) {
            g.setAngelegt(heute());
        }
        g.setName(n);
        g.setProWoche(proWoche);
        g.setWochentage(proWoche == null ? ZieleRechnung.wochentage(tage) : ZieleRechnung.TAEGLICH);
        return gewohnheiten.save(g).getId();
    }

    /** Löscht die Gewohnheit mit allen Haken. */
    public void gewohnheitLoeschen(Long id) {
        haken.deleteByGewohnheitId(id);
        gewohnheiten.deleteById(id);
    }

    /** Hakt die Gewohnheit an diesem Tag ab oder nimmt den Haken weg; Tage nach heute gehen nicht. */
    public void abhaken(Long gewohnheitId, LocalDate tag, boolean erledigt) {
        if (tag == null || tag.isAfter(heute())) {
            throw new IllegalArgumentException(ZieleText.ZUKUNFT);
        }
        Gewohnheit g = gewohnheiten.findById(gewohnheitId).orElseThrow(() -> new IllegalArgumentException(ZieleText.NICHT_GEFUNDEN));
        Optional<GewohnheitHaken> da = haken.findByGewohnheitIdAndTag(gewohnheitId, tag);
        if (erledigt && da.isEmpty()) {
            haken.save(new GewohnheitHaken(g.getStudiengangId(), gewohnheitId, tag));
        } else if (!erledigt) {
            da.ifPresent(haken::delete);
        }
    }

    /** Ein Habit an einem bestimmten Tag: fällig und erledigt. */
    public record TagesZeile(Long id, String name, boolean faellig, boolean erledigt) { }

    /** Alle Habits des Profils an diesem Tag (zum Nachtragen); {@link #abhaken} setzt oder entfernt den Haken, Serie und Rekord rechnen danach neu. */
    @Transactional(readOnly = true)
    public List<TagesZeile> gewohnheitenAm(Long profilId, LocalDate tag) {
        Map<Long, Set<LocalDate>> hakenJe = hakenJeGewohnheit(profilId);
        return gewohnheiten.findByStudiengangIdOrderByIdAsc(profilId).stream().map(g -> {
            Set<LocalDate> h = hakenJe.getOrDefault(g.getId(), Set.of());
            return new TagesZeile(g.getId(), g.getName(), plan(g, h).faellig(tag), h.contains(tag));
        }).toList();
    }

    /** Die Heatmap der letzten {@value ZieleRechnung#WOCHEN} Wochen über alle Gewohnheiten. */
    @Transactional(readOnly = true)
    public List<List<ZieleRechnung.Feld>> heatmap(Long profilId) {
        return ZieleRechnung.heatmap(plaene(profilId), heute());
    }

    // ---------- Ziele

    /** Alle Ziele: offene zuerst nach Zieldatum (ohne Datum zuletzt), dann die erreichten. {@code module} liefert, welche Module bestanden sind. */
    @Transactional(readOnly = true)
    public List<ZielZeile> ziele(Long profilId, Collection<ModulZeile> module) {
        Set<Long> bestanden = new HashSet<>();
        Map<Long, String> modulNamen = new HashMap<>();
        module.forEach(m -> {
            modulNamen.put(m.id(), m.name());
            if (m.status() == ModulStatus.BESTANDEN) {
                bestanden.add(m.id());
            }
        });
        Map<Long, List<SchrittZeile>> schrittJe = new HashMap<>();
        schritte.findByStudiengangId(profilId).stream().sorted(Comparator.comparingInt(ZielSchritt::getPosition).thenComparing(ZielSchritt::getId))
                .forEach(s -> schrittJe.computeIfAbsent(s.getZielId(), k -> new ArrayList<>()).add(new SchrittZeile(s.getId(), s.getText(), s.isErledigt())));
        List<Ziel> alle = ziele.findByStudiengangId(profilId);
        Map<String, int[]> lern = alle.stream().anyMatch(z -> art(z) == ZielArt.MODUL) ? lerneinheiten(profilId) : Map.of();
        return alle.stream().map(z -> {
            List<SchrittZeile> liste = schrittJe.getOrDefault(z.getId(), List.of());
            ZielArt art = art(z);
            boolean modulOk = art == ZielArt.MODUL && z.getModulId() != null && bestanden.contains(z.getModulId());
            String modulName = z.getModulId() == null ? null : modulNamen.get(z.getModulId());
            int[] einheiten = art == ZielArt.MODUL && modulName != null ? lern.get(modulName) : null;
            ZieleRechnung.Stand stand = new ZieleRechnung.Stand((int) liste.stream().filter(SchrittZeile::erledigt).count(), liste.size(),
                    z.getIstWert() == null ? 0 : z.getIstWert(), z.getSollWert() == null ? 0 : z.getSollWert(),
                    z.getManuellProzent() == null ? 0 : z.getManuellProzent(), modulOk, einheiten == null ? null : einheiten[0],
                    einheiten == null ? null : einheiten[1], art == ZielArt.SPARZIEL ? sparAnteil(profilId, z.getSparplanId()) : null);
            int prozent = ZieleRechnung.prozent(art, z.isErreicht(), stand);
            return new ZielZeile(z.getId(), z.getTitel(), z.getZieldatum(), z.getModulId(), z.getSparplanId(), z.isErreicht(), modulOk, prozent, liste,
                    art, stand.ist(), stand.soll(), stand.manuell(), ZieleText.rechnung(art, z.isErreicht(), stand, modulName));
        }).sorted(Comparator.comparing(ZielZeile::erreicht)
                .thenComparing(ZielZeile::zieldatum, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(ZielZeile::id)).toList();
    }

    /** Alte Zeilen ohne Art: Modul, Sparziel oder Teilschritte je nach Verknüpfung. */
    private static ZielArt art(Ziel z) {
        return z.getArt() != null ? z.getArt() : z.getModulId() != null ? ZielArt.MODUL : z.getSparplanId() != null ? ZielArt.SPARZIEL : ZielArt.TEILSCHRITTE;
    }

    /** Modulname → {erledigte, geplante Lerneinheiten} im aktiven Lernplan (zu je 2 Stunden); ohne aktiven Plan leer. */
    private Map<String, int[]> lerneinheiten(Long profilId) {
        LernplanService l = lernplaene.getIfAvailable();
        Map<String, int[]> je = new HashMap<>();
        if (l != null) {
            l.plaene(profilId).stream().filter(LernplanPlan::aktiv).flatMap(p -> p.module().stream()).forEach(m -> je.putIfAbsent(m.modul(),
                    new int[]{einheiten(m.erledigtMin()), m.geplantMin() <= 0 ? 0 : Math.max(1, einheiten(m.geplantMin()))}));
        }
        return je;
    }

    private static int einheiten(int minuten) {
        return (int) Math.round(minuten / (double) Lernstufe.REFERENZ_MINUTEN);
    }

    /** Anteil (0 bis 1) des Sparziels; null ohne Verknüpfung oder wenn das Sparziel keinen Stand hat (Zielbetrag/Datum fehlen). */
    private Double sparAnteil(Long profilId, Long planId) {
        LebenService l = planId == null ? null : leben.getIfAvailable();
        return l == null ? null : l.sparziel(profilId, planId).map(s -> s.geschafft() ? 1.0 : s.anteil()).orElse(null);
    }

    /** Die Sparpläne des Profils zur Auswahl im Ziel-Formular. */
    @Transactional(readOnly = true)
    public List<LebenService.PlanZeile> sparplaene(Long profilId) {
        LebenService l = leben.getIfAvailable();
        return l == null ? List.of() : l.plaene(profilId, LebenService.SPARPLAN);
    }

    public Long zielSpeichern(Long profilId, Long id, String titel, LocalDate zieldatum, Long modulId, boolean erreicht) {
        return zielSpeichern(profilId, id, titel, zieldatum, modulId, null, erreicht);
    }

    /** Legt ein Ziel an (id null) oder ändert es; gibt die Nummer zurück. Teilschritte bleiben unberührt. Modul und Sparziel nie beide. */
    public Long zielSpeichern(Long profilId, Long id, String titel, LocalDate zieldatum, Long modulId, Long sparplanId, boolean erreicht) {
        return zielSpeichern(profilId, id, titel, zieldatum, null, modulId, sparplanId, null, null, null, erreicht);
    }

    /**
     * Wie oben, mit der Art des Ziels (null = aus der Verknüpfung: Modul, Sparziel, sonst Teilschritte). Zähler: {@code ist} von {@code soll}
     * (soll über 0); Manuell: {@code manuell} 0 bis 100; Modul und Sparziel brauchen ihre Verknüpfung. Nicht zur Art passende Werte werden
     * nicht gespeichert.
     */
    public Long zielSpeichern(Long profilId, Long id, String titel, LocalDate zieldatum, ZielArt art, Long modulId, Long sparplanId, Integer ist,
                              Integer soll, Integer manuell, boolean erreicht) {
        if (modulId != null && sparplanId != null) {
            throw new IllegalArgumentException(ZieleText.NUR_EINES);
        }
        ZielArt a = art != null ? art : modulId != null ? ZielArt.MODUL : sparplanId != null ? ZielArt.SPARZIEL : ZielArt.TEILSCHRITTE;
        if (a == ZielArt.MODUL && modulId == null) {
            throw new IllegalArgumentException(ZieleText.MODUL_FEHLT);
        }
        if (a == ZielArt.SPARZIEL && sparplanId == null) {
            throw new IllegalArgumentException(ZieleText.SPARZIEL_FEHLT);
        }
        if (a == ZielArt.ZAEHLER && (soll == null || soll <= 0)) {
            throw new IllegalArgumentException(ZieleText.ZAEHLER_FEHLT);
        }
        String t = titel == null ? "" : titel.strip();
        if (t.isEmpty()) {
            throw new IllegalArgumentException(ZieleText.TITEL_FEHLT);
        }
        if (t.length() > TITEL_MAX) {
            throw new IllegalArgumentException(ZieleText.zuLang(TITEL_MAX));
        }
        if (zieldatum == null) {
            throw new IllegalArgumentException(ZieleText.DATUM_FEHLT);
        }
        Ziel z = id == null ? new Ziel(profilId) : ziele.findById(id).orElseThrow(() -> new IllegalArgumentException(ZieleText.NICHT_GEFUNDEN));
        z.setTitel(t);
        z.setZieldatum(zieldatum);
        z.setArt(a);
        z.setModulId(a == ZielArt.MODUL ? modulId : null);
        z.setSparplanId(a == ZielArt.SPARZIEL ? sparplanId : null);
        z.setIstWert(a == ZielArt.ZAEHLER ? Math.max(0, ist == null ? 0 : ist) : null);
        z.setSollWert(a == ZielArt.ZAEHLER ? soll : null);
        z.setManuellProzent(a == ZielArt.MANUELL ? Math.min(100, Math.max(0, manuell == null ? 0 : manuell)) : null);
        z.setErreicht(erreicht);
        return ziele.save(z).getId();
    }

    /** Zähler-Ziel: den Stand um 1 erhöhen (+1-Knopf). */
    public void zaehlerErhoehen(Long zielId) {
        Ziel z = ziele.findById(zielId).orElseThrow(() -> new IllegalArgumentException(ZieleText.NICHT_GEFUNDEN));
        if (art(z) == ZielArt.ZAEHLER) {
            z.setIstWert((z.getIstWert() == null ? 0 : z.getIstWert()) + 1);
            ziele.save(z);
        }
    }

    /** Löscht das Ziel mit allen Teilschritten. */
    public void zielLoeschen(Long id) {
        schritte.deleteByZielId(id);
        ziele.deleteById(id);
    }

    /** Hängt einen Teilschritt ans Ende des Ziels. */
    public Long schrittHinzufuegen(Long zielId, String text) {
        String t = text == null ? "" : text.strip();
        if (t.isEmpty()) {
            throw new IllegalArgumentException(ZieleText.SCHRITT_LEER);
        }
        if (t.length() > TITEL_MAX) {
            throw new IllegalArgumentException(ZieleText.zuLang(TITEL_MAX));
        }
        Ziel z = ziele.findById(zielId).orElseThrow(() -> new IllegalArgumentException(ZieleText.NICHT_GEFUNDEN));
        int naechste = schritte.findByStudiengangId(z.getStudiengangId()).stream().filter(s -> s.getZielId().equals(zielId))
                .mapToInt(ZielSchritt::getPosition).max().orElse(-1) + 1;
        return schritte.save(new ZielSchritt(z.getStudiengangId(), zielId, t, false, naechste)).getId();
    }

    public void schrittAbhaken(Long schrittId, boolean erledigt) {
        ZielSchritt s = schritte.findById(schrittId).orElseThrow(() -> new IllegalArgumentException(ZieleText.NICHT_GEFUNDEN));
        s.setErledigt(erledigt);
        schritte.save(s);
    }

    public void schrittEntfernen(Long schrittId) {
        schritte.deleteById(schrittId);
    }

    // ---------- Tagesreflexion (nur lokal; Texte nie in Logs oder Meldungen)

    /** Alle Einträge, der neueste Tag zuerst. */
    @Transactional(readOnly = true)
    public List<ReflexionZeile> reflexionen(Long profilId) {
        return reflexionen.findByStudiengangId(profilId).stream().sorted(Comparator.comparing(Reflexion::getTag).reversed())
                .map(r -> new ReflexionZeile(r.getId(), r.getTag(), r.getStimmung() == null ? 3 : r.getStimmung(),
                        r.getGut() == null ? "" : r.getGut(), r.getSchwach() == null ? "" : r.getSchwach(), r.getMorgen() == null ? "" : r.getMorgen())).toList();
    }

    /** Wie unten, ohne „objektiv schwach“. */
    public Long reflexionSpeichern(Long profilId, Long id, LocalDate tag, Integer stimmung, String gut, String morgen) {
        return reflexionSpeichern(profilId, id, tag, stimmung, gut, null, morgen);
    }

    /**
     * Legt den Eintrag eines Tages an (id null) oder ändert ihn; höchstens ein Eintrag je Tag, nicht nach heute. {@code stimmung} ist die
     * Leistung des Tages (1 bis 5; die Spalte hieß früher Stimmung).
     */
    public Long reflexionSpeichern(Long profilId, Long id, LocalDate tag, Integer stimmung, String gut, String schwach, String morgen) {
        if (tag == null) {
            throw new IllegalArgumentException(ZieleText.TAG_FEHLT);
        }
        if (stimmung == null || stimmung < 1 || stimmung > 5) {
            throw new IllegalArgumentException(ZieleText.STIMMUNG_FEHLT);
        }
        if (tag.isAfter(heute())) {
            throw new IllegalArgumentException(ZieleText.REFLEXION_ZUKUNFT);
        }
        String g = gut == null ? "" : gut.strip();
        String m = morgen == null ? "" : morgen.strip();
        String s = schwach == null ? "" : schwach.strip();
        if (g.length() > TEXT_MAX || m.length() > TEXT_MAX || s.length() > TEXT_MAX) {
            throw new IllegalArgumentException(ZieleText.zuLang(TEXT_MAX));
        }
        reflexionen.findByStudiengangIdAndTag(profilId, tag).filter(r -> !r.getId().equals(id)).ifPresent(r -> {
            throw new IllegalArgumentException(ZieleText.DOPPELT);
        });
        Reflexion r = id == null ? new Reflexion(profilId) : reflexionen.findById(id).orElseThrow(() -> new IllegalArgumentException(ZieleText.NICHT_GEFUNDEN));
        r.setTag(tag);
        r.setStimmung(stimmung);
        r.setGut(g);
        r.setSchwach(s);
        r.setMorgen(m);
        return reflexionen.save(r).getId();
    }

    public void reflexionLoeschen(Long id) {
        reflexionen.deleteById(id);
    }

    /** Die Stimmung der letzten {@value ZieleRechnung#STIMMUNG_TAGE} Tage, ältester zuerst; Tage ohne Eintrag mit Stimmung null. */
    @Transactional(readOnly = true)
    public List<ZieleRechnung.Punkt> stimmungsverlauf(Long profilId) {
        Map<LocalDate, Integer> je = new HashMap<>();
        reflexionen.findByStudiengangId(profilId).forEach(r -> {
            if (r.getStimmung() != null) {
                je.put(r.getTag(), r.getStimmung());
            }
        });
        return ZieleRechnung.stimmungsverlauf(je, heute());
    }

    // ---------- Kennzahlen (für XP und Erfolge; die Anbindung folgt später)

    /** Tage bis heute mit mindestens einem Haken. */
    @Transactional(readOnly = true)
    public int tageMitHaken(Long profilId) {
        return ZieleRechnung.tageMitHaken(plaene(profilId), heute());
    }

    /** Die längste Serie (Rekord) über alle Gewohnheiten, 0 ohne Gewohnheit. */
    @Transactional(readOnly = true)
    public int laengsteSerie(Long profilId) {
        // Wochen-Serien zählen nicht mit: die Kennzahl (für Erfolge) gilt in Tagen
        return gewohnheiten(profilId).stream().filter(z -> !z.inWochen()).mapToInt(GewohnheitZeile::rekord).max().orElse(0);
    }

    /** Anzahl erreichter Ziele (100 %). */
    @Transactional(readOnly = true)
    public int erreichteZiele(Long profilId, Collection<ModulZeile> module) {
        return (int) ziele(profilId, module).stream().filter(ZielZeile::erreicht).count();
    }

    /** Anzahl der Tage mit Reflexionseintrag. */
    @Transactional(readOnly = true)
    public int reflexionTage(Long profilId) {
        return reflexionen.findByStudiengangId(profilId).size();
    }

    private List<ZieleRechnung.Plan> plaene(Long profilId) {
        Map<Long, Set<LocalDate>> hakenJe = hakenJeGewohnheit(profilId);
        return gewohnheiten.findByStudiengangIdOrderByIdAsc(profilId).stream()
                .map(g -> plan(g, hakenJe.getOrDefault(g.getId(), Set.of()))).toList();
    }

    private static ZieleRechnung.Plan plan(Gewohnheit g, Set<LocalDate> h) {
        return new ZieleRechnung.Plan(g.getWochentage(), g.getProWoche(), g.getAngelegt(), h);
    }

    private Map<Long, Set<LocalDate>> hakenJeGewohnheit(Long profilId) {
        Map<Long, Set<LocalDate>> je = new HashMap<>();
        haken.findByStudiengangId(profilId).forEach(h -> je.computeIfAbsent(h.getGewohnheitId(), k -> new HashSet<>()).add(h.getTag()));
        return je;
    }
}
