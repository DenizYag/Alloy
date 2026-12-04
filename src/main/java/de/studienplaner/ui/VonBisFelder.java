package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StatusDatenFreigabe.Feld;
import de.studienplaner.service.VonBisAbgleich;
import de.studienplaner.service.VonBisAbgleich.DatumPaar;
import de.studienplaner.service.VonBisAbgleich.ZeitPaar;
import de.studienplaner.service.VonBisAbgleich.ZeitpunktPaar;
import javafx.event.ActionEvent;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Hängt die Regeln des {@link VonBisAbgleich} an die Felder eines Formulars (die EINE Stelle für jedes Paar "Von … Bis" der
 * App). Der Abgleich läuft erst, wenn der Nutzer ein Feld fertig geändert hat: ein Datum gewählt oder getippt und das Feld
 * verlassen (oder Enter) bzw. eine Uhrzeit eingegeben und das Feld verlassen; nicht bei jedem Tastendruck, nie beim Laden eines
 * Formulars (dabei bekommt kein Feld Fokus), und nie mit einer Fehlermeldung. Was der Abgleich in einem anderen Feld ändert,
 * nennt ein HINWEIS im Statusband ("Bis wurde angepasst."); die Änderung zählt als Änderung für die Rückfrage, weil sie im Text
 * des Feldes steht.
 */
final class VonBisFelder {

    private VonBisFelder() {
    }

    // ---------- Beobachten: "Der Nutzer hat dieses Feld fertig geändert" ----------

