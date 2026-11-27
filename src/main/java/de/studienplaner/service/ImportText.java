package de.studienplaner.service;

import java.util.List;

/** Alle Texte des Stine-Imports an einer Stelle (Fehler und Warnungen in einfachen Worten, ohne Auslassungspunkte). */
public final class ImportText {

    private ImportText() {
    }

    // P7: Kontoauszug (Finanzen), Hinweis im Statusband; ohne Dateinamen und Beträge
    public static final String KONTOAUSZUG_SEITE_VERLASSEN = "Der Import wurde abgebrochen, weil du die Seite verlassen hast.";

    // Leistungskonto
    public static final String KONTO_LEER = "Es wurde kein Text eingefügt. Kopiere den Text aus Stine und füge ihn hier ein.";
    public static final String KONTO_UNLESBAR =
            "Das sieht nicht nach einem Leistungskonto aus. Kopiere den Text aus Stine noch einmal vollständig.";
    public static final String KONTO_ENDE =
            "Der Text endet früher als erwartet. Kopiere den Text aus Stine noch einmal vollständig.";
    public static final String KONTO_SCHLUSS_FEHLT = "Am Ende des Leistungskontos fehlen die Gesamtangaben. Wenn deine Module stimmen, kannst du trotzdem importieren.";

    public static String unbekannteZeile(int zeile) {
        return "Zeile " + zeile + " konnte nicht gelesen werden und wurde übersprungen.";
    }

    public static String unbekannterStatus(String status) {
        return "Der Status \"" + kurz(status) + "\" kennt die App nicht. Das Modul wird als offen angelegt.";
    }

    public static String unleserlicheNote(String note) {
        return "Die Note \"" + kurz(note) + "\" ist keine gültige Note. Das Modul wird ohne Note angelegt. Du kannst sie später im Modul eintragen.";
    }

    public static String modulOhneAbschluss(String kuerzel) {
        return "Das Modul " + kuerzel + " steht am Ende des Textes unvollständig da und wurde nicht gelesen. Kopiere das Leistungskonto noch einmal vollständig.";
    }

    public static String zuvielZahlen(String kuerzel) {
        return "Beim Modul " + kuerzel + " stehen mehr Zahlen als erwartet. Die App hat nur die ersten beiden gelesen (Punkte und Note). Prüfe die Werte nach dem Import im Modul.";
    }

    public static String bereichSumme(String bereich, String gezaehlt, String angegeben) {
        return Leistungseinheit.text("Im Bereich \"" + kurz(bereich) + "\" ergeben die bestandenen Module " + gezaehlt
                + " {LP}, im Leistungskonto stehen " + angegeben + " {LP}. Prüfe nach dem Import, ob alle bestandenen Module dabei sind.");
    }

    public static String gesamtSumme(String gezaehlt, String angegeben) {
        return Leistungseinheit.text("Alle bestandenen Module ergeben " + gezaehlt + " {LP}, im Leistungskonto stehen " + angegeben
                + " {LP}. Prüfe nach dem Import, ob alle bestandenen Module dabei sind.");
    }

    public static String mindestSumme(String summe, String erforderlich) {
        return Leistungseinheit.text("Die Bereiche verlangen zusammen " + summe + " {LP}, für den Abschluss sind "
                + erforderlich + " {LP} erforderlich. Du kannst die Werte nach dem Import bei den Modulbereichen ändern.");
    }

    // Modulhandbuch
    public static final String HANDBUCH_LEER = "Das PDF enthält keinen lesbaren Text. Ist es ein eingescanntes Dokument?";
    public static final String HANDBUCH_UNLESBAR =
            "Das sieht nicht nach einem Modulhandbuch aus. Wähle das PDF mit den Modulbeschreibungen deines Studiengangs.";
    public static final String HANDBUCH_DATEI = "Die Datei konnte nicht als PDF gelesen werden. Wähle eine andere Datei.";

