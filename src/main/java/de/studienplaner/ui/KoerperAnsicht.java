package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.KoerperRechner;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LifestyleService;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reiter „Körper“ (Lifestyle › Gewicht): Größe, Alter, Geschlecht; Körperfett direkt oder aus Bauch, Hals (Frauen: Hüfte); Alltag und Bewegung
 * (aus den Daten vorgeschlagen, überschreibbar). Links das Ergebnis aus {@link KoerperRechner}: Körperfett und Einstufung danach, FFMI, BMI mit
 * Hinweis, Grundumsatz und der Gesamtumsatz als Summe seiner Bausteine. Keine medizinische Beratung.
 */
final class KoerperAnsicht extends BorderPane implements Verlassbar {

    private final LebenService leben;
    private final LifestyleService dienst;
    private final Long profilId;
    private final Runnable zumGewicht;
    private final TextField groesse = Formularbausteine.optionalesZahlenfeld();
    private final TextField alter = Formularbausteine.optionalesZahlenfeld();
    private final ComboBox<LebenRechnung.Geschlecht> geschlecht = new ComboBox<>();
    private final TextField koerperfett = new TextField();
    private final TextField bauch = new TextField();
    private final TextField hals = new TextField();
    private final TextField huefte = new TextField();
    private final ComboBox<KoerperRechner.Alltag> alltag = new ComboBox<>();
    private final TextField schritte = new TextField();
    private final TextField kraft = new TextField();
    private final TextField cardio = new TextField();
    private final VBox ergebnis = new VBox(10);
    private String ausgang = "";

