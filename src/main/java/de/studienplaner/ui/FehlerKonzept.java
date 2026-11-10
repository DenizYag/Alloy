package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.control.DatePicker;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/**
 * Die drei Handgriffe des Fehlerkonzepts, die jedes Formular braucht (siehe {@link Sprechblase}): nach jeder Änderung Ränder, Knopf und
 * offene Blasen abgleichen ({@link #anwenden}); beim Klick Blasen zeigen, wenn etwas fehlt ({@link #zeigen}); einen Fehler, den erst der
 * Dienst meldet und der kein einzelnes Feld hat, als Blase am Knopf zeigen ({@link #amKnopf}). Einen roten Text im Formular gibt es nicht.
 * <p>
 * Beim Verlassen (Seitenwechsel, Fenster schließen) läuft das Speichern "still" ({@link #still(BooleanSupplier)}): Dann erscheinen weder
 * Blasen noch Fehlermeldungen; der Versuch merkt sich nur, dass das Formular ungültig war. Blasen gibt es nur nach dem Klick auf den Knopf.
 */
final class FehlerKonzept {

    /** Läuft gerade ein stiller Speicherversuch beim Verlassen? */
    private static boolean still;
    /** Hat der stille Versuch einen Fehler abgewiesen (ungültiges Formular), den sonst eine Blase gezeigt hätte? */
    private static boolean abgewiesen;
    /** Das Formular, das zuletzt seinen Zustand gemeldet hat (das, an dem der Nutzer gerade arbeitet), und ob ihm etwas fehlt; schwach. */
    private static java.lang.ref.WeakReference<Formularbausteine.GrundKnopf> zuletzt = new java.lang.ref.WeakReference<>(null);
    private static boolean zuletztUngueltig;

    private FehlerKonzept() {
    }

    /** Ergebnis eines stillen Speicherversuchs: {@code abgewiesen} = das Formular ist ungültig (nichts wurde gespeichert, nichts gezeigt). */
    record Versuch(boolean gelungen, boolean abgewiesen) {
    }

    /**
     * Führt das Speichern beim Verlassen aus, ohne dass Blasen oder rote Meldungen erscheinen. Ist das Formular ungültig, gibt das
     * Speichern {@code false} zurück und {@link Versuch#abgewiesen()} ist wahr; der Aufrufer entscheidet dann (zum Beispiel "verwerfen?").
     */
    static Versuch still(BooleanSupplier speichern) {
        boolean vorher = still;
        boolean vorherAbgewiesen = abgewiesen;
        still = true;
        abgewiesen = false;
        try {
            boolean gelungen = speichern.getAsBoolean();
            return new Versuch(gelungen, abgewiesen);
        } finally {
            still = vorher;
            abgewiesen = vorherAbgewiesen;
        }
    }

    /** Läuft gerade ein stiller Versuch (dann zeigt nichts eine Blase oder eine rote Meldung)? */
    static boolean still() {
        return still;
    }

    /** Im stillen Versuch: Der Fehler wird nicht gezeigt, sondern nur gemerkt. */
    static void abweisen() {
        abgewiesen = true;
    }

    /**
     * Fehlen dem Formular, an dem der Nutzer zuletzt gearbeitet hat (und das noch im Fenster zu sehen ist), Angaben (Knopf grau)? Damit
     * weiß die Rückfrage beim Verlassen, dass sich nichts speichern lässt, ohne es zu versuchen.
     */
    static boolean sichtbarUngueltig() {
        Formularbausteine.GrundKnopf knopf = zuletzt.get();
        return knopf != null && zuletztUngueltig && sichtbar(knopf);
    }

    private static boolean sichtbar(Node knoten) {
        if (knoten.getScene() == null) {
            return false;
        }
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
    }

    // ---------- Unberührt = neutral ----------

    /**
     * Der Zustand eines geöffneten Formulars: welche Felder der Nutzer schon berührt hat. Ein Feld mit Fehler hat den roten Rand erst, wenn
     * der Nutzer es berührt und leer gelassen oder geändert hat oder auf den Knopf geklickt hat; in einem gespeicherten Datensatz
     * ({@code bestehend}) sofort. Jedes Öffnen eines Formulars baut eine neue Knopfzeile ({@link Formularbausteine#formularKnoepfe}) und
     * damit eine neue Sitzung: Der Zustand beginnt neutral. Alle Mengen sind schwach (kein Festhalten geschlossener Formulare).
     */
    private static final class Sitzung {
        final boolean bestehend;
        boolean geklickt;
        final Set<Node> felder = schwach();
        final Set<Node> fehlerhaft = schwach();
        final Set<Node> beruehrt = schwach();
        final Set<Node> warInOrdnung = schwach();

