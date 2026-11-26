package de.studienplaner.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10 (Teil 5): Wishlist nur aus dem Link, ohne Netz (erfundener Shop), ohne Test-Transaktion wie im Betrieb (Abruf im Hintergrund). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, WunschService.class, Runde10FinanzTest.Uhr.class})
class Runde10WishlistTest {

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private WunschService wuensche;
    @Autowired
    private EinstellungService einstellungen;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    /** Teil 5: nur ein Link; Name und Preis kommen vom (hier erfundenen) Shop, höchstens einmal am Tag; ein eigener Name bleibt. */
    @Test
    void wishlistNurAusDemLink() {
        java.util.concurrent.atomic.AtomicInteger geladen = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<String> preis = new java.util.concurrent.atomic.AtomicReference<>("34.50");
        wuensche.seitenladerSetzen(uri -> {
            geladen.incrementAndGet();
            return WunschService.Geladen.seite("<script type=\"application/ld+json\">{\"@type\":\"Product\",\"name\":\"Beispiel Lampe\","
                    + "\"offers\":{\"price\":\"" + preis.get() + "\",\"priceCurrency\":\"EUR\"}}</script>");
        });
        WunschService.pauseMs = 0;
        einstellungen.setzen(null, Option.PREISE_ABRUFEN, 1);
        Long id = wuensche.anlegen(profil, "https://shop.example.com/p/lampe-123");
        assertThat(wuensche.liste(profil)).filteredOn(z -> z.id().equals(id)).first().satisfies(z -> {
            assertThat(z.name()).isEqualTo("shop.example.com");
            assertThat(z.abrufText()).isEqualTo("Wird bald gelesen");
        });
        assertThat(wuensche.abrufFaellige()).isEqualTo(1);
        WunschService.Zeile z = wuensche.liste(profil).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
        assertThat(z.name()).isEqualTo("Beispiel Lampe");
        assertThat(z.preis()).isEqualByComparingTo("34.50");
        assertThat(z.abrufText()).startsWith("Zuletzt gelesen am 21.11.2026");
        assertThat(wuensche.abrufFaellige()).as("heute schon versucht").isZero();
        assertThat(wuensche.alleAbrufen(profil)).as("Aktualisieren liest trotzdem neu").isEqualTo(1);
        preis.set("29.90");
        wuensche.umbenennen(profil, id, "Meine Lampe");
        wuensche.preisAbrufen(profil, id);
        z = wuensche.liste(profil).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
        assertThat(z.preis()).as("zweiter Abruf am selben Tag ersetzt den Preis").isEqualByComparingTo("29.90");
        assertThat(z.name()).as("eigener Name bleibt").isEqualTo("Meine Lampe");
        einstellungen.setzen(null, Option.PREISE_ABRUFEN, 0);
        int vorher = geladen.get();
        assertThat(wuensche.preisAbrufen(profil, id)).isEmpty();
        assertThat(geladen.get()).as("ohne Option nie ins Netz").isEqualTo(vorher);
        einstellungen.setzen(null, Option.PREISE_ABRUFEN, 1);
    }
}