    public static String feldUnlesbar(String kuerzel, String feld) {
        return "Beim Modul " + kuerzel + " konnte \"" + feld + "\" nicht gelesen werden. Du kannst die Angabe nach dem Import im Modul ergänzen.";
    }

    public static String kuerzelFehlt(int seite) {
        return "Auf Seite " + seite + " des Handbuchs beginnt ein Modul ohne Kürzel. Es wurde nicht übernommen.";
    }

    public static String doppeltesModul(String kuerzel) {
        return "Das Kürzel " + kuerzel + " steht im Handbuch mehrfach. Nur das erste Modul wurde übernommen.";
    }

    // Abgleich
    public static String andererStudiengang(String konto, String handbuch) {
        return "Das Modulhandbuch gehört vermutlich zu einem anderen Studiengang (Leistungskonto: \"" + kurz(konto)
                + "\", Handbuch: \"" + kurz(handbuch) + "\"). Prüfe, ob du das richtige PDF gewählt hast.";
    }

    public static String nichtImHandbuch(String kuerzel, String titel) {
        return "Das Modul " + kuerzel + " (" + kurz(titel)
                + ") steht nicht im Handbuch. Es wird nur mit den Angaben aus dem Leistungskonto angelegt. Prüfung, Präsenz und weitere Angaben kannst du nach dem Import im Modul ergänzen.";
    }

    public static String ohneKuerzel(String titel) {
        return "Das Modul \"" + kurz(titel)
                + "\" hat im Leistungskonto kein Kürzel und steht nicht im Handbuch. Es wird nur mit den Angaben aus dem Leistungskonto angelegt.";
    }

    public static String doppeltImKonto(String kuerzel) {
        return "Das Kürzel " + kuerzel + " steht im Leistungskonto mehrfach. Prüfe, ob ein Modul doppelt vorkommt.";
    }

    public static String titelWeichtAb(String kuerzel, String konto, String handbuch) {
        return "Beim Modul " + kuerzel + " heißt der Titel im Leistungskonto \"" + kurz(konto) + "\", im Handbuch \""
                + kurz(handbuch) + "\". Es gilt der Titel aus dem Handbuch. Du kannst ihn nach dem Import im Modul ändern.";
    }

    public static String punkteWeichenAb(String kuerzel, String konto, String handbuch) {
        return Leistungseinheit.text("Beim Modul " + kuerzel + " stehen " + konto + " {LP} im Leistungskonto, aber "
                + handbuch + " {LP} im Handbuch. Es gelten die {LP} aus dem Handbuch.");
    }

    public static String kuerzelWeichtAb(String kuerzel, String handbuch) {
        return "Das Modul " + kuerzel + " wurde über den Titel im Handbuch gefunden. Dort heißt das Kürzel " + handbuch + ". Es gilt das Kürzel aus dem Handbuch.";
    }

    public static final String WAHLPFLICHT_BEREICH = "Wahlpflichtbereich";
    public static final String NICHT_ZUGEORDNET = "Nicht zugeordnet";
    public static final String BEREICH_FEHLT = "Bereich fehlt";
    public static final String BEREICH_FEHLT_TIPP = "Für dieses Modul hat die App keinen passenden Bereich gefunden. Wähle einen Bereich oder lass das Modul in diesem Sammelbereich.";

    public static String pflichtBereichName(String kapitel) {
        return kapitel + " Pflichtmodule";
    }

    public static String nichtZugeordnet(int anzahl) {
        return anzahl + (anzahl == 1 ? " Modul gehört" : " Module gehören") + " zu keinem Bereich und stehen im Bereich \"" + NICHT_ZUGEORDNET
                + "\". Wähle in der Vorschau für jedes einen Bereich oder lass sie dort.";
    }

