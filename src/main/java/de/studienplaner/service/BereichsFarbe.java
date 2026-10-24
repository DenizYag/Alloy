package de.studienplaner.service;

import de.studienplaner.model.Modulbereich;

import java.util.Collection;
import java.util.Locale;

/**
 * Die feste Palette der Bereichsfarben. Gespeichert wird nur der Schlüssel ({@link #name()}), nie ein Hex-Wert:
 * Die Töne stehen allein in {@code studienplaner.css} als Klassen {@code bereich-chip-<schluessel>}.
 * Rein, ohne JavaFX.
 */
public enum BereichsFarbe {
    VIOLETT("Violett"),
    ORCHIDEE("Orchidee"),
    ROSA("Rosa"),
    TUERKIS("Türkis"),
    LINDGRUEN("Lindgrün"),
    GELB("Gelb"),
    GRAU("Grau"),
    TAUPE("Taupe");

    private final String anzeigename;

    BereichsFarbe(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() { return anzeigename; }

    /** CSS-Klasse des Chips, z. B. "bereich-chip-violett". */
    public String cssKlasse() {
        return "bereich-chip-" + name().toLowerCase(Locale.ROOT);
    }

    /** Wirft bei einem Schlüssel außerhalb der Palette (unmöglich, wird nicht gespeichert). */
    public static BereichsFarbe vonSchluessel(String schluessel) {
        for (BereichsFarbe farbe : values()) {
            if (farbe.name().equals(schluessel)) {
                return farbe;
            }
        }
        throw new IllegalArgumentException("Diese Bereichsfarbe gibt es nicht.");
    }

    /** Die gespeicherte Farbe; ohne (oder mit unbrauchbarem) Wert die Farbe nach der Reihenfolge im Profil. */
    public static BereichsFarbe wirksam(String schluesselOderNull, int position) {
        if (schluesselOderNull != null) {
            for (BereichsFarbe farbe : values()) {
                if (farbe.name().equals(schluesselOderNull)) {
                    return farbe;
                }
            }
        }
        return values()[Math.floorMod(position, values().length)];
    }

    /** Wirksame Farbe eines Bereichs; liest das Profil, läuft also in einer Transaktion. Es wird nichts geschrieben. */
    public static BereichsFarbe wirksam(Modulbereich bereich) {
        return wirksam(bereich.getFarbe(), bereich.getStudiengang().getModulbereiche().indexOf(bereich));
    }

    /** Die erste Farbe, die noch niemand trägt; sind alle vergeben, beginnt die Palette von vorn. */
    public static BereichsFarbe naechsteFreie(Collection<BereichsFarbe> belegt) {
        for (BereichsFarbe farbe : values()) {
            if (!belegt.contains(farbe)) {
                return farbe;
            }
        }
        return values()[belegt.size() % values().length];
    }
}
