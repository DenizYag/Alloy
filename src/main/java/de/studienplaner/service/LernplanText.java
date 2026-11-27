package de.studienplaner.service;

/**
 * Alle Texte des Lernplaners an einer Stelle (rein, getestet; Muster {@link PrognoseText}). Einfache Wörter, ganze Sätze, keine
 * Auslassungspunkte. Die Punkte heißen über die {@link Leistungseinheit}. Lauf C1: Lerneinheit, Abhaken, Heute-Ansicht.
 */
public final class LernplanText {

    private LernplanText() {
    }

    /** Hilfetext der Art "Lerneinheit" in der Auswahl der Arten. */
    public static final String HILFE_LERNEINHEIT = "Eine Zeit zum Lernen für ein Modul, an einem Tag mit Uhrzeit. Du hakst sie ab, "
            + "wenn du gelernt hast.";

    public static final String NAME_VORSATZ = "Lerneinheit";
    public static final String MODUL_FEHLT = "Wähle ein Modul für die Lerneinheit.";
    public static final String EIN_TAG = "Eine Lerneinheit hat genau einen Tag.";
    public static final String DATUM = "Datum";
    public static final String TITEL_TIPP = "Leer lassen: Die Lerneinheit heißt dann „Lerneinheit“ und das Kürzel (sonst der Name) des Moduls.";

    /** Überschriften der Heute-Ansicht: oben das Lernen, darunter alle übrigen Einträge. */
    public static final String GRUPPE_LERNEN = "Lerneinheiten / Übungsblätter";
    public static final String GRUPPE_TERMINE = "Termine";

    // ---- Analyse (C2a)
    public static final String DANGER_GRUND = "Bis zur Prüfung bleibt nicht genug Zeit.";
    public static final String MEHR_ALS_NERD = "Das ist mehr als Nerd. Das ist nur ein Hinweis.";
    public static final String WARN_OHNE_TERMIN = "Für dieses Modul ist noch kein Prüfungstermin eingetragen.";
    public static String warnOhneLp() {
        return Leistungseinheit.text("Für dieses Modul sind keine {LP} eingetragen. Ohne {LP} kann nichts geplant werden.");
    }
    public static final String OHNE_KLAUSUR_HINWEIS = "Keine Klausur: Die Zeit wird gleichmäßig bis zur Abgabe verteilt.";

    /** "Es fehlen 3 h bis Rookie." (Minuten werden auf ganze Stunden aufgerundet); ohne Stufe: der eigene Wert des Moduls. */
    public static String fehltBis(long minuten, Lernstufe ziel) {
        return "Es fehlen " + (minuten + 59) / 60 + " h bis " + (ziel == null ? "zu deinem eigenen Wert" : ziel.getAnzeigename()) + ".";
    }

    // ---- Optionen (C2a), Meldungen der Plausibilität
    public static final String FENSTER_BEGINN_ZU_SPAET = "Der Beginn des Lernzeitfensters muss vor dem Ende liegen.";
    public static final String FENSTER_ENDE_ZU_FRUEH = "Das Ende des Lernzeitfensters muss nach dem Beginn liegen.";
    public static final String LIMIT_ZU_KLEIN = "Das Tageslimit muss mindestens 1 Stunde sein.";
    public static final String LIMIT_VIEL = "Mehr als 10 Stunden Lernen pro Tag ist sehr viel. Soll das Limit wirklich so hoch sein?";

