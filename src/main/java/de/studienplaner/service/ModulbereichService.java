package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.repository.ModulbereichRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Anlegen, Ändern, Löschen und Abrufen der Modulbereiche eines Studiengangs.
 */
@Service
public class ModulbereichService {

    private final StudiengangRepository studiengangRepository;
    private final ModulbereichRepository modulbereichRepository;

    public ModulbereichService(StudiengangRepository studiengangRepository,
                               ModulbereichRepository modulbereichRepository) {
        this.studiengangRepository = studiengangRepository;
        this.modulbereichRepository = modulbereichRepository;
    }

    /**
     * Prüft die Eingaben und legt einen Modulbereich im Studiengang an.
     * <p>
     * {@code @Transactional}: Laden, Prüfen und Speichern laufen in einer Transaktion.
     * Nur so dürfen wir die verzögert geladenen Modulbereiche des Studiengangs lesen,
     * und bei einem Fehler wird nichts halb gespeichert.
     *
     * @param mindestModule darf null sein (keine Vorgabe)
     * @param maximalModule darf null sein (keine Vorgabe)
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    @Transactional
    public Modulbereich modulbereichAnlegen(Long studiengangId, String name, int mindestCp, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp) {
        return modulbereichAnlegen(studiengangId, name, mindestCp, false, mindestModule, maximalModule,
                erreichteCp);
    }

    /**
     * Wie oben, mit der Angabe, ob es ein Pflichtbereich ist (alle Module müssen angelegt sein).
     */
    @Transactional
    public Modulbereich modulbereichAnlegen(Long studiengangId, String name, int mindestCp,
                                            boolean pflichtbereich, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp) {
        return modulbereichAnlegen(studiengangId, name, mindestCp, pflichtbereich, mindestModule, maximalModule,
                erreichteCp, null);
    }

    /** Wie oben, mit der Wertung der Module in der Gesamtnote (null = NORMAL). */
    @Transactional
    public Modulbereich modulbereichAnlegen(Long studiengangId, String name, int mindestCp,
                                            boolean pflichtbereich, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp, Wertung wertung) {
        return modulbereichAnlegen(studiengangId, name, mindestCp, pflichtbereich, mindestModule, maximalModule,
                erreichteCp, wertung, null);
    }

    /** Wie oben, mit der Bereichsfarbe (Schlüssel der Palette; null = die nächste freie Farbe). */
    @Transactional
    public Modulbereich modulbereichAnlegen(Long studiengangId, String name, int mindestCp,
                                            boolean pflichtbereich, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp, Wertung wertung, String farbe) {
        Studiengang studiengang = studiengangLaden(studiengangId);

        // null = es gibt noch keinen Bereich, der beim Vergleich ausgenommen werden müsste.
        String bereinigterName = pruefen(studiengang, null, name, mindestCp,
                mindestModule, maximalModule, erreichteCp);

        // --- Alles gültig: anlegen und speichern ---
        Modulbereich modulbereich = new Modulbereich(bereinigterName, mindestCp, pflichtbereich);
        modulbereich.setMindestModule(mindestModule);
        modulbereich.setMaximalModule(maximalModule);
        modulbereich.setErreichteCp(erreichteCp);
        modulbereich.setWertung(wertungOderNormal(wertung));
        modulbereich.setFarbe(farbe == null ? freieFarbe(studiengang).name() : BereichsFarbe.vonSchluessel(farbe).name());
        // Ein neuer Bereich steht ganz am Ende der Reihenfolge.
        modulbereich.setPosition(BereichsPosition.naechste(studiengang.getModulbereiche().stream().map(Modulbereich::getPosition).toList()));
        // Setzt beide Seiten der Beziehung (Studiengang <-> Modulbereich).
        studiengang.addModulbereich(modulbereich);

        // save() schreibt sofort in die DB, danach hat der Modulbereich seine id.
        return modulbereichRepository.save(modulbereich);
    }

