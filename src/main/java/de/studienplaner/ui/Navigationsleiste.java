package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.NavigationText;
import de.studienplaner.service.NavigationsGruppe;
import de.studienplaner.service.NavigationsModell;
import de.studienplaner.service.NavigationsModell.Eintragszustand;
import de.studienplaner.service.Navigationsziel;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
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

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Leiste oben im Fenster, sobald ein Profil geöffnet ist: links "Menü" und die Gruppen der Schnellnavigation (Studium, Planung,
 * Arbeit), rechts der Profilname als Dropdown mit "Profil bearbeiten", "Allgemeine Optionen" und "Profil wechseln". Auf dem Menü
 * selbst bleibt nur das Profilmenü. Ein Klick auf eine Gruppe öffnet ihre Liste als Overlay (eine Ebene im StackPane des Fensters,
 * kein eigenes Fenster, kein Layoutsprung); ein Klick auf einen Eintrag ruft {@code geheZu}, das ist der einzige Wechselweg der App
 * ({@link NavigationsSteuerung}). Die Liste schließt bei Klick daneben und mit Esc. Alle Texte stehen in {@link NavigationText},
 * alle Maße und Farben in studienplaner.css (nav-*).
 */
public class Navigationsleiste extends HBox {

    private final Consumer<Navigationsziel> geheZu;
    private final Button zumMenue = new Button(NavigationText.MENUE);
    private final Map<NavigationsGruppe, Button> gruppenKnoepfe = new EnumMap<>(NavigationsGruppe.class);
    private final MenuButton profilName = new MenuButton();
    // Die Ebene für die Liste: nur ihre Kinder fangen Klicks ab, sonst geht alles durch.
    private final Pane overlay = new Pane();
    private final VBox liste = new VBox();

    private Navigationsziel aktuell;
    private NavigationsGruppe offen;
    private Scene filterSzene;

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
            gruppenKnoepfe.put(gruppe, knopf);
            gruppen.getChildren().add(knopf);
        }

        // Der Name selbst ist das Dropdown; Optik (fett, Hover) über die CSS-Klasse nav-knopf.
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
        getChildren().addAll(zumMenue, gruppen, abstand, profilName);

        liste.getStyleClass().addAll("nav-liste", Leerklick.INHALTSFELD);
        liste.setVisible(false);
        overlay.setPickOnBounds(false);
        overlay.getChildren().add(liste);
        sceneProperty().addListener((eigenschaft, alt, neu) -> filterInstallieren(neu));
    }

    /** Die Ebene für die Liste; das Fenster legt sie über den Inhalt (im StackPane, unter dem Statusband). */
    public Pane overlay() {
        return overlay;
    }

    /**
     * Passt die Leiste an die aktuelle Seite an: Profilname, unterstrichene Gruppe, Liste zu. Auf dem Menü selbst sind "Menü" und
     * die Gruppen ausgeblendet (nicht ausgegraut), das Profilmenü bleibt.
     */
    public void anzeigen(Studiengang profil, Navigationsziel ziel) {
        aktuell = ziel;
        schliessen();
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
        if (offen == gruppe) {
            schliessen();
        } else {
            oeffnen(gruppe);
        }
    }

    /** Schließt die Liste (Klick daneben, Esc, Wechsel). */
    void schliessen() {
        if (offen != null) {
            gruppenKnoepfe.get(offen).getStyleClass().remove("nav-gruppe-offen");
        }
        offen = null;
        liste.setVisible(false);
        liste.getChildren().clear();
    }

    /** Ein Klick auf einen Eintrag der offenen Liste (auch für die Tests): schließt und wechselt, wenn es nötig ist. */
    void eintragWaehlen(Navigationsziel ziel) {
        schliessen();
        if (NavigationsModell.wechselt(aktuell, ziel)) {
            geheZu.accept(ziel);
        }
    }

    /** Die Einträge der offenen Liste (für die Tests). */
    java.util.List<Node> eintraege() {
        return java.util.List.copyOf(liste.getChildren());
    }

    private void oeffnen(NavigationsGruppe gruppe) {
        schliessen();
        offen = gruppe;
        Button knopf = gruppenKnoepfe.get(gruppe);
        knopf.getStyleClass().add("nav-gruppe-offen");
        for (Navigationsziel ziel : gruppe.eintraege()) {
            liste.getChildren().add(eintrag(ziel));
        }
        liste.setVisible(true);
        positionieren(knopf);
    }

    private Node eintrag(Navigationsziel ziel) {
        Eintragszustand zustand = NavigationsModell.zustand(ziel, aktuell);
        Label haken = new Label(zustand == Eintragszustand.AKTUELL ? NavigationText.AKTUELL_ZEICHEN : "");
        haken.setMinWidth(16);
        Button eintrag = new Button(NavigationText.eintragText(ziel), haken);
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

    /** Klick daneben und Esc schließen die Liste; beide Filter hängen einmal an der Szene (sie ändern nichts am Ereignis). */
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
        szene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (offen != null && event.getCode() == KeyCode.ESCAPE) {
                Button zurueck = gruppenKnoepfe.get(offen);
                schliessen();
                zurueck.requestFocus();
                event.consume();
            }
        });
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
