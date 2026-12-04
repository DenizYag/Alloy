package de.studienplaner.ui;

import de.studienplaner.service.AufgabenTeile.Teil;
import de.studienplaner.service.AufgabenTeile.Typ;
import de.studienplaner.service.FristDringlichkeit;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.time.LocalDateTime;

/**
 * Die kleinen Symbole an Kacheln und in Listen des Kalenders an EINER Stelle: der Erledigt-Kreis bei Aufgaben und
 * Fristen und die rote Marke "überfällig". Die Seiten fragen nur "welches Symbol gehört zu diesem Termin?"; ob
 * es überhaupt eins gibt, steht im Termin (KalenderTermin.hatErledigtHaken), die Regeln im KalenderService.
 * <p>
 * Nach jeder Änderung läuft {@link #nachAenderung}: Die Seite lädt dann ihre Ansichten neu.
 */
final class KachelSymbole {

    /** Ab dieser Textfarbe gelten Kacheln als dunkel (weiße Symbole). */
    private static final String HELL = "#FFFFFF";
    private static final String DUNKEL = Tokenfarbe.hex("-token-text-grau"); // Runde 10: auf dunklen Kacheln hell

    private final KalenderService kalender;
    private final JobService job;
    private Runnable nachAenderung = () -> { };
    private java.util.function.Consumer<KalenderTermin> nachErledigt;

    KachelSymbole(KalenderService kalender, JobService job) {
        this.kalender = kalender;
        this.job = job;
    }

    /** Legt fest, was nach einer Änderung passiert (die Seite lädt neu). */
    void nachAenderung(Runnable aktion) {
        this.nachAenderung = aktion;
    }

    /** Randfarbe des offenen Kreises: weiß auf Kacheln mit weißem Text, sonst dunkelgrau. */
    static String randFarbe(String textFarbe) {
        return "white".equalsIgnoreCase(textFarbe) || HELL.equalsIgnoreCase(textFarbe) ? HELL : DUNKEL;
    }

    /**
     * Das Symbol für einen Termin: der Erledigt-Kreis bei Aufgaben und Fristen, das Statussymbol (mit Menü) bei
     * Arbeitstermine ohne Gehalt-Job, sonst null.
     *
     * @param textFarbe Textfarbe der Kachel ("white" oder dunkel), bestimmt die Randfarbe des offenen Kreises und ob das
     *                  Statussymbol einen weißen Grund bekommt
     * @param groesse   Kantenlänge in Pixeln
     */
    Node fuer(KalenderTermin termin, String textFarbe, double groesse) {
        if (termin.hatErledigtHaken()) {
            return erledigtKreis(termin, textFarbe, groesse);
        }
        if (termin.arbeit() != null && termin.arbeit().hatStatusSymbol()) {
            return StatusSymbol.symbol(termin.arbeit().status(), termin.arbeit().daten(), kalender.heute(), groesse,
                    "white".equalsIgnoreCase(textFarbe),
                    termin.arbeit().statusWerte(termin.start().toLocalDate(), kalender.heute()),
                    neu -> statusSetzen(termin.eintragId(), termin.ursprung(), neu));
        }
        return null;
    }

    /** Setzt den Status eines Arbeitstermins; ein Fehler (z. B. Zukunft) erscheint als FEHLER im Statusband. */
    void statusSetzen(Long eintragId, java.time.LocalDate datum, de.studienplaner.model.ArbeitStatus status) {
        try {
            job.statusSetzen(eintragId, datum, status);
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
        }
        nachAenderung.run();
    }

    /** Wie {@link #fuer}, aber nur an Teilen, an denen er stehen soll: nicht am START einer mehrtägigen Aufgabe. */
    Node fuer(Teil teil, String textFarbe, double groesse) {
        if (teil.typ() == Typ.START) {
            return null;
        }
        return fuer(teil.termin(), textFarbe, groesse);
    }

    private Node erledigtKreis(KalenderTermin termin, String textFarbe, double groesse) {
        return new ErledigtSymbol(termin.abgehakt(), randFarbe(textFarbe), groesse, () -> umschalten(termin));
    }

    /**
     * Schaltet das Vorkommen um; ein Fehler erscheint als FEHLER im Statusband. Bei Erfolg wird nur der betroffene
     * Eintrag neu gezeichnet ({@link #beiErledigt}); Reihenfolge, Scrollposition und Auswahl der Listen bleiben.
     * Ohne gesetzte Aktion lädt die Seite wie bei anderen Änderungen komplett neu.
     */
    private void umschalten(KalenderTermin termin) {
        boolean neu = !termin.abgehakt();
        try {
            kalender.erledigtSetzen(termin.eintragId(), termin.ursprungStart(), neu);
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            nachAenderung.run();
            return;
        }
        if (nachErledigt != null) {
            nachErledigt.accept(termin.mitErledigt(neu));
        } else {
            nachAenderung.run();
        }
        Fortschrittsmelder.melden(); // Box "Lernfortschritt", Reiter "Heute", Bilanz und Materialplan rechnen sofort neu (überall, wo der Haken sitzt)
    }

    /** Legt fest, was nach dem Umschalten eines Vorkommens geschieht: Es bekommt den Termin mit neuem Zustand. */
    void beiErledigt(java.util.function.Consumer<KalenderTermin> aktion) {
        this.nachErledigt = aktion;
    }

    /**
     * Ist dieses Teil überfällig (offen, Ende vor jetzt)? Der START einer Aufgabe ist es nie; nur das Ende zählt.
     */
    static boolean ueberfaellig(Teil teil, LocalDateTime jetzt) {
        if (teil.typ() == Typ.START) {
            return false;
        }
        FristDringlichkeit.Frist frist = FristDringlichkeit.von(teil.termin(), jetzt);
        return frist != null && frist.ueberfaellig();
    }

    /** Kleine rote Marke (Kreis mit "!") für das Ende einer überfälligen Aufgabe; der Tooltip sagt "Überfällig". */
    static Node ueberfaelligMarke(double groesse) {
        Circle kreis = new Circle(groesse / 2 - 0.5, Color.web("#C62828"));
        kreis.setStroke(Color.WHITE);
        kreis.setStrokeWidth(1);
        Label ausruf = new Label("!");
        ausruf.setStyle("-fx-font-size: " + Math.max(7, Math.round(groesse * 0.7)) + "px; -fx-font-weight: bold;"
                + " -fx-text-fill: -token-auf-farbe;");
        StackPane marke = new StackPane(kreis, ausruf);
        marke.setMinSize(groesse, groesse);
        marke.setPrefSize(groesse, groesse);
        marke.setMaxSize(groesse, groesse);
        Tooltip.install(marke, TooltipFabrik.geteilt(de.studienplaner.service.Sprache.t("Überfällig", "Overdue")));
        return marke;
    }
}
