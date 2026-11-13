package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Materialplan;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.MaterialplanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Der Materialplan eines Moduls: speichern (berechnet alle Termine, legt Folien, Skript, Übungsblätter, eigene Zeilen und die Lerneinheiten dazu
 * im Kalender an, alles in einer Transaktion), laden, löschen und der Fortschritt "x von n" je Zeile. Die Rechnung steht in {@link Materialtermine},
 * die Platzsuche der Lerneinheiten in {@link Verteilerregeln}. Ein erneutes Speichern ersetzt nur Nicht-Abgehaktes; Abgehaktes bleibt stehen.
 * Folien, Skript und eigene Zeilen sind im Kalender Einträge der Art Folien (der Titel nennt die Zeile), Übungsblätter Einträge der Art Übungsblatt.
 */
@Service
@Transactional
public class MaterialplanService {

    private static final DayOfWeek STANDARD_TAG = DayOfWeek.MONDAY;
    private static final LocalTime STANDARD_ZEIT = LocalTime.of(10, 0);

    private final MaterialplanRepository repository;
    private final KalendereintragRepository kalenderRepository;
    private final KalenderService kalenderService;
    private final LernplanService lernplanService;

    public MaterialplanService(MaterialplanRepository repository, KalendereintragRepository kalenderRepository, KalenderService kalenderService,
                               LernplanService lernplanService) {
        this.repository = repository;
        this.kalenderRepository = kalenderRepository;
        this.kalenderService = kalenderService;
        this.lernplanService = lernplanService;
    }

    /** Der Materialplan als Eingabe; leer, wenn das Modul keinen hat. Ältere Pläne: Wochentag und Uhrzeit gelten für Folien und Übungsblätter. */
    @Transactional(readOnly = true)
    public Optional<Materialtermine.Eingabe> laden(Long modulId) {
        return repository.findByModulId(modulId).map(this::eingabeVon);
    }

    /** Kurzstatus für Listen ("6 Folien, 5 Blätter"); "–", wenn das Modul keinen Plan hat. */
    @Transactional(readOnly = true)
    public String kurzstatus(Long modulId) {
        return repository.findByModulId(modulId).map(p -> MaterialplanText.kurzstatus(Materialtermine.mitGesamtzahl(eingabeVon(p)))).orElse(MaterialplanText.KEIN_MATERIAL);
    }

    /** Die Summe für die Spalte "Material" („14 Stück“); "–", wenn das Modul keinen Plan hat. */
    @Transactional(readOnly = true)
    public String kurzSumme(Long modulId) {
        return repository.findByModulId(modulId).map(p -> MaterialplanText.summe(Materialtermine.mitGesamtzahl(eingabeVon(p)))).orElse(MaterialplanText.KEIN_MATERIAL);
    }