    /**
     * Prüft die Eingaben und ändert einen vorhandenen Modulbereich.
     * Es gelten dieselben Regeln wie beim Anlegen; der Bereich selbst zählt dabei
     * nur mit seinen neuen Werten.
     *
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    @Transactional
    public Modulbereich modulbereichAendern(Long modulbereichId, String name, int mindestCp, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp) {
        // Alte Signatur: die Pflichtbereich-Angabe bleibt, wie sie ist.
        boolean pflicht = modulbereichLaden(modulbereichId).isPflichtbereich();
        return modulbereichAendern(modulbereichId, name, mindestCp, pflicht, mindestModule, maximalModule,
                erreichteCp);
    }

    /** Wie oben, mit der Angabe, ob es ein Pflichtbereich ist. */
    @Transactional
    public Modulbereich modulbereichAendern(Long modulbereichId, String name, int mindestCp,
                                            boolean pflichtbereich, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp) {
        return modulbereichAendern(modulbereichId, name, mindestCp, pflichtbereich, mindestModule, maximalModule,
                erreichteCp, modulbereichLaden(modulbereichId).getWertung());
    }

    /** Wie oben, mit der Wertung der Module in der Gesamtnote (null = NORMAL). */
    @Transactional
    public Modulbereich modulbereichAendern(Long modulbereichId, String name, int mindestCp,
                                            boolean pflichtbereich, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp, Wertung wertung) {
        return modulbereichAendern(modulbereichId, name, mindestCp, pflichtbereich, mindestModule, maximalModule,
                erreichteCp, wertung, null);
    }

    /** Wie oben, mit der Bereichsfarbe (Schlüssel der Palette; null = unverändert). */
    @Transactional
    public Modulbereich modulbereichAendern(Long modulbereichId, String name, int mindestCp,
                                            boolean pflichtbereich, Integer mindestModule,
                                            Integer maximalModule, int erreichteCp, Wertung wertung, String farbe) {
        Modulbereich modulbereich = modulbereichLaden(modulbereichId);
        // Innerhalb der Transaktion dürfen wir den (LAZY geladenen) Studiengang lesen.
        Studiengang studiengang = modulbereich.getStudiengang();

        // Den Bereich selbst ausnehmen: Sonst wäre sein eigener Name "schon vergeben"
        // und sein alter Mindest-CP-Wert würde doppelt zählen.
        String bereinigterName = pruefen(studiengang, modulbereich, name, mindestCp,
                mindestModule, maximalModule, erreichteCp);

        // --- Alles gültig: Werte übernehmen ---
        modulbereich.setName(bereinigterName);
        modulbereich.setMindestCp(mindestCp);
        modulbereich.setPflichtbereich(pflichtbereich);
        modulbereich.setMindestModule(mindestModule);
        modulbereich.setMaximalModule(maximalModule);
        modulbereich.setErreichteCp(erreichteCp);
        modulbereich.setWertung(wertungOderNormal(wertung));
        if (farbe != null) {
            modulbereich.setFarbe(BereichsFarbe.vonSchluessel(farbe).name());
        }

        // Das Objekt ist schon in der DB; save() schreibt die Änderungen zurück.
        return modulbereichRepository.save(modulbereich);
    }

    /** Setzt nur den Schalter „Wahl- oder Freibereich“ (Semester-Planer); alles andere bleibt. */
    @Transactional
    public void wahlFreiSetzen(Long modulbereichId, boolean wahlFrei) {
        modulbereichLaden(modulbereichId).setWahlFrei(wahlFrei);
    }

    /** Setzt nur die Wertung der Module des Bereichs (null = NORMAL); alles andere bleibt. */
    @Transactional
    public void wertungSetzen(Long modulbereichId, Wertung wertung) {
        modulbereichLaden(modulbereichId).setWertung(wertungOderNormal(wertung));
    }

    /** Schlüssel der Farbe, die ein neuer Bereich des Profils bekäme (für die Vorbelegung im Formular). */
    @Transactional(readOnly = true)
    public String vorgeschlageneFarbe(Long studiengangId) {
        return freieFarbe(studiengangLaden(studiengangId)).name();
    }