        Sitzung(boolean bestehend) {
            this.bestehend = bestehend;
        }

        boolean rand(Node feld) {
            return fehlerhaft.contains(feld) && (bestehend || geklickt || beruehrt.contains(feld) || hatEingabe(feld));
        }

        void zeichnen() {
            felder.forEach(feld -> FehlerZelle.setzen(feld, rand(feld)));
        }
    }

    /** Steht etwas im Feld, das der Nutzer geschrieben hat (ein Text, der nicht passt, ist eine Eingabe: er bekommt sofort den Rand)? */
    private static boolean hatEingabe(Node feld) {
        if (feld instanceof javafx.scene.control.DatePicker datum) {
            return datum.getEditor().getText() != null && !datum.getEditor().getText().isBlank();
        }
        return feld instanceof javafx.scene.control.TextInputControl text && text.getText() != null && !text.getText().isBlank();
    }

    private static Set<Node> schwach() {
        return java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    }

    private static final Map<Node, Sitzung> FELDER = new WeakHashMap<>();
    private static final Map<Formularbausteine.GrundKnopf, Sitzung> KNOEPFE = new WeakHashMap<>();
    private static final Set<Node> BEOBACHTET = schwach();

    private static Sitzung sitzung(Collection<? extends Node> felder, Formularbausteine.GrundKnopf knopf) {
        if (knopf != null) {
            return KNOEPFE.computeIfAbsent(knopf, k -> new Sitzung(k.bestehend()));
        }
        // Ohne eigenen Knopf (Weiter im Import): Die Sitzung hängt am ersten Feld.
        Node erstes = felder.stream().filter(f -> f != null).findFirst().orElse(null);
        Sitzung vorhanden = erstes == null ? null : FELDER.get(erstes);
        return vorhanden != null ? vorhanden : new Sitzung(false);
    }

    /** Felder, in denen der Nutzer geklickt oder eine Taste gedrückt hat (ein Fokus, den das Formular selbst setzt, zählt nicht). */
    private static final Set<Node> BEDIENT = schwach();

