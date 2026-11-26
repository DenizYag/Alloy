package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10 (Teil 5): Name und Preis aus erfundenen HTML-Schnipseln (wie große Shops sie liefern), ohne Netz. */
class PreisLeserTest {

    @Test
    void jsonLdProduktMitAngebotslisteUndGraph() {
        String html = "<html><head><title>Beispiel Lampe | Beispielshop</title><script type=\"application/ld+json\">{\"@context\":\"https://schema.org\","
                + "\"@graph\":[{\"@type\":\"BreadcrumbList\"},{\"@type\":\"Product\",\"name\":\"Beispiel Lampe &amp; Schirm\",\"offers\":[{\"@type\":\"Offer\","
                + "\"price\":\"39.99\",\"priceCurrency\":\"EUR\"},{\"@type\":\"Offer\",\"price\":\"34.50\",\"priceCurrency\":\"EUR\"}]}]}</script></head></html>";
        PreisLeser.Gelesen g = PreisLeser.lesen(html);
        assertThat(g.name()).contains("Beispiel Lampe & Schirm");
        assertThat(g.preis()).contains(new BigDecimal("34.50"));
    }

    @Test
    void aggregateOfferMitLowPriceUndFremderPreisDavor() {
        String html = "<script>var zubehoer = {\"price\":\"5.00\"};</script><script type='application/ld+json'>{\"@type\":[\"Product\"],"
                + "\"name\":\"Beispiel Regal\",\"offers\":{\"@type\":\"AggregateOffer\",\"lowPrice\":\"1.299,00\",\"priceCurrency\":\"EUR\"}}</script>";
        PreisLeser.Gelesen g = PreisLeser.lesen(html);
        assertThat(g.preis()).contains(new BigDecimal("1299.00"));
        assertThat(g.name()).contains("Beispiel Regal");
    }

    @Test
    void metaAngabenUndTitelOhneShop() {
        String html = "<head><title>Beispiel-Kopfhörer Pro - Beispielshop</title><meta property=\"product:price:amount\" content=\"1.299,00\">"
                + "<meta property=\"og:title\" content=\"Beispiel-Kopfhörer Pro\"></head>";
        assertThat(PreisLeser.lesen(html).preis()).contains(new BigDecimal("1299.00"));
        assertThat(PreisLeser.lesen(html).name()).contains("Beispiel-Kopfhörer Pro");
        assertThat(PreisLeser.lesen("<title>Nur Name :: Shop</title>").name()).contains("Nur Name");
        assertThat(PreisLeser.lesen("<span itemprop=\"price\">1 299,00 €</span>").preis()).contains(new BigDecimal("1299.00"));
    }

    /** Prüfung 22.11.: große Shops ohne JSON-LD (Titel und Preis im Seitenaufbau, z. B. productTitle, a-offscreen, priceAmount). */
    @Test
    void seitenaufbauOhneStrukturierteDaten() {
        String html = "<div><span id=\"productTitle\" class=\"a-size-large\">   Beispiel Lautsprecher | Anthrazit   </span></div>"
                + "<span class=\"a-price\"><span class=\"a-offscreen\">39,99 €</span></span><script>var x = {\"priceAmount\":39.99};</script>";
        PreisLeser.Gelesen g = PreisLeser.lesen(html);
        assertThat(g.name()).contains("Beispiel Lautsprecher | Anthrazit");
        assertThat(g.preis()).contains(new BigDecimal("39.99"));
        assertThat(PreisLeser.lesen("<span class=\"a-offscreen\">1.299,00€</span>").preis()).contains(new BigDecimal("1299.00"));
    }

    @Test
    void zahlenformate() {
        assertThat(PreisLeser.zahl("1,299.00")).contains(new BigDecimal("1299.00"));
        assertThat(PreisLeser.zahl("17,90")).contains(new BigDecimal("17.90"));
        assertThat(PreisLeser.zahl("1.299")).contains(new BigDecimal("1299"));
        assertThat(PreisLeser.zahl("12.5")).contains(new BigDecimal("12.5"));
        assertThat(PreisLeser.zahl("0")).isEmpty();
    }

    @Test
    void fliesstextUndFremdeWaehrungZaehlenNicht() {
        assertThat(PreisLeser.lesen("<p>Jetzt nur 19,99 €!</p>").preis()).isEmpty();
        assertThat(PreisLeser.lesen("<script type=\"application/ld+json\">{\"@type\":\"Product\",\"offers\":{\"price\":\"20\","
                + "\"priceCurrency\":\"USD\"}}</script>").preis()).isEmpty();
    }

    @Test
    void roboterPruefungWirdErkannt() {
        assertThat(PreisLeser.roboterPruefung("<form action=\"/errors/validateCaptcha\"></form>")).isTrue();
        assertThat(PreisLeser.roboterPruefung("<span id=\"productTitle\">Beispiel Lampe</span>")).isFalse();
    }

    @Test
    void robotsTxt() {
        String robots = "User-agent: *\nDisallow: /dp/product-availability/\nDisallow: /*?*phist=\nDisallow: /search/\n\nUser-agent: Studienplaner\n"
                + "Disallow: /privat/\n";
        assertThat(RobotsRegeln.erlaubt(robots, "/dp/B000BEISPIEL", "Beispielbot")).isTrue();
        assertThat(RobotsRegeln.erlaubt(robots, "/dp/product-availability/x", "Beispielbot")).isFalse();
        assertThat(RobotsRegeln.erlaubt(robots, "/a123.html?x=1&phist=1", "Beispielbot")).isFalse();
        assertThat(RobotsRegeln.erlaubt(robots, "/search/x", "Studienplaner-Wishlist")).as("eigene Gruppe gilt").isTrue();
        assertThat(RobotsRegeln.erlaubt(robots, "/privat/x", "Studienplaner-Wishlist")).isFalse();
        assertThat(RobotsRegeln.erlaubt("User-agent: *\nDisallow: /\nAllow: /de/de/p/", "/de/de/p/lampe-123/", "x")).isTrue();
    }
}
