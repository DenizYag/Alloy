package de.studienplaner.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Liest den Kopf einer H2-Datei ({@code .mv.db}, MVStore) OHNE H2 zu öffnen und ohne etwas zu schreiben (reine Klasse). Die Datei
 * beginnt mit zwei Kopf-Blöcken zu je 4096 Byte, jeder eine Textzeile wie {@code H:2,block:2,chunk:7,version:7,fletcher:1a2b}
 * (Zahlen hexadezimal). Ein Kopf zählt nur mit richtiger Prüfsumme; wie H2 gilt der gültige Kopf mit der höheren Version.
 * <p>
 * Rückfall: Jeder gespeicherte Abschnitt (chunk) hat eine eigene Version, die Version ist also nie kleiner als die Nummer des
 * Abschnitts. Steht im Kopf {@code version < chunk}, wurde die Datei auf einen älteren Stand zurückgesetzt. Das ist eine
 * Teil-Erkennung: Ein Rückfall, der einen stimmigen Kopf hinterlässt, fällt hier nicht auf.
 */
public final class DatenKopf {

    private static final int BLOCK = 4096;

    /** @param chunk Nummer des letzten Abschnitts; @param version Version dieses Abschnitts */
    public record Kopf(long chunk, long version) {

        public boolean zurueckgesetzt() {
            return version < chunk;
        }
    }

    private DatenKopf() {
    }

    /** Der gültige Kopf mit der höchsten Version; leer, wenn die Datei fehlt, zu kurz oder unlesbar ist oder kein Kopf stimmt. Wirft nie. */
    public static Optional<Kopf> lesen(Path datei) {
        try (InputStream in = Files.newInputStream(datei)) {
            byte[] anfang = in.readNBytes(2 * BLOCK);
            Kopf beste = null;
            for (int block = 0; block < 2; block++) {
                int von = block * BLOCK;
                if (von >= anfang.length) {
                    break;
                }
                Optional<Kopf> kopf = block(anfang, von, Math.min(BLOCK, anfang.length - von));
                if (kopf.isPresent() && (beste == null || kopf.get().version() > beste.version())) {
                    beste = kopf.get();
                }
            }
            return Optional.ofNullable(beste);
        } catch (IOException | RuntimeException unlesbar) {
            return Optional.empty();
        }
    }

    /** Ist die Datei zurückgesetzt (siehe Klassenbeschreibung)? Nein bei allem, was sich nicht sicher lesen lässt. */
    public static boolean zurueckgesetzt(Path datei) {
        return lesen(datei).map(Kopf::zurueckgesetzt).orElse(false);
    }

    private static Optional<Kopf> block(byte[] daten, int von, int laenge) {
        int ende = von;
        while (ende < von + laenge && daten[ende] != '\n') {
            ende++;
        }
        if (ende >= von + laenge) {
            return Optional.empty(); // keine Zeile zu Ende: kein Kopf
        }
        String zeile = new String(daten, von, ende - von, StandardCharsets.ISO_8859_1);
        int marke = zeile.lastIndexOf(",fletcher:");
        if (!zeile.startsWith("H:") || marke < 0) {
            return Optional.empty();
        }
        byte[] text = zeile.substring(0, marke).getBytes(StandardCharsets.ISO_8859_1);
        long erwartet = Long.parseLong(wert(zeile, "fletcher"), 16) & 0xffffffffL;
        if (erwartet != (fletcher32(text) & 0xffffffffL)) {
            return Optional.empty();
        }
        return Optional.of(new Kopf(Long.parseLong(wert(zeile, "chunk"), 16), Long.parseLong(wert(zeile, "version"), 16)));
    }

    private static String wert(String zeile, String schluessel) {
        for (String teil : zeile.split(",")) {
            if (teil.startsWith(schluessel + ":")) {
                return teil.substring(schluessel.length() + 1);
            }
        }
        throw new IllegalArgumentException("fehlt: " + schluessel);
    }

    /** Dieselbe Prüfsumme wie H2 (Fletcher-32 über 16-Bit-Wörter, ein übrig bleibendes Byte zählt als oberes Byte). */
    static int fletcher32(byte[] bytes) {
        int i = 0;
        int len = bytes.length / 2;
        long s1 = 0xffff;
        long s2 = 0xffff;
        while (len > 0) {
            int blockLaenge = Math.min(len, 718);
            len -= blockLaenge;
            do {
                s1 += ((bytes[i++] & 0xff) << 8) | (bytes[i++] & 0xff);
                s2 += s1;
            } while (--blockLaenge > 0);
            s1 = (s1 & 0xffff) + (s1 >>> 16);
            s2 = (s2 & 0xffff) + (s2 >>> 16);
        }
        if ((bytes.length & 1) != 0) {
            s1 += (bytes[i] & 0xff) << 8;
            s2 += s1;
        }
        s1 = (s1 & 0xffff) + (s1 >>> 16);
        s2 = (s2 & 0xffff) + (s2 >>> 16);
        return (int) ((s2 << 16) | s1);
    }
}
