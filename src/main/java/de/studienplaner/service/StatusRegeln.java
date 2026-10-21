package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;

import java.time.LocalDate;
import java.util.List;

/**
 * DIE Stelle für alle Regeln zu Status, Datum und Vergütungsart (reine Logik, ohne Datenbank und ohne JavaFX). Service,
 * Zellbearbeitung, Formular, Statusmenü, Kalender-Kachel und Monatsformular fragen nur hier; so widersprechen sich die
 * Regeln nie.
 * <ul>
 *   <li><b>Erlaubte Werte</b> je Ebene: Einsatz mit Lohn und Einsatz ohne Job-Profil Geplant, Fertig, Abgeschickt, Erhalten,
 *       Ausgefallen; Einsatz mit Gehalt Geplant, Fertig, Krank, Ausgefallen; Monatszeile Gehalt Geplant und Erhalten. In der
 *       Zukunft nur Geplant und Ausgefallen (Monat: nur Geplant).</li>
 *   <li><b>Direkt setzen</b> (Statusmenü, Statusfeld): {@link #kannSetzen} nennt den Grund und den Ausweg, wenn ein Wert nicht
 *       geht.</li>
 *   <li><b>Datum ändern</b>: {@link #nachDatumsaenderung} blockiert nie. Liegt das neue Datum in der Zukunft und der Status passt
 *       dort nicht, wird er Geplant (Daten leer) mit einem HINWEIS; sonst bleibt er und seine Daten werden angepasst.</li>
 *   <li><b>Offen und Erinnerung</b>: {@link #offen} ist die einzige Definition von "noch nicht bezahlt";
 *       {@link #erinnerung} liefert den Satz der Warnung für Einsätze aus Vormonaten.</li>
 * </ul>
 */
public final class StatusRegeln {

    /** Wo der Status gilt. */
    public enum Ebene {
        EINSATZ_LOHN, EINSATZ_GEHALT, EINSATZ_OHNE_PROFIL, MONAT_GEHALT;

        /** Die Ebene eines Einsatzes; {@code null} = ohne Job-Profil. */
        public static Ebene einsatz(Verguetung verguetung) {
            return verguetung == null ? EINSATZ_OHNE_PROFIL : verguetung == Verguetung.GEHALT ? EINSATZ_GEHALT : EINSATZ_LOHN;
        }
    }

    /** Liegt das Datum vor, auf oder nach heute? */
    public enum Zeit {
        VERGANGENHEIT, HEUTE, ZUKUNFT;

        public static Zeit von(LocalDate datum, LocalDate heute) {
            return datum.isAfter(heute) ? ZUKUNFT : datum.isBefore(heute) ? VERGANGENHEIT : HEUTE;
        }
    }

    public static final String HINWEIS_ZUKUNFT = "Status wurde auf Geplant gesetzt, weil das Datum in der Zukunft liegt.";
    public static final String HINWEIS_VERGUETUNG = "Status wurde auf Geplant gesetzt, weil er zu dieser Vergütung nicht passt.";
    public static final String HINWEIS_DATEN = "Die Daten des Status wurden an das neue Datum angepasst.";
    public static final String ZUKUNFT_EINSATZ = "Dieser Einsatz liegt noch in der Zukunft. Wähle Geplant oder Ausgefallen; "
            + "alles andere geht ab dem Einsatztag.";
    public static final String ZUKUNFT_MONAT = "Dieser Monat hat noch nicht begonnen. Wähle Geplant; Erhalten geht ab dem "
            + "Monatsanfang.";
    public static final String NUR_GEHALT_EINSATZ = "Bei Gehalt gibt es für Einsätze nur Geplant, Fertig, Krank und "
            + "Ausgefallen. Die Zahlung trägst du in der Monatszeile ein.";
    public static final String KRANK_NUR_GEHALT = "Krank gibt es nur bei Gehalt-Job-Profilen. Wähle Fertig oder Ausgefallen.";
    public static final String NUR_GEHALT_MONAT = "Für das Gehalt gibt es nur Geplant und Erhalten. Wähle Erhalten, sobald "
            + "es da ist.";

