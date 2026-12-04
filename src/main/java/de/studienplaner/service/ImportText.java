package de.studienplaner.service;

import java.util.List;

/** Alle Texte des Stine-Imports an einer Stelle (Fehler und Warnungen in einfachen Worten, ohne Auslassungspunkte). */
public final class ImportText {

    private ImportText() {
    }

    // P7: Kontoauszug (Finanzen), Hinweis im Statusband; ohne Dateinamen und Beträge
    public static final String KONTOAUSZUG_SEITE_VERLASSEN = Sprache.t("Der Import wurde abgebrochen, weil du die Seite verlassen hast.",
            "The import was cancelled because you left the page.");

    // Leistungskonto
    public static final String KONTO_LEER = Sprache.t("Es wurde kein Text eingefügt. Kopiere den Text aus Stine und füge ihn hier ein.",
            "No text was pasted. Copy the text from Stine and paste it here.");
    public static final String KONTO_UNLESBAR = Sprache.t(
            "Das sieht nicht nach einem Leistungskonto aus. Kopiere den Text aus Stine noch einmal vollständig.",
            "This doesn't look like a transcript of records. Copy the full text from Stine again.");
    public static final String KONTO_ENDE = Sprache.t(
            "Der Text endet früher als erwartet. Kopiere den Text aus Stine noch einmal vollständig.",
            "The text ends earlier than expected. Copy the full text from Stine again.");
    public static final String KONTO_SCHLUSS_FEHLT = Sprache.t("Am Ende des Leistungskontos fehlen die Gesamtangaben. Wenn deine Module stimmen, kannst du trotzdem importieren.",
            "The totals at the end of the transcript are missing. If your modules are correct, you can still import.");

    public static String unbekannteZeile(int zeile) {
        return Sprache.englisch() ? "Line " + zeile + " could not be read and was skipped."
                : "Zeile " + zeile + " konnte nicht gelesen werden und wurde übersprungen.";
    }

    public static String unbekannterStatus(String status) {
        return Sprache.englisch() ? "The app doesn't know the status \"" + kurz(status) + "\". The module is created as open."
                : "Der Status \"" + kurz(status) + "\" kennt die App nicht. Das Modul wird als offen angelegt.";
    }

    public static String unleserlicheNote(String note) {
        return Sprache.englisch() ? "The grade \"" + kurz(note) + "\" is not a valid grade. The module is created without a grade. You can enter it in the module later."
                : "Die Note \"" + kurz(note) + "\" ist keine gültige Note. Das Modul wird ohne Note angelegt. Du kannst sie später im Modul eintragen.";
    }

    public static String modulOhneAbschluss(String kuerzel) {
        return Sprache.englisch() ? "Module " + kuerzel + " is incomplete at the end of the text and was not read. Copy the full transcript again."
                : "Das Modul " + kuerzel + " steht am Ende des Textes unvollständig da und wurde nicht gelesen. Kopiere das Leistungskonto noch einmal vollständig.";
    }

    public static String zuvielZahlen(String kuerzel) {
        return Sprache.englisch() ? "Module " + kuerzel + " has more numbers than expected. The app only read the first two (points and grade). Check the values in the module after the import."
                : "Beim Modul " + kuerzel + " stehen mehr Zahlen als erwartet. Die App hat nur die ersten beiden gelesen (Punkte und Note). Prüfe die Werte nach dem Import im Modul.";
    }

