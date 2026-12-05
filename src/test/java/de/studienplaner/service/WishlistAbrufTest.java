package de.studienplaner.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wishlist-Abruf über den echten Lader der App gegen einen erfundenen Shop auf dem eigenen Rechner (127.0.0.1, kein Internet):
 * große Shops schicken die Seite gzip-gepackt, auch ohne Nachfrage.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, WunschService.class, UmbuchungAbgleichTest.Uhr.class})
class WishlistAbrufTest {

    private static final String SEITE = "<html><head><title>Beispiel Lampe | Beispielshop</title></head><body>"
            + "<span id=\"productTitle\">Beispiel Lampe</span><span class=\"a-offscreen\">34,50 €</span></body></html>";

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private WunschService wuensche;
    @Autowired
    private EinstellungService einstellungen;

    private Long profil;
    private HttpServer shop;
    private String basis;

    @BeforeEach
    void vorbereiten() throws IOException {
        profil = beispiel.anlegen().profilId();
        wuensche.seitenladerSetzen(WunschService::ehrlichLaden); // der echte Lader (andere Tests setzen einen erfundenen)
        einstellungen.setzen(null, Option.PREISE_ABRUFEN, 1);
        shop = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        shop.createContext("/robots.txt", t -> antworten(t, 200, "User-agent: *\nDisallow: /verboten/\n", false));
        shop.createContext("/p/gepackt", t -> antworten(t, 200, SEITE, true));
        shop.createContext("/p/pruefung", t -> antworten(t, 200, "<form action=\"/errors/validateCaptcha\">Bitte Zeichen eingeben</form>", false));
        shop.createContext("/p/gesperrt", t -> antworten(t, 503, "Bitte später erneut versuchen", false));
        shop.createContext("/p/ausverkauft", t -> antworten(t, 200, "<span id=\"productTitle\">Beispiel Lampe</span>Derzeit nicht verfügbar", false));
        shop.createContext("/verboten/", t -> antworten(t, 200, SEITE, false));
        shop.createContext("/kurz/", t -> {
            // Kurzlink: leitet weiter wie amzn.eu/d/…
            t.getResponseHeaders().add("Location", t.getRequestURI().getPath().endsWith("gut") ? "/p/gepackt?ref=x" : "/verboten/lampe");
            t.sendResponseHeaders(301, -1);
            t.close();
        });
        shop.start();
        basis = "http://127.0.0.1:" + shop.getAddress().getPort();
    }

    @AfterEach
    void aufraeumen() {
        shop.stop(0);
        einstellungen.setzen(null, Option.PREISE_ABRUFEN, 0);
    }

    private static void antworten(com.sun.net.httpserver.HttpExchange t, int code, String text, boolean gzip) throws IOException {
        byte[] daten = text.getBytes(StandardCharsets.UTF_8);
        if (gzip) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (GZIPOutputStream z = new GZIPOutputStream(b)) {
                z.write(daten);
            }
            daten = b.toByteArray();
            t.getResponseHeaders().add("Content-Encoding", "gzip");
        }
        t.getResponseHeaders().add("Content-Type", "text/html;charset=UTF-8");
        t.sendResponseHeaders(code, daten.length);
        try (OutputStream o = t.getResponseBody()) {
            o.write(daten);
        }
    }

    private WunschService.Zeile zeile(Long id) {
        return wuensche.liste(profil).stream().filter(z -> z.id().equals(id)).findFirst().orElseThrow();
    }

    /** Fehler beim Besitzer: Amazon schickt gzip, die App las die gepackten Bytes als Text („Preis konnte nicht gelesen werden“). */
    @Test
    void gepackteSeiteWirdGelesen() {
        Long id = wuensche.anlegen(profil, basis + "/p/gepackt");
        assertThat(wuensche.preisAbrufen(profil, id)).hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("34.50"));
        assertThat(zeile(id).name()).isEqualTo("Beispiel Lampe");
        assertThat(zeile(id).abrufText()).startsWith("Zuletzt gelesen am");
    }

    /** Kurzlinks werden aufgelöst; die robots.txt gilt auch für das Ziel der Weiterleitung. */
    @Test
    void kurzlinkFolgtWeiterleitungUndAchtetRobotsDesZiels() {
        Long gut = wuensche.anlegen(profil, basis + "/kurz/gut");
        assertThat(wuensche.preisAbrufen(profil, gut)).hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("34.50"));
        Long verboten = wuensche.anlegen(profil, basis + "/kurz/verboten");
        assertThat(wuensche.preisAbrufen(profil, verboten)).isEmpty();
        assertThat(zeile(verboten).abrufText()).contains("robots.txt");
    }

    /** Die UI sagt ehrlich, warum es nicht geht: Roboter-Prüfung (nie umgangen), Sperre per Statuscode, kein Preis auf der Seite. */
    @Test
    void ehrlicheGruende() {
        Long pruefung = wuensche.anlegen(profil, basis + "/p/pruefung");
        Long gesperrt = wuensche.anlegen(profil, basis + "/p/gesperrt");
        Long ausverkauft = wuensche.anlegen(profil, basis + "/p/ausverkauft");
        wuensche.preisAbrufen(profil, pruefung);
        wuensche.preisAbrufen(profil, gesperrt);
        wuensche.preisAbrufen(profil, ausverkauft);
        assertThat(zeile(pruefung).abrufText()).contains("Roboter-Prüfung").contains("von Hand");
        assertThat(zeile(gesperrt).abrufText()).contains("Roboter-Prüfung");
        assertThat(zeile(ausverkauft).abrufText()).contains("kein Preis");
    }

    /** Rückfallebene: Preis von Hand, auch so von der Shop-Seite kopiert. */
    @Test
    void preisVonHand() {
        Long id = wuensche.anlegen(profil, basis + "/p/pruefung");
        wuensche.preisVonHand(profil, id, " 1.299,00 € ");
        assertThat(zeile(id).preis()).isEqualByComparingTo("1299.00");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> wuensche.preisVonHand(profil, id, "gratis"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("als Zahl");
    }
}
