package de.studienplaner.ui;

import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Stammdaten;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;

/**
 * Runde 8: Reiter „Stammdaten“ der Einstellungen: alles, was der Nutzer als Person angibt und was Jobs, Finanzen, Steuern und Lifestyle
 * brauchen, an einer Stelle. Größe und Geschlecht sind dieselben Werte wie bei Lifestyle › Körper (eine Quelle); das Alter kommt aus dem
 * Geburtsdatum. Keine Steuer-ID, keine IBAN, keine Sozialversicherungsnummer. Wie alle Einstellungen speichert der Reiter sofort: eine gültige
 * Änderung nach kurzer Ruhe (600 ms); bei einem Fehler bleibt „Speichern“ grau und der Klick nennt den Grund. Prüfen und speichern tut
 * {@link LebenService}.
 */
final class StammdatenAnsicht extends VBox {

    static final String JA = "ja";
    static final String NEIN = "nein";

    private final LebenService leben;
    private final Long profilId;
    final DatePicker geburtsdatum = new DatePicker();
    final TextField groesse = zahlFeld("z. B. 178");
    final ComboBox<LebenRechnung.Geschlecht> geschlecht = auswahl(LebenRechnung.Geschlecht.values());
    final ComboBox<Stammdaten.Familienstand> familienstand = auswahl(Stammdaten.Familienstand.values());
    final TextField kinder = zahlFeld("0");
    final ComboBox<Integer> steuerklasse = auswahl(new Integer[] {1, 2, 3, 4, 5, 6});
    final ComboBox<String> kirchensteuer = auswahl(new String[] {JA, NEIN});
    final ComboBox<Stammdaten.Bundesland> bundesland = auswahl(Stammdaten.Bundesland.values());
    final ComboBox<Stammdaten.Krankenversicherung> kv = auswahl(Stammdaten.Krankenversicherung.values());
    final TextField kasse = textFeld("z. B. Name der Kasse");
    final TextField zusatzbeitrag = zahlFeld("z. B. 2,5");
    final TextField pkvBeitrag = zahlFeld("nur privat");
    final ComboBox<String> rentenpflicht = auswahl(new String[] {JA, NEIN});
    final ComboBox<Stammdaten.Studium> studium = auswahl(Stammdaten.Studium.values());
    final ComboBox<Stammdaten.Studienart> studienart = auswahl(Stammdaten.Studienart.values());
    final ComboBox<Stammdaten.Beschaeftigung> beschaeftigung = auswahl(Stammdaten.Beschaeftigung.values());
    final TextField brutto = zahlFeld("z. B. 12.000,00");
    final ComboBox<String> bafoeg = auswahl(new String[] {JA, NEIN});
    final TextField wohnort = textFeld("z. B. Hamburg");
    final TextField kmUni = zahlFeld("einfache Strecke");
    final TextField uniTage = zahlFeld("0 bis 7");
    final TextField kmArbeit = zahlFeld("einfache Strecke");
    final TextField arbeitsTage = zahlFeld("0 bis 7");
    final TextField homeoffice = zahlFeld("0 bis 7");
    final ComboBox<Stammdaten.Verkehrsmittel> verkehrsmittel = auswahl(Stammdaten.Verkehrsmittel.values());
    final TextField semesterbeitrag = zahlFeld("z. B. 330,00");
    private final Formularbausteine.GrundKnopf speichern;
    private String ausgang;

    StammdatenAnsicht(LebenService leben, Long profilId) {
        super(8);
        this.leben = leben;
        this.profilId = profilId;
        setPadding(new Insets(4, 0, 0, 0));
        KalenderFormular.datumFeldEinrichten(geburtsdatum);
        geschlecht.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(LebenRechnung.Geschlecht g) {
                return g == null ? "" : g.text();
            }

            @Override
            public LebenRechnung.Geschlecht fromString(String t) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(geschlecht, "nicht angegeben");
        Formularbausteine.geldFeld(brutto);
        Formularbausteine.geldFeld(pkvBeitrag);
        Formularbausteine.geldFeld(semesterbeitrag);
        javafx.scene.control.Button knopf = new javafx.scene.control.Button("Speichern");
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);

