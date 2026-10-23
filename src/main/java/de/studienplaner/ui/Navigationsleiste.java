package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.HoverIntent;
import de.studienplaner.service.NavigationText;
import de.studienplaner.service.NavigationsGruppe;
import de.studienplaner.service.NavigationsModell;
import de.studienplaner.service.NavigationsModell.Eintragszustand;
import de.studienplaner.service.NavigationsTastatur;
import de.studienplaner.service.NavigationsTastatur.Element;
import de.studienplaner.service.NavigationsTastatur.EscFolge;
import de.studienplaner.service.NavigationsTastatur.Ergebnis;
import de.studienplaner.service.NavigationsTastatur.LeistenFokus;
import de.studienplaner.service.NavigationsTastatur.Ort;
import de.studienplaner.service.NavigationsTastatur.Taste;
import de.studienplaner.service.NavigationsTastatur.Zustand;
import de.studienplaner.service.Navigationsziel;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Leiste oben im Fenster, sobald ein Profil geöffnet ist: links "Menü" und die Gruppen der Schnellnavigation (Studium, Planung,
 * Arbeit), rechts der Profilname als Dropdown mit "Profil bearbeiten", "Allgemeine Optionen" und "Profil wechseln". Auf dem Menü
 * selbst bleibt nur das Profilmenü. Die Liste einer Gruppe öffnet beim Darüberfahren (Zeiten in {@link HoverIntent}) oder per Klick
 * als Overlay (eine Ebene im StackPane des Fensters, kein eigenes Fenster, kein Layoutsprung) mit kurzer Animation (Einblenden
 * mit leichtem Gleiten, 140 ms; Schließen 100 ms, ohne Klicks zu blockieren). Die Tastaturregeln stehen in
 * {@link NavigationsTastatur}. Ein Klick auf einen Eintrag ruft {@code geheZu}, den einzigen Wechselweg der App
 * ({@link NavigationsSteuerung}). Die Liste schließt bei Klick daneben, mit Esc und bei jedem Seitenwechsel. Alle Texte stehen in
 * {@link NavigationText}, alle Maße und Farben in studienplaner.css (nav-*).
 */
public class Navigationsleiste extends HBox {

    private static final double OEFFNEN_GLEITEN_PX = -6;

    private final Consumer<Navigationsziel> geheZu;
    private final Button zumMenue = new Button(NavigationText.MENUE);
    private final Map<NavigationsGruppe, Button> gruppenKnoepfe = new EnumMap<>(NavigationsGruppe.class);
    private final MenuButton profilName = new MenuButton();
    // Die Ebene für die Liste: nur ihre Kinder fangen Klicks ab, sonst geht alles durch.
    private final Pane overlay = new Pane();
    private final VBox liste = new VBox();
    // Hover-Zeiten (rein) und EIN Zeitgeber, der immer nur auf die nächste Entscheidung wartet (kein hängender Timer).
    private final HoverIntent hover = new HoverIntent();
    private final PauseTransition zeitgeber = new PauseTransition();
    private Animation animation;

    private Navigationsziel aktuell;
    private NavigationsGruppe offen;
    private Scene filterSzene;
    // Gibt den Fokus an den Seiteninhalt zurück (zweites Esc); das Fenster legt fest, wie.
    private Runnable fokusZumInhalt = () -> { };