    // ---- Seite Lernplaner (C2b)
    public static final String SEITE = "Lern-Planer";
    public static final String LEER = "Keine Lernpläne vorhanden";
    public static final String LEER_ERKLAERUNG = "Mit „Neuer Lernplan“ prüfst du, ob deine Zeit bis zu den Klausuren reicht.";
    public static final String KOPF_NAME = "Name";
    public static final String KOPF_SEMESTER = "Semester";
    public static final String KOPF_AKTIV = "Status";
    public static final String KOPF_MODULE = "Module";
    public static final String KOPF_FORTSCHRITT = "Fortschritt";
    public static final String AKTIV_JA = "✓ Aktiv";
    public static final String UEBERSICHT_TITEL = "Dein Lern-Planer";
    public static final String NEU = "Neuer Lernplan";
    public static final String BEARBEITEN = "Bearbeiten";
    public static final String AKTIV_SETZEN = "Als Hauptplan verwenden";
    public static final String AKTIV_SETZEN_TIPP = "Dieser Plan erscheint im Menü und in Heute.";
    public static final String LOESCHEN = "Löschen";
    public static final String GRUND_AUSWAHL = "Wähle zuerst einen Lernplan.";
    public static final String STUFEN_FRAGE = "Was bedeutet Rookie, Boss und Nerd? ›";
    public static final String ZURUECK_ZUM_PLAN = "Zurück zum vorherigen Lernplan";
    public static final String ZURUECK_ZUM_LERNPLANER = "Zurück zum Lern-Planer";
    public static final String GRUND_SCHON_AKTIV = "Dieser Lernplan ist schon aktiv.";
    public static final String LOESCHEN_TITEL = "Lernplan löschen";
    public static final String LOESCHEN_JA = "Löschen";
    public static final String ERFOLG_AKTIV = "Der Lernplan ist jetzt aktiv.";
    public static final String ERFOLG_GELOESCHT = "Der Lernplan wurde gelöscht.";
    public static final String PLAN_SEMESTER = "Semester";
    public static final String PLAN_STATUS = "Status";
    public static final String PLAN_AKTIV = "Aktiv";
    public static final String PLAN_NICHT_AKTIV = "Nicht aktiv";
    public static final String PLAN_FORTSCHRITT = "Fortschritt";
    public static final String PLAN_MODULE_KOPF = "Module";
    public static final String PLAN_OHNE_MODULE = "In diesem Plan steht noch kein Modul.";

    public static String loeschenText(String name, int offeneEinheiten) {
        String offene = offeneEinheiten == 1 ? "Die offene Lerneinheit dieses Plans wird" : "Die " + offeneEinheiten
                + " offenen Lerneinheiten dieses Plans werden";
        return "Lernplan „" + name + "“ wirklich löschen?\n\n" + offene + " aus dem Kalender entfernt, erledigte bleiben dort.";
    }

    /** P3: Zusatz der Rückfrage „Modul löschen“; leer ohne offene Lerneinheiten. */
    public static String modulLoeschenEinheiten(int offeneEinheiten) {
        if (offeneEinheiten <= 0) {
            return "";
        }
        return offeneEinheiten == 1 ? "Die offene Lerneinheit des Moduls wird aus dem Kalender entfernt, erledigte bleiben dort."
                : "Die " + offeneEinheiten + " offenen Lerneinheiten des Moduls werden aus dem Kalender entfernt, erledigte bleiben dort.";
    }

    /** "12 von 30 h" (Minuten werden auf ganze Stunden gerundet). */
    public static String stundenVon(int erledigtMin, int geplantMin) {
        return LernplanWochenplan.stundenZahl(erledigtMin) + " von " + LernplanWochenplan.stundenZahl(geplantMin) + " h";
    }

    /** "80 von 105 h" bis zum Ziel, darüber "105 + 15 h" (geplant plus Bonus). */
    public static String fortschrittStunden(int erledigtMin, int geplantMin, int bonusMin) {
        return bonusMin > 0 ? LernplanWochenplan.stundenZahl(geplantMin) + " + " + LernplanWochenplan.stundenZahl(bonusMin) + " h"
                : stundenVon(erledigtMin, geplantMin);
    }

    /** Der Tooltip am ?-Symbol hinter der Zahl, nur bei Bonus. */
    public static String bonusTooltip(int geplantMin, int bonusMin) {
        return LernplanWochenplan.stundenZahl(geplantMin) + " h waren im Plan. " + LernplanWochenplan.stundenZahl(bonusMin)
                + " h hast du zusätzlich gelernt.";
    }

