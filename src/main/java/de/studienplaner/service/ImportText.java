package de.studienplaner.service;

import java.util.List;

/** Alle Texte des Stine-Imports an einer Stelle (Fehler und Warnungen in einfachen Worten, ohne Auslassungspunkte). */
public final class ImportText {

    private ImportText() {
    }

    // Leistungskonto
    public static final String KONTO_LEER = "Es wurde kein Text eingefügt. Kopiere den Text aus Stine und füge ihn hier ein.";
    public static final String KONTO_UNLESBAR =
            "Das sieht nicht nach einem Leistungskonto aus. Kopiere den Text aus Stine noch einmal vollständig.";
    public static final String KONTO_ENDE =
            "Der Text endet früher als erwartet. Kopiere den Text aus Stine noch einmal vollständig.";
    public static final String KONTO_SCHLUSS_FEHLT = "Die Schlusszeilen mit den Gesamtangaben fehlen.";

    public static String unbekannteZeile(String zeile) {
        return "Diese Zeile wurde nicht verstanden und übersprungen: \"" + kurz(zeile) + "\".";
    }

    public static String unbekannterStatus(String status) {
        return "Der Status \"" + kurz(status) + "\" ist neu. Er wurde als Text übernommen.";
    }

    public static String unleserlicheNote(String note) {
        return "Die Note \"" + kurz(note) + "\" ist nicht plausibel und wurde ignoriert.";
    }

    public static String modulOhneAbschluss(String kuerzel) {
        return "Das Modul " + kuerzel + " ist unvollständig kopiert und wurde nicht gelesen.";
    }

    public static String zuvielZahlen(String kuerzel) {
        return "Beim Modul " + kuerzel + " stehen mehr Zahlen als erwartet. Die überzähligen wurden ignoriert.";
    }

    public static String bereichSumme(String bereich, String gezaehlt, String angegeben) {
        return Leistungseinheit.text("Im Bereich \"" + kurz(bereich) + "\" ergeben die bestandenen Module " + gezaehlt
                + " {LP}, angegeben sind " + angegeben + " {LP}.");
    }

    public static String gesamtSumme(String gezaehlt, String angegeben) {
        return Leistungseinheit.text("Alle bestandenen Module ergeben " + gezaehlt + " {LP}, angegeben sind " + angegeben
                + " {LP}.");
    }

    public static String mindestSumme(String summe, String erforderlich) {
        return Leistungseinheit.text("Die Bereiche verlangen zusammen " + summe + " {LP}, für den Abschluss sind "
                + erforderlich + " {LP} erforderlich.");
    }

    // Modulhandbuch
    public static final String HANDBUCH_LEER = "Das PDF enthält keinen lesbaren Text. Ist es ein eingescanntes Dokument?";
    public static final String HANDBUCH_UNLESBAR =
            "Das sieht nicht nach einem Modulhandbuch aus. Wähle das PDF mit den Modulbeschreibungen deines Studiengangs.";
    public static final String HANDBUCH_DATEI = "Die Datei konnte nicht als PDF gelesen werden. Wähle eine andere Datei.";

    public static String feldUnlesbar(String kuerzel, String feld) {
        return "Beim Modul " + kuerzel + " konnte \"" + feld + "\" nicht gelesen werden. Das Feld bleibt leer.";
    }

    public static String kuerzelFehlt(int seite) {
        return "Auf Seite " + seite + " beginnt ein Modul ohne Kürzel. Es wurde übersprungen.";
    }

    public static String doppeltesModul(String kuerzel) {
        return "Das Kürzel " + kuerzel + " steht mehrfach im Handbuch. Das erste Modul gilt.";
    }

    // Abgleich
    public static String andererStudiengang(String konto, String handbuch) {
        return "Das Modulhandbuch gehört vermutlich zu einem anderen Studiengang (Leistungskonto: \"" + kurz(konto)
                + "\", Handbuch: \"" + kurz(handbuch) + "\"). Prüfe, ob du das richtige PDF gewählt hast.";
    }

    public static String nichtImHandbuch(String kuerzel, String titel) {
        return "Das Modul " + kuerzel + " (" + kurz(titel)
                + ") steht nicht im Handbuch. Es wird nur mit den Angaben aus dem Leistungskonto angelegt.";
    }

    public static String ohneKuerzel(String titel) {
        return "Das Modul \"" + kurz(titel)
                + "\" hat im Leistungskonto kein Kürzel. Es wird nur mit den Angaben aus dem Leistungskonto angelegt.";
    }

    public static String doppeltImKonto(String kuerzel) {
        return "Das Kürzel " + kuerzel + " steht im Leistungskonto mehrfach.";
    }

    public static String titelWeichtAb(String kuerzel, String konto, String handbuch) {
        return "Beim Modul " + kuerzel + " heißt der Titel im Leistungskonto \"" + kurz(konto) + "\", im Handbuch \""
                + kurz(handbuch) + "\". Der Titel aus dem Handbuch gilt.";
    }

