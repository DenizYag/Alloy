package de.studienplaner.service;

import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Das Leistungskonto, wie ein Nutzer es wirklich kopiert: die ganze Seite (Strg + A) mit Navigation oben und Fußzeilen unten, jede
 * Zelle in einer eigenen Zeile oder tabulatorgetrennt. Alle Namen, Kürzel und Zahlen sind erfunden.
 */
class LeistungskontoGanzeSeiteTest {

    private static final String PERSON = "Erika Beispielfrau";

    private static final String[] VORSPANN = {
            "Startseite", "SURFMAIL", "English", "Suche", "Studium", "Prüfungen", "Leistungskonto", "Anmeldung zu Prüfungen",
            "Leistungskonto", "Studienergebnisse von: " + PERSON, "Beispielwissenschaft (B.Sc.)"};
    private static final String[] NACHSPANN = {
            "Kontakt", "Impressum", "Datenschutz", "SURFMAIL", "Zum Seitenanfang", "Moving average grade", "Credits required for degree"};

    /** Die Zeilen der Tabelle: jede Zeile eine Liste von Zellen. */
    private static List<List<String>> tabelle() {
        List<List<String>> z = new ArrayList<>();
        z.add(List.of("Beispielwissenschaft"));
        z.add(List.of("Grundlagen Pflicht", "", "", ""));
        z.add(List.of("XA-ONE")); z.add(List.of("Alpha Einführung")); z.add(List.of("6,0")); z.add(List.of("2,3")); z.add(List.of("Bestanden"));
        z.add(List.of("XA 2")); z.add(List.of("Beta Werkstatt")); z.add(List.of("6,0")); z.add(List.of("b")); z.add(List.of("Bestanden"));
        z.add(List.of("XB/3")); z.add(List.of("Gamma Praxis")); z.add(List.of("unvollständig")); z.add(List.of("Offen"));
        z.add(List.of("Grundlagen Pflicht", "", "", ""));
        z.add(List.of("", "12,0", "", "Offen"));
        z.add(List.of("Zum Bestehen sind mindestens 12,0 Credits zu erbringen."));
        z.add(List.of("Vertiefung", "", "", ""));
        z.add(List.of("24-300.10")); z.add(List.of("Delta Vertiefung")); z.add(List.of("3,0")); z.add(List.of("1,7")); z.add(List.of("Bestanden"));
        z.add(List.of("300.10")); z.add(List.of("Epsilon Seminar")); z.add(List.of("Offen"));
        z.add(List.of("99-001b")); z.add(List.of("Zeta Übung")); z.add(List.of("Offen"));
        z.add(List.of("Vertiefung", "", "", ""));
        z.add(List.of("", "3,0", "", "Offen"));
        z.add(List.of("Zum Bestehen sind mindestens 6,0 Credits zu erbringen."));
        z.add(List.of("Freier Wahlbereich", "", "", ""));
        z.add(List.of("FF-1")); z.add(List.of("Fremdes Fach")); z.add(List.of("3,0")); z.add(List.of("b")); z.add(List.of("Bestanden"));
        z.add(List.of("Freier Wahlbereich", "", "", ""));
        z.add(List.of("", "3,0", "", "Bestanden"));
        z.add(List.of("Zum Bestehen sind mindestens 3,0 Credits zu erbringen."));
        z.add(List.of("Beispielwissenschaft"));
        z.add(List.of("", "18,0", "", "Offen"));
        z.add(List.of("Erforderliche Credits für Abschluss: 21,0"));
        z.add(List.of("Gleitende Gesamtnote", "2,10"));
        return z;
    }

    private static final List<String> KOPF = List.of("Datum", "Angerechnete Credits", "Note", "Status");

    /** Zellen jeweils in einer eigenen Zeile (so kopiert Stine die ganze Seite) oder tabulatorgetrennt in einer Zeile. */
    private static String seite(boolean zeilenProZelle, boolean mitVorspann, boolean crlf) {
        List<String> zeilen = new ArrayList<>();
        if (mitVorspann) {
            zeilen.addAll(List.of(VORSPANN));
            if (zeilenProZelle) {
                zeilen.addAll(KOPF);
            } else {
                zeilen.add(String.join("\t", KOPF));
            }
        }
        for (List<String> reihe : tabelle()) {
            if (zeilenProZelle) {
                reihe.stream().filter(s -> !s.isEmpty()).forEach(zeilen::add);
                zeilen.add(""); // leere Zeile zwischen den Blöcken
            } else {
                zeilen.add(String.join("\t", reihe));
            }
        }
        if (mitVorspann) {
            zeilen.addAll(List.of(NACHSPANN));
        }
        return String.join(crlf ? "\r\n" : "\n", zeilen) + (crlf ? "\r\n" : "\n");
    }

