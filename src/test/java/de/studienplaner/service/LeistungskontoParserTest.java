package de.studienplaner.service;

import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Alle Texte hier sind frei erfunden (gleiches Format wie Stine, andere Namen, Kürzel und Zahlen). */
class LeistungskontoParserTest {

    private static final String KOPF = String.join("\n",
            "Beispielwissenschaft\t\t\t",
            "Grundlagen Pflicht\t\t\t",
            "XA-ONE",
            "Alpha Einführung",
            "6,0",
            "2,3",
            "Bestanden",
            "XA-TWO",
            "Beta Werkstatt",
            "6,0",
            "b",
            "Bestanden",
            "XA 3(J)",
            "Gamma Praxis",
            "unvollständig",
            "Offen",
            "Grundlagen Pflicht\t\t\t",
            " \t12,0\t \tOffen",
            "Zum Bestehen sind mindestens 12,0 Credits zu erbringen.",
            "Vertiefung",
            "YB-ONE",
            "Delta Vertiefung",
            "Offen",
            "Vertiefung",
            " \t\t \tOffen",
            "Zum Bestehen sind mindestens 6,0 Credits zu erbringen.");
    private static final String SCHLUSS = String.join("\n",
            "Beispielwissenschaft",
            " \t12,0\t \tOffen",
            "Erforderliche Credits für Abschluss: 18,0",
            "Gleitende Gesamtnote\t2,30");
    private static final String NORMAL = KOPF + "\n" + SCHLUSS + "\n";

    private static LeistungskontoErgebnis lesen(String text) {
        return LeistungskontoParser.lesen(text);
    }

    @Test
    void normalfallMitMehrerenBereichenUndSchlusszeilen() {
        LeistungskontoErgebnis e = lesen(NORMAL);

        assertThat(e.studiengang()).isEqualTo("Beispielwissenschaft");
        assertThat(e.bereiche()).extracting(Bereich::name).containsExactly("Grundlagen Pflicht", "Vertiefung");
        assertThat(e.bereiche()).extracting(Bereich::mindestCp)
                .containsExactly(new BigDecimal("12.0"), new BigDecimal("6.0"));
        assertThat(e.bereiche().get(0).erreichtCp()).isEqualByComparingTo("12");
        assertThat(e.bereiche().get(1).erreichtCp()).isNull();
        assertThat(e.bereiche().get(1).status()).isEqualTo("Offen");
        assertThat(e.gesamtErreichtCp()).isEqualByComparingTo("12");
        assertThat(e.erforderlicheCp()).isEqualByComparingTo("18");
        assertThat(e.gesamtnote()).isEqualByComparingTo("2.3");
        assertThat(e.warnungen()).isEmpty();
    }

    @Test
    void modulMitNoteNurBOffenUndUnvollstaendig() {
        var module = lesen(NORMAL).bereiche().get(0).module();

        assertThat(module).hasSize(3);
        var mitNote = module.get(0);
        assertThat(mitNote.kuerzel()).isEqualTo("XA-ONE");
        assertThat(mitNote.titel()).isEqualTo("Alpha Einführung");
        assertThat(mitNote.cp()).isEqualByComparingTo("6");
        assertThat(mitNote.note()).isEqualByComparingTo("2.3");
        assertThat(mitNote.istBestanden()).isTrue();

        var nurB = module.get(1);
        assertThat(nurB.ohneNote()).isTrue();
        assertThat(nurB.note()).isNull();
        assertThat(nurB.istBestanden()).isTrue();

        var offen = module.get(2);
        assertThat(offen.kuerzel()).isEqualTo("XA 3(J)");
        assertThat(offen.unvollstaendig()).isTrue();
        assertThat(offen.istOffen()).isTrue();
        assertThat(offen.cp()).isNull();
        assertThat(offen.note()).isNull();
    }