    public static String punkteWeichenAb(String kuerzel, String konto, String handbuch) {
        return Leistungseinheit.text("Beim Modul " + kuerzel + " stehen " + konto + " {LP} im Leistungskonto, aber "
                + handbuch + " {LP} im Handbuch.");
    }

    public static String kuerzelWeichtAb(String kuerzel, String handbuch) {
        return "Das Modul " + kuerzel + " wurde über den Titel gefunden. Im Handbuch heißt das Kürzel " + handbuch + ".";
    }

    public static String pflichtFehlt(String kuerzel, String titel) {
        return "Das Pflichtmodul " + kuerzel + " (" + kurz(titel) + ") steht im Handbuch, aber nicht im Leistungskonto.";
    }

    // Vorschau
    /** Festes Präfix der Kürzel, die der Import für Module des freien Wahlbereichs ohne eigenes Kürzel vergibt. */
    public static final String FREIWAHL_PRAEFIX = "FW-";

    public static String keinWahlpflichtbereich(int anzahl) {
        return anzahl + " Wahlpflichtmodule aus dem Handbuch wurden nicht übernommen, weil das Leistungskonto keinen Wahlpflichtbereich hat.";
    }

    public static String punkteFehlen() {
        return Leistungseinheit.text("Die {LP} dieses Moduls sind unbekannt. Das Modul wird nicht importiert.");
    }

    public static String punkteGerundet() {
        return Leistungseinheit.text("Die {LP} dieses Moduls sind keine ganze Zahl und wurden gerundet.");
    }

    public static String anerkanntAlsBestanden() {
        return "Anerkannt: Das Modul wird als bestanden ohne Note übernommen.";
    }

    public static String voraussetzungOder(String text) {
        return "Die Voraussetzung \"" + kurz(text) + "\" enthält ein Oder und wird nicht übernommen. Trage sie bei Bedarf selbst ein.";
    }

    public static String voraussetzungOhneModul(String kuerzel) {
        return "Die Voraussetzung " + kuerzel + " wird nicht übernommen, weil es dieses Modul im Import nicht gibt.";
    }

    public static String voraussetzungUnklar(String text) {
        return "Die Voraussetzung \"" + kurz(text) + "\" wurde nicht verstanden und wird nicht übernommen.";
    }

    public static String beiModul(String kuerzel, String titel, String hinweis) {
        return (kuerzel != null ? kuerzel + " " : "") + kurz(titel) + ": " + hinweis;
    }

    public static String kuerzelDoppelt(String wunsch, String vergeben) {
        return "Das Kürzel " + wunsch + " ist schon vergeben. Dieses Modul bekommt " + vergeben + ".";
    }

    public static String voraussetzungEntfaellt(String modul, String ziel) {
        return "Die Voraussetzung \"" + kurz(ziel) + "\" bei \"" + kurz(modul) + "\" entfällt, weil dieses Modul nicht importiert wird.";
    }

    public static String gesamtAngehoben(int erforderlich, int summe) {
        return Leistungseinheit.text("Die Bereiche verlangen zusammen " + summe + " {LP}, mehr als die erforderlichen " + erforderlich
                + " {LP}. Die Gesamt-{LP} des Profils werden auf " + summe + " gesetzt.");
    }

    // Vorschau-Seite
    public static final String SEITE_TITEL = "Import aus Stine";
    public static final String SEITE_SATZ = "Das wird in ein neues Profil übernommen. Dein bisheriges Profil bleibt unverändert.";
    public static final String ERGEBNISSE_UEBERNEHMEN = "Bestandene Module mit Note eintragen";
    public static final String ERGEBNISSE_TIPP = "Ohne Haken werden alle Module als offen angelegt.";
    public static final String HINWEISE_TITEL = "Hinweise";
    public static final String IMPORTIEREN = "Importieren";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String NICHTS_GEWAEHLT = "Wähle mindestens ein Modul aus.";
    public static final String FARBE_TIPP = "Vorgeschlagene Farbe des Bereichs. Klicke, um eine andere zu wählen.";
    public static final String KUERZEL_TIPP = "Dieses Kürzel hat die App vergeben. Du kannst es ändern.";
    public static final String BEREICH_AUS = "Der ganze Bereich wird nicht importiert.";
    public static final String MARKE_HANDBUCH = "aus Handbuch";
    public static final String MARKE_STINE = "aus Stine";
    public static final String STATUS_OFFEN = "offen";

    public static String zusammenfassung(int bereiche, int module, long bestandene) {
        return bereiche + (bereiche == 1 ? " Bereich" : " Bereiche") + " · " + module + (module == 1 ? " Modul" : " Module") + " · "
                + (bestandene == 0 ? "keine bestandenen Module" : bestandene + (bestandene == 1 ? " bestandenes wird" : " bestandene werden")
                + " eingetragen");
    }

    public static String stufeTitel(ImportWarnung.Stufe stufe) {
        return switch (stufe) {
            case NICHT_UEBERNOMMEN -> "Nicht übernommen";
            case PRUEFEN -> "Bitte prüfen";
            case INFO -> "Zur Information";
        };
    }