    /** Die erste Palettenfarbe, die kein Bereich des Profils (gespeichert oder nach Position) schon trägt. */
    private static BereichsFarbe freieFarbe(Studiengang studiengang) {
        return BereichsFarbe.naechsteFreie(studiengang.getModulbereiche().stream()
                .map(BereichsFarbe::wirksam).toList());
    }

    /** Ein Bereich hat immer eine Wertung: ohne Angabe zählt er normal. */
    private static Wertung wertungOderNormal(Wertung wertung) {
        return wertung == null ? Wertung.NORMAL : wertung;
    }

    /**
     * Löscht einen Modulbereich. Seine Module bleiben erhalten, sie verlieren nur
     * die Zuordnung (modulbereich = null). Module gehören dem Studiengang, nicht dem Bereich.
     *
     * @return Anzahl der Module, die vom Bereich gelöst wurden (für eine Meldung in der UI)
     * @throws IllegalArgumentException wenn die Id fehlt oder unbekannt ist
     */
    @Transactional
    public int modulbereichLoeschen(Long modulbereichId) {
        Modulbereich modulbereich = modulbereichLaden(modulbereichId);

        // Kopie der Liste: removeModul() verändert die Originalliste. Würden wir direkt
        // über sie laufen und dabei entfernen, gäbe es eine ConcurrentModificationException.
        List<Modul> module = new ArrayList<>(modulbereich.getModule());
        for (Modul modul : module) {
            modulbereich.removeModul(modul);
        }

        // Aus der Liste des Studiengangs entfernen: orphanRemoval löscht den Bereich dann in der DB.
        modulbereich.getStudiengang().removeModulbereich(modulbereich);
        return module.size();
    }

    /**
     * Die Modulbereiche eines Studiengangs in der gespeicherten Reihenfolge ({@link BereichsReihenfolge}).
     * Die Module der Bereiche werden dabei nicht geladen.
     */
    public List<Modulbereich> modulbereicheVon(Long studiengangId) {
        return BereichsReihenfolge.sortiert(modulbereichRepository.findByStudiengangId(studiengangId));
    }

    /**
     * Setzt den Bereich an die Stelle {@code ziel} (1 = ganz vorn; größer als die Anzahl = ganz hinten). Die anderen Bereiche rücken
     * nach, die Positionen laufen danach lückenlos von 1 an ({@link BereichsPosition}).
     */
    @Transactional
    public void positionSetzen(Long modulbereichId, int ziel) {
        Modulbereich bereich = modulbereichLaden(modulbereichId);
        List<Modulbereich> neu = BereichsPosition.verschieben(modulbereicheVon(bereich.getStudiengang().getId()), bereich, ziel);
        for (int i = 0; i < neu.size(); i++) {
            neu.get(i).setPosition(i + 1);
        }
    }

