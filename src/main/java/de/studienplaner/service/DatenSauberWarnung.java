package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Die gespeicherte Warnung der Prüfung nach dem Beenden (reine Klasse, wirft nie): Weicht die geschlossene Datei vom Stand vor dem Schließen
 * ab, steht in {@value #NAME} (im Sicherungsordner) {@code erwartet=Profile,Module,Versuche} und {@code gefunden=...} (oder {@code unlesbar});
 * nur Zahlen. Der nächste Start liest sie und meldet sie; eine bestandene Prüfung löscht sie.
 */
public final class DatenSauberWarnung {

    public static final String NAME = "sauber-warnung.txt";

    private DatenSauberWarnung() {
    }

    static Path datei(DatenPfad.Ort ort) {
        return ort.sicherungsordner().resolve(NAME);
    }

    public static void schreiben(DatenPfad.Ort ort, DatenStand erwartet, Optional<DatenStand> gefunden) {
        try {
            Files.createDirectories(ort.sicherungsordner());
            Path tmp = datei(ort).resolveSibling(NAME + ".tmp");
            Files.writeString(tmp, "erwartet=" + zahlen(erwartet) + "\ngefunden=" + gefunden.map(DatenSauberWarnung::zahlen).orElse("unlesbar") + "\n");
            Files.move(tmp, datei(ort), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException ignorieren) {
            // die Prüfung darf das Beenden nie stören
        }
    }

    public static void loeschen(DatenPfad.Ort ort) {
        try {
            Files.deleteIfExists(datei(ort)); // nur die eigene Warnungsdatei
        } catch (IOException | RuntimeException ignorieren) {
            // bleibt liegen, der nächste Start meldet dann zu viel statt zu wenig
        }
    }

    /** Der Text für den Start; leer, wenn es keine Warnung gibt. */
    public static Optional<String> lesen(DatenPfad.Ort ort) {
        try {
            if (!Files.isRegularFile(datei(ort))) {
                return Optional.empty();
            }
            String erwartet = null;
            String gefunden = null;
            for (String zeile : Files.readString(datei(ort)).split("\\R")) {
                if (zeile.startsWith("erwartet=")) {
                    erwartet = zeile.substring(9).trim();
                } else if (zeile.startsWith("gefunden=")) {
                    gefunden = zeile.substring(9).trim();
                }
            }
            return erwartet == null || gefunden == null ? Optional.empty() : Optional.of(DatenSicherungText.sauberAbweichung(erwartet, gefunden));
        } catch (IOException | RuntimeException unlesbar) {
            return Optional.empty();
        }
    }

    private static String zahlen(DatenStand s) {
        return s.profile() + "," + s.module() + "," + s.versuche();
    }
}
