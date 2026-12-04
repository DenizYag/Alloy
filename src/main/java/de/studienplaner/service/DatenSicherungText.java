package de.studienplaner.service;

import java.util.Optional;

/** Texte zur Datensicherung beim Start (kurz und ohne Fachwörter). */
public final class DatenSicherungText {

    private DatenSicherungText() {
    }

    /** Als WARNUNG im Statusband, wenn die Kopie nicht geklappt hat. */
    public static final String KOPIERFEHLER = Sprache.t("Die Sicherung der Daten beim Start hat nicht geklappt. Die App läuft trotzdem.",
            "Backing up your data at startup failed. The app keeps running.");

    /** Optionen, Block Daten: reine Anzeige, kein Schalter. */
    public static final String ORDNER_TITEL = Sprache.t("Datenordner und Sicherung", "Data folder and backup");
    public static final String KEINE_SICHERUNG = Sprache.t("Letzte Sicherung: noch keine", "Last backup: none yet");

    private static final java.time.format.DateTimeFormatter ANZEIGE = Sprache.englisch()
            ? java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")
            : java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm 'Uhr'");

    public static String letzteZeile(Optional<java.time.LocalDateTime> letzte) {
        return letzte.map(zeit -> Sprache.t("Letzte Sicherung: ", "Last backup: ") + ANZEIGE.format(zeit)).orElse(KEINE_SICHERUNG);
    }

    /** Verlust-Warnung beim Start (WARNUNG): die Teile kommen aus {@link #teilStatt} und {@link #profileFehlen}. */
    public static String datenFehlen(java.util.List<String> teile) {
        return Sprache.englisch()
                ? "Data is missing: " + String.join(", ", teile) + ". Backups are in the backup folder (Settings, General tab, Folders)."
                : "Es fehlen Daten: " + String.join(", ", teile) + ". Sicherungen liegen im Sicherungsordner (Optionen, Reiter Allgemein, Ordner).";
    }

    public static String teilStatt(String name, int ist, int war) {
        return Sprache.englisch() ? name + " " + ist + " instead of " + war : name + " " + ist + " statt " + war;
    }

    /** Nur wenn die Zahl der Profile stimmt, aber ein gespeichertes Profil nicht mehr da ist (zum Beispiel ersetzt). */
    public static String profileFehlen(int anzahl) {
        if (Sprache.englisch()) {
            return anzahl == 1 ? "one profile is missing" : anzahl + " profiles are missing";
        }
        return anzahl == 1 ? "ein Profil fehlt" : anzahl + " Profile fehlen";
    }

    /** Die Verlust-Warnung mit dem Rückweg: dem neuesten SQL-Export (voller Pfad); ohne Export bleibt sie unverändert. */
    public static String mitExport(String warnung, Optional<java.nio.file.Path> export) {
        return export.map(datei -> warnung + Sprache.t(" Rückweg: Der neueste SQL-Export liegt hier: ", " Way back: the latest SQL export is here: ") + datei + ".").orElse(warnung);
    }

    /** Der Knopf in der Verlust-Warnung: der aktuelle Stand gilt ab jetzt als der richtige. */
    public static final String UEBERNEHMEN = Sprache.t("Stand übernehmen", "Accept current state");
    public static final String UEBERNEHMEN_TIPP = Sprache.t("Wenn die Daten so richtig sind: Der aktuelle Stand gilt dann als Vergleich für künftige Starts.",
            "If the data is correct as it is: the current state then serves as the reference for future starts.");
    public static final String UEBERNOMMEN = Sprache.t("Der aktuelle Stand gilt jetzt als Vergleich.", "The current state is now the reference.");

    /** Die Verlust-Warnung mit dem Ordner, den die Datenbank wirklich geöffnet hat. */
    public static String mitOrdner(String warnung, java.nio.file.Path datenordner) {
        return warnung + Sprache.t(" Geöffneter Datenordner: ", " Opened data folder: ") + datenordner + ".";
    }

    /** Wenn die Datenbank nicht dort liegt, wo gesichert wird (zum Beispiel durch eine von außen gesetzte URL). */
    public static String andererOrdner(java.nio.file.Path geoeffnet, java.nio.file.Path gesichert) {
        return Sprache.englisch()
                ? "The database is in " + geoeffnet + ", but backups go to " + gesichert + "."
                : "Die Datenbank liegt in " + geoeffnet + ", gesichert wird aber in " + gesichert + ".";
    }

    /** WARNUNG beim Start: der Kopf der Datenbankdatei zeigt einen älteren Stand als zuletzt geschrieben; mit Verweis auf die neueste saubere Sicherung. */
    public static String zurueckgesetzt(Optional<String> saubereSicherung) {
        if (Sprache.englisch()) {
            return "The database file looks reset; the data may be older than at the last exit. "
                    + saubereSicherung.map(name -> "Latest clean backup: " + name + " (in the backup folder).")
                            .orElse("There is no clean backup yet; backups are in the backup folder (Settings, General tab, Folders).");
        }
        return "Die Datenbankdatei wirkt zurückgesetzt, die Daten sind womöglich älter als beim letzten Beenden. "
                + saubereSicherung.map(name -> "Neueste saubere Sicherung: " + name + " (im Sicherungsordner).")
                        .orElse("Eine saubere Sicherung gibt es noch nicht, Sicherungen liegen im Sicherungsordner (Optionen, Reiter Allgemein, Ordner).");
    }

