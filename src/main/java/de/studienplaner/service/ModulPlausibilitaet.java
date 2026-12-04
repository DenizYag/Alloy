package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Die EINE Stelle für die Plausibilität der Zahlen eines Moduls (rein, ohne JavaFX); Service UND Formular nutzen sie.
 * <ul>
 *   <li>UNMÖGLICH (logisch ausgeschlossen, z. B. Übungs-CP größer als die CP, negative Zahlen, Prüfungsdauer unter 1):
 *       wird nicht gespeichert. Das Formular markiert das Feld und nennt den Grund, der Service lehnt es mit
 *       {@link IllegalArgumentException} ab.</li>
 *   <li>UNGEWÖHNLICH (selten, aber möglich, z. B. sehr hoher eigener Lernaufwand): Das Formular zeigt vor dem Speichern einen
 *       Hinweis unter dem Feld; gespeichert wird trotzdem, danach kommt keine Meldung dazu.</li>
 * </ul>
 */
public final class ModulPlausibilitaet {

    public static final int MAX_PRUEFUNG_MINUTEN = 600;
    public static final int MAX_STUNDEN = 1000;
    /** Ab dieser Prüfungsdauer (Minuten) fragt das Formular nach: vier Stunden. */
    public static final int UNGEWOEHNLICH_PRUEFUNG_MINUTEN = 240;
    /** Mehr als so viele Stunden pro CP als eigener Lernaufwand sind ungewöhnlich. */
    public static final int UNGEWOEHNLICH_LERNAUFWAND_JE_CP = 40;
    /** Mehr Präsenz als Stunden pro CP der höchsten Stufe (Nerd) ist ungewöhnlich. */
    public static final int UNGEWOEHNLICH_PRAESENZ_JE_CP = 30;

    public enum Feld { UEBUNGS_CP, PRUEFUNGSDAUER, PRAESENZ, SELBSTSTUDIUM, EIGENER_LERNAUFWAND }

    public enum Schwere { UNMOEGLICH, UNGEWOEHNLICH }

    /** Ein Befund zu einem Feld mit dem Grund in einfachen Worten. */
    public record Befund(Feld feld, Schwere schwere, String text) { }

    private ModulPlausibilitaet() {
    }

    public static String uebungenZuGross(int creditPoints) {
        return Sprache.englisch()
                ? "The tutorials cannot have more " + Leistungseinheit.name() + " than the whole module ("
                        + ModulFeldText.zahl(BigDecimal.valueOf(creditPoints)) + " " + Leistungseinheit.name() + ")."
                : "Die Übungen können nicht mehr " + Leistungseinheit.name() + " haben als das ganze Modul ("
                        + ModulFeldText.zahl(BigDecimal.valueOf(creditPoints)) + " " + Leistungseinheit.name() + ").";
    }

    public static String uebungenNegativ() {
        return Sprache.englisch() ? "The " + ModulFeldText.uebungsCp() + " must not be negative."
                : "Die " + ModulFeldText.uebungsCp() + " dürfen nicht negativ sein.";
    }

    public static String uebungenNachkomma() {
        return Sprache.englisch() ? "The " + ModulFeldText.uebungsCp() + " may have at most two decimal places."
                : "Die " + ModulFeldText.uebungsCp() + " dürfen höchstens zwei Nachkommastellen haben.";
    }
    public static final String DAUER_BEREICH = Sprache.englisch() ? "The exam duration must be between 1 and " + MAX_PRUEFUNG_MINUTEN + " minutes."
            : "Die Prüfungsdauer muss zwischen 1 und " + MAX_PRUEFUNG_MINUTEN + " Minuten liegen.";
    public static final String DAUER_LANG = Sprache.t("Eine Prüfung von mehr als 4 Stunden ist sehr lang. Prüfe den Wert.",
            "An exam of more than 4 hours is very long. Check the value.");

    public static String stundenBereich(String name) {
        return name + (Sprache.englisch() ? " must be between 0 and " + MAX_STUNDEN + " hours."
                : " muss zwischen 0 und " + MAX_STUNDEN + " Stunden liegen.");
    }

    public static String lernaufwandHoch(int creditPoints) {
        return Sprache.englisch()
                ? "That is more than " + UNGEWOEHNLICH_LERNAUFWAND_JE_CP + " hours per " + Leistungseinheit.name() + " ("
                        + ModulFeldText.zahl(BigDecimal.valueOf((long) creditPoints * UNGEWOEHNLICH_LERNAUFWAND_JE_CP)) + " h for "
                        + creditPoints + " " + Leistungseinheit.name() + "). Check the value."
                : "Das sind mehr als " + UNGEWOEHNLICH_LERNAUFWAND_JE_CP + " Stunden pro " + Leistungseinheit.name() + " ("
                        + ModulFeldText.zahl(BigDecimal.valueOf((long) creditPoints * UNGEWOEHNLICH_LERNAUFWAND_JE_CP)) + " h bei "
                        + creditPoints + " " + Leistungseinheit.name() + "). Prüfe den Wert.";
    }

