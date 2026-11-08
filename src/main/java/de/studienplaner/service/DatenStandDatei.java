package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Liest und schreibt die Stand-Dateien im Sicherungsordner ({@link DatenPfad.Ort#sicherungsordner}, Standard {@code <data>/sicherung}; erst {@code .tmp}, dann umbenennen). Wirft nie.
 * <ul>
 *   <li>{@value #NAME}: der Höchststand ({@link DatenHoechststand}); nur er steuert die Verlust-Warnung beim Start.</li>
 *   <li>{@value #LETZTER}: der Stand beim letzten Beenden, immer geschrieben; die Sicherung kopiert ihn als Begleitdatei, damit sie
 *       ohne Öffnen der Datenbank als verdächtig erkannt werden kann.</li>
 * </ul>
 */
public final class DatenStandDatei {

    public static final String NAME = "stand.txt";
    public static final String LETZTER = "letzter-stand.txt";

    private DatenStandDatei() {
    }

    public static Path datei(DatenPfad.Ort ort) {
        return ort.sicherungsordner().resolve(NAME);
    }

    public static Path letzterDatei(DatenPfad.Ort ort) {
        return ort.sicherungsordner().resolve(LETZTER);
    }

    /** Mit dem Standard-Sicherungsordner {@code <datenordner>/sicherung}. */
    public static Path datei(Path datenordner) {
        return datei(new DatenPfad.Ort(datenordner));
    }

    public static Path letzterDatei(Path datenordner) {
        return letzterDatei(new DatenPfad.Ort(datenordner));
    }

    /** Der Höchststand; leer, wenn es die Datei nicht gibt oder sie nicht lesbar ist. */
    public static Optional<DatenStand> lesen(DatenPfad.Ort ort) {
        return lesenAus(datei(ort));
    }

    public static Optional<DatenStand> lesen(Path datenordner) {
        return lesen(new DatenPfad.Ort(datenordner));
    }

    /** Der Stand beim letzten Beenden; leer, wenn es die Datei nicht gibt oder sie nicht lesbar ist. */
    public static Optional<DatenStand> lesenLetzter(DatenPfad.Ort ort) {
        return lesenAus(letzterDatei(ort));
    }

    public static Optional<DatenStand> lesenLetzter(Path datenordner) {
        return lesenLetzter(new DatenPfad.Ort(datenordner));
    }

    static Optional<DatenStand> lesenAus(Path datei) {
        try {
            return DatenStand.lesen(Files.readString(datei));
        } catch (IOException | RuntimeException keinStand) {
            return Optional.empty();
        }
    }

    /** Schreibt den Höchststand ohne Vergleich. @return ob geschrieben wurde; Fehler werden still ignoriert (das Beenden darf nie blockieren) */
    public static boolean schreiben(DatenPfad.Ort ort, DatenStand stand) {
        return schreibenNach(datei(ort), stand);
    }

    public static boolean schreiben(Path datenordner, DatenStand stand) {
        return schreiben(new DatenPfad.Ort(datenordner), stand);
    }

    private static boolean schreibenNach(Path ziel, DatenStand stand) {
        try {
            Files.createDirectories(ziel.getParent());
            Path tmp = ziel.resolveSibling(ziel.getFileName() + ".tmp");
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

    /**
     * Beim Beenden der App: der Stand beim Beenden wird immer notiert, der Höchststand nur, wenn der aktuelle Stand in keinem Wert
     * niedriger ist. @return ob der Höchststand neu geschrieben wurde
     */
    public static boolean beimBeenden(DatenPfad.Ort ort, DatenStand aktuell) {
        schreibenNach(letzterDatei(ort), aktuell);
        if (!DatenHoechststand.ersetzt(lesen(ort), aktuell)) {
            return false;
        }
        return schreiben(ort, aktuell);
    }

    public static boolean beimBeenden(Path datenordner, DatenStand aktuell) {
        return beimBeenden(new DatenPfad.Ort(datenordner), aktuell);
    }

    /** "Stand übernehmen": der aktuelle Stand gilt ab jetzt als Höchststand (auch wenn er niedriger ist). */
    public static boolean uebernehmen(DatenPfad.Ort ort, DatenStand aktuell) {
        boolean geschrieben = schreiben(ort, aktuell);
        schreibenNach(letzterDatei(ort), aktuell);
        return geschrieben;
    }

    public static boolean uebernehmen(Path datenordner, DatenStand aktuell) {
        return uebernehmen(new DatenPfad.Ort(datenordner), aktuell);
    }

    /**
     * Nach einem bewussten Löschen von Profilen in der App: Das Gelöschte verschwindet auch aus dem Höchststand, damit beim nächsten
     * Start kein falscher Alarm kommt. Ohne gespeicherten Höchststand passiert nichts.
     */
    public static boolean nachBewusstemLoeschen(DatenPfad.Ort ort, DatenStand vorher, DatenStand nachher) {
        Optional<DatenStand> hoechst = lesen(ort);
        if (hoechst.isEmpty()) {
            return false;
        }
        return schreiben(ort, DatenHoechststand.nachLoeschen(hoechst.get(), vorher, nachher));
    }

    public static boolean nachBewusstemLoeschen(Path datenordner, DatenStand vorher, DatenStand nachher) {
        return nachBewusstemLoeschen(new DatenPfad.Ort(datenordner), vorher, nachher);
    }

    /**
     * Nach einem bewussten Löschen einzelner Module oder Versuche in der App: Der Höchststand passt sich an, wenn danach noch mindestens
     * 80 % des Stands davor übrig sind ({@link DatenHoechststand#nachEinzelnemLoeschen}); sonst bleibt die Warnung. Ohne gespeicherten
     * Höchststand passiert nichts. @return ob der Höchststand neu geschrieben wurde
     */
    public static boolean nachBewusstemLoeschenEinzelner(DatenPfad.Ort ort, DatenStand vorher, DatenStand nachher) {
        Optional<DatenStand> hoechst = lesen(ort);
        if (hoechst.isEmpty()) {
            return false;
        }
        Optional<DatenStand> neu = DatenHoechststand.nachEinzelnemLoeschen(hoechst.get(), vorher, nachher);
        return neu.isPresent() && schreiben(ort, neu.get());
    }

    public static boolean nachBewusstemLoeschenEinzelner(Path datenordner, DatenStand vorher, DatenStand nachher) {
        return nachBewusstemLoeschenEinzelner(new DatenPfad.Ort(datenordner), vorher, nachher);
    }
}
