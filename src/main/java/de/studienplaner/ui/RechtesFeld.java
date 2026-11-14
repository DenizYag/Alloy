package de.studienplaner.ui;

import de.studienplaner.service.KlausurService;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;

import java.util.function.Supplier;

/**
 * Das feste rechte Feld (320 px) neben einer Tabelle, gemeinsam benutzt von der Klausurübersicht und der Versuchsseite
 * des Moduls. Es hat austauschbare Zustände:
 * <ol>
 *   <li>"nichts ausgewählt": was die Seite liefert (Klausurübersicht: aktuelle Klausuren, Versuchsseite:
 *       Zusammenfassung des Moduls),</li>
 *   <li>Statistik zu einem Versuch (KlausurStatistikFeld, dieselbe Statistik auf beiden Seiten),</li>
 *   <li>Formular (VersuchFormular im Seitenpanel-Layout) zum Bearbeiten oder Eintragen,</li>
 *   <li>beliebiger Inhalt (z. B. das kleine Formular "Früheren Fehlversuch eintragen").</li>
 * </ol>
 * Das Feld merkt sich das offene Formular und fragt bei ungespeicherten Änderungen "Änderungen speichern?".
 * Es trägt die CSS-Klasse "inhaltsfeld": ein Klick hinein löscht nie die Auswahl der Tabellen.
 */
class RechtesFeld extends ScrollPane {

    static final double BREITE = 320;

    private final KlausurService klausurService;
    private final KlausurStatistikFeld statistik;
    private Supplier<Node> nichts = () -> null;
    private VersuchFormular formular;
    private Long formularVersuchId;

    void lernbilanzSetzen(java.util.function.Function<Long, de.studienplaner.service.LernbilanzPanel> quelle, Runnable lernplanOeffnen,
                          java.util.function.Consumer<de.studienplaner.service.LernplanService.BestandenImPlan> ausPlanNehmen) {
        statistik.lernbilanzSetzen(quelle, lernplanOeffnen, ausPlanNehmen);
    }

    void importOeffnerSetzen(Runnable oeffnen) {
        statistik.importOeffnerSetzen(oeffnen);
    }

    /** @param notenspiegelOeffnen Link "Notenspiegel eintragen" im Statistik-Zustand */
    RechtesFeld(KlausurService klausurService, Runnable notenspiegelOeffnen) {
        this.klausurService = klausurService;
        this.statistik = new KlausurStatistikFeld(notenspiegelOeffnen);
        getStyleClass().add(Leerklick.INHALTSFELD);
        setFitToWidth(true);
        setFitToHeight(true); // damit eine Fußzeile (PanelFuss) unten steht
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setMinWidth(BREITE);
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);
    }

    // Fußzeile mit dem Knopf unten (PanelFuss), nur in den Zuständen "nichts ausgewählt" und Statistik; null = keine.
    private Node fuss;

    /** Legt die Fußzeile fest, die in den Zuständen "nichts ausgewählt" und Statistik fest unten steht. */
    void fussSetzen(Node fuss) {
        this.fuss = fuss;
    }

    /** Legt fest, was im Zustand "nichts ausgewählt" steht. */
    void nichtsAusgewaehltIst(Supplier<Node> inhalt) {
        this.nichts = inhalt;
    }

    /** Zustand "nichts ausgewählt". */
    void zeigeNichts() {
        formular = null;
        formularVersuchId = null;
        setContent(PanelFuss.einbauen(nichts.get(), fuss));
    }

    /** Zustand Statistik. */
    void zeigeStatistik(Long versuchId) {
        formular = null;
        formularVersuchId = null;
        try {
            statistik.zeigen(klausurService.klausurStatistik(versuchId), versuchId);
        } catch (IllegalArgumentException fehler) {
            statistik.leer();
        }
        setContent(PanelFuss.einbauen(statistik, fuss));
    }

    /** Zustand Formular; {@code versuchId} ist null beim Eintragen eines neuen Versuchs. */
    void zeigeFormular(VersuchFormular neu, Long versuchId) {
        formular = neu;
        formularVersuchId = versuchId;
        neu.setPadding(new javafx.geometry.Insets(10));
        setContent(neu);
    }

    /** Beliebiger Inhalt (kein VersuchFormular). */
    void zeigeInhalt(Node inhalt) {
        formular = null;
        formularVersuchId = null;
        setContent(inhalt);
    }

    /** Das offene Formular (null = keins). */
    VersuchFormular formular() {
        return formular;
    }

    boolean formularOffen() {
        return formular != null;
    }

    /** Id des Versuchs im offenen Formular; null beim Eintragen. */
    Long formularVersuchId() {
        return formularVersuchId;
    }

    /** Speichert das offene Formular wie "Aktualisieren"; true = gelungen. */
    boolean formularSpeichern() {
        return formular != null && formular.speichern();
    }

    /** Hat das offene Formular ungespeicherte Änderungen? */
    boolean hatAenderungen() {
        return formular != null && formular.hatAenderungen();
    }

    /** Fragt bei ungespeicherten Änderungen "Änderungen speichern?"; true = weitermachen (gespeichert oder nichts offen). */
    boolean aenderungenOk() {
        if (formular == null || !formular.hatAenderungen()) {
            return true;
        }
        return FormularAuswahl.speichernOderBleiben(formular::speichern);
    }

    /** Klappt den Notenspiegel im offenen Formular auf. */
    void notenspiegelAufklappen() {
        if (formular != null) {
            formular.notenspiegelAufklappen();
        }
    }
}