        GridPane links = raster();
        int z = 0;
        z = kopf(links, z, "Person");
        z = zeile(links, z, "Geburtsdatum", geburtsdatum, "Für das Alter (Körper, Steuern).");
        z = zeile(links, z, "Größe (cm)", groesse, "Dieselbe Angabe wie bei Lifestyle › Körper.");
        z = zeile(links, z, "Geschlecht", geschlecht, "Dieselbe Angabe wie bei Lifestyle › Körper.");
        z = zeile(links, z, "Familienstand", familienstand, "Verheiratet: doppelte Pauschbeträge, Splitting.");
        z = zeile(links, z, "Kinder", kinder, null);
        z = kopf(links, z, "Steuer");
        z = zeile(links, z, "Steuerklasse", steuerklasse, "Steht auf der Lohnabrechnung.");
        z = zeile(links, z, "Kirchensteuer", kirchensteuer, "8 % in Bayern und Baden-Württemberg, sonst 9 %.");
        z = zeile(links, z, "Bundesland", bundesland, null);
        z = kopf(links, z, "Versicherung");
        z = zeile(links, z, "Krankenversicherung", kv, null);
        z = zeile(links, z, "Kasse", kasse, null);
        z = zeile(links, z, "Zusatzbeitrag (%)", zusatzbeitrag, "Steht auf der Seite deiner Kasse.");
        z = zeile(links, z, "Privat: Beitrag (€/Monat)", pkvBeitrag, null);
        zeile(links, z, "Rentenversicherungspflicht", rentenpflicht, "Werkstudenten: ja; Minijob: meist ja (Befreiung möglich).");

        GridPane rechts = raster();
        z = 0;
        z = kopf(rechts, z, "Studium und Arbeit");
        z = zeile(rechts, z, "Studium", studium, null);
        z = zeile(rechts, z, "Erst- oder Zweitstudium", studienart, "Zweitstudium: nach einer Ausbildung oder einem Abschluss.");
        z = zeile(rechts, z, "Job", beschaeftigung, null);
        z = zeile(rechts, z, "Brutto im Jahr (€)", brutto, "Für die Schätzung der Erstattung (Seite Steuern).");
        z = zeile(rechts, z, "BAföG", bafoeg, null);
        z = kopf(rechts, z, "Wege");
        z = zeile(rechts, z, "Wohnort", wohnort, null);
        z = zeile(rechts, z, "Weg zur Uni (km)", kmUni, "Einfache Strecke.");
        z = zeile(rechts, z, "Uni-Tage je Woche", uniTage, null);
        z = zeile(rechts, z, "Weg zur Arbeit (km)", kmArbeit, "Einfache Strecke.");
        z = zeile(rechts, z, "Arbeitstage je Woche", arbeitsTage, null);
        z = zeile(rechts, z, "Davon Homeoffice", homeoffice, "6 € je Tag (Seite Steuern).");
        z = zeile(rechts, z, "Verkehrsmittel", verkehrsmittel, null);
        z = kopf(rechts, z, "Kosten");
        zeile(rechts, z, "Semesterbeitrag (€)", semesterbeitrag, "Je Semester.");

