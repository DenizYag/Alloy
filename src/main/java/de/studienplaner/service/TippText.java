package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Die kurzen Tipps in der Leiste (alle Texte an einer Stelle, rein). Jeder Tipp passt zu einer Funktion, die es wirklich gibt;
 * er hat optional eine Seite, zu der er passt. Einzelne Wörter darin sind Links mit eigenem Ziel: Im Text steht {@code [Wort|ZIEL]},
 * das ZIEL ist der Name eines {@link Navigationsziel} oder {@code PROFILMENUE}. Höchstens {@value #MAX_ZEICHEN} Zeichen, einfache
 * Wörter, keine Auslassungspunkte, keine Tipps zu Funktionen, die es noch nicht gibt (Test gegen Länge, verbotene Wörter, Ziele).
 */
public final class TippText {

    public static final int MAX_ZEICHEN = 110;
    public static final String VORSATZ = "Tipp: ";
    private static final String PROFILMENUE = "PROFILMENUE";

    /**
     * Ein Abschnitt des Tipps. Ohne Ziel und ohne Profilmenü ist er einfacher Text, sonst ein Link.
     *
     * @param ziel        wohin der Klick springt (null = kein Seitenlink)
     * @param profilmenue true: der Klick öffnet die Profil-Liste der Leiste
     * @param kontext     der Teil hinter dem Doppelpunkt ({@code [Optionen|OPTIONEN:Anzeige]}: der Reiter), sonst null
     */
    public record Teil(String text, Navigationsziel ziel, boolean profilmenue, String kontext) {
        public Teil(String text, Navigationsziel ziel, boolean profilmenue) {
            this(text, ziel, profilmenue, null);
        }

        public boolean istLink() {
            return ziel != null || profilmenue;
        }
    }

    /**
     * @param id    feste Kennung (zum Beispiel MODUL_MATERIAL), damit andere Teile der App (Onboarding) einen Tipp wiederverwenden können
     * @param text  der ganze Text ohne Link-Zeichen
     * @param teile die Abschnitte in der Reihenfolge des Textes
     * @param seite die Seite, zu der der Tipp passt (null = passt überall)
     */
    public record Tipp(String id, String text, List<Teil> teile, Navigationsziel seite) {

        /** Baut einen Tipp ohne eigene ID (Tests). */
        public static Tipp aus(String markup, Navigationsziel seite) {
            return aus("OHNE_ID", markup, seite);
        }

        /** Baut einen Tipp aus dem Text mit {@code [Wort|ZIEL]}-Links. */
        public static Tipp aus(String id, String markup, Navigationsziel seite) {
            List<Teil> teile = new ArrayList<>();
            StringBuilder ganz = new StringBuilder();
            int pos = 0;
            while (pos < markup.length()) {
                int auf = markup.indexOf('[', pos);
                if (auf < 0) {
                    teile.add(new Teil(markup.substring(pos), null, false));
                    ganz.append(markup, pos, markup.length());
                    break;
                }
                int strich = markup.indexOf('|', auf);
                int zu = markup.indexOf(']', auf);
                if (auf > pos) {
                    teile.add(new Teil(markup.substring(pos, auf), null, false));
                    ganz.append(markup, pos, auf);
                }
                String wort = markup.substring(auf + 1, strich);
                String ziel = markup.substring(strich + 1, zu);
                int doppelpunkt = ziel.indexOf(':');
                String kontext = doppelpunkt < 0 ? null : ziel.substring(doppelpunkt + 1);
                ziel = doppelpunkt < 0 ? ziel : ziel.substring(0, doppelpunkt);
                boolean menue = PROFILMENUE.equals(ziel);
                teile.add(new Teil(wort, menue ? null : Navigationsziel.valueOf(ziel), menue, kontext));
                ganz.append(wort);
                pos = zu + 1;
            }
            return new Tipp(id, ganz.toString(), List.copyOf(teile), seite);
        }

        public boolean hatLink() {
            return teile.stream().anyMatch(Teil::istLink);
        }
    }

    private TippText() {
    }

    private static Tipp t(String id, Navigationsziel seite, String markup) {
        return Tipp.aus(id, markup, seite);
    }

    /** Alle Tipps (Gruppen: Seiten, dann "Überall"). Jeder hat eine feste ID für das Onboarding ({@link #nachId}). */
    public static final List<Tipp> ALLE = List.of(
            t("MENUE_HEUTE", Navigationsziel.MENUE,
                    "Doppelklick auf einen Eintrag in „Heute“ öffnet ihn im [Kalender|KALENDER], dort änderst du ihn sofort."),
            t("MENUE_FORTSCHRITT", Navigationsziel.LERNPLANER,
                    "Klicke in der Karte [Heute|MENUE] auf „Überfälliges nachholen“, dann liegt Verpasstes wieder vor der Prüfung."),
            t("MENUE_WEISHEIT", Navigationsziel.MENUE,
                    "Lies die Weisheit des Tages im Menü; sie wechselt täglich. Deine Einheiten planst du im [Lern-Planer|LERNPLANER]."),
            t("MENUE_KACHEL", Navigationsziel.MENUE,
                    "Klicke auf eine Kachel, dann springst du zu ihrer Seite, etwa zur [Klausurübersicht|KLAUSUREN]."),
            t("BEREICH_FARBE", Navigationsziel.MODULBEREICHE,
                    "Gib jedem Bereich eine eigene Farbe, dann erkennst du ihn im [Klausur-Planer|PLANER] auf einen Blick."),
            t("BEREICH_WERTUNG", Navigationsziel.MODULBEREICHE,
                    "Stelle die Wertung eines Bereichs ein, damit die [Prognose|PROGNOSE] deine Gesamtnote richtig rechnet."),
            t("BEREICH_STAND", Navigationsziel.MODULBEREICHE,
                    "Wähle einen Bereich und lies rechts den Stand; so weißt du, welche [Module|MODULE] noch fehlen."),
            t("MODUL_MATERIAL", Navigationsziel.MODULE,
                    "Klicke im Panel auf „Materialplan“, dann legt die App alle Folien und Blätter im [Kalender|KALENDER] an."),
            t("MODUL_AUSFALL", Navigationsziel.MODULE,
                    "Trage im Materialplan Ausfallwochen ein, dann überspringt die App Feiertage im [Kalender|KALENDER]."),
            t("MODUL_VORAUSSETZUNG", Navigationsziel.MODULE,
                    "Trage Voraussetzungen ein, dann sperrt der [Klausur-Planer|PLANER] ein zu frühes Einplanen für dich."),
            t("MODUL_LERNZEIT", Navigationsziel.MODULE,
                    "Lies die empfohlene Lernzeit eines Moduls und plane sie gleich im [Lern-Planer|LERNPLANER] ein."),
            t("MODUL_VERSUCH", Navigationsziel.MODULE,
                    "Wähle „Versuch für dieses Modul einplanen“, dann steht der Termin in der [Klausurübersicht|KLAUSUREN]."),
            t("MODUL_AUFWAND", Navigationsziel.MODULE,
                    "Trage deinen eigenen Lernaufwand ein, dann rechnet der [Lern-Planer|LERNPLANER] mit deinem Wert."),
            t("MODUL_KUERZEL", Navigationsziel.MODULE,
                    "Gib jedem Modul ein eigenes Kürzel, dann findest du es im [Klausur-Planer|PLANER] schneller."),
            t("KLAUSUR_LERNPLAN", Navigationsziel.KLAUSUREN,
                    "Hake das Modul im [Lern-Planer|LERNPLANER] an, dann zeigt die Spalte Lernplan hier den Haken."),
            t("KLAUSUR_BILANZ", Navigationsziel.KLAUSUREN,
                    "Beachte die orange Bilanz: Sie zeigt Rückstand, den du im [Lern-Planer|LERNPLANER] nachholst."),
            t("KLAUSUR_DOPPELT", Navigationsziel.KLAUSUREN,
                    "Öffne „Doppelte Versuche“ und prüfe die Vorschau; danach steht alles im [Kalender|KALENDER] nur einmal."),
            t("KLAUSUR_BEARBEITEN", Navigationsziel.KLAUSUREN,
                    "Doppelklick auf Datum, Uhrzeit oder Ort ändert den Wert, der Termin steht dann im [Kalender|KALENDER]."),
            t("SEMESTER_GRUPPEN", Navigationsziel.SEMESTERPLANER,
                    "Füge die Kleingruppen aus Stine ein; nach dem Aktivieren stehen die Termine im [Kalender|KALENDER]."),
            t("SEMESTER_ANWESEND", Navigationsziel.SEMESTERPLANER,
                    "Hake Anwesend nur an, wo du wirklich hingehst; die freie Zeit nutzt der [Lern-Planer|LERNPLANER]."),
            t("SEMESTER_WAHLFREI", Navigationsziel.SEMESTERPLANER,
                    "Markiere Wahl- und Freibereiche in den [Modulbereichen|MODULBEREICHE], dann plant der Vorschlag Pflicht zuerst."),
            t("NOTIZ_TODO_HEUTE", Navigationsziel.NOTIZEN,
                    "Gib einem To-do ein Fälligkeitsdatum, dann steht es am Tag unter Heute; Termine stehen im [Kalender|KALENDER]."),
            t("NOTIZ_MODUL", Navigationsziel.NOTIZEN,
                    "Ordne eine Notiz einem Modul zu, dann findest du sie neben deinen [Modulen|MODULE] leichter wieder."),
            t("NOTIZ_SUCHE", Navigationsziel.NOTIZEN,
                    "Suche mit mehreren Wörtern; Termine zum Thema stehen im [Kalender|KALENDER]."),
            t("TIMER_SACHE", Navigationsziel.LERN_TIMER,
                    "Wähle eine offene Sache von heute, dann hakt „Fertig“ sie im [Kalender|KALENDER] ab."),
            t("TIMER_FORTSCHRITT", Navigationsziel.LERN_TIMER,
                    "Speichere jede Lernzeit, dann wächst der Fortschritt im [Lern-Planer|LERNPLANER] mit."),
            t("TIMER_KALENDER", Navigationsziel.LERN_TIMER,
                    "Gespeicherte Lernzeit steht als erledigte Lerneinheit im [Kalender|KALENDER]; minimieren darfst du die App dabei."),
            t("LIFESTYLE_KARTEN", Navigationsziel.LIFESTYLE,
                    "Klick auf eine Karte, etwa [Schlaf|SCHLAF], dann landest du direkt im passenden Reiter."),
            t("LIFESTYLE_BLICK", Navigationsziel.LIFESTYLE,
                    "Trag regelmäßig dein [Gewicht|GEWICHT] ein, dann wird „Auf einen Blick“ genauer."),
            t("LIFESTYLE_ZIEL", Navigationsziel.LIFESTYLE,
                    "Setz unter [Gewicht|GEWICHT] ein Zielgewicht, dann sagt die Übersicht, wann du es erreichst."),
            t("GEWICHT_ZIEL", Navigationsziel.GEWICHT,
                    "Trag ein Zielgewicht ein, dann zeigt dir die [Übersicht|LIFESTYLE], wann du es erreichst."),
            t("GEWICHT_MITTEL", Navigationsziel.GEWICHT,
                    "Achte auf das Mittel der 7 Tage statt auf einen Tag; dein Essen trägst du unter [Ernährung|ERNAEHRUNG] ein."),
            t("GEWICHT_TAEGLICH", Navigationsziel.GEWICHT,
                    "Wiege dich morgens nach dem Aufstehen; Körperfett und Bedarf stehen unter [Körper|KOERPER]."),
            t("SCHLAF_REGEL", Navigationsziel.SCHLAF,
                    "Geh ungefähr zur gleichen Zeit schlafen; deinen Schnitt der Woche zeigt die [Übersicht|LIFESTYLE]."),
            t("SCHLAF_MITTERNACHT", Navigationsziel.SCHLAF,
                    "Trag nach Mitternacht einfach die Uhrzeit ein; der Abend bleibt der Vortag. Zur [Übersicht|LIFESTYLE]."),
            t("SCHLAF_QUALITAET", Navigationsziel.SCHLAF,
                    "Vergib Sterne für die Qualität; den Schnitt der Woche zeigt die [Übersicht|LIFESTYLE]."),
            t("FITNESS_SATZ", Navigationsziel.FITNESS,
                    "Trag jeden Satz ein; aus Gym, Läufen und Schritten rechnet [Körper|KOERPER] deinen Bedarf."),
            t("FITNESS_SPORT", Navigationsziel.FITNESS,
                    "Trag Sport im [Kalender|KALENDER] mit der Art Sport ein, dann plant der Lern-Planer nicht hinein."),
            t("FITNESS_SCHRITTE", Navigationsziel.FITNESS,
                    "Übernimm deine Schritte aus Apple Health; sie fließen in deinen Bedarf unter [Körper|KOERPER] ein."),
            t("KOERPER_MASSBAND", Navigationsziel.KOERPER,
                    "Miss Bauch und Hals, dann rechnet die App mit Körperfett; das Gewicht kommt aus [Gewicht|GEWICHT]."),
            t("KOERPER_BEWEGUNG", Navigationsziel.KOERPER,
                    "Lass die Bewegung leer, dann nimmt die App Gym, Läufe und Schritte aus [Sport|FITNESS]."),
            t("KOERPER_ALLTAG", Navigationsziel.KOERPER,
                    "Wähle den Alltag ohne Sport; dein Tagesziel steht dann unter [Ernährung|ERNAEHRUNG]."),
            t("ERNAEHRUNG_VORLAGE", Navigationsziel.ERNAEHRUNG,
                    "Wähle bei „Was“ einen früheren Eintrag, dann übernimmt die App die Kalorien; Bedarf: [Körper|KOERPER]."),
            t("ERNAEHRUNG_ZIEL", Navigationsziel.ERNAEHRUNG,
                    "Wähle dein Ziel; wann du dein Wunschgewicht erreichst, zeigt die [Übersicht|LIFESTYLE]."),
            t("ERNAEHRUNG_EIWEISS", Navigationsziel.ERNAEHRUNG,
                    "Trag beim Abnehmen auch Eiweiß ein, es hilft Muskeln zu halten; den Verlauf zeigt [Gewicht|GEWICHT]."),
            t("FINANZ_MONATLICH", Navigationsziel.FINANZEN,
                    "Lass Miete und Lohn monatlich wiederkehren; deine Arbeitszeiten stehen unter [Einsätze|ARBEIT_EINSAETZE]."),
            t("FINANZ_KATEGORIE", Navigationsziel.FINANZEN,
                    "Benenne eine Kategorie um, dann ändern sich alle Einträge mit; den Saldo zeigt die [Übersicht|LIFESTYLE]."),
            t("FINANZ_KREDIT", Navigationsziel.FINANZEN,
                    "Probier im Reiter Kredite einen Zusatzbetrag aus; den Monat siehst du in der [Übersicht|LIFESTYLE]."),
            t("KLAUSUR_IMPORT", Navigationsziel.KLAUSUREN,
                    "Übernimm Prüfungstermine per [Klausur-Termin-Import|KLAUSUR_IMPORT], statt sie einzeln zu tippen."),
            t("KLAUSUR_NOTE", Navigationsziel.KLAUSUREN,
                    "Trage eine Note ein, dann zeigt die [Prognose|PROGNOSE] sofort, wie sich dein Schnitt verändert."),
            t("PROGNOSE_WENN", Navigationsziel.PROGNOSE,
                    "Spiele in „Was wäre wenn“ Noten durch; echte Ergebnisse trägst du in der [Klausurübersicht|KLAUSUREN] ein."),
            t("PROGNOSE_ZIEL", Navigationsziel.PROGNOSE,
                    "Setze im Reiter Zielnote deinen Wunschschnitt, dann siehst du, was offene [Module|MODULE] brauchen."),
            t("PROGNOSE_WERTUNG", Navigationsziel.PROGNOSE,
                    "Ändere im Reiter Wertungen die Wertung, sie gilt sofort; Bereiche: [Modulbereiche|MODULBEREICHE]."),
            t("PLANER_VERSCHIEBEN", Navigationsziel.PLANER,
                    "Verschiebe ein Modul mit ↔ in ein anderes Semester; Termine prüfst du in der [Klausurübersicht|KLAUSUREN]."),
            t("PLANER_GRAU", Navigationsziel.PLANER,
                    "Graue Module haben eine fehlende Voraussetzung; trage sie bei den [Modulen|MODULE] nach."),
            t("PLANER_LEGENDE", Navigationsziel.PLANER,
                    "Erkenne Bereiche an der Farbe der Legende; ändern kannst du sie bei den [Modulbereichen|MODULBEREICHE]."),
            t("KALENDER_ABHAKEN", Navigationsziel.KALENDER,
                    "Hake Folien und Blätter hier ab, dann zeigt der Materialplan bei den [Modulen|MODULE] „x von n“."),
            t("KALENDER_ANSTEHEND", Navigationsziel.KALENDER,
                    "Lies die Liste „Anstehend“, um nahe Fristen zu sehen; ihre Länge stellst du in den [Optionen|OPTIONEN:Anzeige] ein."),
            t("KALENDER_BEARBEITUNGSZEIT", Navigationsziel.KALENDER,
                    "Plane beim Übungsblatt die Bearbeitungszeit mit; den Standard setzt du in den [Optionen|OPTIONEN:Lern-Planer]."),
            t("KALENDER_SERIE", Navigationsziel.KALENDER,
                    "Ändere in einer Serie nur einen Termin, der Rest bleibt; bei Arbeit geht das auch in den [Einsätzen|ARBEIT_EINSAETZE]."),
            t("LERN_HEUTE", Navigationsziel.LERNPLANER,
                    "Klicke im Reiter Heute auf „Überfälliges nachholen“; so liegt Verpasstes vor der [Prüfung|KLAUSUREN]."),
            t("LERN_VORSCHAU", Navigationsziel.LERNPLANER,
                    "Prüfe in der Vorschau alt und neu; erst deine Bestätigung verschiebt Einheiten im [Kalender|KALENDER]."),
            t("LERN_ZIEHEN", Navigationsziel.LERNPLANER,
                    "Ziehe im Wochenplan eine Einheit auf eine andere Zeit; Warnungen folgen den [Optionen|OPTIONEN:Lern-Planer]."),
            t("LERN_STUFE", Navigationsziel.LERNPLANER,
                    "Wähle je Modul Rookie, Boss oder Nerd, dann passt die Lernzeit zu dir; Details: [Module|MODULE]."),
            t("LERN_FREI", Navigationsziel.LERNPLANER,
                    "Trage Urlaub als lernfreie Zeit ein, dann plant die App nicht hinein; Arbeit: [Einsätze|ARBEIT_EINSAETZE]."),
            t("LERN_OPTIONEN", Navigationsziel.LERNPLANER,
                    "Stelle Tageslimit und Lernzeitfenster in den [Optionen|OPTIONEN:Lern-Planer] ein, dann überlastet dich kein Tag."),
            t("LERN_ABHAKEN", Navigationsziel.LERNPLANER,
                    "Hake jede Einheit im [Kalender|KALENDER] ab, dann stimmen Fortschritt und Bilanz."),
            t("EINSATZ_STATUS", Navigationsziel.ARBEIT_EINSAETZE,
                    "Ändere den Status am Symbol eines Einsatzes, dann stimmen Monatszahlen und [Stundenkonto|ARBEIT_STUNDENKONTO]."),
            t("EINSATZ_BEARBEITEN", Navigationsziel.ARBEIT_EINSAETZE,
                    "Doppelklick auf Titel, Datum oder Zeit ändert einen Einsatz; den Lohn stellst du in [Job-Profilen|ARBEIT_JOBPROFILE] ein."),
            t("EINSATZ_MONAT", Navigationsziel.ARBEIT_EINSAETZE,
                    "Klicke auf eine Monatsüberschrift, springe zu diesem Monat und prüfe das [Stundenkonto|ARBEIT_STUNDENKONTO]."),
            t("JOB_VERGUETUNG", Navigationsziel.ARBEIT_JOBPROFILE,
                    "Wähle im Job-Profil Lohn oder Gehalt, dann rechnen die [Einsätze|ARBEIT_EINSAETZE] richtig ab."),
            t("JOB_STUNDEN", Navigationsziel.ARBEIT_JOBPROFILE,
                    "Trage vereinbarte Stunden ein, dann führt das [Stundenkonto|ARBEIT_STUNDENKONTO] dein Soll mit."),
            t("JOB_ENDE", Navigationsziel.ARBEIT_JOBPROFILE,
                    "Setze „Beschäftigt bis“, wenn ein Job endet; die [Einsätze|ARBEIT_EINSAETZE] bleiben erhalten."),
            t("KONTO_BUCHUNG", Navigationsziel.ARBEIT_STUNDENKONTO,
                    "Buche Urlaub, Krank und Feiertag im Konto; Einsätze trägst du bei den [Einsätzen|ARBEIT_EINSAETZE] ein."),
            t("KONTO_BALKEN", Navigationsziel.ARBEIT_STUNDENKONTO,
                    "Schau auf die Monatsbalken, um Trends zu sehen; die Ursachen findest du in den [Einsätzen|ARBEIT_EINSAETZE]."),
            t("KONTO_MINUS", Navigationsziel.ARBEIT_STUNDENKONTO,
                    "Minusstunden kürzen das Gehalt nicht; die Berechnung stellst du im [Job-Profil|ARBEIT_JOBPROFILE] ein."),
            // Runde 15b: Bereichs-Übersichten
            t("STUDIUM_UEB_KACHELN", Navigationsziel.STUDIUM_UEBERSICHT,
                    "Klicke eine Kachel an, dann öffnet sich die Seite; mit den [Modulen|MODULE] fängst du an."),
            t("STUDIUM_UEB_KLAUSUR", Navigationsziel.STUDIUM_UEBERSICHT,
                    "Öffne die [Klausurübersicht|KLAUSUREN], um Termine und Ergebnisse an einem Ort zu sehen."),
            t("STUDIUM_UEB_PROGNOSE", Navigationsziel.STUDIUM_UEBERSICHT,
                    "Schau in die [Prognose|PROGNOSE], wie weit du bist und wie lange es noch dauert."),
            t("PLANUNG_UEB_KACHELN", Navigationsziel.PLANUNG_UEBERSICHT,
                    "Klicke eine Kachel an, etwa den [Kalender|KALENDER], dann öffnet sich die Seite."),
            t("PLANUNG_UEB_LERNEN", Navigationsziel.PLANUNG_UEBERSICHT,
                    "Plane deine Lernzeit im [Lern-Planer|LERNPLANER], dann steht sie im Kalender."),
            t("PLANUNG_UEB_NOTIZEN", Navigationsziel.PLANUNG_UEBERSICHT,
                    "Schreib Aufgaben in die [Notizen|NOTIZEN], damit nichts verloren geht."),
            t("ARBEIT_UEB_FRIST", Navigationsziel.ARBEIT_UEBERSICHT,
                    "Klicke die Karte „Nächster Schritt“ an, dann landest du bei den [Bewerbungen|BEWERBUNGEN]."),
            t("ARBEIT_UEB_JOB", Navigationsziel.ARBEIT_UEBERSICHT,
                    "Lege zuerst ein [Job-Profil|ARBEIT_JOBPROFILE] an, dann rechnet die App Lohn und Stunden."),
            t("ARBEIT_UEB_KONTO", Navigationsziel.ARBEIT_UEBERSICHT,
                    "Öffne das [Stundenkonto|ARBEIT_STUNDENKONTO], um Plus- und Minusstunden je Monat zu sehen."),
            // Runde 15: Karriere
            t("BEWERBUNG_FRIST", Navigationsziel.BEWERBUNGEN,
                    "Trag die Frist einer Stelle auf der Merkliste ein, dann steht sie im [Kalender|KALENDER]."),
            t("BEWERBUNG_WEITER", Navigationsziel.BEWERBUNGEN,
                    "Klicke › an einer Karte, dann rückt die Bewerbung weiter; Notizen zur Stelle schreibst du in die [Notizen|NOTIZEN]."),
            t("BEWERBUNG_GESPRAECH", Navigationsziel.BEWERBUNGEN,
                    "Trag den Gesprächstermin mit Uhrzeit ein, dann plant der [Kalender|KALENDER] ihn ein."),
            // Runde 15: Ziele und Gewohnheiten, Dein Jahr
            t("ZIELE_GEWOHNHEIT", Navigationsziel.ZIELE,
                    "Wähle bei einer Gewohnheit nur Tage, die du schaffst; plane sie neben deinen Terminen im [Kalender|KALENDER]."),
            t("ZIELE_TEILSCHRITT", Navigationsziel.ZIELE,
                    "Zerlege ein Ziel in Teilschritte oder verknüpfe es mit einem [Modul|MODULE]; dann zeigt es den Fortschritt."),
            t("ZIELE_REFLEXION", Navigationsziel.ZIELE,
                    "Schreib abends zwei Sätze zur Tagesreflexion und plane den nächsten Tag im [Lern-Planer|LERNPLANER]."),
            t("JAHR_MODULE", Navigationsziel.JAHRESRUECKBLICK,
                    "Dein Jahr zählt bestandene Module; trag Noten bei den [Modulen|MODULE] ein, damit nichts fehlt."),
            t("JAHR_LERNZEIT", Navigationsziel.JAHRESRUECKBLICK,
                    "Starte beim Lernen den [Lern-Timer|LERN_TIMER], dann zählt die Zeit in deinem Jahr."),
            t("JAHR_ZIELE", Navigationsziel.JAHRESRUECKBLICK,
                    "Erledigte [Ziele|ZIELE] und Gewohnheiten zählen auch zu deinem Jahr."),
            t("OPTION_EINHEIT", Navigationsziel.OPTIONEN,
                    "Stelle hier die Einheitsdauer ein, dann rechnet der [Lern-Planer|LERNPLANER] mit deiner Länge."),
            t("OPTION_PUNKTE", Navigationsziel.OPTIONEN,
                    "Wähle, wie die Punkte heißen; dein [Profil|PROFIL_BEARBEITEN] und alle Seiten übernehmen es."),
            t("OPTION_STANDARD", Navigationsziel.OPTIONEN,
                    "Mit „Auf Standard zurücksetzen“ gilt wieder alles wie am Anfang; der [Kalender|KALENDER] zeigt es sofort."),
            t("OPTION_ZWISCHEN", Navigationsziel.OPTIONEN,
                    "Lass das Zwischenspeichern an, dann verlierst du beim Wechsel von den [Modulen|MODULE] nichts."),
            t("OPTION_DATENORDNER", Navigationsziel.OPTIONEN,
                    "Ändere den Datenordner und starte neu; die App kopiert vorher die Datenbank, dein [Profil|PROFIL_BEARBEITEN] bleibt."),
            t("OPTION_STINE", Navigationsziel.OPTIONEN,
                    "Lies Module und Stand mit dem Stine-Import ein und prüfe sie danach bei den [Modulen|MODULE]."),
            t("PROFIL_PUNKTE", Navigationsziel.PROFIL_BEARBEITEN,
                    "Trage Gesamtpunkte und Regelstudienzeit ein, dann stimmen Fortschritt und [Prognose|PROGNOSE]."),
            t("PROFIL_BEGINN", Navigationsziel.PROFIL_BEARBEITEN,
                    "Trage deinen Studienbeginn ein, dann stimmen die Semester im [Klausur-Planer|PLANER]."),
            t("PROFIL_LAGE", Navigationsziel.PROFIL_BEARBEITEN,
                    "Bestätige im Lage-Dialog das Verschieben, dann passen geplante Versuche in der [Klausurübersicht|KLAUSUREN]."),
            t("PROFIL_FEHLT", Navigationsziel.PROFIL_BEARBEITEN,
                    "Fehlt etwas, klicke auf den grauen Knopf, die Blase sagt was; weitere Profile im [Profilmenü|PROFILMENUE]."),
            t("IMPORT_KOPIEREN", Navigationsziel.KLAUSUR_IMPORT,
                    "Kopiere in Stine die ganze Seite Meine Prüfungen, dann findet die App alle Termine für die [Klausurübersicht|KLAUSUREN]."),
            t("IMPORT_FEHLER", Navigationsziel.KLAUSUR_IMPORT,
                    "Prüfe rot umrandete Zellen, der Grund steht beim ⚠; danach landen die Termine im [Kalender|KALENDER]."),
            t("IMPORT_SEMESTER", Navigationsziel.KLAUSUR_IMPORT,
                    "Importiere für ein anderes Semester erneut; das aktuelle stellst du im [Profil|PROFIL_BEARBEITEN] ein."),
            t("IMPORT_DOPPELT", Navigationsziel.KLAUSUR_IMPORT,
                    "Orange Termine stehen schon in einem anderen Semester; räume sie in der [Klausurübersicht|KLAUSUREN] auf."),
            t("ICS_DATEI", Navigationsziel.ICS_IMPORT,
                    "Wähle die .ics-Datei aus Stine oder Moodle, dann zeigt die Vorschau alle Termine für den [Kalender|KALENDER]."),
            t("ICS_NEU_ALT", Navigationsziel.ICS_IMPORT,
                    "Importiere dieselbe Datei später noch einmal, dann entsteht nichts doppelt im [Kalender|KALENDER]."),
            t("ICS_LERNZEIT", Navigationsziel.ICS_IMPORT,
                    "Hake Anwesenheitspflicht an, wenn du hingehen musst; sonst legt der [Lern-Planer|LERNPLANER] Lerneinheiten in den Termin."),
            t("ALLE_NEULADEN", null,
                    "Klicke in der Leiste auf die aktuelle Seite, dann lädt sie neu, zum Beispiel den [Kalender|KALENDER]."),
            t("ALLE_BLASE", null,
                    "Klicke einen grauen Knopf an, dann sagt eine Blase, was fehlt; Profile: [Profilmenü|PROFILMENUE]."),
            t("ALLE_DATENORDNER", null,
                    "Prüfe in den [Optionen|OPTIONEN] Datenordner und letzte Sicherung, dann weißt du, wo deine Daten liegen."),
            t("ALLE_ZWISCHENSPEICHERN", null,
                    "Schalte in den [Optionen|OPTIONEN] das Zwischenspeichern ein, dann fragt dich die App nie umsonst."),
            t("ALLE_WIEDERHERSTELLEN", null,
                    "Fragt die App beim Start nach dem SQL-Export, wähle Wiederherstellen; Ordner: [Optionen|OPTIONEN]."),
            t("ALLE_SICHERUNG", null,
                    "Warnt der Start vor fehlenden Daten, nimm in den [Optionen|OPTIONEN] die letzte Sicherung."),
            t("ALLE_ZWEITER_START", null,
                    "Starte die App nur einmal, ein zweiter Start bricht zum Schutz der Daten ab; Profile: [Profilmenü|PROFILMENUE]."),
            t("ALLE_ABHAKEN", null,
                    "Hake Lerneinheiten, Blätter und Folien im [Kalender|KALENDER] ab, dann zählen sie im Fortschritt."),
            t("ALLE_MENUE", null,
                    "Mit „Menü“ links oben erreichst du jede Seite; Profile wechselst du im [Profilmenü|PROFILMENUE]."),
            t("ALLE_LISTEN", null,
                    "Fahre mit der Maus über eine Gruppe der Leiste, dann öffnet sich ihre Liste, etwa [Module|MODULE]."),
            t("ALLE_STRG_K", null,
                    "Drücke Strg + K, dann findest du per Schnellsuche jede Seite und jedes Modul, etwa die [Module|MODULE]."),
            t("ALLE_STRG_N", null,
                    "Drücke Strg + N, dann trägst du schnell ein To-do, eine Ausgabe oder Lernzeit ein; alles im [Kalender|KALENDER]."),
            t("ALLE_RUECKGAENGIG", null,
                    "Mit Strg + Z machst du das Einfügen im Textfeld rückgängig; Import: [Optionen|OPTIONEN]."),
            t("ALLE_LOESCHEN", null,
                    "Klicke ✕ zum Löschen, die App fragt vorher nach; bei Serien im [Kalender|KALENDER] wählst du den Umfang."),
            t("ALLE_ZWEITES_PROFIL", null,
                    "Lege ein zweites Studium als eigenes Profil im [Profilmenü|PROFILMENUE] an, dann bleiben die Daten getrennt."),
            t("ALLE_WARNUNG", null,
                    "Suche das ⚠ in der ersten Spalte, es nennt den Grund; offene Warnungen siehst du in der [Klausurübersicht|KLAUSUREN]."));

    /** Runde 15: Tipps zu den Tastenkürzeln kommen öfter (so oft je Durchgang wie ihr Gewicht). */
    public static final int GEWICHT_KUERZEL = 3;

    /** Wie oft ein Tipp in einem Durchgang der Diashow vorkommt (Standard 1). */
    public static int gewicht(Tipp tipp) {
        return java.util.Set.of("ALLE_STRG_K", "ALLE_STRG_N").contains(tipp.id()) ? GEWICHT_KUERZEL : 1;
    }

    /** Der Tipp mit dieser ID; leer, wenn es sie nicht gibt (zum Beispiel für das Onboarding). */
    public static java.util.Optional<Tipp> nachId(String id) {
        return ALLE.stream().filter(t -> t.id().equals(id)).findFirst();
    }

    /** Der Text, wie die Leiste ihn zeigt: "Tipp: …" (Platzhalter für die Punkte ersetzt). */
    public static String anzeige(Tipp tipp) {
        return VORSATZ + Leistungseinheit.text(tipp.text());
    }

    /** Die Abschnitte, wie die Leiste sie zeigt: erst "Tipp: ", dann der Text (Platzhalter für die Punkte ersetzt). */
    public static List<Teil> anzeigeTeile(Tipp tipp) {
        List<Teil> teile = new ArrayList<>();
        teile.add(new Teil(VORSATZ, null, false));
        for (Teil teil : tipp.teile()) {
            teile.add(new Teil(Leistungseinheit.text(teil.text()), teil.ziel(), teil.profilmenue()));
        }
        return teile;
    }
}