    public static String wahlpflichtErgaenzt() {
        return "Dein Leistungskonto hat keinen Wahlpflichtbereich. Die App hat den Bereich \"" + WAHLPFLICHT_BEREICH
                + "\" für die Wahlpflichtmodule des Handbuchs angelegt. Die nötigen Punkte kannst du nach dem Import im Bereich eintragen.";
    }

    public static final String FELD_PRUEFUNGSFORM = "Prüfungsform";
    public static final String FELD_PRUEFUNGSDAUER = "Prüfungsdauer";
    public static final String FELD_PRAESENZ = "Präsenz";
    public static final String FELD_SELBSTSTUDIUM = "Selbststudium";
    public static final String FELD_SEMESTERLAGE = "Semesterlage";

    /** Die dezente Zeile unter einem Modul: welche Angaben fehlen. */
    public static String fehlt(List<String> felder) {
        return "Fehlt: " + String.join(", ", felder);
    }

    // Vorschau
    /** Festes Präfix der Kürzel, die der Import für Module des freien Wahlbereichs ohne eigenes Kürzel vergibt. */
    public static final String FREIWAHL_PRAEFIX = "FW-";

    public static String punkteFehlen() {
        return Leistungseinheit.text("Die {LP} dieses Moduls sind nicht bekannt, deshalb wird es nicht importiert. Lege es nach dem Import selbst an.");
    }

    public static String punkteGerundet() {
        return Leistungseinheit.text("Die {LP} dieses Moduls sind keine ganze Zahl und wurden gerundet. Prüfe sie nach dem Import im Modul.");
    }

    public static String anerkanntAlsBestanden() {
        return "Dieses Modul ist anerkannt. Es wird als bestanden ohne Note angelegt.";
    }

    public static String voraussetzungOder(String text) {
        return "Die Voraussetzung \"" + kurz(text) + "\" enthält ein Oder und wird nicht übernommen. Du kannst sie nach dem Import im Modul selbst eintragen.";
    }

    public static String voraussetzungOhneModul(String kuerzel) {
        return "Die Voraussetzung " + kuerzel + " wird nicht übernommen, weil es dieses Modul im Import nicht gibt. Du kannst sie nach dem Import im Modul eintragen.";
    }

    public static String voraussetzungUnklar(String text) {
        return "Die Voraussetzung \"" + kurz(text) + "\" wurde nicht verstanden und wird nicht übernommen. Du kannst sie nach dem Import im Modul selbst eintragen.";
    }

    public static String beiModul(String kuerzel, String titel, String hinweis) {
        return (kuerzel != null ? kuerzel + " " : "") + kurz(titel) + ": " + hinweis;
    }

    public static String kuerzelDoppelt(String wunsch, String vergeben) {
        return "Das Kürzel " + wunsch + " ist schon vergeben. Dieses Modul bekommt " + vergeben + ". Du kannst es nach dem Import im Modul ändern.";
    }

    public static String voraussetzungEntfaellt(String modul, String ziel) {
        return "Die Voraussetzung \"" + kurz(ziel) + "\" bei \"" + kurz(modul) + "\" entfällt, weil dieses Modul nicht importiert wird.";
    }

    public static String gesamtAngehoben(int erforderlich, int summe) {
        return Leistungseinheit.text("Die Bereiche verlangen zusammen " + summe + " {LP}, mehr als die erforderlichen " + erforderlich
                + " {LP}. Die Gesamt-{LP} des Profils werden auf " + summe + " gesetzt.");
    }

