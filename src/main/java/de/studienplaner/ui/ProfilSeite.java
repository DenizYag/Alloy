package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.AppBereich;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.ProfilBild;
import de.studienplaner.service.StudiengangService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import javafx.application.Platform;

import java.io.File;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Runde 9 (6c): „Profil bearbeiten“ zeigt nur noch Profil-Sachen: Name, Profilbild (rund, höchstens 256 Pixel, {@link ProfilBild}),
 * Profilfarbe, die Bereiche (dieselben Karten wie im Onboarding, derselbe Zustand wie Einstellungen › Anzeige › Bereiche, sofort
 * gespeichert), einen Link zu den Stammdaten und „Profil löschen“. Studiendaten und Uni-Angaben stehen in den
 * Stammdaten. Name, Bild und Farbe speichert „Speichern“ (gesperrt mit Grund, Rückfrage beim Verlassen).
 */
final class ProfilSeite extends VBox implements Verlassbar {

    private final StudiengangService studiengaenge;
    private final EinstellungService einstellungen;
    private Studiengang profil;
    private final Consumer<Studiengang> gespeichert;
    private final Consumer<String> bereicheGeaendert;
    final TextField name = new TextField();
    final AvatarFarbWahl farbe = new AvatarFarbWahl();
    private final AvatarKreis kreis = AvatarKreis.profil();
    private final Formularbausteine.GrundKnopf speichern;
    private final Button bildEntfernen = new Button(AnsichtText.BILD_ENTFERNEN);
    byte[] bild;
    private String ausgang;
    /** Runde 10 (4.2): der große Kreis ist der Knopf; beim Hovern abgedunkelt mit ✎ und „Profilbild ändern“. */
    private final Button bildKnopf = new Button();
    /** Die Dateiwahl (im Betrieb der Windows-Dialog, im Test ersetzbar); leer = abgebrochen. */
    private Supplier<Optional<Path>> dateiWahl = this::dateiDialog;
    /** Runde 10 (1.1): Ein Klick öffnet genau einen Dialog; während er offen ist, löst nichts einen zweiten aus. */
    private boolean waehlt;
    /** Die Links unter „Dein Profil“ (Stammdaten, Dein Jahr). */
    private final VBox linkBlock = new VBox(2);
    private VBox levelLinks;

    VBox levelFuerTest() {
        return levelLinks;
    }

    /** Runde 15: der Link „Dein Jahr ›“ unter den Stammdaten; {@code oeffnen} zeigt die Seite (Navigation macht der Aufrufer). */
    void setDeinJahr(Runnable oeffnen) {
        linkBlock.getChildren().add(HilfeLink.aktion(de.studienplaner.service.JahresrueckblickText.LINK, oeffnen));
    }

    /**
     * @param stammdaten       öffnet Einstellungen › Stammdaten
     * @param loeschen         „Profil löschen“ mit Rückfrage (true = gelöscht); danach {@code geloescht}
     * @param bereicheGeaendert Leiste, Menü und Meldung folgen sofort (wie in den Einstellungen)
     */
    ProfilSeite(StudiengangService studiengaenge, EinstellungService einstellungen, Studiengang profil, Consumer<Studiengang> gespeichert,
                Runnable stammdaten, Predicate<Studiengang> loeschen, Runnable geloescht, Consumer<String> bereicheGeaendert) {
        this(studiengaenge, einstellungen, profil, gespeichert, stammdaten, loeschen, geloescht, bereicheGeaendert, null);
    }