    /** Verlässt der Nutzer ein Feld mit Fehler, das er bedient hat, hat er es berührt und leer gelassen: Jetzt bekommt es den Rand. */
    private static void beobachten(Node feld) {
        if (!BEOBACHTET.add(feld)) {
            return;
        }
        if (feld instanceof javafx.scene.control.ComboBoxBase<?> auswahl) {
            // Ein Dropdown aufklappen und ohne Auswahl wieder schließen ist keine Berührung: Es zählt nur eine Auswahl (Wertänderung, während
            // der Fokus im Feld steht) oder Tippen im Textfeld eines editierbaren Dropdowns oder Datumsfelds.
            auswahl.valueProperty().addListener((o, alt, neu) -> {
                if (auswahl.getScene() != null && enthaelt(auswahl, auswahl.getScene().getFocusOwner())) {
                    BEDIENT.add(auswahl);
                }
            });
            auswahl.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, event -> {
                if (imTextfeld(event.getTarget())) {
                    BEDIENT.add(feld);
                }
            });
            auswahl.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> {
                if (imTextfeld(event.getTarget())) {
                    BEDIENT.add(feld);
                }
            });
        } else {
            feld.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, event -> BEDIENT.add(feld));
            feld.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> BEDIENT.add(feld));
        }
        if (feld.getScene() != null) {
            szeneBeobachten(feld.getScene());
        }
        feld.sceneProperty().addListener((o, alt, neu) -> {
            if (neu != null) {
                szeneBeobachten(neu);
            }
        });
    }

    private static final Set<javafx.scene.Scene> SZENEN = java.util.Collections.newSetFromMap(new WeakHashMap<>());

    /** Je Fenster einmal: Wechselt der Fokus aus einem Feld hinaus, ist es (wenn bedient) berührt. */
    private static void szeneBeobachten(javafx.scene.Scene szene) {
        if (SZENEN.add(szene)) {
            szene.focusOwnerProperty().addListener((o, alt, neu) -> {
                for (Node n = alt; n != null; n = n.getParent()) {
                    if (BEOBACHTET.contains(n)) {
                        if (!enthaelt(n, neu) && BEDIENT.remove(n)) {
                            beruehren(n);
                        }
                        return;
                    }
                }
            });
        }
    }

    /** Ist das Ziel des Ereignisses ein Texteingabefeld (oder steckt darin), zum Beispiel der Editor eines Datumsfelds? */
    private static boolean imTextfeld(Object ziel) {
        for (Object n = ziel; n instanceof Node knoten; n = knoten.getParent()) {
            if (knoten instanceof javafx.scene.control.TextInputControl) {
                return true;
            }
        }
        return false;
    }

    /** Ist {@code knoten} das Feld selbst oder steckt es darin? */
    private static boolean enthaelt(Node feld, Node knoten) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (n == feld) {
                return true;
            }
        }
        return false;
    }

    /** Der Nutzer hat dieses Feld berührt (Fokus verlassen, Wert geändert): Hat es einen Fehler, bekommt es jetzt den Rand. */
    static void beruehren(Node feld) {
        Sitzung sitzung = FELDER.get(feld);
        if (sitzung != null && !still) {
            sitzung.beruehrt.add(feld);
            FehlerZelle.setzen(feld, sitzung.rand(feld));
        }
    }

    /** Der Klick auf den Knopf zeigt alle Fehler: Ab jetzt haben alle Felder mit Fehler den Rand. */
    static void klickMerken(List<Sprechblase.Ziel> fehler, Node knopf) {
        if (still) {
            return;
        }
        Set<Sitzung> sitzungen = new java.util.LinkedHashSet<>();
        for (Sprechblase.Ziel ziel : fehler) {
            Sitzung sitzung = ziel.feld() == null ? null : FELDER.get(ziel.feld());
            if (sitzung != null) {
                sitzungen.add(sitzung);
            } else if (ziel.feld() != null) {
                FehlerZelle.setzen(ziel.feld(), true);
            }
        }
        if (knopf instanceof Formularbausteine.GrundKnopf grund && KNOEPFE.get(grund) != null) {
            sitzungen.add(KNOEPFE.get(grund));
        }
        sitzungen.forEach(sitzung -> {
            sitzung.geklickt = true;
            sitzung.zeichnen();
        });
    }

    /**
     * Roter Rand an jedem Feld mit Fehler, das der Nutzer berührt hat (oder in einem gespeicherten Datensatz), Knopf grau oder Hauptaktion,
     * offene Blasen an korrigierten Feldern weg.
     *
     * @param felder alle Felder des Formulars, die einen Fehler haben können (die ohne Fehler verlieren den Rand)
     * @param knopf  der Speichern-, Weiter- oder Übernehmen-Knopf; null, wenn es keinen eigenen gibt
     */
    static void anwenden(Collection<? extends Node> felder, List<Sprechblase.Ziel> fehler, Formularbausteine.GrundKnopf knopf) {
        Sitzung sitzung = sitzung(felder, knopf);
        sitzung.fehlerhaft.clear();
        fehler.forEach(ziel -> {
            if (ziel.feld() != null) {
                sitzung.fehlerhaft.add(ziel.feld());
            }
        });
        for (Node feld : felder) {
            if (feld == null) {
                continue;
            }
            sitzung.felder.add(feld);
            FELDER.put(feld, sitzung);
            beobachten(feld);
            if (!sitzung.fehlerhaft.contains(feld)) {
                sitzung.warInOrdnung.add(feld);
            } else if (sitzung.warInOrdnung.contains(feld) && BEDIENT.contains(feld) && feld.getScene() != null
                    && enthaelt(feld, feld.getScene().getFocusOwner())) {
                sitzung.beruehrt.add(feld); // der Nutzer tippt im Feld und macht es ungültig (zum Beispiel leert er es)
            }
            FehlerZelle.setzen(feld, sitzung.rand(feld));
        }
        if (knopf != null) {
            knopf.setGrund(null); // bleibt klickbar: Der Klick zeigt die Blasen
            knopf.unvollstaendig(!fehler.isEmpty());
            zuletzt = new java.lang.ref.WeakReference<>(knopf);
            zuletztUngueltig = !fehler.isEmpty();
        }
        Sprechblase.abgleichen(fehler);
    }

    /** Der Klick auf den grauen Knopf: Blase an jedem Fehlerfeld, Fokus ins erste; true = es gab Fehler (der Aufrufer speichert dann nicht). */
    static boolean zeigen(List<Sprechblase.Ziel> fehler, Node knopf) {
        if (fehler.isEmpty()) {
            return false;
        }
        if (still) { // Verlassen: keine Blase, kein Fokussprung; das Speichern bricht ab und der Aufrufer fragt "verwerfen?"
            abweisen();
            return true;
        }
        klickMerken(fehler, knopf);
        Node probe = fehler.stream().map(Sprechblase.Ziel::feld).filter(feld -> feld != null).findFirst().orElse(knopf);
        if (!Sprechblase.moeglichAn(probe)) { // kein Fenster mit Blasenebene (zum Beispiel in einem Test): Der Fehler geht nie verloren
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.stream().map(Sprechblase.Ziel::text).collect(java.util.stream.Collectors.joining(" ")));
        } else {
            Sprechblase.zeigen(fehler, knopf);
        }
        AutoSpeichern.fehlerStumm(); // Der Grund steht schon an den Feldern: beim Zwischenspeichern keine zweite rote Meldung
        return true;
    }

    /** Ein Datumsfeld, dessen Text es als Datum nicht gibt (leer ist erlaubt): der Fehler mit seinem Feld, sonst null. */
    static Sprechblase.Ziel datumZiel(DatePicker feld) {
        if (!feld.isVisible()) {
            return null;
        }
        try {
            Datumsformat.datumLesen(feld.getEditor().getText());
            return null;
        } catch (IllegalArgumentException ungueltig) {
            return new Sprechblase.Ziel(feld, ungueltig.getMessage());
        }
    }

    /** Wie {@link #datumZiel}, für mehrere Felder (nur die sichtbaren mit ungültigem Text). */
    static List<Sprechblase.Ziel> datumZiele(List<DatePicker> felder) {
        return felder.stream().map(FehlerKonzept::datumZiel).filter(ziel -> ziel != null).toList();
    }

    /**
     * Der Dienst hat ein Datum abgelehnt, das es nicht gibt: Blase an jedem Datumsfeld mit rotem Rand ({@link FehlerZelle}), sonst am Knopf.
     */
    static void datumFehler(List<DatePicker> felder, String text, Node knopf) {
        if (still) {
            abweisen();
            return;
        }
        List<Sprechblase.Ziel> ziele = felder.stream().filter(FehlerZelle::hat).map(feld -> new Sprechblase.Ziel(feld, text)).toList();
        if (ziele.isEmpty() || !Sprechblase.moeglichAn(knopf)) {
            amKnopf(text, knopf);
        } else {
            Sprechblase.zeigen(ziele, knopf);
            AutoSpeichern.fehlerStumm();
        }
    }

    /** Ein Fehler, der zu einem Feld passt: Blase am Feld (ohne Feld oder ohne Blasenebene am Knopf). */
    static void amFeld(Node feld, String text, Node knopf) {
        if (still) {
            abweisen();
            return;
        }
        if (feld == null || !Sprechblase.moeglichAn(feld)) {
            amKnopf(text, knopf);
            return;
        }
        Sprechblase.zeigen(List.of(new Sprechblase.Ziel(feld, text)), knopf);
        AutoSpeichern.fehlerStumm();
    }

    /** Wie {@link #amKnopf(String, Node)}, aber erst nach dem nächsten Layout (der Knopf steht gerade erst wieder in der Szene). */
    static void amKnopfNachLayout(String text, Node knopf) {
        javafx.application.Platform.runLater(() -> amKnopf(text, knopf));
    }

    /** Wie {@link #amKnopf(String, Node)}, mit einem Link unter dem Satz (Klick: Blase zu, {@code aktion} läuft). */
    static void amKnopfMitLink(String text, String linkText, Runnable aktion, Node knopf) {
        if (still) {
            abweisen();
            return;
        }
        if (!Sprechblase.moeglichAn(knopf)) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, text);
            return;
        }
        Sprechblase.zeigen(List.of(new Sprechblase.Ziel(null, text, linkText, aktion)), knopf);
        AutoSpeichern.fehlerStumm();
    }

    /** Ein Fehler ohne einzelnes Feld (zum Beispiel die Ablehnung durch den Dienst): eine Blase am Knopf. */
    static void amKnopf(String text, Node knopf) {
        if (still) {
            abweisen();
            return;
        }
        if (!Sprechblase.moeglichAn(knopf)) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, text); // Das Formular ist nicht zu sehen: Der Fehler geht nie verloren
            return;
        }
        Sprechblase.zeigen(List.of(new Sprechblase.Ziel(null, text)), knopf);
        AutoSpeichern.fehlerStumm();
    }
}
