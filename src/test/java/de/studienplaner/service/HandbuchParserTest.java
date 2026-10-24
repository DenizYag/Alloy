package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.HandbuchModul.Typ;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Alle Seitentexte sind frei erfunden, aber im selben Aufbau wie der Rohtext von PDFBox (Bezeichnung am Zeilenanfang). */
class HandbuchParserTest {

    private static final String TITELSEITE = String.join("\n",
            "Modulhandbuch Fachbereich Beispiel 2030", "Deutsch", "Studiengang", "Bachelor of Science Beispielkunde",
            "Stand: 01.02.2030", "Entwurfsfassung");

    private static String seite(String... zeilen) {
        return String.join("\n", zeilen) + "\n";
    }

    /** Ein Modul in voller Form; die Teile sind einzeln ersetzbar. */
    private static String voll(String sigle, String titel, String typ, String voraus, String pruefung, String aufwand,
                               String haeufigkeit) {
        return String.join("\n",
                "Modultyp " + typ,
                "Titel " + titel,
                "Sigle " + sigle,
                "Qualifikationsziele Die Studierenden kennen das Thema und besitzen Methoden-",
                "wissen. Titel dieses Satzes ist kein Feld.",
                "Inhalte Dauer Ein Thema nach dem anderen.",
                "Lehr- und Lernformen Vorlesung: 3 SWS",
                "Unterrichtssprache Deutsch",
                "Voraussetzungen für die Teilnahme " + voraus,
                "Verwendbarkeit des Moduls B.Sc. Beispielkunde: Pflicht",
                "Modulabschluss Voraussetzung und Studienleistungen:",
                "Keine",
                pruefung,
                "Benotung:",
                "Die Modulprüfung wird differenziert benotet.",
                aufwand,
                "Dauer Ein Semester",
                haeufigkeit,
                "Modulverantwortliche(r) Professur Beispiel",
                "3",
                "Entwurfsfassung") + "\n";
    }

    private static final String KLAUSUR = String.join("\n", "Modulprüfung und -sprache:",
            "In der Regel schriftlich (Klausur, Dauer 90 Minuten) und in der Unterrichtssprache. Abweichend ist eine",
            "mündliche Prüfung möglich.");
    private static final String AUFWAND = String.join("\n",
            "Arbeitsaufwand in den einzelnen Vorlesung Alpha: 3 LP",
            "Modulteilen Übungen Alpha: 1,5 LP",
            "Präsenzstudium: 4 SWS / ca. 56 Stunden",
            "Selbststudium inklusive Prüfung(svorbereitung): ca. 124 Stunden",
            "Gesamtarbeitsaufwand des Moduls 6 LP");
    private static final String WINTER = "Häufigkeit des Angebots Wintersemester, jährlich";

    private static HandbuchErgebnis lesen(String... seiten) {
        return HandbuchParser.lesen(List.of(seiten));
    }

    @Test
    void vollformWirdMitAllenFeldernUndHerkunftGelesen() {
        HandbuchErgebnis e = lesen(TITELSEITE, seite(
                voll("ZZ-ONE", "Alpha Grundlagen", "Pflicht, empfohlenes Semester: 3", "Verbindlich: Keine\nEmpfohlen: ZZ-TWO",
                        KLAUSUR, AUFWAND, WINTER)));

        assertThat(e.studiengang()).isEqualTo("Bachelor of Science Beispielkunde");
        assertThat(e.stand()).isEqualTo("01.02.2030");
        assertThat(e.entwurf()).isTrue();
        assertThat(e.warnungen()).isEmpty();
        HandbuchModul m = e.module().get(0);
        assertThat(m.kuerzel()).isEqualTo("ZZ-ONE");
        assertThat(m.titel()).isEqualTo("Alpha Grundlagen");
        assertThat(m.typ()).isEqualTo(Typ.PFLICHT);
        assertThat(m.empfohlenesSemester()).isEqualTo(3);
        assertThat(m.cp()).isEqualByComparingTo("6");
        assertThat(m.uebungsCp()).isEqualByComparingTo("1.5");
        assertThat(m.praesenzStunden()).isEqualTo(56);
        assertThat(m.selbststudiumStunden()).isEqualTo(124);
        assertThat(m.voraussetzungText()).isEqualTo("Keine");
        assertThat(m.voraussetzungKuerzel()).isEmpty();
        assertThat(m.pruefungsform()).isEqualTo(Pruefungsform.KLAUSUR);
        assertThat(m.pruefungMinuten()).isEqualTo(90);
        assertThat(m.muendlichMoeglich()).isTrue();
        assertThat(m.studienleistung()).isNull();
        assertThat(m.benotung()).isEqualTo("Die Modulprüfung wird differenziert benotet.");
        assertThat(m.semesterlage()).isEqualTo(Semesterlage.WINTER);
        assertThat(m.kurzform()).isFalse();
        assertThat(m.herkunft()).containsEntry(ModulFeld.SEMESTERLAGE, Herkunft.PDF)
                .containsEntry(ModulFeld.PRAESENZ, Herkunft.PDF).containsEntry(ModulFeld.PRUEFUNGSDAUER, Herkunft.PDF)
                .doesNotContainKey(ModulFeld.STUDIENLEISTUNG);
    }

