package de.studienplaner.ui;

import de.studienplaner.service.EinleseZustand;
import de.studienplaner.service.HandbuchErgebnis;
import de.studienplaner.service.HandbuchParser;
import de.studienplaner.service.HandbuchTextQuelle;
import de.studienplaner.service.ErsetzenFolgen;
import de.studienplaner.service.ImportErgaenzen;
import de.studienplaner.service.ImportErgebnis;
import de.studienplaner.service.ImportFehler;
import de.studienplaner.service.ImportPaket;
import de.studienplaner.service.ImportSitzung;
import de.studienplaner.service.ImportSitzung.Schritt;
import de.studienplaner.service.ImportSitzung.Stand;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.ImportZiel;
import de.studienplaner.service.ImportVorschau;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.LeistungskontoErgebnis;
import de.studienplaner.service.LeistungskontoParser;
import de.studienplaner.service.ProfilEingabe;
import de.studienplaner.service.ProfilKurz;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Der Ablauf "Aus Stine importieren" (eigene Seite unter den Einstellungen): 1 Modulhandbuch (Pflicht), 2 Leistungskonto
 * (freiwillig), 3 Ziel, 4 Vorschau ({@link ImportVorschauAnsicht}) mit der Aktion "Importieren". Alles, was der Nutzer eingibt und
 * was gelesen wurde, hält die {@link ImportSitzung} im Speicher; die Schritte oben sind klickbar, sobald sie erreichbar sind, und
 * jeder Fuß hat "Zurück" links und "Weiter" rechts. Text und PDF werden im Hintergrund gelesen ({@link HintergrundArbeit}), Fehler
 * stehen in einfachen Worten im Schritt und im Meldungs-Overlay. Die Seite hält ihren Zustand nur im Speicher; ein erneuter Aufruf
 * beginnt leer. Mit Eingaben fragt das Verlassen über den {@link AenderungenDialog}.
 */
final class ImportAblauf extends BorderPane implements Verlassbar, de.studienplaner.service.EntwurfAblauf {

    /** Wartezeit nach dem letzten Einfügen oder Tippen, bevor das Leistungskonto gelesen wird. */
    private static final long ENTPRELLEN_MS = 400;

    /** Alles, was ein Fenster oder das System braucht; in Tests ersetzbar. */
    interface Dialoge {
        boolean bestaetigen(String titel, String text, String ja);

        boolean oeffnen(String titel, String frage);

        File pdfWaehlen(Window fenster);

        String zwischenablage();
    }

    /** Was der Schritt Ziel und der Import von den Services brauchen (in Tests ersetzbar). */
    interface Ziele {
        /** Die Profile, in die man importieren kann. */
        List<ProfilKurz> profile();

        ImportErgebnis importieren(ImportPaket paket, ImportZiel ziel);

        /** Beim Ergänzen: was neu ist, ergänzt wird und schon da ist. */
        ImportErgaenzen.Plan plan(ImportPaket paket, Long profilId);

        /** Beim Ersetzen: was gelöscht wird. */
        ErsetzenFolgen folgen(Long profilId);

        /** Hat das Profil schon Bereiche mit nötigen LP? (dann steht beim Ergänzen ein Hinweis) */
        boolean hatBereichsLp(Long profilId);
    }

