package de.studienplaner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest Name und Preis aus einer Shop-Seite (rein, ohne Netz), nur aus den strukturierten Daten, die Shops für Suchmaschinen mitliefern.
 * Runde 10 (Teil 5): zuerst JSON-LD ({@code Product} mit {@code offers}, auch als Liste, {@code AggregateOffer.lowPrice}, {@code @graph}),
 * dann Meta-Angaben ({@code product:price:amount}, {@code og:price:amount}, {@code itemprop="price"}), der Name aus Product, sonst
 * {@code og:title}, sonst {@code <title>} ohne Shop-Zusatz. Deutsche und englische Zahlen („1.299,00“, „1,299.00“). Kein Raten im Fließtext.
 */
public final class PreisLeser {

    /** Was die Seite hergibt; beides kann fehlen. */
    public record Gelesen(Optional<String> name, Optional<BigDecimal> preis) { }

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern LD = Pattern.compile("<script[^>]*type=[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final String ZAHL = "([0-9][0-9.,\\s\\u00A0]*)";
    private static final List<Pattern> META_PREIS = List.of(
            Pattern.compile("property=[\"'](?:product|og):price:amount[\"'][^>]*content=[\"']" + ZAHL + "[\"']"),
            Pattern.compile("content=[\"']" + ZAHL + "[\"'][^>]*property=[\"'](?:product|og):price:amount[\"']"),
            Pattern.compile("itemprop=[\"']price[\"'][^>]*content=[\"']" + ZAHL + "[\"']"),
            Pattern.compile("content=[\"']" + ZAHL + "[\"'][^>]*itemprop=[\"']price[\"']"),
            Pattern.compile("itemprop=[\"']price[\"'][^>]*>\\s*" + ZAHL));
    /** Runde 10 (Prüfung 22.11.): große Shops ohne JSON-LD: Preis als Zahl im eingebetteten JSON oder im unsichtbaren Preistext. */
    private static final List<Pattern> AUFBAU_PREIS = List.of(
            Pattern.compile("\"priceAmount\"\\s*:\\s*\"?([0-9]+(?:\\.[0-9]+)?)"),
            Pattern.compile("class=[\"']a-offscreen[\"'][^>]*>\\s*([0-9][^<]*)"));
    private static final Pattern AUFBAU_NAME = Pattern.compile("id=[\"']productTitle[\"'][^>]*>\\s*([^<]+)");
    private static final List<Pattern> META_NAME = List.of(
            Pattern.compile("property=[\"']og:title[\"'][^>]*content=[\"']([^\"']+)[\"']"),
            Pattern.compile("content=[\"']([^\"']+)[\"'][^>]*property=[\"']og:title[\"']"));
    private static final Pattern TITEL = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final BigDecimal MAX = BigDecimal.valueOf(1_000_000);

    private PreisLeser() {
    }

    /** Nur der Preis (wie bisher). */
    public static Optional<BigDecimal> preis(String html) {
        return lesen(html).preis();
    }

    public static Gelesen lesen(String html) {
        if (html == null) {
            return new Gelesen(Optional.empty(), Optional.empty());
        }
        Optional<String> name = Optional.empty();
        Optional<BigDecimal> preis = Optional.empty();
        for (JsonNode produkt : knoten(html, "Product")) {
            if (name.isEmpty() && produkt.hasNonNull("name")) {
                name = text(produkt.get("name").asText());
            }
            if (preis.isEmpty()) {
                preis = angebot(produkt.get("offers"));
            }
        }
        for (JsonNode o : knoten(html, "Offer", "AggregateOffer")) {
            if (preis.isEmpty()) {
                preis = angebot(o); // ein Angebot ohne Product drumherum
            }
        }
        if (preis.isEmpty()) {
            preis = erster(html, META_PREIS).flatMap(PreisLeser::zahl);
        }
        if (preis.isEmpty()) {
            preis = erster(html, AUFBAU_PREIS).flatMap(PreisLeser::zahl);
        }
        if (name.isEmpty()) {
            name = erster(html, List.of(AUFBAU_NAME)).flatMap(PreisLeser::text);
        }
        if (name.isEmpty()) {
            name = erster(html, META_NAME).flatMap(PreisLeser::text);
        }
        if (name.isEmpty()) {
            Matcher t = TITEL.matcher(html);
            if (t.find()) {
                name = text(ohneShop(t.group(1)));
            }
        }
        return new Gelesen(name, preis);
    }

    /** Zeigt die Seite statt des Artikels eine Roboter-Prüfung (CAPTCHA)? Dann wird nichts umgangen, nur ehrlich benannt. */
    public static boolean roboterPruefung(String html) {
        return html != null && html.toLowerCase(java.util.Locale.ROOT).contains("captcha");
    }

    /** Alle schema.org-Knoten eines Typs aus den JSON-LD-Blöcken (oberste Ebene, Listen und {@code @graph}). */
    private static List<JsonNode> knoten(String html, String... typen) {
        List<JsonNode> aus = new ArrayList<>();
        Matcher m = LD.matcher(html);
        while (m.find()) {
            try {
                sammeln(JSON.readTree(m.group(1).trim()), aus, List.of(typen));
            } catch (Exception unlesbar) {
                // ein kaputter Block: die anderen zählen weiter
            }
        }
        return aus;
    }

    private static void sammeln(JsonNode n, List<JsonNode> aus, List<String> typen) {
        if (n == null) {
            return;
        }
        if (n.isArray()) {
            n.forEach(x -> sammeln(x, aus, typen));
            return;
        }
        if (!n.isObject()) {
            return;
        }
        JsonNode typ = n.get("@type");
        boolean passt = typ != null && typen.stream().anyMatch(t -> typ.isArray() ? typ.toString().contains("\"" + t + "\"") : t.equals(typ.asText()));
        if (passt) {
            aus.add(n);
        }
        sammeln(n.get("@graph"), aus, typen);
    }

    /** Preis aus offers: Objekt oder Liste; AggregateOffer zählt mit lowPrice; bei mehreren Angeboten der kleinste (nur EUR oder ohne Währung). */
    private static Optional<BigDecimal> angebot(JsonNode offers) {
        if (offers == null) {
            return Optional.empty();
        }
        List<JsonNode> liste = new ArrayList<>();
        if (offers.isArray()) {
            offers.forEach(liste::add);
        } else {
            liste.add(offers);
        }
        Optional<BigDecimal> best = Optional.empty();
        for (JsonNode o : liste) {
            String waehrung = o.hasNonNull("priceCurrency") ? o.get("priceCurrency").asText() : "EUR";
            if (!"EUR".equalsIgnoreCase(waehrung)) {
                continue;
            }
            JsonNode feld = o.hasNonNull("lowPrice") ? o.get("lowPrice") : o.get("price");
            Optional<BigDecimal> p = feld == null ? Optional.empty() : zahl(feld.asText());
            if (p.isPresent() && (best.isEmpty() || p.get().compareTo(best.get()) < 0)) {
                best = p;
            }
        }
        return best;
    }

    private static Optional<String> erster(String html, List<Pattern> muster) {
        for (Pattern p : muster) {
            Matcher m = p.matcher(html);
            if (m.find()) {
                return Optional.of(m.group(1));
            }
        }
        return Optional.empty();
    }

    /**
     * Eine Zahl aus Shop-Schreibweisen: Kommen Punkt und Komma vor, ist das spätere das Dezimalzeichen; gibt es nur eins und folgen genau drei
     * Ziffern, ist es ein Tausendertrenner, sonst das Dezimalzeichen. Leerzeichen (auch geschützte) fallen weg.
     */
    static Optional<BigDecimal> zahl(String roh) {
        String s = roh.replaceAll("[\\s\\u00A0\\u202F€]", "");
        if (s.isEmpty()) {
            return Optional.empty();
        }
        int punkt = s.lastIndexOf('.');
        int komma = s.lastIndexOf(',');
        String norm;
        if (punkt >= 0 && komma >= 0) {
            char dez = punkt > komma ? '.' : ',';
            char tausend = dez == '.' ? ',' : '.';
            norm = s.replace(String.valueOf(tausend), "").replace(dez, '.');
        } else if (punkt >= 0 || komma >= 0) {
            char z = punkt >= 0 ? '.' : ',';
            int letzte = s.lastIndexOf(z);
            boolean tausender = s.length() - letzte - 1 == 3 && s.indexOf(z) > 0;
            norm = tausender ? s.replace(String.valueOf(z), "") : s.replace(z, '.');
        } else {
            norm = s;
        }
        try {
            BigDecimal b = new BigDecimal(norm);
            return b.signum() > 0 && b.compareTo(MAX) < 0 ? Optional.of(b) : Optional.empty();
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    /** Titel ohne den Shop-Namen dahinter („Name | Shop“, „Name - Shop“, „Name – Shop“, „Name :: Shop“). */
    static String ohneShop(String titel) {
        String t = titel.strip();
        for (String trenner : List.of(" | ", " :: ", " – ", " - ")) {
            int i = t.lastIndexOf(trenner);
            if (i > 0) {
                return t.substring(0, i).strip();
            }
        }
        return t;
    }

    private static Optional<String> text(String roh) {
        String t = roh.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#039;", "'").replaceAll("\\s+", " ").strip();
        if (t.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(t.length() > 80 ? t.substring(0, 80).strip() : t);
    }
}
