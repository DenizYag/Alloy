package de.studienplaner.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Lädt Kartenkacheln von OpenStreetMap. Gesendet wird nur der Kartenausschnitt, nie Daten des Nutzers. */
public final class KartenKacheln {

    private static final HttpClient NETZ = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private KartenKacheln() {
    }

    /** Eigene Kennung statt „Java“ (Nutzungsregeln von OpenStreetMap). */
    public static String kennung() {
        return FensterText.NAME + "/" + FensterText.VERSION + " (Desktop-Lernprojekt)";
    }

    /** Das Bild der Kachel (PNG-Bytes); leer bei Fehler oder ohne Netz. */
    public static CompletableFuture<Optional<byte[]>> laden(int zoom, int x, int y) {
        HttpRequest anfrage = HttpRequest.newBuilder(URI.create("https://tile.openstreetmap.org/" + zoom + "/" + x + "/" + y + ".png"))
                .header("User-Agent", kennung()).timeout(Duration.ofSeconds(10)).GET().build();
        return NETZ.sendAsync(anfrage, HttpResponse.BodyHandlers.ofByteArray())
                .thenApply(antwort -> antwort.statusCode() == 200 ? Optional.of(antwort.body()) : Optional.<byte[]>empty())
                .exceptionally(keinNetz -> Optional.empty());
    }
}
