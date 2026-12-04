package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;

import java.time.LocalDate;
import java.time.YearMonth;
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
        EINSATZ_LOHN, EINSATZ_GEHALT, EINSATZ_OHNE_PROFIL, MONAT_GEHALT, MONAT_LOHN;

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

    public static final String HINWEIS_ZUKUNFT = Sprache.t("Status wurde auf Geplant gesetzt, weil das Datum in der Zukunft liegt.",
            "Status was set to Planned because the date is in the future.");
    public static final String HINWEIS_VERGUETUNG = Sprache.t("Status wurde auf Geplant gesetzt, weil er zu dieser Vergütung nicht passt.",
            "Status was set to Planned because it does not fit this pay type.");
    public static final String HINWEIS_DATEN = Sprache.t("Das Datum im Status wurde auf den neuen Einsatztag angehoben.",
            "The status date was moved to the new shift day.");
    public static final String HINWEIS_KLAMMER = Sprache.t("Datum wurde auf den Tag des Einsatzes gesetzt.",
            "Date was set to the day of the shift.");
    public static final String HINWEIS_KLAMMER_MONAT = Sprache.t("Datum wurde auf den Monatsanfang gesetzt.",
            "Date was set to the start of the month.");
    public static final String ZUKUNFT_EINSATZ = Sprache.t("Dieser Einsatz liegt noch in der Zukunft. Wähle Geplant oder Ausgefallen; "
            + "alles andere geht ab dem Einsatztag.",
            "This shift is still in the future. Choose Planned or Cancelled; "
            + "everything else is possible from the shift day.");
    public static final String LOHN_MONAT_GRUND = Sprache.t("Ergibt sich aus den Einsätzen: erst wenn alle Einsätze des Monats "
            + "Erhalten sind, steht hier Erhalten.",
            "Derived from the shifts: this shows Received only once all shifts of the month "
            + "are Received.");
    public static final String NUR_GEHALT_EINSATZ = Sprache.t("Bei Gehalt gibt es für Einsätze nur Geplant, Fertig, Krank und "
            + "Ausgefallen. Die Zahlung trägst du in der Monatszeile ein.",
            "With a salary, shifts can only be Planned, Done, Sick or "
            + "Cancelled. Enter the payment in the month row.");
    public static final String KRANK_NUR_GEHALT = Sprache.t("Krank gibt es nur bei Gehalt-Job-Profilen. Wähle Fertig oder Ausgefallen.",
            "Sick exists only for salary job profiles. Choose Done or Cancelled.");
    public static final String NUR_GEHALT_MONAT = Sprache.t("Für das Gehalt gibt es nur Geplant, Fertig und Erhalten. Wähle einen dieser "
            + "Werte.",
            "For a salary there is only Planned, Done and Received. Choose one of "
            + "these.");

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
            case MONAT_GEHALT, MONAT_LOHN -> List.of(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.ERHALTEN);
        };
    }

    /** Kann der Nutzer den Status dieser Ebene selbst setzen? Die Monatszeile bei Lohn ergibt sich nur aus den Einsätzen. */
    public static boolean bedienbar(Ebene ebene) {
        return ebene != Ebene.MONAT_LOHN;
    }

    /**
     * Die Werte, die bei diesem Datum gelten: in der Zukunft nur Geplant und Ausgefallen. Die Monatszeile bei Gehalt kennt
     * keine Zukunftsregel ("Erhalten" geht jederzeit); die bei Lohn ist nicht bedienbar (leer).
     */
    public static List<ArbeitStatus> erlaubt(Ebene ebene, Zeit zeit) {
        if (ebene == Ebene.MONAT_LOHN) {
            return List.of();
        }
        if (zeit != Zeit.ZUKUNFT || ebene == Ebene.MONAT_GEHALT) {
            return alle(ebene);
        }
        return alle(ebene).stream().filter(s -> s == ArbeitStatus.GEPLANT || s == ArbeitStatus.AUSGEFALLEN).toList();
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
        if (ebene == Ebene.MONAT_LOHN) {
            return LOHN_MONAT_GRUND;
        }
        if (!alle(ebene).contains(status)) {
            return switch (ebene) {
                case EINSATZ_GEHALT -> NUR_GEHALT_EINSATZ;
                case MONAT_GEHALT -> NUR_GEHALT_MONAT;
                default -> status == ArbeitStatus.KRANK ? KRANK_NUR_GEHALT : Sprache.t("Diesen Status gibt es hier nicht.", "This status does not exist here.");
            };
        }
        if (!erlaubt(ebene, datum, heute).contains(status)) {
            return ZUKUNFT_EINSATZ;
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
        StatusDaten angepasst = StatusDaten.klammern(bereinigt, neuesDatum);
        return new Ergebnis(status, angepasst, angepasst.equals(bereinigt) ? null : HINWEIS_DATEN);
    }

    /**
     * Die Daten, die der Nutzer für einen Status eingibt: Kein Datum liegt vor dem Einsatz (bei der Monatszeile vor dem
     * Monatsanfang) und die Reihenfolge Fertig ≤ Abgeschickt ≤ Erhalten stimmt. Zu frühe Daten rücken nach unten, mit HINWEIS,
     * nie mit Fehler.
     *
     * @param untergrenze der Tag des Einsatzes bzw. der erste Tag des Monats
     */
    public static Ergebnis datenKlammern(ArbeitStatus status, StatusDaten daten, LocalDate untergrenze, String hinweis) {
        StatusDaten bereinigt = StatusDaten.bereinigen(daten == null ? StatusDaten.LEER : daten, status);
        StatusDaten geklammert = StatusDaten.klammern(bereinigt, untergrenze);
        return new Ergebnis(status, geklammert, geklammert.equals(bereinigt) ? null : hinweis);
    }

    /**
     * Die Daten im Formular der Gehaltszahlung nach dem Wechsel des Status: Der neue Status bekommt das Standarddatum (heute, nicht vor
     * dem Monatsanfang), wenn er noch keins hat; bei Erhalten bekommt auch ein leeres "Fertig am" dieses Datum; die Daten späterer
     * Status werden geleert; "Erhalten am" liegt nie vor "Fertig am" (Anheben mit HINWEIS).
     */
    public static Ergebnis monatsDatenNachWechsel(StatusDaten alt, ArbeitStatus neu, YearMonth monat, LocalDate heute) {
        LocalDate standard = StandardDatum.monatsStatus(monat, heute);
        StatusDaten gewechselt = StatusDaten.nachWechsel(alt == null ? StatusDaten.LEER : alt, neu, standard);
        if (neu == ArbeitStatus.ERHALTEN && gewechselt.fertigAm() == null) {
            gewechselt = new StatusDaten(standard, null, gewechselt.erhaltenAm());
        }
        StatusDaten geklammert = StatusDaten.klammern(gewechselt, monat.atDay(1));
        LocalDate anfang = monat.atDay(1);
        boolean zuFrueh = gewechselt.fertigAm() != null && gewechselt.fertigAm().isBefore(anfang)
                || gewechselt.erhaltenAm() != null && gewechselt.erhaltenAm().isBefore(anfang);
        String hinweis = geklammert.equals(gewechselt) ? null
                : zuFrueh ? HINWEIS_KLAMMER_MONAT : Sprache.t("Erhalten am wurde auf Fertig am gesetzt.", "Received on was set to Done on.");
        return new Ergebnis(neu, geklammert, hinweis);
    }

    /**
     * Die späteste wählbare Tag für "Erhalten am" der Monatszeile: heute; bei einem Monat, der noch nicht begonnen hat, gibt es keine
     * Obergrenze ({@code null}), weil "Erhalten" jederzeit geht (das Datum rückt dann auf den Monatsanfang).
     */
    public static LocalDate erhaltenObergrenze(LocalDate monatsanfang, LocalDate heute) {
        return monatsanfang.isAfter(heute) ? null : heute;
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
            case EINSATZ_GEHALT, EINSATZ_OHNE_PROFIL, MONAT_LOHN -> false;
        };
    }

    /**
     * Runde 13c: Wartet ein Lohn-Einsatz auf Geld? Offen ({@link #offen}) und schon gearbeitet: Fertig oder Abgeschickt. Ein vergangener, nie
     * bestätigter Geplant-Einsatz ist eine Erinnerung, aber kein offener Posten für den Lohneingang.
     */
    public static boolean wartetAufGeld(ArbeitStatus status, LocalDate datum, LocalDate heute) {
        return status != ArbeitStatus.GEPLANT && offen(Ebene.EINSATZ_LOHN, status, datum, heute);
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
            case GEPLANT -> Sprache.t("Noch nicht als fertig markiert.", "Not yet marked as done.");
            case FERTIG -> Sprache.t("Noch nicht abgeschickt.", "Not yet sent.");
            case ABGESCHICKT -> abgeschicktAm == null ? Sprache.t("Noch nicht erhalten.", "Not yet received.")
                    : Sprache.englisch() ? "Not yet received, sent " + tage(abgeschicktAm, heute) + " ago."
                    : "Noch nicht erhalten, seit " + tage(abgeschicktAm, heute) + " abgeschickt.";
            default -> null;
        };
    }

    private static String tage(LocalDate seit, LocalDate heute) {
        long tage = Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(seit, heute));
        if (Sprache.englisch()) {
            return tage == 1 ? "1 day" : tage + " days";
        }
        return tage == 1 ? "1 Tag" : tage + " Tagen";
    }

    // ---------- Status der Monatszeile ----------

    /**
     * Der Status der Monatszeile, immer aus den Einsätzen des Monats abgeleitet (Ausgefallene zählen nicht mit).
     * <ul>
     *   <li>Lohn: alle Einsätze Erhalten ergibt Erhalten; alle mindestens Fertig (Fertig, Abgeschickt, Erhalten) ergibt Fertig;
     *       sonst Geplant. Ohne Einsätze gibt es keine Zeile ({@code null}).</li>
     *   <li>Gehalt: Hat der Nutzer Erhalten gesetzt, gilt Erhalten. Sonst: alle Einsätze Fertig oder Krank ergibt Fertig, sonst
     *       Geplant; ein Monat ohne Einsätze ist Geplant.</li>
     * </ul>
     *
     * @param ebene           MONAT_LOHN oder MONAT_GEHALT
     * @param einsatzStatus   die Status aller Einsätze des Job-Profils im Monat
     * @param erhaltenGesetzt bei Gehalt: Erhalten wurde vom Nutzer gesetzt (job_monat_status)
     */
    public static ArbeitStatus monatsStatus(Ebene ebene, List<ArbeitStatus> einsatzStatus, boolean erhaltenGesetzt) {
        List<ArbeitStatus> zaehlen = einsatzStatus.stream().filter(s -> s != ArbeitStatus.AUSGEFALLEN).toList();
        if (ebene == Ebene.MONAT_LOHN) {
            if (zaehlen.isEmpty()) {
                return null;
            }
            if (zaehlen.stream().allMatch(s -> s == ArbeitStatus.ERHALTEN)) {
                return ArbeitStatus.ERHALTEN;
            }
            return zaehlen.stream().allMatch(s -> s == ArbeitStatus.FERTIG || s == ArbeitStatus.ABGESCHICKT
                    || s == ArbeitStatus.ERHALTEN) ? ArbeitStatus.FERTIG : ArbeitStatus.GEPLANT;
        }
        if (erhaltenGesetzt) {
            return ArbeitStatus.ERHALTEN;
        }
        return !zaehlen.isEmpty() && zaehlen.stream().allMatch(s -> s == ArbeitStatus.FERTIG || s == ArbeitStatus.KRANK)
                ? ArbeitStatus.FERTIG : ArbeitStatus.GEPLANT;
    }
}