    private Materialtermine.Eingabe eingabeVon(Materialplan p) {
        DayOfWeek tag = DayOfWeek.of(p.getWochentag());
        LocalTime zeit = p.getUhrzeit();
        List<Materialtermine.Zeile> zeilen = new ArrayList<>();
        zeilen.add(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, p.getFolien(), tag, zeit));
        zeilen.add(Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, p.getSkriptAnzahl() == null ? 0 : p.getSkriptAnzahl(),
                p.getSkriptWochentag() == null ? tag : DayOfWeek.of(p.getSkriptWochentag()), p.getSkriptUhrzeit() == null ? zeit : p.getSkriptUhrzeit()));
        zeilen.add(Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, p.getBlaetter(),
                p.getBlaetterWochentag() == null ? tag : DayOfWeek.of(p.getBlaetterWochentag()),
                p.getBlaetterUhrzeit() == null ? zeit : p.getBlaetterUhrzeit()));
        zeilen.addAll(sonstigesLesen(p.getSonstiges()));
        return new Materialtermine.Eingabe(p.getErstesDatum(), p.getLetztesDatum(), p.getRhythmusWochen(), p.getFristTage(), zeilen,
                ausfallLesen(p.getAusfall()), Boolean.TRUE.equals(p.getAnzahlJeRunde()));
    }

    /**
     * Was das Speichern angelegt hat.
     *
     * @param material  wie viele Termine (Folien, Skript, Blätter, eigene Zeilen) im Kalender stehen
     * @param ohnePlatz Lerneinheiten, für die es keinen freien Platz gab (sie fehlen; kein Fehler)
     */
    public record Ergebnis(int material, int einheiten, int ohnePlatz, String meldung) { }

    /**
     * Speichert den Plan und legt alle Einträge an. Bei falscher Eingabe wird nichts gespeichert (Satz in der Ausnahme).
     *
     * @throws IllegalArgumentException wenn die Eingabe nicht passt (zu wenige Termine und Ähnliches)
     */
    public Ergebnis speichern(Long profilId, Long modulId, Materialtermine.Eingabe eingabe) {
        List<Materialtermine.Termin> termine = Materialtermine.berechne(eingabe);
        Materialplan plan = repository.findByModulId(modulId).orElseGet(() -> new Materialplan(profilId, modulId));
        planFuellen(plan, eingabe);
        plan = repository.saveAndFlush(plan);
        Set<String> gueltig = termine.stream().map(t -> (t.zeile().art() == Materialtermine.Art.BLAETTER ? KalenderArt.UEBUNGSBLATT : KalenderArt.FOLIEN) + "|"
                + t.zeile().titel(t.nummer())).collect(Collectors.toSet());
        Map<String, Kalendereintrag> eigene = new HashMap<>(); // Blätter mit eigener Frist bleiben unverändert stehen
        Set<String> behalten = offeneEntfernen(plan.getId(), gueltig, eigene);

        LocalDate heute = lernplanService.heute();
        LocalDate von = termine.get(0).freigabe();
        LocalDate bis = termine.get(termine.size() - 1).freigabe().plusWeeks(eingabe.rhythmWochen() + 1L);
        LernplanService.Platzkontext kontext = lernplanService.platzkontext(profilId, von.isBefore(heute) ? heute : von, bis);
        String modul = lernplanService.anzeigeNamen(profilId).getOrDefault(modulId, "");
        List<MaterialPlatzierung.Stueck> stuecke = new ArrayList<>();
        for (Materialtermine.Termin t : termine) {
            boolean blatt = t.zeile().art() == Materialtermine.Art.BLAETTER;
            LocalDate faellig = t.abgabe() != null ? t.abgabe() : t.freigabe().plusWeeks(eingabe.rhythmWochen()); // ohne Frist: bis zur nächsten Freigabe
            LocalTime uhrzeit = t.zeile().uhrzeit();
            String titel = t.zeile().titel(t.nummer());
            KalenderArt art = blatt ? KalenderArt.UEBUNGSBLATT : KalenderArt.FOLIEN;
            Kalendereintrag eigen = eigene.get(art + "|" + titel);
            LocalDate freigabe = t.freigabe();
            if (eigen != null) { // das Blatt gilt mit seinen eigenen Werten (Abgabe über abgabeDatum, die einzige Stelle)
                faellig = eigen.abgabeDatum();
                freigabe = eigen.getVerfuegbarDatum() == null ? freigabe : eigen.getVerfuegbarDatum();
                uhrzeit = eigen.getVerfuegbarUhrzeit() == null ? uhrzeit : eigen.getVerfuegbarUhrzeit();
            } else {
                anlegen(profilId, modulId, plan.getId(), art, titel, freigabe, uhrzeit, faellig, behalten);
            }
            if (!behalten.contains(art + "|" + titel) && !faellig.isBefore(heute)) { // Abgehaktes und Vergangenes braucht keine Einheit
                // dasselbe Stück wie im Lern-Planer (Kalendereintrag: Beginn = Freigabe, Ende = Abgabe, beide mit der Uhrzeit der Zeile)
                LocalTime faelligZeit = eigen != null && eigen.getFaelligUhrzeit() != null ? eigen.getFaelligUhrzeit() : uhrzeit;
                stuecke.add(new MaterialPlatzierung.Stueck(modulId, modul, titel, blatt, freigabe, faellig, null, uhrzeit, faelligZeit));
            }
        }
        // Dieselbe Platzsuche wie Schritt 2 des Lern-Planers (Fenster [Freigabe-Zeitpunkt, Abgabe-Zeitpunkt]): Zeigt der Wochenplan einen Platz, gibt es ihn hier auch.
        MaterialPlatzierung.Ergebnis gesetzt = MaterialPlatzierung.platziere(kontext.optionen(), kontext.belegt(), kontext.einheiten(), stuecke, heute, null);
        Long planId = plan.getId();
        gesetzt.gesetzt().forEach(g -> eintragen(profilId, planId, g.stueck().lernTitel(), g.einheit()));
        kalenderRepository.flush();
        List<MaterialPlatzierung.Ohne> ohne = gesetzt.ohnePlatz();
        return new Ergebnis(termine.size(), gesetzt.gesetzt().size(), ohne.size(), MaterialplanText.gespeichert(termine.size(), gesetzt.gesetzt().size(), ohne.size(),
                ohne.isEmpty() ? null : ohne.get(0).stueck().titel(), ohne.isEmpty() ? null : ohne.get(0).grund()));
    }

    private void planFuellen(Materialplan plan, Materialtermine.Eingabe e) {
        Materialtermine.Zeile folien = e.zeile(Materialtermine.Art.FOLIEN).orElseThrow();
        Materialtermine.Zeile skript = e.zeile(Materialtermine.Art.SKRIPT).orElseThrow();
        Materialtermine.Zeile blaetter = e.zeile(Materialtermine.Art.BLAETTER).orElseThrow();
        plan.setFolien(folien.anzahl());
        plan.setWochentag(tag(folien).getValue());
        plan.setUhrzeit(zeit(folien));
        plan.setSkriptAnzahl(skript.anzahl());
        plan.setSkriptWochentag(tag(skript).getValue());
        plan.setSkriptUhrzeit(zeit(skript));
        plan.setBlaetter(blaetter.anzahl());
        plan.setBlaetterWochentag(tag(blaetter).getValue());
        plan.setBlaetterUhrzeit(zeit(blaetter));
        plan.setSonstiges(sonstigesText(e.zeilen()));
        plan.setErstesDatum(e.erstes());
        plan.setLetztesDatum(e.letztes());
        plan.setRhythmusWochen(e.rhythmWochen());
        plan.setFristTage(e.fristTage());
        plan.setAusfall(ausfallText(e.ausfall()));
        plan.setAnzahlJeRunde(e.jeRunde() ? Boolean.TRUE : null);
    }

    /** Eine leere Zeile darf ohne Wochentag und Uhrzeit gespeichert werden (dann gelten Montag 10:00). */
    private static DayOfWeek tag(Materialtermine.Zeile z) {
        return z.wochentag() == null ? STANDARD_TAG : z.wochentag();
    }

    private static LocalTime zeit(Materialtermine.Zeile z) {
        return z.uhrzeit() == null ? STANDARD_ZEIT : z.uhrzeit();
    }

    /** Legt den Eintrag an, außer ein abgehakter mit demselben Titel bleibt aus dem früheren Speichern stehen. */
    private void anlegen(Long profilId, Long modulId, Long planId, KalenderArt art, String titel, LocalDate freigabe, LocalTime uhrzeit, LocalDate faellig,
                         Set<String> behalten) {
        if (behalten.contains(art + "|" + titel)) {
            return;
        }
        var zeile = kalenderService.eintragAnlegen(profilId, new KalenderEingabe(art, titel, modulId, null, null, null, null, null, null, null, null,
                uhrzeit, null, null, faellig, uhrzeit, freigabe));
        kalenderRepository.findById(zeile.id()).orElseThrow().setMaterialplanId(planId);
    }

    private void eintragen(Long profilId, Long planId, String titel, LernplanAnalyse.Einheit einheit) {
        var zeile = kalenderService.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, einheit.modulId(), null, null,
                Set.of(einheit.datum().getDayOfWeek()), einheit.beginn(), einheit.ende(), einheit.datum(), einheit.datum(), null, null, null, null,
                null, null), true);
        kalenderRepository.findById(zeile.id()).orElseThrow().setMaterialplanId(planId);
    }

    private Set<String> offeneEntfernen(Long planId) {
        return offeneEntfernen(planId, null, new HashMap<>());
    }

    /**
     * Löscht die erzeugten Einträge ohne Haken; die mit Haken bleiben. Ein Blatt mit eigener Frist bleibt ebenfalls (in {@code eigene}), solange der Plan es noch
     * kennt ({@code gueltig}, null = jedes). @return Schlüssel "Art|Titel" der bleibenden abgehakten Folien und Blätter
     */
    private Set<String> offeneEntfernen(Long planId, Set<String> gueltig, Map<String, Kalendereintrag> eigene) {
        Set<String> behalten = new java.util.HashSet<>();
        for (Kalendereintrag e : kalenderRepository.findByMaterialplanId(planId)) {
            String schluessel = e.getArt() + "|" + e.getTitel();
            if (kalenderService.erledigteVorkommen(e.getId()).isEmpty() && e.getArt() == KalenderArt.UEBUNGSBLATT && e.getFristAbweichung() != null
                    && gueltig != null && gueltig.contains(schluessel)) {
                eigene.put(schluessel, e);
            } else if (kalenderService.erledigteVorkommen(e.getId()).isEmpty()) {
                kalenderService.eintragLoeschen(e.getId());
            } else if (e.getArt() == KalenderArt.FOLIEN || e.getArt() == KalenderArt.UEBUNGSBLATT) {
                behalten.add(e.getArt() + "|" + e.getTitel());
            }
        }
        kalenderRepository.flush();
        return behalten;
    }

    /** Löscht den Plan und seine nicht abgehakten Einträge; abgehakte bleiben als Einträge ohne Plan. */
    public void loeschen(Long modulId) {
        repository.findByModulId(modulId).ifPresent(plan -> {
            offeneEntfernen(plan.getId());
            kalenderRepository.findByMaterialplanId(plan.getId()).forEach(e -> e.setMaterialplanId(null));
            repository.delete(plan);
        });
    }

    /**
     * Fortschritt eines Plans: je Zeile mit Anzahl über 0 die abgehakten Einträge von allen.
     *
     * @param teile in der Reihenfolge Folien, Skript, Blätter, eigene Zeilen
     */
    public record Fortschritt(List<Teil> teile) {
        public Fortschritt {
            teile = List.copyOf(teile);
        }

        /** Eine Zeile: "Blätter 2 von 10". */
        public record Teil(String name, int geschafft, int gesamt) {
        }

        public String text() {
            return teile.stream().map(t -> MaterialplanText.fortschrittTeil(t.name(), t.geschafft(), t.gesamt())).collect(Collectors.joining(", "));
        }
    }

    @Transactional(readOnly = true)
    public Optional<Fortschritt> fortschritt(Long modulId) {
        return repository.findByModulId(modulId).map(plan -> {
            List<Kalendereintrag> abgehakt = kalenderRepository.findByMaterialplanId(plan.getId()).stream()
                    .filter(e -> !kalenderService.erledigteVorkommen(e.getId()).isEmpty()).toList();
            List<Fortschritt.Teil> teile = new ArrayList<>();
            Materialtermine.Eingabe eingabe = eingabeVon(plan);
            for (Materialtermine.Zeile z : eingabe.zeilen()) {
                int gesamt = Materialtermine.gesamt(eingabe, z); // die echte Zahl der Stücke, auch wenn die Anzahl je Runde gilt
                if (gesamt <= 0) {
                    continue;
                }
                boolean blatt = z.art() == Materialtermine.Art.BLAETTER;
                Pattern titel = Pattern.compile(Pattern.quote(blatt ? "Blatt" : z.name()) + " \\d+");
                int geschafft = (int) abgehakt.stream().filter(e -> e.getArt() == (blatt ? KalenderArt.UEBUNGSBLATT : KalenderArt.FOLIEN)
                        && e.getTitel() != null && titel.matcher(e.getTitel()).matches()).count();
                teile.add(new Fortschritt.Teil(blatt ? "Blätter" : z.name(), geschafft, gesamt));
            }
            return new Fortschritt(teile);
        });
    }

    // ---------- Eigene Zeilen als Text "Name<TAB>Anzahl<TAB>Wochentag<TAB>Uhrzeit", eine Zeile je Eintrag ----------

    static String sonstigesText(List<Materialtermine.Zeile> zeilen) {
        return zeilen.stream().filter(z -> z.art() == Materialtermine.Art.SONSTIGES)
                .map(z -> z.name() + "\t" + z.anzahl() + "\t" + tag(z).getValue() + "\t" + zeit(z)).collect(Collectors.joining("\n"));
    }

    static List<Materialtermine.Zeile> sonstigesLesen(String text) {
        List<Materialtermine.Zeile> liste = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return liste;
        }
        for (String zeile : text.split("\n")) {
            try {
                String[] p = zeile.split("\t");
                liste.add(Materialtermine.Zeile.sonstiges(p[0], Integer.parseInt(p[1]), DayOfWeek.of(Integer.parseInt(p[2])), LocalTime.parse(p[3])));
            } catch (RuntimeException unlesbar) {
                // eine beschädigte Zeile wird übersprungen
            }
        }
        return liste;
    }

    // ---------- Ausfallzeiträume als Text "von/bis;von/bis" ----------

    static String ausfallText(List<LernfreieZeit.Zeitraum> zeitraeume) {
        return LernfreieZeit.zusammenfassen(zeitraeume).stream().map(z -> z.von() + "/" + z.bis()).collect(Collectors.joining(";"));
    }

    static List<LernfreieZeit.Zeitraum> ausfallLesen(String text) {
        List<LernfreieZeit.Zeitraum> liste = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return liste;
        }
        for (String teil : text.split(";")) {
            try {
                String[] p = teil.split("/");
                liste.add(new LernfreieZeit.Zeitraum(LocalDate.parse(p[0]), LocalDate.parse(p[1])));
            } catch (RuntimeException unlesbar) {
                // ein beschädigter Eintrag wird übersprungen
            }
        }
        return liste;
    }
}