    /** Spalte Fortschritt der Planliste: "73 %", mit Bonus "100 % + 15 h". */
    public static String planFortschritt(int prozent, int bonusMin) {
        return bonusMin > 0 ? prozent(prozent) + " + " + LernplanWochenplan.stundenZahl(bonusMin) + " h" : prozent(prozent);
    }

    /** "Ziel Nerd" in der Plan-Statistik. */
    public static String planZiel(Lernstufe ziel) {
        return "Ziel " + ziel.getAnzeigename();
    }

    /** Nur wenn der Plan für weniger reicht als das Ziel: "Der Plan reicht nur für Boss." bzw. "Der Plan reicht noch nicht für Rookie."; sonst null. */
    public static String planReichtNur(Lernstufe ziel, Lernstufenbewertung.Stufe ist) {
        Lernstufenbewertung.Stufe gewuenscht = Lernstufenbewertung.Stufe.valueOf(ziel.name());
        if (ist.ordinal() >= gewuenscht.ordinal()) {
            return null;
        }
        return ist == Lernstufenbewertung.Stufe.ROOKIE || ist == Lernstufenbewertung.Stufe.BOSS || ist == Lernstufenbewertung.Stufe.NERD
                ? "Der Plan reicht nur für " + ist.name().charAt(0) + ist.name().substring(1).toLowerCase(java.util.Locale.GERMAN) + "."
                : "Der Plan reicht noch nicht für " + Lernstufe.ROOKIE.getAnzeigename() + ".";
    }

    public static String prozent(int prozent) {
        return prozent + " %";
    }

    /** Beschriftung der Ist-Stufe in Tabellen und Statistik. */
    public static String stufe(Lernstufenbewertung.Stufe stufe) {
        return switch (stufe) {
            case NICHT_GEPLANT -> "Nicht geplant";
            case LUECKE -> "Lücke unter Rookie";
            case ROOKIE -> "Rookie";
            case BOSS -> "Boss";
            case NERD -> "Nerd";
            case MEHR_ALS_NERD -> "Mehr als Nerd";
        };
    }

    // ---- Ablauf "Neuer Lernplan" (C2b)
    public static final String ABLAUF_TITEL = "Neuer Lernplan";
    public static final String ABLAUF_ERKLAERUNG = "Hier siehst du, ob deine Zeit bis zu den Klausuren reicht. Es wird noch nichts gespeichert.";
    public static final java.util.List<String> SCHRITTE = java.util.List.of("Module", "Wochenplan", "Speichern");
    public static final String SCHRITT_GESPERRT = "Kommt mit dem nächsten Ausbau";
    public static final String SPEICHERN = "Plan speichern";
    public static final String NAME_FEHLT = "Gib dem Lernplan einen Namen.";
    public static final String SPEICHERN_TITEL = "Fast fertig";
    public static final String ERFOLG_GESPEICHERT = "Der Lernplan wurde gespeichert.";
    public static final String ERFOLG_AKTUALISIERT = "Der Lernplan wurde aktualisiert.";
    public static final String KEINE_NEUEN = "Es werden keine neuen Lerneinheiten angelegt.";
    public static final String KONFLIKT_BEARBEITEN = "Bearbeiten";
    public static final String KONFLIKT_NEU = "Neuen Plan anlegen";
    public static final String KONFLIKT_TITEL = "Lernplan für dieses Semester";
    public static final String BEARBEITEN_HINWEIS = "Beim Speichern werden die offenen Lerneinheiten ab heute durch die neuen ersetzt.";

    public static String konfliktText(String semester) {
        return "Du hast schon einen Lernplan für " + semester + ". Bearbeiten?";
    }