    // Vorschau-Seite
    public static final String SEITE_TITEL = "Import aus Stine";
    public static final String SEITE_SATZ = "Das wird in ein neues Profil übernommen. Dein bisheriges Profil bleibt unverändert.";
    // Runde 10 (Prüfung 26.11.): Der Import aus den Einstellungen geht in das aktuelle Profil; der Satz nennt, was dort passiert.
    public static final String SEITE_SATZ_ERGAENZEN = "Das wird deinem Profil hinzugefügt. Was schon da ist, bleibt unverändert.";
    public static final String SEITE_SATZ_ERSETZEN = "Das ersetzt Bereiche, Module und Versuche in deinem Profil.";
    public static final String ERGEBNISSE_UEBERNEHMEN = "Bestandene Module mit Note eintragen";
    public static final String ERGEBNISSE_TIPP = "Ohne Haken werden alle Module als offen angelegt.";
    public static final String HINWEISE_TITEL = "Hinweise";
    public static final String IMPORTIEREN = "Importieren";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String NICHTS_GEWAEHLT = "Wähle mindestens ein Modul aus.";
    public static final String FARBE_TIPP = "Vorgeschlagene Farbe des Bereichs. Klicke, um eine andere zu wählen.";
    public static final String KUERZEL_TIPP = "Dieses Kürzel hat die App vergeben. Du kannst es ändern.";
    public static final String BEREICH_AUS = "Der ganze Bereich wird nicht importiert.";
    public static final String MARKE_HANDBUCH = "aus Handbuch";
    public static final String MARKE_STINE = "aus Stine";
    public static final String STATUS_OFFEN = "offen";

    public static String zusammenfassung(int bereiche, int module, long bestandene) {
        return bereiche + (bereiche == 1 ? " Bereich" : " Bereiche") + " · " + module + (module == 1 ? " Modul" : " Module") + " · "
                + (bestandene == 0 ? "keine bestandenen Module" : bestandene + (bestandene == 1 ? " bestandenes wird" : " bestandene werden")
                + " eingetragen");
    }

    public static String stufeTitel(ImportWarnung.Stufe stufe) {
        return switch (stufe) {
            case NICHT_UEBERNOMMEN -> "Nicht übernommen";
            case PRUEFEN -> "Bitte prüfen";
            case INFO -> "Zur Information";
        };
    }

    public static String hinweiseKopf(int anzahl) {
        return HINWEISE_TITEL + " (" + anzahl + ")";
    }

    public static String statusBestanden(String note) {
        return note == null ? "bestanden" : "bestanden " + note;
    }

    public static String statusNichtEingetragen() {
        return "bestanden, wird nicht eingetragen";
    }

    public static String bereichPunkteTipp(int summe, int mindest) {
        return Leistungseinheit.text("Summe der gewählten Module: " + summe + " {LP}. Der Bereich verlangt mindestens " + mindest
                + " {LP}.");
    }

    /** Die Bereichszeile: die nötigen Punkte des Bereichs ("36 LP nötig"), ohne Angabe ein Strich. */
    public static String bereichNoetig(int punkte) {
        return punkte <= 0 ? "–" : Leistungseinheit.text(punkte + " {LP} nötig");
    }

    public static String bereichPunkte(int punkte) {
        return Leistungseinheit.text(punkte + " {LP}");
    }

