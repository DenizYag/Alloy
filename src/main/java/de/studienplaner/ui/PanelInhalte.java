package de.studienplaner.ui;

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
                ? "Noch kein Modulbereich angelegt."
                : "Wähle einen Modulbereich aus, um seine Statistik zu sehen."));
        box.getChildren().add(abschnittskopf("Dein Studium"));
        box.getChildren().add(TrackerRechts.zeile("Erreicht", d.erreichtText()));
        box.getChildren().add(TrackerRechts.balken(d.fortschrittProzent()));
        box.getChildren().add(TrackerRechts.zeile("Offen", d.offenText(),
                Leistungseinheit.text("Gesamt-{LP} des Profils minus erreichte {LP}.")));
        if (d.hatBereiche()) {
            box.getChildren().add(TrackerRechts.zeile("Bereiche abgeschlossen", d.abgeschlossenText(),
                    Leistungseinheit.text("Bereiche, in denen du die nötigen {LP} erreicht hast.")));
        }
        box.getChildren().add(TrackerRechts.zeile("Gesamtnote", d.gesamtnoteText(),
                "Nach den Regeln der Gesamtnote (Wertung der Module)."));
        // Nur bei Abweichung der nötigen LP von den Gesamt-LP steht ein ruhiger Hinweis; passt alles, entfällt die Zeile.
        if (d.verteilungHinweis() != null) {
            box.getChildren().add(TrackerRechts.hinweis(d.verteilungHinweis()));
        }
        hinzufuegen(box, "Modulbereich hinzufügen", neu);
        return box;
    }

    static VBox bereich(BereichFortschritt f, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        VBox erster = abschnittskopf("Modulbereich");
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeileMitKnoten("Name", BereichsChip.neu(f.name(), f.farbe())));
        box.getChildren().add(TrackerRechts.zeile("Wertung", PanelTexte.wertungBereich(f.wertung())));
        box.getChildren().add(abschnittskopf("Fortschritt"));
        box.getChildren().add(TrackerRechts.zeile("Erreicht", f.erreichtText()));
        if (f.hatVorgabe()) {
            box.getChildren().add(TrackerRechts.balken(f.fortschrittProzent()));
        }
        box.getChildren().add(TrackerRechts.zeile("Offen", f.offenText(), Leistungseinheit.text("Nötige {LP} des Bereichs minus erreichte {LP}.")));
        if (f.statusText() != null) {
            box.getChildren().add(TrackerRechts.zeile("Status", f.statusText()));
        }
        box.getChildren().add(abschnittskopf("Module"));
        box.getChildren().add(TrackerRechts.zeile("Bestanden", f.bestandenText()));
        if (f.zurAuswahlText() != null) {
            box.getChildren().add(TrackerRechts.zeile("Zur Auswahl", f.zurAuswahlText(),
                    Leistungseinheit.text("Die Module des Bereichs bringen zusammen mehr {LP}, als nötig sind: Du wählst daraus.")));
        }
        box.getChildren().add(TrackerRechts.zeile("Ø-Note", PanelTexte.durchschnitt(f.notenschnitt()),
                Leistungseinheit.text("Nur Module mit Note, nach {LP} gewichtet.")));
        hinzufuegen(box, "Modulbereich hinzufügen", neu);
        return box;
    }

    // ---------- Module ----------

    static VBox modulUebersicht(ModulUebersicht u, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        box.getChildren().add(TrackerRechts.hinweis(u.anzahl() == 0
                ? "Noch kein Modul angelegt."
                : "Wähle ein Modul aus, um seine Statistik zu sehen."));
        if (u.anzahl() > 0) {
            VBox kopf = abschnittskopf("Alle Module");
            box.getChildren().add(kopf);
            box.getChildren().add(TrackerRechts.zeile("Module", String.valueOf(u.anzahl())));
            box.getChildren().add(TrackerRechts.zeile(Leistungseinheit.text("{LP} bestanden"), PanelTexte.cp(u.lpBestanden())));
            box.getChildren().add(TrackerRechts.zeile("Offen", OffeneLp.text(u.lpOffen(), u.gesamtCp()),
                    Leistungseinheit.text("Gesamt-{LP} des Profils minus erreichte {LP}.")));
            box.getChildren().add(TrackerRechts.zeile("Gesamtnote bisher", PanelTexte.gesamtnote(u.gesamtnote()),
                    "Nach den Regeln der Gesamtnote (Wertung der Module)."));
        }
        hinzufuegen(box, "Modul hinzufügen", neu);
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
        VBox erster = abschnittskopf("Modul");
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeile("Modul", z.name()));
        ModulFeldText.Zeile kuerzel = detail == null ? null : ModulFeldText.kuerzelZeile(detail);
        if (kuerzel != null) {
            box.getChildren().add(detailZeile(kuerzel));
        }
        box.getChildren().add(TrackerRechts.zeileMitKnoten("Bereich", BereichsChip.neu(z.bereichName(), z.bereichFarbe())));
        box.getChildren().add(TrackerRechts.zeile(Leistungseinheit.name(), PanelTexte.cp(z.creditPoints())));
        // Verbindliche Voraussetzungen als lesbarer Ausdruck ("A und (B oder C)"); ohne Voraussetzungen entfällt die Zeile.
        if (detail != null && !detail.voraussetzungen().istLeer()) {
            box.getChildren().add(TrackerRechts.zeile(VoraussetzungText.PANEL_ZEILE, detail.voraussetzungen().anzeige(),
                    VoraussetzungText.TIPP_PANEL));
        }
        box.getChildren().add(abschnittskopf("Stand"));
        box.getChildren().add(TrackerRechts.zeile("Status", z.status().getAnzeigename()));
        box.getChildren().add(TrackerRechts.zeile("Versuche", PanelTexte.versuche(z.fehlversuche(), z.maxVersuche()),
                "Fehlversuche von den erlaubten Versuchen."));
        box.getChildren().add(TrackerRechts.zeile("Note",
                Formularbausteine.leerAlsStrich(Notenformat.anzeige(z.status() == ModulStatus.BESTANDEN, z.note()))));
        if (notenbedarf != null) {
            javafx.scene.control.Label bedarf = new javafx.scene.control.Label(notenbedarf);
            bedarf.getStyleClass().add("notenbedarf");
            bedarf.setWrapText(true);
            bedarf.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            bedarf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.PrognoseText.NOTENBEDARF_TIPP));
            box.getChildren().add(bedarf);
        }
        box.getChildren().add(TrackerRechts.zeile("Semester", semesterText(z, studiengang)));
        box.getChildren().add(abschnittskopf("Gesamtnote"));
        box.getChildren().add(TrackerRechts.zeile("Wertung",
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
        hinzufuegen(box, "Modul hinzufügen", neu);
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
            return z.bestandenSemester() == null ? "nachgetragen" : z.bestandenSemester() + ".";
        }
        if (z.geplanteSemester().isEmpty()) {
            return "nicht eingeplant";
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
                ? "Noch kein Profil angelegt."
                : "Wähle ein Profil aus, um seine Statistik zu sehen."));
        if (anzahl > 0) {
            box.getChildren().add(abschnittskopf("Alle Profile"));
            box.getChildren().add(TrackerRechts.zeile("Profile", String.valueOf(anzahl)));
        }
        profilKnoepfe(box, neu);
        return box;
    }

    static VBox profil(Studiengang p, Statistik s, Runnable neu) {
        VBox box = TrackerRechts.rahmen();
        VBox erster = abschnittskopf("Profil");
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeile("Studiengang", p.getProfilName()));
        box.getChildren().add(TrackerRechts.zeile("Semester",
                p.getAktuellesSemester() + " von " + p.getRegelstudienzeit()));
        box.getChildren().add(abschnittskopf("Fortschritt"));
        box.getChildren().add(TrackerRechts.zeile(Leistungseinheit.name(), s.erreichteCp() + " von " + s.gesamtCp()));
        box.getChildren().add(TrackerRechts.zeile("Fortschritt", Math.round(s.fortschrittProzent()) + " %"));
        box.getChildren().add(TrackerRechts.zeile("Gesamtnote bisher", PanelTexte.gesamtnote(s.notenschnitt())));
        profilKnoepfe(box, neu);
        return box;
    }
}
