package de.studienplaner.ui;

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

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Der Ablauf "Aus Stine importieren" (eigene Seite unter den Allgemeinen Optionen): 1 Leistungskonto einfügen, 2 Modulhandbuch
 * wählen (optional), 3 Vorschau ({@link ImportVorschauAnsicht}), 4 Importieren. Text und PDF werden im Hintergrund gelesen
 * ({@link HintergrundArbeit}), Fehler stehen in einfachen Worten im Schritt und im Meldungs-Overlay. Der Import legt immer ein
 * NEUES Profil an. Die Seite hält ihren Zustand nur im Speicher; ein erneuter Aufruf beginnt leer. Mit eingefügtem Text oder
 * gewählter Datei fragt das Verlassen über den {@link AenderungenDialog}.
 */
final class ImportAblauf extends BorderPane implements Verlassbar {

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

    private final Function<ImportPaket, ImportErgebnis> importieren;
    private final Supplier<String> dublettenHinweis;
    private final Consumer<Long> profilOeffnen;
    private final Runnable zurueck;
    private final Executor executor;
    private final Dialoge dialoge;

    private final HBox schrittAnzeige = new HBox(6);
    private final List<Label> schrittLabels = new ArrayList<>();
    private final TextArea kontoText = new TextArea();
    private final Label kontoStatus = new Label();
    private final Label dateiName = new Label(ImportText.KEINE_DATEI);
    private final Label handbuchStatus = new Label();
    private Formularbausteine.GrundKnopf handbuchWeiter;
    private Button kontoWeiter;
    private Button einfuegen;
    private Button zuruecksetzen;
    private Button pdfWaehlen;
    private HBox kontoKnoepfe;
    private HBox handbuchKnoepfe;
    private File pdf;
    private HandbuchErgebnis handbuch;
    private ImportVorschauAnsicht vorschauSeite;
    private int schritt;
    private boolean laeuft;
    private boolean beendet;

