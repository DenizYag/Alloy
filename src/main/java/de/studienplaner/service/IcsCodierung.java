package de.studienplaner.service;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Macht aus den Bytes einer ICS-Datei Text (rein, ohne JavaFX und Spring). Reihenfolge: BOM (UTF-32 LE/BE, UTF-8, UTF-16 LE/BE), sonst NUL-Muster
 * (UTF-16 LE/BE ohne BOM, Block C3), sonst strikte UTF-8-Prüfung über den GANZEN Block, sonst Windows-1252 (die dort nicht definierten Bytes 0x81, 0x8D,
 * 0x8F, 0x90, 0x9D wie ISO-8859-1). Text bricht nie ab; nur NUL-Bytes ohne BOM und ohne UTF-16-Muster gelten als Binärdatei.
 */
public final class IcsCodierung {

    private IcsCodierung() {
    }

    public enum Art {
        UTF8("UTF-8"), UTF8_BOM(Sprache.t("UTF-8 mit BOM", "UTF-8 with BOM")), UTF16_LE("UTF-16 LE"), UTF16_BE("UTF-16 BE"), UTF32_LE("UTF-32 LE"), UTF32_BE("UTF-32 BE"),
        WINDOWS_1252("Windows-1252"), BINAER(Sprache.t("binär", "binary"));

        private final String anzeige;

        Art(String anzeige) {
            this.anzeige = anzeige;
        }

        public String anzeige() {
            return anzeige;
        }
    }

    public record Ergebnis(String text, Art art) {
    }

    /** Die Zeichen 0x80 bis 0x9F in Windows-1252; 0 = nicht definiert (dann wie ISO-8859-1 das Byte selbst). */
    private static final char[] CP1252 = {'€', 0, '‚', 'ƒ', '„', '…', '†', '‡', 'ˆ', '‰', 'Š', '‹',
            'Œ', 0, 'Ž', 0, 0, '‘', '’', '“', '”', '•', '–', '—', '˜', '™', 'š', '›', 'œ', 0,
            'ž', 'Ÿ'};

    /** Der Text ohne führende Leerzeichen, Leerzeilen und U+FEFF (auch ein zweites BOM nach dem ersten). */
    public static Ergebnis dekodieren(byte[] b) {
        Ergebnis e = roh(b);
        return new Ergebnis(e.text().replaceFirst("^[\\s\\uFEFF]+", ""), e.art());
    }

    private static Ergebnis roh(byte[] b) {
        if (beginntMit(b, 0x00, 0x00, 0xFE, 0xFF)) {
            return new Ergebnis(new String(b, 4, b.length - 4, Charset.forName("UTF-32BE")), Art.UTF32_BE);
        }
        if (beginntMit(b, 0xFF, 0xFE, 0x00, 0x00)) { // vor UTF-16 LE: beginnt genauso mit FF FE
            return new Ergebnis(new String(b, 4, b.length - 4, Charset.forName("UTF-32LE")), Art.UTF32_LE);
        }
        if (beginntMit(b, 0xEF, 0xBB, 0xBF)) {
            return new Ergebnis(utf8OderWindows(b, 3), Art.UTF8_BOM);
        }
        if (beginntMit(b, 0xFF, 0xFE)) {
            return new Ergebnis(new String(b, 2, b.length - 2, StandardCharsets.UTF_16LE), Art.UTF16_LE);
        }
        if (beginntMit(b, 0xFE, 0xFF)) {
            return new Ergebnis(new String(b, 2, b.length - 2, StandardCharsets.UTF_16BE), Art.UTF16_BE);
        }
        int nulGerade = 0, nulUngerade = 0;
        for (int i = 0; i < b.length; i++) {
            if (b[i] == 0) {
                if (i % 2 == 0) nulGerade++; else nulUngerade++;
            }
        }
        if (nulGerade + nulUngerade > 0) {
            int paare = b.length / 2;
            // UTF-16 ohne BOM (die echte Stine-Datei): gerade Länge, NUL an fast jeder zweiten Stelle, auf der anderen Seite fast nie
            if (b.length % 2 == 0 && nulUngerade >= paare * 0.7 && nulGerade <= paare * 0.05) {
                return new Ergebnis(new String(b, StandardCharsets.UTF_16LE), Art.UTF16_LE);
            }
            if (b.length % 2 == 0 && nulGerade >= paare * 0.7 && nulUngerade <= paare * 0.05) {
                return new Ergebnis(new String(b, StandardCharsets.UTF_16BE), Art.UTF16_BE);
            }
            return new Ergebnis("", Art.BINAER);
        }
        String utf8 = utf8(b, 0);
        return utf8 != null ? new Ergebnis(utf8, Art.UTF8) : new Ergebnis(windows1252(b, 0), Art.WINDOWS_1252);
    }

    /** Beginnen die Bytes mit dieser Folge? Auch für die Archiv-Kennung in {@link IcsDatei}. */
    static boolean beginntMit(byte[] b, int... folge) {
        if (b.length < folge.length) {
            return false;
        }
        for (int i = 0; i < folge.length; i++) {
            if ((b[i] & 0xFF) != folge[i]) {
                return false;
            }
        }
        return true;
    }

    /** Nach einem UTF-8-BOM: strikt UTF-8, sonst (BOM gelogen) Windows-1252. */
    private static String utf8OderWindows(byte[] b, int von) {
        String t = utf8(b, von);
        return t != null ? t : windows1252(b, von);
    }

    /** Strikt UTF-8 über den ganzen Block; null bei einem ungültigen Byte. */
    private static String utf8(byte[] b, int von) {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(b, von, b.length - von)).toString();
        } catch (CharacterCodingException ungueltig) {
            return null;
        }
    }

    private static String windows1252(byte[] b, int von) {
        char[] aus = new char[b.length - von];
        for (int i = von; i < b.length; i++) {
            int x = b[i] & 0xFF;
            char c = x >= 0x80 && x <= 0x9F ? CP1252[x - 0x80] : 0;
            aus[i - von] = c != 0 ? c : (char) x;
        }
        return new String(aus);
    }
}
