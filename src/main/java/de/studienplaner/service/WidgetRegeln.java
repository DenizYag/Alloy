package de.studienplaner.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Regeln für Tray und Widget (rein, ohne JavaFX und AWT): was „–“ tut, welche Inhalte das Widget in welcher Reihenfolge zeigt (gespeichert als
 * Text, gefiltert nach eingeschalteten Bereichen) und wohin ein Widget außerhalb aller Bildschirme zurückgeholt wird.
 */
public final class WidgetRegeln {

    /** „–“: in den Tray mit Widget, oder normal minimieren. */
    public enum Minimieren { TRAY, NORMAL }

    /** Die Inhalte des Widgets; {@code ziel} ist die Seite, deren Bereich an sein muss (null = immer). */
    public enum Inhalt {
        TIMER("Timer", Navigationsziel.LERN_TIMER),
        HEUTE("Heute", null),
        TODOS("To-dos", Navigationsziel.NOTIZEN),
        // „Nächste Klausur“ und „Woche“ sind auf Wunsch des Nutzers weg (18.11.2026); gespeicherte Werte KLAUSUR fallen beim Lesen weg
        FORTSCHRITT("Lernfortschritt", Navigationsziel.LERNPLANER);

        private final String titel;
        private final Navigationsziel ziel;

        Inhalt(String titel, Navigationsziel ziel) {
            this.titel = titel;
            this.ziel = ziel;
        }

        public String titel() {
            return titel;
        }

        public Navigationsziel ziel() {
            return ziel;
        }
    }

    /** Ein Inhalt mit Schalter (an/aus) in der gespeicherten Reihenfolge. */
    public record Eintrag(Inhalt inhalt, boolean an) { }

    /** Ein Rechteck in Bildschirmkoordinaten. */
    public record Rechteck(double x, double y, double breite, double hoehe) {
        double sichtbarMit(Rechteck r) {
            double b = Math.min(x + breite, r.x + r.breite) - Math.max(x, r.x);
            double h = Math.min(y + hoehe, r.y + r.hoehe) - Math.max(y, r.y);
            return b <= 0 || h <= 0 ? 0 : b * h;
        }
    }

    /** So viel vom Widget muss auf einem Bildschirm liegen (Pixel in jede Richtung), sonst wird es zurückgeholt. */
    public static final double MINDEST_SICHTBAR = 40;
    public static final double RAND = 16;

    private WidgetRegeln() {
    }

    public static Minimieren minimieren(boolean trayMoeglich, boolean widgetBeimMinimieren) {
        return trayMoeglich && widgetBeimMinimieren ? Minimieren.TRAY : Minimieren.NORMAL;
    }

    /** Liest die gespeicherte Liste „TIMER,-HEUTE,TODOS“ (Minus = aus); fehlende Inhalte kommen an hinten an, Unbekanntes fällt weg. */
    public static List<Eintrag> lesen(String text) {
        List<Eintrag> liste = new ArrayList<>();
        Set<Inhalt> gesehen = new LinkedHashSet<>();
        if (text != null) {
            for (String teil : text.split(",")) {
                String t = teil.strip();
                boolean aus = t.startsWith("-");
                try {
                    Inhalt i = Inhalt.valueOf(aus ? t.substring(1) : t);
                    if (gesehen.add(i)) {
                        liste.add(new Eintrag(i, !aus));
                    }
                } catch (IllegalArgumentException unbekannt) {
                    // alter oder fremder Wert: fällt weg
                }
            }
        }
        for (Inhalt i : Inhalt.values()) {
            if (!gesehen.contains(i)) {
                liste.add(new Eintrag(i, true));
            }
        }
        return liste;
    }

    public static String schreiben(List<Eintrag> liste) {
        return String.join(",", liste.stream().map(e -> (e.an() ? "" : "-") + e.inhalt().name()).toList());
    }

