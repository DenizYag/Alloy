package de.studienplaner.ui;

import de.studienplaner.service.EinleseZustand;
import de.studienplaner.service.HandbuchErgebnis;
import de.studienplaner.service.HandbuchParser;
import de.studienplaner.service.HandbuchTextQuelle;
import de.studienplaner.service.ImportErgebnis;
import de.studienplaner.service.ImportFehler;
import de.studienplaner.service.ImportPaket;
import de.studienplaner.service.ImportSitzung;
import de.studienplaner.service.ImportSitzung.Schritt;
import de.studienplaner.service.ImportSitzung.Stand;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.ImportVorschau;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.LeistungskontoErgebnis;
import de.studienplaner.service.LeistungskontoParser;
import de.studienplaner.service.ProfilEingabe;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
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
 * Der Ablauf "Aus Stine importieren" (eigene Seite unter den Allgemeinen Optionen): 1 Modulhandbuch (Pflicht), 2 Leistungskonto
 * (freiwillig), 3 Ziel, 4 Vorschau ({@link ImportVorschauAnsicht}) mit der Aktion "Importieren". Alles, was der Nutzer eingibt und
 * was gelesen wurde, hält die {@link ImportSitzung} im Speicher; die Schritte oben sind klickbar, sobald sie erreichbar sind, und
 * jeder Fuß hat "Zurück" links und "Weiter" rechts. Text und PDF werden im Hintergrund gelesen ({@link HintergrundArbeit}), Fehler
 * stehen in einfachen Worten im Schritt und im Meldungs-Overlay. Die Seite hält ihren Zustand nur im Speicher; ein erneuter Aufruf
 * beginnt leer. Mit Eingaben fragt das Verlassen über den {@link AenderungenDialog}.
 */
final class ImportAblauf extends BorderPane implements Verlassbar {

    /** Wartezeit nach dem letzten Einfügen oder Tippen, bevor das Leistungskonto gelesen wird. */
    private static final long ENTPRELLEN_MS = 400;

    /** Alles, was ein Fenster oder das System braucht; in Tests ersetzbar. */
    interface Dialoge {
        boolean bestaetigen(String titel, String text, String ja);

        boolean oeffnen(String titel, String frage);

        File pdfWaehlen(Window fenster);

        String zwischenablage();
    }