    // Ablauf
    public static final List<String> HILFE_HANDBUCH_SCHRITTE = List.of("Suche das Modulhandbuch deines Studiengangs auf der Webseite deines Fachbereichs oder in Stine unter den Prüfungs- und Studienordnungen.", "Lade es als PDF herunter.", "Klicke hier auf „PDF auswählen“ und wähle die Datei.");
    /** Die Wegbeschreibung zum Leistungskonto: EIN Wortlaut für den Schritt und das Hilfe-Popover. */
    public static final List<String> HILFE_KONTO_SCHRITTE = List.of("Fahre in Stine oben mit der Maus über „Studium“.",
            "Klicke dann unter „Prüfungen“ auf „Leistungskonto“.", "Drücke dort Strg + A und Strg + C und füge den Text hier ein.",
            "Die ganze Seite darf dabei mit; die App ignoriert den Rest.");
    public static final String HILFE_TIPP = "Eine kurze Anleitung in einzelnen Schritten.";
    public static final String HILFE_LINK = "Wie geht das? ›";
    public static final String ZURUECKSETZEN_TIPP = "Leert das Textfeld. Mit Strg + Z holst du den Text zurück.";
    public static final String ZURUECKSETZEN = "Zurücksetzen";
    public static final String KONTO_OPTIONAL = "Das Leistungskonto ist freiwillig. Ohne Leistungskonto werden alle Module als offen angelegt.";
    public static final String HANDBUCH_WEITER_GRUND = "Wähle zuerst das PDF mit dem Modulhandbuch.";
    public static final List<String> SCHRITTE = List.of("Modulhandbuch", "Leistungskonto", "Ziel", "Vorschau");
    public static final String KONTO_TITEL = "Leistungskonto einfügen";
    public static final String KONTO_ANLEITUNG = "So findest du dein Leistungskonto: " + String.join(" ", HILFE_KONTO_SCHRITTE);
    public static final String ZWISCHENABLAGE = "Aus Zwischenablage einfügen";
    public static final String ZWISCHENABLAGE_LEER = "Die Zwischenablage ist leer. Kopiere zuerst den Text in Stine.";
    public static final String SPERRE_HANDBUCH = "Zuerst das Modulhandbuch einlesen.";
    public static final String SPERRE_ZIEL = "Zuerst das Ziel wählen und auf „Weiter“ klicken.";
    public static final String ZURUECK_GRUND = "Das ist der erste Schritt.";
    public static final String WEITER = "Weiter";
    public static final String ZURUECK = "Zurück";
    public static final String DATENSCHUTZ =
            "Alles wird nur auf deinem Computer verarbeitet, nichts wird gesendet. Der Text und das PDF werden nicht gespeichert, nur die ausgelesenen Daten.";
    public static final String HANDBUCH_TITEL = "Modulhandbuch wählen";
    public static final String HANDBUCH_ANLEITUNG = "Das Modulhandbuch deines Studiengangs findest du auf der Webseite deines Fachbereichs oder in Stine unter den Prüfungs- und Studienordnungen. Speichere es als PDF und wähle es hier aus.";
    public static final String PDF_WAEHLEN = "PDF auswählen";
    public static final String KEINE_DATEI = "Keine Datei gewählt";
    public static final String AUS_ENTWURF = "Aus dem Zwischenspeicher übernommen";
    public static final String KONTO_AUS_ENTWURF = "Das Leistungskonto ist aus dem Zwischenspeicher übernommen. Zum Ändern füge es neu ein.";
    public static final String PDF_FILTER = "PDF-Dateien";
    public static final String WIRD_GELESEN = "Wird gelesen";
    public static final String ERFOLG = "Super, das hat geklappt.";
    public static final String WEITER_HINWEIS = "Du kannst jetzt auf „Weiter“ klicken.";
    public static final String ZU_LANGE = "Das dauert ungewöhnlich lange.";
    public static final String ERNEUT_VERSUCHEN = "Erneut versuchen";
    /** Wenn beim Lesen etwas Unerwartetes passiert: kein Fachwort, ein klarer nächster Schritt. */
    public static final String KONTO_NICHT_GELESEN =
            "Das Leistungskonto konnte nicht gelesen werden. Kopiere den ganzen Text aus Stine noch einmal und füge ihn ein.";
    public static final String UEBERSPRINGEN = "Überspringen";
    public static final String HANDBUCH_FEHLER_TIPP = "Wähle die Datei noch einmal oder eine andere Datei.";
    public static final String KONTO_FEHLER_TIPP = "Füge den Text noch einmal ein, oder leere das Feld und mache ohne Leistungskonto weiter.";
    public static final String HANDBUCH_LIEST_GRUND = "Das Modulhandbuch wird noch gelesen.";
    public static final String HANDBUCH_FEHLER_GRUND = "Das Modulhandbuch konnte nicht gelesen werden. Wähle eine andere Datei.";
    public static final String KONTO_LIEST_GRUND = "Der Text wird noch gelesen.";
    public static final String KONTO_FEHLER_GRUND = "Der Text konnte nicht gelesen werden. Füge ihn noch einmal ein oder leere das Feld.";