    public static final String PRAESENZ_HOCH = Sprache.t("Die Präsenz ist größer als der ganze Aufwand des Moduls. Prüfe den Wert.",
            "The in-person time is larger than the whole effort of the module. Check the value.");

    /**
     * Alle Befunde, unmögliche zuerst.
     *
     * @param creditPoints die CP des Moduls; null = unbekannt (dann entfallen die Regeln, die sie brauchen)
     */
    public static List<Befund> pruefe(ModulInfo e, Integer creditPoints) {
        List<Befund> liste = new ArrayList<>();
        BigDecimal uebung = e.uebungsCp();
        if (uebung != null) {
            if (uebung.signum() < 0) {
                liste.add(new Befund(Feld.UEBUNGS_CP, Schwere.UNMOEGLICH, uebungenNegativ()));
            } else if (uebung.scale() > 2 && uebung.stripTrailingZeros().scale() > 2) {
                liste.add(new Befund(Feld.UEBUNGS_CP, Schwere.UNMOEGLICH, uebungenNachkomma()));
            } else if (creditPoints != null && uebung.compareTo(BigDecimal.valueOf(creditPoints)) > 0) {
                liste.add(new Befund(Feld.UEBUNGS_CP, Schwere.UNMOEGLICH, uebungenZuGross(creditPoints)));
            }
        }
        Integer dauer = e.pruefungMinuten();
        if (dauer != null && (dauer < 1 || dauer > MAX_PRUEFUNG_MINUTEN)) {
            liste.add(new Befund(Feld.PRUEFUNGSDAUER, Schwere.UNMOEGLICH, DAUER_BEREICH));
        } else if (dauer != null && dauer > UNGEWOEHNLICH_PRUEFUNG_MINUTEN) {
            liste.add(new Befund(Feld.PRUEFUNGSDAUER, Schwere.UNGEWOEHNLICH, DAUER_LANG));
        }
        stunden(liste, Feld.PRAESENZ, e.praesenzStunden(), Sprache.t("Die Präsenz", "The in-person time"));
        stunden(liste, Feld.SELBSTSTUDIUM, e.selbststudiumStunden(), Sprache.t("Das Selbststudium", "The self-study time"));
        stunden(liste, Feld.EIGENER_LERNAUFWAND, e.eigenerLernaufwandStunden(), Sprache.t("Der eigene Lernaufwand", "Your own study effort"));
        if (creditPoints != null && creditPoints > 0) {
            Integer lern = e.eigenerLernaufwandStunden();
            if (lern != null && lern >= 0 && lern <= MAX_STUNDEN && lern > (long) creditPoints * UNGEWOEHNLICH_LERNAUFWAND_JE_CP) {
                liste.add(new Befund(Feld.EIGENER_LERNAUFWAND, Schwere.UNGEWOEHNLICH, lernaufwandHoch(creditPoints)));
            }
            Integer praesenz = e.praesenzStunden();
            if (praesenz != null && praesenz >= 0 && praesenz <= MAX_STUNDEN
                    && praesenz > (long) creditPoints * UNGEWOEHNLICH_PRAESENZ_JE_CP) {
                liste.add(new Befund(Feld.PRAESENZ, Schwere.UNGEWOEHNLICH, PRAESENZ_HOCH));
            }
        }
        liste.sort(Comparator.comparing(Befund::schwere));
        return liste;
    }

    private static void stunden(List<Befund> liste, Feld feld, Integer wert, String name) {
        if (wert != null && (wert < 0 || wert > MAX_STUNDEN)) {
            liste.add(new Befund(feld, Schwere.UNMOEGLICH, stundenBereich(name)));
        }
    }

    /** Der Grund des ersten unmöglichen Werts, sonst null (das Formular sperrt "Speichern" mit diesem Text). */
    public static String ersterFehler(ModulInfo e, Integer creditPoints) {
        return pruefe(e, creditPoints).stream().filter(b -> b.schwere() == Schwere.UNMOEGLICH).map(Befund::text).findFirst()
                .orElse(null);
    }

    /** Der Service lehnt unmögliche Werte ab (Meldung wie im Formular). */
    public static void pruefeOderWirf(ModulInfo e, Integer creditPoints) {
        String fehler = ersterFehler(e, creditPoints);
        if (fehler != null) {
            throw new IllegalArgumentException(fehler);
        }
    }
}
