package de.studienplaner.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Kalendertermine als .ics-Text (RFC 5545). Rein: kein JavaFX, kein Spring; die UID enthält keine Daten des Nutzers. */
public final class IcsExport {

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String CRLF = "\r\n";

    private IcsExport() {
    }

    /** @param erstellt lokale Zeit des Exports (Systemzone), wird als DTSTAMP in UTC geschrieben */
    public static String text(List<KalenderTermin> termine, LocalDateTime erstellt) {
        StringBuilder s = new StringBuilder();
        zeile(s, "BEGIN:VCALENDAR");
        zeile(s, "VERSION:2.0");
        zeile(s, "PRODID:-//Alloy//Kalender//DE");
        String stempel = erstellt.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneOffset.UTC).format(ZEIT) + "Z";
        for (KalenderTermin t : termine) {
            LocalDate ursprung = t.ursprung() != null ? t.ursprung() : t.start().toLocalDate();
            zeile(s, "BEGIN:VEVENT");
            zeile(s, "UID:" + t.eintragId() + "-" + ursprung + "@alloy");
            zeile(s, "DTSTAMP:" + stempel);
            if (t.klausur() != null && t.klausur().ganztaegig()) {
                zeile(s, "DTSTART;VALUE=DATE:" + t.start().format(TAG));
                zeile(s, "DTEND;VALUE=DATE:" + t.start().toLocalDate().plusDays(1).format(TAG));
            } else {
                zeile(s, "DTSTART:" + t.start().format(ZEIT));
                zeile(s, "DTEND:" + (t.ende() == null ? t.start() : t.ende()).format(ZEIT));
            }
            zeile(s, "SUMMARY:" + maskiert(t.titel()));
            if (t.ort() != null && !t.ort().isBlank()) {
                zeile(s, "LOCATION:" + maskiert(t.ort()));
            }
            String beschreibung = t.modulName() == null || t.modulName().isBlank() ? t.artName() : t.artName() + " · " + t.modulName();
            if (beschreibung != null && !beschreibung.isBlank()) {
                zeile(s, "DESCRIPTION:" + maskiert(beschreibung));
            }
            zeile(s, "END:VEVENT");
        }
        zeile(s, "END:VCALENDAR");
        return s.toString();
    }

    /** Schreibt UTF-8; eine vorhandene Zieldatei bleibt bei einem Fehler unberührt. */
    public static void schreiben(Path ziel, String text) throws IOException {
        Path temp = ziel.resolveSibling(ziel.getFileName() + ".tmp");
        try {
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            Files.move(temp, ziel, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static String maskiert(String wert) {
        if (wert == null) {
            return "";
        }
        return wert.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
    }

    /** Faltet bei 75 Oktetten (UTF-8), ohne ein Zeichen zu zerteilen; Folgezeilen beginnen mit einem Leerzeichen. */
    private static void zeile(StringBuilder s, String zeile) {
        int oktette = 0;
        for (int i = 0; i < zeile.length(); ) {
            int cp = zeile.codePointAt(i);
            int n = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (oktette + n > 75) {
                s.append(CRLF).append(' ');
                oktette = 1;
            }
            s.appendCodePoint(cp);
            oktette += n;
            i += Character.charCount(cp);
        }
        s.append(CRLF);
    }
}