    public static String handbuchGelesen(int module) {
        return "Modulhandbuch gelesen: " + module + (module == 1 ? " Modul." : " Module.");
    }

    public static String kontoGelesen(int module, long bestanden) {
        return "Leistungskonto gelesen: " + module + (module == 1 ? " Modul, " : " Module, ") + bestanden + " bestanden.";
    }
    public static final String PROFIL_TITEL = "Profil für den Import";
    public static final String PROFIL_ANLEITUNG = "Gib dem neuen Profil einen Namen und prüfe die Angaben. Sie sind aus deinen Dateien vorbelegt und du kannst sie ändern.";
    public static final String ZURUECK_ZUR_VORSCHAU = "Zurück";
    public static final String PROFIL_WIRD_ANGELEGT = "Das Profil wird angelegt.";
    public static final String DATEN_WERDEN_IMPORTIERT = "Die Daten werden importiert.";
    public static final String OEFFNEN_TITEL = "Import fertig";
    public static final String OEFFNEN_FRAGE = "Neues Profil jetzt öffnen?";
    public static final String OEFFNEN = "Öffnen";
    public static final String SPAETER = "Später";
    public static final String FEHLER_ALLGEMEIN = "Der Import hat nicht geklappt. Es wurde nichts gespeichert.";

    /** Beschriftung eines Schritts in der Anzeige: "2 Modulhandbuch", erledigt "✓ Leistungskonto". */
    public static String schrittText(int index, boolean erledigt) {
        return (erledigt ? "✓" : String.valueOf(index + 1)) + " " + SCHRITTE.get(index);
    }

    public static String erfolg(int module, String profilName) {
        return "Import fertig: " + module + (module == 1 ? " Modul" : " Module") + " in Profil " + profilName;
    }

    public static String importFehler(Throwable grund) {
        return grund instanceof IllegalArgumentException && grund.getMessage() != null && !grund.getMessage().isBlank()
                ? FEHLER_ALLGEMEIN + " " + grund.getMessage() : FEHLER_ALLGEMEIN;
    }

    public static String dateiFehler(Throwable grund) {
        return grund instanceof ImportFehler ? grund.getMessage() : HANDBUCH_DATEI;
    }

    // Import
    public static String angabenVerworfen(String modul, String grund) {
        return "Beim Modul \"" + kurz(modul) + "\" sind Angaben aus dem Handbuch nicht möglich und wurden nicht übernommen: " + grund
                + " Du kannst sie nach dem Import im Modul selbst eintragen.";
    }

    public static String noteVerworfen(String modul) {
        return "Die Note des Moduls \"" + kurz(modul) + "\" ist keine gültige Note. Das Modul wird als bestanden ohne Note angelegt.";
    }

    private static String kurz(String text) {
        String t = text == null ? "" : text.strip();
        return t.length() > 40 ? t.substring(0, 40) : t;
    }

    // ---------------------------------------------------------------- Ziel: neues oder bestehendes Profil

    public static final String ZIEL_TITEL = "Wohin soll importiert werden?";
    public static final String ZIEL_NEU = "Neues Profil anlegen";
    public static final String ZIEL_BESTEHEND = "In ein bestehendes Profil importieren";
    public static final String ZIEL_PROFIL = "Profil";
    /** Runde 10 (Prüfung 26.11.): Aus den Einstellungen gibt es kein Ziel zu wählen, nur Ergänzen oder Ersetzen. */
    public static final String ZIEL_TITEL_AKTUELL = "Wie soll importiert werden?";

