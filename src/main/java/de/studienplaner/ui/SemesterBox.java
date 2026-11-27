package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.DiesesSemester;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.SemesterBoxText;
import de.studienplaner.service.StudiengangService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Runde 13 (P4): Die Menü-Box „Dieses Semester“ unter der Box „Heute“ (früher „Lernfortschritt“): Kopf mit dem Semesternamen, bei Bedarf
 * der Hinweis „Ein neues Semester hat begonnen …“ mit „Erhöhen“, die Module des aktuellen Semesters (Bereichs-Chip, Kürzel mit vollem Namen
 * im Tooltip, nächster Prüfungstermin als Badge oder „Termin eintragen“; höchstens {@link DiesesSemester#HOECHSTENS}, der Rest als Link im Kopf)
 * und der Fortschritt des aktiven Lernplans. Runde 13c: kompakt, damit „Heute“ darüber mindestens vier Einträge zeigt. Überfälliges steht nur in der Box „Heute“. Nur Anzeige: die Daten liefern {@link StudiengangService#diesesSemester} und
 * {@link NachholenService#fortschritt}. Sie rechnet sich neu, sobald sich etwas ändert ({@link Fortschrittsmelder}).
 */
final class SemesterBox extends VBox {

    /** Ein langer Bereichsname wird im Chip gekürzt (Tooltip zeigt ihn ganz), damit der Modulname Platz behält. */
    private static final double CHIP_MAX = 96;

    private final StudiengangService studium;
    private final NachholenService nachholen;
    private final Long profilId;
    private final Runnable planer;
    private final Consumer<Long> terminEintragen;
    private final Runnable lernplaner;
    private final Consumer<Studiengang> nachErhoehen;

    /**
     * @param nachholen    null = ohne Lernplan-Teil (Lern-Planer nicht sichtbar)
     * @param planer       öffnet den Klausur-Planer; null = ohne Modul-Teil (Bereich Studium aus)
     * @param lernplaner   öffnet den Lern-Planer (nur mit {@code nachholen})
     * @param nachErhoehen bekommt das Profil nach „Erhöhen“ (das Fenster übernimmt es und zeigt das Menü neu)
     */
    SemesterBox(StudiengangService studium, NachholenService nachholen, Long profilId, Runnable planer, Runnable lernplaner,
                Consumer<Studiengang> nachErhoehen) {
        this(studium, nachholen, profilId, planer, lernplaner, nachErhoehen, planer == null ? null : modulId -> planer.run());
    }

    /** @param terminEintragen Runde 13c: „Termin eintragen“ bei einem Modul ohne Prüfungstermin (bekommt die Modulnummer) */
    SemesterBox(StudiengangService studium, NachholenService nachholen, Long profilId, Runnable planer, Runnable lernplaner,
                Consumer<Studiengang> nachErhoehen, Consumer<Long> terminEintragen) {
        super(2);
        this.terminEintragen = terminEintragen;
        this.studium = studium;
        this.nachholen = nachholen;
        this.profilId = profilId;
        this.planer = planer;
        this.lernplaner = lernplaner;
        this.nachErhoehen = nachErhoehen;
        getStyleClass().add("lern-box");
        setPadding(new Insets(6, 12, 6, 12));
        setMinWidth(TagesBox.BREITE);
        setPrefWidth(TagesBox.BREITE);
        setMaxWidth(TagesBox.BREITE);
        aktualisieren();
        Fortschrittsmelder.binden(this, this::aktualisieren);
    }

    /** Baut alles neu: Kopf, Hinweis, Module, Lernplan. */
    void aktualisieren() {
        getChildren().clear();
        DiesesSemester d = studium.diesesSemester(profilId);
        Label titel = new Label(SemesterBoxText.TITEL);
        titel.getStyleClass().add("ueberschrift");
        Label name = new Label(d.name());
        name.getStyleClass().add("semester-box-name");
        name.setMinWidth(Region.USE_PREF_SIZE);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(8, titel, name, luecke);
        kopf.setAlignment(Pos.BASELINE_LEFT);
        if (planer != null && d.weitere() > 0) {
            kopf.getChildren().add(HilfeLink.aktion(SemesterBoxText.weitere(d.weitere()), planer)); // Runde 13c: im Kopf statt einer eigenen Zeile
        }
        getChildren().add(kopf);
        d.hinweis().ifPresent(satz -> hinweis(satz, d.semester()));
        if (planer != null) {
            module(d);
        }
        if (nachholen != null) {
            lernplan();
        }
    }

    /** Runde 13c: kurz in einer Zeile („Neues Semester: auf 4 erhöhen?“), der ganze Satz im Tooltip. */
    private void hinweis(String satz, int semester) {
        Label text = new Label(SemesterBoxText.neuesSemester(semester + 1));
        text.setTooltip(TooltipFabrik.geteilt(satz));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button erhoehen = new Button(SemesterBoxText.ERHOEHEN);
        erhoehen.setMinWidth(Region.USE_PREF_SIZE);
        // semesterHinweis kommt nur unter der Höchstgrenze, das Erhöhen ist also immer gültig
        erhoehen.setOnAction(e -> nachErhoehen.accept(studium.aktuellesSemesterSetzen(profilId, semester + 1)));
        HBox zeile = new HBox(8, text, erhoehen);
        zeile.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(zeile);
    }

    private void module(DiesesSemester d) {
        if (d.module().isEmpty()) {
            Label leer = new Label(SemesterBoxText.KEINE_MODULE);
            leer.setWrapText(true);
            leer.setMinHeight(Region.USE_PREF_SIZE);
            getChildren().addAll(leer, HilfeLink.aktion(SemesterBoxText.ZUM_PLANER, planer));
            return;
        }
        // Runde 14 (B5): Klausur-Bereitschaft als Zeichen in der Badge (nur mit Lern-Planer), keine eigene Zeile
        java.util.Map<Long, de.studienplaner.service.KlausurBereitschaft> bereit = nachholen == null ? java.util.Map.of() : nachholen.bereitschaft(profilId);
        for (DiesesSemester.ModulTermin m : d.ersteModule()) {
            HBox zeile = new HBox(8);
            zeile.setAlignment(Pos.CENTER_LEFT);
            if (m.bereichName() != null) {
                Label chip = BereichsChip.neu(m.bereichName(), m.bereichFarbe());
                chip.setMaxWidth(CHIP_MAX);
                zeile.getChildren().add(chip);
            }
            Label name = new Label(m.kuerzel());
            name.getStyleClass().add("semester-box-kuerzel");
            name.setMinWidth(0);
            name.setMaxWidth(Double.MAX_VALUE);
            name.setTooltip(TooltipFabrik.geteilt(m.name())); // Runde 13c: das Kürzel steht da, der Tooltip zeigt den vollen Namen
            HBox.setHgrow(name, Priority.ALWAYS);
            zeile.getChildren().addAll(name, m.tag() == null ? terminLink(m) : badge(m, bereit.get(m.modulId())));
            getChildren().add(zeile);
        }
    }

    /** Runde 13c: der Prüfungstermin als Badge, „15.01.“ fett und „in 49 Tagen“ grau; bald (höchstens sieben Tage) mit Akzent und fett. */
    private static HBox badge(DiesesSemester.ModulTermin m, de.studienplaner.service.KlausurBereitschaft bereitschaft) {
        Label tag = new Label(m.tag());
        tag.getStyleClass().add("termin-badge-tag");
        Label rest = new Label(m.rest());
        rest.getStyleClass().add("termin-badge-rest");
        HBox badge = new HBox(4, tag, rest);
        badge.setAlignment(Pos.CENTER_LEFT);
        badge.setMinWidth(Region.USE_PREF_SIZE);
        badge.getStyleClass().add("termin-badge");
        if (m.bald()) {
            badge.getStyleClass().add("termin-badge-bald");
        }
        if (bereitschaft != null) { // Runde 14 (B5): Prozent und Stunden im Tooltip; ● / ✓ vorn (⚠ nur in der Klausurübersicht, die Box zeigt keine Warnzeichen)
            if (bereitschaft.stufe() != de.studienplaner.service.KlausurBereitschaft.Stufe.WENIG) {
                Label zeichen = new Label(bereitschaft.stufe().zeichen());
                zeichen.getStyleClass().add(bereitschaft.stufe().klasse());
                zeichen.setAccessibleText(de.studienplaner.service.LernbilanzText.bereitschaftTipp(bereitschaft));
                badge.getChildren().add(0, zeichen);
            }
            javafx.scene.control.Tooltip.install(badge, TooltipFabrik.geteilt(de.studienplaner.service.LernbilanzText.bereitschaftTipp(bereitschaft)));
        }
        return badge;
    }

    /** Runde 13c: ohne Prüfungstermin ein Link, der den Klausur-Planer mit dem Modul öffnet. */
    private javafx.scene.control.Hyperlink terminLink(DiesesSemester.ModulTermin m) {
        javafx.scene.control.Hyperlink link = HilfeLink.aktion(SemesterBoxText.TERMIN_EINTRAGEN, () -> terminEintragen.accept(m.modulId()));
        link.setTooltip(TooltipFabrik.geteilt(SemesterBoxText.TERMIN_EINTRAGEN_TIPP));
        link.setMinWidth(Region.USE_PREF_SIZE);
        return link;
    }

    private void lernplan() {
        Label titel = new Label(LernHeuteText.BOX_TITEL);
        titel.getStyleClass().add("semester-box-teil");
        NachholenService.Fortschritt f = nachholen.fortschritt(profilId, false); // P5: die Box zeigt keine Überfällig-Zahl, also nicht rechnen
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(8, titel, luecke, HilfeLink.aktion(LernHeuteText.BOX_OEFFNEN, lernplaner)); // Runde 13c: der Link im Kopf
        kopf.setAlignment(Pos.BASELINE_LEFT);
        Label plan = new Label(f.text());
        plan.setWrapText(true);
        plan.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(kopf, plan);
        if (f.aktiverPlan()) {
            Label heute = new Label(LernHeuteText.heuteZeile(f.heuteGeplant(), f.heuteErledigt()));
            heute.setMinHeight(Region.USE_PREF_SIZE);
            getChildren().add(heute);
        }
    }

    // ---------- für Tests ----------

    /** Alle Texte der Box (Labels und Links), für Tests. */
    java.util.List<String> texteFuerTest() {
        java.util.List<String> texte = new java.util.ArrayList<>();
        for (javafx.scene.Node n : lookupAll(".label")) {
            if (n instanceof Label l && l.getText() != null && !l.getText().isEmpty()) {
                texte.add(l.getText());
            }
        }
        return texte;
    }

    /** Ein Link der Box mit diesem Text (null, wenn es ihn nicht gibt). */
    javafx.scene.control.Hyperlink linkFuerTest(String text) {
        return lookupAll(".hyperlink").stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && text.equals(h.getText()))
                .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElse(null);
    }

    /** Der Knopf „Erhöhen“ (null ohne Hinweis). */
    Button erhoehenFuerTest() {
        return lookupAll(".button").stream().filter(n -> n instanceof Button b && SemesterBoxText.ERHOEHEN.equals(b.getText()))
                .map(n -> (Button) n).findFirst().orElse(null);
    }
}
