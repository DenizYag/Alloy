package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Das Leistungskonto mit allen Eigenschaften des echten Seitentextes (alles erfunden): geschützte Leerzeichen, Zeilen nur aus
 * Leerzeichen und Tabulatoren, typografische Anführungszeichen, lange englische Absätze am Ende, Punkte mit Leerzeichen davor. Parser
 * und Vorschau haben je eine Zeitgrenze, damit ein Hängen sofort auffällt.
 */
public class LeistungskontoRealistischTest {

    private static final String NBSP = " ";
    private static final String LANG = ("This is an explanatory paragraph in English about the “Credits” shown on this page and how "
            + "the moving average grade is computed from all graded modules. ").repeat(6);

    public static String seite() {
        List<String> z = new ArrayList<>(List.of("Startseite", "English", "Suche" + NBSP, " \t ", "Studium", "Prüfungen",
                "Leistungskonto", "Studienergebnisse von: Erika Beispielfrau", "Beispielwissenschaft (B.Sc.)",
                "Datum\tAngerechnete Credits\tNote\tStatus", "Beispielwissenschaft", "Grundlagen Pflicht\t\t\t",
                "XA-ONE", "Alpha Einführung", NBSP + "6,0" + NBSP, "2,3\t " + NBSP, "Bestanden",
                "XA 2", "Beta Werkstatt", " \t6,0\t \tOffen", "XB/3", "Gamma Praxis", " \t6,0\t \tOffen",
                "Grundlagen Pflicht\t\t\t", "\t12,0\t\tOffen", "Zum Bestehen sind mindestens 12,0 Credits zu erbringen. ",
                "Vertiefung\t\t\t", "24-300.10", "Delta Vertiefung", "3,0", "1,7", "Bestanden", "300.10", "Epsilon Seminar", "Offen",
                "Vertiefung\t\t\t", "\t3,0\t\tOffen", "Zum Bestehen sind mindestens 6,0 Credits zu erbringen.",
                "Beispielwissenschaft (B.Sc.)", "\t3,0\t\tOffen", "Erforderliche Credits für Abschluss: 18,0 ",
                "Gleitende Gesamtnote\t2,30", "Credits required for degree: 18,0", LANG, LANG, " " + NBSP + " "));
        return String.join("\n", z) + "\n";
    }

    private static LeistungskontoErgebnis lesen(String text) {
        return assertTimeoutPreemptively(Duration.ofSeconds(1), () -> LeistungskontoParser.lesen(text));
    }

    @Test
    void dieSeiteMitGeschuetztenLeerzeichenAnfuehrungszeichenUndLangenAbsaetzenWirdSchnellGelesen() {
        LeistungskontoErgebnis e = lesen(seite());

        assertThat(e.bereiche()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(e.bereiche().stream().flatMap(b -> b.module().stream()).toList()).hasSizeGreaterThanOrEqualTo(4);
        assertThat(e.gesamtnote()).isEqualByComparingTo("2.30");
    }

    @Test
    void dieselbeSeiteZehnMalHintereinanderIstKeinBelastungsproblem() {
        LeistungskontoErgebnis e = lesen(seite().repeat(10));

        assertThat(e).isNotNull();
    }

    @Test
    void sehrLangeZeilenUndVieleLeerzeichenBringenKeinBacktracking() {
        String boese = " ".repeat(20_000) + "\t" + NBSP.repeat(20_000) + "\n" + "a".repeat(50_000) + "\n" + ("6,0 \t").repeat(5_000) + "\n";

        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            try {
                LeistungskontoParser.lesen(seite() + boese + seite());
            } catch (ImportFehler erlaubt) {
                // ein unlesbarer Text darf ein Fehler sein, nur nicht hängen
            }
        });
    }

    @Test
    void dieVorschauDazuIstSchnellOhneHandbuch() {
        LeistungskontoErgebnis e = lesen(seite());
        HandbuchErgebnis leer = HandbuchParser.lesen(List.of("Studiengang", "Beispielwissenschaft",
                "Modultyp Pflicht, empfohlenes Semester: 1", "Titel Alpha Einführung", "Sigle XA-ONE",
                "Gesamtarbeitsaufwand des Moduls 6 LP"));

        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> ImportVorschau.erstellen(e, leer));
    }
}