    /**
     * Die Zusammenfassung in Schritt 3: "Es werden 84 Lerneinheiten vom 12.11. bis 20.02. im Kalender angelegt. Dein Plan: 3 Module, Ziel Boss."
     *
     * @param ziel die gemeinsame Ziel-Stufe; null = die Module haben verschiedene Ziele
     */
    public static String zusammenfassung(int einheiten, java.time.LocalDate von, java.time.LocalDate bis, int module, Lernstufe ziel) {
        java.time.format.DateTimeFormatter tag = java.time.format.DateTimeFormatter.ofPattern("dd.MM.");
        String anlegen;
        if (einheiten == 0) {
            anlegen = KEINE_NEUEN;
        } else if (einheiten == 1) {
            anlegen = "Es wird 1 Lerneinheit am " + von.format(tag) + " im Kalender angelegt.";
        } else {
            anlegen = "Es werden " + einheiten + " Lerneinheiten vom " + von.format(tag) + " bis " + bis.format(tag) + " im Kalender angelegt.";
        }
        return anlegen + " Dein Plan: " + module + (module == 1 ? " Modul, " : " Module, ")
                + (ziel == null ? "verschiedene Ziele" : "Ziel " + ziel.getAnzeigename()) + ".";
    }

    /** Beschriftung eines Schritts: "1 Analyse", erledigt "✓ Analyse". */
    public static String schrittText(int index, boolean erledigt) {
        return (erledigt ? "✓" : String.valueOf(index + 1)) + " " + SCHRITTE.get(index);
    }

    public static final String FELD_NAME = "Name";
    public static final String FELD_SEMESTER = "Semester";
    public static final String FELD_PLANSTART = "Planstart";
    public static final String FELD_ZIEL = "Ziel-Stufe";
    public static final String FELD_ZIEL_ALLE = "Ziel für alle Module";
    public static final String PANEL_ZIEL = "Ziel";
    public static final String TIPP_PLANSTART = "Ab diesem Tag wird geplant. Frühere Tage zählen nicht.";
    public static final String TIPP_ZIEL = "Diese Stufe gilt für alle Module. In der Tabelle kannst du sie je Modul ändern.";
    public static final String TIPP_NAME = "So heißt der Lernplan später in der Liste.";
    public static final String KOPF_MODUL = "Modul";
    public static final String KOPF_PRUEFUNG = "Prüfungsdatum";
    public static final String KOPF_TERMIN = "Termin";
    /** Titel über der Auswahl des aktuellen Semesters im Klausur-Planer. */
    public static final String AKTUELLES_SEMESTER_AENDERN = "Aktuelles Semester ändern";
    public static final String KOPF_ZIEL = "Ziel-Stufe";
    public static final String OHNE_MODULE = "Keine Module mit geplanter Prüfung";
    /** Das ?-Symbol an der Ziel-Stufe: Stunden aus der Aufwandsrechnung, Einheiten aus der Einheitsdauer des Profils. */
    public static String stufenErklaerung() {
        return "Rookie, Boss und Nerd sind Lernrhythmen. Für ein Modul mit " + Lernstufe.BASIS_LP + " " + Leistungseinheit.name()
                + ": Rookie etwa " + Einheitsdauer.stunden(Lernstufe.ROOKIE) + ", Boss " + Einheitsdauer.stunden(Lernstufe.BOSS) + ", Nerd "
                + Einheitsdauer.stunden(Lernstufe.NERD) + ". " + Einheitsdauer.einheitenSatz();
    }

