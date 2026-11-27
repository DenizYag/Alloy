package de.studienplaner.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Der Zustand des Lern-Timers (rein, ohne Uhr: die Zeit kommt als Parameter in Millisekunden). Start, Pause (zählt nicht), Fortsetzen, Stopp.
 * Der Stand passt in einen Text ({@link #alsText}), damit er einen Absturz überlebt: Beim nächsten Start fragt die App „Timer lief noch.
 * Speichern?“. Die Zeit läuft in echten Millisekunden (Instant), Sommerzeit und Zeitzonen ändern sie nicht.
 *
 * @param profilId  das Profil, in dem der Timer gestartet wurde (dort wird gespeichert, auch nach einem Profilwechsel)
 * @param modulId   das Modul der Lernzeit (null = noch keins gewählt)
 * @param eintragId die gewählte offene Sache (Kalendereintrag), null = „Lernzeit“
 * @param beginn    Beginn des Vorkommens der offenen Sache (zum Abhaken), null ohne Sache
 * @param laeuftSeit seit wann er gerade läuft (null = pausiert)
 * @param gesammelt  gezählte Millisekunden vor der laufenden Strecke
 */
public record LernTimer(Long profilId, Long modulId, Long eintragId, LocalDateTime beginn, Long laeuftSeit, long gesammelt) {

    public static LernTimer starten(Long profilId, Long modulId, Long eintragId, LocalDateTime beginn, long jetzt) {
        return new LernTimer(profilId, modulId, eintragId, beginn, jetzt, 0);
    }

    public boolean laeuft() {
        return laeuftSeit != null;
    }

    public LernTimer pausieren(long jetzt) {
        return laeuftSeit == null ? this : new LernTimer(profilId, modulId, eintragId, beginn, null, gesammelt + Math.max(0, jetzt - laeuftSeit));
    }

    public LernTimer fortsetzen(long jetzt) {
        return laeuftSeit != null ? this : new LernTimer(profilId, modulId, eintragId, beginn, jetzt, gesammelt);
    }

    /**
     * P3: Der Stand nach einem Absturz: pausiert am letzten gespeicherten Zeitpunkt. Ein laufender Timer wird jede Minute gesichert
     * ({@code laeuftSeit} rückt dabei nach), darum zählt die Zeit, in der die App zu war, nicht mit.
     */
    public LernTimer bisZuletztGesichert() {
        return laeuftSeit == null ? this : pausieren(laeuftSeit);
    }

    /** Gezählte Zeit (Pausen nicht). */
    public long millis(long jetzt) {
        return gesammelt + (laeuftSeit == null ? 0 : Math.max(0, jetzt - laeuftSeit));
    }

    /** Ganze Minuten (abgerundet); keine Mindestdauer. */
    public int minuten(long jetzt) {
        return (int) (millis(jetzt) / 60_000);
    }

    /** "01:25" (Stunden:Minuten) für die Meldung nach dem Stopp. */
    public static String stundenMinuten(int minuten) {
        return String.format("%02d:%02d", minuten / 60, minuten % 60);
    }

    /** "1:05:09" bzw. "05:09" für die laufende Anzeige. */
    public static String anzeige(long millis) {
        long s = millis / 1000;
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long sek = s % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, sek) : String.format("%02d:%02d", m, sek);
    }

    /** Ein Block im Kalender: Tag, Beginn, Ende (ein Lerneinheits-Eintrag). */
    public record Block(LocalDate datum, LocalTime von, LocalTime bis) { }

    /**
     * Die gelernte Zeit als Kalenderblöcke, die am Stopp enden. Über Mitternacht wird geteilt (ein Block je Tag); ein Block endet höchstens um 23:59.
     */
    public static List<Block> bloecke(LocalDateTime ende, int minuten) {
        List<Block> liste = new ArrayList<>();
        LocalDateTime bis = ende.withSecond(0).withNano(0);
        int rest = Math.max(0, minuten);
        while (rest > 0) {
            LocalDateTime tagesbeginn = bis.toLocalDate().atStartOfDay();
            int heute = (int) java.time.Duration.between(tagesbeginn, bis).toMinutes();
            if (heute == 0) { // genau Mitternacht: der Block gehört zum Vortag (bis 23:59)
                bis = tagesbeginn.minusMinutes(1);
                continue;
            }
            int teil = Math.min(rest, heute);
            liste.add(0, new Block(bis.toLocalDate(), bis.minusMinutes(teil).toLocalTime(), bis.toLocalTime()));
            rest -= teil;
            bis = tagesbeginn.minusMinutes(1);
        }
        return liste;
    }

    // ---------- Absturzschutz: Stand als Text (Einstellung DATEN_TIMER)

    public String alsText() {
        return String.join(";", "v1", wert(profilId), wert(modulId), wert(eintragId), beginn == null ? "" : beginn.toString(), wert(laeuftSeit),
                String.valueOf(gesammelt));
    }

    private static String wert(Long l) {
        return l == null ? "" : String.valueOf(l);
    }

    /** Liest einen gespeicherten Stand; null bei leerem oder unlesbarem Text (dann gibt es keinen Timer). */
    public static LernTimer aus(String text) {
        if (text == null || !text.startsWith("v1;")) {
            return null;
        }
        String[] t = text.split(";", -1);
        if (t.length != 7) {
            return null;
        }
        try {
            return new LernTimer(zahl(t[1]), zahl(t[2]), zahl(t[3]), t[4].isEmpty() ? null : LocalDateTime.parse(t[4]), zahl(t[5]),
                    Long.parseLong(t[6]));
        } catch (RuntimeException unlesbar) {
            return null;
        }
    }

    private static Long zahl(String s) {
        return s.isEmpty() ? null : Long.parseLong(s);
    }

    /** Für Anzeigen: die Uhrzeit eines Zeitpunkts in Millisekunden. */
    public static LocalDateTime zeit(long millis, ZoneId zone) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone);
    }
}
