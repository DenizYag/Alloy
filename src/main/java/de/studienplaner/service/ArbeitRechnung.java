package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reine Rechenhilfen für den Arbeit (ohne JavaFX, ohne Datenbank): Stunden und Verdienst, Anzeigeformate und die
 * zentrale Warnungsliste der Arbeitstermine. Geld ist immer BigDecimal und wird HALF_UP auf zwei Stellen gerundet;
 * Stunden werden als ganze Minuten (int) gerechnet und erst zur Anzeige in Stunden mit zwei Nachkommastellen umgerechnet.
 */
public final class ArbeitRechnung {

    public static final String KEINE_UHRZEIT = Sprache.t("Keine Uhrzeit, Stunden fehlen.", "No time, hours are missing.");
    public static final String AUSSERHALB = Sprache.t("Einsatz liegt außerhalb der Beschäftigung.", "Shift is outside the employment period.");
    public static final String KEINE_TAETIGKEIT = Sprache.t("Keinem Job-Profil zugeordnet.", "Not assigned to a job profile.");
    public static final String ENDE_GLEICH_BEGINN = Sprache.t("Beginn und Ende dürfen nicht gleich sein.", "Start and end must not be the same.");

    private static final BigDecimal SECHZIG = BigDecimal.valueOf(60);
    private static final Pattern UHRZEIT = Pattern.compile("^(\\d{1,2})(?::?(\\d{2}))?$");
    private static final java.time.format.DateTimeFormatter UHRZEIT_TEXT = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
    /** P7: Zusatz am Ende einer Nachtschicht ("22:00–06:00 (+1)"). */
    public static final String FOLGETAG = " (+1)";

    private ArbeitRechnung() {
    }

    // ---------- Stunden und Verdienst ----------

    /**
     * Dauer eines Einsatzes in Minuten, die EINE Regel für Lohn, Gehalt, Stundenkonto, Werkstudent-Stunden und PDF. P7: Liegt das
     * Ende vor dem Beginn, ist es eine Nachtschicht und endet am Folgetag (22:00–06:00 = 480). Fehlt eine Uhrzeit oder ist das
     * Ende gleich dem Beginn, sind es 0.
     */
    public static int minuten(LocalTime von, LocalTime bis) {
        if (von == null || bis == null) {
            return 0;
        }
        long m = Duration.between(von, bis).toMinutes();
        return (int) (m < 0 ? m + 24 * 60 : m);
    }

    /** P7: Das Ende eines Tagesstücks, das bis Mitternacht geht (wie ein ganzer belegter Tag im Lern-Planer). */
    public static final LocalTime TAGESENDE = LocalTime.of(23, 59);

    /** P7: Ein Stück eines Einsatzes an einem Tag. */
    public record Tagesstueck(LocalDate tag, LocalTime von, LocalTime bis) { }

    /**
     * P7: Die EINE Stelle, die einen Einsatz über Mitternacht (Nachtschicht) in Tagesstücke teilt, für Lern- und Semester-Planer: am Starttag
     * bis {@link #TAGESENDE}, an Folgetagen ab 0:00. Ein Einsatz an einem Tag bleibt ein Stück; endet er genau um 0:00, gibt es kein leeres
     * Stück am Folgetag.
     */
    public static List<Tagesstueck> tagesstuecke(java.time.LocalDateTime start, java.time.LocalDateTime ende) {
        List<Tagesstueck> stuecke = new ArrayList<>();
        for (LocalDate tag = start.toLocalDate(); !tag.isAfter(ende.toLocalDate()); tag = tag.plusDays(1)) {
            LocalTime von = tag.equals(start.toLocalDate()) ? start.toLocalTime() : LocalTime.MIDNIGHT;
            LocalTime bis = tag.equals(ende.toLocalDate()) ? ende.toLocalTime() : TAGESENDE;
            if (bis.isAfter(von)) {
                stuecke.add(new Tagesstueck(tag, von, bis));
            }
        }
        return stuecke;
    }

    /** P7: Endet der Einsatz am Folgetag (Ende vor dem Beginn)? Gilt nur für Arbeit. */
    public static boolean endeAmFolgetag(LocalTime von, LocalTime bis) {
        return von != null && bis != null && bis.isBefore(von);
    }

