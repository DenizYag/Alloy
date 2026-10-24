package de.studienplaner.ui;

import de.studienplaner.service.EinleseZustand;
import de.studienplaner.service.HandbuchErgebnis;
import de.studienplaner.service.HandbuchParser;
import de.studienplaner.service.HandbuchTextQuelle;
import de.studienplaner.service.ImportErgebnis;
import de.studienplaner.service.ImportFehler;
import de.studienplaner.service.ImportPaket;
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
import java.util.function.LongSupplier;
import java.util.function.Consumer;
import java.util.function.BiFunction;

/**
 * Der Ablauf "Aus Stine importieren" (eigene Seite unter den Allgemeinen Optionen): 1 Leistungskonto einfügen, 2 Modulhandbuch
 * wählen (optional), 3 Vorschau ({@link ImportVorschauAnsicht}), 4 Importieren. Text und PDF werden im Hintergrund gelesen
 * ({@link HintergrundArbeit}), Fehler stehen in einfachen Worten im Schritt und im Meldungs-Overlay. Der Import legt immer ein
 * NEUES Profil an. Die Seite hält ihren Zustand nur im Speicher; ein erneuter Aufruf beginnt leer. Mit eingefügtem Text oder
 * gewählter Datei fragt das Verlassen über den {@link AenderungenDialog}.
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

    private final HBox schrittAnzeige = new HBox(6);
    private final List<Label> schrittLabels = new ArrayList<>();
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
    private HBox kontoKnoepfe;
    private HBox handbuchKnoepfe;
    private File pdf;
    private int kontoLauf;
    private javafx.concurrent.Task<?> kontoTask;
    private javafx.concurrent.Task<?> handbuchTask;
    private HandbuchErgebnis handbuch;
    private ImportVorschauAnsicht vorschauSeite;
    private BorderPane profilSeite;
    private int schritt;
    private boolean laeuft;
    private boolean beendet;

    /**
     * @param importieren         legt das Profil mit den bestätigten Angaben an (ImportService, läuft im Hintergrund)
     * @param profilOeffnen       wechselt zum neuen Profil (Profilmenü)
     * @param zurueck             dorthin, woher der Ablauf gestartet wurde (Meine Profile oder die Allgemeinen Optionen)
     * @param profilPruefen        prüft die Angaben im Profil-Schritt mit den Regeln des Profilservices (wirft mit Klartext)
     */
    ImportAblauf(BiFunction<ImportPaket, ProfilEingabe, ImportErgebnis> importieren, Consumer<Long> profilOeffnen,
                 Runnable zurueck, Executor executor, Dialoge dialoge, Consumer<ProfilEingabe> profilPruefen) {
        this(importieren, profilOeffnen, zurueck, executor, dialoge, profilPruefen, System::currentTimeMillis, ENTPRELLEN_MS);
    }

    /** Mit eigener Uhr und Wartezeit nach dem Tippen (Tests). */
    ImportAblauf(BiFunction<ImportPaket, ProfilEingabe, ImportErgebnis> importieren, Consumer<Long> profilOeffnen,
                 Runnable zurueck, Executor executor, Dialoge dialoge, Consumer<ProfilEingabe> profilPruefen, LongSupplier uhr,
                 long entprellMs) {
        this.importieren = importieren;
        this.profilPruefen = profilPruefen;
        this.profilOeffnen = profilOeffnen;
        this.zurueck = zurueck;
        this.executor = executor;
        this.dialoge = dialoge;
        this.handbuchZustand = new EinleseZustand(uhr);
        this.kontoZustand = new EinleseZustand(uhr);
        this.handbuchKarte = new StatusKarte(handbuchZustand, ImportText.HANDBUCH_FEHLER_TIPP);
        this.kontoKarte = new StatusKarte(kontoZustand, ImportText.KONTO_FEHLER_TIPP);
        this.entprellen = new PauseTransition(Duration.millis(entprellMs));
        handbuchKarte.beiAenderung(() -> {
            handbuchWeiterAktualisieren();
            abbrechenWennZuLang(handbuchZustand, handbuchTask);
        });
        kontoKarte.beiAenderung(() -> {
            kontoWeiterAktualisieren();
            abbrechenWennZuLang(kontoZustand, kontoTask);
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
        for (String name : ImportText.SCHRITTE) {
            Label label = new Label(name);
            label.getStyleClass().add("import-schritt");
            schrittLabels.add(label);
            schrittAnzeige.getChildren().add(label);
        }
        setTop(schrittAnzeige);
        kontoText.setWrapText(true);
        kontoStatus.getStyleClass().add("import-fehler");
        zeigen(0, schrittHandbuch());
    }

    // ---------------------------------------------------------------- Schritte

    private void zeigen(int neuerSchritt, Node inhalt) {
        schritt = neuerSchritt;
        for (int i = 0; i < schrittLabels.size(); i++) {
            Label label = schrittLabels.get(i);
            label.setText(ImportText.schrittText(i, i < neuerSchritt));
            label.getStyleClass().removeAll("import-schritt-aktiv", "import-schritt-fertig");
            if (i == neuerSchritt) {
                label.getStyleClass().add("import-schritt-aktiv");
            } else if (i < neuerSchritt) {
                label.getStyleClass().add("import-schritt-fertig");
            }
        }
        setCenter(inhalt);
    }

    private static Label text(String text, String stil) {
        Label label = new Label(text);
        label.getStyleClass().add(stil);
        label.setWrapText(true);
        label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        return label;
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

        Button weiter = new Button(ImportText.WEITER);
        weiter.setOnAction(event -> zeigen(1, schrittKonto()));
        handbuchWeiter = new Formularbausteine.GrundKnopf(weiter);
        handbuchWeiterAktualisieren();
        Button abbrechen = new Button(ImportText.ABBRECHEN);
        abbrechen.setOnAction(event -> zurueck.run());
        handbuchKnoepfe = new HBox(8, handbuchWeiter, abbrechen);
        handbuchKnoepfe.setAlignment(Pos.CENTER_LEFT);

        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.HANDBUCH_TITEL), text(ImportText.HANDBUCH_ANLEITUNG,
                "optionen-erklaerung"), wahl, StineHilfe.link(StineHilfe.HANDBUCH_GIF, ImportText.HILFE_HANDBUCH_SCHRITTE),
                handbuchKarte, text(ImportText.DATENSCHUTZ, "optionen-erklaerung"));
        inhalt.setPadding(new Insets(15));
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(PanelFuss.fuss(handbuchKnoepfe));
        return seite;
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

        Button weiter = new Button(ImportText.WEITER);
        weiter.setOnAction(event -> vorschauBauen());
        kontoWeiter = new Formularbausteine.GrundKnopf(weiter);
        kontoWeiterAktualisieren();
        Button zurueckKnopf = new Button(ImportText.ZURUECK);
        zurueckKnopf.setOnAction(event -> {
            kontoStatus.setText("");
            zeigen(0, schrittHandbuch());
        });
        Button abbrechen = new Button(ImportText.ABBRECHEN);
        abbrechen.setOnAction(event -> zurueck.run());
        kontoKnoepfe = new HBox(8, zurueckKnopf, kontoWeiter, abbrechen);
        kontoKnoepfe.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(kontoText, Priority.ALWAYS);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.KONTO_TITEL), text(ImportText.KONTO_OPTIONAL,
                "optionen-erklaerung"), text(ImportText.KONTO_ANLEITUNG, "optionen-erklaerung"),
                StineHilfe.link(StineHilfe.KONTO_GIF, ImportText.HILFE_KONTO_SCHRITTE), kontoText, textKnoepfe, kontoKarte, kontoStatus);
        inhalt.setPadding(new Insets(15));
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(PanelFuss.fuss(kontoKnoepfe));
        return seite;
    }

    /** Der Weiter-Knopf ist die Hauptaktion, sobald er nutzbar ist; gesperrt bleibt er grau und nennt den Grund. */
    private static void weiterSetzen(Formularbausteine.GrundKnopf knopf, String grund) {
        knopf.setGrund(grund);
        knopf.knopf().getStyleClass().remove("hauptknopf");
        if (grund == null) {
            knopf.knopf().getStyleClass().add("hauptknopf");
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
        weiterSetzen(handbuchWeiter, grund);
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
        weiterSetzen(kontoWeiter, grund);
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
    }

    // ---------------------------------------------------------------- Lesen im Hintergrund

    private void beschaeftigt(Label status, HBox knoepfe, boolean an) {
        laeuft = an;
        knoepfe.setDisable(an);
        status.getStyleClass().remove("import-fehler");
        if (an) {
            status.setText(ImportText.WIRD_GELESEN);
            status.getStyleClass().add("optionen-erklaerung");
        } else {
            status.getStyleClass().remove("optionen-erklaerung");
            status.getStyleClass().add("import-fehler");
            status.setText("");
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
        }, grund -> {
            handbuchZustand.fehler(lauf, ImportText.dateiFehler(grund));
            handbuchKarte.aktualisieren();
            handbuchWeiterAktualisieren();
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
        }, grund -> {
            kontoZustand.fehler(lauf, grund instanceof ImportFehler ? grund.getMessage() : ImportText.KONTO_NICHT_GELESEN);
            kontoKarte.aktualisieren();
            kontoWeiterAktualisieren();
        });
    }

    /** Das Ergebnis des Lesens im Hintergrund: Leistungskonto (kann fehlen) und die fertige Vorschau. */
    private record Gelesen(ImportVorschau vorschau) {
    }

    private void vorschauBauen() {
        LeistungskontoErgebnis gelesenesKonto = konto;
        HandbuchErgebnis gelesenesHandbuch = handbuch;
        beschaeftigt(kontoStatus, kontoKnoepfe, true);
        HintergrundArbeit.starten(executor, () -> new Gelesen(ImportVorschau.erstellen(gelesenesKonto, gelesenesHandbuch)), gelesen -> {
            beschaeftigt(kontoStatus, kontoKnoepfe, false);
            vorschauSeite = new ImportVorschauAnsicht(gelesen.vorschau(), this::profilSchritt, zurueck);
            zeigen(2, vorschauSeite);
        }, grund -> {
            beschaeftigt(kontoStatus, kontoKnoepfe, false);
            fehler(kontoStatus, grund instanceof ImportFehler ? grund.getMessage() : ImportText.KONTO_NICHT_GELESEN);
        });
    }

    // ---------------------------------------------------------------- Import

    /** Schritt 4: dasselbe Formular wie beim manuellen Anlegen eines Profils, vorbelegt; "Importieren" legt das Profil an. */
    private void profilSchritt(ImportPaket paket) {
        ProfilFormular formular = new ProfilFormular(profilPruefen, paket.profilVorschlag(),
                eingabe -> importBestaetigen(paket, eingabe), () -> zeigen(2, vorschauSeite));
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.PROFIL_TITEL),
                text(ImportText.PROFIL_ANLEITUNG, "optionen-erklaerung"), formular);
        inhalt.setPadding(new Insets(15));
        inhalt.setMaxWidth(420);
        profilSeite = new BorderPane(inhalt);
        zeigen(3, profilSeite);
    }

    private void importBestaetigen(ImportPaket paket, ProfilEingabe eingabe) {
        if (laeuft || !dialoge.bestaetigen(ImportText.BESTAETIGEN_TITEL, ImportText.bestaetigenText(), ImportText.IMPORTIEREN)) {
            return;
        }
        laeuft = true;
        VBox warten = new VBox(text(ImportText.PROFIL_WIRD_ANGELEGT, "import-zusammenfassung"));
        warten.setPadding(new Insets(15));
        zeigen(3, warten);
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
            zeigen(3, profilSeite);
        });
    }

    // ---------------------------------------------------------------- Verlassen

    private boolean hatEingaben() {
        return kontoText.getText() != null && !kontoText.getText().isBlank() || pdf != null;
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
        return FormularAuswahl.pruefen(() -> true, () -> false, () -> { }).weiter();
    }

    // ---------------------------------------------------------------- für Tests

    int schrittFuerTest() { return schritt; }
    void kontoSchrittFuerTest() { zeigen(1, schrittKonto()); }
    TextArea kontoTextFuerTest() { return kontoText; }
    Formularbausteine.GrundKnopf handbuchWeiterFuerTest() { return handbuchWeiter; }
    Formularbausteine.GrundKnopf kontoWeiterFuerTest() { return kontoWeiter; }
    Button einfuegenFuerTest() { return einfuegen; }
    Button zuruecksetzenFuerTest() { return zuruecksetzen; }
    Label kontoStatusFuerTest() { return kontoStatus; }
    StatusKarte handbuchKarteFuerTest() { return handbuchKarte; }
    StatusKarte kontoKarteFuerTest() { return kontoKarte; }
    Button pdfWaehlenFuerTest() { return pdfWaehlen; }
    Label dateiNameFuerTest() { return dateiName; }
    List<Label> schrittLabelsFuerTest() { return schrittLabels; }
    ImportVorschauAnsicht vorschauFuerTest() { return vorschauSeite; }
    BorderPane profilSeiteFuerTest() { return profilSeite; }
}
