package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Liest eine ICS-Datei als Text (rein, ohne JavaFX und Spring): Endung, Größe VOR dem Einlesen, alle Bytes auf einmal, Codierung über {@link IcsCodierung}.
 * Die Meldungen nennen nie den Inhalt. Der Hash des Inhalts dient nur dem Erkennen derselben Datei in der Liste und bleibt im Speicher.
 */
public final class IcsDatei {

    private IcsDatei() {
    }

    public static final long MAX_BYTES = 5L * 1024 * 1024;

    /** Der gelesene Inhalt: Text, Codierung, Hash (nur im Speicher), Größe und Zeitstempel der Datei (für den Entwurf). */
    public record Inhalt(String text, IcsCodierung.Art codierung, String hash, long groesse, long geaendert) {
    }

    /** Nur der Text (wie bisher). @throws ImportFehler mit dem Grund in einfachen Worten */
    public static String lesen(Path datei) {
        return einlesen(datei).text();
    }

    /** @throws ImportFehler mit dem Grund in einfachen Worten */
    public static Inhalt einlesen(Path datei) {
        if (datei == null || !Files.isRegularFile(datei)) {
            throw new ImportFehler(IcsText.DATEI_FEHLT);
        }
        if (!istIcs(datei)) {
            throw new ImportFehler(IcsText.FALSCHE_ENDUNG);
        }
        try {
            long groesse = Files.size(datei);
            if (groesse > MAX_BYTES) {
                throw new ImportFehler(IcsText.ZU_GROSS);
            }
            long geaendert = Files.getLastModifiedTime(datei).toMillis();
            byte[] bytes = Files.readAllBytes(datei);
            IcsCodierung.Ergebnis e = IcsCodierung.dekodieren(bytes);
            String fehler = fehlerGrund(bytes, e);
            if (fehler != null) {
                throw new ImportFehler(fehler);
            }
            return new Inhalt(e.text(), e.art(), hash(bytes), groesse, geaendert);
        } catch (IOException e) {
            throw new ImportFehler(IcsText.DATEI_FEHLT);
        }
    }

    /** Block C3: je Ursache eine Meldung mit dem nächsten Schritt (Archiv, leer, Webseite, kein Kalender); null = ein Kalender. */
    private static String fehlerGrund(byte[] bytes, IcsCodierung.Ergebnis e) {
        if (IcsCodierung.beginntMit(bytes, 'P', 'K')) {
            return IcsText.ARCHIV_ZIP;
        }
        if (IcsCodierung.beginntMit(bytes, 0x1F, 0x8B)) {
            return IcsText.ARCHIV_GZIP;
        }
        if (e.art() == IcsCodierung.Art.BINAER) {
            return IcsText.KEIN_KALENDER;
        }
        String gross = e.text().toUpperCase(Locale.ROOT);
        if (gross.contains("BEGIN:VCALENDAR")) {
            return null;
        }
        if (gross.isBlank()) {
            return IcsText.LEER;
        }
        // eine HTML-Seite statt der Datei, zum Beispiel nach abgelaufener Anmeldung
        return gross.startsWith("<") || gross.contains("<HTML") ? IcsText.WEBSEITE : IcsText.KEIN_KALENDER;
    }

    /** Nur Dateien mit der Endung .ics (Dialog und Ziehen auf die Fläche). */
    public static boolean istIcs(Path datei) {
        return datei != null && datei.getFileName() != null && datei.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".ics");
    }

    private static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