    KoerperAnsicht(LebenService leben, LifestyleService dienst, Long profilId, Runnable zumGewicht) {
        this.leben = leben;
        this.dienst = dienst;
        this.profilId = profilId;
        this.zumGewicht = zumGewicht;
        setPadding(new Insets(15));
        setTop(LebenBausteine.kopf(Sprache.t("Körper", "Body"),LebenBausteine.keineBeratung()));
        geschlecht.getItems().setAll(LebenRechnung.Geschlecht.values());
        geschlecht.setConverter(text(LebenRechnung.Geschlecht::text));
        Formularbausteine.platzhalterAuswahl(geschlecht, Sprache.t("Wählen", "Choose"));
        geschlecht.setMaxWidth(Double.MAX_VALUE);
        alltag.getItems().setAll(KoerperRechner.Alltag.values());
        alltag.setConverter(text(KoerperRechner.Alltag::text));
        alltag.setMaxWidth(Double.MAX_VALUE);
        koerperfett.setPromptText(Sprache.t("optional", "optional"));
        for (TextField f : List.of(bauch, hals, huefte)) {
            f.setPromptText("cm");
        }
        laden();
        // Runde 10 (4.9): Größe und Geschlecht stehen nur in den Stammdaten (Körper); hier nur angezeigt
        for (javafx.scene.control.Control c : List.<javafx.scene.control.Control>of(groesse, geschlecht)) {
            c.setDisable(true);
            c.setTooltip(TooltipFabrik.neu(Sprache.t("Ändern: Einstellungen › Stammdaten › Körper", "Change in Settings › Personal details › Body")));
        }
        GridPane raster = new GridPane();
        raster.setHgap(8);
        raster.setVgap(8);
        raster.add(KalenderFormular.feld(Sprache.t("Größe (cm)", "Height (cm)"), groesse), 0, 0);
        raster.add(KalenderFormular.feld(Sprache.t("Alter", "Age"), alter), 1, 0);
        raster.add(KalenderFormular.feld(Sprache.t("Geschlecht", "Sex"), geschlecht), 2, 0);
        raster.add(Formularbausteine.erklaertesLabel(Sprache.t("Körperfett (%)", "Body fat (%)"), Sprache.t("Von einer Körperfett-Waage, einem Caliper oder einer Messung. Leer: Die App "
                + "rechnet es aus Bauch und Hals (Frauen auch Hüfte) nach der US-Navy-Formel.", "From a body fat scale, a caliper or a measurement. Empty: the app "
                + "calculates it from waist and neck (women also hip) using the US Navy formula.")), 0, 1, 3, 1);
        raster.add(koerperfett, 0, 2);
        raster.add(Formularbausteine.erklaertesLabel(Sprache.t("Maße (cm)", "Measurements (cm)"), Sprache.t("Mit dem Maßband: Bauch auf Höhe des Nabels, Hals unter dem Kehlkopf, Hüfte an "
                + "der breitesten Stelle. Morgens, entspannt.", "With a tape measure: waist at navel height, neck below the larynx, hip at "
                + "the widest point. In the morning, relaxed.")), 0, 3, 3, 1);
        raster.add(KalenderFormular.feld(Sprache.t("Bauch", "Waist"), bauch), 0, 4);
        raster.add(KalenderFormular.feld(Sprache.t("Hals", "Neck"), hals), 1, 4);
        raster.add(KalenderFormular.feld(Sprache.t("Hüfte", "Hip"), huefte), 2, 4);
        raster.add(KalenderFormular.feld(Sprache.t("Alltag ohne Sport", "Daily life without sport"), alltag), 0, 5, 3, 1);
        raster.add(Formularbausteine.erklaertesLabel(Sprache.t("Bewegung", "Activity"), Sprache.t("Leer lassen: Die App nimmt die Werte aus deinen Daten (Gym-Tage, Läufe und "
                + "Schritte der letzten Wochen). Grau steht, was sie gerade daraus nimmt.", "Leave empty: the app takes the values from your data (gym days, runs and "
                + "steps of the last weeks). Grey shows what it currently takes from it.")), 0, 6, 3, 1);
        raster.add(KalenderFormular.feld(Sprache.t("Schritte/Tag", "Steps/day"), schritte), 0, 7);
        raster.add(KalenderFormular.feld(Sprache.t("Gym min/Wo.", "Gym min/wk"), kraft), 1, 7);
        raster.add(KalenderFormular.feld(Sprache.t("Cardio min/Wo.", "Cardio min/wk"), cardio), 2, 7);
        for (int i = 0; i < 3; i++) {
            javafx.scene.layout.ColumnConstraints c = new javafx.scene.layout.ColumnConstraints();
            c.setPercentWidth(100 / 3.0);
            raster.getColumnConstraints().add(c);
        }
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::laden, null, "", null);
        VBox formular = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Deine Angaben", "Your details")), raster, knoepfe);
        formular.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        formular.setMinWidth(LebenBausteine.RECHTS_BREITE);
        setRight(formular);
        BorderPane.setMargin(formular, new Insets(0, 0, 0, 16));
        setCenter(ergebnis);
        ergebnisZeigen();
    }

    private static <T> StringConverter<T> text(java.util.function.Function<T, String> f) {
        return new StringConverter<>() {
            @Override
            public String toString(T t) {
                return t == null ? "" : f.apply(t);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    private void laden() {
        LebenService.Koerper k = leben.koerper(profilId);
        groesse.setText(k.groesseCm() == null ? "" : k.groesseCm().toString());
        alter.setText(k.alter() == null ? "" : k.alter().toString());
        // Runde 8: mit Geburtsdatum (Einstellungen › Stammdaten) ist das Alter eine Rechnung, keine zweite Angabe
        boolean ausStammdaten = leben.stammdaten(profilId).geburtsdatum() != null;
        alter.setDisable(ausStammdaten);
        alter.setTooltip(ausStammdaten ? TooltipFabrik.neu(Sprache.t("Aus dem Geburtsdatum (Einstellungen › Stammdaten)", "From the date of birth (Settings › Personal details)")) : null);
        geschlecht.setValue(k.geschlecht());
        LifestyleService.Masse m = dienst.masse(profilId);
        koerperfett.setText(feld(m.koerperfett()));
        bauch.setText(feld(m.bauchCm()));
        hals.setText(feld(m.halsCm()));
        huefte.setText(feld(m.huefteCm()));
        LifestyleService.BewegungWahl w = dienst.bewegungWahl(profilId);
        KoerperRechner.Bewegung v = dienst.vorschlag(profilId);
        alltag.setValue(w.alltag() == null ? KoerperRechner.Alltag.SITZEND : w.alltag());
        schritte.setText(w.schritte() == null ? "" : w.schritte().toString());
        kraft.setText(w.kraftMinuten() == null ? "" : w.kraftMinuten().toString());
        cardio.setText(w.cardioMinuten() == null ? "" : w.cardioMinuten().toString());
        schritte.setPromptText(String.valueOf(v.schritteJeTag()));
        kraft.setPromptText(String.valueOf(v.kraftMinutenJeWoche()));
        cardio.setPromptText(String.valueOf(v.cardioMinutenJeWoche()));
        ausgang = stand();
    }

    private static String feld(Double d) {
        return d == null ? "" : LebenRechnung.zahl(d, 1);
    }

    private static Double zahl(TextField f) {
        String t = f.getText() == null ? "" : f.getText().strip().replace(',', '.');
        if (t.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException keineZahl) {
            throw new IllegalArgumentException(Sprache.englisch() ? "“" + f.getText() + "” is not a number." : "„" + f.getText() + "“ ist keine Zahl.");
        }
    }

    private static Integer ganz(TextField f) {
        Double d = zahl(f);
        return d == null ? null : (int) Math.round(d);
    }

    private String stand() {
        return String.join("|", groesse.getText(), alter.getText(), String.valueOf(geschlecht.getValue()), koerperfett.getText(), bauch.getText(),
                hals.getText(), huefte.getText(), String.valueOf(alltag.getValue()), schritte.getText(), kraft.getText(), cardio.getText());
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        try {
            LebenService.Koerper alt = leben.koerper(profilId);
            leben.koerperSetzen(profilId, new LebenService.Koerper(Formularbausteine.optionaleZahl(groesse), Formularbausteine.optionaleZahl(alter),
                    geschlecht.getValue(), alt.aktivitaet()));
            dienst.masseSetzen(profilId, new LifestyleService.Masse(zahl(koerperfett), zahl(bauch), zahl(hals), zahl(huefte)));
            dienst.bewegungSetzen(profilId, new LifestyleService.BewegungWahl(alltag.getValue(), ganz(schritte), ganz(kraft), ganz(cardio)));
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(groesse, falsch.getMessage(), groesse);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Angaben gespeichert.", "Details saved."));
        laden();
        ergebnisZeigen();
        return true;
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::laden).weiter();
    }

    void ergebnisZeigen() {
        ergebnis.getChildren().clear();
        LebenService.Koerper k = leben.koerper(profilId);
        if (k.groesseCm() == null || k.alter() == null || k.geschlecht() == null) {
            ergebnis.getChildren().add(LebenBausteine.leer(Sprache.t("Trag rechts Größe, Alter und Geschlecht ein. Mit deinem letzten Gewicht zeigt die Seite"
                    + " dann Körperfett, Muskelmasse und deinen Kalorienbedarf.", "Enter height, age and sex on the right. With your latest weight the page"
                    + " then shows body fat, muscle mass and your calorie needs."), groesse::requestFocus));
            return;
        }
        Optional<KoerperRechner.Ergebnis> e = dienst.koerperErgebnis(profilId);
        if (e.isEmpty()) {
            Hyperlink link = HilfeLink.aktion(Sprache.t("Gewicht eintragen ›", "Enter weight ›"), zumGewicht);
            ergebnis.getChildren().addAll(new Label(AnsichtText.FUER_DIE_RECHNUNG_FEHLT_NOCH), link);
            return;
        }
        KoerperRechner.Ergebnis r = e.get();
        List<String[]> zusammensetzung = new ArrayList<>();
        zusammensetzung.add(new String[] {Sprache.t("Einschätzung", "Assessment"), r.einstufung()});
        if (r.koerperfett() != null) {
            zusammensetzung.add(new String[] {Sprache.t("Körperfett", "Body fat"), LebenRechnung.zahl(r.koerperfett(), 1) + " % (" + r.koerperfettQuelle() + ")"});
            zusammensetzung.add(new String[] {Sprache.t("Fettfreie Masse", "Lean mass"), LebenRechnung.zahl(r.fettfrei(), 1) + " kg"});
            zusammensetzung.add(new String[] {"FFMI", LebenRechnung.zahl(r.ffmi(), 1) + Sprache.t(" (Muskelmasse je Größe)", " (muscle mass per height)")});
        }
        zusammensetzung.add(new String[] {"BMI", LebenRechnung.zahl(r.bmi(), 1)});
        Label bmiHinweis = Formularbausteine.grauerText(r.bmiHinweis());
        bmiHinweis.setWrapText(true);
        List<String[]> energie = new ArrayList<>();
        energie.add(new String[] {Sprache.t("Grundumsatz", "Basal metabolic rate"), r.grundumsatz() + " kcal (" + r.grundumsatzFormel() + ")"});
        energie.add(new String[] {Sprache.t("+ Alltag", "+ Daily life"), r.alltag() + " kcal"});
        energie.add(new String[] {Sprache.t("+ Schritte", "+ Steps"), r.schritte() + " kcal"});
        energie.add(new String[] {Sprache.t("+ Training", "+ Training"), r.training() + Sprache.t(" kcal (Durchschnitt je Tag)", " kcal (daily average)")});
        energie.add(new String[] {Sprache.t("= Gesamtumsatz", "= Total energy expenditure"), r.gesamt() + Sprache.t(" kcal am Tag", " kcal per day")});
        ergebnis.getChildren().addAll(Formularbausteine.abschnittskopf(Sprache.t("Körper", "Body")), LebenBausteine.statistik(zusammensetzung), bmiHinweis,
                Formularbausteine.abschnittskopf(Sprache.t("Kalorienbedarf", "Calorie needs")), LebenBausteine.statistik(energie));
    }

    VBox ergebnisFuerTest() {
        return ergebnis;
    }

    TextField groesseFuerTest() {
        return groesse;
    }
}
