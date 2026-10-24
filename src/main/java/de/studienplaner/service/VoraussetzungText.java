package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Alle Texte der verbindlichen Voraussetzungen (Formular, Fehler, Anzeige im Modul-Panel) an einer Stelle. Ein Modul hat einen Satz
 * von Zeilen: Die Zeilen gelten zusammen ("und"), die Module einer Zeile sind Alternativen ("oder").
 */
public final class VoraussetzungText {

    public static final String ABSCHNITT = "Verbindliche Voraussetzungen";
    public static final String ERKLAERUNG = "Diese Module musst du vorher bestehen.";
    public static final String KEINE = "Keine Voraussetzungen.";
    public static final String MODUL_HINZUFUEGEN = "Modul hinzufügen";
    public static final String KEINE_MODULE = "keine weiteren Module";
    public static final String MODUL_ENTFERNEN = "Modul entfernen";
    public static final String UND = "und";
    public static final String ODER = "oder";    public static final String PANEL_ZEILE = "Setzt voraus:";
    public static final String TIPP_PANEL = "Diese Module musst du vorher bestehen.";

    public static final String SELBSTVERWEIS = "Ein Modul kann nicht sich selbst voraussetzen.";
    public static final String DOPPELT = "Ein Modul steht nur einmal in den Voraussetzungen.";
    public static final String FREMDES_PROFIL = "Voraussetzungen können nur Module dieses Profils sein.";
    public static final String KREIS = "Diese Module setzen sich gegenseitig voraus. Prüfe die Auswahl.";

    private VoraussetzungText() {
    }

    /** "Mindestens bestandene LP" (mit der Bezeichnung des Profils). */
    public static String mindestCp() {
        return "Mindestens bestandene " + Leistungseinheit.name();
    }

    public static String tippMindestCp() {
        return "Zum Beispiel 120: Du brauchst mindestens so viele erreichte " + Leistungseinheit.name() + ".";
    }

    public static String schwelleBereich() {
        return "Die Mindest-" + Leistungseinheit.name() + " müssen zwischen 1 und " + Voraussetzungen.MAX_CP + " liegen.";
    }

    /** Die Module einer Zeile als Alternativen: "A oder B". */
    public static String zeile(List<String> namen) {
        return String.join(" " + ODER + " ", namen);
    }

    /**
     * Der lesbare Ausdruck: Zeilen mit "und" verbunden, Alternativen einer Zeile mit "oder", bei mehreren Teilen in Klammern, am
     * Ende die Schwelle ("mind. 60 LP"). Beispiele: "A", "A und B", "A oder B", "A und (B oder C)", "A und mind. 60 LP". Ohne
     * Angaben null (die Zeile im Panel entfällt).
     */
    public static String anzeige(List<List<String>> zeilen, Integer mindestLp) {
        List<List<String>> belegt = zeilen.stream().filter(z -> !z.isEmpty()).toList();
        int teile = belegt.size() + (mindestLp != null ? 1 : 0);
        List<String> ausdruecke = new ArrayList<>();
        for (List<String> namen : belegt) {
            String text = zeile(namen);
            ausdruecke.add(namen.size() > 1 && teile > 1 ? "(" + text + ")" : text);
        }
        if (mindestLp != null) {
            ausdruecke.add("mind. " + mindestLp + " " + Leistungseinheit.name());
        }
        return ausdruecke.isEmpty() ? null : String.join(" " + UND + " ", ausdruecke);
    }

    /**
     * Der Grund einer Sperre im Planer: "Zuerst musst du A und (B oder C) bestehen." und bei einer unerfüllten Schwelle
     * "Dafür brauchst du mindestens 60 LP (bisher 40 LP)." Die Namen (Kürzel, sonst Name) kommen von {@code name}.
     */
    public static String sperrGrund(List<Voraussetzungen.Teil> fehlt, java.util.function.Function<Long, String> name) {
        String module = moduleAusdruck(fehlt, name);
        Voraussetzungen.Teil schwelle = fehlt.stream().filter(Voraussetzungen.Teil::istSchwelle).findFirst().orElse(null);
        StringBuilder text = new StringBuilder();
        if (module != null) {
            text.append("Zuerst musst du ").append(module).append(" bestehen.");
        }
        if (schwelle != null) {
            text.append(text.length() > 0 ? " Dafür brauchst du außerdem mindestens " : "Dafür brauchst du mindestens ")
                    .append(schwelle.mindestCp()).append(" ").append(Leistungseinheit.name()).append(" (bisher ")
                    .append(schwelle.erreichteCp()).append(" ").append(Leistungseinheit.name()).append(").");
        }
        return text.toString();
    }

    /**
     * Der kurze Tooltip an einem gesperrten Modul in der Auswahl: "Voraussetzung nicht erfüllt: A und B." (nur die tatsächlich
     * fehlenden), bei einer Schwelle zusätzlich "Dir fehlen noch 20 LP."
     */
    public static String tooltip(List<Voraussetzungen.Teil> fehlt, java.util.function.Function<Long, String> name) {
        StringBuilder text = new StringBuilder();
        String module = moduleAusdruck(fehlt, name);
        if (module != null) {
            text.append("Voraussetzung nicht erfüllt: ").append(module).append(".");
        }
        fehlt.stream().filter(Voraussetzungen.Teil::istSchwelle).findFirst().ifPresent(schwelle -> {
            if (text.length() > 0) {
                text.append(" ");
            }
            text.append("Dir fehlen noch ").append(schwelle.mindestCp() - schwelle.erreichteCp()).append(" ")
                    .append(Leistungseinheit.name()).append(".");
        });
        return text.toString();
    }

    /** Der Hinweis am Modul, wenn es trotz fehlender Voraussetzung schon eingeplant ist: "Voraussetzung fehlt: A und (B oder C)." */
    public static String warnung(List<Voraussetzungen.Teil> fehlt, java.util.function.Function<Long, String> name) {
        List<String> teile = new ArrayList<>();
        String module = moduleAusdruck(fehlt, name);
        if (module != null) {
            teile.add(module);
        }
        fehlt.stream().filter(Voraussetzungen.Teil::istSchwelle).findFirst().ifPresent(schwelle -> teile.add(
                "mind. " + schwelle.mindestCp() + " " + Leistungseinheit.name() + " (bisher " + schwelle.erreichteCp() + " "
                        + Leistungseinheit.name() + ")"));
        return "Voraussetzung fehlt: " + String.join(" " + UND + " ", teile) + ". Plane das Modul erst nach dem Bestehen.";
    }

    /** Die unerfüllten Zeilen als Ausdruck ("A und (B oder C)"); null, wenn keine Zeile fehlt. */
    private static String moduleAusdruck(List<Voraussetzungen.Teil> fehlt, java.util.function.Function<Long, String> name) {
        List<List<String>> zeilen = fehlt.stream().filter(t -> !t.istSchwelle())
                .map(t -> t.zielIds().stream().map(name).toList()).toList();
        return anzeige(zeilen, null);
    }

    /** Rückfrage-Zusatz beim Löschen eines Moduls, das Voraussetzung anderer Module ist; ohne solche Module null. */
    public static String loeschenHinweis(List<String> abhaengige) {
        if (abhaengige.isEmpty()) {
            return null;
        }
        return "Dieses Modul ist Voraussetzung für " + String.join(", ", abhaengige) + ". Die Voraussetzung wird entfernt.";
    }
}
