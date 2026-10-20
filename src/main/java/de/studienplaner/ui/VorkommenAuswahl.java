package de.studienplaner.ui;

import de.studienplaner.service.KalenderTermin;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Merkt sich das gewählte Vorkommen eines Eintrags (Eintrag-ID plus Beginn) und sorgt dafür, dass Hover und
 * Auswahl immer ALLE Darstellungen dieses Vorkommens treffen: beide Teile einer Aufgabe (START und ENDE), die
 * gestrichelte Linie, den Marker im Zeitraster, den Chip im Monat. Gleiche Auswahl für Monat, Woche und Tag.
 */
class VorkommenAuswahl {

    /** Eine Darstellung eines Vorkommens: wie sie "gewählt" bzw. "hervorgehoben" aussieht. */
    private record Ziel(Consumer<Boolean> gewaehlt, Consumer<Boolean> hervorgehoben) {
    }

    private final Map<String, List<Ziel>> ziele = new HashMap<>();
    // Alle Darstellungen mit Knoten (für die Kennzeichnung "bearbeitet"): Schlüssel des Vorkommens → Knoten.
    private final Map<Node, String> knotenSchluessel = new java.util.LinkedHashMap<>();
    // Schlüssel des bearbeiteten EINTRAGS ("<id>" oder "klausur-<versuchId>"); null = nichts bearbeitet.
    private String bearbeitet;
    private static final javafx.scene.effect.DropShadow BERNSTEIN_RAND = new javafx.scene.effect.DropShadow(
            javafx.scene.effect.BlurType.ONE_PASS_BOX, javafx.scene.paint.Color.web("#F9A825"), 2, 1.0, 0, 0);
    private String gewaehlt;
    // Wird bei jeder Auswahl gerufen (die Listen im Kalender markieren damit denselben Eintrag).
    private Consumer<String> beobachter;

    /** Setzt den Beobachter: Er bekommt den Schlüssel des gewählten Vorkommens (null = nichts gewählt). */
    void beobachten(Consumer<String> neuerBeobachter) {
        this.beobachter = neuerBeobachter;
    }

    /** Schlüssel eines Vorkommens: Eintrag-ID plus Beginn des Termins. */
    static String schluessel(KalenderTermin termin) {
        // Klausuren haben einen eigenen Schlüssel aus der Versuch-Id.
        return termin.istKlausur() ? "klausur-" + termin.klausur().versuchId()
                : termin.eintragId() + "|" + termin.start();
    }

    /** Vor jedem Neuaufbau einer Ansicht aufrufen: Die alten Darstellungen gibt es nicht mehr. */
    void leeren() {
        ziele.clear();
        knotenSchluessel.clear();
    }

    /**
     * Gehört das Vorkommen (Schlüssel "<id>|<Beginn>" oder "klausur-<versuchId>") zum bearbeiteten Eintrag
     * ("<id>" oder "klausur-<versuchId>")? Bei einer Serie sind alle Vorkommen desselben Eintrags gemeint.
     */
    static boolean gehoertZu(String vorkommen, String eintrag) {
        if (vorkommen == null || eintrag == null) {
            return false;
        }
        return vorkommen.equals(eintrag) || vorkommen.startsWith(eintrag + "|");
    }

    /**
     * Kennzeichnet alle Darstellungen des Eintrags als "bearbeitet" (2 px Rand in Bernstein #F9A825 außen, nichts
     * verschiebt sich); null hebt die Kennzeichnung auf. Neu aufgebaute Ansichten übernehmen sie beim Anmelden.
     */
    void bearbeitetSetzen(String eintragSchluessel) {
        bearbeitet = eintragSchluessel;
        knotenSchluessel.forEach(this::kennzeichnen);
    }

    private void kennzeichnen(Node knoten, String schluessel) {
        knoten.setEffect(gehoertZu(schluessel, bearbeitet) ? BERNSTEIN_RAND : null);
    }

    /** Meldet nur einen Knoten für die Kennzeichnung "bearbeitet" an (z. B. die Karte im Popup). */
    void markierbar(Node knoten, String schluessel) {
        knotenSchluessel.put(knoten, schluessel);
        kennzeichnen(knoten, schluessel);
    }

    /**
     * Meldet eine Darstellung an. Sie bekommt sofort den aktuellen Auswahlzustand, und Hover über sie
     * hebt alle Darstellungen desselben Vorkommens hervor (auch sie selbst).
     */
    void anmelden(Node knoten, String schluessel, Consumer<Boolean> gewaehltSetzen,
                  Consumer<Boolean> hervorgehobenSetzen) {
        ziele.computeIfAbsent(schluessel, k -> new ArrayList<>()).add(new Ziel(gewaehltSetzen, hervorgehobenSetzen));
        gewaehltSetzen.accept(schluessel.equals(gewaehlt));
        if (knoten != null) {
            markierbar(knoten, schluessel);
            knoten.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> hover(schluessel, true));
            knoten.addEventHandler(MouseEvent.MOUSE_EXITED, event -> hover(schluessel, false));
        }
    }

    /** Eine Darstellung ohne eigenen Hover (z. B. die gestrichelte Linie, die dem Hover der Teile folgt). */
    void anmelden(String schluessel, Consumer<Boolean> gewaehltSetzen, Consumer<Boolean> hervorgehobenSetzen) {
        anmelden(null, schluessel, gewaehltSetzen, hervorgehobenSetzen);
    }

    void hover(String schluessel, boolean an) {
        for (Ziel ziel : ziele.getOrDefault(schluessel, List.of())) {
            ziel.hervorgehoben().accept(an);
        }
    }

    /** Wählt ein Vorkommen (null hebt die Auswahl auf). */
    void waehlen(String schluessel) {
        String alt = gewaehlt;
        gewaehlt = schluessel;
        if (beobachter != null) {
            beobachter.accept(schluessel);
        }
        if (alt != null) {
            for (Ziel ziel : ziele.getOrDefault(alt, List.of())) {
                ziel.gewaehlt().accept(false);
            }
        }
        if (schluessel != null) {
            for (Ziel ziel : ziele.getOrDefault(schluessel, List.of())) {
                ziel.gewaehlt().accept(true);
            }
        }
    }

    /**
     * Klick auf eine Darstellung: einfacher Klick wählt das Vorkommen, Doppelklick führt die Aktion aus (die
     * Auswahl bleibt). Das Ereignis wird verbraucht, damit der Hintergrund es nicht als Klick ins Leere sieht.
     */
    void klick(Node knoten, String schluessel, Runnable doppelklick) {
        klick(knoten, schluessel, doppelklick, null);
    }

    /**
     * Wie oben; {@code einfach} läuft zusätzlich nach dem Wählen eines einfachen Klicks (z. B. in der Monatsansicht:
     * der Tag, auf dem geklickt wurde, wird mitgewählt).
     */
    void klick(Node knoten, String schluessel, Runnable doppelklick, Consumer<MouseEvent> einfach) {
        knoten.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                doppelklick.run();
            } else {
                waehlen(schluessel);
                if (einfach != null) {
                    einfach.accept(event);
                }
            }
            event.consume();
        });
    }

    /** Der Schlüssel des gewählten Vorkommens (null = keins). */
    String gewaehlt() {
        return gewaehlt;
    }

    /** Klick auf eine leere Fläche. */
    void aufheben() {
        waehlen(null);
    }
}