    // ---- Schritt 1 "Module" (C2c)
    public static final String KOPF_STATUS = "Status";
    public static final String FEHLT = "fehlt";
    public static final String TERMIN_FEHLT_HINWEIS = "Trage den Termin unter Klausuren ein.";
    public static final String WEITER_GRUND = "Es gibt noch kein Modul mit Prüfungstermin.";
    /** Es gibt Module, aber keines hat einen Prüfungstermin (nur graue Zeilen). */
    public static final String KEIN_TERMIN_ANGEHAKT = "Es ist kein Modul mit Prüfungstermin angehakt. "
            + "Trage den Termin unter Klausurenübersicht oder im Klausur-Planer ein, oder direkt per Doppelklick auf die Zeile. "
            + KlausurTerminText.HINWEIS_TERMINE;
    public static final String OHNE_TERMIN_TIPP = "Erst Prüfungstermin eintragen";
    public static final String TIPP_SEMESTER = "Für welches Semester du planst. Es zählen die Module mit Prüfung in diesem Semester.";
    public static final String WOCHE_ZURUECK = "Vorherige Woche";
    public static final String WOCHE_VOR = "Nächste Woche";
    public static final String WOCHE_HEUTE = "Heute";
    public static final String NEU_BERECHNEN = "Neu berechnen";
    public static final String NEU_BERECHNEN_TIPP = "Rechnet den Wochenplan mit den aktuellen Zielen neu und bringt die Standard-Verteilung zurück.";
    public static final String NEU_MISCHEN = "Neu mischen";
    public static final String NEU_MISCHEN_TIPP = "Gefällt dir nicht?";
    /** Der Text des Knopfes, solange die Maus darüber steht. */
    public static final String NEU_MISCHEN_HOVER = "Gefällt dir nicht?";
    public static final String NEU_MISCHEN_UNMOEGLICH = "Keine andere Verteilung möglich.";
    /** Kurze Rückmeldung nach einem Klick auf "Neu mischen" (Blase am Knopf). */
    public static final String NEU_GEMISCHT = "Neu gemischt";
    public static final String ENTWURF_ERSETZEN_TITEL = "Entwurf ersetzen?";
    public static final String ENTWURF_ERSETZEN_FRAGE = "Du hast Einheiten von Hand verschoben. Diese Verschiebungen gehen verloren, wenn der Entwurf ersetzt wird. Entwurf ersetzen?";
    public static final String ENTWURF_ERSETZEN_JA = "Ersetzen";    public static final String RECHTS_TITEL = "Dein Wochenplan";
    public static final String RECHTS_ERKLAERUNG = "So viele Stunden sind für jedes Modul geplant.";
    public static final String KEINE_EINHEITEN = "Keine Lerneinheiten in dieser Woche.";
    public static final String BELEGT = "Belegt";
    public static final String BELEGT_TIPP = "Diese Zeit ist durch einen Termin oder Arbeitseinsatz belegt.";

    /** "12 h in dieser Woche" */
    public static String inDieserWoche(String stunden) {
        return stunden + " in dieser Woche";
    }

    /** Prüfungstag im Kopf der Woche: "Prüfung Mathe". */
    public static String pruefungKopf(String modul) {
        return "Prüfung " + modul;
    }

    /** Tooltip einer Lerneinheit: "Mathe · 09:00–10:00 · 1 h". */
    public static String einheitTooltip(String modul, String zeit, int dauerMinuten) {
        return modul + " · " + zeit + " · " + LernplanWochenplan.stundenText(dauerMinuten);
    }
    public static final String SPEICHERN_FEHLT = "Das Speichern von Lernplänen kommt mit dem nächsten Ausbau.";

    public static String statusWort(LernplanStatus status) {
        return switch (status) {
            case REICHT -> "Reicht";
            case KNAPP -> "Knapp";
            case REICHT_NICHT -> "Reicht nicht";
        };
    }

    /** Die EINE Zahl für fehlende Stunden: auf ganze Stunden aufgerundet (für Satz und Tooltip). */
    public static long fehltStunden(long zielMin, long gesamtMin) {
        return Math.max(0, (zielMin - gesamtMin + 59) / 60);
    }

    /** Tooltip des Status: "131 von 150 h möglich" (die möglichen Stunden sind Ziel minus die fehlenden, also dieselbe Zahl wie im Satz). */
    public static String moeglich(long zielMin, long gesamtMin) {
        long ziel = Math.round(zielMin / 60.0);
        return Math.max(0, ziel - fehltStunden(zielMin, gesamtMin)) + " von " + ziel + " h möglich";
    }

