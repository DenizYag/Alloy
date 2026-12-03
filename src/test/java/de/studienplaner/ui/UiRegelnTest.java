package de.studienplaner.ui;

import de.studienplaner.service.OptionenText;
import de.studienplaner.service.PanelTexte;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regeln für die Oberfläche, die der Quelltext selbst belegt (liest die Dateien unter src/main/java/.../ui, ohne JavaFX).
 * So fällt auf, wenn eine spätere Tabelle die Reihenfolge der Spalten wieder bricht.
 */
class UiRegelnTest {

    private static final Path UI = Path.of("src", "main", "java", "de", "studienplaner", "ui");

    private static List<Path> dateien() throws IOException {
        try (Stream<Path> alle = Files.list(UI)) {
            return alle.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    private static String text(Path datei) throws IOException {
        return Files.readString(datei, StandardCharsets.UTF_8);
    }

    /** Der Quelltext ohne Kommentare (Zeichenketten bleiben): Die Regeln gelten für Code und sichtbare Texte, nicht für Doku. */
    private static String code(Path datei) throws IOException {
        return text(datei).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)^\\s*//.*$", "")
                .replaceAll("(?m)\\s//[^\"\\n]*$", "");
    }

    @Test
    void hinweisUndTippZeilenBrechenUmUndWerdenNieAbgeschnitten() throws IOException {
        // Alle Hinweis-Zeilen laufen über diese zwei Bausteine: Umbruch an, Höhe folgt dem Text (kein "…").
        for (String datei : List.of("InfoHinweis.java", "TrackerRechts.java")) {
            String code = code(UI.resolve(datei));
            assertThat(code).as(datei).contains("setWrapText(true)").contains("setMinHeight(Region.USE_PREF_SIZE)");
        }
        // Eine Tipp-Zeile unter einer Tabelle setzt ihre feste Höhe nur im zentralen Baustein.
        for (Path datei : dateien()) {
            if (datei.getFileName().toString().equals("InfoHinweis.java")) {
                continue;
            }
            assertThat(code(datei)).as(datei.getFileName().toString()).doesNotContain("tipp.setMaxHeight")
                    .doesNotContain("zeile.setMaxHeight(32)");
        }
    }

    @Test
    void dieOberflaecheHatKeineEigenenStatuslistenUndZukunftsvergleiche() throws IOException {
        // Werte je Vergütungsart, Zukunftsregel und "offen" stehen nur in service/StatusRegeln; ui/ fragt dort.
        for (Path datei : dateien()) {
            String code = code(datei);
            String name = datei.getFileName().toString();
            assertThat(code).as(name).doesNotContain("ArbeitStatus.values()").doesNotContain("List.of(ArbeitStatus")
                    .doesNotContainPattern("isAfter\\([^)]*heute").doesNotContainPattern("heute[^;]*isAfter\\(")
                    .doesNotContainPattern("isBefore\\([^)]*heute");
        }
        // Ein einziger Aktualisierungsweg: Die Statistik rechts wird nur in datenGeaendert und beim Schließen des Formulars gezeigt.
        String termine = code(UI.resolve("TermineAnsicht.java"));
        assertThat(termine.split("statistikZeigen\\(\\);", -1).length - 1).as("statistikZeigen()-Aufrufe").isEqualTo(2);
        assertThat(termine).doesNotContain("neuLaden(");
    }

    @Test
    void dasInfoSymbolStehtNurInDerTippZeileUnterEinerTabelle() throws IOException {
        // ⓘ nur dort (InfoHinweis.tippZeile) und beim Zitat des Tages; sonst nirgends mitten in einer Seite, auch nicht an der Prognose-Karte.
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            // Ausnahmen auf ausdrücklichen Wunsch: die Zeile "Aus Stine importieren" in den Optionen und die Hilfe-Links des Imports.
            if (name.equals("InfoHinweis.java") || name.equals("ProfilMenue.java") || name.equals("OptionenAnsicht.java")
                    || name.equals("StineHilfe.java")) {
                continue;
            }
            assertThat(code(datei)).as(name).doesNotContain("Formularbausteine.infoSymbol(").doesNotContain("Formularbausteine.infoZeile(")
                    .doesNotContain("InfoHinweis.symbol(").doesNotContain("InfoHinweis.zeile(");
        }
    }