    /**
     * @param geheZu           der zentrale Wechselweg (alle Klicks auf "Menü" und auf Einträge der Listen)
     * @param profilBearbeiten Eintrag "Profil bearbeiten" (nach dem Speichern landet man im Menü)
     * @param optionen         Eintrag "Allgemeine Optionen" (Seite mit den Optionen dieses Profils)
     * @param profilWechseln   Eintrag "Profil wechseln" (Profilauswahl, danach das Menü des gewählten Profils)
     */
    public Navigationsleiste(Consumer<Navigationsziel> geheZu, Runnable profilBearbeiten, Runnable optionen,
                             Runnable profilWechseln) {
        this.geheZu = geheZu;
        zumMenue.getStyleClass().add("nav-knopf");
        zumMenue.setTooltip(new Tooltip(NavigationText.MENUE_TOOLTIP));
        zumMenue.setOnAction(event -> {
            schliessen();
            geheZu.accept(Navigationsziel.MENUE);
        });

        HBox gruppen = new HBox(2);
        gruppen.setAlignment(Pos.CENTER_LEFT);
        for (NavigationsGruppe gruppe : NavigationsModell.gruppen()) {
            Button knopf = new Button(gruppe.getTitel());
            knopf.getStyleClass().add("nav-knopf");
            knopf.setOnAction(event -> umschalten(gruppe));
            knopf.setOnMouseEntered(event -> {
                hover.betritt(gruppe, jetzt());
                synchronisieren();
                planen();
            });
            knopf.setOnMouseExited(event -> {
                hover.verlaesst(jetzt());
                planen();
            });
            gruppenKnoepfe.put(gruppe, knopf);
            gruppen.getChildren().add(knopf);
        }

        // Der Name selbst ist das Dropdown; Optik über die CSS-Klasse nav-knopf.
        profilName.getStyleClass().add("nav-knopf");
        MenuItem bearbeiten = new MenuItem("Profil bearbeiten");
        bearbeiten.setOnAction(event -> profilBearbeiten.run());
        MenuItem optionenEintrag = new MenuItem("Allgemeine Optionen");
        optionenEintrag.setOnAction(event -> optionen.run());
        MenuItem wechseln = new MenuItem("Profil wechseln");
        wechseln.setOnAction(event -> profilWechseln.run());
        profilName.getItems().addAll(bearbeiten, optionenEintrag, wechseln);

        // Ein leeres Element, das allen freien Platz einnimmt: Es schiebt den Profilnamen nach rechts.
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);

        getStyleClass().addAll("nav-leiste", Leerklick.INHALTSFELD);
        setAlignment(Pos.CENTER_LEFT);
        setFillHeight(false); // sonst werden die Knöpfe auf die ganze Leistenhöhe gezogen und Rand und Fokusring oben abgeschnitten
        getChildren().addAll(zumMenue, gruppen, abstand, profilName);