    private StatusRegeln() {
    }

    // ---------- Erlaubte Werte ----------

    /** Alle Werte der Ebene, unabhängig vom Datum (so zeigt sie das Menü, unmögliche ausgegraut). */
    public static List<ArbeitStatus> alle(Ebene ebene) {
        return switch (ebene) {
            case EINSATZ_LOHN, EINSATZ_OHNE_PROFIL -> List.of(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG,
                    ArbeitStatus.ABGESCHICKT, ArbeitStatus.ERHALTEN, ArbeitStatus.AUSGEFALLEN);
            case EINSATZ_GEHALT -> List.of(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.KRANK,
                    ArbeitStatus.AUSGEFALLEN);
            case MONAT_GEHALT -> List.of(ArbeitStatus.GEPLANT, ArbeitStatus.ERHALTEN);
        };
    }

    /** Die Werte, die bei diesem Datum gelten: in der Zukunft nur Geplant und Ausgefallen (beim Monat nur Geplant). */
    public static List<ArbeitStatus> erlaubt(Ebene ebene, Zeit zeit) {
        if (zeit != Zeit.ZUKUNFT) {
            return alle(ebene);
        }
        return alle(ebene).stream().filter(s -> s == ArbeitStatus.GEPLANT
                || (s == ArbeitStatus.AUSGEFALLEN && ebene != Ebene.MONAT_GEHALT)).toList();
    }

    /** Wie {@link #erlaubt(Ebene, Zeit)} mit dem tatsächlichen Datum (bei der Monatszeile: Monatsanfang). */
    public static List<ArbeitStatus> erlaubt(Ebene ebene, LocalDate datum, LocalDate heute) {
        return erlaubt(ebene, Zeit.von(datum, heute));
    }

    /**
     * Darf dieser Status JETZT direkt gesetzt werden (Statusmenü, Statusfeld)? Der Grund nennt den Ausweg; null = ja.
     *
     * @param datum das tatsächliche Datum des Einsatzes bzw. der Monatsanfang
     */
    public static String kannSetzen(Ebene ebene, ArbeitStatus status, LocalDate datum, LocalDate heute) {
        if (!alle(ebene).contains(status)) {
            return switch (ebene) {
                case EINSATZ_GEHALT -> NUR_GEHALT_EINSATZ;
                case MONAT_GEHALT -> NUR_GEHALT_MONAT;
                default -> status == ArbeitStatus.KRANK ? KRANK_NUR_GEHALT : "Diesen Status gibt es hier nicht.";
            };
        }
        if (!erlaubt(ebene, datum, heute).contains(status)) {
            return ebene == Ebene.MONAT_GEHALT ? ZUKUNFT_MONAT : ZUKUNFT_EINSATZ;
        }
        return null;
    }

    // ---------- Datum ändern ----------

    /** Der Status und seine Daten nach einer Datumsänderung; {@code hinweis} ist null, wenn nichts angepasst wurde. */
    public record Ergebnis(ArbeitStatus status, StatusDaten daten, String hinweis) {
    }

