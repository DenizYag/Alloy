package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runde 9 (6W): liest den Preis aus einer Shop-Seite (rein, ohne Netz): aus den strukturierten Daten, die viele Shops für Suchmaschinen
 * mitliefern (schema.org {@code Offer}/{@code price} in JSON-LD, {@code itemprop="price"}, {@code product:price:amount},
 * {@code og:price:amount}). Kein Raten im Fließtext; findet sich nichts, ist das Ergebnis leer.
 */
public final class PreisLeser {

    private static final List<Pattern> MUSTER = List.of(
            Pattern.compile("\"price\"\\s*:\\s*\"?([0-9]+(?:[.,][0-9]{1,2})?)\"?"),
            Pattern.compile("itemprop=[\"']price[\"'][^>]*content=[\"']([0-9]+(?:[.,][0-9]{1,2})?)[\"']"),
            Pattern.compile("content=[\"']([0-9]+(?:[.,][0-9]{1,2})?)[\"'][^>]*itemprop=[\"']price[\"']"),
            Pattern.compile("property=[\"'](?:product|og):price:amount[\"'][^>]*content=[\"']([0-9]+(?:[.,][0-9]{1,2})?)[\"']"),
            Pattern.compile("content=[\"']([0-9]+(?:[.,][0-9]{1,2})?)[\"'][^>]*property=[\"'](?:product|og):price:amount[\"']"));

    private PreisLeser() {
    }

    public static Optional<BigDecimal> preis(String html) {
        if (html == null) {
            return Optional.empty();
        }
        for (Pattern p : MUSTER) {
            Matcher m = p.matcher(html);
            while (m.find()) {
                BigDecimal b = new BigDecimal(m.group(1).replace(',', '.'));
                if (b.signum() > 0 && b.compareTo(BigDecimal.valueOf(1_000_000)) < 0) {
                    return Optional.of(b);
                }
            }
        }
        return Optional.empty();
    }
}
