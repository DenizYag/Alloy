package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.HoverIntent;
import de.studienplaner.service.LeistenListe;
import de.studienplaner.service.ListenPosition;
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
import de.studienplaner.service.NavigationsTastatur.ProfilErgebnis;
import de.studienplaner.service.NavigationsTastatur.ProfilZustand;
import de.studienplaner.service.NavigationsTastatur.Taste;
import de.studienplaner.service.NavigationsTastatur.Zustand;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.ProfilAktion;
import de.studienplaner.service.TippAuswahl;
import de.studienplaner.service.TippText;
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
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Leiste oben im Fenster, sobald ein Profil geöffnet ist: links "Menü" und die Gruppen der Schnellnavigation (Studium, Planung,
 * Arbeit), rechts das Profil. Das Profil ist eine Pille wie die Gruppen; seine Liste ("Profil bearbeiten", "Einstellungen",
 * "Profil wechseln") öffnet im selben Overlay und folgt denselben Hover-, Fokus-, Tastatur- und Animationsregeln. Auf dem Menü
 * selbst bleibt nur das Profil. Eine Liste öffnet beim Darüberfahren (Zeiten in {@link HoverIntent}) oder per Klick als Overlay
 * (eine Ebene im StackPane des Fensters, kein eigenes Fenster, kein Layoutsprung) mit kurzer Animation (Einblenden mit leichtem
 * Gleiten, 140 ms; Schließen 100 ms, ohne Klicks zu blockieren). Die Tastaturregeln stehen in {@link NavigationsTastatur}. Ein Klick
 * auf einen Eintrag der Gruppen ruft {@code geheZu}, den einzigen Wechselweg der App ({@link NavigationsSteuerung}). Die Liste
 * schließt bei Klick daneben, mit Esc und bei jedem Seitenwechsel. Alle Texte stehen in {@link NavigationText} und
 * {@link ProfilAktion}, alle Maße und Farben in studienplaner.css (nav-*).
 */
public class Navigationsleiste extends HBox {

    private static final double OEFFNEN_GLEITEN_PX = -6;

    private final Consumer<Navigationsziel> geheZu;
    private java.util.function.BiConsumer<Navigationsziel, Object> kontextNavigation;

    /** Links mit Kontext ({@code [Optionen|OPTIONEN:Anzeige]}) öffnen die Seite mit diesem Kontext (Reiter). */
    public void kontextNavigationSetzen(java.util.function.BiConsumer<Navigationsziel, Object> navigation) {
        this.kontextNavigation = navigation;
    }
    private final Map<ProfilAktion, Runnable> profilAktionen = new EnumMap<>(ProfilAktion.class);
    private final Button zumMenue = new Button(NavigationText.MENUE);
    // Die Pillen aller Listen: die Gruppen der eingeschalteten Bereiche und das Profil (gleiche Komponente, gleiche Regeln).
    private final Map<LeistenListe, Button> knoepfe = new java.util.HashMap<>();
    // Die Gruppen-Pillen; sie werden neu gebaut, sobald sich die sichtbaren Gruppen ändern (Bereich aus oder an, Profilwechsel).
    private final HBox gruppenBox = new HBox(2);
    private List<NavigationsGruppe> gebauteGruppen = List.of();
    // Die Ebene für die Liste: nur ihre Kinder fangen Klicks ab, sonst geht alles durch.
    private final Pane overlay = new Pane();
    private final VBox liste = new VBox();
    // Hover-Zeiten (rein) und EIN Zeitgeber, der immer nur auf die nächste Entscheidung wartet (kein hängender Timer).
    private final HoverIntent<LeistenListe> hover = new HoverIntent<>();
    private final PauseTransition zeitgeber = new PauseTransition();
    private Animation animation;
    // Der kurze Tipp in der freien Fläche (Diashow): Auswahl (rein), Anzeige und der Takt für den Wechsel alle 6 Sekunden.
    private final TippAnzeige tippAnzeige = new TippAnzeige();
    private final PauseTransition tippTakt = new PauseTransition(Duration.millis(TippAuswahl.ANZEIGE_MS));
    private boolean tippPause;
    private TippAuswahl tipps = new TippAuswahl(TippText.ALLE, new Random(), System::currentTimeMillis);
    private BooleanSupplier tippsAn = () -> true;