    public static String zielAktuell(String profil) {
        return "Der Import geht in dein Profil „" + profil + "“.";
    }
    public static final String ZIEL_ERSETZEN = "Bisherige Studiumsdaten ersetzen";
    public static final String ZIEL_ERSETZEN_SATZ = "Löscht Bereiche, Module und Versuche dieses Profils und legt sie neu an.";
    public static final String ZIEL_ERGAENZEN = "Mit den Daten ergänzen";
    public static final String ZIEL_ERGAENZEN_SATZ = "Behält alles, was schon da ist, und fügt nur Neues hinzu.";
    /** Runde 12 (R10-4): Profil ohne Bereiche, Module und Versuche: keine Wahl, nur dieser Hinweis. */
    public static final String ZIEL_NEU_HINZU = "Neu hinzufügen";
    public static final String ZIEL_NEU_HINZU_SATZ = "Dein Profil hat noch keine Studiumsdaten. Sie kommen neu dazu, "
            + "und die Angaben aus dem Leistungskonto ergänzen die Stammdaten deines Profils.";
    public static final String ZIEL_KEIN_PROFIL = "Es gibt noch kein Profil. Lege ein neues Profil an.";
    public static final String PROFIL_NICHT_GEFUNDEN = "Dieses Profil gibt es nicht mehr.";
    /** Runde 10: Bezeichnung, wenn weder Profil noch Stine einen Studiengang nennen. */
    public static final String STUDIUM_OHNE_NAME = "Studium";
    public static final String FELD_EMPFOHLENES_SEMESTER = "Empfohlenes Semester";

    // Vorschau beim Ergänzen
    public static final String STATUS_NEU = "neu";
    public static final String STATUS_VORHANDEN = "vorhanden";
    public static final String BEREICH_NEU = "neu";
    public static final String BEREICH_VORHANDEN = "vorhanden";

    public static final String STATUS_VERSUCH = "Stand aus dem Leistungskonto";
    public static final String FELD_VORAUSSETZUNGEN = "Voraussetzungen";

    public static String statusErgaenzt(List<String> felder) {
        return "wird ergänzt (" + felder.size() + (felder.size() == 1 ? " Feld)" : " Felder)");
    }

    /** Tooltip der Statuszelle: die Felder, die ergänzt werden, und der Hinweis zum Titel; null, wenn es nichts zu erklären gibt. */
    public static String statusTipp(boolean ergaenzt, List<String> felder, boolean titelAbweicht) {
        List<String> teile = new java.util.ArrayList<>();
        if (ergaenzt) {
            teile.add(statusErgaenztTipp(felder));
        }
        if (titelAbweicht) {
            teile.add(STATUS_TITEL_TIPP);
        }
        return teile.isEmpty() ? null : String.join(" ", teile);
    }

    /** Die Felder, die ergänzt werden, für den Tooltip. */
    public static String statusErgaenztTipp(List<String> felder) {
        return "Wird ergänzt: " + String.join(", ", felder);
    }

    public static String zusammenfassungErgaenzen(long neu, long ergaenzt, long vorhanden) {
        return neu + (neu == 1 ? " neues Modul, " : " neue Module, ") + ergaenzt + (ergaenzt == 1 ? " wird ergänzt, " : " werden ergänzt, ")
                + vorhanden + " schon vorhanden";
    }

    public static String bereichPunkteAbweichung(String bereich, int vorhanden, int importiert) {
        return Leistungseinheit.text("Im Bereich „" + bereich + "“ sind im Profil " + vorhanden + " {LP} nötig, im Import " + importiert
                + " {LP}. Es bleibt bei " + vorhanden + " {LP}.");
    }

    /** Stufe "Bitte prüfen": Die nötigen LP eines neuen Bereichs wurden gekappt, weil das Profil sonst mehr LP verlangt als es hat. */
    public static String bereichPunkteGekuerzt(String bereich, int imProfil, int laut, int gesamt) {
        return Leistungseinheit.text("Nötige {LP} für " + bereich + ": " + laut + " {LP} laut Konto, " + imProfil
                + " {LP} im Profil, weil das Profil sonst mehr als " + gesamt + " {LP} verlangt. Du kannst das nach dem Import im Bereich ändern.");
    }