    /** "Englisch: Es fehlen 19 h bis Boss." bei Status Knapp, bei "Reicht nicht" zusätzlich der Grund. */
    public static String problemSatz(String modul, long zielMin, long gesamtMin, Lernstufe ziel, boolean reichtNicht) {
        return modul + ": " + fehltBis(fehltStunden(zielMin, gesamtMin) * 60, ziel) + (reichtNicht ? " " + DANGER_GRUND : "");
    }

    public static String zielSenken(Lernstufe tiefer) {
        return "Ziel auf " + tiefer.getAnzeigename() + " senken";
    }

    /** "von 87 % auf 90 %" */
    public static String wirkung(int vorher, int nachher) {
        return "von " + vorher + " % auf " + nachher + " %";
    }

    /** Beschriftung der Semester-Auswahl und Name: "Lernplan WiSe 2026/27" kommt aus {@link LernplanSemester#standardName}. */
    public static String terminFehltZeile(String modul) {
        return modul + ": " + TERMIN_FEHLT_HINWEIS;
    }

    // ---- Lernfreie Zeit, Panel, Empfehlung, Plan-Übersicht
    public static final String MAX_MODULE_ERKLAERUNG = "So viele Module lernst du an einem Tag höchstens. Ein drittes Modul legt der Plan nur, "
            + "wenn das Ziel sonst nicht reicht. Zwischen zwei Modulen liegt eine Pause: 1 Stunde vor dem zweiten, 3 Stunden vor dem dritten.";
    public static final String EINHEITEN_MODUL_TAG_ERKLAERUNG = "So viele Lerneinheiten eines Moduls liegen an einem Tag höchstens. "
            + "Zwischen zwei Einheiten desselben Moduls liegen 30 Minuten Pause.";
    public static final String LERNFREI_TITEL = "Lernfreie Zeit";
    public static final String LERNFREI_TIPP = "In dieser Zeit wird nicht gelernt, zum Beispiel im Urlaub.";
    public static final String LERNFREI_NEU = "+ Lernfreie Zeit einfügen";
    public static final String LERNFREI_VON = "von";
    public static final String LERNFREI_BIS = "bis";
    public static final String ENTFERNEN = "Entfernen";
    public static final String LERNFREI_SPERRE = "Eine lernfreie Zeit hat ihr Ende vor dem Beginn. Ändere sie oder entferne sie.";
    public static final String LERNFREI_BELEGT = "Lernfrei";

    /** Der Link „Klausur-Planer“ trägt das Semester des Lernplans als Kontext, damit der Klausur-Planer genau dieses Semester zeigt. */
    public static String ohneModuleErklaerung(int semester) {
        return "Plane zuerst im [Klausur-Planer|PLANER:" + semester + "] einen Prüfungsversuch, dann erscheint das Modul hier.";
    }

