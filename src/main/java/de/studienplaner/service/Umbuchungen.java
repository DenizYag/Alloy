package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runde 9: Umbuchungen zwischen eigenen Konten erkennen (rein, ohne JavaFX und Spring). Eine Umbuchung zählt nirgends mit
 * ({@link FinanzKategorien#zaehlt}).
 * <ul>
 *   <li>IBAN-Teil: von einer IBAN werden nur die ersten und letzten 4 Zeichen behalten („DE12“ + „3456“), nur für die eigenen Konten
 *   gespeichert. Die IBAN der Gegenseite wird beim Import nur verglichen, nie gespeichert oder geloggt.</li>
 *   <li>Gegenbuchung: gleicher Betrag mit umgekehrtem Vorzeichen auf zwei eigenen Konten, höchstens {@link #TAGE} Tage auseinander. Hat jede
 *   Seite genau einen Partner, ist das Paar sicher; sonst ist es ein Vorschlag (keine stille Änderung).</li>
 * </ul>
 */
public final class Umbuchungen {

    /** So viele Tage dürfen die beiden Seiten einer Umbuchung höchstens auseinanderliegen. */
    public static final int TAGE = 3;
    // IBANs stehen in Großbuchstaben, in Vierergruppen mit oder ohne Leerzeichen, am Ende 1 bis 3 Zeichen
    private static final Pattern IBAN = Pattern.compile("\\b([A-Z]{2}\\d{2}(?: ?[A-Z0-9]{4}){2,7}(?: ?[A-Z0-9]{1,3})?)\\b");

    private Umbuchungen() {
    }

    /** Eine Buchung für den Abgleich: Konto, Tag, Betrag mit Vorzeichen (negativ = raus). */
    public record Seite(Long id, String konto, LocalDate datum, BigDecimal betrag) { }

    /** Zwei Seiten einer Umbuchung; {@code sicher} = eindeutig (jede Seite hat genau diesen Partner). */
    public record Paar(Seite raus, Seite rein, boolean sicher) { }

    /**
     * Die 8 Zeichen, die von einer IBAN bleiben („DE12…3456“ → „DE123456“). Nimmt eine ganze IBAN, nur den Teil mit „…“ oder Leerzeichen;
     * leer, wenn es keine 8 Zeichen aus Ländercode, Prüfziffern und 4 Zeichen am Ende sind.
     */
    public static Optional<String> teil(String eingabe) {
        if (eingabe == null) {
            return Optional.empty();
        }
        String t = eingabe.toUpperCase(Locale.ROOT).replaceAll("[\\s.…\\-]", "");
        if (!t.matches("[A-Z]{2}\\d{2}[A-Z0-9]{4,30}")) {
            return Optional.empty();
        }
        return Optional.of(t.substring(0, 4) + t.substring(t.length() - 4));
    }

    /** „DE123456“ → „DE12…3456“ (so steht der Teil in der Oberfläche). */
    public static String anzeige(String teil) {
        return teil == null || teil.length() != 8 ? "" : teil.substring(0, 4) + "…" + teil.substring(4);
    }

    /** Fehler bei der Eingabe eines IBAN-Teils; leer = in Ordnung (leer eingegeben = kein Teil). */
    public static Optional<String> fehler(String eingabe) {
        if (eingabe == null || eingabe.isBlank()) {
            return Optional.empty();
        }
        return teil(eingabe).isPresent() ? Optional.empty() : Optional.of(Sprache.t("So eingeben: DE12…3456 (erste und letzte 4 Zeichen der IBAN).",
                "Enter like this: DE12…3456 (first and last 4 characters of the IBAN)."));
    }

    /** Der IBAN-Teil der ersten IBAN im Text (PDF-Auszug); leer ohne IBAN. */
    public static Optional<String> teilImText(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher m = IBAN.matcher(text);
        return m.find() ? teil(m.group(1)) : Optional.empty();
    }

    /** Der Text ohne IBANs (sie werden nie gespeichert). */
    public static String ohneIban(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = IBAN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, "");
        }
        m.appendTail(sb);
        return sb.toString().replaceAll("\\s+", " ").strip();
    }

    /** Gehört der IBAN-Teil der Gegenseite zu einem eigenen Konto? */
    public static boolean eigenes(String teilGegenseite, java.util.Collection<String> eigeneTeile) {
        return teilGegenseite != null && eigeneTeile.stream().anyMatch(teilGegenseite::equalsIgnoreCase);
    }

    /**
     * Paare aus Gegenbuchungen: raus auf einem Konto, gleicher Betrag rein auf einem anderen, höchstens {@link #TAGE} Tage auseinander. Jede
     * Seite steht höchstens in einem Paar; nächstliegende Tage zuerst.
     */
    public static List<Paar> paare(List<Seite> seiten) {
        List<Seite> raus = seiten.stream().filter(s -> s.betrag().signum() < 0 && s.konto() != null).toList();
        List<Seite> rein = seiten.stream().filter(s -> s.betrag().signum() > 0 && s.konto() != null).toList();
        List<Paar> paare = new ArrayList<>();
        java.util.Set<Long> vergeben = new java.util.HashSet<>();
        for (Seite r : raus) {
            List<Seite> partner = partner(r, rein);
            if (partner.isEmpty()) {
                continue;
            }
            Seite bester = partner.stream().filter(p -> !vergeben.contains(p.id()))
                    .min(java.util.Comparator.comparingLong(p -> Math.abs(ChronoUnit.DAYS.between(r.datum(), p.datum())))).orElse(null);
            if (bester == null) {
                continue;
            }
            boolean sicher = partner.size() == 1 && partner(bester, raus).size() == 1;
            vergeben.add(bester.id());
            paare.add(new Paar(r, bester, sicher));
        }
        return paare;
    }

    private static List<Seite> partner(Seite s, List<Seite> andere) {
        return andere.stream().filter(o -> !o.konto().equalsIgnoreCase(s.konto()) && o.betrag().abs().compareTo(s.betrag().abs()) == 0
                && Math.abs(ChronoUnit.DAYS.between(s.datum(), o.datum())) <= TAGE).toList();
    }
}