        HBox spalten = new HBox(32, links, rechts);
        HBox.setHgrow(links, Priority.ALWAYS);
        HBox.setHgrow(rechts, Priority.ALWAYS);
        HBox knoepfe = new HBox(8, speichern);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        Label schutz = Formularbausteine.grauerText("Bleibt nur auf diesem Rechner. Keine Steuer-ID, keine IBAN, keine Sozialversicherungsnummer.");
        getChildren().addAll(schutz, spalten, knoepfe);
        for (Node n : List.of(groesse, kinder, kasse, zusatzbeitrag, pkvBeitrag, brutto, wohnort, kmUni, uniTage, kmArbeit, arbeitsTage, homeoffice,
                semesterbeitrag)) {
            ((TextField) n).textProperty().addListener((o, a, b) -> pruefen());
        }
        for (ComboBox<?> c : List.of(geschlecht, familienstand, steuerklasse, kirchensteuer, bundesland, kv, rentenpflicht, studium, studienart,
                beschaeftigung, bafoeg, verkehrsmittel)) {
            c.valueProperty().addListener((o, a, b) -> pruefen());
        }
        geburtsdatum.valueProperty().addListener((o, a, b) -> pruefen());
        laden();
    }

    private static GridPane raster() {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(6);
        ColumnConstraints titel = new ColumnConstraints();
        titel.setPrefWidth(190);
        titel.setMinWidth(190);
        ColumnConstraints feld = new ColumnConstraints();
        feld.setHgrow(Priority.ALWAYS);
        feld.setFillWidth(true);
        g.getColumnConstraints().addAll(titel, feld);
        return g;
    }

    private static int kopf(GridPane g, int z, String text) {
        g.add(Formularbausteine.abschnittskopf(text), 0, z, 2, 1);
        return z + 1;
    }

    private static int zeile(GridPane g, int z, String titel, Node feld, String tipp) {
        Label l = Formularbausteine.beschriftung(titel);
        g.add(tipp == null ? l : Formularbausteine.erklaert(l, tipp), 0, z);
        if (feld instanceof javafx.scene.layout.Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        g.add(feld, 1, z);
        return z + 1;
    }

    private static TextField zahlFeld(String hinweis) {
        TextField f = new TextField();
        f.setPromptText(hinweis);
        return f;
    }

    private static TextField textFeld(String hinweis) {
        TextField f = new TextField();
        f.setPromptText(hinweis);
        return f;
    }

    private static <T> ComboBox<T> auswahl(T[] werte) {
        ComboBox<T> c = new ComboBox<>(FXCollections.observableArrayList(werte));
        Formularbausteine.platzhalterAuswahl(c, "nicht angegeben");
        return c;
    }

    // ---------------------------------------------------------------- Laden und Speichern

    void laden() {
        laedt = true;
        Stammdaten s = leben.stammdaten(profilId);
        LebenService.Koerper k = leben.koerper(profilId);
        geburtsdatum.setValue(s.geburtsdatum());
        groesse.setText(k.groesseCm() == null ? "" : k.groesseCm().toString());
        geschlecht.setValue(k.geschlecht());
        familienstand.setValue(s.familienstand());
        kinder.setText(t(s.kinder()));
        steuerklasse.setValue(s.steuerklasse());
        kirchensteuer.setValue(jaNein(s.kirchensteuer()));
        bundesland.setValue(s.bundesland());
        kv.setValue(s.kv());
        kasse.setText(s.kasse() == null ? "" : s.kasse());
        zusatzbeitrag.setText(z(s.zusatzbeitrag()));
        pkvBeitrag.setText(geld(s.pkvBeitrag()));
        rentenpflicht.setValue(jaNein(s.rentenpflicht()));
        studium.setValue(s.studium());
        studienart.setValue(s.studienart());
        beschaeftigung.setValue(s.beschaeftigung());
        brutto.setText(geld(s.bruttoJahr()));
        bafoeg.setValue(jaNein(s.bafoeg()));
        wohnort.setText(s.wohnort() == null ? "" : s.wohnort());
        kmUni.setText(z(s.kmUni()));
        uniTage.setText(t(s.uniTage()));
        kmArbeit.setText(z(s.kmArbeit()));
        arbeitsTage.setText(t(s.arbeitsTage()));
        homeoffice.setText(t(s.homeofficeTage()));
        verkehrsmittel.setValue(s.verkehrsmittel());
        semesterbeitrag.setText(geld(s.semesterbeitrag()));
        ausgang = stand();
        laedt = false;
        fehlerZeigen();
    }

    private static String t(Integer i) {
        return i == null ? "" : i.toString();
    }

    private static String z(Double d) {
        return d == null ? "" : d == Math.rint(d) ? String.valueOf(d.longValue()) : LebenRechnung.zahl(d, 2);
    }

    private static String geld(Double d) {
        return d == null ? "" : Formularbausteine.geldText(String.valueOf(d)).orElse("");
    }

    private static String jaNein(Boolean b) {
        return b == null ? null : b ? JA : NEIN;
    }

    private static Boolean jaNein(String s) {
        return s == null ? null : JA.equals(s);
    }

    /** Die Angaben aus den Feldern; leer, wenn eine Zahl unlesbar ist (dann steht der Grund am Knopf). */
    Optional<Stammdaten> gelesen() {
        try {
            return Optional.of(new Stammdaten(geburtsdatum.getValue(), familienstand.getValue(), ganz(kinder), bundesland.getValue(),
                    jaNein(kirchensteuer.getValue()), steuerklasse.getValue(), kv.getValue(), leer(kasse), dez(zusatzbeitrag), dez(pkvBeitrag),
                    jaNein(rentenpflicht.getValue()), studium.getValue(), studienart.getValue(), beschaeftigung.getValue(), dez(brutto), leer(wohnort),
                    dez(kmUni), dez(kmArbeit), verkehrsmittel.getValue(), ganz(uniTage), ganz(arbeitsTage), ganz(homeoffice), dez(semesterbeitrag),
                    jaNein(bafoeg.getValue())));
        } catch (IllegalArgumentException unlesbar) {
            return Optional.empty();
        }
    }

    private static String leer(TextField f) {
        return f.getText() == null || f.getText().isBlank() ? null : f.getText().strip();
    }

    private static Integer ganz(TextField f) {
        Double d = dez(f);
        if (d != null && d != Math.rint(d)) {
            throw new IllegalArgumentException("ganze Zahl");
        }
        return d == null ? null : d.intValue();
    }

    private static Double dez(TextField f) {
        java.math.BigDecimal b = de.studienplaner.service.ArbeitRechnung.zahlLesen(f.getText(), false, "keine Zahl");
        return b == null ? null : b.doubleValue();
    }

    private final javafx.animation.PauseTransition ruhe = new javafx.animation.PauseTransition(javafx.util.Duration.millis(600));
    private boolean laedt;

    private void pruefen() {
        if (laedt) {
            return;
        }
        fehlerZeigen();
        if (speichern.fehler() == null && hatAenderungen()) {
            ruhe.setOnFinished(e -> {
                if (speichern.fehler() == null && hatAenderungen()) {
                    speichern();
                }
            });
            ruhe.playFromStart();
        }
    }

    private void fehlerZeigen() {
        Optional<Stammdaten> s = gelesen();
        String fehler = s.isEmpty() ? "Eine Zahl ist unlesbar (z. B. 12,5)." : s.get().fehler(leben.heute()).orElse(null);
        if (fehler == null) {
            Integer g = Formularbausteine.optionaleZahlSicher(groesse.getText());
            if (!groesse.getText().isBlank() && (g == null || g < 100 || g > 250)) {
                fehler = "Die Größe liegt zwischen 100 und 250 cm.";
            }
        }
        speichern.setFehler(fehler);
    }

    private String stand() {
        return gelesen().map(Stammdaten::toString).orElse("?") + "|" + groesse.getText() + "|" + geschlecht.getValue();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        try {
            leben.stammdatenSetzen(profilId, gelesen().orElseThrow());
            LebenService.Koerper alt = leben.koerper(profilId);
            leben.koerperSetzen(profilId, new LebenService.Koerper(Formularbausteine.optionaleZahlSicher(groesse.getText()), alt.alter(),
                    geschlecht.getValue(), alt.aktivitaet()));
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        ruhe.stop();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Stammdaten gespeichert.");
        ausgang = stand();
        return true;
    }

    Formularbausteine.GrundKnopf speichernFuerTest() {
        return speichern;
    }
}