    /** Im Schritt Ziel bei „Mit den Daten ergänzen“, wenn das Profil schon Bereiche mit nötigen LP hat. */
    public static String zielBereicheHinweis() {
        return Leistungseinheit.text("Dein Profil hat schon Bereiche mit nötigen {LP}. "
                + "Beim Ergänzen kommen die importierten Bereiche dazu, deine bisherigen bleiben unverändert.");
    }

    public static String titelImProfilWeichtAb(String kuerzel, String imProfil, String imHandbuch) {
        return "Der Titel weicht ab (" + kuerzel + ", Titel im Profil: „" + imProfil + "“, Titel im Handbuch: „" + imHandbuch
                + "“). Das Modul bleibt, wie es ist.";
    }

    public static final String STATUS_TITEL_WEICHT_AB = "Titel anders";
    public static final String STATUS_TITEL_TIPP = "Der Titel im Profil ist ein anderer als im Handbuch. Das Modul bleibt, wie es ist.";

    public static String statusMitTitel(String status, boolean titelWeichtAb) {
        return titelWeichtAb ? status + ", " + STATUS_TITEL_WEICHT_AB : status;
    }

    public static String nameDoppeltImProfil(String name, String neu) {
        return "Ein Modul „" + name + "“ gibt es im Profil schon, mit anderem Kürzel. Das neue Modul heißt „" + neu + "“.";
    }

    public static String versuchPruefen(String kuerzel, String name) {
        return (kuerzel == null ? "" : kuerzel + " ") + name + ": Im Leistungskonto ist das Modul bestanden, im Profil hat es aber schon"
                + " andere Versuche. Es wurde nichts geändert.";
    }

    // Bestätigung vor dem Import
    public static final String BESTAETIGEN_IMPORTIEREN = "Importieren?";
    public static final String BESTAETIGEN_NEU = "Es wird ein neues Profil angelegt. Dein bisheriges Profil bleibt unverändert.";
    public static final String ERSETZEN_TITEL = "Bisherige Studiumsdaten ersetzen?";
    public static final String ERSETZEN = "Ersetzen";

    public static String bestaetigenErgaenzen(String profil) {
        return "Die Daten werden deinem Profil " + profil + " hinzugefügt. Vorhandenes bleibt unverändert.";
    }

    public static String bestaetigenErsetzen(ErsetzenFolgen f) {
        String loeschen = "In diesem Profil werden gelöscht: " + f.bereiche() + (f.bereiche() == 1 ? " Bereich, " : " Bereiche, ")
                + f.module() + (f.module() == 1 ? " Modul, " : " Module, ") + f.versuche() + (f.versuche() == 1 ? " Versuch" : " Versuche")
                + (f.semesterplanEintraege() > 0 ? " (davon " + f.semesterplanEintraege() + " im Semesterplan)." : ".");
        String kalender = f.kalenderOhneModulbezug() == 0 ? "" : " " + f.kalenderOhneModulbezug()
                + (f.kalenderOhneModulbezug() == 1 ? " Kalendereintrag bleibt, verliert" : " Kalendereinträge bleiben, verlieren")
                + " aber den Modulbezug.";
        return loeschen + kalender + " Das lässt sich nicht rückgängig machen. Wenn du nichts verlieren willst, wähle „Ergänzen“.";
    }

    public static final String OEFFNEN_FRAGE_BESTEHEND = "Dieses Profil jetzt öffnen?";

    public static String erfolgErgaenzt(int neu, int ergaenzt, String profil) {
        return "Import fertig: " + neu + (neu == 1 ? " neues Modul, " : " neue Module, ") + ergaenzt + " ergänzt in Profil " + profil;
    }
}