    public static final String OPTIONEN_HINWEIS = "Lerndauer, Abstände und Tageslimit änderst du in den [Optionen|OPTIONEN:Lern-Planer].";
    public static final String OPTIONEN_HINWEIS_TOOLTIP = "Die Einstellungen zum Lernen gelten für alle deine Lernpläne.";
    public static final String TERMIN_FEHLT_LINK = "Trage den Termin unter [Klausurenübersicht|KLAUSUREN] oder im [Klausur-Planer|PLANER] ein, oder direkt per Doppelklick auf die Zeile. "
            + KlausurTerminText.HINWEIS_LINK;
    public static final String PANEL_LEER = "Sobald ein Modul einen Prüfungsversuch hat, siehst du hier, ob die Zeit reicht.";
    public static final String PANEL_PRUEFUNG = "Prüfung";
    public static final String PANEL_STATUS = "Status";
    public static final String PANEL_REICHT = "Reicht für dein Ziel.";
    public static final String NEU_EINPLANEN = "Prüfungsversuche neu einplanen";
    /** Knopf im Modul-Panel des Lern-Planers, wenn die Prüfung kein Datum hat: öffnet das Fenster "Termin eintragen". */
    public static final String TERMIN_EINTRAGEN = "Termin eintragen";
    public static final String TERMIN_EINTRAGEN_TIPP = "Datum, Uhrzeit und Ort der Prüfung eintragen. Danach kannst du das Modul wählen.";
    /** Blase am leeren Datum (Fenster "Termin eintragen" und Klausur-Planer, aus dem Lern-Planer geöffnet). */
    public static final String TERMIN_DATUM_FEHLT = "Trage ein Datum ein, dann kannst du das Modul im Lern-Plan wählen.";
    public static final String TERMIN_DATUM = "Datum";
    public static final String TERMIN_UHRZEIT = "Uhrzeit";
    public static final String TERMIN_ORT = "Ort";
    public static final String TERMIN_SEMESTER = "Semester";
    public static final String TERMIN_SPEICHERN = "Speichern";
    public static final String TERMIN_ABBRECHEN = "Abbrechen";

    public static String terminGespeichert(String modul) {
        return "Termin für " + modul + " gespeichert.";
    }

    public static final String VERSUCH_BEARBEITEN = "Prüfungsversuch bearbeiten";
    public static final String VERSUCH_BEARBEITEN_TIPP = "Hier änderst du Datum, Uhrzeit und Ort der Prüfung.";
    public static final String KEINE_HILFE = "Bis zur Prüfung bleibt nicht genug Zeit. Prüfe den Prüfungstermin oder den Planstart.";
    /** Spalte im Klausur-Planer: Haken, wenn das Modul in einem Lernplan des Semesters angehakt ist. */
    public static final String PLANER_SPALTE = "Lernplan";

    public static String imPlanTipp(String planName) {
        return "Im Lernplan: " + planName;
    }

    public static final String HAKEN_KOPF = "Im Plan";
    public static final String HAKEN_ALLE_TIPP = "Alle an- oder abhaken";
    public static final String HAKEN_ALLE_HINWEIS = "Klick auf „Im Plan“ hakt alle Module an oder ab.";
    public static final String PLAN_OEFFNEN = "Plan öffnen";

    /** Status eines Moduls, das schon in einem anderen Plan desselben Semesters steht. */
    public static final String IN_PLAN = "Im Plan";

    /** Tooltip dazu: in welchem Plan das Modul steht. */
    public static String inPlanTipp(String plan) {
        return "Das Modul steht schon im Plan „" + plan + "“ dieses Semesters.";
    }
    public static final String KEIN_MODUL_ANGEHAKT = "Wähle mindestens ein Modul für den Plan.";
    public static final String PANEL_ABGEWAEHLT = "Dieses Modul ist abgewählt. Es zählt in diesem Plan nirgends mit.";
    public static final String LERNFREI_HALB = "Trage Beginn und Ende ein, sonst gilt diese Zeile nicht.";

    /** Tooltip einer grauen Zeile: Das Modul gehört im selben Semester schon zu einem anderen Plan. */
    public static String gesperrtTipp(String plan) {
        return "Dieses Modul ist in diesem Semester schon im Lernplan " + plan + ".";
    }

    /** Hinweis beim Speichern: erledigte Einheiten abgewählter Module. */
    public static String erledigteBleiben(int anzahl) {
        return anzahl == 1 ? "1 erledigte Einheit bleibt im Kalender, zählt aber nicht mehr im Plan."
                : anzahl + " erledigte Einheiten bleiben im Kalender, zählen aber nicht mehr im Plan.";
    }

    public static String zaehltFuer(String plan) {
        return "Zählt für deinen Lernplan " + plan + ".";
    }