    /** Ein Eintrag eine Stelle nach oben (-1) oder unten (+1); am Rand bleibt alles, wie es ist. */
    public static List<Eintrag> verschieben(List<Eintrag> liste, int index, int richtung) {
        List<Eintrag> neu = new ArrayList<>(liste);
        int ziel = index + richtung;
        if (index < 0 || index >= neu.size() || ziel < 0 || ziel >= neu.size()) {
            return neu;
        }
        Eintrag e = neu.remove(index);
        neu.add(ziel, e);
        return neu;
    }

    /** Ziehen und Ablegen: {@code was} kommt vor {@code vor} (null = ans Ende); alles andere bleibt in seiner Reihenfolge. */
    public static List<Eintrag> verschieben(List<Eintrag> liste, Inhalt was, Inhalt vor) {
        List<Eintrag> neu = new ArrayList<>(liste);
        Eintrag e = neu.stream().filter(x -> x.inhalt() == was).findFirst().orElse(null);
        if (e == null || was == vor) {
            return neu;
        }
        neu.remove(e);
        int ziel = vor == null ? neu.size() : neu.stream().map(Eintrag::inhalt).toList().indexOf(vor);
        neu.add(ziel < 0 ? neu.size() : ziel, e);
        return neu;
    }

    /** Was man in den Einstellungen sieht: alle Inhalte, deren Bereich sichtbar ist (an oder aus), in der gespeicherten Reihenfolge. */
    public static List<Eintrag> einstellbar(List<Eintrag> liste, java.util.function.Predicate<Navigationsziel> bereichSichtbar) {
        return liste.stream().filter(e -> e.inhalt().ziel() == null || bereichSichtbar.test(e.inhalt().ziel())).toList();
    }

    /** Was das Widget zeigt: angeschaltete Inhalte, deren Bereich sichtbar ist, in dieser Reihenfolge. */
    public static List<Inhalt> sichtbar(List<Eintrag> liste, java.util.function.Predicate<Navigationsziel> bereichSichtbar) {
        return liste.stream().filter(Eintrag::an).map(Eintrag::inhalt).filter(i -> i.ziel() == null || bereichSichtbar.test(i.ziel())).toList();
    }

    /**
     * Die Position des Widgets: Liegt es (zum Beispiel nach einem Monitorwechsel) nicht mindestens {@value #MINDEST_SICHTBAR} px breit und hoch
     * auf einem Bildschirm, kommt es oben rechts auf den ersten Bildschirm.
     */
    public static Rechteck zurueckholen(Rechteck widget, List<Rechteck> bildschirme) {
        if (bildschirme.isEmpty()) {
            return widget;
        }
        for (Rechteck b : bildschirme) {
            if (widget.sichtbarMit(b) >= MINDEST_SICHTBAR * MINDEST_SICHTBAR
                    && Math.min(widget.x() + widget.breite(), b.x() + b.breite()) - Math.max(widget.x(), b.x()) >= MINDEST_SICHTBAR
                    && Math.min(widget.y() + widget.hoehe(), b.y() + b.hoehe()) - Math.max(widget.y(), b.y()) >= MINDEST_SICHTBAR) {
                return widget;
            }
        }
        Rechteck erster = bildschirme.get(0);
        return new Rechteck(erster.x() + erster.breite() - widget.breite() - RAND, erster.y() + RAND, widget.breite(), widget.hoehe());
    }

    /** Gespeicherte Position „x;y“; null bei leerem oder unlesbarem Text. */
    public static double[] position(String text) {
        if (text == null) {
            return null;
        }
        String[] t = text.split(";");
        try {
            return t.length == 2 ? new double[] {Double.parseDouble(t[0]), Double.parseDouble(t[1])} : null;
        } catch (NumberFormatException unlesbar) {
            return null;
        }
    }

    public static String position(double x, double y) {
        return Math.round(x) + ";" + Math.round(y);
    }
}