    /**
     * Ruft {@code nachAenderung}, wenn der Nutzer das Datumsfeld fertig geändert hat (Datum gewählt, Feld verlassen oder Enter) und
     * der Text sich seit Beginn der Bearbeitung unterscheidet. {@code beiBeginn} läuft, wenn die Bearbeitung beginnt.
     */
    static void beiAenderung(DatePicker feld, Runnable beiBeginn, Runnable nachAenderung) {
        String[] stand = {null};
        Runnable start = () -> {
            if (stand[0] == null) {
                stand[0] = feld.getEditor().getText();
                beiBeginn.run();
            }
        };
        Runnable ende = () -> {
            String vorher = stand[0];
            stand[0] = null;
            if (vorher != null && !vorher.equals(feld.getEditor().getText())) {
                nachAenderung.run();
            }
        };
        feld.getEditor().focusedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt) {
                start.run();
            } else if (!feld.isShowing()) {
                ende.run(); // beim Öffnen des Kalenders verliert der Editor den Fokus: Das ist noch kein Ende
            }
        });
        feld.showingProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt) {
                start.run();
            } else {
                ende.run();
            }
        });
        feld.getEditor().addEventHandler(ActionEvent.ACTION, event -> {
            ende.run();
            start.run();
        });
    }

    /** Wie oben für ein Uhrzeitfeld (Fokus gewonnen, Fokus verloren oder Enter). */
    static void beiAenderung(TextField feld, Runnable beiBeginn, Runnable nachAenderung) {
        String[] stand = {null};
        Runnable start = () -> {
            if (stand[0] == null) {
                stand[0] = feld.getText();
                beiBeginn.run();
            }
        };
        Runnable ende = () -> {
            String vorher = stand[0];
            stand[0] = null;
            if (vorher != null && !vorher.equals(feld.getText())) {
                nachAenderung.run();
            }
        };
        feld.focusedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt) {
                start.run();
            } else {
                ende.run();
            }
        });
        feld.addEventHandler(ActionEvent.ACTION, event -> {
            ende.run();
            start.run();
        });
    }

    // ---------- Lesen und Schreiben ----------

    /** Das Datum des Feldes; null, wenn es leer oder ungültig ist (dann gleicht nichts ab, es gibt keinen Fehler). */
    static LocalDate datum(DatePicker feld) {
        try {
            return Datumsformat.datumLesen(feld.getEditor().getText());
        } catch (IllegalArgumentException ungueltig) {
            return null;
        }
    }

    /** Die Uhrzeit des Feldes; null, wenn es leer oder ungültig ist. */
    static LocalTime zeit(TextField feld) {
        try {
            return Datumsformat.uhrzeitOptional(feld.getText());
        } catch (IllegalArgumentException ungueltig) {
            return null;
        }
    }

    private static LocalDateTime zeitpunkt(DatePicker datum, TextField uhr) {
        LocalDate tag = datum(datum);
        LocalTime zeit = zeit(uhr);
        return tag == null || zeit == null ? null : tag.atTime(zeit);
    }

    /** Nennt dem Nutzer, was angepasst wurde (HINWEIS im Statusband). */
    static void hinweis(List<String> namen) {
        if (!namen.isEmpty()) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, VonBisAbgleich.hinweis(namen));
        }
    }

    private static void hinweis(String name) {
        hinweis(List.of(name));
    }

    // ---------- Datum von / bis ----------

    /** Paar "Von" und "Bis" aus zwei Datumsfeldern; {@code aktiv} sagt, ob das Paar gerade gilt (sonst bleibt alles, wie es ist). */
    static void datumsPaar(DatePicker von, DatePicker bis, String vonName, String bisName, BooleanSupplier aktiv) {
        beiAenderung(von, () -> { }, () -> {
            if (aktiv.getAsBoolean()) {
                DatumPaar neu = VonBisAbgleich.datumNachVon(datum(von), datum(bis));
                if (neu.bis() != null && !neu.bis().equals(datum(bis))) {
                    KalenderFormular.datumSetzen(bis, neu.bis());
                    hinweis(bisName);
                }
            }
        });
        beiAenderung(bis, () -> { }, () -> {
            if (aktiv.getAsBoolean()) {
                DatumPaar neu = VonBisAbgleich.datumNachBis(datum(von), datum(bis));
                if (neu.von() != null && !neu.von().equals(datum(von))) {
                    KalenderFormular.datumSetzen(von, neu.von());
                    hinweis(vonName);
                }
            }
        });
    }

    // ---------- Uhrzeit Beginn / Ende ----------

    /** Paar "Beginn" und "Ende" aus zwei Uhrzeitfeldern am selben Tag. */
    static void zeitPaar(TextField beginn, TextField ende, String beginnName, String endeName, BooleanSupplier aktiv) {
        zeitPaar(beginn, ende, beginnName, endeName, aktiv, false);
    }

    /** P7: Mit {@code ueberNacht} (Arbeit) darf das Ende vor dem Beginn liegen (Folgetag); dann zieht nur Ende gleich Beginn mit. */
    static void zeitPaar(TextField beginn, TextField ende, String beginnName, String endeName, BooleanSupplier aktiv, boolean ueberNacht) {
        Duration[] dauer = {null};
        Runnable merken = () -> dauer[0] = ueberNacht ? Duration.ofMinutes(ArbeitRechnung.minuten(zeit(beginn), zeit(ende)))
                : VonBisAbgleich.dauer(zeit(beginn), zeit(ende));
        beiAenderung(beginn, merken, () -> {
            if (aktiv.getAsBoolean()) {
                ZeitPaar neu = ueberNacht ? VonBisAbgleich.zeitNachBeginnUeberNacht(zeit(beginn), zeit(ende), dauer[0])
                        : VonBisAbgleich.zeitNachBeginn(zeit(beginn), zeit(ende), dauer[0]);
                if (neu.ende() != null && !neu.ende().equals(zeit(ende))) {
                    ende.setText(Datumsformat.uhrzeit(neu.ende()));
                    hinweis(endeName);
                }
            }
        });
        beiAenderung(ende, merken, () -> {
            if (aktiv.getAsBoolean()) {
                ZeitPaar neu = ueberNacht ? VonBisAbgleich.zeitNachEndeUeberNacht(zeit(beginn), zeit(ende), dauer[0])
                        : VonBisAbgleich.zeitNachEnde(zeit(beginn), zeit(ende), dauer[0]);
                if (neu.beginn() != null && !neu.beginn().equals(zeit(beginn))) {
                    beginn.setText(Datumsformat.uhrzeit(neu.beginn()));
                    hinweis(beginnName);
                }
            }
        });
    }

    // ---------- Datum und Uhrzeit von / bis ----------

    /** Paar aus zwei Zeitpunkten (je Datum und Uhrzeit), z. B. "Verfügbar ab" und "Frist" einer einmaligen Aufgabe. */
    static void zeitpunktPaar(DatePicker vonDatum, TextField vonUhr, DatePicker bisDatum, TextField bisUhr, String vonName,
                              String bisName, BooleanSupplier aktiv) {
        Duration[] dauer = {null};
        Runnable merken = () -> dauer[0] = VonBisAbgleich.dauer(zeitpunkt(vonDatum, vonUhr), zeitpunkt(bisDatum, bisUhr));
        Runnable nachVon = () -> {
            if (aktiv.getAsBoolean()) {
                ZeitpunktPaar neu = VonBisAbgleich.zeitpunktNachVon(zeitpunkt(vonDatum, vonUhr),
                        zeitpunkt(bisDatum, bisUhr), dauer[0]);
                schreiben(neu.bis(), bisDatum, bisUhr, bisName);
            }
        };
        Runnable nachBis = () -> {
            if (aktiv.getAsBoolean()) {
                ZeitpunktPaar neu = VonBisAbgleich.zeitpunktNachBis(zeitpunkt(vonDatum, vonUhr),
                        zeitpunkt(bisDatum, bisUhr), dauer[0]);
                schreiben(neu.von(), vonDatum, vonUhr, vonName);
            }
        };
        beiAenderung(vonDatum, merken, nachVon);
        beiAenderung(vonUhr, merken, nachVon);
        beiAenderung(bisDatum, merken, nachBis);
        beiAenderung(bisUhr, merken, nachBis);
    }

    private static void schreiben(LocalDateTime neu, DatePicker datum, TextField uhr, String name) {
        if (neu != null && !neu.equals(zeitpunkt(datum, uhr))) {
            KalenderFormular.datumSetzen(datum, neu.toLocalDate());
            uhr.setText(Datumsformat.uhrzeit(neu.toLocalTime()));
            hinweis(name);
        }
    }

    // ---------- Status-Daten ----------

    /** Die drei Daten "Fertig am" ≤ "Abgeschickt am" ≤ "Erhalten am": Ein später gesetztes früheres Datum zieht die anderen mit. */
    static void statusPaar(DatePicker fertig, DatePicker abgeschickt, DatePicker erhalten) {
        DatePicker[] felder = {fertig, abgeschickt, erhalten};
        String[] namen = {Sprache.t("Fertig am", "Done on"), Sprache.t("Abgeschickt am", "Submitted on"), Sprache.t("Erhalten am", "Received on")};
        for (Feld art : Feld.values()) {
            beiAenderung(felder[art.ordinal()], () -> { }, () -> {
                StatusDaten vorher = new StatusDaten(datum(fertig), datum(abgeschickt), datum(erhalten));
                StatusDaten neu = VonBisAbgleich.statusNachAenderung(vorher, art);
                LocalDate[] alt = {vorher.fertigAm(), vorher.abgeschicktAm(), vorher.erhaltenAm()};
                LocalDate[] jetzt = {neu.fertigAm(), neu.abgeschicktAm(), neu.erhaltenAm()};
                List<String> geaendert = new ArrayList<>();
                for (int i = 0; i < felder.length; i++) {
                    if (jetzt[i] != null && !jetzt[i].equals(alt[i])) {
                        KalenderFormular.datumSetzen(felder[i], jetzt[i]);
                        geaendert.add(namen[i]);
                    }
                }
                hinweis(geaendert);
            });
        }
    }
}