    /**
     * Gemeinsame Prüfung für Anlegen und Ändern. Wirft bei der ersten Verletzung
     * eine IllegalArgumentException und gibt sonst den bereinigten Namen zurück.
     *
     * @param ausgenommen Bereich, der beim Vergleich mit den anderen übersprungen wird
     *                    (beim Ändern der Bereich selbst, beim Anlegen null)
     */
    private String pruefen(Studiengang studiengang, Modulbereich ausgenommen, String name,
                           int mindestCp, Integer mindestModule, Integer maximalModule,
                           int erreichteCp) {
        // --- Einzelne Felder prüfen ---
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Bitte einen Namen für den Modulbereich angeben.", "Please enter a name for the module area."));
        }
        String bereinigterName = name.strip();
        if (mindestCp < 0) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Die nötigen {LP} dürfen nicht negativ sein.", "The required {LP} must not be negative.")));
        }
        if (erreichteCp < 0) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Die erreichten {LP} dürfen nicht negativ sein.", "The earned {LP} must not be negative.")));
        }
        if (mindestModule != null && mindestModule < 0) {
            throw new IllegalArgumentException(Sprache.t("Die Mindestanzahl Module darf nicht negativ sein.", "The minimum number of modules must not be negative."));
        }
        if (maximalModule != null && maximalModule < 0) {
            throw new IllegalArgumentException(Sprache.t("Die Höchstanzahl Module darf nicht negativ sein.", "The maximum number of modules must not be negative."));
        }
        // Nur vergleichen, wenn beide Werte gesetzt sind.
        if (mindestModule != null && maximalModule != null && mindestModule > maximalModule) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The minimum number of modules (" + mindestModule + ") must not be larger than the maximum (" + maximalModule + ")."
                    : "Die Mindestanzahl Module (" + mindestModule
                    + ") darf nicht größer sein als die Höchstanzahl (" + maximalModule + ").");
        }

        // --- Regeln, die die anderen Bereiche des Studiengangs betreffen ---
        // Startwert ist der neue Wert; die anderen Bereiche kommen in der Schleife dazu.
        int summeMindestCp = mindestCp;
        for (Modulbereich vorhanden : studiengang.getModulbereiche()) {
            if (istDerselbe(vorhanden, ausgenommen)) {
                continue;
            }
            // equalsIgnoreCase: "Pflicht" und "pflicht" gelten als gleicher Name.
            if (vorhanden.getName().equalsIgnoreCase(bereinigterName)) {
                throw new IllegalArgumentException(Sprache.englisch()
                        ? "A module area \"" + vorhanden.getName() + "\" already exists in this degree program."
                        : "Einen Modulbereich \"" + vorhanden.getName() + "\" gibt es in diesem Studiengang schon.");
            }
            summeMindestCp += vorhanden.getMindestCp();
        }
        if (summeMindestCp > studiengang.getGesamtCp()) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.englisch()
                    ? "The required {LP} of all module areas (" + summeMindestCp + ") would exceed the total {LP} of the degree program ("
                            + studiengang.getGesamtCp() + "). Lower the required {LP} or raise the total {LP} of the profile."
                    : "Die nötigen {LP} aller Modulbereiche (" + summeMindestCp
                    + ") wären größer als die Gesamt-{LP} des Studiengangs (" + studiengang.getGesamtCp() + "). "
                    + "Senke die nötigen {LP} oder erhöhe die Gesamt-{LP} des Profils."));
        }
        return bereinigterName;
    }

    /** P6: Summe der nötigen LP aller Bereiche (Infozeile „verplant“). */
    public static int mindestSumme(List<Modulbereich> bereiche) {
        return bereiche.stream().mapToInt(Modulbereich::getMindestCp).sum();
    }

    /** P6: was von den Gesamt-LP noch nicht verplant ist; nie negativ. */
    public static int nochFrei(int gesamt, int verplant) {
        return Math.max(0, gesamt - verplant);
    }

    /** Vergleicht über die Id: Zwei Objekte mit derselben Id sind derselbe Datensatz. */
    private static boolean istDerselbe(Modulbereich bereich, Modulbereich ausgenommen) {
        return ausgenommen != null && Objects.equals(bereich.getId(), ausgenommen.getId());
    }

    /** Lädt den Studiengang oder meldet verständlich, dass es ihn nicht gibt. */
    private Studiengang studiengangLaden(Long studiengangId) {
        if (studiengangId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst einen Studiengang auswählen.", "Please choose a degree program first."));
        }
        // findById liefert ein Optional: entweder den Studiengang oder "nichts gefunden".
        return studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.t("Der Studiengang wurde nicht gefunden.", "The degree program was not found.")));
    }

    /** Lädt den Modulbereich oder meldet verständlich, dass es ihn nicht gibt. */
    private Modulbereich modulbereichLaden(Long modulbereichId) {
        if (modulbereichId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst einen Modulbereich auswählen.", "Please choose a module area first."));
        }
        return modulbereichRepository.findById(modulbereichId)
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.t("Der Modulbereich wurde nicht gefunden.", "The module area was not found.")));
    }
}
