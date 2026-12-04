package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Aufwandsrechnung;
import de.studienplaner.service.BereichStatistik;
import de.studienplaner.service.ModulDetail;
import de.studienplaner.service.ModulFeldText;
import de.studienplaner.service.BereichFortschritt;
import de.studienplaner.service.DeinStudiumDaten;
import de.studienplaner.service.ModulUebersicht;
import de.studienplaner.service.OffeneLp;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.PanelTexte;
import de.studienplaner.service.Statistik;
import de.studienplaner.service.VoraussetzungText;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;

import java.util.List;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;

/**
 * Die Inhalte des rechten Feldes (Statistik) für Modulbereiche, Module und Profile. Hier wird nichts berechnet: Alle Zahlen und
 * Sätze kommen fertig aus den Services (StatistikService, PanelTexte, Notenrechnung). Aufbau wie die Statistik der Arbeit:
 * Abschnittskopf, darunter Zeilen "Name … Wert", unten der Knopf "… hinzufügen".
 */
final class PanelInhalte {

    private PanelInhalte() {
    }

    /** Der Knopf "… hinzufügen" steht fest am unteren Rand des Panels (PanelFuss). */
    private static void hinzufuegen(VBox box, String text, Runnable aktion) {
        PanelFuss.setzen(box, PanelFuss.knopf(text, aktion));
    }

    // ---------- Modulbereiche ----------

