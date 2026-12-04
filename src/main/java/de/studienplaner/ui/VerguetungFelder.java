package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.Stundenkonto;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.util.List;

import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Die Vergütungsfelder eines Job-Profils: EINE Komponente für das Job-Profil-Formular und den kompakten Block "Neues
 * Job-Profil" im Einsatz-Formular und im Kalender (kein doppelter Code).
 * <ul>
 *   <li>Vergütung: "Lohn (direkt)" oder "Gehalt (monatlich)".</li>
 *   <li>Lohn: Sprache.t("Betrag (€)", "Amount (€)") und Sprache.t("je (Minuten)", "per (minutes)") (Platzhalter 60). Sonst nichts.</li>
 *   <li>Gehalt: Auswahlmenü Sprache.t("Berechnung", "Calculation") mit "Stundenlohn × Soll-Stunden", "Stundenlohn × Ist-Stunden" und
 *       "Festes Monatsgehalt" (Voreinstellung); beim Überfahren eines Eintrags und am geschlossenen Menü erscheint sofort die
 *       Erklärung (der Satz steht nur in {@link Gehaltsart}). Es sind nur die Felder sichtbar, die zur Wahl passen:
 *       Soll-Stunden: Stundenlohn, vereinbarte Stunden pro Woche (beides Pflicht), Wochen pro Monat (Standard 4,33) und das
 *       live berechnete Monatsgehalt; Ist-Stunden: nur der Stundenlohn; Festes Monatsgehalt: Monatsgehalt und optional die
 *       vereinbarten Stunden pro Woche für das Stundenkonto.</li>
 *   <li>Startsaldo (nur im Job-Profil-Formular): erst sichtbar, wenn vereinbarte Stunden gesetzt sind.</li>
 * </ul>
 * Beim Wechsel der Wahl bleiben eingegebene Werte erhalten; was nicht zur Wahl passt, wird beim Lesen nicht mitgegeben
 * (der Service speichert es nie).
 */
final class VerguetungFelder extends VBox {

    private static final String FEHLER_STUNDEN = Sprache.t("Bitte gib die vereinbarten Stunden als Zahl ein, zum Beispiel 16.", "Please enter the agreed hours as a number, for example 16.");
    private static final String FEHLER_WOCHEN = Sprache.t("Bitte gib die Wochen pro Monat als Zahl ein, zum Beispiel 4,33.", "Please enter the weeks per month as a number, for example 4.33.");
    private static final String FEHLER_SALDO = Sprache.t("Bitte gib den Startsaldo als Zahl ein, zum Beispiel 12,5 oder -3.", "Please enter the starting balance as a number, for example 12.5 or -3.");

    private final boolean mitStartsaldo;
    private final Runnable geaendert;

    private final ComboBox<Verguetung> verguetung = new ComboBox<>();
    private final TextField lohnBetrag = new TextField();
    private final TextField einheit = Formularbausteine.optionalesZahlenfeld();
    private final ComboBox<Gehaltsart> berechnung = new ComboBox<>();
    private final TextField gehaltBetrag = new TextField();
    private final TextField stunden = new TextField();
    private final TextField wochen = new TextField();
    private final TextField startsaldo = new TextField();
    private final Label live = new Label();

    private final VBox lohnBox;
    private final VBox gehaltBox;
    private final VBox betragBox;
    private final VBox stundenBox;
    private final VBox wochenBox;
    private final VBox startBox;
    private final HBox kontoZeile;
    private final Tooltip berechnungTipp = tooltip("");
    // Rückrufe an das Eltern-Formular gibt es erst, wenn dieser Baustein vollständig aufgebaut ist: Das Formular hat beim
    // Bauen seiner Felder (diese Komponente entsteht in einem Feld-Initialisierer) die eigenen Felder noch nicht.
    private boolean bereit;

