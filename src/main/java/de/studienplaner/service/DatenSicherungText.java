package de.studienplaner.service;

import java.util.Optional;

/** Texte zur Datensicherung beim Start (kurz und ohne Fachwörter). */
public final class DatenSicherungText {

    private DatenSicherungText() {
    }

    /** Als WARNUNG im Statusband, wenn die Kopie nicht geklappt hat. */
    public static final String KOPIERFEHLER = "Die Sicherung der Daten beim Start hat nicht geklappt. Die App läuft trotzdem.";

    /** Optionen, Block Daten: reine Anzeige, kein Schalter. */
    public static final String ORDNER_TITEL = "Datenordner und Sicherung";
    public static final String KEINE_SICHERUNG = "Letzte Sicherung: noch keine";

    private static final java.time.format.DateTimeFormatter ANZEIGE =
            java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm 'Uhr'");

    public static String ordnerZeile(java.nio.file.Path datenordner) {
        return "Datenordner: " + datenordner;
    }

    public static String letzteZeile(Optional<java.time.LocalDateTime> letzte) {
        return letzte.map(zeit -> "Letzte Sicherung: " + ANZEIGE.format(zeit)).orElse(KEINE_SICHERUNG);
    }

    /** Verlust-Warnung beim Start (WARNUNG): die Teile kommen aus {@link #teilStatt} und {@link #profileFehlen}. */
    public static String datenFehlen(java.util.List<String> teile) {
        return "Es fehlen Daten: " + String.join(", ", teile) + ". Sicherungen liegen im Sicherungsordner (Optionen, Reiter Allgemein, Ordner).";
    }

    public static String teilStatt(String name, int ist, int war) {
        return name + " " + ist + " statt " + war;
    }

    /** Nur wenn die Zahl der Profile stimmt, aber ein gespeichertes Profil nicht mehr da ist (zum Beispiel ersetzt). */
    public static String profileFehlen(int anzahl) {
        return anzahl == 1 ? "ein Profil fehlt" : anzahl + " Profile fehlen";
    }

    /** Die Verlust-Warnung mit dem Rückweg: dem neuesten SQL-Export (voller Pfad); ohne Export bleibt sie unverändert. */
    public static String mitExport(String warnung, Optional<java.nio.file.Path> export) {
        return export.map(datei -> warnung + " Rückweg: Der neueste SQL-Export liegt hier: " + datei + ".").orElse(warnung);
    }

    /** Der Knopf in der Verlust-Warnung: der aktuelle Stand gilt ab jetzt als der richtige. */
    public static final String UEBERNEHMEN = "Stand übernehmen";
    public static final String UEBERNEHMEN_TIPP = "Wenn die Daten so richtig sind: Der aktuelle Stand gilt dann als Vergleich für künftige Starts.";
    public static final String UEBERNOMMEN = "Der aktuelle Stand gilt jetzt als Vergleich.";

    /** Die Verlust-Warnung mit dem Ordner, den die Datenbank wirklich geöffnet hat. */
    public static String mitOrdner(String warnung, java.nio.file.Path datenordner) {
        return warnung + " Geöffneter Datenordner: " + datenordner + ".";
    }

    /** Wenn die Datenbank nicht dort liegt, wo gesichert wird (zum Beispiel durch eine von außen gesetzte URL). */
    public static String andererOrdner(java.nio.file.Path geoeffnet, java.nio.file.Path gesichert) {
        return "Die Datenbank liegt in " + geoeffnet + ", gesichert wird aber in " + gesichert + ".";
    }

    /** WARNUNG beim Start: der Kopf der Datenbankdatei zeigt einen älteren Stand als zuletzt geschrieben; mit Verweis auf die neueste saubere Sicherung. */
    public static String zurueckgesetzt(Optional<String> saubereSicherung) {
        return "Die Datenbankdatei wirkt zurückgesetzt, die Daten sind womöglich älter als beim letzten Beenden. "
                + saubereSicherung.map(name -> "Neueste saubere Sicherung: " + name + " (im Sicherungsordner).")
                        .orElse("Eine saubere Sicherung gibt es noch nicht, Sicherungen liegen im Sicherungsordner (Optionen, Reiter Allgemein, Ordner).");
    }

    /** Dialog beim Start, wenn Daten fehlen und ein vollständiger SQL-Export da ist (Zahlen: was im Export steht, was die Datenbank jetzt hat). */
    public static final String WIEDERHERSTELLEN_TITEL = "Aus dem letzten SQL-Export wiederherstellen?";
    public static final String WIEDERHERSTELLEN_JA = "Wiederherstellen";
    public static final String WIEDERHERSTELLEN_NEIN = "Nicht jetzt";

    public static String wiederherstellenFrage(String exportName, DatenStand export, DatenStand jetzt) {
        return "Der Export " + exportName + " ist vollständig geprüft und enthält " + zusammen(export) + ". Die Datenbank hat jetzt " + zusammen(jetzt)
                + ".\n\nVor dem Tausch wird die jetzige Datenbank kopiert und nichts gelöscht. Der Tausch geschieht beim nächsten Start; schließe die App danach selbst.";
    }

    public static String zusammen(DatenStand s) {
        return s.profile() + " Profile, " + s.module() + " Module, " + s.versuche() + " Versuche";
    }

    public static final String VORGEMERKT = "Vorgemerkt: Beim nächsten Start wird aus dem Export wiederhergestellt. Schließe die App jetzt.";
    public static final String VORMERKEN_FEHLER = "Das Vormerken hat nicht geklappt. Die Daten sind unverändert.";

    public static String wiederhergestellt(String exportName, DatenStand stand, Optional<String> kopie) {
        return "Wiederhergestellt aus " + exportName + ": " + zusammen(stand) + "."
                + kopie.map(k -> " Die Datenbank davor liegt als " + k + " im Sicherungsordner.").orElse("");
    }

    public static String wiederherstellenFehler(String grund) {
        return "Die Wiederherstellung wurde nicht ausgeführt (" + grund + "). Die Datenbank ist unverändert.";
    }

    public static final String LAEUFT_SCHON_TITEL = FensterText.NAME + " läuft schon";

    /** Beim zweiten Start auf demselben Datenordner (Hinweisfenster, danach beendet sich die App). */
    public static String laeuftSchon(java.util.Optional<Long> nummer) {
        return FensterText.NAME + " läuft schon" + nummer.map(n -> " (Prozess " + n + ")").orElse("")
                + ". Zwei Fenster auf denselben Daten können Daten zerstören. Schließe das andere Fenster und starte dann neu.";
    }

    /** WARNUNG beim Start: Die Prüfung der geschlossenen Datei nach dem letzten Beenden ergab andere Zahlen als davor (Format der Zahlen: Profile,Module,Versuche). */
    public static String sauberAbweichung(String erwartet, String gefunden) {
        return "Beim letzten Beenden wurde die Datenbank nicht vollständig gespeichert (Profile, Module, Versuche: erwartet " + erwartet
                + ", gefunden " + (gefunden.equals("unlesbar") ? "nicht lesbar" : gefunden)
                + "). Die Kopie liegt als verdächtig im Sicherungsordner, geprüfte Sicherungen heißen sauber.";
    }

    /** Die Meldung zum Ergebnis; leer, wenn es nichts zu sagen gibt (erstellt, übersprungen, erste Installation). */
    public static Optional<String> meldung(DatenSicherung.Ergebnis ergebnis) {
        return ergebnis.status() == DatenSicherung.Status.FEHLER ? Optional.of(KOPIERFEHLER) : Optional.empty();
    }
}