    static VBox bereichUebersicht(DeinStudiumDaten d, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        box.getChildren().add(TrackerRechts.hinweis(!d.hatBereiche()
                ? Sprache.t("Noch kein Modulbereich angelegt.", "No module area created yet.")
                : Sprache.t("Wähle einen Modulbereich aus, um seine Statistik zu sehen.", "Choose a module area to see its statistics.")));
        box.getChildren().add(abschnittskopf(Sprache.t("Dein Studium", "Your studies")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Erreicht", "Earned"), d.erreichtText()));
        box.getChildren().add(TrackerRechts.balken(d.fortschrittProzent()));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Offen", "Open"), d.offenText(),
                Leistungseinheit.text(Sprache.t("Gesamt-{LP} des Profils minus erreichte {LP}.", "Total {LP} of the profile minus {LP} earned."))));
        if (d.hatBereiche()) {
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Bereiche abgeschlossen", "Areas completed"), d.abgeschlossenText(),
                    Leistungseinheit.text(Sprache.t("Bereiche, in denen du die nötigen {LP} erreicht hast.", "Areas in which you have earned the required {LP}."))));
        }
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Gesamtnote", "Overall grade"), d.gesamtnoteText(),
                GESAMTNOTE_TIPP));
        // Nur bei Abweichung der nötigen LP von den Gesamt-LP steht ein ruhiger Hinweis; passt alles, entfällt die Zeile.
        if (d.verteilungHinweis() != null) {
            box.getChildren().add(TrackerRechts.hinweis(d.verteilungHinweis()));
        }
        hinzufuegen(box, BEREICH_HINZUFUEGEN, neu);
        return box;
    }

    private static final String GESAMTNOTE_TIPP = Sprache.t("Nach den Regeln der Gesamtnote (Wertung der Module).",
            "According to the overall grade rules (weighting of the modules).");
    private static final String BEREICH_HINZUFUEGEN = Sprache.t("Modulbereich hinzufügen", "Add module area");
    private static final String MODUL_HINZUFUEGEN = Sprache.t("Modul hinzufügen", "Add module");

    static VBox bereich(BereichFortschritt f, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        VBox erster = abschnittskopf(Sprache.t("Modulbereich", "Module area"));
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeileMitKnoten(Sprache.t("Name", "Name"), BereichsChip.neu(f.name(), f.farbe())));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Wertung", "Weighting"), PanelTexte.wertungBereich(f.wertung())));
        box.getChildren().add(abschnittskopf(Sprache.t("Fortschritt", "Progress")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Erreicht", "Earned"), f.erreichtText()));
        if (f.hatVorgabe()) {
            box.getChildren().add(TrackerRechts.balken(f.fortschrittProzent()));
        }
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Offen", "Open"), f.offenText(),
                Leistungseinheit.text(Sprache.t("Nötige {LP} des Bereichs minus erreichte {LP}.", "Required {LP} of the area minus {LP} earned."))));
        if (f.statusText() != null) {
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Status", "Status"), f.statusText()));
        }
        box.getChildren().add(abschnittskopf(Sprache.t("Module", "Modules")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Bestanden", "Passed"), f.bestandenText()));
        if (f.zurAuswahlText() != null) {
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Zur Auswahl", "To choose from"), f.zurAuswahlText(),
                    Leistungseinheit.text(Sprache.t("Die Module des Bereichs bringen zusammen mehr {LP}, als nötig sind: Du wählst daraus.",
                            "Together the area's modules give more {LP} than required: you choose from them."))));
        }
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Ø-Note", "Ø grade"), PanelTexte.durchschnitt(f.notenschnitt()),
                Leistungseinheit.text(Sprache.t("Nur Module mit Note, nach {LP} gewichtet.", "Only modules with a grade, weighted by {LP}."))));
        hinzufuegen(box, BEREICH_HINZUFUEGEN, neu);
        return box;
    }

    // ---------- Module ----------

    static VBox modulUebersicht(ModulUebersicht u, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        box.getChildren().add(TrackerRechts.hinweis(u.anzahl() == 0
                ? Sprache.t("Noch kein Modul angelegt.", "No module created yet.")
                : Sprache.t("Wähle ein Modul aus, um seine Statistik zu sehen.", "Choose a module to see its statistics.")));
        if (u.anzahl() > 0) {
            VBox kopf = abschnittskopf(Sprache.t("Alle Module", "All modules"));
            box.getChildren().add(kopf);
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Module", "Modules"), String.valueOf(u.anzahl())));
            box.getChildren().add(TrackerRechts.zeile(Leistungseinheit.text(Sprache.t("{LP} bestanden", "{LP} passed")), PanelTexte.cp(u.lpBestanden())));
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Offen", "Open"), OffeneLp.text(u.lpOffen(), u.gesamtCp()),
                    Leistungseinheit.text(Sprache.t("Gesamt-{LP} des Profils minus erreichte {LP}.", "Total {LP} of the profile minus {LP} earned."))));
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Gesamtnote bisher", "Overall grade so far"), PanelTexte.gesamtnote(u.gesamtnote()),
                    GESAMTNOTE_TIPP));
        }
        hinzufuegen(box, MODUL_HINZUFUEGEN, neu);
        return box;
    }

    static VBox modul(ModulZeile z, Studiengang studiengang, Runnable neu) {
        return modul(z, null, studiengang, neu, null);
    }

    static VBox modul(ModulZeile z, ModulDetail detail, Studiengang studiengang, Runnable neu) {
        return modul(z, detail, studiengang, neu, null);
    }

    /** Wie oben; mit {@code detail} stehen das Kürzel und der Block "Weitere Angaben" dabei (nur gesetzte Felder). */
    static VBox modul(ModulZeile z, ModulDetail detail, Studiengang studiengang, Runnable neu, Runnable versuche) {
        return modul(z, detail, studiengang, neu, versuche, null);
    }

    /** Wie oben; mit {@code material} steht der Link "Materialplan ›" dabei (Folien und Übungsblätter des Moduls planen). */
    static VBox modul(ModulZeile z, ModulDetail detail, Studiengang studiengang, Runnable neu, Runnable versuche, Runnable material) {
        return modul(z, detail, studiengang, neu, versuche, material, null);
    }

    /** Wie oben; {@code planen} öffnet den Klausur-Planer mit diesem Modul ("Versuch planen ›" in der Blase des Materialplan-Links); ohne gilt die Versuchsseite. */
    static VBox modul(ModulZeile z, ModulDetail detail, Studiengang studiengang, Runnable neu, Runnable versuche, Runnable material, Runnable planen) {
        return modul(z, detail, studiengang, neu, versuche, material, planen, null);
    }

    /** Wie oben; Runde 14 (B8): {@code notenbedarf} ist der fertige Satz aus der Prognose (null = keine Zeile). */
    static VBox modul(ModulZeile z, ModulDetail detail, Studiengang studiengang, Runnable neu, Runnable versuche, Runnable material, Runnable planen,
                      String notenbedarf) {
        return modul(z, detail, studiengang, neu, versuche, material, planen, notenbedarf, 0, null);
    }

    /** Wie oben; mit {@code notizen} steht „Notizen (n) ›“ dabei und öffnet die Notizen gefiltert auf dieses Modul (n = {@code notizAnzahl}). */
    static VBox modul(ModulZeile z, ModulDetail detail, Studiengang studiengang, Runnable neu, Runnable versuche, Runnable material, Runnable planen,
                      String notenbedarf, int notizAnzahl, Runnable notizen) {
        VBox box = TrackerRechts.rahmen();
        VBox erster = abschnittskopf(Sprache.t("Modul", "Module"));
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Modul", "Module"), z.name()));
        ModulFeldText.Zeile kuerzel = detail == null ? null : ModulFeldText.kuerzelZeile(detail);
        if (kuerzel != null) {
            box.getChildren().add(detailZeile(kuerzel));
        }
        box.getChildren().add(TrackerRechts.zeileMitKnoten(Sprache.t("Bereich", "Area"), BereichsChip.neu(z.bereichName(), z.bereichFarbe())));
        box.getChildren().add(TrackerRechts.zeile(Leistungseinheit.name(), PanelTexte.cp(z.creditPoints())));
        // Verbindliche Voraussetzungen als lesbarer Ausdruck ("A und (B oder C)"); ohne Voraussetzungen entfällt die Zeile.
        if (detail != null && !detail.voraussetzungen().istLeer()) {
            box.getChildren().add(TrackerRechts.zeile(VoraussetzungText.PANEL_ZEILE, detail.voraussetzungen().anzeige(),
                    VoraussetzungText.TIPP_PANEL));
        }
        box.getChildren().add(abschnittskopf(Sprache.t("Stand", "Status quo")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Status", "Status"), z.status().getAnzeigename()));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Versuche", "Attempts"), PanelTexte.versuche(z.fehlversuche(), z.maxVersuche()),
                Sprache.t("Fehlversuche von den erlaubten Versuchen.", "Failed attempts out of the allowed attempts.")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Note", "Grade"),
                Formularbausteine.leerAlsStrich(Notenformat.anzeige(z.status() == ModulStatus.BESTANDEN, z.note()))));
        if (notenbedarf != null) {
            javafx.scene.control.Label bedarf = new javafx.scene.control.Label(notenbedarf);
            bedarf.getStyleClass().add("notenbedarf");
            bedarf.setWrapText(true);
            bedarf.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            bedarf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.PrognoseText.NOTENBEDARF_TIPP));
            box.getChildren().add(bedarf);
        }
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Semester", "Semester"), semesterText(z, studiengang)));
        box.getChildren().add(abschnittskopf(Sprache.t("Gesamtnote", "Overall grade")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Wertung", "Weighting"),
                PanelTexte.wertungModul(z.wertung(), z.wirksameWertung(), z.bereichId() != null)));
        // Block "Aufwand" mit dem Link zur Rechenerklärung direkt darunter, vor den weiteren Angaben (nur bei Modulen mit CP).
        boolean mitAufwand = detail != null && z.creditPoints() > 0;
        if (mitAufwand) {
            box.getChildren().addAll(AufwandBlock.bauen(Aufwandsrechnung.berechne(z.creditPoints(), detail.info())));
        }
        java.util.List<ModulFeldText.Zeile> weitere = detail == null ? java.util.List.of() : ModulFeldText.zeilen(detail);
        if (!weitere.isEmpty()) {
            box.getChildren().add(abschnittskopf(ModulFeldText.BLOCK));
            weitere.forEach(zeile -> box.getChildren().add(detailZeile(zeile)));
        }
        if (versuche != null) {
            // Die Versuchsseite des gewählten Moduls (der Doppelklick in der Tabelle bearbeitet das Modul).
            box.getChildren().add(HilfeLink.aktion(PanelTexte.LINK_VERSUCHE, versuche));
        }
        if (material != null) {
            // Nur ein offenes Modul bekommt einen Materialplan; sonst ist der Link grau, der Klick zeigt eine Blase und öffnet nichts.
            box.getChildren().add(MaterialplanLink.neu(z.status(), material, planen != null ? planen : versuche));
        }
        if (notizen != null) {
            box.getChildren().add(HilfeLink.aktion(de.studienplaner.service.ProduktivText.notizenLink(notizAnzahl), notizen));
        }
        hinzufuegen(box, MODUL_HINZUFUEGEN, neu);
        return box;
    }

    /** Eine Zeile der weiteren Angaben; bei der Herkunft "Vorschlag" steht die kleine Marke dahinter. */
    private static javafx.scene.layout.HBox detailZeile(ModulFeldText.Zeile zeile) {
        javafx.scene.layout.HBox box = TrackerRechts.zeileMitMarke(zeile.name(), zeile.wert(),
                zeile.mitMarke() ? HerkunftMarke.vorschlag(zeile.herkunft()) : null);
        if (zeile.wertTooltip() != null) {
            ((javafx.scene.control.Label) box.getChildren().get(1)).setTooltip(TooltipFabrik.geteilt(zeile.wertTooltip()));
        }
        if (zeile.erklaerung() != null) {
            // Das "?" steht gleich hinter dem Namen und erklärt die Zeile in einfachen Worten.
            box.getChildren().add(1, HilfeSymbol.neu(zeile.erklaerung()));
        }
        return box;
    }

    /** Bestanden: das Semester des bestandenen Versuchs; sonst die eingeplanten Semester; sonst "nicht eingeplant". */
    private static String semesterText(ModulZeile z, Studiengang studiengang) {
        if (z.status() == ModulStatus.BESTANDEN) {
            return z.bestandenSemester() == null ? Sprache.t("nachgetragen", "added later") : z.bestandenSemester() + ".";
        }
        if (z.geplanteSemester().isEmpty()) {
            return Sprache.t("nicht eingeplant", "not planned");
        }
        return String.join(", ", z.geplanteSemester().stream().map(n -> n + ".").toList());
    }

    // ---------- Profile ----------

    /** Der Fuß von "Meine Profile": „Neues Profil erstellen“ öffnet das Onboarding (Runde 9: der Import liegt in den Einstellungen). */
    private static void profilKnoepfe(VBox box, Runnable neu) {
        PanelFuss.setzen(box, PanelFuss.knopf(PanelTexte.PROFIL_MANUELL, neu));
    }

    static VBox profilUebersicht(int anzahl, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        box.getChildren().add(TrackerRechts.hinweis(anzahl == 0
                ? Sprache.t("Noch kein Profil angelegt.", "No profile created yet.")
                : Sprache.t("Wähle ein Profil aus, um seine Statistik zu sehen.", "Choose a profile to see its statistics.")));
        if (anzahl > 0) {
            box.getChildren().add(abschnittskopf(Sprache.t("Alle Profile", "All profiles")));
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Profile", "Profiles"), String.valueOf(anzahl)));
        }
        profilKnoepfe(box, neu);
        return box;
    }

    static VBox profil(Studiengang p, Statistik s, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        VBox erster = abschnittskopf(Sprache.t("Profil", "Profile"));
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Studiengang", "Degree program"), p.getProfilName()));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Semester", "Semester"),
                p.getAktuellesSemester() + Sprache.t(" von ", " of ") + p.getRegelstudienzeit()));
        box.getChildren().add(abschnittskopf(Sprache.t("Fortschritt", "Progress")));
        box.getChildren().add(TrackerRechts.zeile(Leistungseinheit.name(), s.erreichteCp() + Sprache.t(" von ", " of ") + s.gesamtCp()));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Fortschritt", "Progress"), Math.round(s.fortschrittProzent()) + " %"));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Gesamtnote bisher", "Overall grade so far"),PanelTexte.gesamtnote(s.notenschnitt())));
        profilKnoepfe(box, neu);
        return box;
    }
}
