package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Reine Logik: Welche Pflichtfelder eines Job-Profils fehlen noch? Pflicht sind Name, Arbeitgeber, Vergütung (Lohn oder
 * Gehalt) und der Betrag; alles andere (Beschäftigt seit, Beschäftigt bis, Kommentar, feste Zeiten, "je (Minuten)") ist
 * freiwillig. Das Formular sperrt "Speichern" mit dem Grund aus {@link #grund}.
 */
public final class JobProfilPflicht {

    private JobProfilPflicht() {
    }

    /**
     * Der Grund für den gesperrten Speichern-Knopf, z. B. "Gib zuerst Name, Arbeitgeber und Betrag ein."; null, wenn alle
     * Pflichtfelder gefüllt sind. Ohne gewählte Vergütung fehlt zuerst diese ("Wähle zuerst die Vergütung.").
     *
     * @param betrag Text des Betragsfelds (bei Gehalt das Monatsgehalt)
     */
    public static String grund(String name, String arbeitgeber, boolean verguetungGewaehlt, String betrag) {
        return grund(name, arbeitgeber, verguetungGewaehlt, betrag, false, null);
    }

    /**
     * Wie oben; bei "Stundenlohn × Soll-Stunden" ({@code sollPflicht}) gehören auch die vereinbarten Stunden pro Woche zu den
     * Pflichtfeldern.
     */
    public static String grund(String name, String arbeitgeber, boolean verguetungGewaehlt, String betrag,
                               boolean sollPflicht, String sollStunden) {
        if (!verguetungGewaehlt) {
            return "Wähle zuerst die Vergütung.";
        }
        List<String> fehlt = new ArrayList<>();
        if (leer(name)) {
            fehlt.add("Name");
        }
        if (leer(arbeitgeber)) {
            fehlt.add("Arbeitgeber");
        }
        if (leer(betrag)) {
            fehlt.add("Betrag");
        }
        if (sollPflicht && leer(sollStunden)) {
            fehlt.add("vereinbarte Stunden");
        }
        if (fehlt.isEmpty()) {
            return null;
        }
        String text = fehlt.size() == 1 ? fehlt.get(0)
                : String.join(", ", fehlt.subList(0, fehlt.size() - 1)) + " und " + fehlt.get(fehlt.size() - 1);
        return "Gib zuerst " + text + " ein.";
    }

    private static boolean leer(String text) {
        return text == null || text.isBlank();
    }
}