    static Dialoge echteDialoge() {
        return new Dialoge() {
            @Override
            public boolean bestaetigen(String titel, String text, String ja) {
                return Formularbausteine.bestaetigen(titel, text, ja);
            }

            @Override
            public boolean oeffnen(String titel, String frage) {
                return Formularbausteine.bestaetigen(titel, frage, ImportText.OEFFNEN, ImportText.SPAETER);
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

    private final HBox schrittAnzeige = new HBox(6);
    private final List<Button> schrittKnoepfe = new ArrayList<>();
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

    /**
     * @param importieren         legt das Profil mit den bestätigten Angaben an (ImportService, läuft im Hintergrund)
     * @param profilOeffnen       wechselt zum neuen Profil (Profilmenü)
     * @param zurueck             dorthin, woher der Ablauf gestartet wurde (Meine Profile oder die Allgemeinen Optionen)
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
        Leistungseinheit.zuruecksetzen();
        parentProperty().addListener((o, alt, neu) -> {
            if (neu == null && alt != null) {
                Leistungseinheit.setzen(vorher);
            }
        });

        schrittAnzeige.setPadding(new Insets(12, 15, 0, 15));
        for (Schritt schritt : Schritt.values()) {
            Button knopf = new Button();
            knopf.getStyleClass().add("import-schritt");
            knopf.setOnAction(event -> gehe(schritt));
            schrittKnoepfe.add(knopf);
            schrittAnzeige.getChildren().add(knopf);
        }
        arbeitZeile.getStyleClass().add("optionen-erklaerung");
        arbeitZeile.setVisible(false);
        arbeitZeile.setManaged(false);
        arbeitZeile.setPadding(new Insets(4, 15, 0, 15));
        setTop(new VBox(schrittAnzeige, arbeitZeile));
        kontoText.setWrapText(true);
        kontoStatus.getStyleClass().add("import-fehler");
        anzeigen(Schritt.HANDBUCH, schrittHandbuch());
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
        Schritt aktuell = sitzung.aktuell();
        for (Schritt schritt : Schritt.values()) {
            Button knopf = schrittKnoepfe.get(schritt.ordinal());
            boolean istAktuell = schritt == aktuell;
            String grund = istAktuell ? null : sitzung.sperrGrund(schritt);
            knopf.setText(ImportText.schrittText(schritt.ordinal(), !istAktuell && sitzung.fertig(schritt)));
            knopf.getStyleClass().removeAll("import-schritt-aktiv", "import-schritt-fertig", "import-schritt-gesperrt");
            if (istAktuell) {
                knopf.getStyleClass().add("import-schritt-aktiv");
            } else if (grund != null) {
                knopf.getStyleClass().add("import-schritt-gesperrt");
            } else if (sitzung.fertig(schritt)) {
                knopf.getStyleClass().add("import-schritt-fertig");
            }
            // Ein gesperrter Schritt bleibt anklickbar (damit der Tooltip erscheint), der Klick tut aber nichts.
            knopf.setTooltip(grund == null ? null : TooltipFabrik.neu(grund));
        }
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
                vorschauSeite = new ImportVorschauAnsicht(sitzung.vorschau(), sitzung.auswahl(), this::vorschauImport,
                        () -> gehe(Schritt.ZIEL), this::abbrechen);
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
                fehler(kontoStatus, ImportText.ZWISCHENABLAGE_LEER);
            } else {
                kontoStatus.setText("");
                kontoText.selectAll();
                kontoText.replaceSelection(inhalt);
            }
        });
        zuruecksetzen = new Button(ImportText.ZURUECKSETZEN);
        zuruecksetzen.setTooltip(TooltipFabrik.neu(ImportText.ZURUECKSETZEN_TIPP));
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
                "optionen-erklaerung"), text(ImportText.KONTO_ANLEITUNG, "optionen-erklaerung"),
                StineHilfe.link(StineHilfe.KONTO_GIF, ImportText.HILFE_KONTO_SCHRITTE), kontoText, textKnoepfe, kontoKarte, kontoStatus);
        return seite(inhalt, fuss);
    }

    /** Schritt 3: das Profil, das der Import anlegt (dasselbe Formular wie beim manuellen Anlegen, vorbelegt). */
    private Node schrittZiel() {
        ProfilEingabe vorbelegung = profilEntwurf != null ? profilEntwurf : sitzung.profil() != null ? sitzung.profil()
                : sitzung.vorschau().paket(sitzung.auswahl()).profilVorschlag();
        profilFormular = new ProfilFormular(profilPruefen, vorbelegung, sitzung::profil, () -> { });
        ImportFuss.Knoepfe fuss = ImportFuss.bauen(ImportText.WEITER, () -> gehe(Schritt.KONTO), this::zielWeiter, this::abbrechen);
        ProfilFormular formular = profilFormular;
        formular.beiFreigabe(() -> ImportFuss.weiterSetzen(fuss.weiter(), formular.importGrund()));
        ImportFuss.weiterSetzen(fuss.weiter(), formular.importGrund());
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.PROFIL_TITEL),
                text(ImportText.PROFIL_ANLEITUNG, "optionen-erklaerung"), formular);
        inhalt.setMaxWidth(420);
        profilSeite = seite(inhalt, fuss);
        return profilSeite;
    }

    /** "Weiter" im Schritt Ziel: prüft die Angaben (Regeln des Profilservices), bei Erfolg geht es zur Vorschau. */
    private void zielWeiter() {
        if (profilFormular.importWeitergeben()) {
            profilEntwurf = null;
            gehe(Schritt.VORSCHAU);
        }
    }

    private void handbuchWeiterAktualisieren() {
        if (handbuchWeiter == null) {
            return;
        }
        String grund = null;
        if (pdf == null) {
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
        sitzung.handbuch(pdf != null, stand(handbuchZustand.art()), handbuch);
        sitzung.konto(kontoText.getText() != null && !kontoText.getText().isBlank(), stand(kontoZustand.art()), konto);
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

    private void fehler(Label status, String text) {
        status.setText(text);
        Statusband.zeigen(MeldungBox.Typ.FEHLER, text);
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
            fehler(kontoStatus, grund instanceof ImportFehler ? grund.getMessage() : ImportText.KONTO_NICHT_GELESEN);
        });
    }

    // ---------------------------------------------------------------- Import

    private void vorschauImport(ImportPaket paket) {
        importBestaetigen(paket, sitzung.profil());
    }

    private void importBestaetigen(ImportPaket paket, ProfilEingabe eingabe) {
        if (laeuft || !dialoge.bestaetigen(ImportText.BESTAETIGEN_TITEL, ImportText.bestaetigenText(), ImportText.IMPORTIEREN)) {
            return;
        }
        laeuft = true;
        VBox warten = new VBox(text(ImportText.PROFIL_WIRD_ANGELEGT, "import-zusammenfassung"));
        warten.setPadding(new Insets(15));
        setCenter(warten);
        HintergrundArbeit.starten(executor, () -> importieren.apply(paket, eingabe), ergebnis -> {
            laeuft = false;
            beendet = true;
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, ImportText.erfolg(ergebnis.module(), ergebnis.profilName()));
            if (dialoge.oeffnen(ImportText.OEFFNEN_TITEL, ImportText.OEFFNEN_FRAGE)) {
                profilOeffnen.accept(ergebnis.profilId());
            } else {
                zurueck.run();
            }
        }, grund -> {
            laeuft = false;
            Statusband.zeigen(MeldungBox.Typ.FEHLER, ImportText.importFehler(grund));
            setCenter(vorschauSeite);
        });
    }

    // ---------------------------------------------------------------- Verlassen

    private boolean hatEingaben() {
        return sitzung.hatEingaben() || kontoText.getText() != null && !kontoText.getText().isBlank() || pdf != null;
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
        boolean weiter = FormularAuswahl.pruefen(() -> true, () -> false, () -> { }).weiter();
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
    List<Button> schrittKnoepfeFuerTest() { return schrittKnoepfe; }
    ImportVorschauAnsicht vorschauFuerTest() { return vorschauSeite; }
    BorderPane profilSeiteFuerTest() { return profilSeite; }
    ProfilFormular profilFormularFuerTest() { return profilFormular; }
}
