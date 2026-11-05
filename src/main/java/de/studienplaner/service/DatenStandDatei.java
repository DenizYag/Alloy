package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Liest und schreibt {@code <data>/sicherung/stand.txt} (erst {@code .tmp}, dann umbenennen). Wirft nie. */
public final class DatenStandDatei {

    public static final String NAME = "stand.txt";

    private DatenStandDatei() {
    }

    public static Path datei(Path datenordner) {
        return datenordner.resolve("sicherung").resolve(NAME);
    }

    /** Leer, wenn es die Datei nicht gibt oder sie nicht lesbar ist. */
    public static Optional<DatenStand> lesen(Path datenordner) {
        try {
            return DatenStand.lesen(Files.readString(datei(datenordner)));
        } catch (IOException | RuntimeException keinStand) {
            return Optional.empty();
        }
    }

    /** @return ob geschrieben wurde; Fehler werden still ignoriert (das Beenden der App darf nie blockieren) */
    public static boolean schreiben(Path datenordner, DatenStand stand) {
        try {
            Path ziel = datei(datenordner);
            Files.createDirectories(ziel.getParent());
            Path tmp = ziel.resolveSibling(NAME + ".tmp");
            Files.writeString(tmp, stand.alsText());
            try {
                Files.move(tmp, ziel, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException nichtAtomar) {
                Files.move(tmp, ziel, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException ignorieren) {
            return false;
        }
    }
}