    /**
     * @param importieren      legt das Profil an (ImportService, läuft im Hintergrund)
     * @param dublettenHinweis Hinweis auf ein früheres Importprofil oder null
     * @param profilOeffnen    wechselt zum neuen Profil (Profilmenü)
     * @param zurueck          zurück zu den Allgemeinen Optionen
     */
    ImportAblauf(Function<ImportPaket, ImportErgebnis> importieren, Supplier<String> dublettenHinweis, Consumer<Long> profilOeffnen,
                 Runnable zurueck, Executor executor, Dialoge dialoge) {
        this.importieren = importieren;
        this.dublettenHinweis = dublettenHinweis;
        this.profilOeffnen = profilOeffnen;
        this.zurueck = zurueck;
        this.executor = executor;
        this.dialoge = dialoge;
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
        handbuchStatus.getStyleClass().add("import-fehler");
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
        weiter.getStyleClass().add("hauptknopf");
        weiter.setOnAction(event -> handbuchLesen());
        handbuchWeiter = new Formularbausteine.GrundKnopf(weiter);
        handbuchWeiterAktualisieren();
        Button abbrechen = new Button(ImportText.ABBRECHEN);
        abbrechen.setOnAction(event -> zurueck.run());
        handbuchKnoepfe = new HBox(8, handbuchWeiter, abbrechen);
        handbuchKnoepfe.setAlignment(Pos.CENTER_LEFT);

        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.HANDBUCH_TITEL), text(ImportText.HANDBUCH_ANLEITUNG,
                "optionen-erklaerung"), wahl, StineHilfe.link(StineHilfe.HANDBUCH_GIF, ImportText.HILFE_HANDBUCH_SCHRITTE),
                handbuchStatus, text(ImportText.DATENSCHUTZ, "optionen-erklaerung"));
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

        kontoWeiter = new Button(ImportText.WEITER);
        kontoWeiter.getStyleClass().add("hauptknopf");
        kontoWeiter.setOnAction(event -> vorschauBauen());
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
                StineHilfe.link(StineHilfe.KONTO_GIF, ImportText.HILFE_KONTO_SCHRITTE), kontoText, textKnoepfe, kontoStatus);
        inhalt.setPadding(new Insets(15));
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(PanelFuss.fuss(kontoKnoepfe));
        return seite;
    }

    private void handbuchWeiterAktualisieren() {
        if (handbuchWeiter != null) {
            handbuchWeiter.setGrund(pdf == null ? ImportText.HANDBUCH_WEITER_GRUND : null);
        }
    }

    private void pdfSetzen(File datei) {
        pdf = datei;
        dateiName.setText(datei == null ? ImportText.KEINE_DATEI : datei.getName());
        handbuchStatus.setText("");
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

    private void handbuchLesen() {
        File datei = pdf;
        beschaeftigt(handbuchStatus, handbuchKnoepfe, true);
        HintergrundArbeit.starten(executor, () -> HandbuchParser.lesen(HandbuchTextQuelle.seiten(datei.toPath())), gelesen -> {
            beschaeftigt(handbuchStatus, handbuchKnoepfe, false);
            handbuch = gelesen;
            zeigen(1, schrittKonto());
        }, grund -> {
            beschaeftigt(handbuchStatus, handbuchKnoepfe, false);
            fehler(handbuchStatus, ImportText.dateiFehler(grund));
        });
    }

    /** Das Ergebnis des Lesens im Hintergrund: Leistungskonto (kann fehlen) und die fertige Vorschau. */
    private record Gelesen(ImportVorschau vorschau) {
    }

    private void vorschauBauen() {
        String eingabe = kontoText.getText();
        HandbuchErgebnis gelesenesHandbuch = handbuch;
        beschaeftigt(kontoStatus, kontoKnoepfe, true);
        HintergrundArbeit.starten(executor, () -> {
            LeistungskontoErgebnis konto = eingabe == null || eingabe.isBlank() ? null : LeistungskontoParser.lesen(eingabe);
            return new Gelesen(ImportVorschau.erstellen(konto, gelesenesHandbuch));
        }, gelesen -> {
            beschaeftigt(kontoStatus, kontoKnoepfe, false);
            vorschauSeite = new ImportVorschauAnsicht(gelesen.vorschau(), this::importBestaetigen, zurueck);
            zeigen(2, vorschauSeite);
        }, grund -> {
            beschaeftigt(kontoStatus, kontoKnoepfe, false);
            fehler(kontoStatus, grund instanceof ImportFehler ? grund.getMessage() : ImportText.KONTO_UNLESBAR);
        });
    }

    // ---------------------------------------------------------------- Import

    private void importBestaetigen(ImportPaket paket) {
        if (laeuft || !dialoge.bestaetigen(ImportText.BESTAETIGEN_TITEL, ImportText.bestaetigenText(dublettenHinweis.get()),
                ImportText.IMPORTIEREN)) {
            return;
        }
        laeuft = true;
        VBox warten = new VBox(text(ImportText.PROFIL_WIRD_ANGELEGT, "import-zusammenfassung"));
        warten.setPadding(new Insets(15));
        zeigen(3, warten);
        HintergrundArbeit.starten(executor, () -> importieren.apply(paket), ergebnis -> {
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
            zeigen(2, vorschauSeite);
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
    TextArea kontoTextFuerTest() { return kontoText; }
    Formularbausteine.GrundKnopf handbuchWeiterFuerTest() { return handbuchWeiter; }
    Button kontoWeiterFuerTest() { return kontoWeiter; }
    Button einfuegenFuerTest() { return einfuegen; }
    Button zuruecksetzenFuerTest() { return zuruecksetzen; }
    Label kontoStatusFuerTest() { return kontoStatus; }
    Label handbuchStatusFuerTest() { return handbuchStatus; }
    Button pdfWaehlenFuerTest() { return pdfWaehlen; }
    Label dateiNameFuerTest() { return dateiName; }
    List<Label> schrittLabelsFuerTest() { return schrittLabels; }
    ImportVorschauAnsicht vorschauFuerTest() { return vorschauSeite; }
}