    @Test
    void kurzformHatNurDieKurzenFelderUndEinenSemesterVorschlag() {
        String kurz = String.join("\n",
                "Modultyp Wahlpflicht, empfohlenes Semester: %d", "Titel Kurz %d", "Sigle ZZ-K%d",
                "Voraussetzungen für die Teilnahme Verbindlich: Keine", "Empfohlen: Keine",
                "Verwendbarkeit des Moduls B.Sc. Beispielkunde: Wahlpflicht", "Gesamtarbeitsaufwand des Moduls 6 LP",
                "Hinweis Es gelten die Regeln eines anderen Studiengangs.", "26", "Entwurfsfassung") + "\n";
        String ohneSemester = kurz.replace(", empfohlenes Semester: %d", "");

        HandbuchErgebnis e = lesen(TITELSEITE, seite(kurz.formatted(3, 3, 3) + kurz.formatted(2, 2, 2) + ohneSemester.formatted(9, 9)));

        assertThat(e.module()).extracting(HandbuchModul::semesterlage)
                .containsExactly(Semesterlage.WINTER, Semesterlage.SOMMER, Semesterlage.UNBEKANNT);
        assertThat(e.module()).allMatch(HandbuchModul::kurzform);
        HandbuchModul winter = e.module().get(0);
        assertThat(winter.typ()).isEqualTo(Typ.WAHLPFLICHT);
        assertThat(winter.cp()).isEqualByComparingTo("6");
        assertThat(winter.herkunft()).containsEntry(ModulFeld.SEMESTERLAGE, Herkunft.VORSCHLAG);
        assertThat(e.module().get(2).herkunft()).doesNotContainKey(ModulFeld.SEMESTERLAGE);
        assertThat(winter.praesenzStunden()).isNull();
        assertThat(winter.pruefungsform()).isNull();
        assertThat(e.warnungen()).isEmpty();
    }