    public static String bereichSumme(String bereich, String gezaehlt, String angegeben) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "In the area \"" + kurz(bereich) + "\" the passed modules add up to " + gezaehlt + " {LP}; the transcript says " + angegeben
                        + " {LP}. After the import, check that all passed modules are included."
                : "Im Bereich \"" + kurz(bereich) + "\" ergeben die bestandenen Module " + gezaehlt
                        + " {LP}, im Leistungskonto stehen " + angegeben + " {LP}. Prüfe nach dem Import, ob alle bestandenen Module dabei sind.");
    }

    public static String gesamtSumme(String gezaehlt, String angegeben) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "All passed modules add up to " + gezaehlt + " {LP}; the transcript says " + angegeben
                        + " {LP}. After the import, check that all passed modules are included."
                : "Alle bestandenen Module ergeben " + gezaehlt + " {LP}, im Leistungskonto stehen " + angegeben
                        + " {LP}. Prüfe nach dem Import, ob alle bestandenen Module dabei sind.");
    }

    public static String mindestSumme(String summe, String erforderlich) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "The areas require " + summe + " {LP} in total; the degree needs " + erforderlich
                        + " {LP}. You can change the values in the module areas after the import."
                : "Die Bereiche verlangen zusammen " + summe + " {LP}, für den Abschluss sind "
                        + erforderlich + " {LP} erforderlich. Du kannst die Werte nach dem Import bei den Modulbereichen ändern.");
    }

    // Modulhandbuch
    public static final String HANDBUCH_LEER = Sprache.t("Das PDF enthält keinen lesbaren Text. Ist es ein eingescanntes Dokument?",
            "The PDF contains no readable text. Is it a scanned document?");
    public static final String HANDBUCH_UNLESBAR = Sprache.t(
            "Das sieht nicht nach einem Modulhandbuch aus. Wähle das PDF mit den Modulbeschreibungen deines Studiengangs.",
            "This doesn't look like a module handbook. Choose the PDF with the module descriptions of your degree program.");
    public static final String HANDBUCH_DATEI = Sprache.t("Die Datei konnte nicht als PDF gelesen werden. Wähle eine andere Datei.",
            "The file could not be read as a PDF. Choose another file.");

    public static String feldUnlesbar(String kuerzel, String feld) {
        return Sprache.englisch() ? "For module " + kuerzel + ", \"" + feld + "\" could not be read. You can add it in the module after the import."
                : "Beim Modul " + kuerzel + " konnte \"" + feld + "\" nicht gelesen werden. Du kannst die Angabe nach dem Import im Modul ergänzen.";
    }

    public static String kuerzelFehlt(int seite) {
        return Sprache.englisch() ? "On page " + seite + " of the handbook a module starts without a code. It was not imported."
                : "Auf Seite " + seite + " des Handbuchs beginnt ein Modul ohne Kürzel. Es wurde nicht übernommen.";
    }

    public static String doppeltesModul(String kuerzel) {
        return Sprache.englisch() ? "The code " + kuerzel + " appears several times in the handbook. Only the first module was imported."
                : "Das Kürzel " + kuerzel + " steht im Handbuch mehrfach. Nur das erste Modul wurde übernommen.";
    }

    // Abgleich
    public static String andererStudiengang(String konto, String handbuch) {
        return Sprache.englisch() ? "The module handbook probably belongs to a different degree program (transcript: \"" + kurz(konto)
                + "\", handbook: \"" + kurz(handbuch) + "\"). Check that you chose the right PDF."
                : "Das Modulhandbuch gehört vermutlich zu einem anderen Studiengang (Leistungskonto: \"" + kurz(konto)
                + "\", Handbuch: \"" + kurz(handbuch) + "\"). Prüfe, ob du das richtige PDF gewählt hast.";
    }

    public static String nichtImHandbuch(String kuerzel, String titel) {
        return Sprache.englisch() ? "Module " + kuerzel + " (" + kurz(titel)
                + ") is not in the handbook. It is created using only the transcript data. You can add exam, attendance and other details in the module after the import."
                : "Das Modul " + kuerzel + " (" + kurz(titel)
                + ") steht nicht im Handbuch. Es wird nur mit den Angaben aus dem Leistungskonto angelegt. Prüfung, Präsenz und weitere Angaben kannst du nach dem Import im Modul ergänzen.";
    }

    public static String ohneKuerzel(String titel) {
        return Sprache.englisch() ? "The module \"" + kurz(titel)
                + "\" has no code in the transcript and is not in the handbook. It is created using only the transcript data."
                : "Das Modul \"" + kurz(titel)
                + "\" hat im Leistungskonto kein Kürzel und steht nicht im Handbuch. Es wird nur mit den Angaben aus dem Leistungskonto angelegt.";
    }

    public static String doppeltImKonto(String kuerzel) {
        return Sprache.englisch() ? "The code " + kuerzel + " appears several times in the transcript. Check whether a module is duplicated."
                : "Das Kürzel " + kuerzel + " steht im Leistungskonto mehrfach. Prüfe, ob ein Modul doppelt vorkommt.";
    }

    public static String titelWeichtAb(String kuerzel, String konto, String handbuch) {
        return Sprache.englisch() ? "For module " + kuerzel + " the title in the transcript is \"" + kurz(konto) + "\", in the handbook \""
                + kurz(handbuch) + "\". The handbook title is used. You can change it in the module after the import."
                : "Beim Modul " + kuerzel + " heißt der Titel im Leistungskonto \"" + kurz(konto) + "\", im Handbuch \""
                + kurz(handbuch) + "\". Es gilt der Titel aus dem Handbuch. Du kannst ihn nach dem Import im Modul ändern.";
    }

    public static String punkteWeichenAb(String kuerzel, String konto, String handbuch) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "Module " + kuerzel + " has " + konto + " {LP} in the transcript but " + handbuch + " {LP} in the handbook. The {LP} from the handbook apply."
                : "Beim Modul " + kuerzel + " stehen " + konto + " {LP} im Leistungskonto, aber "
                        + handbuch + " {LP} im Handbuch. Es gelten die {LP} aus dem Handbuch.");
    }

    public static String kuerzelWeichtAb(String kuerzel, String handbuch) {
        return Sprache.englisch() ? "Module " + kuerzel + " was found by its title in the handbook, where its code is " + handbuch + ". The handbook code is used."
                : "Das Modul " + kuerzel + " wurde über den Titel im Handbuch gefunden. Dort heißt das Kürzel " + handbuch + ". Es gilt das Kürzel aus dem Handbuch.";
    }

    // Name wird als Bereichsname in der DB gespeichert und beim Import per equals verglichen
    public static final String WAHLPFLICHT_BEREICH = "Wahlpflichtbereich"; // bleibt deutsch: gespeicherter Bereichsname, wird per equals verglichen
    public static final String NICHT_ZUGEORDNET = "Nicht zugeordnet"; // bleibt deutsch: gespeicherter Bereichsname, wird per equals verglichen
    public static final String BEREICH_FEHLT = Sprache.t("Bereich fehlt", "Area missing");
    public static final String BEREICH_FEHLT_TIPP = Sprache.t("Für dieses Modul hat die App keinen passenden Bereich gefunden. Wähle einen Bereich oder lass das Modul in diesem Sammelbereich.",
            "The app found no matching area for this module. Choose an area or leave the module in this catch-all area.");

    public static String pflichtBereichName(String kapitel) {
        return kapitel + " Pflichtmodule"; // bleibt deutsch: wird als Bereichsname gespeichert und gesucht
    }

    public static String nichtZugeordnet(int anzahl) {
        return Sprache.englisch()
                ? anzahl + (anzahl == 1 ? " module doesn't belong" : " modules don't belong") + " to any area and " + (anzahl == 1 ? "is" : "are")
                        + " in the area \"" + NICHT_ZUGEORDNET + "\". In the preview, choose an area for each one or leave them there."
                : anzahl + (anzahl == 1 ? " Modul gehört" : " Module gehören") + " zu keinem Bereich und stehen im Bereich \"" + NICHT_ZUGEORDNET
                        + "\". Wähle in der Vorschau für jedes einen Bereich oder lass sie dort.";
    }

    public static String wahlpflichtErgaenzt() {
        return Sprache.englisch()
                ? "Your transcript has no elective area. The app created the area \"" + WAHLPFLICHT_BEREICH
                        + "\" for the handbook's electives. You can enter the required points in the area after the import."
                : "Dein Leistungskonto hat keinen Wahlpflichtbereich. Die App hat den Bereich \"" + WAHLPFLICHT_BEREICH
                        + "\" für die Wahlpflichtmodule des Handbuchs angelegt. Die nötigen Punkte kannst du nach dem Import im Bereich eintragen.";
    }

    public static final String FELD_PRUEFUNGSFORM = Sprache.t("Prüfungsform", "Exam type");
    public static final String FELD_PRUEFUNGSDAUER = Sprache.t("Prüfungsdauer", "Exam duration");
    public static final String FELD_PRAESENZ = Sprache.t("Präsenz", "Attendance");
    public static final String FELD_SELBSTSTUDIUM = Sprache.t("Selbststudium", "Self-study");
    public static final String FELD_SEMESTERLAGE = Sprache.t("Semesterlage", "Semester position");

    /** Die dezente Zeile unter einem Modul: welche Angaben fehlen. */
    public static String fehlt(List<String> felder) {
        return Sprache.t("Fehlt: ", "Missing: ") + String.join(", ", felder);
    }

    // Vorschau
    /** Festes Präfix der Kürzel, die der Import für Module des freien Wahlbereichs ohne eigenes Kürzel vergibt. */
    public static final String FREIWAHL_PRAEFIX = "FW-"; // bleibt deutsch: technisches Kürzel-Präfix, wird gespeichert

    public static String punkteFehlen() {
        return Leistungseinheit.text(Sprache.t("Die {LP} dieses Moduls sind nicht bekannt, deshalb wird es nicht importiert. Lege es nach dem Import selbst an.",
                "The {LP} of this module are unknown, so it is not imported. Create it yourself after the import."));
    }

    public static String punkteGerundet() {
        return Leistungseinheit.text(Sprache.t("Die {LP} dieses Moduls sind keine ganze Zahl und wurden gerundet. Prüfe sie nach dem Import im Modul.",
                "The {LP} of this module are not a whole number and were rounded. Check them in the module after the import."));
    }

    public static String anerkanntAlsBestanden() {
        return Sprache.t("Dieses Modul ist anerkannt. Es wird als bestanden ohne Note angelegt.",
                "This module is recognised. It is created as passed without a grade.");
    }

    public static String voraussetzungOder(String text) {
        return Sprache.englisch() ? "The prerequisite \"" + kurz(text) + "\" contains an \"or\" and is not imported. You can enter it in the module yourself after the import."
                : "Die Voraussetzung \"" + kurz(text) + "\" enthält ein Oder und wird nicht übernommen. Du kannst sie nach dem Import im Modul selbst eintragen.";
    }

    public static String voraussetzungOhneModul(String kuerzel) {
        return Sprache.englisch() ? "The prerequisite " + kuerzel + " is not imported because this module isn't part of the import. You can enter it in the module after the import."
                : "Die Voraussetzung " + kuerzel + " wird nicht übernommen, weil es dieses Modul im Import nicht gibt. Du kannst sie nach dem Import im Modul eintragen.";
    }

    public static String voraussetzungUnklar(String text) {
        return Sprache.englisch() ? "The prerequisite \"" + kurz(text) + "\" was not understood and is not imported. You can enter it in the module yourself after the import."
                : "Die Voraussetzung \"" + kurz(text) + "\" wurde nicht verstanden und wird nicht übernommen. Du kannst sie nach dem Import im Modul selbst eintragen.";
    }

    public static String beiModul(String kuerzel, String titel, String hinweis) {
        return (kuerzel != null ? kuerzel + " " : "") + kurz(titel) + ": " + hinweis;
    }

    public static String kuerzelDoppelt(String wunsch, String vergeben) {
        return Sprache.englisch() ? "The code " + wunsch + " is already taken. This module gets " + vergeben + ". You can change it in the module after the import."
                : "Das Kürzel " + wunsch + " ist schon vergeben. Dieses Modul bekommt " + vergeben + ". Du kannst es nach dem Import im Modul ändern.";
    }

    public static String voraussetzungEntfaellt(String modul, String ziel) {
        return Sprache.englisch() ? "The prerequisite \"" + kurz(ziel) + "\" for \"" + kurz(modul) + "\" is dropped because that module isn't imported."
                : "Die Voraussetzung \"" + kurz(ziel) + "\" bei \"" + kurz(modul) + "\" entfällt, weil dieses Modul nicht importiert wird.";
    }

    public static String gesamtAngehoben(int erforderlich, int summe) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "The areas require " + summe + " {LP} in total, more than the " + erforderlich
                        + " {LP} needed. The profile's total {LP} are set to " + summe + "."
                : "Die Bereiche verlangen zusammen " + summe + " {LP}, mehr als die erforderlichen " + erforderlich
                        + " {LP}. Die Gesamt-{LP} des Profils werden auf " + summe + " gesetzt.");
    }

    // Vorschau-Seite
    public static final String SEITE_TITEL = Sprache.t("Import aus Stine", "Import from Stine");
    public static final String SEITE_SATZ = Sprache.t("Das wird in ein neues Profil übernommen. Dein bisheriges Profil bleibt unverändert.",
            "This goes into a new profile. Your current profile stays unchanged.");
    // Runde 10 (Prüfung 26.11.): Der Import aus den Einstellungen geht in das aktuelle Profil; der Satz nennt, was dort passiert.
    public static final String SEITE_SATZ_ERGAENZEN = Sprache.t("Das wird deinem Profil hinzugefügt. Was schon da ist, bleibt unverändert.",
            "This is added to your profile. Anything already there stays unchanged.");
    public static final String SEITE_SATZ_ERSETZEN = Sprache.t("Das ersetzt Bereiche, Module und Versuche in deinem Profil.",
            "This replaces areas, modules and attempts in your profile.");
    public static final String ERGEBNISSE_UEBERNEHMEN = Sprache.t("Bestandene Module mit Note eintragen", "Enter passed modules with grade");
    public static final String ERGEBNISSE_TIPP = Sprache.t("Ohne Haken werden alle Module als offen angelegt.",
            "Without the tick, all modules are created as open.");
    public static final String HINWEISE_TITEL = Sprache.t("Hinweise", "Notes");
    public static final String IMPORTIEREN = Sprache.t("Importieren", "Import");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");
    public static final String NICHTS_GEWAEHLT = Sprache.t("Wähle mindestens ein Modul aus.", "Choose at least one module.");
    public static final String FARBE_TIPP = Sprache.t("Vorgeschlagene Farbe des Bereichs. Klicke, um eine andere zu wählen.",
            "Suggested colour for the area. Click to choose another.");
    public static final String KUERZEL_TIPP = Sprache.t("Dieses Kürzel hat die App vergeben. Du kannst es ändern.",
            "The app assigned this code. You can change it.");
    public static final String BEREICH_AUS = Sprache.t("Der ganze Bereich wird nicht importiert.", "The whole area is not imported.");
    public static final String MARKE_HANDBUCH = Sprache.t("aus Handbuch", "from handbook");
    public static final String MARKE_STINE = Sprache.t("aus Stine", "from Stine");
    public static final String STATUS_OFFEN = Sprache.t("offen", "open");

    public static String zusammenfassung(int bereiche, int module, long bestandene) {
        return Sprache.englisch()
                ? bereiche + (bereiche == 1 ? " area" : " areas") + " · " + module + (module == 1 ? " module" : " modules") + " · "
                        + (bestandene == 0 ? "no passed modules" : bestandene + (bestandene == 1 ? " passed module will be" : " passed modules will be")
                        + " entered")
                : bereiche + (bereiche == 1 ? " Bereich" : " Bereiche") + " · " + module + (module == 1 ? " Modul" : " Module") + " · "
                        + (bestandene == 0 ? "keine bestandenen Module" : bestandene + (bestandene == 1 ? " bestandenes wird" : " bestandene werden")
                        + " eingetragen");
    }

    public static String stufeTitel(ImportWarnung.Stufe stufe) {
        return switch (stufe) {
            case NICHT_UEBERNOMMEN -> Sprache.t("Nicht übernommen", "Not imported");
            case PRUEFEN -> Sprache.t("Bitte prüfen", "Please check");
            case INFO -> Sprache.t("Zur Information", "For information");
        };
    }

    public static String hinweiseKopf(int anzahl) {
        return HINWEISE_TITEL + " (" + anzahl + ")";
    }

    public static String statusBestanden(String note) {
        String bestanden = Sprache.t("bestanden", "passed");
        return note == null ? bestanden : bestanden + " " + note;
    }

    public static String statusNichtEingetragen() {
        return Sprache.t("bestanden, wird nicht eingetragen", "passed, will not be entered");
    }

    public static String bereichPunkteTipp(int summe, int mindest) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "Total of the chosen modules: " + summe + " {LP}. The area requires at least " + mindest + " {LP}."
                : "Summe der gewählten Module: " + summe + " {LP}. Der Bereich verlangt mindestens " + mindest + " {LP}.");
    }

    /** Die Bereichszeile: die nötigen Punkte des Bereichs ("36 LP nötig"), ohne Angabe ein Strich. */
    public static String bereichNoetig(int punkte) {
        return punkte <= 0 ? "–" : Leistungseinheit.text(punkte + Sprache.t(" {LP} nötig", " {LP} needed"));
    }

    public static String bereichPunkte(int punkte) {
        return Leistungseinheit.text(punkte + " {LP}");
    }

    // Ablauf
    public static final List<String> HILFE_HANDBUCH_SCHRITTE = Sprache.englisch()
            ? List.of("Find the module handbook of your degree program on your department's website or in Stine under the examination and study regulations.",
                    "Download it as a PDF.", "Click “Choose PDF” here and select the file.")
            : List.of("Suche das Modulhandbuch deines Studiengangs auf der Webseite deines Fachbereichs oder in Stine unter den Prüfungs- und Studienordnungen.", "Lade es als PDF herunter.", "Klicke hier auf „PDF auswählen“ und wähle die Datei.");
    /** Die Wegbeschreibung zum Leistungskonto: EIN Wortlaut für den Schritt und das Hilfe-Popover. */
    public static final List<String> HILFE_KONTO_SCHRITTE = Sprache.englisch()
            ? List.of("In Stine, hover over “Studium” at the top.",
                    "Then, under “Prüfungen”, click “Leistungskonto”.", "Press Ctrl + A and Ctrl + C there and paste the text here.",
                    "The whole page can be copied; the app ignores the rest.")
            : List.of("Fahre in Stine oben mit der Maus über „Studium“.",
                    "Klicke dann unter „Prüfungen“ auf „Leistungskonto“.", "Drücke dort Strg + A und Strg + C und füge den Text hier ein.",
                    "Die ganze Seite darf dabei mit; die App ignoriert den Rest.");
    public static final String HILFE_TIPP = Sprache.t("Eine kurze Anleitung in einzelnen Schritten.", "A short step-by-step guide.");
    public static final String HILFE_LINK = Sprache.t("Wie geht das? ›", "How does it work? ›");
    public static final String ZURUECKSETZEN_TIPP = Sprache.t("Leert das Textfeld. Mit Strg + Z holst du den Text zurück.",
            "Clears the text field. Ctrl + Z brings the text back.");
    public static final String ZURUECKSETZEN = Sprache.t("Zurücksetzen", "Reset");
    public static final String KONTO_OPTIONAL = Sprache.t("Das Leistungskonto ist freiwillig. Ohne Leistungskonto werden alle Module als offen angelegt.",
            "The transcript is optional. Without it, all modules are created as open.");
    public static final String HANDBUCH_WEITER_GRUND = Sprache.t("Wähle zuerst das PDF mit dem Modulhandbuch.", "First choose the PDF with the module handbook.");
    public static final List<String> SCHRITTE = Sprache.englisch()
            ? List.of("Module handbook", "Transcript", "Target", "Preview")
            : List.of("Modulhandbuch", "Leistungskonto", "Ziel", "Vorschau");
    public static final String KONTO_TITEL = Sprache.t("Leistungskonto einfügen", "Paste transcript");
    // bleibt deutsch (nur der Vorsatz): UiRegelnTest prüft diese Zeile wörtlich; die Schritte dahinter sind zweisprachig
    public static final String KONTO_ANLEITUNG = "So findest du dein Leistungskonto: " + String.join(" ", HILFE_KONTO_SCHRITTE);
    public static final String KONTO_ANLEITUNG_EN = "How to find your transcript: " + String.join(" ", HILFE_KONTO_SCHRITTE);

    public static String kontoAnleitung() {
        return Sprache.englisch() ? KONTO_ANLEITUNG_EN : KONTO_ANLEITUNG;
    }
    public static final String ZWISCHENABLAGE = Sprache.t("Aus Zwischenablage einfügen", "Paste from clipboard");
    public static final String ZWISCHENABLAGE_LEER = Sprache.t("Die Zwischenablage ist leer. Kopiere zuerst den Text in Stine.",
            "The clipboard is empty. First copy the text in Stine.");
    public static final String SPERRE_HANDBUCH = Sprache.t("Zuerst das Modulhandbuch einlesen.", "Read the module handbook first.");
    public static final String SPERRE_ZIEL = Sprache.t("Zuerst das Ziel wählen und auf „Weiter“ klicken.", "First choose the target and click “Continue”.");
    public static final String ZURUECK_GRUND = Sprache.t("Das ist der erste Schritt.", "This is the first step.");
    public static final String WEITER = Sprache.t("Weiter", "Continue");
    public static final String ZURUECK = Sprache.t("Zurück", "Back");
    public static final String DATENSCHUTZ = Sprache.t(
            "Alles wird nur auf deinem Computer verarbeitet, nichts wird gesendet. Der Text und das PDF werden nicht gespeichert, nur die ausgelesenen Daten.",
            "Everything is processed on your computer only; nothing is sent. The text and the PDF are not saved, only the extracted data.");
    public static final String HANDBUCH_TITEL = Sprache.t("Modulhandbuch wählen", "Choose module handbook");
    public static final String HANDBUCH_ANLEITUNG = Sprache.t("Das Modulhandbuch deines Studiengangs findest du auf der Webseite deines Fachbereichs oder in Stine unter den Prüfungs- und Studienordnungen. Speichere es als PDF und wähle es hier aus.",
            "You can find the module handbook of your degree program on your department's website or in Stine under the examination and study regulations. Save it as a PDF and choose it here.");
    public static final String PDF_WAEHLEN = Sprache.t("PDF auswählen", "Choose PDF");
    public static final String KEINE_DATEI = Sprache.t("Keine Datei gewählt", "No file chosen");
    public static final String AUS_ENTWURF = Sprache.t("Aus dem Zwischenspeicher übernommen", "Restored from the draft");
    public static final String KONTO_AUS_ENTWURF = Sprache.t("Das Leistungskonto ist aus dem Zwischenspeicher übernommen. Zum Ändern füge es neu ein.",
            "The transcript was restored from the draft. To change it, paste it again.");
    public static final String PDF_FILTER = Sprache.t("PDF-Dateien", "PDF files");
    public static final String WIRD_GELESEN = Sprache.t("Wird gelesen", "Reading");
    public static final String ERFOLG = Sprache.t("Super, das hat geklappt.", "Great, that worked.");
    public static final String WEITER_HINWEIS = Sprache.t("Du kannst jetzt auf „Weiter“ klicken.", "You can now click “Continue”.");
    public static final String ZU_LANGE = Sprache.t("Das dauert ungewöhnlich lange.", "This is taking unusually long.");
    public static final String ERNEUT_VERSUCHEN = Sprache.t("Erneut versuchen", "Try again");
    /** Wenn beim Lesen etwas Unerwartetes passiert: kein Fachwort, ein klarer nächster Schritt. */
    public static final String KONTO_NICHT_GELESEN = Sprache.t(
            "Das Leistungskonto konnte nicht gelesen werden. Kopiere den ganzen Text aus Stine noch einmal und füge ihn ein.",
            "The transcript could not be read. Copy the whole text from Stine again and paste it.");
    public static final String UEBERSPRINGEN = Sprache.t("Überspringen", "Skip");
    public static final String HANDBUCH_FEHLER_TIPP = Sprache.t("Wähle die Datei noch einmal oder eine andere Datei.", "Choose the file again or another file.");
    public static final String KONTO_FEHLER_TIPP = Sprache.t("Füge den Text noch einmal ein, oder leere das Feld und mache ohne Leistungskonto weiter.",
            "Paste the text again, or clear the field and continue without a transcript.");
    public static final String HANDBUCH_LIEST_GRUND = Sprache.t("Das Modulhandbuch wird noch gelesen.", "The module handbook is still being read.");
    public static final String HANDBUCH_FEHLER_GRUND = Sprache.t("Das Modulhandbuch konnte nicht gelesen werden. Wähle eine andere Datei.",
            "The module handbook could not be read. Choose another file.");
    public static final String KONTO_LIEST_GRUND = Sprache.t("Der Text wird noch gelesen.", "The text is still being read.");
    public static final String KONTO_FEHLER_GRUND = Sprache.t("Der Text konnte nicht gelesen werden. Füge ihn noch einmal ein oder leere das Feld.",
            "The text could not be read. Paste it again or clear the field.");

    public static String handbuchGelesen(int module) {
        return Sprache.englisch() ? "Module handbook read: " + module + (module == 1 ? " module." : " modules.")
                : "Modulhandbuch gelesen: " + module + (module == 1 ? " Modul." : " Module.");
    }

    public static String kontoGelesen(int module, long bestanden) {
        return Sprache.englisch() ? "Transcript read: " + module + (module == 1 ? " module, " : " modules, ") + bestanden + " passed."
                : "Leistungskonto gelesen: " + module + (module == 1 ? " Modul, " : " Module, ") + bestanden + " bestanden.";
    }
    public static final String PROFIL_TITEL = Sprache.t("Profil für den Import", "Profile for the import");
    public static final String PROFIL_ANLEITUNG = Sprache.t("Gib dem neuen Profil einen Namen und prüfe die Angaben. Sie sind aus deinen Dateien vorbelegt und du kannst sie ändern.",
            "Give the new profile a name and check the details. They are prefilled from your files and you can change them.");
    public static final String ZURUECK_ZUR_VORSCHAU = Sprache.t("Zurück", "Back");
    public static final String PROFIL_WIRD_ANGELEGT = Sprache.t("Das Profil wird angelegt.", "The profile is being created.");
    public static final String DATEN_WERDEN_IMPORTIERT = Sprache.t("Die Daten werden importiert.", "The data is being imported.");
    public static final String OEFFNEN_TITEL = Sprache.t("Import fertig", "Import done");
    public static final String OEFFNEN_FRAGE = Sprache.t("Neues Profil jetzt öffnen?", "Open the new profile now?");
    public static final String OEFFNEN = Sprache.t("Öffnen", "Open");
    public static final String SPAETER = Sprache.t("Später", "Later");
    public static final String FEHLER_ALLGEMEIN = Sprache.t("Der Import hat nicht geklappt. Es wurde nichts gespeichert.",
            "The import failed. Nothing was saved.");

    /** Beschriftung eines Schritts in der Anzeige: "2 Modulhandbuch", erledigt "✓ Leistungskonto". */
    public static String schrittText(int index, boolean erledigt) {
        return (erledigt ? "✓" : String.valueOf(index + 1)) + " " + SCHRITTE.get(index);
    }

    public static String erfolg(int module, String profilName) {
        return Sprache.englisch() ? "Import done: " + module + (module == 1 ? " module" : " modules") + " in profile " + profilName
                : "Import fertig: " + module + (module == 1 ? " Modul" : " Module") + " in Profil " + profilName;
    }

    public static String importFehler(Throwable grund) {
        return grund instanceof IllegalArgumentException && grund.getMessage() != null && !grund.getMessage().isBlank()
                ? FEHLER_ALLGEMEIN + " " + grund.getMessage() : FEHLER_ALLGEMEIN;
    }

    public static String dateiFehler(Throwable grund) {
        return grund instanceof ImportFehler ? grund.getMessage() : HANDBUCH_DATEI;
    }

    // Import
    public static String angabenVerworfen(String modul, String grund) {
        return Sprache.englisch() ? "For the module \"" + kurz(modul) + "\", handbook details are not possible and were not imported: " + grund
                + " You can enter them in the module yourself after the import."
                : "Beim Modul \"" + kurz(modul) + "\" sind Angaben aus dem Handbuch nicht möglich und wurden nicht übernommen: " + grund
                + " Du kannst sie nach dem Import im Modul selbst eintragen.";
    }

    public static String noteVerworfen(String modul) {
        return Sprache.englisch() ? "The grade of the module \"" + kurz(modul) + "\" is not a valid grade. The module is created as passed without a grade."
                : "Die Note des Moduls \"" + kurz(modul) + "\" ist keine gültige Note. Das Modul wird als bestanden ohne Note angelegt.";
    }

    private static String kurz(String text) {
        String t = text == null ? "" : text.strip();
        return t.length() > 40 ? t.substring(0, 40) : t;
    }

    // ---------------------------------------------------------------- Ziel: neues oder bestehendes Profil

    public static final String ZIEL_TITEL = Sprache.t("Wohin soll importiert werden?", "Where should the import go?");
    public static final String ZIEL_NEU = Sprache.t("Neues Profil anlegen", "Create new profile");
    public static final String ZIEL_BESTEHEND = Sprache.t("In ein bestehendes Profil importieren", "Import into an existing profile");
    public static final String ZIEL_PROFIL = Sprache.t("Profil", "Profile");
    /** Runde 10 (Prüfung 26.11.): Aus den Einstellungen gibt es kein Ziel zu wählen, nur Ergänzen oder Ersetzen. */
    public static final String ZIEL_TITEL_AKTUELL = Sprache.t("Wie soll importiert werden?", "How should the import work?");

    public static String zielAktuell(String profil) {
        return Sprache.englisch() ? "The import goes into your profile “" + profil + "”."
                : "Der Import geht in dein Profil „" + profil + "“.";
    }
    public static final String ZIEL_ERSETZEN = Sprache.t("Bisherige Studiumsdaten ersetzen", "Replace existing study data");
    public static final String ZIEL_ERSETZEN_SATZ = Sprache.t("Löscht Bereiche, Module und Versuche dieses Profils und legt sie neu an.",
            "Deletes this profile's areas, modules and attempts and creates them anew.");
    public static final String ZIEL_ERGAENZEN = Sprache.t("Mit den Daten ergänzen", "Add the data");
    public static final String ZIEL_ERGAENZEN_SATZ = Sprache.t("Behält alles, was schon da ist, und fügt nur Neues hinzu.",
            "Keeps everything that is already there and only adds new things.");
    /** Runde 12 (R10-4): Profil ohne Bereiche, Module und Versuche: keine Wahl, nur dieser Hinweis. */
    public static final String ZIEL_NEU_HINZU = Sprache.t("Neu hinzufügen", "Add as new");
    public static final String ZIEL_NEU_HINZU_SATZ = Sprache.t("Dein Profil hat noch keine Studiumsdaten. Sie kommen neu dazu, "
            + "und die Angaben aus dem Leistungskonto ergänzen die Stammdaten deines Profils.",
            "Your profile has no study data yet. It is added as new, "
            + "and the details from the transcript complete your profile's personal details.");
    public static final String ZIEL_KEIN_PROFIL = Sprache.t("Es gibt noch kein Profil. Lege ein neues Profil an.", "There is no profile yet. Create a new profile.");
    public static final String PROFIL_NICHT_GEFUNDEN = Sprache.t("Dieses Profil gibt es nicht mehr.", "This profile no longer exists.");
    /** Runde 10: Bezeichnung, wenn weder Profil noch Stine einen Studiengang nennen. */
    public static final String STUDIUM_OHNE_NAME = "Studium"; // bleibt deutsch: wird als Studiengangsname gespeichert
    public static final String FELD_EMPFOHLENES_SEMESTER = Sprache.t("Empfohlenes Semester", "Recommended semester");

    // Vorschau beim Ergänzen
    public static final String STATUS_NEU = Sprache.t("neu", "new");
    public static final String STATUS_VORHANDEN = Sprache.t("vorhanden", "existing");
    public static final String BEREICH_NEU = Sprache.t("neu", "new");
    public static final String BEREICH_VORHANDEN = Sprache.t("vorhanden", "existing");

    public static final String STATUS_VERSUCH = Sprache.t("Stand aus dem Leistungskonto", "Status from the transcript");
    public static final String FELD_VORAUSSETZUNGEN = Sprache.t("Voraussetzungen", "Prerequisites");

    public static String statusErgaenzt(List<String> felder) {
        return Sprache.englisch() ? "will be completed (" + felder.size() + (felder.size() == 1 ? " field)" : " fields)")
                : "wird ergänzt (" + felder.size() + (felder.size() == 1 ? " Feld)" : " Felder)");
    }

    /** Tooltip der Statuszelle: die Felder, die ergänzt werden, und der Hinweis zum Titel; null, wenn es nichts zu erklären gibt. */
    public static String statusTipp(boolean ergaenzt, List<String> felder, boolean titelAbweicht) {
        List<String> teile = new java.util.ArrayList<>();
        if (ergaenzt) {
            teile.add(statusErgaenztTipp(felder));
        }
        if (titelAbweicht) {
            teile.add(STATUS_TITEL_TIPP);
        }
        return teile.isEmpty() ? null : String.join(" ", teile);
    }

    /** Die Felder, die ergänzt werden, für den Tooltip. */
    public static String statusErgaenztTipp(List<String> felder) {
        return Sprache.t("Wird ergänzt: ", "Will be completed: ") + String.join(", ", felder);
    }

    public static String zusammenfassungErgaenzen(long neu, long ergaenzt, long vorhanden) {
        return Sprache.englisch()
                ? neu + (neu == 1 ? " new module, " : " new modules, ") + ergaenzt + (ergaenzt == 1 ? " will be completed, " : " will be completed, ")
                        + vorhanden + " already existing"
                : neu + (neu == 1 ? " neues Modul, " : " neue Module, ") + ergaenzt + (ergaenzt == 1 ? " wird ergänzt, " : " werden ergänzt, ")
                        + vorhanden + " schon vorhanden";
    }

    public static String bereichPunkteAbweichung(String bereich, int vorhanden, int importiert) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "In the area “" + bereich + "”, your profile needs " + vorhanden + " {LP}, the import says " + importiert
                        + " {LP}. It stays at " + vorhanden + " {LP}."
                : "Im Bereich „" + bereich + "“ sind im Profil " + vorhanden + " {LP} nötig, im Import " + importiert
                        + " {LP}. Es bleibt bei " + vorhanden + " {LP}.");
    }

    /** Stufe "Bitte prüfen": Die nötigen LP eines neuen Bereichs wurden gekappt, weil das Profil sonst mehr LP verlangt als es hat. */
    public static String bereichPunkteGekuerzt(String bereich, int imProfil, int laut, int gesamt) {
        return Leistungseinheit.text(Sprache.englisch()
                ? "{LP} needed for " + bereich + ": " + laut + " {LP} per transcript, " + imProfil
                        + " {LP} in the profile, because otherwise the profile would require more than " + gesamt + " {LP}. You can change this in the area after the import."
                : "Nötige {LP} für " + bereich + ": " + laut + " {LP} laut Konto, " + imProfil
                        + " {LP} im Profil, weil das Profil sonst mehr als " + gesamt + " {LP} verlangt. Du kannst das nach dem Import im Bereich ändern.");
    }

    /** Im Schritt Ziel bei „Mit den Daten ergänzen“, wenn das Profil schon Bereiche mit nötigen LP hat. */
    public static String zielBereicheHinweis() {
        return Leistungseinheit.text(Sprache.t("Dein Profil hat schon Bereiche mit nötigen {LP}. "
                + "Beim Ergänzen kommen die importierten Bereiche dazu, deine bisherigen bleiben unverändert.",
                "Your profile already has areas with required {LP}. "
                + "When adding, the imported areas are added and your existing ones stay unchanged."));
    }

    public static String titelImProfilWeichtAb(String kuerzel, String imProfil, String imHandbuch) {
        return Sprache.englisch() ? "The title differs (" + kuerzel + ", title in profile: “" + imProfil + "”, title in handbook: “" + imHandbuch
                + "”). The module stays as it is."
                : "Der Titel weicht ab (" + kuerzel + ", Titel im Profil: „" + imProfil + "“, Titel im Handbuch: „" + imHandbuch
                + "“). Das Modul bleibt, wie es ist.";
    }

    public static final String STATUS_TITEL_WEICHT_AB = Sprache.t("Titel anders", "Title differs");
    public static final String STATUS_TITEL_TIPP = Sprache.t("Der Titel im Profil ist ein anderer als im Handbuch. Das Modul bleibt, wie es ist.",
            "The title in the profile differs from the handbook. The module stays as it is.");

    public static String statusMitTitel(String status, boolean titelWeichtAb) {
        return titelWeichtAb ? status + ", " + STATUS_TITEL_WEICHT_AB : status;
    }

    public static String nameDoppeltImProfil(String name, String neu) {
        return Sprache.englisch() ? "A module “" + name + "” already exists in the profile with a different code. The new module is called “" + neu + "”."
                : "Ein Modul „" + name + "“ gibt es im Profil schon, mit anderem Kürzel. Das neue Modul heißt „" + neu + "“.";
    }

    public static String versuchPruefen(String kuerzel, String name) {
        return (kuerzel == null ? "" : kuerzel + " ") + name + Sprache.t(
                ": Im Leistungskonto ist das Modul bestanden, im Profil hat es aber schon andere Versuche. Es wurde nichts geändert.",
                ": The transcript says the module is passed, but the profile already has other attempts. Nothing was changed.");
    }

    // Bestätigung vor dem Import
    public static final String BESTAETIGEN_IMPORTIEREN = Sprache.t("Importieren?", "Import?");
    public static final String BESTAETIGEN_NEU = Sprache.t("Es wird ein neues Profil angelegt. Dein bisheriges Profil bleibt unverändert.",
            "A new profile will be created. Your current profile stays unchanged.");
    public static final String ERSETZEN_TITEL = Sprache.t("Bisherige Studiumsdaten ersetzen?", "Replace existing study data?");
    public static final String ERSETZEN = Sprache.t("Ersetzen", "Replace");

    public static String bestaetigenErgaenzen(String profil) {
        return Sprache.englisch() ? "The data will be added to your profile " + profil + ". Existing data stays unchanged."
                : "Die Daten werden deinem Profil " + profil + " hinzugefügt. Vorhandenes bleibt unverändert.";
    }

    public static String bestaetigenErsetzen(ErsetzenFolgen f) {
        // Runde 13c: Zahlen statt Sätze, je Folge ein Absatz (= ein Punkt der Rückfrage)
        if (Sprache.englisch()) {
            String loeschen = "Deleted: " + f.bereiche() + (f.bereiche() == 1 ? " area, " : " areas, ")
                    + f.module() + (f.module() == 1 ? " module, " : " modules, ") + f.versuche() + (f.versuche() == 1 ? " attempt" : " attempts")
                    + (f.semesterplanEintraege() > 0 ? " (" + f.semesterplanEintraege() + " in the semester plan)" : "");
            String kalender = f.kalenderOhneModulbezug() == 0 ? "" : "\n\n" + f.kalenderOhneModulbezug()
                    + (f.kalenderOhneModulbezug() == 1 ? " calendar entry stays" : " calendar entries stay") + " without a module link";
            return loeschen + kalender + "\n\nThis cannot be undone. To lose nothing, choose “Add the data”.";
        }
        String loeschen = "Gelöscht: " + f.bereiche() + (f.bereiche() == 1 ? " Bereich, " : " Bereiche, ")
                + f.module() + (f.module() == 1 ? " Modul, " : " Module, ") + f.versuche() + (f.versuche() == 1 ? " Versuch" : " Versuche")
                + (f.semesterplanEintraege() > 0 ? " (" + f.semesterplanEintraege() + " im Semesterplan)" : "");
        String kalender = f.kalenderOhneModulbezug() == 0 ? "" : "\n\n" + f.kalenderOhneModulbezug()
                + (f.kalenderOhneModulbezug() == 1 ? " Kalendereintrag bleibt" : " Kalendereinträge bleiben") + " ohne Modulbezug";
        return loeschen + kalender + "\n\nNicht rückgängig zu machen. Nichts verlieren: „Ergänzen“ wählen.";
    }

    public static final String OEFFNEN_FRAGE_BESTEHEND = Sprache.t("Dieses Profil jetzt öffnen?", "Open this profile now?");

    public static String erfolgErgaenzt(int neu, int ergaenzt, String profil) {
        return Sprache.englisch()
                ? "Import done: " + neu + (neu == 1 ? " new module, " : " new modules, ") + ergaenzt + " completed in profile " + profil
                : "Import fertig: " + neu + (neu == 1 ? " neues Modul, " : " neue Module, ") + ergaenzt + " ergänzt in Profil " + profil;
    }
}
