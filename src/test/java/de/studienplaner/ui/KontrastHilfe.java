package de.studienplaner.ui;

/** Rechenhilfe für Kontrasttests (WCAG): relative Helligkeit und Kontrastverhältnis zweier Hex-Farben. */
final class KontrastHilfe {

    private KontrastHilfe() {
    }

    private static double kanal(int wert) {
        double c = wert / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    static double helligkeit(String hex) {
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);
        return 0.2126 * kanal(r) + 0.7152 * kanal(g) + 0.0722 * kanal(b);
    }

    static double kontrast(String a, String b) {
        double ha = helligkeit(a);
        double hb = helligkeit(b);
        return (Math.max(ha, hb) + 0.05) / (Math.min(ha, hb) + 0.05);
    }
}
