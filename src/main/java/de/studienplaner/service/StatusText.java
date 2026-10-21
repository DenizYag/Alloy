package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Die Tooltip-Texte der Status-Symbole (reine Logik, "heute" kommt von außen aus der Clock):
 * <ul>
 *   <li>Geplant: "Geplant"</li>
 *   <li>Fertig: "Fertig seit 01.01. · vor 3 Tagen", heute "Heute fertig"</li>
 *   <li>Abgeschickt: "Vor 3 Tagen · am 01.01. abgeschickt", heute "Heute abgeschickt"</li>
 *   <li>Erhalten: "Erhalten am 01.01. · 2 Wochen nach dem Abschicken" (unter 14 Tagen "X Tage", am selben Tag
 *       "am selben Tag"; ohne Abschick-Datum nur "Erhalten am 01.01.")</li>
 *   <li>Ausgefallen: "Ausgefallen"</li>
 * </ul>
 * Das Datum steht als TT.MM., mit Jahr, wenn es nicht das laufende Jahr ist. Fehlt das Datum, steht nur der Name.
 */
public final class StatusText {

    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter MIT_JAHR = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private StatusText() {
    }

    /** Tooltip des Status Krank (Symbol, Menü und Zelle). */
    public static final String KRANK_HINWEIS = "Krank: gilt als gearbeitet, Stunden werden gutgeschrieben";

    /** Hinweis zur Zeile "Offen" der Statistik (Fertig plus Abgeschickt). */
    public static final String OFFEN_HINWEIS = "Offen – Fertig oder abgeschickt, noch nicht erhalten";

    /**
     * Die einzige Quelle für den Hinweis an einem Status-Symbol ohne Einsatz (Statistik, Statusmenü): "Fertig – Gearbeitet,
     * noch nicht abgerechnet". Die Tabelle zeigt stattdessen {@link #tooltip} mit dem Datum des einzelnen Einsatzes.
     */
    public static String hinweis(ArbeitStatus status) {
        if (status == ArbeitStatus.KRANK) {
            return KRANK_HINWEIS;
        }
        return status.getAnzeigename() + " – " + status.getBedeutung();
    }

    /**
     * Der Vergleich der Gehaltszahlung: "Fertig am 31.10. · erhalten am 12.11. (12 Tage später)". Fehlt eines der beiden Daten,
     * steht nur das andere ohne Vergleich ("Fertig am 31.10."); fehlen beide, null.
     */
    public static String vergleich(LocalDate fertigAm, LocalDate erhaltenAm, LocalDate heute) {
        if (fertigAm == null && erhaltenAm == null) {
            return null;
        }
        if (fertigAm == null) {
            return "Erhalten am " + datum(erhaltenAm, heute);
        }
        if (erhaltenAm == null) {
            return "Fertig am " + datum(fertigAm, heute);
        }
        long tage = ChronoUnit.DAYS.between(fertigAm, erhaltenAm);
        String abstand = tage <= 0 ? "am selben Tag" : tage == 1 ? "1 Tag später" : tage + " Tage später";
        return "Fertig am " + datum(fertigAm, heute) + " · erhalten am " + datum(erhaltenAm, heute) + " (" + abstand + ")";
    }

    /** Datum als "01.01." bzw. "01.01.2025", wenn es nicht im laufenden Jahr liegt. */
    public static String datum(LocalDate datum, LocalDate heute) {
        return (datum.getYear() == heute.getYear() ? TAG_MONAT : MIT_JAHR).format(datum);
    }

    /** "vor 3 Tagen", "vor 1 Tag", "heute". */
    static String vor(LocalDate datum, LocalDate heute) {
        long tage = ChronoUnit.DAYS.between(datum, heute);
        if (tage <= 0) {
            return "heute";
        }
        return "vor " + tage + (tage == 1 ? " Tag" : " Tagen");
    }

    /** Der Tooltip-Text eines Status. */
    public static String tooltip(ArbeitStatus status, StatusDaten daten, LocalDate heute) {
        StatusDaten d = daten == null ? StatusDaten.LEER : daten;
        switch (status) {
            case FERTIG -> {
                if (d.fertigAm() == null) {
                    return "Fertig";
                }
                return d.fertigAm().equals(heute) ? "Heute fertig"
                        : "Fertig seit " + datum(d.fertigAm(), heute) + " · " + vor(d.fertigAm(), heute);
            }
            case ABGESCHICKT -> {
                if (d.abgeschicktAm() == null) {
                    return "Abgeschickt";
                }
                if (d.abgeschicktAm().equals(heute)) {
                    return "Heute abgeschickt";
                }
                String vor = vor(d.abgeschicktAm(), heute);
                return Character.toUpperCase(vor.charAt(0)) + vor.substring(1) + " · am "
                        + datum(d.abgeschicktAm(), heute) + " abgeschickt";
            }
            case ERHALTEN -> {
                if (d.erhaltenAm() == null) {
                    return "Erhalten";
                }
                String text = "Erhalten am " + datum(d.erhaltenAm(), heute);
                if (d.abgeschicktAm() == null) {
                    return text;
                }
                long tage = ChronoUnit.DAYS.between(d.abgeschicktAm(), d.erhaltenAm());
                if (tage <= 0) {
                    return text + " · am selben Tag";
                }
                if (tage < 14) {
                    return text + " · " + tage + (tage == 1 ? " Tag" : " Tage") + " nach dem Abschicken";
                }
                long wochen = tage / 7;
                return text + " · " + wochen + " Wochen nach dem Abschicken";
            }
            case AUSGEFALLEN -> {
                return "Ausgefallen";
            }
            case KRANK -> {
                return KRANK_HINWEIS;
            }
            default -> {
                return "Geplant";
            }
        }
    }
}