    private Navigationsziel aktuell;
    /** Die Seite, deren Tipps kommen (der Reiter einer Seite kann sie ändern, ohne die Seite zu wechseln). */
    private Navigationsziel aktuellFuerTipps;
    private LeistenListe offen;
    private Scene filterSzene;
    // Gibt den Fokus an den Seiteninhalt zurück (zweites Esc); das Fenster legt fest, wie.
    private Runnable fokusZumInhalt = () -> { };

    /**
     * @param geheZu           der zentrale Wechselweg (alle Klicks auf "Menü" und auf Einträge der Listen)
     * @param profilBearbeiten Eintrag "Profil bearbeiten" (nach dem Speichern landet man im Menü)
     * @param optionen         Eintrag "Einstellungen" (Seite mit den Optionen dieses Profils)
     * @param profilWechseln   Eintrag "Profil wechseln" (Profilauswahl, danach das Menü des gewählten Profils)
     */
    public Navigationsleiste(Consumer<Navigationsziel> geheZu, Runnable profilBearbeiten, Runnable optionen,
                             Runnable profilWechseln) {
        this.geheZu = geheZu;
        profilAktionen.put(ProfilAktion.BEARBEITEN, profilBearbeiten);
        profilAktionen.put(ProfilAktion.OPTIONEN, optionen);
        profilAktionen.put(ProfilAktion.WECHSELN, profilWechseln);
        zumMenue.getStyleClass().add("nav-knopf");
        zumMenue.setMinWidth(Region.USE_PREF_SIZE);
        zumMenue.setTooltip(TooltipFabrik.geteilt(NavigationText.MENUE_TOOLTIP));
        fokusRahmen(zumMenue);
        zumMenue.setOnAction(event -> {
            schliessen();
            geheZu.accept(Navigationsziel.MENUE);
        });

        gruppenBox.setAlignment(Pos.CENTER_LEFT);
        gruppenBox.setMinWidth(Region.USE_PREF_SIZE);
        gruppenAufbauen();
        Button profil = listenKnopf(LeistenListe.PROFIL, "");

        // Die freie Fläche nimmt allen übrigen Platz ein (schiebt das Profil nach rechts) und zeigt den Tipp.
        HBox.setHgrow(tippAnzeige, Priority.ALWAYS);
        tippAnzeige.beiLink(teil -> {
            if (teil.profilmenue()) {
                // wie ein Klick auf das Profil: öffnet die Liste und hält sie offen
                if (!LeistenListe.PROFIL.equals(offen)) {
                    umschalten(LeistenListe.PROFIL);
                }
            } else {
                schliessen();
                if (teil.kontext() != null && kontextNavigation != null) {
                    kontextNavigation.accept(teil.ziel(), teil.kontext()); // zum Beispiel der richtige Reiter der Optionen
                } else {
                    this.geheZu.accept(teil.ziel());
                }
            }
        });
        // Solange die Maus über dem Tipp steht, pausiert die Diashow; danach läuft sie mit voller Anzeigedauer weiter.
        tippAnzeige.beiMaus(ueber -> {
            tippPause = ueber;
            tipps.pausieren(ueber);
            if (ueber) {
                tippTakt.stop();
            } else if (tipps.aktuell() != null) {
                tippTakt.playFromStart();
            }
        });
        tippAnzeige.beiBreite(this::tippBreiteGeaendert);
        tippTakt.setOnFinished(event -> {
            if (!tippPause) {
                tippAnzeigen(tipps.weiter(this::tippPasst));
            }
        });

        getStyleClass().addAll("nav-leiste", Leerklick.INHALTSFELD);
        setAlignment(Pos.CENTER_LEFT);
        setFillHeight(false); // sonst werden die Knöpfe auf die ganze Leistenhöhe gezogen und Rand und Fokusring oben abgeschnitten
        getChildren().addAll(zumMenue, gruppenBox, tippAnzeige, profil);

        liste.getStyleClass().addAll("nav-liste", Leerklick.INHALTSFELD);
        liste.setVisible(false);
        // Nur die sichtbare Form fängt Mausereignisse ab, nicht die Bounds samt Schatten (sie ragten über die Nachbarknöpfe).
        liste.setPickOnBounds(false);
        // Pille und Liste sind für das Verlassen EIN Bereich (HoverIntent).
        liste.setOnMouseEntered(event -> {
            hover.betrittListe(jetzt());
            planen();
        });
        liste.setOnMouseExited(event -> {
            hover.verlaesst(jetzt());
            planen();
        });
        // Die Leiste samt Lücken zwischen den Knöpfen ist EIN Bereich: Darin bleibt eine offene Liste offen.
        setOnMouseEntered(event -> imBereich());
        // Bewegung zählt nur in der freien Fläche; auf einem Knopf würde sie das Warten auf das Öffnen laufend abbrechen.
        setOnMouseMoved(event -> {
            if (!(event.getTarget() instanceof Node ziel) || (!liegtIn(ziel, zumMenue) && !istListenKnopf(ziel))) {
                imBereich();
            }
        });
        setOnMouseExited(event -> {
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

    /**
     * Baut die Gruppen-Pillen nach dem Bereich-Register, wenn sich die sichtbaren Gruppen geändert haben. Platz (gemessen, Plan Block E):
     * heute 219 px für drei Gruppen, mit drei weiteren 492 px; die Tipp-Zeile nimmt den Rest und zeigt nur einen Tipp, der ganz passt.
     */
    private void gruppenAufbauen() {
        List<NavigationsGruppe> gruppen = NavigationsModell.gruppen();
        if (gruppen.equals(gebauteGruppen)) {
            return;
        }
        gebauteGruppen.forEach(alt -> knoepfe.remove(LeistenListe.von(alt)));
        gruppenBox.getChildren().clear();
        for (NavigationsGruppe gruppe : gruppen) {
            gruppenBox.getChildren().add(listenKnopf(LeistenListe.von(gruppe), gruppe.getTitel()));
        }
        gebauteGruppen = gruppen;
    }

    /** Eine Pille der Leiste (Gruppe oder Profil) mit Klick und Hover; alle sind dieselbe Komponente. */
    private Button listenKnopf(LeistenListe art, String text) {
        Button knopf = new Button(text);
        knopf.getStyleClass().add("nav-knopf");
        if (!art.istProfil()) {
            knopf.setMinWidth(Region.USE_PREF_SIZE); // Gruppen nie schmaler als der Text: kein "…", auch nicht bei vielen Gruppen
        }
        knopf.setOnAction(event -> {
            // Runde 15b: jede Gruppe öffnet beim Klick ihre Bereichs-Übersicht; die Liste klappt beim Überfahren auf (und per Tastatur)
            java.util.Optional<Navigationsziel> hin = art.istProfil() ? java.util.Optional.empty() : art.gruppe().uebersicht();
            if (hin.isPresent()) {
                eintragWaehlen(hin.get());
            } else {
                umschalten(art);
            }
        });
        knopf.setOnMouseEntered(event -> {
            if (direkt(art).isPresent()) {
                imBereich();
                return;
            }
            hover.betritt(art, jetzt());
            synchronisieren();
            planen();
        });
        // Vom Knopf in die Lücke: die Leiste ist noch betreten, nur das Warten auf das Öffnen entfällt.
        knopf.setOnMouseExited(event -> imBereich());
        fokusRahmen(knopf);
        knoepfe.put(art, knopf);
        return knopf;
    }

    private void imBereich() {
        hover.imBereich();
        planen();
    }

    // true, solange zuletzt eine Taste gedrückt wurde: Der dünne Fokusrand erscheint nur bei Tastaturfokus, nicht beim Mausklick.
    private boolean tastaturFokus;

    private void fokusRahmen(Button knopf) {
        knopf.focusedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            knopf.getStyleClass().remove("nav-fokus");
            if (jetzt && tastaturFokus) {
                knopf.getStyleClass().add("nav-fokus");
            }
        });
    }

    private Button profil() {
        return knoepfe.get(LeistenListe.PROFIL);
    }

    private Label levelBadge;

    /** Runde 15d: das Level-Badge steht links neben dem Profil-Knopf; ein Klick öffnet „Profil bearbeiten“ (dort stehen Level und Erfolge). */
    void level(de.studienplaner.service.AccountLevel.Stand stand) {
        getChildren().remove(levelBadge);
        levelBadge = ProfilMenue.badge(de.studienplaner.service.MotivationText.level(stand.level()),
                de.studienplaner.service.MotivationText.levelTooltip(stand), "nav-level", ProfilMenue.levelStil(stand));
        levelBadge.setOnMouseClicked(e -> profilEintragWaehlen(ProfilAktion.BEARBEITEN));
        getChildren().add(getChildren().indexOf(profil()), levelBadge);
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
     * die Gruppen ausgeblendet (nicht ausgegraut), das Profil bleibt.
     */
    public void anzeigen(Studiengang profil, Navigationsziel ziel) {
        aktuell = ziel;
        aktuellFuerTipps = ziel;
        hover.schliessen();
        zeitgeber.stop();
        sofortSchliessen();
        gruppenAufbauen(); // die Bereiche des Profils können sich geändert haben
        profil().setText(de.studienplaner.service.ProfilName.kopf(profil) + NavigationText.PROFIL_PFEIL); // Runde 9: Name der Person
        profil().setGraphic(AvatarKreis.klein().setzen(profil.getNutzerName(), profil.getAvatarFarbe(), profil.getProfilbild()));
        boolean gruppenZeigen = NavigationsModell.zeigtGruppen(ziel);
        Formularbausteine.sichtbar(zumMenue, gruppenZeigen);
        NavigationsGruppe aktive = NavigationsModell.aktiveGruppe(ziel);
        for (NavigationsGruppe gruppe : NavigationsModell.gruppen()) {
            Button knopf = knoepfe.get(LeistenListe.von(gruppe));
            Formularbausteine.sichtbar(knopf, gruppenZeigen);
            knopf.getStyleClass().remove("nav-gruppe-aktiv");
            if (gruppe.equals(aktive)) {
                knopf.getStyleClass().add("nav-gruppe-aktiv");
            }
        }
        tippZeigen(true);
    }

    /** Woher die Leiste weiß, ob Tipps gezeigt werden sollen (Option "Tipps anzeigen" des geöffneten Profils). */
    void tippsAnSetzen(BooleanSupplier tippsAn) {
        this.tippsAn = tippsAn;
    }

    /** Liest die Option neu: blendet den Tipp ein oder aus (nach einer Änderung in den Optionen). */
    public void tippsAktualisieren() {
        tippZeigen(false);
    }

    /** Zeigt den Tipp zur aktuellen Seite: {@code neu} bei einem Seitenwechsel (zuerst Tipps zu dieser Seite), sonst läuft die Diashow weiter. */
    private void tippZeigen(boolean neu) {
        tipps.setAktiv(tippsAn.getAsBoolean());
        tippAnzeigen(neu ? tipps.seitenwechsel(aktuellFuerTipps, this::tippPasst) : tipps.aktualisieren(this::tippPasst));
    }

    /** Ein Tipp kommt nur, wenn sein Bereich an ist (keine Tipps zu ausgeschalteten Seiten, kein toter Link) und er ganz passt. */
    private boolean tippPasst(TippText.Tipp tipp) {
        return de.studienplaner.service.AppBereiche.tippSichtbar(tipp) && tippAnzeige.passt(TippText.anzeigeTeile(tipp));
    }

    private void tippAnzeigen(TippText.Tipp tipp) {
        tippAnzeige.zeigen(tipp == null ? null : TippText.anzeigeTeile(tipp), tipp == null ? null : TippText.anzeige(tipp));
        if (tipp == null) {
            tippTakt.stop();
        } else if (!tippPause) {
            tippTakt.playFromStart();
        }
    }

    /** Die freie Breite hat sich geändert: Passt der Tipp nicht mehr (oder war keiner da), kommt einer, der passt. */
    private void tippBreiteGeaendert() {
        if (!tipps.istAktiv()) {
            return;
        }
        TippText.Tipp gezeigt = tipps.aktuell();
        if (gezeigt == null || !tippPasst(gezeigt)) {
            tippAnzeigen(tipps.weiter(this::tippPasst));
        }
    }

    /** Für Tests: eigene Auswahl (Zufall, Uhr). */
    void tippAuswahlSetzen(TippAuswahl auswahl) {
        this.tipps = auswahl;
    }

    /** Lässt den Takt der Diashow ablaufen (6 Sekunden sind um). */
    void taktFuerTest() {
        tippTakt.getOnFinished().handle(new javafx.event.ActionEvent());
    }

    TippAnzeige tippFuerTest() {
        return tippAnzeige;
    }

    /** Ist gerade eine Liste offen? (für die Tests) */
    boolean listeOffen() {
        return offen != null;
    }

    /** Die offene Gruppe; null, wenn keine Gruppenliste offen ist (auch bei offener Profil-Liste). */
    NavigationsGruppe offeneGruppe() {
        return offen == null ? null : offen.gruppe();
    }

    /** Die offene Liste (Gruppe oder Profil); null, wenn keine offen ist. */
    LeistenListe offeneListe() {
        return offen;
    }

    private static java.util.Optional<Navigationsziel> direkt(LeistenListe art) {
        return art.istProfil() ? java.util.Optional.empty() : art.gruppe().direkt();
    }

    /** Die Seite für die Tipps wechselt ohne Seitenwechsel (Reiter einer Seite, z. B. Lifestyle → Schlaf). */
    public void tippSeite(Navigationsziel ziel) {
        if (ziel != null && ziel != aktuellFuerTipps) {
            aktuellFuerTipps = ziel;
            tippZeigen(true);
        }
    }

    /** Öffnet die Liste der Gruppe oder schließt sie, wenn sie schon offen ist (Klick auf den Gruppenknopf). */
    void umschalten(NavigationsGruppe gruppe) {
        umschalten(LeistenListe.von(gruppe));
    }

    /** Wie oben für jede Liste der Leiste, auch das Profil. */
    void umschalten(LeistenListe art) {
        hover.klick(art);
        synchronisieren();
        planen();
    }

    /** Schließt die Liste (Klick daneben, Esc, Wechsel) mit der kurzen Ausblend-Animation. */
    void schliessen() {
        hover.schliessen();
        synchronisieren();
        planen();
    }

    /** Ein Klick auf einen Eintrag der offenen Liste (auch für die Tests): schließt und wechselt (auf die aktuelle Seite: öffnet sie neu). */
    void eintragWaehlen(Navigationsziel ziel) {
        schliessen();
        if (NavigationsModell.wechselt(aktuell, ziel) || NavigationsModell.oeffnetNeu(aktuell, ziel)) {
            geheZu.accept(ziel);
        }
    }

    /** Ein Klick auf einen Eintrag der Profil-Liste (auch für die Tests): schließt und führt die Aktion aus. */
    void profilEintragWaehlen(ProfilAktion aktion) {
        schliessen();
        profilAktionen.get(aktion).run();
    }

    /** Die Pille einer Liste (für den Pixeltest und die Tests). */
    Button knopf(LeistenListe art) {
        return knoepfe.get(art);
    }

    /** Die Liste selbst (für den Layouttest). */
    VBox listeFuerTest() {
        return liste;
    }

    /** Die Einträge der offenen Liste (für die Tests). */
    List<Node> eintraege() {
        return List.copyOf(liste.getChildren());
    }

    /** Schließt die Liste ohne Animation (für die Tests). */
    void sofortSchliessenFuerTest() {
        hover.schliessen();
        zeitgeber.stop();
        sofortSchliessen();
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
        LeistenListe soll = hover.offen();
        if (java.util.Objects.equals(soll, offen)) {
            return;
        }
        if (soll == null) {
            schliesseAnimiert();
        } else {
            oeffnen(soll);
        }
    }

    private void oeffnen(LeistenListe art) {
        boolean sichtbarVorher = offen != null;
        if (animation != null) {
            animation.stop();
            animation = null;
        }
        if (offen != null) {
            knoepfe.get(offen).getStyleClass().remove("nav-gruppe-offen");
        }
        offen = art;
        Button knopf = knoepfe.get(art);
        knopf.getStyleClass().add("nav-gruppe-offen");
        liste.getChildren().clear();
        if (art.istProfil()) {
            for (ProfilAktion aktion : ProfilAktion.values()) {
                liste.getChildren().add(profilEintrag(aktion));
            }
        } else {
            for (Navigationsziel ziel : art.gruppe().eintraege()) {
                liste.getChildren().add(eintrag(ziel));
            }
        }
        liste.setMouseTransparent(false);
        liste.setVisible(true);
        positionieren(knopf, art);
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
        knoepfe.get(offen).getStyleClass().remove("nav-gruppe-offen");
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
        offen = null;
        knoepfe.values().forEach(knopf -> knopf.getStyleClass().remove("nav-gruppe-offen"));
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
        return eintragKnopf(ziel.getTitel(), zustand, NavigationText.tooltip(ziel, aktuell), () -> eintragWaehlen(ziel));
    }

    private Node profilEintrag(ProfilAktion aktion) {
        // Runde 9: Symbole im Profilmenü (✎ bearbeiten, ⚙ Einstellungen, ⇄ wechseln), aus der zentralen Stelle
        String symbol = switch (aktion) {
            case BEARBEITEN -> Symbole.BEARBEITEN;
            case OPTIONEN -> Symbole.EINSTELLUNGEN;
            case WECHSELN -> Symbole.WECHSELN;
        };
        return eintragKnopf(symbol + "  " + aktion.getTitel(), Eintragszustand.KLICKBAR, null, () -> profilEintragWaehlen(aktion));
    }

    /** Ein Eintrag einer Liste (Seite der Gruppe oder Aktion des Profils): gleiche Optik für beide. */
    private Node eintragKnopf(String titel, Eintragszustand zustand, String tooltip, Runnable aktion) {
        // Die aktuelle Seite trägt einen kleinen blauen Balken am linken Rand (die anderen einen unsichtbaren Platzhalter).
        Region marke = new Region();
        marke.getStyleClass().add(zustand == Eintragszustand.AKTUELL ? "nav-marke" : "nav-marke-leer");
        Label name = new Label(titel);
        name.getStyleClass().add("nav-eintrag-text");
        // Nichts darf unter seine Textbreite schrumpfen (sonst kürzt das Label mit "…"): Mindestbreite = Prefbreite.
        name.setMinWidth(Region.USE_PREF_SIZE);
        HBox zeile = new HBox(10, marke, name);
        zeile.setAlignment(Pos.CENTER_LEFT);
        if (zustand == Eintragszustand.GESPERRT) {
            Label bald = new Label(NavigationText.BALD_KURZ);
            bald.getStyleClass().add("nav-bald");
            bald.setMinWidth(Region.USE_PREF_SIZE);
            zeile.getChildren().add(bald);
        }
        zeile.setMinWidth(Region.USE_PREF_SIZE);
        Button eintrag = new Button();
        eintrag.setGraphic(zeile);
        eintrag.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        eintrag.setAccessibleText(titel);
        eintrag.getStyleClass().add("nav-eintrag");
        eintrag.setMinWidth(Region.USE_PREF_SIZE);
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
        if (tooltip != null) {
            eintrag.setTooltip(TooltipFabrik.geteilt(tooltip));
        }
        eintrag.setOnAction(event -> aktion.run());
        return eintrag;
    }

    /**
     * Legt die Liste unter die Pille: Gruppen linksbündig, das Profil rechtsbündig zu seinem Knopf, immer mit mindestens 8 px
     * Abstand zum Fensterrand (Regel in {@link ListenPosition}). Die Breite ist die des breitesten Eintrags, mindestens die des
     * Knopfs; sie steht schon vor dem Layout fest und wird fest gesetzt, die Klemmung rechnet mit genau dieser Breite.
     */
    private void positionieren(Button knopf, LeistenListe art) {
        liste.setMinWidth(Region.USE_COMPUTED_SIZE);
        liste.setPrefWidth(Region.USE_COMPUTED_SIZE);
        liste.setMaxWidth(Region.USE_COMPUTED_SIZE);
        liste.applyCss(); // die Prefbreite braucht Schrift und Innenabstände aus dem CSS
        double breite = Math.ceil(Math.max(liste.prefWidth(-1), knopf.getWidth()));
        liste.setMinWidth(breite);
        liste.setPrefWidth(breite);
        liste.setMaxWidth(breite);
        Bounds rand = knopf.localToScene(knopf.getBoundsInLocal());
        double szenenBreite = getScene() == null ? Double.MAX_VALUE : getScene().getWidth();
        double x = ListenPosition.links(rand.getMinX(), rand.getMaxX(), breite, szenenBreite, art.istProfil());
        double leistenUnten = localToScene(getBoundsInLocal()).getMaxY(); // direkt unter der Leiste, ohne sie zu überdecken
        javafx.geometry.Point2D punkt = overlay.sceneToLocal(x, leistenUnten);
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
        szene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> tastaturFokus = false);
        szene.addEventFilter(KeyEvent.KEY_PRESSED, event -> tastaturFokus = true);
        szene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (offen != null && event.getTarget() instanceof Node ziel && !liegtIn(ziel, liste) && !istListenKnopf(ziel)) {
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
        Taste taste = abbilden(code);
        if (taste == null) {
            return;
        }
        if (profilBeteiligt(fokus, taste)) {
            profilTaste(taste, fokus, event);
            return;
        }
        Zustand zustand = zustandAusFokus(fokus, taste);
        if (zustand == null) {
            return;
        }
        Ergebnis ergebnis = NavigationsTastatur.taste(taste, zustand, aktuell);
        if (ergebnis.verarbeitet()) {
            event.consume();
        }
        anwenden(taste, ergebnis);
    }

    /** Gehört die Taste zum Profil: Fokus auf der Pille oder in ihrer Liste, oder Esc bei offener Profil-Liste. */
    private boolean profilBeteiligt(Node fokus, Taste taste) {
        if (fokus != null && liegtIn(fokus, profil())) {
            return true;
        }
        return LeistenListe.PROFIL.equals(offen) && (taste == Taste.ESC || (fokus != null && liegtIn(fokus, liste)));
    }

    /** Wendet die Tastaturregeln des Profils an ({@link NavigationsTastatur#profilTaste}). */
    private void profilTaste(Taste taste, Node fokus, KeyEvent event) {
        ProfilErgebnis ergebnis = NavigationsTastatur.profilTaste(taste, profilZustand(fokus));
        if (!ergebnis.verarbeitet()) {
            return;
        }
        event.consume();
        profilAnwenden(ergebnis);
    }

    /** Wo der Fokus beim Profil steht: auf der Pille oder auf welchem Eintrag der offenen Profil-Liste. */
    private ProfilZustand profilZustand(Node fokus) {
        if (LeistenListe.PROFIL.equals(offen) && fokus != null && liegtIn(fokus, liste)) {
            for (int i = 0; i < liste.getChildren().size(); i++) {
                if (liegtIn(fokus, liste.getChildren().get(i))) {
                    return new ProfilZustand(Ort.LISTE, i, true);
                }
            }
        }
        return new ProfilZustand(Ort.LEISTE, 0, LeistenListe.PROFIL.equals(offen));
    }

    private void profilAnwenden(ProfilErgebnis ergebnis) {
        if (ergebnis.waehlen() != null) {
            profilEintragWaehlen(ergebnis.waehlen());
            profil().requestFocus();
            return;
        }
        ProfilZustand neu = ergebnis.zustand();
        if (!neu.offen()) {
            schliessen();
            profil().requestFocus(); // Esc: der Fokus geht an die Pille zurück
            return;
        }
        hover.oeffnen(LeistenListe.PROFIL);
        synchronisieren();
        planen();
        if (neu.ort() == Ort.LISTE) {
            liste.getChildren().get(neu.eintrag()).requestFocus();
        } else {
            profil().requestFocus();
        }
    }

    /** Tab (oder Shift+Tab) im Kreis durch die Leiste; eine offene Liste schließt dabei. */
    private void tabulator(Node fokus, boolean rueckwaerts) {
        LeistenFokus neu = NavigationsTastatur.tab(leistenFokus(fokus), rueckwaerts, NavigationsModell.zeigtGruppen(aktuell));
        schliessen();
        fokusSetzen(neu);
    }

    /**
     * Esc bei geschlossener Liste: verlässt die Leiste und gibt den Fokus an den Seiteninhalt. true = verbraucht. (Eine offene
     * Liste, auch die des Profils, schließt Esc zuerst.)
     */
    boolean escInLeiste() {
        if (NavigationsTastatur.esc(offen != null) == EscFolge.LEISTE_VERLASSEN) {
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
        if (liegtIn(fokus, profil()) || (LeistenListe.PROFIL.equals(offen) && liegtIn(fokus, liste))) {
            return new LeistenFokus(Element.PROFIL, 0);
        }
        List<NavigationsGruppe> gruppen = NavigationsModell.gruppen();
        if (offen != null && offen.gruppe() != null && liegtIn(fokus, liste)) {
            return new LeistenFokus(Element.GRUPPE, gruppen.indexOf(offen.gruppe()));
        }
        for (NavigationsGruppe gruppe : gruppen) {
            if (liegtIn(fokus, knoepfe.get(LeistenListe.von(gruppe)))) {
                return new LeistenFokus(Element.GRUPPE, gruppen.indexOf(gruppe));
            }
        }
        return null;
    }

    private void fokusSetzen(LeistenFokus ziel) {
        Node knoten = switch (ziel.element()) {
            case MENUE -> zumMenue;
            case PROFIL -> profil();
            case GRUPPE -> knoepfe.get(LeistenListe.von(NavigationsModell.gruppen().get(ziel.gruppe())));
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

    /** Drückt eine Taste beim Profil wie die Tastatur (Fokus auf der Pille oder in der Liste); true = verbraucht. */
    boolean profilTasteFuerTest(Taste taste) {
        Node fokus = getScene() == null ? null : getScene().getFocusOwner();
        if (!profilBeteiligt(fokus, taste)) {
            return false;
        }
        ProfilErgebnis ergebnis = NavigationsTastatur.profilTaste(taste, profilZustand(fokus));
        if (ergebnis.verarbeitet()) {
            profilAnwenden(ergebnis);
        }
        return ergebnis.verarbeitet();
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
        NavigationsGruppe offeneGruppe = offeneGruppe();
        if (fokus != null && offeneGruppe != null && liegtIn(fokus, liste)) {
            for (int i = 0; i < liste.getChildren().size(); i++) {
                if (liegtIn(fokus, liste.getChildren().get(i))) {
                    return new Zustand(Ort.LISTE, gruppen.indexOf(offeneGruppe), i, true);
                }
            }
        }
        for (NavigationsGruppe gruppe : gruppen) {
            if (fokus != null && liegtIn(fokus, knoepfe.get(LeistenListe.von(gruppe)))) {
                return new Zustand(Ort.LEISTE, gruppen.indexOf(gruppe), 0, offeneGruppe != null);
            }
        }
        if (offeneGruppe != null && taste == Taste.ESC) {
            return new Zustand(Ort.LEISTE, gruppen.indexOf(offeneGruppe), 0, true);
        }
        return null;
    }

    /** Setzt das Ergebnis der Tastaturregeln um: Liste öffnen, schließen, Fokus setzen, Eintrag wählen. */
    private void anwenden(Taste taste, Ergebnis ergebnis) {
        Zustand neu = ergebnis.zustand();
        List<NavigationsGruppe> gruppen = NavigationsModell.gruppen();
        if (ergebnis.waehlen() != null) {
            Button zurueck = knoepfe.get(LeistenListe.von(gruppen.get(neu.gruppe())));
            eintragWaehlen(ergebnis.waehlen());
            zurueck.requestFocus(); // wählt man die aktuelle Seite, bleibt der Fokus in der Leiste
            return;
        }
        if (!ergebnis.verarbeitet()) {
            return;
        }
        LeistenListe art = LeistenListe.von(gruppen.get(neu.gruppe()));
        if (!neu.offen()) {
            schliessen();
            knoepfe.get(art).requestFocus(); // Esc: der Fokus geht an die Gruppe zurück
            return;
        }
        hover.oeffnen(art);
        synchronisieren();
        planen();
        if (neu.ort() == Ort.LISTE) {
            liste.getChildren().get(neu.eintrag()).requestFocus();
        } else {
            knoepfe.get(art).requestFocus();
        }
    }

    private boolean istListenKnopf(Node ziel) {
        return knoepfe.values().stream().anyMatch(knopf -> liegtIn(ziel, knopf));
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