    @Test
    void meldungenLaufenNurUeberDieZentraleOverlayKomponente() throws IOException {
        // Die Animation (Gleiten) und die Zeiten gibt es genau einmal: in Statusband (Logik in service/MeldungsAblauf).
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            if (name.equals("Statusband.java")) {
                continue;
            }
            // Der Schalter gleitet mit seinem Knopf (150 ms, zentral abschaltbar); mit Meldungen hat er nichts zu tun.
            if (name.equals("SchalterZelle.java")) {
                assertThat(code(datei)).as(name).doesNotContain("MeldungsAblauf").doesNotContain("Statusband");
                continue;
            }
            // Die Schnellnavigation hat ihre eigene kurze Animation der Liste (140/100 ms); Meldungen gibt es nur im Statusband.
            if (name.equals("Navigationsleiste.java")) {
                assertThat(code(datei)).as(name).doesNotContain("MeldungsAblauf").doesNotContain("Statusband");
                continue;
            }
            assertThat(code(datei)).as(name).doesNotContain("TranslateTransition").doesNotContain("setBottom(band")
                    .doesNotContain("MeldungsAblauf");
            if (!name.equals("StudienplanerFx.java")) {
                assertThat(code(datei)).as(name).doesNotContain("Statusband.installieren(");
            }
        }
        String statusband = code(UI.resolve("Statusband.java"));
        assertThat(statusband).contains("TranslateTransition").contains("FadeTransition").contains("MeldungsAblauf")
                .doesNotContain("setFocusTraversable(true)").doesNotContain("requestFocus"); // nimmt nie den Fokus
        // Runde 10 (Anforderung geändert): der Sternenhimmel liegt als unterste Ebene vor dem Layout im selben StackPane
        assertThat(code(UI.resolve("StudienplanerFx.java"))).contains("Statusband.installieren()")
                .contains("new StackPane(himmel, layout").contains("himmel = new SternenHimmel(1280, 820)");
        assertThat(code(UI.resolve("MeldungBox.java"))).doesNotContain("PauseTransition");
    }


    @Test
    void wertungsHilfeIstEinLinkAusDemGemeinsamenBausteinUndKeineTippZeileMehr() throws IOException {
        for (String datei : List.of("ModulbereichAnsicht.java", "ModulAnsicht.java")) {
            assertThat(code(UI.resolve(datei))).as(datei).contains("WertungsHilfeLink.untenAnhaengen(");
        }
        assertThat(code(UI.resolve("PrognoseAnsicht.java"))).contains("WertungsHilfeLink.erstellen(");
        // der Link und "So wird gerechnet" nutzen dieselbe Komponente HilfeLink
        assertThat(code(UI.resolve("WertungsHilfeLink.java"))).contains("HilfeLink.erstellen(").contains("WertungsHilfe.");
        assertThat(code(UI.resolve("PrognoseAnsicht.java"))).contains("HilfeLink.erstellen(PrognoseText.RECHNEN_LINK");
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            String code = code(datei);
            // keine Tipp-Zeile mehr mit dem Wertungs-Text, kein Text-Duplikat in der Oberfläche
            assertThat(code).as(name).doesNotContain("TIPP_BEREICH").doesNotContain("TIPP_MODUL").doesNotContain("Prüfungsordnung")
                    .doesNotContain("Fachspezifischen Bestimmungen").doesNotContain("Fahre mit der Maus");
        }
    }

    @Test
    void proSymbolEineFarbklasseOhneFarbregelAnZebraOderAuswahlzustaenden() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        // genau eine Farbe je Symbol: -aktion-bearbeiten / -aktion-loeschen sind je einmal definiert und je nur in einer Regelgruppe benutzt
        assertThat(css.split("-aktion-bearbeiten: ", -1).length - 1).isEqualTo(1);
        assertThat(css.split("-aktion-loeschen: ", -1).length - 1).isEqualTo(1);
        assertThat(css.split("-fx-text-fill: -aktion-bearbeiten;", -1).length - 1).isEqualTo(1);
        assertThat(css.split("-fx-text-fill: -aktion-loeschen;", -1).length - 1).isEqualTo(1);
        // keine Regel für die Symbole hängt an Zebra (odd/even) oder Auswahl (selected)
        for (String regel : css.split("[}]")) {
            int klammer = regel.indexOf('{');
            String auswahl = klammer < 0 ? "" : regel.substring(0, klammer);
            if (auswahl.contains("symbol-knopf") || auswahl.contains("aktion-")) {
                assertThat(auswahl).as(auswahl).doesNotContain(":odd").doesNotContain(":even").doesNotContain(":selected")
                        .doesNotContain(".table-row-cell").doesNotContain(".table-cell");
            }
        }
        // alle ✎/✕-Knöpfe kommen aus Formularbausteine.symbolKnopf (kein eigener Stil an den Knöpfen)
        for (Path datei : dateien()) {
            String code = code(datei);
            if (code.contains("symbolKnopf(") && !datei.getFileName().toString().equals("Formularbausteine.java")) {
                assertThat(code).as(datei.getFileName().toString()).doesNotContain("-aktion-").doesNotContain("#C62828");
            }
        }
    }
    @Test
    void dropdownsInTabellenzellenGehenUeberDenEinenBausteinUndDieNichtGesetztFaelleSindWeg() throws IOException {
        // Ein ComboBox als Zellen-Grafik nur über Formularbausteine.zellenAuswahl (eine kompakte Klasse, passende Zeilenhöhe).
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            String code = code(datei);
            if (!name.equals("Formularbausteine.java") && (code.contains("extends TableCell") || code.contains("new TableCell<>()"))) {
                assertThat(code).as(name).doesNotContain("setGraphic(box)");
            }
            assertThat(code).as(name).doesNotContain("isWertungGesetzt").doesNotContain("wertungGesetzt")
                    .doesNotContain("Nicht festgelegt").doesNotContain("ohneWertungNamen");
        }
        assertThat(code(UI.resolve("PrognoseAnsicht.java"))).contains("Formularbausteine.zellenAuswahl(");
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        assertThat(css).contains(".zellen-auswahl").contains(".auswahl-tabelle .table-row-cell").contains(".table-cell.auswahl-zelle");
    }

    @Test
    void dieFarbenDerEinsaetzeTabelleStehenAlsKonstantenInDerCssDateiOhneWeisseSchrift() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        // gedämpfte Töne: Orange = früher und offen, Blau = aktuell, Grau = anderer gewählter Monat
        // Runde 10 (Anforderung geändert): dunkles Design, die Konstanten haben dunkle Töne (Schrift darauf hell)
        assertThat(css).contains("-gruppe-frueher-grund: #3D2E14").contains("-gruppe-frueher-text: #FFC46B")
                .contains("-monat-frueher-grund: #2E2412").contains("-gruppe-aktuell-grund: #15324A")
                .contains("-gruppe-aktuell-text: #8FD3FF").contains("-monat-aktuell-grund: #142A3D")
                .contains("-gruppe-gewaehlt-grund: #2A2848").contains("-gruppe-gewaehlt-text: #C9C3E0")
                .contains("-monat-gewaehlt-grund: #232142").contains("-tabelle-linie: #3A3460")
                .contains("-zeilen-linie: #2A2450").contains("-zeile-hover: #221D40").contains("-zeile-auswahl: #24415F");
        int von = css.indexOf("/* ---------- Einsätze-Tabelle");
        String block = css.substring(von, css.indexOf("/* Titel einer erledigten Aufgabe", von));
        assertThat(block).doesNotContain("-fx-text-fill: white").doesNotContain("-fx-text-background-color: white");
        // Gruppenkopf, Trennzeile und Monatszeile sind Hintergrundebenen mit Insets (nichts verschiebt sich)
        assertThat(block).contains("-fx-background-insets");
    }

    @Test
    void dieHierarchieGruppenkopfMonatszeileDatenzeileBleibtErhaltenUndDieTexteHabenKontrast() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        // Runde 10 (Anforderung geändert): dunkles Design, die Stufen gehen von der dunklen Datenzeile (-token-flaeche) nach oben heller
        double daten = leuchtdichte(farbe(css, "-token-flaeche"));
        double zelltext = leuchtdichte(farbe(css, "-token-text"));
        for (String art : new String[] {"frueher", "aktuell", "gewaehlt"}) {
            double kopf = leuchtdichte(farbe(css, "-gruppe-" + art + "-grund"));
            double monat = leuchtdichte(farbe(css, "-monat-" + art + "-grund"));
            // Gruppenkopf heller als Monatszeile, diese heller als die dunkle Datenzeile
            assertThat(kopf).as("Kopf heller als Monatszeile: " + art).isGreaterThan(monat);
            assertThat(monat).as("Monatszeile heller als Datenzeile: " + art).isGreaterThan(daten);
            // Kontrast mindestens 4,5 : 1: Kopftext auf dem Kopf, Zelltext (-token-text) auf der Monatszeile
            assertThat(kontrast(leuchtdichte(farbe(css, "-gruppe-" + art + "-text")), kopf)).as("Kopftext " + art)
                    .isGreaterThanOrEqualTo(4.5);
            assertThat(kontrast(zelltext, monat)).as("Zelltext " + art).isGreaterThanOrEqualTo(4.5);
        }
    }

    private static int farbe(String css, String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(name) + ": #([0-9A-Fa-f]{6})")
                .matcher(css);
        assertThat(m.find()).as(name).isTrue();
        return Integer.parseInt(m.group(1), 16);
    }

    private static double leuchtdichte(int rgb) {
        double[] k = {(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0};
        for (int i = 0; i < 3; i++) {
            k[i] = k[i] <= 0.03928 ? k[i] / 12.92 : Math.pow((k[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * k[0] + 0.7152 * k[1] + 0.0722 * k[2];
    }

    private static double kontrast(double a, double b) {
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    @Test
    void derGruppenkopfTextGehoertDerZeileUndBeginntInDerSpalteNachDerWarnspalte() throws IOException {
        String ansicht = Files.readString(Path.of("src", "main", "java", "de", "studienplaner", "ui", "TermineAnsicht.java"));
        // kein Text mehr in der ⚠-Zelle; der Text wird in der Zeile ab der Breite der ersten Spalte gezeichnet
        assertThat(ansicht).doesNotContain("kopfZeigen").contains("kopfText.resizeRelocate(x, 0, kopfText.prefWidth(-1)")
                .contains("getTableView().getColumns().get(0).getWidth()");
        // die Monatszeile heißt nur Lohn bzw. Gehalt; der volle Name steht im Tooltip
        String service = Files.readString(Path.of("src", "main", "java", "de", "studienplaner", "service", "JobService.java"));
        assertThat(service).contains("(gehalt ? \"Gehalt\" : \"Lohn\"), null, null, istMinuten");
        assertThat(ansicht).contains("z.monatsName() + \"\\n\"");
    }

    @Test
    void esGibtKeineFarbigenSeitenbalkenAnDenZeilenDerEinsaetzeTabelle() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        int von = css.indexOf("/* ---------- Einsätze-Tabelle");
        String block = css.substring(von, css.indexOf("/* Titel einer erledigten Aufgabe", von));
        // Der Status steht im Status-Symbol; die Gruppenfarben sind flächig. Kein Streifen, keine zusätzliche Hintergrundebene links.
        assertThat(block).doesNotContain("streifen").doesNotContain("monat-erhalten").doesNotContain("monat-fertig");
        assertThat(block).doesNotContainPattern("-fx-background-insets:[^;]*\\d+ \\d+ \\d+ [1-9]\\d*;").doesNotContain("0 0 0 3");
        String ansicht = Files.readString(Path.of("src", "main", "java", "de", "studienplaner", "ui", "TermineAnsicht.java"));
        assertThat(ansicht).doesNotContain("monat-erhalten").doesNotContain("monat-fertig");
    }

    @Test
    void dieDreiEbenenDerEinsaetzeTabelleHabenEigeneCssKlassenMitFesterHoehe() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        assertThat(css).contains(".table-row-cell.kopf-zeile {").contains(".table-row-cell.monats-zeile {")
                .contains(".table-row-cell.daten-zeile,").contains(".table-row-cell.trenn-zeile {");
        for (String regel : new String[]{"kopf-zeile {", "monats-zeile {", "daten-zeile,", "trenn-zeile {"}) {
            int start = css.indexOf(".table-row-cell." + regel);
            String koerper = css.substring(start, css.indexOf('}', start));
            assertThat(koerper).as(regel).contains("-fx-pref-height").contains("-fx-min-height").contains("-fx-max-height");
        }
        // Keine Zebra-Streifen: auch die geraden und ungeraden Datenzeilen sind weiß
        assertThat(css).contains(".daten-zeile:odd,").contains(".daten-zeile:even");
    }

    @Test
    void dieEinsaetzeAnsichtUndIhreZeilenFabrikenSetzenKeineEigenenStileFuerSchriftFarbeOderHoehe() throws IOException {
        for (String datei : new String[]{"TermineAnsicht.java", "StundenkontoAnsicht.java", "StundenkontoKarte.java",
                "StundenkontoDiagramm.java"}) {
            Path pfad = Path.of("src", "main", "java", "de", "studienplaner", "ui", datei);
            if (!Files.exists(pfad)) {
                continue;
            }
            String quelltext = Files.readString(pfad);
            assertThat(quelltext).as(datei).doesNotContainPattern("setStyle\\([^;]*(font|background|height|text-fill)");
        }
    }

    @Test
    void kalenderFormularHatKeinSetStyleUndKeinHex() throws IOException {
        assertThat(code(UI.resolve("KalenderFormular.java"))).doesNotContain("setStyle(").doesNotContainPattern("#[0-9A-Fa-f]{6}");
    }

    @Test
    void reineEinAusEinstellungenSindSchalterKeineComboBoxUndKeinHaken() throws IOException {
        // Jede Option mit nur 1 und 0 ist ein Schalter; die Optionen-Seite baut sie nur als SchalterZelle.
        for (de.studienplaner.service.Option option : de.studienplaner.service.Option.values()) {
            assertThat(option.istSchalter()).as(option.name()).isEqualTo(option.getErlaubt().equals(List.of(1, 0)));
        }
        String optionen = code(UI.resolve("OptionenAnsicht.java"));
        assertThat(optionen).contains("option.istSchalter() ? schalterFuer(option)").contains("new SchalterZelle()");
        // keine ComboBox, die nur Ein/Aus (An/Aus, Ja/Nein) anbietet
        for (Path datei : dateien()) {
            String code = code(datei);
            assertThat(code).as(datei.getFileName().toString()).doesNotContain("ComboBox<Boolean>")
                    .doesNotContainPattern("getItems\\(\\)\\.(setAll|addAll)\\(\\s*\"(Ein|An)\",\\s*\"Aus\"")
                    .doesNotContainPattern("getItems\\(\\)\\.(setAll|addAll)\\(\\s*\"Ja\",\\s*\"Nein\"");
        }
        // Einstellungen und Formular-Schalter sind keine CheckBox mehr: Haken bleiben nur in Tabellen und Listen
        // IcsImportAnsicht: Haken der Tabellenspalte "Anwesenheitspflicht" (Block C4)
        Set<String> hakenErlaubt = Set.of("HakenSpalte.java", "ImportVorschauAnsicht.java", "KlausurTerminImportAnsicht.java",
                "Formularbausteine.java", "Leerklick.java", "IcsImportAnsicht.java");
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            if (!hakenErlaubt.contains(name)) {
                assertThat(code(datei)).as(name).doesNotContain("new CheckBox(");
            }
        }
        // der Schalter selbst: Farben und Maße nur in der CSS-Datei
        assertThat(code(UI.resolve("SchalterZelle.java"))).doesNotContain("setStyle(").doesNotContain("-fx-").doesNotContain("Color.")
                .doesNotContain("new Tooltip(");
    }

    @Test
    void keineComboBoxHatEinenPromptTextSieHatenPlatzhalterAuswahl() throws IOException {
        try (var dateien = Files.list(UI)) {
            // Formularbausteine setzt den Prompt-Text selbst (platzhalterAuswahl, auswahlFuellen); überall sonst nie.
            for (Path datei : dateien.filter(p -> p.toString().endsWith(".java") && !p.endsWith("Formularbausteine.java")).toList()) {
                assertThat(code(datei)).as(datei.getFileName().toString())
                        .doesNotContainPattern("(?i)(auswahl|box|abschluss)\\w*\\.setPromptText\\(");
            }
        }
    }

    @Test
    void symbolKnoepfeBekommenIhreFarbeNurAusDerCssDatei() throws IOException {
        String bausteine = Files.readString(Path.of("src", "main", "java", "de", "studienplaner", "ui",
                "Formularbausteine.java"));
        int start = bausteine.indexOf("static Button symbolKnopf(");
        String methode = bausteine.substring(start, bausteine.indexOf("return knopf;", start));
        assertThat(methode).doesNotContain("setStyle").doesNotContain("text-fill").doesNotContain("#");
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        assertThat(css).contains(".symbol-knopf.aktion-loeschen").contains(".symbol-knopf.aktion-bearbeiten")
                // Runde 10 (Anforderung geändert): dunkles Design, helle Symbolfarben auf dunkler Fläche
                .contains("-aktion-loeschen: #F5A19B").contains("-aktion-bearbeiten: #C9C3E0");
    }

    @Test
    void jedeTabelleMitWarnspalteOrdnetIhreSpaltenUeberDenZentralenBaustein() throws IOException {
        // ausrichten (auch aus spaltenBreiten) ruft TabellenAufbau.ordnen: ⚠ steht dann immer links, Aktionen rechts.
        for (Path datei : dateien()) {
            String quelltext = text(datei);
            String name = datei.getFileName().toString();
            if (name.equals("Formularbausteine.java") || name.equals("TabellenAufbau.java")) {
                continue;
            }
            boolean hatWarnspalte = quelltext.contains("warnSpalte(") || quelltext.contains("warnSpalteMitFeld(");
            if (hatWarnspalte && quelltext.contains("new TableView")) {
                assertThat(quelltext.contains("ausrichten(") || quelltext.contains("spaltenBreiten(")
                        || quelltext.contains("TabellenAufbau.ordnen("))
                        .as(name + " hat eine Warnspalte und muss die Spalten ordnen").isTrue();
            }
        }
    }

    @Test
    void ausrichtenOrdnetDieSpalten() throws IOException {
        String bausteine = text(UI.resolve("Formularbausteine.java"));
        int start = bausteine.indexOf("static void ausrichten(");
        assertThat(start).isPositive();
        assertThat(bausteine.substring(start, start + 400)).contains("TabellenAufbau.ordnen(tabelle)");
    }

    @Test
    void warnspalteUndAktionsspalteMeldenIhreRolle() throws IOException {
        String bausteine = text(UI.resolve("Formularbausteine.java"));
        assertThat(bausteine).contains("TabellenAufbau.rolleSetzen(spalte, TabellenAufbau.Rolle.WARNUNG)")
                .contains("TabellenAufbau.rolleSetzen(spalte, TabellenAufbau.Rolle.AKTION)");
    }

    @Test
    void keineTabelleBautDieWarnspalteNachDenAktionen() throws IOException {
        // Die Einsatz- und die Job-Profil-Tabelle fügten ⚠ früher hinten an; jetzt steht es vor allen Inhaltsspalten.
        for (String datei : List.of("TermineAnsicht.java", "JobsAnsicht.java")) {
            String quelltext = text(UI.resolve(datei));
            int warn = Math.max(quelltext.indexOf("getColumns().add(warnSpalte())"),
                    quelltext.indexOf("getColumns().add(Formularbausteine.warnSpalteMitFeld"));
            int inhalt = quelltext.indexOf("getColumns().addAll(");
            assertThat(warn).as(datei).isPositive();
            assertThat(warn).as(datei + ": ⚠ vor den Inhaltsspalten").isLessThan(inhalt);
        }
    }

    // ---------- Pflichtfelder, Platzhalter, Beschriftungen ----------

    @Test
    void keineBeschriftungTraegtEinenStern() throws IOException {
        // Pflichtfelder sind nicht markiert; "Speichern" ist gesperrt, bis sie gefüllt sind (Tooltip nennt die fehlenden).
        java.util.regex.Pattern stern = java.util.regex.Pattern.compile("[\\w)] \\*\"");
        for (Path datei : dateien()) {
            assertThat(stern.matcher(text(datei)).find()).as(datei.getFileName() + " enthält eine Beschriftung mit Stern")
                    .isFalse();
        }
    }

    @Test
    void optionaleFelderHabenGenauDenPlatzhalterOptional() throws IOException {
        java.util.regex.Pattern prompt = java.util.regex.Pattern.compile("setPromptText\\(\"(optional[^\"]*|leer =[^\"]*)\"\\)");
        for (Path datei : dateien()) {
            java.util.regex.Matcher treffer = prompt.matcher(text(datei));
            while (treffer.find()) {
                assertThat(treffer.group(1)).as(datei.getFileName() + ": Platzhalter optionaler Felder").isEqualTo("optional");
            }
        }
    }

    @Test
    void pflichtfelderTragenNieDenPlatzhalterOptional() throws IOException {
        // Arbeitgeber ist Pflicht (Job-Profil und neues Job-Profil im Einsatz-Formular).
        for (String datei : List.of("JobFormular.java", "EinsatzFormular.java")) {
            String quelltext = text(UI.resolve(datei));
            assertThat(quelltext).as(datei).doesNotContain("arbeitgeber.setPromptText(\"optional\")")
                    .doesNotContain("nArbeitgeber.setPromptText(\"optional\")");
        }
    }

    @Test
    void beschriftungenKommenAusDerZentralenFabrikUndBleibenBeiGesperrtenFeldernDunkel() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"), StandardCharsets.UTF_8);
        assertThat(css).contains(".form-beschriftung:disabled").contains(".ueberschrift").contains(".abschnittskopf-text");
        assertThat(text(UI.resolve("Formularbausteine.java"))).contains("static Label beschriftung(String text)")
                .contains("getStyleClass().add(\"form-beschriftung\")");
        // Die Frage über Von und Bis ist keine fette Überschrift mehr, und gesperrt werden nur Eingabefelder.
        String kalender = text(UI.resolve("KalenderFormular.java"));
        assertThat(kalender).doesNotContain("sperrGrund(zeitraumHuelle").doesNotContain("sperrGrund(zeitraumBox")
                .doesNotContain("label.setStyle(\"-fx-font-weight: bold;\")");
        // Keine Feldbeschriftung wird mehr einzeln gestylt.
        for (String datei : List.of("KalenderFormular.java", "EinsatzFormular.java", "JobFormular.java",
                "MonatsStatusFormular.java", "ProfilFormular.java", "VersuchFormular.java")) {
            String quelltext = text(UI.resolve(datei));
            assertThat(quelltext).as(datei).doesNotContain("beschriftung.setStyle(");
        }
    }

    @Test
    void aufDerSeiteArbeitSagtKeinTextTermin() throws IOException {
        // Begriffe: "Einsatz" und "Job-Profil" (kein "Termin" in sichtbaren Texten der Seite Arbeit).
        java.util.regex.Pattern text = java.util.regex.Pattern.compile("\"[^\"\\n]*\\bTermin[^\"\\n]*\"");
        for (String datei : List.of("TermineAnsicht.java", "TerminZellBearbeitung.java", "EinsatzFormular.java",
                "JobsAnsicht.java", "JobFormular.java", "MonatsStatusFormular.java", "TrackerStatistikFelder.java",
                "EinsatzLoeschen.java", "JobTrackerAnsicht.java")) {
            java.util.regex.Matcher treffer = text.matcher(code(UI.resolve(datei)));
            assertThat(treffer.find()).as(datei + " enthält den Text " + (treffer.find(0) ? treffer.group() : "")).isFalse();
        }
    }

    // ---------- Rückfrage bei ungespeicherten Änderungen ----------

    @Test
    void esGibtGenauEinenDialogAenderungenSpeichern() throws IOException {
        java.util.regex.Pattern frage = java.util.regex.Pattern.compile("\"[^\"\\n]*Änderungen speichern[^\"\\n]*\"");
        for (Path datei : dateien()) {
            if (datei.getFileName().toString().equals("AenderungenDialog.java")) {
                continue;
            }
            assertThat(frage.matcher(code(datei)).find()).as(datei.getFileName() + " baut eine eigene Frage").isFalse();
        }
        assertThat(text(UI.resolve("AenderungenDialog.java"))).contains("\"Speichern\"").contains("\"Verwerfen\"")
                .contains("\"Abbrechen\"");
    }

    @Test
    void nurDieErlaubtenKlassenBauenEinenAlert() throws IOException {
        Set<String> erlaubt = Set.of("AenderungenDialog.java", "Formularbausteine.java", "EinsatzLoeschen.java", "EntwurfDialoge.java",
                "LagenDialog.java", "BeginnZurueckDialog.java", "DatenOrdnerDialog.java");
        for (Path datei : dateien()) {
            if (!erlaubt.contains(datei.getFileName().toString())) {
                assertThat(text(datei)).as(datei.getFileName().toString()).doesNotContain("new Alert(");
            }
        }
    }

    /** Runde 15: kein Fenster öffnet mit der Windows-Leiste; Nebenfenster über FensterRahmen, Dialoge über Formularbausteine.stylen. */
    @Test
    void keinFensterOeffnetDekoriert() throws IOException {
        Set<String> eigenerStil = Set.of("FensterRahmen.java", "StudienplanerFx.java", "StartAnimation.java");
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            String code = text(datei);
            if (code.contains("new Stage(")) {
                assertThat(code).as(name + ": Nebenfenster ohne FensterRahmen").contains("FensterRahmen.einrichten(");
            }
            if (code.contains("new Alert(") || code.contains("new Dialog<") || code.contains("ChoiceDialog<") || code.contains("TextInputDialog")) {
                assertThat(code.contains("stylen(") || code.contains("frageAufbauen(")).as(name + ": Dialog ohne Formularbausteine.stylen").isTrue();
            }
            if (!eigenerStil.contains(name)) {
                assertThat(code).as(name + " setzt selbst einen Fensterstil").doesNotContain("initStyle(");
            }
        }
        assertThat(text(UI.resolve("Formularbausteine.java"))).contains("FensterRahmen.einrichten(pane)");
    }

    @Test
    void dieFrageNachAenderungenWirdNurUeberFormularAuswahlGestellt() throws IOException {
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            if (!name.equals("FormularAuswahl.java")) {
                assertThat(text(datei)).as(name).doesNotContain("AenderungenDialog.fragen(");
            }
        }
    }

    @Test
    void jedeKlasseFormularKannAenderungenMelden() throws IOException {
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            if (name.endsWith("Formular.java")) {
                assertThat(text(datei)).as(name + " braucht hatAenderungen()").contains("hatAenderungen()");
            }
        }
    }

    @Test
    void dieWeicheGestaltungNutztTokensUndDieKlassenFuerReiterKnoepfeUndEingabefelderExistieren() throws IOException {
        String css = text(Path.of("src/main/resources/studienplaner.css"));
        // Tokens: Oberflächenfarben stehen EINMAL im .root.
        // Runde 10 (Anforderung geändert): dunkles Design, die Tokens haben dunkle Werte (Akzent Cyan)
        for (String token : List.of("-token-flaeche: #17132F", "-token-rand: #3A3460", "-token-linie: #2C2650",
                "-token-hover: #2A2450", "-token-aktiv-grund: #173C48", "-token-aktiv-text: #7FEAF5",
                "-token-fokus: #5EE6F2", "-token-feld-rand: #4A4373", "-token-knopf-hover: #2E2856",
                "-token-knopf-gedrueckt: #3A3368")) {
            assertThat(css).contains(token);
            assertThat(css.indexOf(token)).isEqualTo(css.lastIndexOf(token));
        }
        // Radien: nur die Werte der Tokens (klein 6, mittel 8, 10, groß 12, 16, Pille 18) und ihre inneren Schichten.
        java.util.Set<String> erlaubt = java.util.Set.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "10", "11", "12", "16",
                "18", "20", "64"); // Runde 10 (Anforderung geändert): 64 = großer Profilkreis (128 px) auf „Profil bearbeiten“
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("-fx-(?:background|border)-radius:\s*([^;]+);").matcher(css);
        while (m.find()) {
            for (String zahl : m.group(1).trim().split("[ ,]+")) {
                assertThat(erlaubt).as("Radius in: " + m.group(0)).contains(zahl);
            }
        }
        // Karten 12, Popover und Tooltips 8, Pillen 18.
        for (String regel : List.of(".karte {", ".konto-karte {", ".meldung-karte {")) {
            String block = css.substring(css.indexOf(regel), css.indexOf('}', css.indexOf(regel)));
            assertThat(block).as(regel).contains("-fx-background-radius: 12");
        }
        assertThat(css.substring(css.indexOf(".rechnen-popover {"), css.indexOf('}', css.indexOf(".rechnen-popover {"))))
                .contains("-fx-background-radius: 8");
        assertThat(css.substring(css.indexOf(".tooltip {"), css.indexOf('}', css.indexOf(".tooltip {"))))
                .contains("-fx-background-radius: 8");
        // Reiter, Knöpfe und Eingabefelder.
        String reiter = css.substring(css.indexOf(".reiter-knopf {"), css.indexOf('}', css.indexOf(".reiter-knopf {")));
        assertThat(reiter).contains("-fx-background-radius: 18").contains("-fx-padding: 2 6 2 6");
        assertThat(css).contains(".reiter-knopf:selected").contains(".button:hover").contains(".button:armed")
                .contains(".button:disabled").contains(".button.hauptknopf").contains(".text-input {")
                .contains(".combo-box-base {");
        String knopf = css.substring(css.indexOf(".button {"), css.indexOf('}', css.indexOf(".button {")));
        assertThat(knopf).contains("-fx-background-radius: 8, 7").contains("-token-feld-rand");
        // Keine Größen: Knöpfe, Felder und Dropdowns behalten Höhe und Abstände (Zellen-Dropdowns bleiben vollständig sichtbar).
        for (String regel : List.of(".button {", ".text-input {", ".combo-box-base {", ".combo-box-base > .arrow-button {")) {
            String block = css.substring(css.indexOf(regel), css.indexOf('}', css.indexOf(regel)));
            assertThat(block).as(regel).doesNotContain("-fx-padding").doesNotContain("-fx-pref-height")
                    .doesNotContain("-fx-min-height").doesNotContain("-fx-font-size");
        }
        // Die Klassen werden benutzt.
        for (String datei : List.of("JobTrackerAnsicht.java", "PrognoseAnsicht.java", "KalenderAnsicht.java")) {
            assertThat(text(UI.resolve(datei))).as(datei).contains("\"reiter-knopf\"");
        }
        assertThat(text(UI.resolve("Formularbausteine.java"))).contains("\"hauptknopf\"");
    }

    @Test
    void dasStylesheetLaesstSichOhneFehlerLesen() throws Exception {
        // Der JavaFX-Parser meldet unbekannte Werte und Tippfehler (z. B. in den neuen Tokens und Klassen) als Fehler.
        javafx.css.CssParser parser = new javafx.css.CssParser();
        javafx.css.Stylesheet blatt = parser.parse(Path.of("src/main/resources/studienplaner.css").toUri().toURL());
        assertThat(blatt.getRules()).isNotEmpty();
        assertThat(javafx.css.CssParser.errorsProperty()).as("CSS-Fehler").isEmpty();
    }

    /** Relative Helligkeit einer Farbe #RRGGBB (0 = schwarz, 1 = weiß), nach WCAG. */
    private static double helligkeit(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        double[] c = {(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0};
        for (int i = 0; i < 3; i++) {
            c[i] = c[i] <= 0.03928 ? c[i] / 12.92 : Math.pow((c[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    @Test
    void weisseSchriftStehtInKeinerTabelleAufHellemGrund() throws IOException {
        String css = text(Path.of("src/main/resources/studienplaner.css"));
        var regel = java.util.regex.Pattern.compile("([^{}]+)\\{([^}]*)\\}").matcher(css);
        var weiss = java.util.regex.Pattern.compile("-fx-text-(fill|background-color)\\s*:\\s*(white|#fff(fff)?)\\s*[;}]",
                java.util.regex.Pattern.CASE_INSENSITIVE);
        var farbe = java.util.regex.Pattern.compile("#[0-9A-Fa-f]{6}");
        while (regel.find()) {
            String koerper = regel.group(2);
            if (!weiss.matcher(koerper).find()) {
                continue;
            }
            // Jede Regel mit weißer Schrift hat einen dunklen Hintergrund (alle Ebenen dunkel genug für 4,5 : 1 mit Weiß).
            var grund = java.util.regex.Pattern.compile("-fx-background-color\\s*:\\s*([^;]+)").matcher(koerper);
            assertThat(grund.find()).as(regel.group(1).trim() + ": weiße Schrift ohne eigenen Hintergrund").isTrue();
            var farben = farbe.matcher(grund.group(1));
            int anzahl = 0;
            while (farben.find()) {
                anzahl++;
                assertThat(helligkeit(farben.group())).as(regel.group(1).trim() + " " + farben.group()).isLessThan(0.18);
            }
            assertThat(anzahl).as(regel.group(1).trim()).isGreaterThan(0);
        }
        // Zeilen und Zellen der Tabellen setzen im Code nie weiße Schrift.
        for (Path datei : dateien()) {
            String quelle = code(datei);
            String name = datei.getFileName().toString();
            if (name.endsWith("Ansicht.java") && (quelle.contains("TableRow") || quelle.contains("TableCell"))) {
                assertThat(java.util.regex.Pattern.compile("(?i)text-(fill|background-color):\\s*(white|#fff)").matcher(quelle)
                        .find()).as(name + ": weiße Schrift im Zeilenstil").isFalse();
            }
        }
    }

    @Test
    void dieAuswahlEinerTabellenzeileIstHellblauMitDunklerSchrift() throws IOException {
        String css = text(Path.of("src/main/resources/studienplaner.css")).replace("\r\n", "\n");
        assertThat(css).contains("-fx-selection-bar: -zeile-auswahl;");
        assertThat(css).contains(".table-row-cell:filled:selected .table-cell {\n    -fx-text-fill: -token-text;");
        assertThat(css).contains(".table-row-cell:filled:selected .table-cell.bearbeitbar:hover");
        // Runde 10 (Anforderung geändert): dunkles Design, Auswahl dunkelblau mit heller Schrift; geprüft wird der Kontrast aus den Tokens
        assertThat(kontrast(leuchtdichte(farbe(css, "-token-text")), leuchtdichte(farbe(css, "-zeile-auswahl"))))
                .isGreaterThanOrEqualTo(4.5);
        assertThat(text(UI.resolve("KlausurAnsicht.java"))).doesNotContain("#0096C9");
    }

    @Test
    void dieVoraussetzungenHabenKeineEigenenStileUndKeineEigeneLogikUndZentraleTexte() throws IOException {
        String felder = code(UI.resolve("VoraussetzungenFelder.java"));
        assertThat(felder).doesNotContain("setStyle(").doesNotContain("-fx-").doesNotContain("Color.web");
        // Die Regeln (Selbstverweis, Doppelte, Schwelle) stehen im Service; die Oberfläche zeigt nur und fragt ihn.
        assertThat(felder).contains("Voraussetzungen.MAX_CP").contains("VoraussetzungText.").doesNotContain("\"Gruppe hinzufügen\"")
                .doesNotContain("\"Setzt voraus:\"").doesNotContain("\"Modul hinzufügen\"");
        String ansicht = code(UI.resolve("ModulAnsicht.java"));
        assertThat(ansicht).contains("new VoraussetzungenFelder(").contains("voraussetzungen.eingabe()")
                .contains("voraussetzungen.stand()").contains("VoraussetzungText.loeschenHinweis(");
        String css = text(Path.of("src/main/resources/studienplaner.css"));
        assertThat(css).doesNotContain(".voraussetzung-gruppe").contains(".voraussetzung-chip").contains(".voraussetzung-chip-x")
                .doesNotContain(".voraussetzung-und").doesNotContain(".voraussetzung-oder");
        // Die reine Regelklasse kennt weder JavaFX noch die Datenbank.
        String regeln = text(Path.of("src/main/java/de/studienplaner/service/Voraussetzungen.java"));
        assertThat(regeln).doesNotContain("javafx").doesNotContain("Repository").doesNotContain("jakarta");
        // Das Panel zeigt die Voraussetzungen über den zentralen Text.
        assertThat(code(UI.resolve("PanelInhalte.java"))).contains("VoraussetzungText.PANEL_ZEILE");
    }

    @Test
    void keinTextliteralNenntDiePunkteMitCpLpEctsOderCreditsAusserInDerLeistungseinheit() throws IOException {
        // Die Bezeichnung der Punkte (LP, CP, ECTS, Credits) steht nur in Leistungseinheit; sonst Vorlagen mit {LP} oder
        // Leistungseinheit.name(). Bezeichner, Kommentare und Datenbankspalten bleiben unberührt (nur Textliterale zählen).
        var wort = java.util.regex.Pattern.compile("\\b(CP|ECTS|Credits?)\\b|(?<!\\{)\\bLP\\b(?!\\})");
        var literal = java.util.regex.Pattern.compile("\"(?:[^\"\\\\\\n]|\\\\.)*\"");
        try (var dateien = java.nio.file.Files.walk(Path.of("src/main"))) {
            for (Path datei : dateien.filter(p -> p.toString().endsWith(".java")).toList()) {
                String name = datei.getFileName().toString();
                if (name.equals("Leistungseinheit.java")) {
                    continue;
                }
                var treffer = literal.matcher(code(datei));
                while (treffer.find()) {
                    assertThat(wort.matcher(treffer.group()).find()).as(name + ": " + treffer.group()).isFalse();
                }
            }
        }
    }

    @Test
    void keineKonstanteSetztDieBezeichnungDerPunkteBeimLadenDerKlasseEin() throws IOException {
        // Runde 11 (Befund 13): static final mit Leistungseinheit.text/name wird einmal gebildet; ein Profil mit CP sähe dort LP.
        var konstante = java.util.regex.Pattern.compile("static final [^;(]*=[^;]*Leistungseinheit\\.(text|name)\\(");
        try (var dateien = java.nio.file.Files.walk(Path.of("src/main"))) {
            for (Path datei : dateien.filter(p -> p.toString().endsWith(".java")).toList()) {
                var treffer = konstante.matcher(code(datei));
                assertThat(treffer.find() ? treffer.group() : null).as(datei.getFileName().toString()).isNull();
            }
        }
    }

    @Test
    void dieImportVorschauAendertNurDieAuswahlUndRechnetNichts() throws IOException {
        String seite = code(UI.resolve("ImportVorschauAnsicht.java"));
        assertThat(seite).doesNotContain("setStyle(").doesNotContain("Repository").doesNotContain("ImportService")
                .doesNotContain("ModulService").doesNotContain("new Tooltip(").doesNotContain("javafx.concurrent");
        assertThat(seite).contains("ImportAuswahl").contains("vorschau.paket(auswahl)").contains("Verlassbar").contains("ImportFuss");
        // Alle sichtbaren Texte der Seite kommen aus ImportText: kein eigenes Satz-Literal in der Seite
        var literal = java.util.regex.Pattern.compile("\"(?:[^\"\\\\\\n]|\\\\.)*\"").matcher(seite);
        while (literal.find()) {
            assertThat(literal.group()).as("Text gehört nach ImportText").doesNotContain(" ");
        }
    }

    @Test
    void derImportAblaufLaeuftImHintergrundHatKeinenStilUndKeineEigenenTexteOderDialoge() throws IOException {
        String ablauf = code(UI.resolve("ImportAblauf.java"));
        assertThat(ablauf).doesNotContain("setStyle(").doesNotContain("new Alert(").doesNotContain("new Thread(")
                .doesNotContain("Platform.runLater").doesNotContain("Repository").doesNotContain("new Tooltip(");
        assertThat(ablauf).contains("implements Verlassbar").contains("HintergrundArbeit.starten(").contains("Formularbausteine.bestaetigen(")
                .contains("Statusband.zeigen(").contains("new StatusKarte(").contains("EinleseZustand");
        assertThat(code(UI.resolve("StatusKarte.java"))).doesNotContain("setStyle(").doesNotContain("new Tooltip(")
                .doesNotContain("Platform.runLater");
        var literal = java.util.regex.Pattern.compile("\"(?:[^\"\\\\\\n]|\\\\.)*\"").matcher(ablauf);
        while (literal.find()) {
            assertThat(literal.group()).as("Text gehört nach ImportText").doesNotContain(" ");
        }
        // Der Import läuft über den Service, den das Hauptfenster übergibt; Lesen und Importieren nie im UI-Thread
        assertThat(code(UI.resolve("StudienplanerFx.java"))).contains("importService::importieren").contains("new ImportAblauf(");
    }

    @Test
    void importTexteNennenDiePunkteNurUeberDieLeistungseinheitUndDieWertungIstImKnopfKurz() throws IOException {
        String texte = code(Path.of("src/main/java/de/studienplaner/service/ImportText.java"));
        assertThat(texte).doesNotContainPattern("\bECTS\b").doesNotContainPattern("\bCP\b").doesNotContain("Credit");
        String wertung = code(UI.resolve("WertungAuswahl.java"));
        assertThat(wertung).contains("knopfText.apply(wert)");
        // Der Leistungskonto-Weg steht in EINEM Wortlaut: der Schritt und das Hilfe-Popover nutzen dieselben Sätze.
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/ImportText.java")))
                .contains("KONTO_ANLEITUNG = \"So findest du dein Leistungskonto: \" + String.join(\" \", HILFE_KONTO_SCHRITTE)");
    }

    @Test
    void derImportLegtDasProfilMitBestaetigtenAngabenAnUndMeineProfileHatZweiEinstiege() throws IOException {
        String ablauf = code(UI.resolve("ImportAblauf.java"));
        assertThat(ablauf).contains("new ProfilFormular(").contains("profilVorschlag()").doesNotContain("Stine-Import");
        // das Profilformular wird wiederverwendet: kein zweites Formular im Import
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/ImportService.java"))).contains("ProfilEingabe")
                .doesNotContain("PROFIL_NAME").doesNotContain("freierProfilName");
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/ImportText.java"))).doesNotContain("Stine-Import\"");
        String fx = code(UI.resolve("StudienplanerFx.java"));
        // Runde 9 (6d, Anforderung geändert): Stine nur noch aus den Einstellungen; „Meine Profile“ ohne Stine
        // Runde 10 (Anforderung geändert): der Rückweg lädt zuerst das offene Profil neu (der Import kann sein Studium anlegen), dann Einstellungen
        assertThat(fx).doesNotContain("zeigeImportAblaufVonProfilen").contains("neuerImportAblauf(this::nachImportZuOptionen)")
                .containsPattern("void nachImportZuOptionen\\(\\) \\{\\s+Long id = aktuellesProfil.getId\\(\\);[^}]+ifPresent\\(this::profilAktualisieren\\);\\s+zeigeOptionen\\(\\);");
        String panel = code(UI.resolve("PanelInhalte.java"));
        assertThat(panel).contains("PanelTexte.PROFIL_MANUELL").doesNotContain("PROFIL_STINE");
        assertThat(code(UI.resolve("ProfilAuswahl.java"))).doesNotContain("Stine");
    }

    @Test
    void dieTippsKommenAusDerTippAuswahlGehenUeberDenWechselwegUndHabenKeinenStil() throws IOException {
        String leiste = code(UI.resolve("Navigationsleiste.java"));
        assertThat(leiste).contains("TippAuswahl").contains("tippAnzeige.beiLink(").contains("this.geheZu.accept(teil.ziel())")
                .contains("tipps.seitenwechsel(aktuell").contains("umschalten(LeistenListe.PROFIL)").contains("tipps.pausieren(")
                .doesNotContain("setStyle(");
        String anzeige = code(UI.resolve("TippAnzeige.java"));
        assertThat(anzeige).doesNotContain("setStyle(").doesNotContain("new Tooltip(").doesNotContain("TooltipFabrik").doesNotContain("Tooltip.install")
                .contains("setFocusTraversable(false)").doesNotContain("setEllipsisString").contains("TextFlow").contains("nav-tipp-link");
        // die Option steht an einer Stelle (Option, OptionenText) und der Fx liest sie über den EinstellungService
        assertThat(code(UI.resolve("StudienplanerFx.java"))).contains("einstellungService.tippsAn(").contains("navigationsleiste::tippsAktualisieren");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".nav-tipp-text {").contains(".nav-tipp-text.nav-tipp-link:hover");
        // Die Diashow wechselt alle 6 Sekunden, fest (keine Option dafür)
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/TippAuswahl.java"))).contains("ANZEIGE_MS = 6_000");
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/Option.java"))).doesNotContain("TIPP_DAUER");
    }

    @Test
    void dieSperreImPlanerKommtAusDemServiceUndDieOberflaecheRechnetNichts() throws IOException {
        // Die Prüfung steht im ModulService (über die reine Klasse Voraussetzungen) und gilt beim Einplanen UND beim Verschieben.
        String service = text(Path.of("src/main/java/de/studienplaner/service/ModulService.java"));
        assertThat(service).contains("pruefeVoraussetzungen(modul, semester);").contains("pruefeVoraussetzungen(modul, nachSemester);")
                .contains("Voraussetzungen.fehlend(").contains("WarnFeld.MODUL").contains("EinplanKandidat");
        // Die Oberfläche fragt nur den Service: keine eigene Voraussetzungslogik in den Seiten.
        for (Path datei : dateien()) {
            String name = datei.getFileName().toString();
            if (!name.equals("VoraussetzungenFelder.java") && !name.equals("ModulAnsicht.java")) {
                assertThat(code(datei)).as(name).doesNotContain("Voraussetzungen.fehlend").doesNotContain("fehlendeVoraussetzungen")
                        .doesNotContain("Planerstand");
            }
        }
        assertThat(code(UI.resolve("PlanerSeite.java"))).contains("einplanKandidaten(").contains("neuMitKandidaten(");
        assertThat(code(UI.resolve("KlausurAnsicht.java"))).contains("einplanKandidaten(");
        // Gesperrte Module: Klasse und Tooltip in der Auswahl, die Optik nur im CSS.
        assertThat(code(UI.resolve("VersuchFormular.java"))).contains("gesperrt-eintrag").doesNotContain("-fx-text-fill: gray");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".gesperrt-eintrag");
    }

    @Test
    void derTextNurInfoKommtInKeinerQuelldateiVor() throws IOException {
        try (var dateien = java.nio.file.Files.walk(Path.of("src/main"))) {
            // Runde 9: die App-Symbole (PNG, ICO) sind Bilder, kein Text
            for (Path datei : dateien.filter(java.nio.file.Files::isRegularFile)
                    .filter(d -> !d.toString().endsWith(".png") && !d.toString().endsWith(".ico")
                            && !d.toString().endsWith(".jpg")).toList()) { // Runde 10 (Anforderung geändert): Bilder der Startanimation
                assertThat(text(datei)).as(datei.toString()).doesNotContain("nur Info");
            }
        }
    }

    @Test
    void derAufwandsblockHatKeineEigenenStileKeineRechnungUndZentraleTexte() throws IOException {
        String block = text(UI.resolve("AufwandBlock.java"));
        assertThat(block).doesNotContain("setStyle(").doesNotContain("-fx-").doesNotContain("BigDecimal")
                .doesNotContain("Stunden pro CP").doesNotContain("Boss");
        assertThat(block).contains("Aufwandsrechnung.Aufwand").contains("AufwandText.").doesNotContain("Marke").doesNotContain("praesenz");
        // Gerechnet wird nur in der Aufwandsrechnung: Keine Datei der Oberflaeche kennt die Stufenfaktoren oder 28 durch 3.
        for (Path datei : dateien()) {
            assertThat(code(datei)).as(datei.getFileName().toString()).doesNotContain("getStundenProCp").doesNotContain("* 28");
        }
        String css = text(Path.of("src/main/resources/studienplaner.css"));
        assertThat(css).contains(".aufwand-tabelle").doesNotContain(".aufwand-kopf").contains(".aufwand-standard")
                .contains(".aufwand-wert");
    }

    @Test
    void hinzufuegenKnoepfeImPanelStehenInDerFussZeile() throws IOException {
        for (String datei : List.of("PanelInhalte.java", "TrackerStatistikFelder.java")) {
            String text = text(UI.resolve(datei));
            assertThat(text).as(datei).doesNotContain("new Button(\"");
        }
        assertThat(text(UI.resolve("PanelInhalte.java"))).contains("PanelFuss.setzen(");
        assertThat(text(UI.resolve("TrackerStatistikFelder.java"))).contains("PanelFuss.setzen(");
        assertThat(text(UI.resolve("StundenkontoAnsicht.java"))).contains("PanelFuss.setzen(box,");
        assertThat(text(UI.resolve("TrackerRechts.java"))).contains("PanelFuss.einbauen(inhalt)");
        String css = text(Path.of("src/main/resources/studienplaner.css"));
        assertThat(css).contains(".panel-fuss").contains(".panel-scroll");
    }

    @Test
    void derDoppelklickBearbeitetModuleDasProfilOeffnetUndDieVersuchsseiteIstEinLink() throws IOException {
        String module = text(UI.resolve("ModulAnsicht.java"));
        String zeile = module.substring(module.indexOf("tabelle.setRowFactory"), module.indexOf("/** Ersetzt Tabelle und Formular"));
        assertThat(zeile).contains("modulBearbeiten(zeile.getItem())").doesNotContain("versucheOeffnen");
        assertThat(module).contains("() -> versucheOeffnen(z)");
        String profile = text(UI.resolve("ProfilAuswahl.java"));
        String profilZeile = profile.substring(profile.indexOf("tabelle.setRowFactory"), profile.indexOf("private void ausgewaehltesProfilOeffnen"));
        // Die Profilauswahl bleibt anders: Doppelklick öffnet das Profil, bearbeitet wird über ✎.
        assertThat(profilZeile).contains("profilOeffnen.accept(zeile.getItem())").doesNotContain("profilBearbeiten(");
        // Die Links nutzen den gemeinsamen Linkbaustein und die zentralen Texte.
        String panel = text(UI.resolve("PanelInhalte.java"));
        assertThat(panel).contains("HilfeLink.aktion(PanelTexte.LINK_VERSUCHE").doesNotContain("Profil öffnen ›");
        assertThat(PanelTexte.LINK_VERSUCHE).isEqualTo("Versuch für dieses Modul einplanen ›").doesNotContain("…");
    }

    @Test
    void dieSchnellnavigationHatEinenWechselwegUndKeineEigenenStile() throws IOException {
        String leiste = text(UI.resolve("Navigationsleiste.java"));
        assertThat(leiste).doesNotContain("setStyle(").doesNotContain("-fx-").doesNotContain("Popup")
                .doesNotContain("Zurück zum Menü");
        assertThat(leiste).contains("getStyleClass().addAll(\"nav-leiste\"").contains("nav-liste");
        String fenster = text(UI.resolve("StudienplanerFx.java"));
        // Ein Weg: Die Leiste ruft nav::geheZu, jede Seite läuft über zeigeUnterseite bzw. seiteZeigen (mit Schutz).
        assertThat(fenster).contains("new Navigationsleiste(nav::geheZu").contains("navigationsleiste.overlay()")
                .contains("nav.seiteZeigen(");
        assertThat(fenster).doesNotContain("navigationsleiste.anzeigen(aktuellesProfil, true)").doesNotContain("zeigeUnterseite(new JobTrackerAnsicht");
        String steuerung = text(UI.resolve("NavigationsSteuerung.java"));
        assertThat(steuerung).contains("darfVerlassen.getAsBoolean()");
        // Hover, Zeiten und Tastatur kommen aus den reinen Klassen, nicht aus eigenen Zahlen in der Oberfläche.
        assertThat(leiste).contains("new HoverIntent<>()").contains("NavigationsTastatur.taste(").contains("NavigationsTastatur.profilTaste(").contains("FadeTransition")
                .doesNotContain("120").doesNotContain("250)");
        String css = text(Path.of("src/main/resources/studienplaner.css"));
        for (String klasse : List.of(".nav-leiste", ".nav-knopf", ".nav-gruppe-aktiv", ".nav-liste", ".nav-eintrag",
                ".nav-eintrag-aktuell", ".nav-eintrag-gesperrt", ".nav-marke", ".nav-bald")) {
            assertThat(css).contains(klasse);
        }
        // Weiche Optik: Pille 18 px, Liste 12 px, Einträge 34 px hoch und 8 px rund, weicher Fokusring und Schatten.
        String knopf = css.substring(css.indexOf(".nav-knopf {"), css.indexOf('}', css.indexOf(".nav-knopf {")));
        assertThat(knopf).contains("-fx-background-radius: 18").contains("-fx-border-radius: 18").contains("-fx-font-size: 13px");
        String liste = css.substring(css.indexOf(".nav-liste {"), css.indexOf('}', css.indexOf(".nav-liste {")));
        assertThat(liste).contains("-fx-background-radius: 12").contains("-fx-effect: dropshadow");
        String eintrag = css.substring(css.indexOf(".nav-eintrag {"), css.indexOf('}', css.indexOf(".nav-eintrag {")));
        assertThat(eintrag).contains("-fx-pref-height: 34px").contains("-fx-background-radius: 8");
        // Runde 10 (Anforderung geändert): dunkles Design, Fokus und aktive Seite in Cyan
        assertThat(css).contains("-token-fokus: #5EE6F2").contains("-token-aktiv-grund: #173C48")
                .contains("-token-aktiv-text: #7FEAF5");
        // Marke der aktuellen Seite: blauer Balken 3 x 16 px, Radius 2, links im Eintrag (kein Punkt mehr).
        String marke = css.substring(css.indexOf(".nav-marke,"), css.indexOf("}", css.indexOf(".nav-marke,")));
        assertThat(marke).contains("-fx-pref-width: 3px").contains("-fx-pref-height: 16px").contains("-fx-background-radius: 2");
        assertThat(css).doesNotContain(".nav-punkt").contains(".nav-marke {");
        assertThat(css.substring(css.indexOf(".nav-marke {"), css.indexOf("}", css.indexOf(".nav-marke {"))))
                .contains("-token-aktiv-text");
        assertThat(leiste).contains("\"nav-marke\"").doesNotContain("nav-punkt");
        // Tab im Kreis und Esc in Stufen kommen aus der reinen Klasse.
        assertThat(leiste).contains("NavigationsTastatur.tab(").contains("NavigationsTastatur.esc(");
        // "Versuch eintragen" steht fest unten im rechten Feld, die Beschriftung kommt aus VersuchVorschlag.
        String klausur = text(UI.resolve("KlausurAnsicht.java"));
        assertThat(klausur).contains("rechts.fussSetzen(PanelFuss.fuss(eintragenGrund))").contains("VersuchVorschlag.knopfText(")
                .contains("modulService.versuchVorschlag(gewaehlt)").contains("weitererVersuchSperre(")
                .doesNotContain("new Button(\"Versuch eintragen\")");
        // Die aktive Gruppe wird nicht mehr unterstrichen.
        String aktiv = css.substring(css.indexOf(".nav-gruppe-aktiv,"), css.indexOf('}', css.indexOf(".nav-gruppe-aktiv,")));
        assertThat(aktiv).doesNotContain("-fx-border");
    }

    @Test
    void jedeSeiteMitFormularKannVerlassenWerdenOhneDatenverlust() throws IOException {
        for (String seite : List.of("KalenderAnsicht", "JobTrackerAnsicht", "KlausurAnsicht", "ModulAnsicht",
                "ModulbereichAnsicht", "PlanerSeite", "VersuchAnsicht", "ProfilAuswahl", "ProfilFormular")) {
            assertThat(text(UI.resolve(seite + ".java"))).as(seite).contains("Verlassbar")
                    .contains("boolean verlassenErlaubt()");
        }
    }

    @Test
    void diePrognoseSeiteSetztKeineSchriftOderFarbeImQuelltext() throws IOException {
        String text = text(UI.resolve("PrognoseAnsicht.java"));
        assertThat(text).doesNotContain("-fx-font").doesNotContain("-fx-text-fill").doesNotContain("-fx-background")
                .doesNotContain("-fx-pref-height").doesNotContain("-fx-min-height").doesNotContain("setStyle(");
        assertThat(text).doesNotContain("Verlassbar");
    }

    @Test
    void dieOptionenSeiteSpeichertSofortUndHatKeineEigenenStileOderDialoge() throws IOException {
        String text = text(UI.resolve("OptionenAnsicht.java"));
        assertThat(text).doesNotContain("-fx-").doesNotContain("setStyle(").doesNotContain("new Alert(")
                .doesNotContain("TranslateTransition").doesNotContain("Verlassbar");
        // Meldung über das zentrale Statusband, Rückfrage über den zentralen Bestätigungsdialog.
        assertThat(text).contains("Statusband.zeigen(").contains("Formularbausteine.bestaetigen(");
        // Alle Texte kommen aus OptionenText, nicht als Kopie in der Oberfläche.
        for (String satz : List.of(OptionenText.ZURUECKSETZEN, OptionenText.GESPEICHERT, OptionenText.STINE_KNOPF,
                OptionenText.IMPORT_INFO, OptionenText.STINE_ERKLAERUNG, OptionenText.TIPP)) {
            for (Path datei : dateien()) {
                assertThat(code(datei)).as(datei.getFileName() + " enthält eine Kopie von: " + satz)
                        .doesNotContain("\"" + satz + "\"");
            }
        }
    }

    @Test
    void derMenuepunktAllgemeineOptionenStehtZwischenProfilBearbeitenUndProfilWechseln() throws IOException {
        // Das Profil ist eine Pille wie die Gruppen (kein MenuButton); seine Liste kommt aus ProfilAktion in dieser Reihenfolge.
        String text = text(UI.resolve("Navigationsleiste.java"));
        assertThat(code(UI.resolve("Navigationsleiste.java"))).doesNotContain("MenuButton").doesNotContain("MenuItem");
        assertThat(text).contains("listenKnopf(LeistenListe.PROFIL").contains("ProfilAktion.values()");
        assertThat(de.studienplaner.service.ProfilAktion.values()).extracting(de.studienplaner.service.ProfilAktion::getTitel)
                .containsExactly("Profil ansehen", "Einstellungen", "Profil wechseln"); // Runde 15: „Profil ansehen“
    }

    @Test
    void tabellenMitRechtspanelFolgenDemMusterStatistikUndFormular() throws IOException {
        // Modulbereiche, Module und Profile zeigen rechts die Statistik; "hinzufügen" und ✎ ersetzen sie durch das Formular.
        for (String seite : List.of("ModulbereichAnsicht", "ModulAnsicht", "ProfilAuswahl")) {
            assertThat(text(UI.resolve(seite + ".java"))).as(seite)
                    .contains("new RechtspanelSteuerung<>").contains("PanelInhalte.").contains("steuerung.darfOeffnen");
        }
    }

    @Test
    void dasHauptfensterFragtVorJedemSeitenwechselUndBeimSchliessen() throws IOException {
        String fenster = text(UI.resolve("StudienplanerFx.java"));
        for (String methode : List.of("private void zeigeProfilauswahl()", "private void zeigeMenue()")) {
            int start = fenster.indexOf(methode);
            assertThat(start).as(methode).isPositive();
            assertThat(fenster.substring(start, start + 160)).as(methode + " fragt die Seite").contains("darfVerlassen()");
        }
        // Alle anderen Seiten (auch Arbeit) laufen über die Steuerung, die vor dem Wechsel den Schutz fragt.
        assertThat(fenster).contains("new NavigationsSteuerung(this::darfVerlassen");
        for (String methode : List.of("private void zeigeUnterseite(Node seite, Navigationsziel ziel)",
                "private void zeigeArbeit(Navigationsziel ziel)")) {
            int start = fenster.indexOf(methode);
            assertThat(start).as(methode).isPositive();
            assertThat(fenster.substring(start, Math.min(fenster.length(), start + 500))).as(methode + " fragt die Seite").contains("nav.seiteZeigen(");
        }
        assertThat(fenster).contains("setOnCloseRequest").contains("instanceof Verlassbar");
    }

    @Test
    void dasStatusMenuUndPopupsErbenNieDieDurchstreichungEinerAusgefallenenZeile() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        // Durchgestrichen wird nur der Text der Zelle selbst (Kindselektor), nie ein Popup, das von der Zeile erbt.
        assertThat(css).contains(".ausgefallen-zeile .table-cell > .text").doesNotContain(".ausgefallen-zeile .table-cell .text");
        int menue = css.indexOf(".status-menue,");
        assertThat(menue).as("Rücksetz-Regel für das Statusmenü").isNotNegative();
        String regel = css.substring(menue, css.indexOf('}', menue));
        assertThat(regel).contains("-fx-strikethrough: false").contains("-fx-opacity: 1");
        assertThat(css).contains(".tooltip .text");
    }

    @Test
    void jedesFormularMitVonBisPaarenNutztDenZentralenAbgleich() throws IOException {
        for (String formular : List.of("KalenderFormular", "EinsatzFormular", "JobFormular")) {
            assertThat(code(UI.resolve(formular + ".java"))).as(formular).contains("VonBisFelder.");
        }
        // Die Paare selbst: Beginn/Ende, Datum und Uhrzeit, Wiederholung von/bis, Beschäftigt seit/bis, die drei Status-Daten.
        assertThat(code(UI.resolve("EinsatzFormular.java"))).contains("VonBisFelder.zeitPaar(beginn, ende")
                .contains("VonBisFelder.datumsPaar(wiederholtVon, wiederholtBis").contains("VonBisFelder.statusPaar(");
        assertThat(code(UI.resolve("KalenderFormular.java"))).contains("VonBisFelder.zeitPaar(beginnFeld, endeFeld")
                .contains("VonBisFelder.zeitpunktPaar(").contains("VonBisFelder.beiAenderung(bisDatum");
        assertThat(code(UI.resolve("JobFormular.java"))).contains("VonBisFelder.datumsPaar(seit, bis")
                .contains("VonBisFelder.zeitPaar(von, bisUhr");
    }

    @Test
    void dieWeisheitDesTagesIstEinBlockAusUeberschriftUndSatz() throws IOException {
        String menue = code(UI.resolve("ProfilMenue.java"));
        // Überschrift, Zitat und Name im selben Block; der ganze Block wird zusammen ein- und ausgeblendet. Schrift und Farben nur über CSS-Klassen
        // (kein setStyle an diesem Block) und Tokens aus dem .root.
        assertThat(menue).contains("\"Weisheit des Tages\"").contains("new VBox(3, ueberschrift, text, autor)")
                .contains("Formularbausteine.sichtbar(zitatBox, passt)").contains("\"weisheit-titel\"").contains("\"weisheit-zitat\"")
                .contains("\"weisheit-autor\"");
        assertThat(menue).doesNotContain("sichtbar(ueberschrift");
        int von = menue.indexOf("private static VBox zitatBox(");
        String block = menue.substring(von, menue.indexOf("fortschrittsbalken(int erreicht", von));
        assertThat(block).as("kein setStyle im Weisheit-Block").doesNotContain("setStyle");
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css")).replace("\r\n", "\n");
        assertThat(css).contains(".weisheit-titel {\n    -fx-font-size: 20px;").contains(".weisheit-zitat {\n    -fx-font-size: 17px;")
                .contains(".weisheit-autor {\n    -fx-font-size: 12px;\n    -fx-text-fill: -text-grau;");
    }

    @Test
    void stundenkontoZeigtVorzeichenImmerAlsZeichenUndNieNurAlsFarbe() throws IOException {
        String block = code(UI.resolve("StundenkontoBlock.java"));
        assertThat(block).contains("Stundenkonto.vorzeichenText(").contains("Stundenkonto.vorzeichenZahl(")
                .contains("konto-plus").contains("konto-minus");
        String css = Files.readString(Path.of("src", "main", "resources", "studienplaner.css"));
        assertThat(css).contains(".konto-plus").contains("#2E7D32").contains(".konto-minus");
        // Das echte Minuszeichen steht an einer einzigen Stelle: in der reinen Klasse.
        assertThat(text(Path.of("src", "main", "java", "de", "studienplaner", "service", "Stundenkonto.java")))
                .contains("case MINUS -> \"\u2212\"");
    }

    @Test
    void dieVerguetungsfelderGibtEsNurEinmalUndBeideFormulareNutzenSie() throws IOException {
        String felder = code(UI.resolve("VerguetungFelder.java"));
        // Auswahlmenü "Berechnung" mit Sofort-Hinweis (0 ms) am Listeneintrag und am geschlossenen Menü.
        assertThat(felder).contains("Duration.ZERO").contains("Gehaltsart.auswahl()").contains("art.getErklaerung()")
                .contains("berechnung.setTooltip(");
        for (String datei : List.of("JobFormular.java", "EinsatzFormular.java")) {
            String quelltext = code(UI.resolve(datei));
            assertThat(quelltext).as(datei).contains("new VerguetungFelder(")
                    .doesNotContain("ComboBox<Gehaltsart>").doesNotContain("ComboBox<Verguetung>");
        }
    }

    @Test
    void dieZellbearbeitungAllerTabellenNutztDieGemeinsamenBausteineUndSperrtKeinenEinsatz() throws IOException {
        String termin = code(UI.resolve("TerminZellBearbeitung.java"));
        assertThat(termin).contains("ZellBearbeitung.bearbeitbarSetzen(").contains("ZellBearbeitung.datumFeld(")
                .contains("ZellBearbeitung.fehlerRahmen(").contains("List.of(\"Datum\", \"Zeit\", \"Ort\", \"Titel\")");
        // keine eigene Kopie der Kennzeichnung "Doppelklick zum Ändern"
        assertThat(termin).doesNotContain("Doppelklick zum Ändern").doesNotContain("new DatePicker(");
        // Datum, Zeit, Ort und Titel sind für ALLE Einsätze bearbeitbar (auch bei einer Serie).
        String ansicht = code(UI.resolve("TermineAnsicht.java"));
        assertThat(ansicht).doesNotContain("Bei einer Serie ändere die Wiederholung");
    }

    @Test
    void neueEintraegeBekommenHeuteAlsStartdatum() throws IOException {
        assertThat(code(UI.resolve("KalenderFormular.java"))).contains("StandardDatum.vonEinerSerie(")
                .contains("StandardDatum.bisVorschlag(").doesNotContain("aktuellesSemester.start()");
        assertThat(code(UI.resolve("JobFormular.java"))).contains("StandardDatum.beschaeftigtSeit(");
        assertThat(code(UI.resolve("TermineAnsicht.java"))).contains("StandardDatum.einsatzImMonat(");
        assertThat(code(UI.resolve("StundenkontoAnsicht.java"))).contains("StandardDatum.buchungImMonat(");
        // Prüfungsversuche haben kein Standarddatum.
        assertThat(code(UI.resolve("VersuchFormular.java"))).doesNotContain("StandardDatum");
    }

    @Test
    void tooltipsEntstehenNurInDerZentralenFabrik() throws IOException {
        try (var dateien = java.nio.file.Files.walk(Path.of("src/main"))) {
            for (Path datei : dateien.filter(d -> d.toString().endsWith(".java")).toList()) {
                if (datei.getFileName().toString().equals("TooltipFabrik.java")) {
                    continue;
                }
                String quelltext = code(datei);
                assertThat(quelltext).as(datei.toString()).doesNotContain("new Tooltip(").doesNotContain("control.Tooltip(")
                        .doesNotContain("setShowDelay(").doesNotContain("setShowDuration(");
            }
        }
    }

    @Test
    void derImportHaeltAllesInDerSitzungDieSchritteSindKlickbarUndJederFussIstGleich() throws IOException {
        String ablauf = code(UI.resolve("ImportAblauf.java"));
        assertThat(ablauf).contains("new ImportSitzung()").contains("sitzung.erreichbar(").contains("sitzung.sperrGrund(")
                .contains("ImportFuss.bauen(").contains("Verlassbar").doesNotContain("setStyle(").doesNotContain("new Tooltip(");
        // die Reihenfolge der Schritte und ihre Gründe stehen nur in der reinen Klasse, nicht in der Oberfläche
        String sitzung = code(Path.of("src/main/java/de/studienplaner/service/ImportSitzung.java"));
        assertThat(sitzung).doesNotContain("javafx").contains("uebertragen(").contains("enum Schritt");
        // jeder Schritt hat denselben Fuß: Zurück links, Weiter rechts
        String fuss = code(UI.resolve("ImportFuss.java"));
        assertThat(fuss).contains("ImportText.ZURUECK").contains("PanelFuss.fuss(").doesNotContain("setStyle(");
        assertThat(code(UI.resolve("ImportVorschauAnsicht.java"))).contains("ImportFuss.bauen(").doesNotContain("PanelFuss.fuss(");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".button.import-schritt-gesperrt");
    }

    @Test
    void derImportZielBestaetigtStrengBeimErsetzenNutztNurDieBestehendenLoeschregelnUndRechnetNichtInDerOberflaeche() throws IOException {
        String ablauf = code(UI.resolve("ImportAblauf.java"));
        assertThat(ablauf).contains("ziel.ersetzt()").contains("ImportText.ERSETZEN_TITEL").contains("ziele.folgen(").contains("ImportText.ERSETZEN")
                .contains("sitzung.ziel()").doesNotContain("Repository").doesNotContain("setStyle(");
        // die Standardwahl der Rückfrage ist "Abbrechen" (Enter bricht ab), auch beim Ersetzen
        String bausteine = code(UI.resolve("Formularbausteine.java"));
        assertThat(bausteine).contains("abbrechenKnopf.setDefaultButton(true)").contains("jaKnopf.setDefaultButton(false)");
        // Ersetzen löscht nur über ModulService und ModulbereichService (keine zweite Löschlogik, kein Repository)
        String service = code(Path.of("src/main/java/de/studienplaner/service/ImportService.java"));
        assertThat(service).contains("modulService.modulLoeschen(").contains("modulbereichService.modulbereichLoeschen(")
                .doesNotContain("Repository").contains("@Transactional");
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/ImportErgaenzen.java"))).doesNotContain("javafx")
                .doesNotContain("Repository");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".import-ziel-karte").contains(".import-plan");
        // der Schritt Ziel hat zwei Karten, das Profilformular steht nur in der Karte "Neues Profil"
        assertThat(ablauf).contains("ImportText.ZIEL_NEU").contains("ImportText.ZIEL_BESTEHEND").contains("ImportText.ZIEL_ERSETZEN")
                .contains("ImportText.ZIEL_ERGAENZEN");
    }

    @Test
    void modulListeOffeneLpUndErklaerungenHabenJeEineStelle() throws IOException {
        String panel = code(UI.resolve("PanelInhalte.java"));
        // eine Rechnung für "offen": nur OffeneLp, keine eigene Subtraktion und kein "LP offen" mehr
        assertThat(panel).contains("OffeneLp.text(").doesNotContain("{LP} offen").doesNotContain("lpModule() - s.modulCp()");
        String statistik = code(Path.of("src/main/java/de/studienplaner/service/StatistikService.java"));
        assertThat(statistik).contains("OffeneLp.profilZahl(").contains("OffeneLp.bereich(");
        // die Modulliste kommt in der Standardreihenfolge aus dem Service
        assertThat(code(UI.resolve("ModulAnsicht.java"))).contains("modulService.modulListe(").doesNotContain("modulService.alleModule(");
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/ModulService.java"))).contains("ModulReihenfolge.komparator(");
        // das "?" ist EIN Baustein mit Tooltip aus der Fabrik; die Texte stehen in ModulInfoText und BenotungAnzeige
        String symbol = code(UI.resolve("HilfeSymbol.java"));
        assertThat(symbol).contains("TooltipFabrik.neu(").doesNotContain("setStyle(").doesNotContain("new Tooltip(");
        assertThat(panel).contains("HilfeSymbol.neu(").doesNotContain("Semesterwochenstunde");
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/ModulFeldText.java"))).contains("BenotungAnzeige.von(")
                .contains("ModulInfoText.erklaerung(");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".hilfe-symbol");
    }

    @Test
    void dieLerneinheitHatIhreTexteZentralUndDenAbhakKreisAnEinerStelle() throws IOException {
        for (Path datei : dateien()) {
            String quelle = code(datei);
            assertThat(quelle).as(datei.getFileName().toString()).doesNotContain("\"Lerneinheiten / ").doesNotContain("\"Lerneinheit ");
        }
        String box = code(UI.resolve("TagesBox.java"));
        assertThat(box).contains("LernplanText.GRUPPE_LERNEN").contains("LernplanText.GRUPPE_TERMINE").contains("TagesZeilen.gruppen(");
        assertThat(code(UI.resolve("KalenderFormular.java"))).contains("LernplanText.DATUM").contains("isEinzeltermin()");
        // der Abhak-Kreis kommt für alle Arten aus EINER Stelle: KalenderArt.hatErledigtHaken
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/KalenderTermin.java"))).contains("art.hatErledigtHaken()");
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/KalenderService.java"))).contains("getArt().hatErledigtHaken()");
        assertThat(code(Path.of("src/main/java/de/studienplaner/model/KalenderArt.java"))).contains("LERNEINHEIT(\"Lerneinheit\"");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".heute-gruppe");
    }

    /** P6: Die Heute-Box setzt ihre festen Farben (flache Knöpfe, Bildlauf, Linie, „Im Kalender öffnen“) nur über CSS-Klassen. */
    @Test
    void dieHeuteBoxSetztFesteFarbenNurUeberCssKlassen() throws IOException {
        String box = code(UI.resolve("TagesBox.java"));
        assertThat(box).doesNotContain("-fx-background-color: transparent").doesNotContain("-token-hover").doesNotContain("-token-aktiv-text")
                .doesNotContain("knopf.setStyle(");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".button.tagesbox-knopf:hover").contains(".tagesbox-oeffnen")
                .contains(".tagesbox-bildlauf").contains(".tagesbox-linie");
    }

    @Test
    void modulbereicheZeigenNoetigStattMindestUndKeineSummeAllerModule() throws IOException {
        String panel = code(UI.resolve("PanelInhalte.java"));
        assertThat(panel).contains("DeinStudiumDaten d").contains("BereichFortschritt f").doesNotContain("lpModule()")
                .doesNotContain("{LP} in Modulen").doesNotContain("Anzahl Modulbereiche");
        assertThat(code(UI.resolve("ModulbereichAnsicht.java"))).contains("\"Nötig\"").doesNotContain("Mindest-{LP}");
        // "Mindest" ist kein Wort für Punkte mehr (Ausnahmen: Modulanzahl und die Schwelle der Voraussetzungen)
        for (Path datei : dateien()) {
            String quelle = code(datei);
            assertThat(quelle).as(datei.getFileName().toString()).doesNotContain("\"Mindest-").doesNotContain(" Mindest-{LP}");
        }
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/ModulbereichService.java"))).doesNotContain("Die Mindest-{LP}");
        // das "?" gibt es nur bei drei Zeilen: die Texte stehen zentral in ModulInfoText
        String info = code(Path.of("src/main/java/de/studienplaner/service/ModulInfoText.java"));
        assertThat(info).contains("STUDIENLEISTUNG").contains("PRAESENZ").contains("SELBSTSTUDIUM").doesNotContain("PRUEFUNGSDAUER")
                .doesNotContain("BENOTUNG").doesNotContain("EIGENER_LERNAUFWAND");
        assertThat(text(Path.of("src/main/resources/studienplaner.css"))).contains(".fortschritt-balken");
    }

    @Test
    void lernplanLogikBleibtReinUndDieTexteStehenZentral() throws IOException {
        for (String name : List.of("LernplanAnalyse", "Einheitenspanne", "Abstandsregel", "Lernstufenbewertung", "LernOptionen",
                "LernOptionenRegeln")) {
            String quelle = code(Path.of("src/main/java/de/studienplaner/service/" + name + ".java"));
            assertThat(quelle).as(name).doesNotContain("javafx").doesNotContain("org.springframework").doesNotContain("LocalDate.now")
                    .doesNotContain("Clock").doesNotContain("Math.random").doesNotContain("new Random");
        }
        String analyse = code(Path.of("src/main/java/de/studienplaner/service/LernplanAnalyse.java"));
        assertThat(analyse).doesNotContain("Das ist zu viel und unrealistisch.").doesNotContain("Für dieses Modul bleibt");
        assertThat(code(Path.of("src/main/java/de/studienplaner/service/LernplanText.java"))).doesNotContain("Das ist zu viel und unrealistisch.");
    }

    @Test
    void jedeUnterseiteScrolltInSichUndDieLeisteBleibtSichtbar() throws IOException {
        String fenster = text(UI.resolve("StudienplanerFx.java"));
        assertThat(fenster).contains("layout.setCenter(SeitenRahmen.umhuellen(seite))").contains("layout.setCenter(SeitenRahmen.umhuellen(tracker))")
                .doesNotContain("layout.setCenter(seite)").doesNotContain("layout.setCenter(tracker)");
        String rahmen = text(UI.resolve("SeitenRahmen.java"));
        assertThat(rahmen).contains("ScrollBarPolicy.NEVER").contains("AS_NEEDED").doesNotContain("setStyle(");
        // Optionen: Titel plus ein kurzer Satz, der Standardwert nur im Tooltip
        String optionen = text(UI.resolve("OptionenAnsicht.java"));
        assertThat(optionen).doesNotContain("grauerText(standard)").doesNotContain("grauerText(erklaerung)")
                .contains("Formularbausteine.erklaert(").contains("private static javafx.scene.Node titel(");
    }

    @Test
    void derLernplanerIstEineGebauteSeiteMitRechtspanelUndGemeinsamerSchrittanzeige() throws IOException {
        String fenster = text(UI.resolve("StudienplanerFx.java"));
        assertThat(fenster).contains("nav.registrieren(Navigationsziel.LERNPLANER, this::zeigeLernplaner)")
                .contains("() -> nav.geheZu(Navigationsziel.LERNPLANER)");
        // Block E: die Kachel kommt aus dem Bereich-Register (Bereich Lernen), das Menü baut sie aus AppBereiche.kacheln()
        assertThat(text(UI.resolve("ProfilMenue.java"))).contains("AppBereiche.kacheln()");
        assertThat(text(Path.of("src", "main", "java", "de", "studienplaner", "service", "AppBereiche.java")))
                .contains("new Kachel(LERNPLANER, \"Lern-Planer\", \"Lernzeit planen\", MenueSymbol.LERNEN)");
        String ansicht = text(UI.resolve("LernplanAnsicht.java"));
        assertThat(ansicht).contains("PanelFuss.setzen(").contains("TrackerRechts").contains("GrundKnopf").contains("Formularbausteine.spaltenBreiten(")
                .contains("aktionsSpalte(").contains("rueckfrage.fragen(").doesNotContain("setStyle(");
        String assistent = text(UI.resolve("LernplanAssistent.java"));
        assertThat(assistent).contains("implements Verlassbar").contains("SchrittAnzeige").contains("ImportFuss.bauen(")
                .contains("FormularAuswahl.pruefen(").contains("Formularbausteine.warnSpalte(").contains("Formularbausteine.zellenAuswahl(")
                .doesNotContain("setStyle(").doesNotContain("new Tooltip(");
        // die Schrittanzeige ist EINE Klasse für Import und Lernplan
        assertThat(text(UI.resolve("ImportAblauf.java"))).contains("new SchrittAnzeige(").doesNotContain("import-schritt-aktiv");
        assertThat(text(UI.resolve("SchrittAnzeige.java"))).contains("import-schritt-aktiv");
    }

    @Test
    void erklaerungenBeimHoverStehenNurUeberDenBausteinMitFragezeichenUndPunkteHeissenNieAlsLiteral() throws IOException {
        // Tooltip an einem Titel-Label nur über Formularbausteine.erklaert/erklaertesLabel (Knöpfe, Zellen und Felder behalten ihren Tooltip)
        java.util.regex.Pattern titelTooltip = java.util.regex.Pattern.compile(
                "\\b(titel|beschriftung|links|top|besser|massnahmenTitel|kopfLabel)\\.setTooltip\\(");
        try (var dateien = Files.list(UI)) {
            for (Path datei : dateien.filter(d -> d.toString().endsWith(".java")).toList()) {
                if (datei.getFileName().toString().equals("Formularbausteine.java")) {
                    continue;
                }
                assertThat(titelTooltip.matcher(code(datei)).find()).as(datei.getFileName().toString()).isFalse();
            }
        }
        String baustein = code(UI.resolve("Formularbausteine.java"));
        assertThat(baustein).contains("static HBox erklaert(Label titel, String erklaerung)").contains("HilfeSymbol.neu(erklaerung)")
                .contains("static HBox erklaertesLabel(String text, String erklaerung)");
        // Texte des Lernplaners und der Optionen: "Punkt" nie als Literal (nur die Option, die das Wort selbst wählt, darf es nennen)
        for (String name : List.of("LernplanText", "OptionenText")) {
            for (String zeile : code(Path.of("src/main/java/de/studienplaner/service/" + name + ".java")).split("\n")) {
                if (zeile.contains("EINHEIT_BEZEICHNUNG")) {
                    continue;
                }
                assertThat(zeile).as(name).doesNotContain("Punkt").doesNotContain(" CP").doesNotContain("ECTS");
            }
        }
    }

    @Test
    void sichtbareTexteStehenNieAlsLiteralInDerOberflaeche() throws IOException {
        // Runde 16 (C1): Knöpfe, Beschriftungen, Reiter, Haken, Links und Menüpunkte bekommen ihren Text aus einer *Text-Klasse.
        // Reine Symbole ohne Buchstaben (‹ › ✎ ✕) sind ausgenommen.
        var literal = java.util.regex.Pattern.compile(
                "new (?:javafx\\.scene\\.control\\.)?(?:Button|Label|Tab|CheckBox|ToggleButton|Hyperlink|MenuItem)\\(\"[^\"\\n]*\\p{L}[^\"\\n]*\"");
        List<String> treffer = new java.util.ArrayList<>();
        try (var dateien = java.nio.file.Files.walk(UI)) {
            for (Path datei : dateien.filter(p -> p.toString().endsWith(".java")).toList()) {
                var m = literal.matcher(code(datei));
                while (m.find()) {
                    treffer.add(datei.getFileName() + ": " + m.group());
                }
            }
        }
        // Offen: dieWeisheitDesTagesIstEinBlockAusUeberschriftUndSatz prüft das Literal in ProfilMenue wörtlich.
        treffer.remove("ProfilMenue.java: new Label(\"Weisheit des Tages\"");
        assertThat(treffer).isEmpty();
    }

    @Test
    void ablaeufeMitSchrittanzeigeNutzenDenEntwurfUndDerEntwurfSpeichertKeinenRohtext() throws IOException {
        for (Path datei : dateien()) {
            String quelle = text(datei);
            if (quelle.contains("new SchrittAnzeige(")) {
                assertThat(quelle).as(datei.getFileName() + " muss zwischenspeichern können").contains("EntwurfAblauf")
                        .contains("EntwurfSteuerung");
            }
        }
        // Die Entwürfe selbst kennen weder den Text des Leistungskontos noch den Namen aus "Studienergebnisse von"
        String daten = text(Path.of("src/main/java/de/studienplaner/service/ImportEntwurfDaten.java"));
        assertThat(daten).doesNotContain("String rohtext").doesNotContain("String kontoText");
        assertThat(text(Path.of("src/main/java/de/studienplaner/service/ImportSitzung.java"))).contains("ohneName");
    }
}
