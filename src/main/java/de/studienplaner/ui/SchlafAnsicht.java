package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Stammdaten;
import de.studienplaner.service.LebenService.SchlafZeile;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Seite „Schlaf“ (Bereich Leben): je Nacht Einschlafen und Aufwachen (über Mitternacht korrekt), Qualität 1 bis 5 Sterne optional, Dauer automatisch.
 * Statistik: Schnitt 7 und 30 Tage, Regelmäßigkeit (Streuung der Einschlafzeit), Diagramm der Dauer. Nur von Hand, kein Import.
 */
final class SchlafAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private Ablagefeld appleFeld;
    /** Bezugsgröße der Schlafschuld: 8 Stunden je Nacht (ein üblicher Richtwert, keine Empfehlung). */
    /** Runde 10: das Schlafziel steht in den Stammdaten (Körper); ohne Angabe 8 Stunden. */
    static final int SCHLAF_ZIEL_MIN = (int) (Stammdaten.Mehr.SCHLAF_STANDARD * 60);
    private final LebenService dienst;
    private final Long profilId;
    private final DatePicker datum = new DatePicker();
    private final TextField ein = new TextField();
    private final TextField auf = new TextField();
    private final SterneWahl qualitaet = new SterneWahl();
    private final Label dauer = new Label();
    private final TableView<SchlafZeile> tabelle = new TableView<>();
    private final VBox links = new VBox(12);
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private String ausgang = "";

    /** @param lifestyle für den Import aus Apple Health (Gewicht und Schlaf stehen im selben Export) */
    SchlafAnsicht(LebenService dienst, de.studienplaner.service.LifestyleService lifestyle, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Ablagefeld apple = new Ablagefeld("APPLE HEALTH", LifestyleImporte.APPLE_FORMATE, LifestyleImporte.APPLE_ENDUNGEN,
                () -> LifestyleImporte.waehlen(this, Sprache.t("Apple-Health-Export wählen", "Choose Apple Health export"), "Apple Health", LifestyleImporte.APPLE_ENDUNGEN).stream().findFirst()
                        .ifPresent(f -> appleImport(lifestyle, f)), dateien -> appleImport(lifestyle, dateien.get(0)));
        javafx.scene.control.Tooltip.install(apple, TooltipFabrik.neu(LifestyleImporte.APPLE_HILFE));
        appleFeld = apple;
        javafx.scene.layout.Region luecke = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.HBox oben = new javafx.scene.layout.HBox(12, LebenBausteine.kopf(Sprache.t("Schlaf", "Sleep"),LebenBausteine.keineBeratung()), luecke);
        setTop(oben);
        setCenter(links);
        setRight(LebenBausteine.rechtsMitAblage(apple, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        neuLaden();
    }

    private Node rechts() {
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, () -> dienst.heute().minusDays(1)); // Abend der Nacht: gestern
        Formularbausteine.uhrzeitFeldEinrichten(ein, true);
        Formularbausteine.uhrzeitFeldEinrichten(auf, true);
        qualitaet.setWert(null);
        ein.textProperty().addListener((o, a, n) -> pruefen());
        auf.textProperty().addListener((o, a, n) -> pruefen());
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        dauer.getStyleClass().add("leben-wert");

        TableColumn<SchlafZeile, String> d = Formularbausteine.spalte(Sprache.t("Nacht vom", "Night of"), s -> TAG.format(s.datum()));
        TableColumn<SchlafZeile, String> z = Formularbausteine.spalte(Sprache.t("Zeit", "Time"), s -> s.einschlafen() + "–" + s.aufwachen());
        TableColumn<SchlafZeile, String> l = Formularbausteine.spalte(Sprache.t("Dauer", "Duration"),s -> LebenRechnung.stunden(s.dauer()));
        tabelle.getColumns().add(d);
        tabelle.getColumns().add(z);
        tabelle.getColumns().add(l);
        tabelle.getColumns().add(Formularbausteine.<SchlafZeile>aktionsSpalte(this::bearbeiten, this::loeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setRowFactory(t -> {
            TableRow<SchlafZeile> r = new TableRow<>();
            r.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !r.isEmpty()) {
                    bearbeiten(r.getItem());
                } else if (e.getClickCount() == 1 && !r.isEmpty() && !Formularbausteine.aufKnopf(e.getTarget())) {
                    var zeile = r.getItem(); // Runde 13c (Master-Detail): ein einfacher Klick lädt, wenn schon ein Eintrag im Formular steht
                    if (FormularAuswahl.einzelklickLaden(bearbeitet, zeile.id(), hatAenderungen(), this::verlassenErlaubt)) {
                        bearbeiten(zeile);
                    }
                }
            });
            return r;
        });
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEINE_NACHT));
        HBox zeiten = new HBox(8, KalenderFormular.feld(Sprache.t("Einschlafen", "Fell asleep"), ein), KalenderFormular.feld(Sprache.t("Aufwachen", "Woke up"), auf));
        VBox box = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Nacht", "Night")),
                KalenderFormular.feld(Sprache.t("Abend der Nacht", "Evening of the night"), datum), zeiten,
                KalenderFormular.feld(Sprache.t("Qualität (optional)", "Quality (optional)"), qualitaet), dauer, knoepfe, tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        box.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        box.setMinWidth(LebenBausteine.RECHTS_BREITE);
        pruefen();
        return box;
    }

    private static String sterne(java.util.Optional<Double> schnitt) {
        return schnitt.map(q -> LebenRechnung.zahl(q, 1) + " ★").orElse("–");
    }

    private LocalTime zeit(TextField f) {
        try {
            return Datumsformat.uhrzeitOptional(f.getText());
        } catch (IllegalArgumentException falsch) {
            return null;
        }
    }

    private void pruefen() {
        LocalTime e = zeit(ein);
        LocalTime a = zeit(auf);
        String fehler = e == null ? Sprache.t("Gib die Einschlafzeit an.", "Enter the time you fell asleep.")
                : a == null ? Sprache.t("Gib die Aufwachzeit an.", "Enter the time you woke up.")
                : e.equals(a) ? Sprache.t("Einschlafen und Aufwachen sind gleich.", "Falling asleep and waking up are the same time.") : null;
        speichern.setFehler(fehler);
        dauer.setText(e != null && a != null && !e.equals(a) ? Sprache.t("Dauer: ", "Duration: ") + LebenRechnung.stunden(LebenRechnung.dauer(e, a)) : "");
    }

    boolean speichern() {
        pruefen();
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amFeld(zeit(ein) == null ? ein : auf, fehler, speichern);
            return false;
        }
        try {
            dienst.schlafSpeichern(profilId, bearbeitet, datum.getValue(), zeit(ein), zeit(auf), qualitaet.getWert());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Nacht gespeichert.", "Night saved."));
        leeren();
        neuLaden();
        return true;
    }

    private void leeren() {
        bearbeitet = null;
        ein.clear();
        auf.clear();
        qualitaet.setWert(null);
        datum.setValue(dienst.heute().minusDays(1));
        ausgang = stand();
        pruefen();
    }

    private void bearbeiten(SchlafZeile s) {
        bearbeitet = s.id();
        datum.setValue(s.datum());
        ein.setText(s.einschlafen().toString());
        auf.setText(s.aufwachen().toString());
        qualitaet.setWert(s.qualitaet());
        ausgang = stand();
    }

    private void loeschen(SchlafZeile s) {
        if (Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.tagLoeschen(Sprache.t("Nacht", "Night"),TAG.format(s.datum())))) {
            dienst.schlafLoeschen(s.id());
            leeren();
            neuLaden();
        }
    }

    private String stand() {
        return datum.getValue() + "|" + ein.getText() + "|" + auf.getText() + "|" + qualitaet.getWert();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang) && !(bearbeitet == null && ein.getText().isBlank() && auf.getText().isBlank());
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter();
    }

    void neuLaden() {
        List<SchlafZeile> zeilen = dienst.naechte(profilId);
        tabelle.setItems(FXCollections.observableArrayList(zeilen));
        links.getChildren().clear();
        if (zeilen.isEmpty()) {
            links.getChildren().add(LebenBausteine.leer(Sprache.t("Trage ein, wann du eingeschlafen und aufgewacht bist. Die Seite zeigt dann den Schnitt"
                    + " der letzten 7 und 30 Tage und wie regelmäßig du schlafen gehst.",
                    "Enter when you fell asleep and woke up. The page then shows the average"
                    + " of the last 7 and 30 days and how regularly you go to sleep."), ein::requestFocus));
            ausgang = stand();
            return;
        }
        List<LebenRechnung.Schlaf> liste = dienst.schlafListe(profilId);
        LocalDate heute = dienst.heute();
        List<String[]> stat = new ArrayList<>();
        stat.add(new String[] {Sprache.t("Schnitt 7 Tage", "Average 7 days"), LebenRechnung.schlafSchnitt(liste, heute, 7).map(LebenRechnung::stunden).orElse("–")});
        stat.add(new String[] {Sprache.t("Schnitt 30 Tage", "Average 30 days"),LebenRechnung.schlafSchnitt(liste, heute, 30).map(LebenRechnung::stunden).orElse("–")});
        LebenRechnung.schlafschuld(liste, heute, 7, (int) Math.round(dienst.stammdaten(profilId).mehr().schlafStunden() * 60)).ifPresent(schuld -> stat.add(new String[] {Sprache.t("Schlafschuld 7 Tage", "Sleep debt 7 days"),
                schuld > 0 ? LebenRechnung.stunden(schuld) + Sprache.t(" unter 8 h je Nacht ▼", " under 8 h per night ▼")
                        : LebenRechnung.stunden(-schuld) + Sprache.t(" über 8 h je Nacht ▲", " over 8 h per night ▲"),
                schuld > 120 ? "leben-minus" : schuld <= 0 ? "leben-plus" : null}));
        stat.add(new String[] {Sprache.t("Regelmäßigkeit", "Regularity"), LebenRechnung.streuung(liste)
                .map(s -> LebenRechnung.regelmaessigkeit(s) + " (± " + s + Sprache.t(" min beim Einschlafen)", " min at bedtime)"))
                .orElse(Sprache.t("Ab zwei Nächten", "From two nights"))});
        stat.add(new String[] {Sprache.t("Qualität 7 / 30 Tage", "Quality 7 / 30 days"),sterne(de.studienplaner.service.LifestyleKennzahlen.qualitaet(liste, heute, 7)) + " / "
                + sterne(de.studienplaner.service.LifestyleKennzahlen.qualitaet(liste, heute, 30))});
        Map<LocalDate, Double> stunden = new LinkedHashMap<>();
        zeilen.forEach(s -> stunden.put(s.datum(), LebenRechnung.runden(s.dauer() / 60.0, 1)));
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        linien.put(Sprache.t("Schlaf (h)", "Sleep (h)"), stunden);
        javafx.scene.chart.LineChart<Number, Number> diagramm = LebenBausteine.linien(Sprache.t("Stunden", "Hours"), linien);
        JetztMarke.zeitraum(diagramm, heute.minusDays(1), heute.minusDays(1)); // die letzte Nacht steht beim Abend davor
        ((javafx.scene.chart.NumberAxis) diagramm.getYAxis()).setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Number h) {
                int minuten = (int) Math.round(h.doubleValue() * 60);
                return minuten / 60 + " h " + String.format("%02d", minuten % 60);
            }

            @Override
            public Number fromString(String t) {
                return 0;
            }
        });
        VBox.setVgrow(diagramm, Priority.ALWAYS);
        links.getChildren().addAll(LebenBausteine.statistik(stat), diagramm);
        ausgang = stand();
    }

    // ---------- Tests

    TextField einFuerTest() {
        return ein;
    }

    TextField aufFuerTest() {
        return auf;
    }

    Label dauerFuerTest() {
        return dauer;
    }

    private void appleImport(de.studienplaner.service.LifestyleService lifestyle, java.io.File datei) {
        LifestyleImporte.appleHealthStarten(lifestyle, profilId, datei, appleFeld, this::neuLaden);
    }
}