    /**
     * @param mitStartsaldo false im kompakten Block (Wochen pro Monat gibt es dort, den Startsaldo ergänzt man im Job-Profil)
     * @param geaendert     läuft nach jeder Änderung (die Formulare prüfen daraufhin ihre Pflichtfelder)
     */
    VerguetungFelder(boolean mitStartsaldo, Runnable geaendert) {
        super(8);
        this.mitStartsaldo = mitStartsaldo;
        this.geaendert = geaendert;

        verguetung.getItems().setAll(Verguetung.LOHN, Verguetung.GEHALT);
        verguetung.setConverter(new StringConverter<>() {
            @Override
            public String toString(Verguetung v) {
                return v == null ? "" : v.getAnzeigename();
            }

            @Override
            public Verguetung fromString(String text) {
                return null;
            }
        });
        verguetung.setMaxWidth(Double.MAX_VALUE);
        lohnBetrag.setPromptText(Sprache.t("z. B. 25,00", "e.g. 25.00"));
        Formularbausteine.geldFeld(lohnBetrag); // Runde 8: „1.234,00“ beim Verlassen
        Formularbausteine.geldFeld(gehaltBetrag);
        Formularbausteine.optional(einheit);
        einheit.setPromptText("60");
        einheit.setTooltip(TooltipFabrik.geteilt(Sprache.t("Für wie viele Minuten gilt der Betrag? Leer = 60 Minuten (eine Stunde). "
                + "Beispiel: Honorar 25 € je 45 Minuten.", "For how many minutes does the amount apply? Empty = 60 minutes (one hour). "
                + "Example: fee of €25 per 45 minutes.")));
        berechnungEinrichten();
        stunden.setTooltip(TooltipFabrik.geteilt(Sprache.t("Mit vereinbarten Stunden führt das Job-Profil ein Stundenkonto: Du siehst pro "
                + "Monat Plus oder Minus. Das Gehalt wird dadurch nie gekürzt.", "With agreed hours, the job profile keeps an hour balance: you see plus or minus "
                + "each month. Your salary is never reduced because of it.")));
        wochen.setPromptText("4,33");
        wochen.setTooltip(TooltipFabrik.geteilt(Sprache.t("Wie viele Wochen ein Monat zählt. Leer = 4,33.", "How many weeks a month counts. Empty = 4.33.")));
        startsaldo.setPromptText("0");
        startsaldo.setTooltip(TooltipFabrik.geteilt(Sprache.t("Plus- oder Minusstunden aus der Zeit vor dem ersten Monat im Programm. "
                + "Darf negativ sein. Leer = 0.", "Plus or minus hours from before the first month in the program. "
                + "May be negative. Empty = 0.")));
        live.setStyle("-fx-font-weight: bold; -fx-text-fill: -konto-plus;");
        live.setWrapText(true);

        lohnBox = new VBox(8, new HBox(10, feld(Sprache.t("Betrag (€)", "Amount (€)"), lohnBetrag), feld(Sprache.t("je (Minuten)", "per (minutes)"), einheit)));
        betragBox = feld(Sprache.t("Monatsgehalt (€)", "Monthly salary (€)"), gehaltBetrag);
        stundenBox = feld(Sprache.t("Vereinbarte Stunden pro Woche", "Agreed hours per week"), stunden);
        wochenBox = feld(Sprache.t("Wochen pro Monat", "Weeks per month"), wochen);
        startBox = feld(Sprache.t("Startsaldo (Stunden)", "Starting balance (hours)"), startsaldo);
        kontoZeile = new HBox(10, wochenBox, startBox);
        gehaltBox = new VBox(8, feld(Sprache.t("Berechnung", "Calculation"), berechnung), betragBox, stundenBox, kontoZeile, live);
        grenze.getStyleClass().add("lifestyle-warnung");
        grenze.setWrapText(true);
        sichtbar(grenze, false);
        getChildren().addAll(feld(Sprache.t("Vergütung", "Pay"), verguetung), lohnBox, gehaltBox, grenze);

        verguetung.valueProperty().addListener((o, alt, neu) -> anpassen());
        berechnung.valueProperty().addListener((o, alt, neu) -> anpassen());
        for (TextField feld : List.of(lohnBetrag, einheit, gehaltBetrag, stunden, wochen, startsaldo)) {
            feld.textProperty().addListener((o, alt, neu) -> anpassen());
        }
        leeren();
        bereit = true; // ab jetzt melden Änderungen an das Formular (leeren() oben lief noch ohne Rückruf)
    }

    // ---------- Auswahlmenü mit Sofort-Hinweis ----------

    private static Tooltip tooltip(String text) {
        Tooltip tipp = TooltipFabrik.neu(text);
        tipp.setHideDelay(Duration.ZERO);
        tipp.setWrapText(true);
        tipp.setMaxWidth(320);
        return tipp;
    }