    @Test
    void crlfTabsUndDoppelteLeerzeichenWerdenAufgeraeumt() {
        String text = NORMAL.replace("\n", "\r\n").replace("Alpha Einführung", "Alpha   Einführung ")
                .replace("Offen\r\nXA-TWO", "Offen\r\nXA-TWO");

        LeistungskontoErgebnis e = lesen(text);

        assertThat(e.bereiche().get(0).module().get(0).titel()).isEqualTo("Alpha Einführung");
        assertThat(e.warnungen()).isEmpty();
        assertThat(lesen(NORMAL.replace("\n", "\r")).bereiche()).hasSize(2);
    }

    @Test
    void verlorenerTabAmZeilenanfangStoertNicht() {
        String text = NORMAL.replace(" \t12,0\t \tOffen", "12,0 Offen").replace(" \t\t \tOffen", "Offen");

        LeistungskontoErgebnis e = lesen(text);

        assertThat(e.bereiche().get(0).erreichtCp()).isEqualByComparingTo("12");
        assertThat(e.bereiche().get(1).status()).isEqualTo("Offen");
        assertThat(e.warnungen()).isEmpty();
    }

    @Test
    void abgeschnittenerTextGibtWarnungenStattAbbruch() {
        String text = KOPF.substring(0, KOPF.indexOf("Vertiefung\n"));

        LeistungskontoErgebnis e = lesen(text);

        assertThat(e.bereiche()).hasSize(1);
        assertThat(e.warnungen()).extracting(ImportWarnung::text).contains(ImportText.KONTO_SCHLUSS_FEHLT);
    }

    @Test
    void mitteninEinemModulAbgeschnittenWirdWarnung() {
        // Der erste Bereich ist vollständig, der zweite bricht nach dem Titel eines Moduls ab.
        LeistungskontoErgebnis e = lesen(KOPF.substring(0, KOPF.indexOf("Offen\nVertiefung\n")));

        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("unvollständig kopiert"));
    }

    @Test
    void eineUnbekannteZeileIstNurEineWarnungMitZeilennummer() {
        String text = NORMAL.replace("Zum Bestehen sind mindestens 6,0", "Neue Zeile 123 \n6\nZum Bestehen sind mindestens 6,0");

        LeistungskontoErgebnis e = lesen(text);

        assertThat(e.bereiche()).hasSize(2);
        assertThat(e.warnungen()).isNotEmpty();
        assertThat(e.warnungen()).allMatch(w -> w.zeile() > 0 && !w.text().isBlank());
    }

    @Test
    void einUnbekannterStatusWirdAlsTextUebernommen() {
        LeistungskontoErgebnis e = lesen(NORMAL.replace("\nOffen\nGrundlagen Pflicht", "\nAnerkannt\nGrundlagen Pflicht"));

        assertThat(e.bereiche().get(0).module().get(2).status()).isEqualTo("Anerkannt");
        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("Anerkannt"));
    }

    @Test
    void summenAbweichungenSindWarnungen() {
        LeistungskontoErgebnis e = lesen(NORMAL.replace(" \t12,0\t \tOffen\nZum", " \t9,0\t \tOffen\nZum")
                .replace("Abschluss: 18,0", "Abschluss: 20,0"));

        assertThat(e.warnungen()).extracting(ImportWarnung::text)
                .anyMatch(t -> t.contains("Grundlagen Pflicht") && t.contains("12") && t.contains("9"))
                .anyMatch(t -> t.contains("18") && t.contains("20"));
    }

    @Test
    void leereEingabeUndUnsinnSindFehlerInEinfachenWorten() {
        assertThatThrownBy(() -> lesen("")).isInstanceOf(ImportFehler.class).hasMessage(ImportText.KONTO_LEER);
        assertThatThrownBy(() -> lesen(" \n\t\n")).isInstanceOf(ImportFehler.class);
        assertThatThrownBy(() -> lesen("Das ist ein Satz.\nNoch einer.\nUnd ein dritter Satz\nmit mehr Text."))
                .isInstanceOf(ImportFehler.class).hasMessage(ImportText.KONTO_UNLESBAR);
        assertThatThrownBy(() -> lesen("Nur ein Studiengang")).isInstanceOf(ImportFehler.class);
    }
}