    private static void pruefeInhalt(LeistungskontoErgebnis e) {
        assertThat(e.studiengang()).isEqualTo("Beispielwissenschaft");
        assertThat(e.bereiche()).extracting(Bereich::name).containsExactly("Grundlagen Pflicht", "Vertiefung", "Freier Wahlbereich");
        assertThat(e.bereiche()).extracting(b -> b.mindestCp().intValue()).containsExactly(12, 6, 3);
        assertThat(e.bereiche()).extracting(b -> b.module().size()).containsExactly(3, 3, 1);
        assertThat(e.bereiche()).extracting(b -> b.erreichtCp().intValue()).containsExactly(12, 3, 3);
        assertThat(e.erforderlicheCp()).isEqualByComparingTo("21");
        assertThat(e.gesamtErreichtCp()).isEqualByComparingTo("18");
        assertThat(e.gesamtnote()).isEqualByComparingTo("2.10");
        // Das Muster "Bereichsname, Summenzeile, Zum Bestehen ..." erzeugt keinen Hinweis; Navigation und Fußzeilen auch nicht.
        assertThat(e.warnungen()).isEmpty();
    }

    @Test
    void dieGanzeSeiteZelleFuerZelleWirdGelesen() {
        LeistungskontoErgebnis e = LeistungskontoParser.lesen(seite(true, true, false));

        pruefeInhalt(e);
        assertThat(e.bereiche().stream().mapToInt(b -> b.module().size()).sum()).isEqualTo(7);
    }

    @Test
    void dieselbeSeiteTabulatorgetrenntInEinerZeile() {
        pruefeInhalt(LeistungskontoParser.lesen(seite(false, true, false)));
    }

    @Test
    void nurDieTabelleOhneVorspannUndMitCrlf() {
        pruefeInhalt(LeistungskontoParser.lesen(seite(false, false, true)));
        pruefeInhalt(LeistungskontoParser.lesen(seite(true, false, true)));
    }

    @Test
    void navigationUndFusszeilenErzeugenWederModuleNochHinweise() {
        LeistungskontoErgebnis e = LeistungskontoParser.lesen(seite(true, true, true));

        List<String> alleKuerzel = e.bereiche().stream().flatMap(b -> b.module().stream()).map(Modul::kuerzel).toList();
        assertThat(alleKuerzel).doesNotContain("Startseite", "SURFMAIL", "English", "Kontakt", "Impressum");
        assertThat(e.warnungen()).isEmpty();
    }

    @Test
    void derNameDerPersonWirdNirgendsGespeichert() {
        LeistungskontoErgebnis e = LeistungskontoParser.lesen(seite(true, true, false));

        assertThat(e.toString()).doesNotContain(PERSON).doesNotContain("Erika").doesNotContain("Studienergebnisse");
    }

    @Test
    void kuerzelWerdenUnveraendertGelesen() {
        LeistungskontoErgebnis e = LeistungskontoParser.lesen(seite(true, true, false));

        assertThat(e.bereiche().stream().flatMap(b -> b.module().stream()).map(Modul::kuerzel)).containsExactly(
                "XA-ONE", "XA 2", "XB/3", "24-300.10", "300.10", "99-001b", "FF-1");
    }

    @Test
    void moduleMitNoteNurBUnvollstaendigUndOffen() {
        List<Modul> module = LeistungskontoParser.lesen(seite(true, true, false)).bereiche().stream()
                .flatMap(b -> b.module().stream()).toList();

        assertThat(module.get(0).note()).isEqualByComparingTo("2.3");
        assertThat(module.get(0).cp()).isEqualByComparingTo("6");
        assertThat(module.get(1).ohneNote()).isTrue();
        assertThat(module.get(1).istBestanden()).isTrue();
        assertThat(module.get(2).unvollstaendig()).isTrue();
        assertThat(module.get(2).istOffen()).isTrue();
        assertThat(module.get(2).cp()).isNull();
        assertThat(module.stream().filter(Modul::istBestanden)).hasSize(4);
        assertThat(module.stream().filter(Modul::istOffen)).hasSize(3);
    }

    @Test
    void eineUnpassendeZeileInDerTabelleIstEineKurzeWarnungOhneRohtext() {
        String text = seite(true, true, false).replace("Alpha Einführung\n", "Alpha Einführung\nIrgendein langer Satz der nicht hierher gehört, aber "
                + "viel zu lang ist\n");

        LeistungskontoErgebnis e = LeistungskontoParser.lesen(text);

        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.matches("Zeile \\d+ konnte nicht gelesen werden und wurde übersprungen\\."))
                .noneMatch(t -> t.contains("Irgendein"));
        assertThat(e.bereiche()).hasSize(3);
    }

    @Test
    void eineSeiteOhneTabelleIstEinKlartextFehler() {
        String nurNavigation = String.join("\n", VORSPANN) + "\n" + String.join("\n", NACHSPANN) + "\n";

        assertThatThrownBy(() -> LeistungskontoParser.lesen(nurNavigation)).isInstanceOf(ImportFehler.class)
                .hasMessage(ImportText.KONTO_UNLESBAR);
    }

    @Test
    void gesamtangabenInSeparatenZellenWerdenGelesen() {
        String text = seite(false, true, false).replace("Erforderliche Credits für Abschluss: 21,0", "Erforderliche Credits für Abschluss:\t21,0")
                .replace("Gleitende Gesamtnote\t2,10", "Gleitende Gesamtnote\n2,10");

        LeistungskontoErgebnis e = LeistungskontoParser.lesen(text);

        assertThat(e.erforderlicheCp()).isEqualByComparingTo("21");
        assertThat(e.gesamtnote()).isEqualByComparingTo("2.10");
    }
}