    /** Dialog beim Start, wenn Daten fehlen und ein vollständiger SQL-Export da ist (Zahlen: was im Export steht, was die Datenbank jetzt hat). */
    public static final String WIEDERHERSTELLEN_TITEL = Sprache.t("Aus dem letzten SQL-Export wiederherstellen?", "Restore from the latest SQL export?");
    public static final String WIEDERHERSTELLEN_JA = Sprache.t("Wiederherstellen", "Restore");
    public static final String WIEDERHERSTELLEN_NEIN = Sprache.t("Nicht jetzt", "Not now");

    public static String wiederherstellenFrage(String exportName, DatenStand export, DatenStand jetzt) {
        return Sprache.englisch()
                ? "Export " + exportName + " (verified): " + zusammen(export) + "\nNow: " + zusammen(jetzt)
                + "\n\nThe current database is copied first, nothing is deleted.\n\nThe swap happens at the next start; close the app afterwards."
                : "Export " + exportName + " (geprüft): " + zusammen(export) + "\nJetzt: " + zusammen(jetzt)
                + "\n\nDie jetzige Datenbank wird vorher kopiert, nichts gelöscht.\n\nDer Tausch geschieht beim nächsten Start; schließe die App danach.";
    }

    public static String zusammen(DatenStand s) {
        return Sprache.englisch()
                ? s.profile() + " profiles, " + s.module() + " modules, " + s.versuche() + " attempts"
                : s.profile() + " Profile, " + s.module() + " Module, " + s.versuche() + " Versuche";
    }

    public static final String VORGEMERKT = Sprache.t("Vorgemerkt: Beim nächsten Start wird aus dem Export wiederhergestellt. Schließe die App jetzt.",
            "Scheduled: at the next start the export is restored. Close the app now.");
    public static final String VORMERKEN_FEHLER = Sprache.t("Das Vormerken hat nicht geklappt. Die Daten sind unverändert.",
            "Scheduling failed. The data is unchanged.");

    public static String wiederhergestellt(String exportName, DatenStand stand, Optional<String> kopie) {
        if (Sprache.englisch()) {
            return "Restored from " + exportName + ": " + zusammen(stand) + "."
                    + kopie.map(k -> " The previous database is in the backup folder as " + k + ".").orElse("");
        }
        return "Wiederhergestellt aus " + exportName + ": " + zusammen(stand) + "."
                + kopie.map(k -> " Die Datenbank davor liegt als " + k + " im Sicherungsordner.").orElse("");
    }

    public static String wiederherstellenFehler(String grund) {
        return Sprache.englisch()
                ? "The restore was not carried out (" + grund + "). The database is unchanged."
                : "Die Wiederherstellung wurde nicht ausgeführt (" + grund + "). Die Datenbank ist unverändert.";
    }

    public static final String LAEUFT_SCHON_TITEL = FensterText.NAME + Sprache.t(" läuft schon", " is already running");

    /** Beim zweiten Start auf demselben Datenordner (Hinweisfenster, danach beendet sich die App). */
    public static String laeuftSchon(java.util.Optional<Long> nummer) {
        if (Sprache.englisch()) {
            return FensterText.NAME + " is already running" + nummer.map(n -> " (process " + n + ")").orElse("")
                    + ". Two windows on the same data can corrupt it. Close the other window and start again.";
        }
        return FensterText.NAME + " läuft schon" + nummer.map(n -> " (Prozess " + n + ")").orElse("")
                + ". Zwei Fenster auf denselben Daten können Daten zerstören. Schließe das andere Fenster und starte dann neu.";
    }

    /** WARNUNG beim Start: Die Prüfung der geschlossenen Datei nach dem letzten Beenden ergab andere Zahlen als davor (Format der Zahlen: Profile,Module,Versuche). */
    public static String sauberAbweichung(String erwartet, String gefunden) {
        // bleibt deutsch: "unlesbar" ist der gespeicherte Prüfwert, mit dem verglichen wird
        boolean unlesbar = gefunden.equals("unlesbar");
        if (Sprache.englisch()) {
            return "The database was not fully saved at the last exit (profiles, modules, attempts: expected " + erwartet
                    + ", found " + (unlesbar ? "unreadable" : gefunden)
                    + "). The copy is in the backup folder marked suspicious; verified backups are named clean.";
        }
        return "Beim letzten Beenden wurde die Datenbank nicht vollständig gespeichert (Profile, Module, Versuche: erwartet " + erwartet
                + ", gefunden " + (unlesbar ? "nicht lesbar" : gefunden)
                + "). Die Kopie liegt als verdächtig im Sicherungsordner, geprüfte Sicherungen heißen sauber.";
    }

    /** Die Meldung zum Ergebnis; leer, wenn es nichts zu sagen gibt (erstellt, übersprungen, erste Installation). */
    public static Optional<String> meldung(DatenSicherung.Ergebnis ergebnis) {
        return ergebnis.status() == DatenSicherung.Status.FEHLER ? Optional.of(KOPIERFEHLER) : Optional.empty();
    }
}