    @Test
    void fehlendeFelderBleibenLeerStattGeraten() {
        String aufwand = String.join("\n", "Arbeitsaufwand in den einzelnen Praktikum: 12 LP",
                "Modulteilen Kein Präsenzstudium", "Gesamtarbeitsaufwand des Moduls 12 LP");
        String pruefung = String.join("\n", "Modulprüfung und -sprache:", "Eine Prüfung findet nach Absprache statt.");

        HandbuchErgebnis e = lesen(seite(voll("ZZ-ABC", "Ohne Angaben", "Pflicht", "Verbindlich: Keine", pruefung, aufwand,
                "Häufigkeit des Angebots nach Vereinbarung")));

        HandbuchModul m = e.module().get(0);
        assertThat(m.praesenzStunden()).isZero();
        assertThat(m.selbststudiumStunden()).isNull();
        assertThat(m.uebungsCp()).isNull();
        assertThat(m.pruefungsform()).isNull();
        assertThat(m.pruefungMinuten()).isNull();
        assertThat(m.empfohlenesSemester()).isNull();
        assertThat(m.semesterlage()).isEqualTo(Semesterlage.UNBEKANNT);
        assertThat(e.studiengang()).isNull();
        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("Prüfungsform"))
                .anyMatch(t -> t.contains("Häufigkeit"));
    }

    @Test
    void dieDreiSchreibweisenDerPruefungsdauerUndEineSpanne() {
        String klausurdauer = String.join("\n", "Modulprüfung und -sprache:",
                "Die Modulprüfung findet in Form einer Klausur statt. Die Klausurdauer", "beträgt i.d.R. 60 Minuten.");
        String spanne = String.join("\n", "Modulprüfung und -sprache:", "Schriftlich (Klausur, Dauer 80-100 Minuten) und", "mehr.");
        String ohneDauer = String.join("\n", "Modulprüfung und -sprache:", "Schriftlich (Klausur) in der Unterrichtssprache.");

        HandbuchErgebnis e = lesen(seite(
                voll("ZZ-A", "A", "Pflicht", "Verbindlich: Keine", klausurdauer, AUFWAND, WINTER)
                        + voll("ZZ-B", "B", "Pflicht", "Verbindlich: Keine", spanne, AUFWAND, WINTER)
                        + voll("ZZ-C", "C", "Pflicht", "Verbindlich: Keine", ohneDauer, AUFWAND, WINTER)));

        assertThat(e.module()).extracting(HandbuchModul::pruefungMinuten).containsExactly(60, 100, null);
        assertThat(e.module()).extracting(HandbuchModul::pruefungsform).containsOnly(Pruefungsform.KLAUSUR);
    }

    @Test
    void pruefungsformenReferatMuendlichUndAusarbeitung() {
        String referat = String.join("\n", "Modulprüfung und -sprache:",
                "Die Modulprüfung findet in Form eines Referats (20%) und einer mündlichen Prüfung (80%) statt.");
        String ausarbeitung = String.join("\n", "Modulprüfung und -sprache:",
                "Die Modulprüfung besteht aus einer schriftlichen Ausarbeitung.");
        String praktikum = String.join("\n", "Modulprüfung und -sprache:", "Form eines Praktikumsabschlusses.");

        HandbuchErgebnis e = lesen(seite(
                voll("ZZ-A", "A", "Pflicht", "Verbindlich: Keine", referat, AUFWAND, WINTER)
                        + voll("ZZ-B", "B", "Pflicht", "Verbindlich: Keine", ausarbeitung, AUFWAND, WINTER)
                        + voll("ZZ-C", "C", "Pflicht", "Verbindlich: Keine", praktikum, AUFWAND, WINTER)));

        assertThat(e.module()).extracting(HandbuchModul::pruefungsform).containsExactly(Pruefungsform.REFERAT_MUENDLICH,
                Pruefungsform.AUSARBEITUNG, Pruefungsform.PRAKTIKUMSABSCHLUSS);
        assertThat(e.module()).extracting(HandbuchModul::muendlichMoeglich).containsOnlyNulls();
    }

    @Test
    void voraussetzungenAlsTextUndAlsListeDerKuerzel() {
        String seite = seite(
                voll("ZZ-SE", "Basis", "Pflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND, WINTER)
                        + voll("ZZ-SEE", "Einführung", "Pflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND, WINTER)
                        + voll("ZZ-W 1", "Mit Leerzeichen", "Pflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND, WINTER)
                        + voll("ZZ-X", "Aufbau", "Pflicht", "Verbindlich: ZZ-SE, ZZ-SEE\nEmpfohlen: ZZ-W 1", KLAUSUR, AUFWAND, WINTER)
                        + voll("ZZ-Y", "Abschluss", "Pflicht", "Verbindlich: Seminar (ZZ-SEE oder ZZ-W 1), 120 LP", KLAUSUR,
                        AUFWAND, WINTER));

        List<HandbuchModul> m = lesen(seite).module();

        assertThat(m.get(3).voraussetzungKuerzel()).containsExactly("ZZ-SE", "ZZ-SEE");
        assertThat(m.get(3).voraussetzungText()).isEqualTo("ZZ-SE, ZZ-SEE");
        assertThat(m.get(3).voraussetzungMindestCp()).isNull();
        assertThat(m.get(4).voraussetzungKuerzel()).containsExactly("ZZ-SEE", "ZZ-W 1");
        assertThat(m.get(4).voraussetzungMindestCp()).isEqualTo(120);
        assertThat(m.get(4).voraussetzungOder()).isTrue();
        assertThat(m.get(0).voraussetzungText()).isEqualTo("Keine");
    }

    @Test
    void umlauteBindestricheUndSilbentrennungAmZeilenende() {
        String seite = seite(
                "Modultyp Pflicht, empfohlenes Semester: 1",
                "Titel Grundlagen der Daten-",
                "banken und Übungen für Fortgeschrittene",
                "Sigle ZZ-UML",
                "Voraussetzungen für die Teilnahme Verbindlich: Keine",
                "Gesamtarbeitsaufwand des Moduls 3 LP");

        HandbuchModul m = lesen(seite).module().get(0);

        assertThat(m.titel()).isEqualTo("Grundlagen der Datenbanken und Übungen für Fortgeschrittene");
        assertThat(HandbuchParser.verbinden(List.of("Daten-", "und Zugriffe"))).isEqualTo("Daten- und Zugriffe");
        assertThat(HandbuchParser.verbinden(List.of("Informations-/Datenmodell", "weiter"))).isEqualTo("Informations-/Datenmodell weiter");
    }

    @Test
    void mehrereModuleProSeiteUndEinWasserzeichenAnWoertern() {
        String zwei = voll("ZZ-A", "Erstes", "Pflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND, WINTER)
                + "2 Module der Lehreinheit Beispiel 12\n"
                + voll("ZZ-B", "Zweites", "Wahlpflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND,
                "Häufigkeit des Angebots Sommersemester, jährlichEntwurfsfassung");

        HandbuchErgebnis e = lesen(TITELSEITE, zwei);

        assertThat(e.module()).extracting(HandbuchModul::kuerzel).containsExactly("ZZ-A", "ZZ-B");
        assertThat(e.module().get(1).semesterlage()).isEqualTo(Semesterlage.SOMMER);
        assertThat(e.module().get(0).seite()).isEqualTo(2);
    }

    @Test
    void einModulUeberDieSeitengrenzeGehoertZusammen() {
        String erste = seite(
                "Modultyp Pflicht, empfohlenes Semester: 4", "Titel Zweiseitig", "Sigle ZZ-LANG",
                "Voraussetzungen für die Teilnahme Verbindlich: Keine",
                "Modulabschluss Voraussetzung und Studienleistungen:", "Keine", KLAUSUR, "Benotung:", "Differenziert.",
                AUFWAND, "Dauer Ein Semester", "5", "Entwurfsfassung");
        String zweite = seite("Häufigkeit des Angebots Sommersemester, jährlich", "Modulverantwortliche(r) Professur Beispiel", "6");

        HandbuchModul m = lesen(erste, zweite).module().get(0);

        assertThat(m.semesterlage()).isEqualTo(Semesterlage.SOMMER);
        assertThat(m.kurzform()).isFalse();
        assertThat(m.seite()).isEqualTo(1);
    }

    @Test
    void einDoppeltesKuerzelIstEineWarnungUndDasErsteGilt() {
        String modul = voll("ZZ-DOPPELT", "Erstes", "Pflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND, WINTER);

        HandbuchErgebnis e = lesen(seite(modul + modul.replace("Erstes", "Zweites")));

        assertThat(e.module()).hasSize(1);
        assertThat(e.module().get(0).titel()).isEqualTo("Erstes");
        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("ZZ-DOPPELT"));
    }

    @Test
    void ohneSigleGibtEsEineWarnungUndDasModulFehlt() {
        HandbuchErgebnis e = lesen(seite(
                "Modultyp Pflicht", "Titel Ohne Kürzel", "Gesamtarbeitsaufwand des Moduls 3 LP",
                voll("ZZ-OK", "Gut", "Pflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND, WINTER)));

        assertThat(e.module()).extracting(HandbuchModul::kuerzel).containsExactly("ZZ-OK");
        assertThat(e.warnungen()).hasSize(1);
    }

    @Test
    void unbekanntesLayoutUndLeereSeitenSindFehlerInEinfachenWorten() {
        assertThatThrownBy(() -> lesen("Das ist ein ganz anderes Dokument.\nMit mehreren Zeilen.\n"))
                .isInstanceOf(ImportFehler.class).hasMessage(ImportText.HANDBUCH_UNLESBAR);
        assertThatThrownBy(() -> lesen(TITELSEITE, "Inhalt ohne Module")).isInstanceOf(ImportFehler.class)
                .hasMessage(ImportText.HANDBUCH_UNLESBAR);
        assertThatThrownBy(() -> lesen("", "  \n ")).isInstanceOf(ImportFehler.class).hasMessage(ImportText.HANDBUCH_LEER);
        assertThatThrownBy(() -> HandbuchParser.lesen(List.of())).isInstanceOf(ImportFehler.class);
        assertThatThrownBy(() -> HandbuchParser.lesen(null)).isInstanceOf(ImportFehler.class);
    }

    @Test
    void eineLeereSeiteZwischenModulenStoertNicht() {
        HandbuchErgebnis e = lesen(TITELSEITE, "", seite(voll("ZZ-A", "Erstes", "Pflicht", "Verbindlich: Keine", KLAUSUR, AUFWAND,
                WINTER)), "   ");

        assertThat(e.module()).hasSize(1);
    }
}