    /**
     * Die Regel, wenn das Datum eines Einsatzes geändert wird. Nie ein Fehler: Liegt das neue Datum in der Zukunft und der
     * Status ist dort nicht erlaubt, wird er Geplant (Daten leer, HINWEIS). Sonst bleibt der Status, und seine Daten werden
     * so angepasst, dass sie wieder zusammenpassen (nicht vor dem Einsatz, Reihenfolge Fertig ≤ Abgeschickt ≤ Erhalten).
     * Fehlende Daten werden nicht erfunden.
     */
    public static Ergebnis nachDatumsaenderung(Ebene ebene, ArbeitStatus status, StatusDaten daten, LocalDate neuesDatum,
                                               LocalDate heute) {
        StatusDaten d = daten == null ? StatusDaten.LEER : daten;
        if (!alle(ebene).contains(status)) {
            return new Ergebnis(ArbeitStatus.GEPLANT, StatusDaten.LEER, HINWEIS_VERGUETUNG);
        }
        if (!erlaubt(ebene, neuesDatum, heute).contains(status)) {
            boolean schonGeplant = status == ArbeitStatus.GEPLANT;
            return new Ergebnis(ArbeitStatus.GEPLANT, StatusDaten.LEER, schonGeplant ? null : HINWEIS_ZUKUNFT);
        }
        StatusDaten bereinigt = StatusDaten.bereinigen(d, status);
        StatusDaten angepasst = StatusDaten.anDatumAnpassen(bereinigt, neuesDatum);
        return new Ergebnis(status, angepasst, angepasst.equals(bereinigt) ? null : HINWEIS_DATEN);
    }

    // ---------- Offen und Erinnerung ----------

    /**
     * Ist etwas noch nicht bezahlt? Lohn-Einsatz: Geplant mit vergangenem Datum, Fertig, Abgeschickt. Monatszeile Gehalt:
     * ein vergangener Monat, der nicht Erhalten ist. Nie offen: Einsätze mit Gehalt, ohne Job-Profil, Ausgefallene.
     *
     * @param datum Datum des Einsatzes bzw. Monatsanfang
     */
    public static boolean offen(Ebene ebene, ArbeitStatus status, LocalDate datum, LocalDate heute) {
        if (status == null) {
            return false;
        }
        return switch (ebene) {
            case EINSATZ_LOHN -> switch (status) {
                case GEPLANT -> datum.isBefore(heute);
                case FERTIG, ABGESCHICKT -> true;
                case ERHALTEN, AUSGEFALLEN, KRANK -> false;
            };
            case MONAT_GEHALT -> status != ArbeitStatus.ERHALTEN && datum.withDayOfMonth(1).isBefore(heute.withDayOfMonth(1));
            case EINSATZ_GEHALT, EINSATZ_OHNE_PROFIL -> false;
        };
    }

    /**
     * Der Satz der Erinnerung (WARNUNG, Feld STATUS) für einen offenen Lohn-Einsatz; null, wenn es keine gibt. Gilt nur
     * für Einsätze aus Vormonaten (die Auswahl trifft der Service).
     */
    public static String erinnerung(ArbeitStatus status, LocalDate datum, LocalDate abgeschicktAm, LocalDate heute) {
        if (!offen(Ebene.EINSATZ_LOHN, status, datum, heute)) {
            return null;
        }
        return switch (status) {
            case GEPLANT -> "Noch nicht als fertig markiert.";
            case FERTIG -> "Noch nicht abgeschickt.";
            case ABGESCHICKT -> abgeschicktAm == null ? "Noch nicht erhalten."
                    : "Noch nicht erhalten, seit " + tage(abgeschicktAm, heute) + " abgeschickt.";
            default -> null;
        };
    }

    private static String tage(LocalDate seit, LocalDate heute) {
        long tage = Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(seit, heute));
        return tage == 1 ? "1 Tag" : tage + " Tagen";
    }

    // ---------- Altwerte ----------

    /**
     * Der Monatsstatus, wie ihn die Oberfläche zeigt: Es gibt nur Geplant und Erhalten. Ältere gespeicherte Werte Fertig und
     * Abgeschickt werden als Geplant gelesen (in der Datenbank bleiben sie unverändert).
     */
    public static ArbeitStatus monatsAnzeige(ArbeitStatus gespeichert) {
        return gespeichert == ArbeitStatus.ERHALTEN ? ArbeitStatus.ERHALTEN : ArbeitStatus.GEPLANT;
    }
}