        liste.getStyleClass().addAll("nav-liste", Leerklick.INHALTSFELD);
        liste.setVisible(false);
        // Gruppenknopf und Liste sind für das Verlassen EIN Bereich (HoverIntent).
        liste.setOnMouseEntered(event -> {
            hover.betrittListe(jetzt());
            planen();
        });
        liste.setOnMouseExited(event -> {
            hover.verlaesst(jetzt());
            planen();
        });
        zeitgeber.setOnFinished(event -> {
            hover.tick(jetzt());
            synchronisieren();
            planen();
        });
        overlay.setPickOnBounds(false);
        overlay.getChildren().add(liste);
        sceneProperty().addListener((eigenschaft, alt, neu) -> filterInstallieren(neu));
    }

    private static long jetzt() {
        return System.nanoTime() / 1_000_000;
    }

    /** Legt fest, wie der Fokus nach dem Verlassen der Leiste (Esc) an den Seiteninhalt geht. */
    public void fokusZumInhalt(Runnable aktion) {
        this.fokusZumInhalt = aktion;
    }

    /** Die Ebene für die Liste; das Fenster legt sie über den Inhalt (im StackPane, unter dem Statusband). */
    public Pane overlay() {
        return overlay;
    }

    /**
     * Passt die Leiste an die aktuelle Seite an: Profilname, aktive Gruppe, Liste sofort zu. Auf dem Menü selbst sind "Menü" und
     * die Gruppen ausgeblendet (nicht ausgegraut), das Profilmenü bleibt.
     */
    public void anzeigen(Studiengang profil, Navigationsziel ziel) {
        aktuell = ziel;
        hover.schliessen();
        zeitgeber.stop();
        sofortSchliessen();
        profilName.setText(profil.getProfilName());
        boolean gruppenZeigen = NavigationsModell.zeigtGruppen(ziel);
        Formularbausteine.sichtbar(zumMenue, gruppenZeigen);
        NavigationsGruppe aktive = NavigationsModell.aktiveGruppe(ziel);
        gruppenKnoepfe.forEach((gruppe, knopf) -> {
            Formularbausteine.sichtbar(knopf, gruppenZeigen);
            knopf.getStyleClass().remove("nav-gruppe-aktiv");
            if (gruppe == aktive) {
                knopf.getStyleClass().add("nav-gruppe-aktiv");
            }
        });
    }

    /** Ist gerade eine Liste offen? (für die Tests) */
    boolean listeOffen() {
        return offen != null;
    }

    /** Die offene Gruppe; null, wenn keine Liste offen ist. */
    NavigationsGruppe offeneGruppe() {
        return offen;
    }

    /** Öffnet die Liste der Gruppe oder schließt sie, wenn sie schon offen ist (Klick auf den Gruppenknopf). */
    void umschalten(NavigationsGruppe gruppe) {
        hover.klick(gruppe);
        synchronisieren();
        planen();
    }

    /** Schließt die Liste (Klick daneben, Esc, Wechsel) mit der kurzen Ausblend-Animation. */
    void schliessen() {
        hover.schliessen();
        synchronisieren();
        planen();
    }

    /** Ein Klick auf einen Eintrag der offenen Liste (auch für die Tests): schließt und wechselt, wenn es nötig ist. */
    void eintragWaehlen(Navigationsziel ziel) {
        schliessen();
        if (NavigationsModell.wechselt(aktuell, ziel)) {
            geheZu.accept(ziel);
        }
    }

    /** Die Einträge der offenen Liste (für die Tests). */
    List<Node> eintraege() {
        return List.copyOf(liste.getChildren());
    }

    /** Verarbeitet eine Taste wie die Tastatur der Leiste (für die Tests); false = nicht verbraucht. */
    boolean tasteDruecken(Taste taste, Zustand zustand) {
        Ergebnis ergebnis = NavigationsTastatur.taste(taste, zustand, aktuell);
        anwenden(taste, ergebnis);
        return ergebnis.verarbeitet();
    }

    // ---------- Öffnen und Schließen ----------

    /** Gleicht die sichtbare Liste an den Stand des HoverIntent an. */
    private void synchronisieren() {
        NavigationsGruppe soll = hover.offen();
        if (soll == offen) {
            return;
        }
        if (soll == null) {
            schliesseAnimiert();
        } else {
            oeffnen(soll);
        }
    }

    private void oeffnen(NavigationsGruppe gruppe) {
        boolean sichtbarVorher = offen != null;
        if (animation != null) {
            animation.stop();
            animation = null;
        }
        if (offen != null) {
            gruppenKnoepfe.get(offen).getStyleClass().remove("nav-gruppe-offen");
        }
        offen = gruppe;
        Button knopf = gruppenKnoepfe.get(gruppe);
        knopf.getStyleClass().add("nav-gruppe-offen");
        liste.getChildren().clear();
        for (Navigationsziel ziel : gruppe.eintraege()) {
            liste.getChildren().add(eintrag(ziel));
        }
        liste.setMouseTransparent(false);
        liste.setVisible(true);
        positionieren(knopf);
        liste.setOpacity(1);
        liste.setTranslateY(0);
        if (!sichtbarVorher) {
            // Einblenden mit leichtem Gleiten nach unten (kein Layoutsprung: nur Transparenz und Verschiebung).
            liste.setOpacity(0);
            liste.setTranslateY(OEFFNEN_GLEITEN_PX);
            FadeTransition ein = new FadeTransition(Duration.millis(140), liste);
            ein.setToValue(1);
            TranslateTransition gleiten = new TranslateTransition(Duration.millis(140), liste);
            gleiten.setToY(0);
            animation = new ParallelTransition(ein, gleiten);
            animation.play();
        }
    }

    private void schliesseAnimiert() {
        if (offen == null) {
            return;
        }
        gruppenKnoepfe.get(offen).getStyleClass().remove("nav-gruppe-offen");
        offen = null;
        if (animation != null) {
            animation.stop();
        }
        // Während des Ausblendens fängt die Liste keine Klicks ab.
        liste.setMouseTransparent(true);
        FadeTransition aus = new FadeTransition(Duration.millis(100), liste);
        aus.setToValue(0);
        aus.setOnFinished(event -> {
            if (offen == null) {
                sofortSchliessen();
            }
        });
        animation = aus;
        aus.play();
    }

    private void sofortSchliessen() {
        if (animation != null) {
            animation.stop();
            animation = null;
        }
        if (offen != null) {
            gruppenKnoepfe.get(offen).getStyleClass().remove("nav-gruppe-offen");
        }
        offen = null;
        gruppenKnoepfe.values().forEach(knopf -> knopf.getStyleClass().remove("nav-gruppe-offen"));
        liste.setVisible(false);
        liste.setMouseTransparent(false);
        liste.setOpacity(1);
        liste.setTranslateY(0);
        liste.getChildren().clear();
    }

    /** Stellt den einen Zeitgeber auf die nächste Entscheidung des HoverIntent (oder stoppt ihn). */
    private void planen() {
        zeitgeber.stop();
        Long wartezeit = hover.wartezeit(jetzt());
        if (wartezeit != null) {
            zeitgeber.setDuration(Duration.millis(Math.max(1, wartezeit)));
            zeitgeber.playFromStart();
        }
    }

    private Node eintrag(Navigationsziel ziel) {
        Eintragszustand zustand = NavigationsModell.zustand(ziel, aktuell);
        // Die aktuelle Seite trägt einen kleinen blauen Balken am linken Rand (die anderen einen unsichtbaren Platzhalter).
        Region marke = new Region();
        marke.getStyleClass().add(zustand == Eintragszustand.AKTUELL ? "nav-marke" : "nav-marke-leer");
        Label name = new Label(ziel.getTitel());
        name.getStyleClass().add("nav-eintrag-text");
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox zeile = new HBox(10, marke, name, abstand);
        zeile.setAlignment(Pos.CENTER_LEFT);
        if (zustand == Eintragszustand.GESPERRT) {
            Label bald = new Label(NavigationText.BALD_KURZ);
            bald.getStyleClass().add("nav-bald");
            zeile.getChildren().add(bald);
        }
        Button eintrag = new Button();
        eintrag.setGraphic(zeile);
        eintrag.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        eintrag.setAccessibleText(ziel.getTitel());
        // Die Zeile füllt den Knopf, damit "Bald" rechts steht (eigener Knoten, keine Eigenschaft von JavaFX).
        zeile.prefWidthProperty().bind(eintrag.widthProperty().subtract(16));
        eintrag.getStyleClass().add("nav-eintrag");
        eintrag.setMaxWidth(Double.MAX_VALUE);
        eintrag.setAlignment(Pos.CENTER_LEFT);
        switch (zustand) {
            case AKTUELL -> eintrag.getStyleClass().add("nav-eintrag-aktuell");
            case GESPERRT -> {
                eintrag.getStyleClass().add("nav-eintrag-gesperrt");
                eintrag.setFocusTraversable(false);
            }
            default -> { }
        }
        String tooltip = NavigationText.tooltip(ziel, aktuell);
        if (tooltip != null) {
            eintrag.setTooltip(new Tooltip(tooltip));
        }
        eintrag.setOnAction(event -> eintragWaehlen(ziel));
        return eintrag;
    }

    /** Legt die Liste unter den Gruppenknopf, nie über den rechten Fensterrand hinaus. */
    private void positionieren(Button knopf) {
        Bounds rand = knopf.localToScene(knopf.getBoundsInLocal());
        liste.applyCss();
        double breite = liste.prefWidth(-1);
        double szenenBreite = getScene() == null ? Double.MAX_VALUE : getScene().getWidth();
        double x = Math.max(0, Math.min(rand.getMinX(), szenenBreite - breite - 8));
        javafx.geometry.Point2D punkt = overlay.sceneToLocal(x, rand.getMaxY());
        liste.setLayoutX(punkt.getX());
        liste.setLayoutY(punkt.getY());
    }

    // ---------- Klick daneben und Tastatur ----------

    /** Klick daneben und Tasten schließen bzw. bedienen die Liste; die Filter hängen einmal an der Szene. */
    private void filterInstallieren(Scene szene) {
        if (szene == null || szene == filterSzene) {
            return;
        }
        filterSzene = szene;
        szene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (offen != null && event.getTarget() instanceof Node ziel && !liegtIn(ziel, liste) && !istGruppenknopf(ziel)) {
                schliessen();
            }
        });
        szene.addEventFilter(KeyEvent.KEY_PRESSED, event -> tasteInLeiste(event, szene.getFocusOwner()));
    }

    /** Tasten, solange der Fokus in der Leiste oder ihrer Liste steht; außerhalb gehört nur Esc bei offener Liste hierher. */
    private void tasteInLeiste(KeyEvent event, Node fokus) {
        boolean inLeiste = fokus != null && (liegtIn(fokus, this) || liegtIn(fokus, liste));
        KeyCode code = event.getCode();
        if (!inLeiste) {
            if (offen != null && code == KeyCode.ESCAPE) {
                schliessen();
                event.consume();
            }
            return; // Pfeile im Kalender oder in einer Tabelle gehören nicht zur Leiste
        }
        if (code == KeyCode.TAB) {
            tabulator(fokus, event.isShiftDown());
            event.consume();
            return;
        }
        if (code == KeyCode.ESCAPE && offen == null) {
            if (escInLeiste()) {
                event.consume();
            }
            return;
        }
        if (code == KeyCode.DOWN && liegtIn(fokus, profilName)) {
            profilName.show(); // das Profilmenü öffnet auch mit Pfeil nach unten (Enter und Leertaste kann der Knopf selbst)
            event.consume();
            return;
        }
        Taste taste = abbilden(code);
        Zustand zustand = taste == null ? null : zustandAusFokus(fokus, taste);
        if (zustand == null) {
            return;
        }
        Ergebnis ergebnis = NavigationsTastatur.taste(taste, zustand, aktuell);
        if (ergebnis.verarbeitet()) {
            event.consume();
        }
        anwenden(taste, ergebnis);
    }

    /** Tab (oder Shift+Tab) im Kreis durch die Leiste; eine offene Liste schließt dabei. */
    private void tabulator(Node fokus, boolean rueckwaerts) {
        LeistenFokus neu = NavigationsTastatur.tab(leistenFokus(fokus), rueckwaerts, NavigationsModell.zeigtGruppen(aktuell));
        schliessen();
        fokusSetzen(neu);
    }

    /**
     * Esc bei geschlossener Liste: Ein offenes Profilmenü schließt das Menü selbst (eigenes Fenster); sonst verlässt Esc die
     * Leiste und gibt den Fokus an den Seiteninhalt. true = verbraucht.
     */
    boolean escInLeiste() {
        if (NavigationsTastatur.esc(offen != null, profilName.isShowing()) == EscFolge.LEISTE_VERLASSEN) {
            fokusZumInhalt.run();
            return true;
        }
        return false;
    }

    private LeistenFokus leistenFokus(Node fokus) {
        if (fokus == null) {
            return null;
        }
        if (liegtIn(fokus, zumMenue)) {
            return new LeistenFokus(Element.MENUE, 0);
        }
        if (liegtIn(fokus, profilName)) {
            return new LeistenFokus(Element.PROFIL, 0);
        }
        List<NavigationsGruppe> gruppen = NavigationsModell.gruppen();
        if (offen != null && liegtIn(fokus, liste)) {
            return new LeistenFokus(Element.GRUPPE, gruppen.indexOf(offen));
        }
        for (NavigationsGruppe gruppe : gruppen) {
            if (liegtIn(fokus, gruppenKnoepfe.get(gruppe))) {
                return new LeistenFokus(Element.GRUPPE, gruppen.indexOf(gruppe));
            }
        }
        return null;
    }

    private void fokusSetzen(LeistenFokus ziel) {
        Node knoten = switch (ziel.element()) {
            case MENUE -> zumMenue;
            case PROFIL -> profilName;
            case GRUPPE -> gruppenKnoepfe.get(NavigationsModell.gruppen().get(ziel.gruppe()));
        };
        knoten.requestFocus();
    }

    // ---------- Hilfen für den Aufbau-Test ----------

    /** Setzt den Fokus auf ein Element der Leiste. */
    void fokusFuerTest(LeistenFokus ziel) {
        fokusSetzen(ziel);
    }

    /** Wo der Fokus gerade in der Leiste steht; null außerhalb. */
    LeistenFokus fokusFuerTest() {
        return getScene() == null ? null : leistenFokus(getScene().getFocusOwner());
    }

    /** Tab bzw. Shift+Tab wie die Tastatur. */
    void tabFuerTest(boolean rueckwaerts) {
        tabulator(getScene().getFocusOwner(), rueckwaerts);
    }

    private static Taste abbilden(KeyCode code) {
        return switch (code) {
            case LEFT -> Taste.LINKS;
            case RIGHT -> Taste.RECHTS;
            case DOWN -> Taste.RUNTER;
            case UP -> Taste.HOCH;
            case ENTER -> Taste.ENTER;
            case SPACE -> Taste.LEERTASTE;
            case ESCAPE -> Taste.ESC;
            default -> null;
        };
    }

    /** Wo der Fokus in der Leiste steht; null, wenn er außerhalb liegt (Esc zählt bei offener Liste immer). */
    private Zustand zustandAusFokus(Node fokus, Taste taste) {
        List<NavigationsGruppe> gruppen = NavigationsModell.gruppen();
        if (fokus != null && offen != null && liegtIn(fokus, liste)) {
            for (int i = 0; i < liste.getChildren().size(); i++) {
                if (liegtIn(fokus, liste.getChildren().get(i))) {
                    return new Zustand(Ort.LISTE, gruppen.indexOf(offen), i, true);
                }
            }
        }
        for (NavigationsGruppe gruppe : gruppen) {
            if (fokus != null && liegtIn(fokus, gruppenKnoepfe.get(gruppe))) {
                return new Zustand(Ort.LEISTE, gruppen.indexOf(gruppe), 0, offen != null);
            }
        }
        if (offen != null && taste == Taste.ESC) {
            return new Zustand(Ort.LEISTE, gruppen.indexOf(offen), 0, true);
        }
        return null;
    }

    /** Setzt das Ergebnis der Tastaturregeln um: Liste öffnen, schließen, Fokus setzen, Eintrag wählen. */
    private void anwenden(Taste taste, Ergebnis ergebnis) {
        Zustand neu = ergebnis.zustand();
        List<NavigationsGruppe> gruppen = NavigationsModell.gruppen();
        if (ergebnis.waehlen() != null) {
            Button zurueck = gruppenKnoepfe.get(gruppen.get(neu.gruppe()));
            eintragWaehlen(ergebnis.waehlen());
            zurueck.requestFocus(); // wählt man die aktuelle Seite, bleibt der Fokus in der Leiste
            return;
        }
        if (!ergebnis.verarbeitet()) {
            return;
        }
        NavigationsGruppe gruppe = gruppen.get(neu.gruppe());
        if (!neu.offen()) {
            schliessen();
            gruppenKnoepfe.get(gruppe).requestFocus(); // Esc: der Fokus geht an die Gruppe zurück
            return;
        }
        hover.oeffnen(gruppe);
        synchronisieren();
        planen();
        if (neu.ort() == Ort.LISTE) {
            liste.getChildren().get(neu.eintrag()).requestFocus();
        } else {
            gruppenKnoepfe.get(gruppe).requestFocus();
        }
    }

    private boolean istGruppenknopf(Node ziel) {
        return gruppenKnoepfe.values().stream().anyMatch(knopf -> liegtIn(ziel, knopf));
    }

    private static boolean liegtIn(Node knoten, Node behaelter) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (n == behaelter) {
                return true;
            }
        }
        return false;
    }
}