    /** "14:00–16:00", bei einer Nachtschicht "22:00–06:00 (+1)"; fehlt eine Uhrzeit "–". */
    public static String zeitText(LocalTime von, LocalTime bis) {
        if (von == null || bis == null) {
            return "–";
        }
        return UHRZEIT_TEXT.format(von) + "–" + UHRZEIT_TEXT.format(bis) + (endeAmFolgetag(von, bis) ? FOLGETAG : "");
    }

    /** Stunden × Stundenlohn, HALF_UP auf zwei Stellen: 2 h 30 min × 12,50 € = 31,25 €. */
    public static BigDecimal lohn(int minuten, BigDecimal stundenlohn) {
        return lohn(minuten, stundenlohn, null);
    }

    /**
     * Verdienst = Minuten ÷ Einheit × Betrag, erst am Ende HALF_UP auf zwei Stellen. Die Einheit ist die Länge in
     * Minuten, für die der Betrag gilt (Honorar 25 € je 45 Minuten); null oder 0 bedeutet 60 Minuten (Stundenlohn).
     * Beispiel: 90 min bei 25 € je 45 min = 50,00 €, 30 min = 16,67 €.
     */
    public static BigDecimal lohn(int minuten, BigDecimal betrag, Integer einheitMinuten) {
        if (betrag == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        int einheit = einheitMinuten == null || einheitMinuten <= 0 ? 60 : einheitMinuten;
        return betrag.multiply(BigDecimal.valueOf(minuten)).divide(BigDecimal.valueOf(einheit), 2, RoundingMode.HALF_UP);
    }

    /** P6: Lohn je Stunde aus Betrag und Einheit in Minuten (25 € je 45 min = 33,33 €), HALF_UP; null ohne Betrag oder Einheit. */
    public static BigDecimal lohnJeStunde(BigDecimal betrag, BigDecimal einheitMinuten) {
        return betrag == null || einheitMinuten == null || einheitMinuten.signum() <= 0 ? null
                : betrag.multiply(SECHZIG).divide(einheitMinuten, 2, RoundingMode.HALF_UP);
    }

    /** Summe der Minuten einer Job-Profil in einem Monat aus den Einsätzen; Ausgefallene zählen nicht. */
    public static int monatsMinuten(Long jobId, YearMonth monat, java.util.List<ArbeitVorkommen> vorkommen) {
        // Ausgefallene zählen nicht, Krank-Einsätze nicht als Verdienst (sie sind eine Gutschrift im Stundenkonto).
        return vorkommen.stream().filter(v -> jobId.equals(v.jobId()) && !v.ausgefallen() && !v.krank()
                && YearMonth.from(v.datum()).equals(monat)).mapToInt(ArbeitVorkommen::minuten).sum();
    }

    /**
     * Das Gehalt einer Gehalt-Job-Profil für einen Monat: der feste Betrag oder, bei "nach Stunden", die Summe der Minuten
     * aller Einsätze des Monats × Stundenlohn (erst die Minuten summieren, dann einmal HALF_UP auf zwei Stellen).
     * Ein Monat ohne Einsätze ergibt 0,00 €. P1: Ein fester Betrag (fest oder nach Soll) ist im ersten und letzten Monat der
     * Beschäftigung anteilig wie das Soll ({@link Stundenkonto#anteilig}), nach „Beschäftigt seit/bis“; ein nur aus dem ersten Einsatz
     * abgeleiteter Beginn kürzt nicht (er ist kein Vertragsbeginn). Ohne Monat der volle Betrag.
     */
    public static BigDecimal gehaltImMonat(de.studienplaner.model.Job job, YearMonth monat,
                                           java.util.List<ArbeitVorkommen> vorkommen) {
        if (job.istGehaltNachSoll()) {
            // Jeden ganzen Monat gleich, unabhängig von den gearbeiteten Stunden.
            return Stundenkonto.anteilig(Stundenkonto.monatsgehaltNachSoll(job.getSollStundenProWoche(), job.getWochenProMonat(),
                    job.getMonatsgehalt()), monat, job.getBeschaeftigtSeit(), job.getBeschaeftigtBis());
        }
        if (!job.istGehaltNachStunden()) {
            return Stundenkonto.anteilig(job.getMonatsgehalt(), monat, job.getBeschaeftigtSeit(), job.getBeschaeftigtBis());
        }
        return lohn(monatsMinuten(job.getId(), monat, vorkommen), job.getMonatsgehalt());
    }

    /** Minuten in Stunden mit zwei Nachkommastellen (HALF_UP). */
    public static BigDecimal stunden(int minuten) {
        return BigDecimal.valueOf(minuten).divide(SECHZIG, 2, RoundingMode.HALF_UP);
    }

    /** Wie oben für eine durchschnittliche Minutenzahl (z. B. Minuten gesamt durch Monate). */
    public static BigDecimal stunden(BigDecimal minuten) {
        return minuten.divide(SECHZIG, 2, RoundingMode.HALF_UP);
    }

    // ---------- Anzeige ----------

    private static DecimalFormat format() {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.GERMANY));
    }

    /** "1.234,56 €"; null ergibt "–". */
    public static String geld(BigDecimal betrag) {
        return betrag == null ? "–" : format().format(betrag) + " €";
    }

    /** "12,50 h" (Minuten werden in Stunden umgerechnet). */
    public static String stundenText(int minuten) {
        return stundenText(stunden(minuten));
    }

    /** "12,50 h". */
    public static String stundenText(BigDecimal stunden) {
        return format().format(stunden) + " h";
    }

    /** "Oktober 2026". */
    public static String monatText(YearMonth monat) {
        return monat.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, Sprache.locale()) + " " + monat.getYear();
    }

    /** Name eines Monats auf Deutsch ("Oktober"). */
    public static String monatName(Month monat) {
        return monat.getDisplayName(TextStyle.FULL_STANDALONE, Sprache.locale());
    }

    /** "seit 7 Monaten", "seit 1 Monat" oder "seit weniger als einem Monat" (Seit-Datum in der Zukunft: "ab dem …"). */
    public static String seitText(LocalDate seit, LocalDate heute) {
        if (seit.isAfter(heute)) {
            return Sprache.t("noch nicht begonnen", "not started yet");
        }
        long monate = ChronoUnit.MONTHS.between(seit, heute);
        if (monate < 1) {
            return Sprache.t("seit weniger als einem Monat", "for less than a month");
        }
        if (Sprache.englisch()) {
            return monate == 1 ? "for 1 month" : "for " + monate + " months";
        }
        return monate == 1 ? "seit 1 Monat" : "seit " + monate + " Monaten";
    }

    // ---------- Beschäftigung ----------

    /** Ist der Job im Monat beschäftigt? Seit ≤ Monatsende und Bis leer oder ≥ Monatsanfang. */
    public static boolean beschaeftigtIm(LocalDate seit, LocalDate bis, YearMonth monat) {
        if (seit == null) {
            return false; // ohne Beginn (kein "seit", kein Einsatz) ist das Job-Profil in keinem Monat beschäftigt
        }
        return !seit.isAfter(monat.atEndOfMonth()) && (bis == null || !bis.isBefore(monat.atDay(1)));
    }

    /**
     * Der wirksame Beginn eines Job-Profils: "Beschäftigt seit", sonst das Datum des ersten Einsatzes; null, wenn beides
     * fehlt. Gehalt-Monate und Durchschnitte rechnen ab diesem Datum.
     */
    public static LocalDate wirksamerBeginn(LocalDate seit, LocalDate ersterEinsatz) {
        return seit != null ? seit : ersterEinsatz;
    }

    /** Liegt das Datum zwischen Seit und Bis (Bis leer = laufend)? */
    public static boolean imZeitraum(LocalDate datum, LocalDate seit, LocalDate bis) {
        return !datum.isBefore(seit) && (bis == null || !datum.isAfter(bis));
    }

    // ---------- Warnungen ----------

    /**
     * Die zentrale Liste der Warnungen eines Arbeitstermins (nur Anzeige, nie ein Fehler):
     * "Keine Uhrzeit, Stunden fehlen." (Feld UHRZEIT) und "Termin liegt außerhalb der Beschäftigung." (Feld DATUM,
     * nur bei einem Termin mit Job).
     *
     * @param hatJob false bei "Ohne Job": dann gibt es keinen Zeitraum zu prüfen
     */
    public static List<Warnung> warnungen(int minuten, LocalDate datum, boolean hatJob, LocalDate seit,
                                          LocalDate bis) {
        List<Warnung> liste = new ArrayList<>();
        if (!hatJob) {
            liste.add(new Warnung(WarnFeld.TAETIGKEIT, KEINE_TAETIGKEIT));
        }
        if (minuten <= 0) {
            liste.add(new Warnung(WarnFeld.UHRZEIT, KEINE_UHRZEIT));
        }
        if (hatJob && seit != null && !imZeitraum(datum, seit, bis)) {
            liste.add(new Warnung(WarnFeld.DATUM, AUSSERHALB));
        }
        return liste;
    }

    // ---------- Eingabe ----------

    /**
     * Liest einen Geldbetrag aus einem Eingabefeld: deutsche Eingabe mit Komma ("12,50", "1.234,56") oder mit Punkt
     * ("12.50"); ein "€" und Leerzeichen stören nicht. Leer ergibt null.
     *
     * @throws IllegalArgumentException wenn der Text kein Betrag ist
     */
    public static BigDecimal betragLesen(String text) {
        return zahlLesen(text, false, Sprache.t("Bitte gib einen Betrag ein, zum Beispiel 12,50.", "Please enter an amount, for example 12,50."));
    }

    /**
     * Liest eine Zahl mit Komma oder Punkt ("16", "4,33", bei {@code mitVorzeichen} auch "-2,5" oder "+3"); leer ergibt null.
     * Ein Fehler hat den übergebenen Text.
     */
    public static BigDecimal zahlLesen(String text, boolean mitVorzeichen, String fehler) {
        if (text == null || text.isBlank()) {
            return null;
        }
        // Runde 9: auch geschützte Leerzeichen (beim Einfügen) und eine Einheit „h“ oder „%“ hinter der Zahl stören nicht
        String roh = text.replace("€", "").replaceAll("[\\s\\u00A0\\u202F]", "").replaceAll("(?i)(h|%)$", "").replace('\u2212', '-');
        // Mit Komma ist der Punkt ein Tausenderpunkt ("1.234,56"); ohne Komma ist er das Dezimalzeichen ("12.50").
        String zahl = roh.contains(",") ? roh.replace(".", "").replace(',', '.') : roh;
        if (!zahl.matches((mitVorzeichen ? "[+-]?" : "") + "\\d+(\\.\\d+)?")) {
            throw new IllegalArgumentException(fehler);
        }
        if (zahl.startsWith("+")) {
            zahl = zahl.substring(1);
        }
        return new BigDecimal(zahl);
    }

    /**
     * Liest "14:00–16:00", "14:00-16:00", "1400-1600" oder "9-17" als Beginn und Ende. P7: Ein Ende vor dem Beginn ist eine
     * Nachtschicht ("22-6", auch mit dem Zusatz "(+1)" aus der Anzeige).
     *
     * @return {Beginn, Ende}; bei ungültiger Eingabe oder wenn das Ende gleich dem Beginn ist wirft es
     *         IllegalArgumentException
     */
    public static LocalTime[] zeitBereichLesen(String text) {
        String fehler = Sprache.t("Die Zeit ist ungültig. Bitte gib sie so ein: 14:00–16:00.", "The time is invalid. Please enter it like this: 14:00–16:00.");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(fehler);
        }
        String[] teile = text.strip().replaceFirst("\\s*\\(\\+1\\)$", "").split("\\s*[-–—]\\s*");
        if (teile.length != 2) {
            throw new IllegalArgumentException(fehler);
        }
        LocalTime von = uhrzeitLesen(teile[0], fehler);
        LocalTime bis = uhrzeitLesen(teile[1], fehler);
        if (bis.equals(von)) {
            throw new IllegalArgumentException(ENDE_GLEICH_BEGINN);
        }
        return new LocalTime[] {von, bis};
    }

    private static LocalTime uhrzeitLesen(String text, String fehler) {
        Matcher m = UHRZEIT.matcher(text.strip());
        if (!m.matches()) {
            throw new IllegalArgumentException(fehler);
        }
        int stunde = Integer.parseInt(m.group(1));
        int minute = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        if (stunde > 23 || minute > 59) {
            throw new IllegalArgumentException(fehler);
        }
        return LocalTime.of(stunde, minute);
    }
}