    /** Wie oben mit Level und dem Album „Erfolge“ (Phase 2, A2; Runde 15; null = beides nicht). */
    ProfilSeite(StudiengangService studiengaenge, EinstellungService einstellungen, Studiengang profil, Consumer<Studiengang> gespeichert,
                Runnable stammdaten, Predicate<Studiengang> loeschen, Runnable geloescht, Consumer<String> bereicheGeaendert,
                de.studienplaner.service.MotivationService.ProfilDaten motivation) {
        super(14);
        this.studiengaenge = studiengaenge;
        this.einstellungen = einstellungen;
        this.profil = profil;
        this.gespeichert = gespeichert;
        this.bereicheGeaendert = bereicheGeaendert;
        setPadding(new Insets(4, 0, 0, 0));
        Button knopf = new Button(FensterText.SPEICHERN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
        name.setText(profil.getNutzerName() == null ? "" : profil.getNutzerName());
        name.setPromptText(Sprache.t("Pflicht", "Required"));
        name.setMaxWidth(320);
        farbe.setzen(profil.getAvatarFarbe());
        bild = profil.getProfilbild();
        bildKnopf.setOnAction(e -> bildWaehlen());
        Label stift = new Label(Symbole.BEARBEITEN);
        Label aendern = new Label(de.studienplaner.service.ProfilText.BILD_AENDERN);
        VBox hover = new VBox(2, stift, aendern);
        hover.setAlignment(Pos.CENTER);
        hover.getStyleClass().add("profilbild-hover");
        hover.setMouseTransparent(true);
        hover.setOpacity(0);
        bildKnopf.setGraphic(new javafx.scene.layout.StackPane(kreis, hover));
        bildKnopf.getStyleClass().add("profilbild-knopf");
        bildKnopf.hoverProperty().addListener((o, a, drauf) -> Bewegung.blenden(hover, drauf));
        bildKnopf.setTooltip(TooltipFabrik.neu(de.studienplaner.service.ProfilText.BILD_AENDERN));
        bildEntfernen.setOnAction(e -> {
            bild = null;
            aktualisieren();
        });
        name.textProperty().addListener((o, a, n) -> aktualisieren());
        farbe.beiWahl(f -> aktualisieren());

        Set<String> an = new java.util.LinkedHashSet<>();
        Set<String> aus = einstellungen.bereicheAus(profil.getId());
        for (AppBereich b : BereicheAbschnitt.mitUnterbereichen()) {
            if (!aus.contains(b.schluessel())) {
                an.add(b.schluessel());
            }
        }
        BereichKarten karten = new BereichKarten(an, neu -> bereicheSpeichern(neu));
        Hyperlink zuStammdaten = HilfeLink.aktion(Sprache.t("Stammdaten ›", "Personal details ›"), stammdaten);
        Label stammErklaerung = Formularbausteine.grauerText(de.studienplaner.service.ProfilText.STAMMDATEN_ERKLAERUNG);
        stammErklaerung.setWrapText(true);
        linkBlock.getChildren().addAll(zuStammdaten, stammErklaerung);
        Button weg = new Button(AnsichtText.PROFIL_LOESCHEN);
        weg.getStyleClass().add("knopf-loeschen");
        weg.setOnAction(e -> {
            if (loeschen.test(this.profil)) {
                ausgang = stand(); // P3: das Profil ist weg, es gibt nichts mehr zu speichern (sonst fragt die Profilauswahl erneut)
                geloescht.run();
            }
        });
        Region luecke = new Region();
        HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        HBox knoepfe = new HBox(8, speichern, luecke, weg);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        // Runde 17: „Bild entfernen“ rechts neben dem Bild statt darunter, damit die Level-Karte direkt unter dem Bild Platz hat
        javafx.scene.layout.StackPane bildBlock = new javafx.scene.layout.StackPane(bildKnopf, bildEntfernen);
        javafx.scene.layout.StackPane.setAlignment(bildEntfernen, Pos.BOTTOM_RIGHT);
        // Runde 10 (4.1): links „Dein Profil“, rechts die Bereiche; passt ohne Scrollen in 1280 × 820
        // Runde 16: das Level steht direkt unter dem Profilbild (kein eigener Abschnitt mehr rechts)
        VBox links = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Dein Profil", "Your profile")), bildBlock);
        if (motivation != null) {
            levelLinks = levelBlock(motivation.level());            links.getChildren().add(levelLinks);
        }
        links.getChildren().addAll(
                new VBox(4, Formularbausteine.beschriftung(Sprache.t("Dein Name", "Your name")), name),
                new VBox(4, Formularbausteine.beschriftung(Sprache.t("Profilfarbe", "Profile colour")), farbe),
                new VBox(4, Formularbausteine.beschriftung(de.studienplaner.service.AkzentText.TITEL), akzentWahl()),
                linkBlock, knoepfe);
        links.setPrefWidth(380);
        links.setMinWidth(380);
        VBox rechts = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Wofür nutzt du die App?", "What do you use the app for?")), karten);
        if (motivation != null) {
            if (!motivation.erfolge().isEmpty()) {
                rechts.getChildren().addAll(Formularbausteine.abschnittskopf(de.studienplaner.service.MotivationText.ERFOLGE), new ErfolgeAlbum(motivation.erfolge()));
            }
        }
        HBox.setHgrow(rechts, javafx.scene.layout.Priority.ALWAYS);
        HBox spalten = new HBox(48, links, rechts);
        getStyleClass().add("profil-zwei-spalten");
        getChildren().addAll(Formularbausteine.ueberschrift(de.studienplaner.service.Navigationsziel.PROFIL_BEARBEITEN.getTitel()), spalten);
        ausgang = stand();
        aktualisieren();
    }

    /** Runde 15d: farbige Kreise (Optik wie die Profilfarben); die Wahl wirkt sofort in der ganzen App und wird je Profil gespeichert. */
    private javafx.scene.layout.FlowPane akzentWahl() {
        de.studienplaner.service.AkzentFarbe gespeichert = de.studienplaner.service.AkzentFarbe.von(
                einstellungen.datenLesen(profil.getId(), de.studienplaner.service.AkzentFarbe.EINSTELLUNG).orElse(null));
        javafx.scene.control.ToggleGroup gruppe = new javafx.scene.control.ToggleGroup();
        javafx.scene.layout.FlowPane reihe = new javafx.scene.layout.FlowPane(6, 6);
        reihe.setPrefWrapLength(8 * 24 + 7 * 6);
        for (de.studienplaner.service.AkzentFarbe f : de.studienplaner.service.AkzentFarbe.values()) {
            javafx.scene.control.ToggleButton punkt = new javafx.scene.control.ToggleButton();
            punkt.getStyleClass().addAll("avatar-punkt", f.wahlKlasse());
            punkt.setToggleGroup(gruppe);
            punkt.setUserData(f);
            punkt.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.AkzentText.name(f)));
            punkt.selectedProperty().addListener((o, vorher, jetzt) -> punkt.setText(jetzt ? Symbole.ERLEDIGT : ""));
            punkt.setSelected(f == gespeichert);
            reihe.getChildren().add(punkt);
        }
        gruppe.selectedToggleProperty().addListener((o, vorher, jetzt) -> {
            if (jetzt == null) {
                gruppe.selectToggle(vorher); // immer eine Farbe gewählt
                return;
            }
            de.studienplaner.service.AkzentFarbe f = (de.studienplaner.service.AkzentFarbe) jetzt.getUserData();
            einstellungen.datenSetzen(profil.getId(), de.studienplaner.service.AkzentFarbe.EINSTELLUNG, f.name());
            Akzent.anwenden(f);
        });
        return reihe;
    }

    /** Runde 17: Level als kleine Glaskarte unter dem Bild: oben „★ Level n“, darunter der volle Balken, darunter XP links und Rest rechts. */
    static VBox levelBlock(de.studienplaner.service.AccountLevel.Stand s) {
        Label titel = new Label(de.studienplaner.service.MotivationText.level(s.level()));
        titel.getStyleClass().add("level-karte-titel");
        javafx.scene.control.ProgressBar balken = new javafx.scene.control.ProgressBar(s.anteil());
        balken.setMaxWidth(Double.MAX_VALUE);
        balken.getStyleClass().add("fortschritt-tuerkis");
        Label xp = new Label(de.studienplaner.service.MotivationText.levelXp(s));
        Label rest = new Label(de.studienplaner.service.MotivationText.levelRest(s));
        xp.getStyleClass().add("level-fortschritt");
        rest.getStyleClass().add("level-fortschritt");
        xp.setMinWidth(Region.USE_PREF_SIZE);
        rest.setMinWidth(Region.USE_PREF_SIZE);
        Region luecke = new Region();
        HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        VBox block = new VBox(8, titel, new VBox(4, balken, new HBox(8, xp, luecke, rest)));
        block.setAlignment(Pos.CENTER);
        block.getStyleClass().addAll("glas-karte", "level-karte");
        javafx.scene.control.Tooltip.install(block, TooltipFabrik.neu(de.studienplaner.service.MotivationText.levelTooltip(s)));
        return block;
    }

    /**
     * Runde 10 (1.1): Der Dialog öffnet erst nach dem Mausereignis (nicht mitten in mouseReleased des Knopfes) und höchstens einmal
     * gleichzeitig. Vorher konnte das Loslassen nach „Abbrechen“ den Knopf erneut auslösen, der zweite Dialog stand hinter dem Fenster.
     */
    private void bildWaehlen() {
        if (waehlt) {
            return;
        }
        waehlt = true;
        Platform.runLater(() -> {
            try {
                dateiWahl.get().ifPresent(this::bildLesen);
            } finally {
                waehlt = false;
            }
        });
    }

    /** Runde 10 (4.2): nach der Dateiwahl das Fenster „Bild anpassen“; erst „Übernehmen“ ändert das Bild. */
    private void anpassen(byte[] datei) {
        try {
            BildZuschnittFenster.zeigen(getScene() == null ? null : getScene().getWindow(), datei, png -> {
                bild = png;
                aktualisieren();
            });
        } catch (IllegalArgumentException keinBild) {
            FehlerKonzept.amKnopf(keinBild.getMessage(), speichern);
        }
    }

    private Optional<Path> dateiDialog() {
        FileChooser wahl = new FileChooser();
        wahl.setTitle(Sprache.t("Profilbild wählen", "Choose profile picture"));
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(Sprache.t("Bild", "Image"),"*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
        File datei = wahl.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        return Optional.ofNullable(datei).map(File::toPath);
    }

    private void bildLesen(Path datei) {
        try {
            anpassen(Files.readAllBytes(datei));
        } catch (java.io.IOException nichtLesbar) {
            FehlerKonzept.amKnopf(Sprache.t("Die Datei ließ sich nicht lesen.", "The file could not be read."), speichern);
        }
    }

    void dateiWahlSetzen(Supplier<Optional<Path>> wahl) {
        dateiWahl = wahl;
    }

    Button bildKnopfFuerTest() {
        return bildKnopf;
    }

    AvatarKreis kreisFuerTest() {
        return kreis;
    }

    /** Ein neues Bild (Datei-Inhalt): zugeschnitten und verkleinert; ein unlesbares Bild nennt den Grund am Knopf. */
    void bildSetzen(byte[] datei) {
        try {
            bild = ProfilBild.aufbereiten(datei);
            aktualisieren();
        } catch (IllegalArgumentException keinBild) {
            FehlerKonzept.amKnopf(keinBild.getMessage(), speichern);
        }
    }

    private void bereicheSpeichern(Set<String> gewaehlt) {
        try {
            for (AppBereich b : BereicheAbschnitt.mitUnterbereichen()) {
                if (gewaehlt.contains(b.schluessel())) {
                    AppBereiche.ausSetzen(einstellungen.bereichSetzen(profil.getId(), b.schluessel(), true));
                }
            }
            for (AppBereich b : BereicheAbschnitt.mitUnterbereichen()) {
                if (!gewaehlt.contains(b.schluessel())) {
                    AppBereiche.ausSetzen(einstellungen.bereichSetzen(profil.getId(), b.schluessel(), false));
                }
            }
            bereicheGeaendert.accept(de.studienplaner.service.ProfilText.BEREICHE_GESPEICHERT);
        } catch (IllegalArgumentException gesperrt) {
            FehlerKonzept.amKnopf(gesperrt.getMessage(), speichern);
        }
    }

    private void aktualisieren() {
        kreis.setzen(name.getText(), farbe.gewaehlt(), bild);
        Formularbausteine.sichtbar(bildEntfernen, bild != null);
        speichern.setFehler(name.getText().isBlank() ? Sprache.t("Gib deinen Namen ein.", "Enter your name.") : null);
    }

    private String stand() {
        return name.getText() + "|" + farbe.gewaehlt() + "|" + (bild == null ? 0 : Arrays.hashCode(bild));
    }

    boolean hatAenderungen() {
        return !Objects.equals(stand(), ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        try {
            profil = studiengaenge.profilSetzen(profil.getId(), name.getText(), farbe.gewaehlt(), bild);
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        ausgang = stand();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.ProfilText.GESPEICHERT); // P6: dieselbe Meldung wie im Profilformular
        gespeichert.accept(profil);
        return true;
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> ausgang = stand()).weiter();
    }
}