    public static String hinweiseKopf(int anzahl) {
        return HINWEISE_TITEL + " (" + anzahl + ")";
    }

    public static String statusBestanden(String note) {
        return note == null ? "bestanden" : "bestanden " + note;
    }

    public static String statusNichtEingetragen() {
        return "bestanden, wird nicht eingetragen";
    }

    public static String bereichPunkteTipp(int summe, int mindest) {
        return Leistungseinheit.text("Summe der gewählten Module: " + summe + " {LP}. Der Bereich verlangt mindestens " + mindest
                + " {LP}.");
    }

    public static String bereichPunkte(int punkte) {
        return Leistungseinheit.text(punkte + " {LP}");
    }

    // Ablauf
    public static final List<String> SCHRITTE = List.of("Leistungskonto", "Modulhandbuch", "Vorschau", "Importieren");
    public static final String KONTO_TITEL = "Leistungskonto einfügen";
    public static final String KONTO_ANLEITUNG =
            "Öffne in Stine das Leistungskonto, markiere alles mit Strg + A, kopiere es mit Strg + C und füge den Text hier ein.";
    public static final String ZWISCHENABLAGE = "Aus Zwischenablage einfügen";
    public static final String ZWISCHENABLAGE_LEER = "Die Zwischenablage ist leer. Kopiere zuerst den Text in Stine.";
    public static final String WEITER = "Weiter";
    public static final String ZURUECK = "Zurück";
    public static final String KONTO_WEITER_GRUND = "Füge zuerst den Text aus Stine ein.";
    public static final String DATENSCHUTZ =
            "Alles wird nur auf deinem Computer verarbeitet, nichts wird gesendet. Der Text und das PDF werden nicht gespeichert, nur die ausgelesenen Daten.";
    public static final String HANDBUCH_TITEL = "Modulhandbuch wählen";
    public static final String HANDBUCH_ANLEITUNG =
            "Das Modulhandbuch (PDF) ergänzt deine Module um Prüfung, Voraussetzungen und Semester. Ohne Handbuch werden nur die Module deines Kontos angelegt, deren Punkte bekannt sind (meist die bestandenen).";
    public static final String PDF_WAEHLEN = "PDF auswählen";
    public static final String PDF_ENTFERNEN = "Ohne Handbuch";
    public static final String KEINE_DATEI = "Keine Datei gewählt";
    public static final String PDF_FILTER = "PDF-Dateien";
    public static final String WIRD_GELESEN = "Wird gelesen.";
    public static final String PROFIL_WIRD_ANGELEGT = "Das Profil wird angelegt.";
    public static final String BESTAETIGEN_TITEL = "Neues Profil anlegen?";
    public static final String OEFFNEN_TITEL = "Import fertig";
    public static final String OEFFNEN_FRAGE = "Neues Profil jetzt öffnen?";
    public static final String OEFFNEN = "Öffnen";
    public static final String SPAETER = "Später";
    public static final String FEHLER_ALLGEMEIN = "Der Import hat nicht geklappt. Es wurde nichts gespeichert.";

    /** Beschriftung eines Schritts in der Anzeige: "2 Modulhandbuch", erledigt "✓ Leistungskonto". */
    public static String schrittText(int index, boolean erledigt) {
        return (erledigt ? "✓" : String.valueOf(index + 1)) + " " + SCHRITTE.get(index);
    }

    public static String bestaetigenText(String dublettenHinweis) {
        String text = "Der Import legt ein neues Profil an. Dein bisheriges Profil bleibt unverändert.";
        return dublettenHinweis == null ? text : text + " " + dublettenHinweis;
    }

    public static String erfolg(int module, String profilName) {
        return "Import fertig: " + module + (module == 1 ? " Modul" : " Module") + " in Profil " + profilName;
    }

    public static String importFehler(Throwable grund) {
        return grund instanceof IllegalArgumentException && grund.getMessage() != null && !grund.getMessage().isBlank()
                ? FEHLER_ALLGEMEIN + " " + grund.getMessage() : FEHLER_ALLGEMEIN;
    }

    public static String dateiFehler(Throwable grund) {
        return grund instanceof ImportFehler ? grund.getMessage() : HANDBUCH_DATEI;
    }

    // Import
    public static final String PROFIL_NAME = "Stine-Import";

    public static String bereitsImportiert(String profilName) {
        return "Es gibt schon ein Profil \"" + kurz(profilName) + "\" aus einem früheren Import. Es bleibt unverändert. "
                + "Der neue Import legt ein weiteres Profil an.";
    }

    public static String angabenVerworfen(String modul, String grund) {
        return "Beim Modul \"" + kurz(modul) + "\" wurden Angaben aus dem Handbuch nicht übernommen: " + grund;
    }

    public static String noteVerworfen(String modul) {
        return "Die Note des Moduls \"" + kurz(modul) + "\" ist nicht gültig. Das Modul wird als bestanden ohne Note übernommen.";
    }

    private static String kurz(String text) {
        String t = text == null ? "" : text.strip();
        return t.length() > 40 ? t.substring(0, 40) : t;
    }
}
