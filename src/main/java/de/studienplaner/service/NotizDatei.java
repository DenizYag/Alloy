package de.studienplaner.service;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Notizen als .txt (rein): Titel aus dem Dateinamen, Text aus UTF-8 (sonst Windows-1252, wie alte Editor-Dateien), Dateiname aus dem Titel
 * (ohne Zeichen, die Windows verbietet; nie doppelt, dann „ (2)“). Höchstens 5 MB je Datei, damit eine falsche Datei die App nicht lahmlegt.
 */
public final class NotizDatei {

    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private NotizDatei() {
    }

    public static boolean istText(String dateiname) {
        return dateiname != null && dateiname.toLowerCase(Locale.ROOT).endsWith(".txt");
    }

    /** „Vorlesung 3.txt“ → „Vorlesung 3“; zu lang wird gekürzt (Titel höchstens {@link ProduktivService#TITEL_MAX}). */
    public static String titel(String dateiname) {
        String t = dateiname == null ? "" : dateiname.strip();
        if (istText(t)) {
            t = t.substring(0, t.length() - 4).strip();
        }
        if (t.isEmpty()) {
            t = "Notiz";
        }
        return t.length() > ProduktivService.TITEL_MAX ? t.substring(0, ProduktivService.TITEL_MAX) : t;
    }

    /** Der Text der Datei: UTF-8 (mit oder ohne BOM), sonst Windows-1252. */
    public static String text(byte[] inhalt) {
        try {
            String t = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(inhalt)).toString();
            return !t.isEmpty() && t.charAt(0) == 0xFEFF ? t.substring(1) : t; // BOM am Anfang
        } catch (CharacterCodingException keinUtf8) {
            return new String(inhalt, java.nio.charset.Charset.forName("windows-1252"));
        }
    }

    /** Ein erlaubter, noch freier Dateiname für den Titel: „Titel.txt“, sonst „Titel (2).txt“ usw. */
    public static String dateiname(String titel, Set<String> vorhanden) {
        String basis = (titel == null ? "" : titel).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").strip();
        basis = basis.replaceAll("[. ]+$", "");
        if (basis.isEmpty()) {
            basis = "Notiz";
        }
        if (basis.length() > 120) {
            basis = basis.substring(0, 120).strip();
        }
        String name = basis + ".txt";
        for (int n = 2; vorhanden.stream().anyMatch(name::equalsIgnoreCase); n++) {
            name = basis + " (" + n + ").txt";
        }
        return name;
    }
}