    static Dialoge echteDialoge() {
        return new Dialoge() {
            @Override
            public boolean bestaetigen(String titel, String text, String ja) {
                return Formularbausteine.bestaetigen(titel, text, ja);
            }

            @Override
            public boolean oeffnen(String titel, String frage) {
                return Formularbausteine.bestaetigen(frage, titel, ImportText.OEFFNEN, ImportText.SPAETER); // Runde 13c: die Frage ist der Titel
            }

            @Override
            public File pdfWaehlen(Window fenster) {
                FileChooser wahl = new FileChooser();
                wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(ImportText.PDF_FILTER, "*.pdf"));
                return wahl.showOpenDialog(fenster);
            }

            @Override
            public String zwischenablage() {
                return Clipboard.getSystemClipboard().getString();
            }
        };
    }

    private final BiFunction<ImportPaket, ProfilEingabe, ImportErgebnis> importieren;
    private final Consumer<ProfilEingabe> profilPruefen;
    private final Consumer<Long> profilOeffnen;
    private final Runnable zurueck;
    private final Executor executor;
    private final Dialoge dialoge;
    private final ImportSitzung sitzung = new ImportSitzung();
    private Ziele ziele;
    private Long aktuellesProfilId;
    private boolean nurAktuelles;
    private Leistungseinheit.Bezeichnung einheitVorher;

    private final SchrittAnzeige schrittAnzeige = new SchrittAnzeige(Schritt.values().length, i -> gehe(Schritt.values()[i]));
    private final Label arbeitZeile = new Label(ImportText.WIRD_GELESEN);
    private final TextArea kontoText = new TextArea();
    private final Label kontoStatus = new Label();
    private final Label dateiName = new Label(ImportText.KEINE_DATEI);
    private final EinleseZustand handbuchZustand;
    private final EinleseZustand kontoZustand;
    private final StatusKarte handbuchKarte;
    private final StatusKarte kontoKarte;
    private final PauseTransition entprellen;
    private Formularbausteine.GrundKnopf handbuchWeiter;
    private Formularbausteine.GrundKnopf kontoWeiter;
    private LeistungskontoErgebnis konto;
    private Button einfuegen;
    private Button zuruecksetzen;
    private Button pdfWaehlen;
    private File pdf;
    private int kontoLauf;
    private javafx.concurrent.Task<?> kontoTask;
    private javafx.concurrent.Task<?> handbuchTask;
    private HandbuchErgebnis handbuch;
    private ImportVorschauAnsicht vorschauSeite;
    private BorderPane profilSeite;
    private ProfilFormular profilFormular;
    private ProfilEingabe profilEntwurf;
    private ImportFuss.Knoepfe aktuellerFuss;
    private boolean laeuft;
    private boolean beendet;
    // Zwischenspeichern: null = ohne Entwürfe (Tests); der Text des zuletzt gespeicherten oder geöffneten Stands
    private EntwurfSteuerung entwurfSteuerung;
    private String gespeicherterStand = "";

    /**
     * @param importieren         legt das Profil mit den bestätigten Angaben an (ImportService, läuft im Hintergrund)
     * @param profilOeffnen       wechselt zum neuen Profil (Profilmenü)
     * @param zurueck             dorthin, woher der Ablauf gestartet wurde (in der App: die Einstellungen)
     * @param profilPruefen        prüft die Angaben im Schritt "Ziel" mit den Regeln des Profilservices (wirft mit Klartext)
     */
    ImportAblauf(BiFunction<ImportPaket, ProfilEingabe, ImportErgebnis> importieren, Consumer<Long> profilOeffnen,
                 Runnable zurueck, Executor executor, Dialoge dialoge, Consumer<ProfilEingabe> profilPruefen) {
        this(importieren, profilOeffnen, zurueck, executor, dialoge, profilPruefen, System::currentTimeMillis, ENTPRELLEN_MS);
    }

    /** Mit eigener Uhr und Wartezeit nach dem Tippen (Tests). */
    ImportAblauf(BiFunction<ImportPaket, ProfilEingabe, ImportErgebnis> importieren, Consumer<Long> profilOeffnen,
                 Runnable zurueck, Executor executor, Dialoge dialoge, Consumer<ProfilEingabe> profilPruefen, LongSupplier uhr,
                 long entprellMs) {
        this(importieren, profilOeffnen, zurueck, executor, dialoge, profilPruefen, uhr, entprellMs, EinleseZustand.WACHHUND_MS);
    }

    /** Wie oben mit eigener Wachhund-Zeit. */
    ImportAblauf(BiFunction<ImportPaket, ProfilEingabe, ImportErgebnis> importieren, Consumer<Long> profilOeffnen,
                 Runnable zurueck, Executor executor, Dialoge dialoge, Consumer<ProfilEingabe> profilPruefen, LongSupplier uhr,
                 long entprellMs, long wachhundMs) {
        this.importieren = importieren;
        // Ohne Dienste (Tests, einfacher Aufruf) gibt es nur das neue Profil.
        this.ziele = new Ziele() {
            @Override
            public List<ProfilKurz> profile() {
                return List.of();
            }

            @Override
            public ImportErgebnis importieren(ImportPaket paket, ImportZiel ziel) {
                return importieren.apply(paket, ziel.neuesProfil());
            }

            @Override
            public ImportErgaenzen.Plan plan(ImportPaket paket, Long profilId) {
                throw new IllegalStateException();
            }

            @Override
            public ErsetzenFolgen folgen(Long profilId) {
                throw new IllegalStateException();
            }

            @Override
            public boolean hatBereichsLp(Long profilId) {
                return false;
            }
        };
        this.profilPruefen = profilPruefen;
        this.profilOeffnen = profilOeffnen;
        this.zurueck = zurueck;
        this.executor = executor;
        this.dialoge = dialoge;
        this.handbuchZustand = new EinleseZustand(uhr, wachhundMs);
        this.kontoZustand = new EinleseZustand(uhr, wachhundMs);
        this.handbuchKarte = new StatusKarte(handbuchZustand, ImportText.HANDBUCH_FEHLER_TIPP);
        this.kontoKarte = new StatusKarte(kontoZustand, ImportText.KONTO_FEHLER_TIPP);
        this.entprellen = new PauseTransition(Duration.millis(entprellMs));
        handbuchKarte.beiAenderung(() -> {
            handbuchWeiterAktualisieren();
            abbrechenWennZuLang(handbuchZustand, handbuchTask);
            sitzungAbgleichen();
        });
        kontoKarte.beiAenderung(() -> {
            kontoWeiterAktualisieren();
            abbrechenWennZuLang(kontoZustand, kontoTask);
            sitzungAbgleichen();
        });
        handbuchKarte.erneutBei(() -> {
            if (pdf != null) {
                pdfSetzen(pdf);
            }
        });
        kontoKarte.erneutBei(this::kontoTextGeaendert);
        entprellen.setOnFinished(e -> kontoLesen());
        kontoText.textProperty().addListener((o, alt, neu) -> kontoTextGeaendert());
        getStyleClass().add("import-seite");
        // Der Import legt ein neues Profil mit der Standardbezeichnung an: Alle Texte hier nennen die Punkte so (nicht so, wie das
        // gerade offene Profil sie nennt). Beim Verlassen der Seite gilt wieder die Bezeichnung von vorher.
        Leistungseinheit.Bezeichnung vorher = Leistungseinheit.aktuell();
        einheitVorher = vorher;
        Leistungseinheit.zuruecksetzen();
        parentProperty().addListener((o, alt, neu) -> {
            if (neu == null && alt != null) {
                Leistungseinheit.setzen(vorher);
            }
        });

        arbeitZeile.getStyleClass().add("optionen-erklaerung");
        arbeitZeile.setVisible(false);
        arbeitZeile.setManaged(false);
        arbeitZeile.setPadding(new Insets(4, 15, 0, 15));
        setTop(new VBox(schrittAnzeige, arbeitZeile));
        kontoText.setWrapText(true);
        kontoStatus.getStyleClass().add("import-fehler");
        anzeigen(Schritt.HANDBUCH, schrittHandbuch());
    }

    /**
     * Setzt die Dienste für das Ziel und die Standardwahl je Einstieg: Aus den Einstellungen gilt "In ein bestehendes Profil
     * importieren" mit dem aktuellen Profil, sonst "Neues Profil anlegen". Runde 11 (Befund 10): Die App hat nur noch den Einstieg
     * aus den Einstellungen; der Weg "neues Profil" bleibt nur für die Tests des Ablaufs (Entscheidung des Besitzers).
     */
    void zielSetzen(Ziele ziele, Long aktuellesProfilId, boolean ausOptionen) {
        this.ziele = ziele;
        this.aktuellesProfilId = aktuellesProfilId;
        // Runde 10 (Prüfung 26.11.): Aus den Einstellungen geht der Import immer in das offene Profil; zu wählen gibt es kein Ziel.
        this.nurAktuelles = ausOptionen && aktuellesProfilId != null;
        if (nurAktuelles) {
            Leistungseinheit.setzen(einheitVorher); // ins offene Profil: dessen Bezeichnung der Punkte gilt (LP gilt nur fürs neue Profil)
        }
        List<ProfilKurz> profile = ziele.profile();
        Long start = aktuellesProfilId != null ? aktuellesProfilId : profile.isEmpty() ? null : profile.get(0).id();
        boolean bestehend = ausOptionen && aktuellesProfilId != null;
        sitzung.zielWahl(bestehend ? ImportZiel.Art.BESTEHENDES_PROFIL : ImportZiel.Art.NEUES_PROFIL, start, ImportZiel.Modus.ERGAENZEN);
    }

    // ---------------------------------------------------------------- Schritte

    /** Zeigt den Inhalt eines Schritts und passt die Schrittanzeige an. */
    private void anzeigen(Schritt schritt, Node inhalt) {
        sitzung.wechseln(schritt);
        setCenter(inhalt);
        inhalt.setDisable(laeuft);
        schrittAnzeigeAktualisieren();
    }

    /** Haken für fertige Schritte, der aktuelle hervorgehoben, nicht erreichbare grau mit dem Grund als Tooltip. */
    private void schrittAnzeigeAktualisieren() {
        schrittAnzeige.aktualisieren(sitzung.aktuell().ordinal(), i -> sitzung.fertig(Schritt.values()[i]),
                i -> sitzung.sperrGrund(Schritt.values()[i]), ImportText::schrittText);
    }

    /** Ein Klick auf einen Schritt (oder "Weiter"/"Zurück"): wechselt nur, wenn er erreichbar ist; ändert nie Daten. */
    private void gehe(Schritt ziel) {
        if (laeuft || ziel == sitzung.aktuell() || !sitzung.erreichbar(ziel)) {
            return;
        }
        if (sitzung.aktuell() == Schritt.ZIEL && profilFormular != null) {
            ProfilEingabe entwurf = profilFormular.entwurf();
            if (entwurf != null) {
                profilEntwurf = entwurf;
            }
        }
        // Ziel und Vorschau brauchen die berechnete Vorschau (die Profilangaben schlägt sie vor); sie ist schnell fertig.
        if ((ziel == Schritt.ZIEL || ziel == Schritt.VORSCHAU) && sitzung.vorschau() == null) {
            vorschauBauen(() -> seiteZeigen(ziel));
        } else {
            seiteZeigen(ziel);
        }
    }

    private void seiteZeigen(Schritt ziel) {
        switch (ziel) {
            case HANDBUCH -> anzeigen(ziel, schrittHandbuch());
            case KONTO -> anzeigen(ziel, schrittKonto());
            case ZIEL -> anzeigen(ziel, schrittZiel());
            case VORSCHAU -> {
                ImportZiel gewaehlt = sitzung.ziel();
                vorschauSeite = new ImportVorschauAnsicht(sitzung.vorschau(), sitzung.auswahl(), this::vorschauImport,
                        () -> gehe(Schritt.ZIEL), this::abbrechen,
                        gewaehlt != null && gewaehlt.ergaenzt() ? paket -> ziele.plan(paket, gewaehlt.profilId()) : null);
                if (gewaehlt != null && !gewaehlt.istNeu()) {
                    vorschauSeite.satzSetzen(gewaehlt.ersetzt() ? ImportText.SEITE_SATZ_ERSETZEN : ImportText.SEITE_SATZ_ERGAENZEN);
                }
                anzeigen(ziel, vorschauSeite);
            }
        }
    }

    private void abbrechen() {
        zurueck.run();
    }

    private static Label text(String text, String stil) {
        Label label = new Label(text);
        label.getStyleClass().add(stil);
        label.setWrapText(true);
        label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        return label;
    }

    private BorderPane seite(VBox inhalt, ImportFuss.Knoepfe fuss) {
        aktuellerFuss = fuss;
        inhalt.setPadding(new Insets(15));
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(fuss.fuss());
        return seite;
    }

    private Node schrittHandbuch() {
        pdfWaehlen = new Button(ImportText.PDF_WAEHLEN);
        pdfWaehlen.setOnAction(event -> {
            File gewaehlt = dialoge.pdfWaehlen(getScene() == null ? null : getScene().getWindow());
            if (gewaehlt != null) {
                pdfSetzen(gewaehlt);
            }
        });
        HBox wahl = new HBox(10, pdfWaehlen, dateiName);
        wahl.setAlignment(Pos.CENTER_LEFT);

        ImportFuss.Knoepfe fuss = ImportFuss.bauen(ImportText.WEITER, null, () -> gehe(Schritt.KONTO), this::abbrechen);
        handbuchWeiter = fuss.weiter();
        handbuchWeiterAktualisieren();

        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.HANDBUCH_TITEL), text(ImportText.HANDBUCH_ANLEITUNG,
                "optionen-erklaerung"), wahl, StineHilfe.link(StineHilfe.HANDBUCH_GIF, ImportText.HILFE_HANDBUCH_SCHRITTE),
                handbuchKarte, text(ImportText.DATENSCHUTZ, "optionen-erklaerung"));
        return seite(inhalt, fuss);
    }

    private Node schrittKonto() {
        // Einfügen und Leeren gehen über die Editierung des Textfelds (markieren und ersetzen), nicht über setText: Nur so
        // bleibt der Verlauf erhalten und Strg + Z holt den Text zurück.
        einfuegen = new Button(ImportText.ZWISCHENABLAGE);
        einfuegen.setOnAction(event -> {
            String inhalt = dialoge.zwischenablage();
            if (inhalt == null || inhalt.isBlank()) {
                fehler(kontoStatus, ImportText.ZWISCHENABLAGE_LEER, einfuegen);
            } else {
                kontoStatus.setText("");
                kontoText.selectAll();
                kontoText.replaceSelection(inhalt);
            }
        });
        zuruecksetzen = new Button(ImportText.ZURUECKSETZEN);
        zuruecksetzen.setTooltip(TooltipFabrik.geteilt(ImportText.ZURUECKSETZEN_TIPP));
        zuruecksetzen.setOnAction(event -> {
            kontoStatus.setText("");
            kontoText.selectAll();
            kontoText.replaceSelection("");
        });
        HBox textKnoepfe = new HBox(8, einfuegen, zuruecksetzen);

        ImportFuss.Knoepfe fuss = ImportFuss.bauen(ImportText.WEITER, () -> {
            kontoStatus.setText("");
            gehe(Schritt.HANDBUCH);
        }, () -> gehe(Schritt.ZIEL), this::abbrechen);
        kontoWeiter = fuss.weiter();
        kontoWeiterAktualisieren();

        VBox.setVgrow(kontoText, Priority.ALWAYS);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.KONTO_TITEL), text(ImportText.KONTO_OPTIONAL,
                "optionen-erklaerung"), text(ImportText.kontoAnleitung(), "optionen-erklaerung"),
                StineHilfe.link(StineHilfe.KONTO_GIF, ImportText.HILFE_KONTO_SCHRITTE), kontoText, textKnoepfe, kontoKarte, kontoStatus);
        return seite(inhalt, fuss);
    }

    private ImportFuss.Knoepfe zielFuss;
    private RadioButton zielNeuWahl;
    private RadioButton zielBestehendWahl;
    private ComboBox<ProfilKurz> zielProfilWahl;
    private RadioButton zielErsetzenWahl;
    private RadioButton zielErgaenzenWahl;
    private Label zielBereicheHinweis;

    /**
     * Schritt 3: Wohin geht der Import? Zwei Karten: ein NEUES Profil (dasselbe Formular wie beim manuellen Anlegen, vorbelegt) oder ein
     * BESTEHENDES Profil, dort mit "Bisherige Studiumsdaten ersetzen" oder "Mit den Daten ergänzen" (Standard).
     */
    private Node schrittZiel() {
        List<ProfilKurz> profile = nurAktuelles ? ziele.profile().stream().filter(p -> p.id().equals(aktuellesProfilId)).toList()
                : ziele.profile();
        ProfilEingabe vorbelegung = profilEntwurf != null ? profilEntwurf : sitzung.profil() != null ? sitzung.profil()
                : sitzung.vorschau().paket(sitzung.auswahl()).profilVorschlag();
        profilFormular = new ProfilFormular(profilPruefen, vorbelegung, sitzung::profil, () -> { });
        ImportFuss.Knoepfe fuss = ImportFuss.bauen(ImportText.WEITER, () -> gehe(Schritt.KONTO), this::zielWeiter, this::abbrechen);
        zielFuss = fuss;

        ToggleGroup art = new ToggleGroup();
        zielNeuWahl = new RadioButton(ImportText.ZIEL_NEU);
        zielNeuWahl.setToggleGroup(art);
        zielBestehendWahl = new RadioButton(ImportText.ZIEL_BESTEHEND);
        zielBestehendWahl.setToggleGroup(art);
        if (profile.isEmpty()) {
            zielBestehendWahl.setDisable(true);
            zielBestehendWahl.setTooltip(TooltipFabrik.geteilt(ImportText.ZIEL_KEIN_PROFIL));
        }

        VBox neuInhalt = new VBox(10, text(ImportText.PROFIL_ANLEITUNG, "optionen-erklaerung"), profilFormular);
        neuInhalt.setMaxWidth(420);
        VBox karteNeu = new VBox(10, zielNeuWahl, neuInhalt);
        karteNeu.getStyleClass().addAll("karte", "import-ziel-karte");

        zielProfilWahl = new ComboBox<>();
        zielProfilWahl.getItems().addAll(profile);
        profile.stream().filter(p -> p.id().equals(sitzung.zielProfilId())).findFirst().ifPresent(zielProfilWahl::setValue);
        zielProfilWahl.setPrefWidth(280);
        ToggleGroup modus = new ToggleGroup();
        zielErgaenzenWahl = new RadioButton(ImportText.ZIEL_ERGAENZEN);
        zielErgaenzenWahl.setToggleGroup(modus);
        zielErsetzenWahl = new RadioButton(ImportText.ZIEL_ERSETZEN);
        zielErsetzenWahl.setToggleGroup(modus);
        VBox ersetzenBox = new VBox(2, zielErsetzenWahl, satzUnter(ImportText.ZIEL_ERSETZEN_SATZ));
        VBox ergaenzenBox = new VBox(2, zielErgaenzenWahl, satzUnter(ImportText.ZIEL_ERGAENZEN_SATZ));
        // Beim Ergänzen: Hat das Profil schon Bereiche mit nötigen LP, steht ein Satz, was bei Abweichungen zu tun ist.
        zielBereicheHinweis = text(ImportText.zielBereicheHinweis(),"optionen-erklaerung");
        Node profilFeld = KalenderFormular.feld(ImportText.ZIEL_PROFIL, zielProfilWahl);
        // Runde 12 (R10-4): ein Profil ohne Studiumsdaten bekommt statt der Wahl nur „Neu hinzufügen“ (importiert wird wie beim Ergänzen)
        Label neuHinzuTitel = new Label(ImportText.ZIEL_NEU_HINZU);
        VBox neuHinzuBox = new VBox(2, neuHinzuTitel, text(ImportText.ZIEL_NEU_HINZU_SATZ, "optionen-erklaerung"));
        VBox bestehendInhalt = new VBox(10, profilFeld, ergaenzenBox, ersetzenBox, neuHinzuBox, zielBereicheHinweis);
        VBox karteBestehend = new VBox(10, zielBestehendWahl, bestehendInhalt);
        karteBestehend.getStyleClass().addAll("karte", "import-ziel-karte");
        if (nurAktuelles) {
            // Nur das offene Profil: kein neues Profil, keine Profilwahl, nur Ergänzen oder Ersetzen.
            for (Node weg : List.of(karteNeu, zielBestehendWahl, profilFeld)) {
                weg.setVisible(false);
                weg.setManaged(false);
            }
            String name = profile.isEmpty() ? "" : profile.get(0).name();
            bestehendInhalt.getChildren().add(0, text(ImportText.zielAktuell(name), "optionen-erklaerung"));
        }

        boolean bestehend = sitzung.zielArt() == ImportZiel.Art.BESTEHENDES_PROFIL && !profile.isEmpty();
        zielNeuWahl.setSelected(!bestehend);
        zielBestehendWahl.setSelected(bestehend);
        (sitzung.modus() == ImportZiel.Modus.ERSETZEN ? zielErsetzenWahl : zielErgaenzenWahl).setSelected(true);

        Runnable abgleichen = () -> {
            boolean b = zielBestehendWahl.isSelected();
            neuInhalt.setVisible(!b);
            neuInhalt.setManaged(!b);
            bestehendInhalt.setVisible(b);
            bestehendInhalt.setManaged(b);
            karteNeu.getStyleClass().remove("import-ziel-aktiv");
            karteBestehend.getStyleClass().remove("import-ziel-aktiv");
            (b ? karteBestehend : karteNeu).getStyleClass().add("import-ziel-aktiv");
            ProfilKurz gewaehlt = zielProfilWahl.getValue();
            boolean leer = b && gewaehlt != null && ziele.folgen(gewaehlt.id()).leer();
            if (leer && !zielErgaenzenWahl.isSelected()) {
                zielErgaenzenWahl.setSelected(true); // löst abgleichen erneut aus
                return;
            }
            Formularbausteine.sichtbar(ergaenzenBox, !leer);
            Formularbausteine.sichtbar(ersetzenBox, !leer);
            Formularbausteine.sichtbar(neuHinzuBox, leer);
            boolean hinweisZeigen = b && zielErgaenzenWahl.isSelected() && gewaehlt != null && ziele.hatBereichsLp(gewaehlt.id());
            zielBereicheHinweis.setVisible(hinweisZeigen);
            zielBereicheHinweis.setManaged(hinweisZeigen);
            sitzung.zielWahl(b ? ImportZiel.Art.BESTEHENDES_PROFIL : ImportZiel.Art.NEUES_PROFIL,
                    gewaehlt == null ? sitzung.zielProfilId() : gewaehlt.id(),
                    zielErsetzenWahl.isSelected() ? ImportZiel.Modus.ERSETZEN : ImportZiel.Modus.ERGAENZEN);
            zielWeiterAktualisieren();
        };
        art.selectedToggleProperty().addListener((o, alt, neuWahl) -> abgleichen.run());
        modus.selectedToggleProperty().addListener((o, alt, neuWahl) -> abgleichen.run());
        zielProfilWahl.valueProperty().addListener((o, alt, neuWert) -> abgleichen.run());
        profilFormular.beiFreigabe(this::zielWeiterAktualisieren);
        abgleichen.run();

        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(nurAktuelles ? ImportText.ZIEL_TITEL_AKTUELL : ImportText.ZIEL_TITEL),
                karteNeu, karteBestehend);
        inhalt.setMaxWidth(520);
        inhalt.setPadding(new Insets(15));
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(inhalt);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().addAll("panel-scroll", Leerklick.INHALTSFELD);
        BorderPane seite = new BorderPane(scroll);
        seite.setBottom(fuss.fuss());
        profilSeite = seite;
        aktuellerFuss = fuss;
        return seite;
    }

    private static Label satzUnter(String satz) {
        Label label = text(satz, "optionen-erklaerung");
        label.setPadding(new Insets(0, 0, 0, 24));
        return label;
    }

    /** "Weiter" im Ziel: beim neuen Profil gelten die Pflichtfelder des Formulars, beim bestehenden muss ein Profil gewählt sein. */
    private void zielWeiterAktualisieren() {
        if (zielFuss == null || zielBestehendWahl == null) {
            return;
        }
        String grund = zielBestehendWahl.isSelected() ? (zielProfilWahl.getValue() == null ? ImportText.ZIEL_KEIN_PROFIL : null)
                : profilFormular.importGrund();
        ImportFuss.weiterSetzen(zielFuss.weiter(), grund);
    }

    /** "Weiter" im Schritt Ziel: bestätigt die Wahl (neues Profil: nach der Prüfung durch den Profilservice), dann die Vorschau. */
    private void zielWeiter() {
        if (sitzung.zielArt() == ImportZiel.Art.NEUES_PROFIL) {
            if (!profilFormular.importWeitergeben()) {
                return;
            }
            profilEntwurf = null;
        } else {
            sitzung.bestehendBestaetigen();
        }
        gehe(Schritt.VORSCHAU);
    }

    private void handbuchWeiterAktualisieren() {
        if (handbuchWeiter == null) {
            return;
        }
        String grund = null;
        if (pdf == null && handbuch == null) {
            grund = ImportText.HANDBUCH_WEITER_GRUND;
        } else if (handbuchZustand.art() == EinleseZustand.Art.LAEDT) {
            grund = ImportText.HANDBUCH_LIEST_GRUND;
        } else if (handbuchZustand.art() == EinleseZustand.Art.FEHLER) {
            grund = ImportText.HANDBUCH_FEHLER_GRUND;
        }
        ImportFuss.weiterSetzen(handbuchWeiter, grund);
    }

    /** Ohne Text heißt der Knopf "Überspringen" (das Leistungskonto ist freiwillig); beim Lesen und bei einem Fehler ist er gesperrt. */
    private void kontoWeiterAktualisieren() {
        if (kontoWeiter == null) {
            return;
        }
        EinleseZustand.Art art = kontoZustand.art();
        String grund = art == EinleseZustand.Art.LAEDT ? ImportText.KONTO_LIEST_GRUND
                : art == EinleseZustand.Art.FEHLER ? ImportText.KONTO_FEHLER_GRUND : null;
        kontoWeiter.knopf().setText(art == EinleseZustand.Art.LEER ? ImportText.UEBERSPRINGEN : ImportText.WEITER);
        ImportFuss.weiterSetzen(kontoWeiter, grund);
    }

    private static Stand stand(EinleseZustand.Art art) {
        return switch (art) {
            case LEER -> Stand.OFFEN;
            case LAEDT -> Stand.LAEDT;
            case FERTIG -> Stand.FERTIG;
            case FEHLER -> Stand.FEHLER;
        };
    }

    /** Gleicht die Sitzung mit dem ab, was die Karten gerade zeigen (Ergebnisse, Laden, Fehler). */
    private void sitzungAbgleichen() {
        sitzung.handbuch(pdf != null || handbuch != null, stand(handbuchZustand.art()), handbuch);
        sitzung.konto(kontoText.getText() != null && !kontoText.getText().isBlank() || konto != null, stand(kontoZustand.art()), konto);
        schrittAnzeigeAktualisieren();
    }

    /** Die Datei ist gewählt: Das Lesen beginnt sofort im Hintergrund. */
    private void pdfSetzen(File datei) {
        pdf = datei;
        handbuch = null;
        dateiName.setText(datei == null ? ImportText.KEINE_DATEI : datei.getName());
        if (datei == null) {
            handbuchZustand.leeren();
        } else {
            handbuchLesen(datei, handbuchZustand.starten());
        }
        handbuchKarte.aktualisieren();
        handbuchWeiterAktualisieren();
        sitzungAbgleichen();
    }

    // ---------------------------------------------------------------- Lesen im Hintergrund

    private void beschaeftigt(boolean an) {
        laeuft = an;
        arbeitZeile.setVisible(an);
        arbeitZeile.setManaged(an);
        schrittAnzeige.setDisable(an);
        if (getCenter() != null) {
            getCenter().setDisable(an);
        }
    }

    /** Der Fehler steht am Text des Schritts und als Blase an dem Knopf, der ihn ausgelöst hat (ohne Anker, etwa ohne Fenster: im Statusband). */
    private void fehler(Label status, String text, Node anker) {
        status.setText(text);
        FehlerKonzept.amKnopf(text, anker);
    }

    /** Der Wachhund hat angeschlagen: Die Arbeit im Hintergrund wird abgebrochen (ihr Ergebnis zählt nicht mehr). */
    private static void abbrechenWennZuLang(EinleseZustand zustand, javafx.concurrent.Task<?> task) {
        if (zustand.zuLang() && task != null) {
            task.cancel(true);
        }
    }

    private void handbuchLesen(File datei, int lauf) {
        handbuchTask = HintergrundArbeit.starten(executor, () -> HandbuchParser.lesen(HandbuchTextQuelle.seiten(datei.toPath())), gelesen -> {
            if (handbuchZustand.fertig(lauf, ImportText.handbuchGelesen(gelesen.module().size()))) {
                handbuch = gelesen;
            }
            handbuchKarte.aktualisieren();
            handbuchWeiterAktualisieren();
            sitzungAbgleichen();
        }, grund -> {
            handbuchZustand.fehler(lauf, ImportText.dateiFehler(grund));
            handbuchKarte.aktualisieren();
            handbuchWeiterAktualisieren();
            sitzungAbgleichen();
        });
    }

    /** Der Text hat sich geändert: Das Lesen beginnt kurz danach (Entprellung), die Karte zeigt gleich "Wird gelesen". */
    private void kontoTextGeaendert() {
        konto = null;
        kontoStatus.setText("");
        String eingabe = kontoText.getText();
        if (eingabe == null || eingabe.isBlank()) {
            entprellen.stop();
            kontoZustand.leeren();
        } else {
            kontoLauf = kontoZustand.starten();
            entprellen.playFromStart();
        }
        kontoKarte.aktualisieren();
        kontoWeiterAktualisieren();
        sitzungAbgleichen();
    }

    private void kontoLesen() {
        int lauf = kontoLauf;
        String eingabe = kontoText.getText();
        kontoTask = HintergrundArbeit.starten(executor, () -> LeistungskontoParser.lesen(eingabe), gelesen -> {
            List<LeistungskontoErgebnis.Modul> alle = gelesen.bereiche().stream().flatMap(b -> b.module().stream()).toList();
            if (kontoZustand.fertig(lauf, ImportText.kontoGelesen(alle.size(), alle.stream().filter(m -> m.istBestanden()).count()))) {
                konto = gelesen;
            }
            kontoKarte.aktualisieren();
            kontoWeiterAktualisieren();
            sitzungAbgleichen();
        }, grund -> {
            kontoZustand.fehler(lauf, grund instanceof ImportFehler ? grund.getMessage() : ImportText.KONTO_NICHT_GELESEN);
            kontoKarte.aktualisieren();
            kontoWeiterAktualisieren();
            sitzungAbgleichen();
        });
    }

    /** Das Ergebnis des Lesens im Hintergrund: die fertige Vorschau aus Handbuch und (optionalem) Leistungskonto. */
    private record Gelesen(ImportVorschau vorschau) {
    }

    /** Berechnet die Vorschau im Hintergrund; danach läuft {@code danach}. Bei einem Fehler bleibt man im Schritt. */
    private void vorschauBauen(Runnable danach) {
        LeistungskontoErgebnis gelesenesKonto = sitzung.konto();
        HandbuchErgebnis gelesenesHandbuch = sitzung.handbuch();
        beschaeftigt(true);
        HintergrundArbeit.starten(executor, () -> new Gelesen(ImportVorschau.erstellen(gelesenesKonto, gelesenesHandbuch)), gelesen -> {
            beschaeftigt(false);
            sitzung.vorschau(gelesen.vorschau());
            danach.run();
        }, grund -> {
            beschaeftigt(false);
            fehler(kontoStatus, grund instanceof ImportFehler ? grund.getMessage() : ImportText.KONTO_NICHT_GELESEN,
                    kontoWeiter == null ? null : kontoWeiter.knopf());
        });
    }

    // ---------------------------------------------------------------- Import

    private void vorschauImport(ImportPaket paket) {
        importBestaetigen(paket, sitzung.ziel());
    }

    private String profilName(Long id) {
        return ziele.profile().stream().filter(p -> p.id().equals(id)).map(ProfilKurz::name).findFirst().orElse("");
    }

    /** Die Rückfrage vor dem Import: kurz beim neuen Profil und beim Ergänzen, streng (mit Zahlen) beim Ersetzen. */
    private boolean bestaetigt(ImportZiel ziel) {
        if (ziel.ersetzt()) {
            return dialoge.bestaetigen(ImportText.ERSETZEN_TITEL, ImportText.bestaetigenErsetzen(ziele.folgen(ziel.profilId())),
                    ImportText.ERSETZEN);
        }
        String text = ziel.istNeu() ? ImportText.BESTAETIGEN_NEU : ImportText.bestaetigenErgaenzen(profilName(ziel.profilId()));
        return dialoge.bestaetigen(ImportText.BESTAETIGEN_IMPORTIEREN, text, ImportText.IMPORTIEREN);
    }

    private void importBestaetigen(ImportPaket paket, ImportZiel ziel) {
        if (laeuft || ziel == null || !bestaetigt(ziel)) {
            return;
        }
        laeuft = true;
        VBox warten = new VBox(text(ziel.istNeu() ? ImportText.PROFIL_WIRD_ANGELEGT : ImportText.DATEN_WERDEN_IMPORTIERT,
                "import-zusammenfassung"));
        warten.setPadding(new Insets(15));
        setCenter(warten);
        HintergrundArbeit.starten(executor, () -> ziele.importieren(paket, ziel), ergebnis -> {
            laeuft = false;
            beendet = true;
            if (entwurfSteuerung != null) {
                entwurfSteuerung.abgeschlossen(de.studienplaner.service.EntwurfService.Art.IMPORT);
            }
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, ziel.ergaenzt()
                    ? ImportText.erfolgErgaenzt(ergebnis.module(), ergebnis.ergaenzteModule(), ergebnis.profilName())
                    : ImportText.erfolg(ergebnis.module(), ergebnis.profilName()));
            boolean imAktuellenProfil = !ziel.istNeu() && ziel.profilId().equals(aktuellesProfilId);
            if (imAktuellenProfil) {
                zurueck.run(); // man bleibt im Profil; die Seiten laden ihre Daten beim Öffnen neu
            } else if (dialoge.oeffnen(ImportText.OEFFNEN_TITEL,
                    ziel.istNeu() ? ImportText.OEFFNEN_FRAGE : ImportText.OEFFNEN_FRAGE_BESTEHEND)) {
                profilOeffnen.accept(ergebnis.profilId());
            } else {
                zurueck.run();
            }
        }, grund -> {
            laeuft = false;
            setCenter(vorschauSeite);
            // Der Fehler steht als Blase am Knopf "Importieren" der Vorschau, in die man zurückkehrt (erst nach dem Layout der Seite)
            Node anker = vorschauSeite == null ? null : vorschauSeite.importierenKnopf();
            String text = ImportText.importFehler(grund);
            FehlerKonzept.amKnopfNachLayout(text, anker);
        });
    }

    // ---------------------------------------------------------------- Verlassen

    // ---------------------------------------------------------------- Entwurf (Zwischenspeichern und Weitermachen)

    void entwurfSteuerungSetzen(EntwurfSteuerung steuerung) {
        this.entwurfSteuerung = steuerung;
    }

    @Override
    public de.studienplaner.service.EntwurfService.Art art() {
        return de.studienplaner.service.EntwurfService.Art.IMPORT;
    }

    @Override
    public int schritt() {
        return sitzung.aktuell().ordinal();
    }

    @Override
    public int schritteGesamt() {
        return Schritt.values().length;
    }

    @Override
    public String beschreibung() {
        return de.studienplaner.service.EntwurfText.IMPORT_BESCHREIBUNG;
    }

    /** Der ausgewertete Stand als Text (nie der Rohtext); leer, solange noch nichts gelesen ist. */
    @Override
    public String entwurfAlsText() {
        sitzungAbgleichen();
        de.studienplaner.service.ImportEntwurfDaten daten = sitzung.entwurfDaten();
        return daten == null ? "" : de.studienplaner.service.EntwurfJson.schreiben(daten);
    }

    /** Gibt es etwas Neues seit dem Öffnen oder letzten Zwischenspeichern? Ohne gelesenes Handbuch gibt es nichts zu speichern. */
    private boolean entwurfGeaendert() {
        String jetzt = entwurfAlsText();
        return !jetzt.isEmpty() && !jetzt.equals(gespeicherterStand);
    }

    /** Stellt Handbuch, Konto, Ziel und Auswahl wieder her (alles schon gelesen) und geht in den gespeicherten Schritt. */
    @Override
    public void entwurfLaden(String daten, int schritt) {
        de.studienplaner.service.ImportEntwurfDaten d = de.studienplaner.service.EntwurfJson.lesen(daten,
                de.studienplaner.service.ImportEntwurfDaten.class);
        sitzung.wiederherstellen(d);
        handbuch = d.handbuch();
        konto = d.konto();
        dateiName.setText(ImportText.AUS_ENTWURF);
        handbuchZustand.wiederherstellen(ImportText.handbuchGelesen(handbuch.module().size()));
        if (konto == null) {
            kontoZustand.leeren();
        } else {
            List<LeistungskontoErgebnis.Modul> alle = konto.bereiche().stream().flatMap(b -> b.module().stream()).toList();
            kontoZustand.wiederherstellen(ImportText.kontoGelesen(alle.size(), alle.stream().filter(m -> m.istBestanden()).count()));
            kontoText.setPromptText(ImportText.KONTO_AUS_ENTWURF);
        }
        profilEntwurf = d.profil();
        handbuchKarte.aktualisieren();
        kontoKarte.aktualisieren();
        handbuchWeiterAktualisieren();
        kontoWeiterAktualisieren();
        sitzungAbgleichen();
        gespeicherterStand = entwurfAlsText();
        Schritt ziel = Schritt.values()[Math.max(0, Math.min(schritt, Schritt.values().length - 1))];
        while (ziel != Schritt.HANDBUCH && !sitzung.erreichbar(ziel)) {
            ziel = Schritt.values()[ziel.ordinal() - 1];
        }
        if (ziel != Schritt.HANDBUCH) {
            gehe(ziel); // ab "Ziel" wird die Vorschau dabei im Hintergrund neu berechnet
        }
    }

    private boolean hatEingaben() {
        return sitzung.hatEingaben() || kontoText.getText() != null && !kontoText.getText().isBlank() || pdf != null || handbuch != null;
    }

    /** Während des Imports nie; mit Eingaben fragt der Dialog ("Speichern" gibt es hier nicht: die Seite bleibt). */
    @Override
    public boolean verlassenErlaubt() {
        if (laeuft) {
            return false;
        }
        if (beendet || !hatEingaben()) {
            return true;
        }
        boolean weiter;
        if (entwurfSteuerung != null) {
            // "Zwischenspeichern?" statt "Änderungen speichern?": nur bei Änderungen seit dem Öffnen oder letzten Zwischenspeichern
            sitzungAbgleichen();
            weiter = entwurfSteuerung.verlassen(this, entwurfGeaendert(), () -> gespeicherterStand = entwurfAlsText(), () -> { });
        } else {
            // Ohne Entwurf gibt es nichts zu speichern: Hier wird nie still gespeichert, die Frage kommt immer
            weiter = FormularAuswahl.pruefenImmerFragen(true, () -> false, () -> { }).weiter();
        }
        if (weiter) {
            sitzung.zuruecksetzen();
        }
        return weiter;
    }

    // ---------------------------------------------------------------- für Tests

    int schrittFuerTest() { return sitzung.aktuell().ordinal(); }
    ImportSitzung sitzungFuerTest() { return sitzung; }
    void schrittFuerTest(Schritt schritt) { gehe(schritt); }
    void kontoSchrittFuerTest() { anzeigen(Schritt.KONTO, schrittKonto()); }
    TextArea kontoTextFuerTest() { return kontoText; }
    Formularbausteine.GrundKnopf handbuchWeiterFuerTest() { return handbuchWeiter; }
    Formularbausteine.GrundKnopf kontoWeiterFuerTest() { return kontoWeiter; }
    ImportFuss.Knoepfe fussFuerTest() { return aktuellerFuss; }
    Button einfuegenFuerTest() { return einfuegen; }
    Button zuruecksetzenFuerTest() { return zuruecksetzen; }
    Label kontoStatusFuerTest() { return kontoStatus; }
    StatusKarte handbuchKarteFuerTest() { return handbuchKarte; }
    StatusKarte kontoKarteFuerTest() { return kontoKarte; }
    Button pdfWaehlenFuerTest() { return pdfWaehlen; }
    Label dateiNameFuerTest() { return dateiName; }
    List<Button> schrittKnoepfeFuerTest() { return schrittAnzeige.knoepfe(); }
    ImportVorschauAnsicht vorschauFuerTest() { return vorschauSeite; }
    BorderPane profilSeiteFuerTest() { return profilSeite; }
    RadioButton zielNeuFuerTest() { return zielNeuWahl; }
    RadioButton zielBestehendFuerTest() { return zielBestehendWahl; }
    ComboBox<ProfilKurz> zielProfilFuerTest() { return zielProfilWahl; }
    RadioButton zielErsetzenFuerTest() { return zielErsetzenWahl; }
    RadioButton zielErgaenzenFuerTest() { return zielErgaenzenWahl; }
    Label zielBereicheHinweisFuerTest() { return zielBereicheHinweis; }
    ProfilFormular profilFormularFuerTest() { return profilFormular; }
}