    private void berechnungEinrichten() {
        berechnung.getItems().setAll(Gehaltsart.auswahl());
        berechnung.setConverter(new StringConverter<>() {
            @Override
            public String toString(Gehaltsart art) {
                return art == null ? "" : art.getAuswahlname();
            }

            @Override
            public Gehaltsart fromString(String text) {
                return null;
            }
        });
        berechnung.setMaxWidth(Double.MAX_VALUE);
        // Jeder Eintrag der aufgeklappten Liste trägt seine Erklärung als Tooltip ohne Verzögerung.
        berechnung.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(Gehaltsart art, boolean leer) {
                super.updateItem(art, leer);
                setText(leer || art == null ? null : art.getAuswahlname());
                setTooltip(leer || art == null ? null : tooltip(art.getErklaerung()));
            }
        });
        // Das geschlossene Menü zeigt denselben Satz für den gewählten Eintrag.
        berechnung.setTooltip(berechnungTipp);
    }

    // ---------- Sichtbarkeit ----------

    private void anpassen() {
        Verguetung art = verguetung.getValue();
        boolean gehalt = art == Verguetung.GEHALT;
        sichtbar(lohnBox, art == Verguetung.LOHN);
        sichtbar(gehaltBox, gehalt);
        Gehaltsart b = berechnung.getValue();
        if (b != null) {
            berechnungTipp.setText(b.getErklaerung());
        }
        boolean stundenlohn = b != null && b.hatStundenlohn();
        ((Label) betragBox.getChildren().get(0)).setText(stundenlohn ? Sprache.t("Stundenlohn (€ pro Stunde)", "Hourly wage (€ per hour)") : Sprache.t("Monatsgehalt (€)", "Monthly salary (€)"));
        gehaltBetrag.setPromptText(stundenlohn ? Sprache.t("z. B. 13,50", "e.g. 13.50") : Sprache.t("z. B. 520,00", "e.g. 520.00"));
        boolean soll = b == Gehaltsart.NACH_SOLL_STUNDEN;
        boolean fest = b == Gehaltsart.FEST;
        // Vereinbarte Stunden: bei Soll Pflicht, bei Festem Monatsgehalt freiwillig (für das Stundenkonto), bei Ist-Stunden nie.
        sichtbar(stundenBox, soll || fest);
        ((Label) stundenBox.getChildren().get(0)).setText(fest ? Sprache.t("Vereinbarte Stunden pro Woche (für das Stundenkonto)", "Agreed hours per week (for the hour balance)")
                : Sprache.t("Vereinbarte Stunden pro Woche", "Agreed hours per week"));
        stunden.setPromptText(soll ? Sprache.t("z. B. 16", "e.g. 16") : Sprache.t("optional", "optional"));
        boolean hatStunden = !leer(stunden);
        sichtbar(wochenBox, soll || fest && hatStunden);
        sichtbar(startBox, mitStartsaldo && (soll || fest) && hatStunden);
        sichtbar(kontoZeile, wochenBox.isVisible() || startBox.isVisible());
        liveAnzeigen(soll);
        grenzePruefen(stundenlohn, soll);
        if (bereit) {
            geaendert.run();
        }
    }

    // ---------- Runde 8: Hinweise aus den Stammdaten (Minijob-Grenze, Mindestlohn, 20 Stunden) ----------

    private final Label grenze = new Label();
    private de.studienplaner.service.Stammdaten.Beschaeftigung beschaeftigung;
    private int jahr = java.time.LocalDate.now().getYear();

    /** Die Art der Beschäftigung aus den Stammdaten und das Jahr (für die Grenzen); null = nicht angegeben. */
    void grenzenSetzen(de.studienplaner.service.Stammdaten.Beschaeftigung art, int jahr) {
        this.beschaeftigung = art;
        this.jahr = jahr;
        anpassen();
    }

    private void grenzePruefen(boolean stundenlohnModus, boolean soll) {
        BigDecimal lohnJeStunde = null;
        BigDecimal monat = null;
        BigDecimal std = null;
        try {
            if (verguetung.getValue() == Verguetung.LOHN) {
                BigDecimal b = ArbeitRechnung.betragLesen(lohnBetrag.getText());
                BigDecimal e = leer(einheit) ? BigDecimal.valueOf(60) : ArbeitRechnung.zahlLesen(einheit.getText(), false, "");
                lohnJeStunde = ArbeitRechnung.lohnJeStunde(b, e);
            } else if (verguetung.getValue() == Verguetung.GEHALT) {
                BigDecimal b = ArbeitRechnung.betragLesen(gehaltBetrag.getText());
                std = leer(stunden) ? null : ArbeitRechnung.zahlLesen(stunden.getText(), false, "");
                if (stundenlohnModus) {
                    lohnJeStunde = b;
                    if (soll && b != null && std != null && std.signum() > 0) {
                        monat = Stundenkonto.monatsgehaltNachSoll(std, leer(wochen) ? null : ArbeitRechnung.zahlLesen(wochen.getText(), false, ""), b);
                    }
                } else {
                    monat = b;
                }
            }
        } catch (IllegalArgumentException unlesbar) {
            // unlesbare Eingaben meldet das Formular selbst
        }
        List<String> h = de.studienplaner.service.JobGrenzen.hinweise(beschaeftigung, jahr, monat, lohnJeStunde, std);
        grenze.setText("⚠ " + String.join(" ", h));
        sichtbar(grenze, !h.isEmpty());
    }

    Label grenzeFuerTest() {
        return grenze;
    }

    /** Bei "Stundenlohn × Soll-Stunden": "= 1.385,60 € pro Monat", sobald Stundenlohn und Stunden gültig sind. */
    private void liveAnzeigen(boolean soll) {
        String text = null;
        if (soll) {
            try {
                BigDecimal lohn = ArbeitRechnung.betragLesen(gehaltBetrag.getText());
                BigDecimal std = ArbeitRechnung.zahlLesen(stunden.getText(), false, FEHLER_STUNDEN);
                BigDecimal wo = ArbeitRechnung.zahlLesen(wochen.getText(), false, FEHLER_WOCHEN);
                if (lohn != null && std != null && std.signum() > 0 && (wo == null || wo.signum() > 0)) {
                    text = "= " + ArbeitRechnung.geld(Stundenkonto.monatsgehaltNachSoll(std, wo, lohn)) + Sprache.t(" pro Monat", " per month");
                }
            } catch (IllegalArgumentException ungueltig) {
                text = null; // ungültige Eingaben melden erst Speichern und der Service
            }
        }
        live.setText(text == null ? "" : text);
        sichtbar(live, text != null);
    }

    private static boolean leer(TextField feld) {
        return feld.getText() == null || feld.getText().isBlank();
    }

    // ---------- Setzen ----------

    /** Modus "Neu": Lohn, bei Gehalt "Stundenlohn × Soll-Stunden" ("Festes Monatsgehalt" gibt es nur noch im Altbestand). */
    void leeren() {
        verguetung.setValue(Verguetung.LOHN);
        berechnung.getItems().setAll(Gehaltsart.auswahl());
        berechnung.setValue(Gehaltsart.NACH_SOLL_STUNDEN);
        for (TextField feld : List.of(lohnBetrag, einheit, gehaltBetrag, stunden, wochen, startsaldo)) {
            feld.setText("");
        }
        anpassen();
    }

    /** Lädt gespeicherte Werte (Job-Profil bearbeiten). */
    void setzen(Verguetung art, Gehaltsart gehaltsart, BigDecimal lohn, Integer einheitMinuten, BigDecimal gehalt,
                BigDecimal vereinbarteStunden, BigDecimal wochenProMonat, BigDecimal saldo) {
        verguetung.setValue(art);
        // Ein bestehendes Profil mit "Festes Monatsgehalt" behält den Eintrag (mit dem Zusatz "(alt)"); sonst gibt es ihn nicht.
        boolean alt = art == Verguetung.GEHALT && gehaltsart == Gehaltsart.FEST;
        List<Gehaltsart> werte = new java.util.ArrayList<>(Gehaltsart.auswahl());
        if (alt) {
            werte.add(Gehaltsart.FEST);
        }
        berechnung.getItems().setAll(werte);
        berechnung.setValue(gehaltsart == null || !werte.contains(gehaltsart) ? Gehaltsart.NACH_SOLL_STUNDEN : gehaltsart);
        lohnBetrag.setText(lohn == null ? "" : betragText(lohn));
        einheit.setText(einheitMinuten == null ? "" : String.valueOf(einheitMinuten));
        gehaltBetrag.setText(gehalt == null ? "" : betragText(gehalt));
        stunden.setText(Stundenkonto.zahlOhneNullen(vereinbarteStunden));
        wochen.setText(Stundenkonto.zahlOhneNullen(wochenProMonat));
        startsaldo.setText(Stundenkonto.zahlOhneNullen(saldo));
        anpassen();
    }

    private static String betragText(BigDecimal wert) {
        return wert.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    // ---------- Lesen (nur, was zur Wahl passt) ----------

    Verguetung verguetung() {
        return verguetung.getValue();
    }

    /** Die Berechnung bei Gehalt; null bei Lohn. */
    Gehaltsart gehaltsart() {
        return verguetung.getValue() == Verguetung.GEHALT ? berechnung.getValue() : null;
    }

    /** Der Betrag bei Lohn (je Einheit); null bei Gehalt. */
    BigDecimal lohn() {
        return verguetung.getValue() == Verguetung.LOHN ? ArbeitRechnung.betragLesen(lohnBetrag.getText()) : null;
    }

    Integer einheitMinuten() {
        return verguetung.getValue() == Verguetung.LOHN ? Formularbausteine.optionaleZahl(einheit) : null;
    }

    /** Das Monatsgehalt bzw. der Stundenlohn bei Gehalt; null bei Lohn. */
    BigDecimal gehalt() {
        return verguetung.getValue() == Verguetung.GEHALT ? ArbeitRechnung.betragLesen(gehaltBetrag.getText()) : null;
    }

    private boolean stundenGelten() {
        return verguetung.getValue() == Verguetung.GEHALT && berechnung.getValue() != Gehaltsart.NACH_STUNDEN;
    }

    /** Vereinbarte Stunden pro Woche; null, wenn sie nicht zur Wahl passen oder leer sind. */
    BigDecimal vereinbarteStunden() {
        return stundenGelten() ? ArbeitRechnung.zahlLesen(stunden.getText(), false, FEHLER_STUNDEN) : null;
    }

    BigDecimal wochenProMonat() {
        return stundenGelten() && !leer(stunden) ? ArbeitRechnung.zahlLesen(wochen.getText(), false, FEHLER_WOCHEN) : null;
    }

    BigDecimal startsaldo() {
        return stundenGelten() && mitStartsaldo && !leer(stunden)
                ? ArbeitRechnung.zahlLesen(startsaldo.getText(), true, FEHLER_SALDO) : null;
    }

    // ---------- Pflichtfelder und Änderungen ----------

    /** Fehlerkonzept: was zum Speichern noch fehlt, in der Reihenfolge des Formulars (Name und Arbeitgeber gehören dem Besitzer). */
    List<Sprechblase.Ziel> fehlerZiele(TextField nameFeld, TextField arbeitgeberFeld) {
        boolean gehalt = verguetung.getValue() == Verguetung.GEHALT;
        TextField betrag = gehalt ? gehaltBetrag : lohnBetrag;
        List<Pflichtfelder.Pflichtfeld> felder = new java.util.ArrayList<>(List.of(
                Pflichtfelder.Pflichtfeld.eingabe("Name", nameFeld.getText(), nameFeld),
                Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("Arbeitgeber", "Employer"), arbeitgeberFeld.getText(), arbeitgeberFeld),
                Pflichtfelder.Pflichtfeld.auswahl(Sprache.t("die Vergütung", "the pay"), verguetung.getValue() != null, verguetung)));
        if (verguetung.getValue() != null) {
            felder.add(Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("Betrag", "Amount"), betrag.getText(), betrag));
        }
        if (gehalt && berechnung.getValue() == Gehaltsart.NACH_SOLL_STUNDEN) {
            felder.add(Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("vereinbarte Stunden", "agreed hours"), stunden.getText(), stunden));
        }
        return Pflichtfelder.ziele(felder.toArray(new Pflichtfelder.Pflichtfeld[0]));
    }

    /** Alle Felder, die einen Fehler haben können (die ohne Fehler verlieren den roten Rand). */
    List<javafx.scene.Node> fehlerFelder(TextField nameFeld, TextField arbeitgeberFeld) {
        return List.of(nameFeld, arbeitgeberFeld, verguetung, lohnBetrag, gehaltBetrag, stunden);
    }

    /** Alle Eingaben als Text (für "Änderungen speichern?"). */
    String zustand() {
        return verguetung.getValue() + "|" + berechnung.getValue() + "|" + lohnBetrag.getText() + "|" + einheit.getText()
                + "|" + gehaltBetrag.getText() + "|" + stunden.getText() + "|" + wochen.getText() + "|"
                + startsaldo.getText();
    }
}