    public static final String PRUEFE_TERMIN = "Prüfe den Prüfungstermin oder den Planstart.";
    public static final String WEITERE = "Weitere Möglichkeit: ";
    public static final String INTENSIV_ERKLAERT = "Die Intensivphase sind die letzten Wochen vor einer Klausur. Dort lernst du dichter, "
            + "mit mehreren Einheiten pro Tag. Die Länge gilt für den ganzen Plan.";

    public static String lernzeitFuer(Lernstufe ziel) {
        return "Lernzeit für " + ziel.getAnzeigename();
    }

    public static final String MOEGLICH = "Möglich bis zur Prüfung";

    /** "131 h": was bis zur Prüfung möglich ist (Ziel minus die fehlenden Stunden, also dieselbe Zahl wie im Satz). */
    public static String moeglichStunden(long zielMin, long gesamtMin) {
        return Math.max(0, Math.round(zielMin / 60.0) - fehltStunden(zielMin, gesamtMin)) + " h";
    }

    public static String stundenGanz(long minuten) {
        return Math.round(minuten / 60.0) + " h";
    }

    /** "21.01.2028 (1. Versuch), in 87 Tagen" bzw. ohne Datum "noch ohne Termin (1. Versuch)". */
    public static String pruefungText(java.time.LocalDate datum, int versuchNr, Long resttage) {
        if (datum == null) {
            return "noch ohne Termin (" + versuchNr + ". Versuch)";
        }
        String wann = resttage == null ? "" : resttage == 0 ? ", heute" : resttage == 1 ? ", morgen" : resttage > 1 ? ", in " + resttage + " Tagen" : "";
        return datum.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")) + " (" + versuchNr + ". Versuch)" + wann;
    }

    /** Der Satz im Panel: "Es fehlen 19 h bis Boss." (bei "Reicht nicht" mit dem Grund). */
    public static String fehltSatz(long zielMin, long gesamtMin, Lernstufe ziel, boolean reichtNicht) {
        return fehltBis(fehltStunden(zielMin, gesamtMin) * 60, ziel) + (reichtNicht ? " " + DANGER_GRUND : "");
    }

    /** "Intensivphase um 2 Wochen verlängern: danach reicht es" bzw. "... danach reicht es zu 94 %". */
    public static String intensivEmpfehlung(int nachher, boolean reicht) {
        return "Intensivphase um 2 Wochen verlängern: " + danach(nachher, reicht);
    }

    public static String zielEmpfehlung(Lernstufe tiefer, int nachher, boolean reicht) {
        return "Ziel auf " + tiefer.getAnzeigename() + " senken: " + danach(nachher, reicht);
    }

    private static String danach(int nachher, boolean reicht) {
        return reicht ? "danach reicht es" : "danach reicht es zu " + nachher + " %";
    }

    public static final String UEBERSICHT_PLAN = "Dein Plan";
    public static final String KOPF_EINHEITEN = "Einheiten";
    public static final String KOPF_STUNDEN = "Stunden";
    public static final String KOPF_INTENSIV = "Intensivphase";
    public static final String SUMME = "Summe";
    public static final String INTENSIV_NEIN = "Nein";

    public static String intensivText(java.time.LocalDate ab) {
        return ab == null ? INTENSIV_NEIN : "Ja, ab " + ab.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM."));
    }

    /** Der Standardname: „Lerneinheit <Kürzel>“, ohne Kürzel „Lerneinheit <Modulname>“ (höchstens so lang wie ein Titel erlaubt). */
    public static String standardName(String kuerzel, String modulName) {
        String zusatz = kuerzel != null && !kuerzel.isBlank() ? kuerzel.strip() : modulName == null ? "" : modulName.strip();
        String name = zusatz.isEmpty() ? NAME_VORSATZ : NAME_VORSATZ + " " + zusatz;
        int max = de.studienplaner.model.Kalendereintrag.MAX_TITEL_LAENGE;
        return name.length() <= max ? name : name.substring(0, max).strip();
    }
}
