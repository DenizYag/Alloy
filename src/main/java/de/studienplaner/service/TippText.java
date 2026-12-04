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
    public static final String VORSATZ = Sprache.t("Tipp: ", "Tip: ");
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

    /** Der deutsche Text steht in {@link #ALLE}; die englische Fassung gleicher ID (gleiche Link-Ziele) steht in {@link Englisch}. */
    private static Tipp t(String id, Navigationsziel seite, String markup) {
        String text = Sprache.englisch() ? Englisch.TEXTE.getOrDefault(id, markup) : markup;
        return Tipp.aus(id, text, seite);
    }

    /** Englische Tipps nach ID; Ziele und Kontext (zum Beispiel OPTIONEN:Anzeige, ein Reitername) bleiben unverändert. */
    private static final class Englisch {
        static final java.util.Map<String, String> TEXTE = java.util.Map.ofEntries(
                java.util.Map.entry("MENUE_HEUTE", "Double-click an entry in “Today” to open it in the [Calendar|KALENDER] and edit it right away."),
                java.util.Map.entry("MENUE_FORTSCHRITT", "Click “Catch up overdue” in the [Today|MENUE] card to get missed sessions back before the exam."),
                java.util.Map.entry("MENUE_WEISHEIT", "Read the quote of the day in the menu; it changes daily. Plan sessions in the [Study planner|LERNPLANER]."),
                java.util.Map.entry("MENUE_KACHEL", "Click a tile to jump to its page, for example the [Exam overview|KLAUSUREN]."),
                java.util.Map.entry("BEREICH_FARBE", "Give each area its own color to spot it at a glance in the [Exam planner|PLANER]."),
                java.util.Map.entry("BEREICH_WERTUNG", "Set an area's weighting so the [Forecast|PROGNOSE] calculates your overall grade correctly."),
                java.util.Map.entry("BEREICH_STAND", "Pick an area and read its status on the right to see which [modules|MODULE] are still missing."),
                java.util.Map.entry("MODUL_MATERIAL", "Click “Material plan” in the panel and the app adds all slides and sheets to the [Calendar|KALENDER]."),
                java.util.Map.entry("MODUL_AUSFALL", "Enter cancelled weeks in the material plan so the app skips holidays in the [Calendar|KALENDER]."),
                java.util.Map.entry("MODUL_VORAUSSETZUNG", "Enter prerequisites and the [Exam planner|PLANER] blocks scheduling a module too early."),
                java.util.Map.entry("MODUL_LERNZEIT", "Read a module's recommended study time and schedule it right away in the [Study planner|LERNPLANER]."),
                java.util.Map.entry("MODUL_VERSUCH", "Choose “Schedule attempt for this module” and the date appears in the [Exam overview|KLAUSUREN]."),
                java.util.Map.entry("MODUL_AUFWAND", "Enter your own study effort and the [Study planner|LERNPLANER] uses your value."),
                java.util.Map.entry("MODUL_KUERZEL", "Give each module its own abbreviation to find it faster in the [Exam planner|PLANER]."),
                java.util.Map.entry("KLAUSUR_LERNPLAN", "Tick the module in the [Study planner|LERNPLANER] and the Study plan column shows a check here."),
                java.util.Map.entry("KLAUSUR_BILANZ", "Watch the orange balance: it shows a backlog you catch up on in the [Study planner|LERNPLANER]."),
                java.util.Map.entry("KLAUSUR_DOPPELT", "Open “Duplicate attempts” and check the preview; afterwards each appears once in the [Calendar|KALENDER]."),
                java.util.Map.entry("KLAUSUR_BEARBEITEN", "Double-click date, time or place to change it; the event then shows in the [Calendar|KALENDER]."),
                java.util.Map.entry("SEMESTER_GRUPPEN", "Paste the small groups from Stine; once activated, the events appear in the [Calendar|KALENDER]."),
                java.util.Map.entry("SEMESTER_ANWESEND", "Tick Present only where you really go; the [Study planner|LERNPLANER] uses the free time."),
                java.util.Map.entry("SEMESTER_WAHLFREI", "Mark electives in the [Module areas|MODULBEREICHE] so the suggestion plans required ones first."),
                java.util.Map.entry("NOTIZ_TODO_HEUTE", "Give a to-do a due date and it shows under Today that day; events are in the [Calendar|KALENDER]."),
                java.util.Map.entry("NOTIZ_MODUL", "Assign a note to a module to find it more easily next to your [modules|MODULE]."),
                java.util.Map.entry("NOTIZ_SUCHE", "Search with several words; events on the topic are in the [Calendar|KALENDER]."),
                java.util.Map.entry("TIMER_SACHE", "Pick an open item from today and “Done” checks it off in the [Calendar|KALENDER]."),
                java.util.Map.entry("TIMER_FORTSCHRITT", "Save every study session and your progress in the [Study planner|LERNPLANER] grows."),
                java.util.Map.entry("TIMER_KALENDER", "Saved study time shows as a completed session in the [Calendar|KALENDER]; you may minimize the app meanwhile."),
                java.util.Map.entry("LIFESTYLE_KARTEN", "Click a card, such as [Sleep|SCHLAF], to land directly in the matching tab."),
                java.util.Map.entry("LIFESTYLE_BLICK", "Log your [weight|GEWICHT] regularly and “At a glance” gets more accurate."),
                java.util.Map.entry("LIFESTYLE_ZIEL", "Set a target weight under [Weight|GEWICHT] and the overview tells you when you will reach it."),
                java.util.Map.entry("GEWICHT_ZIEL", "Enter a target weight and the [overview|LIFESTYLE] shows when you will reach it."),
                java.util.Map.entry("GEWICHT_MITTEL", "Watch the 7-day average instead of a single day; log your meals under [Nutrition|ERNAEHRUNG]."),
                java.util.Map.entry("GEWICHT_TAEGLICH", "Weigh yourself in the morning after getting up; body fat and needs are under [Body|KOERPER]."),
                java.util.Map.entry("SCHLAF_REGEL", "Go to bed at about the same time; the [overview|LIFESTYLE] shows your weekly average."),
                java.util.Map.entry("SCHLAF_MITTERNACHT", "After midnight, just enter the time; the evening stays the previous day. To the [overview|LIFESTYLE]."),
                java.util.Map.entry("SCHLAF_QUALITAET", "Give stars for quality; the [overview|LIFESTYLE] shows the weekly average."),
                java.util.Map.entry("FITNESS_SATZ", "Log every set; [Body|KOERPER] calculates your needs from gym, runs and steps."),
                java.util.Map.entry("FITNESS_SPORT", "Add sports in the [Calendar|KALENDER] with type Sports so the study planner avoids them."),
                java.util.Map.entry("FITNESS_SCHRITTE", "Import your steps from Apple Health; they count toward your needs under [Body|KOERPER]."),
                java.util.Map.entry("KOERPER_MASSBAND", "Measure belly and neck and the app calculates body fat; weight comes from [Weight|GEWICHT]."),
                java.util.Map.entry("KOERPER_BEWEGUNG", "Leave activity empty and the app takes gym, runs and steps from [Sports|FITNESS]."),
                java.util.Map.entry("KOERPER_ALLTAG", "Choose everyday life without sports; your daily goal is then under [Nutrition|ERNAEHRUNG]."),
                java.util.Map.entry("ERNAEHRUNG_VORLAGE", "Pick an earlier entry under “What” and the app takes the calories; needs: [Body|KOERPER]."),
                java.util.Map.entry("ERNAEHRUNG_ZIEL", "Choose your goal; when you reach your target weight is shown in the [overview|LIFESTYLE]."),
                java.util.Map.entry("ERNAEHRUNG_EIWEISS", "When losing weight, log protein too; it helps keep muscle. Progress: [Weight|GEWICHT]."),
                java.util.Map.entry("FINANZ_MONATLICH", "Make rent and pay recur monthly; your work hours are under [Shifts|ARBEIT_EINSAETZE]."),
                java.util.Map.entry("FINANZ_KATEGORIE", "Rename a category and all its entries change; the [overview|LIFESTYLE] shows the balance."),
                java.util.Map.entry("FINANZ_KREDIT", "Try an extra amount in the Loans tab; see the month in the [overview|LIFESTYLE]."),
                java.util.Map.entry("KLAUSUR_IMPORT", "Import exam dates with the [exam date import|KLAUSUR_IMPORT] instead of typing them one by one."),
                java.util.Map.entry("KLAUSUR_NOTE", "Enter a grade and the [Forecast|PROGNOSE] instantly shows how your average changes."),
                java.util.Map.entry("PROGNOSE_WENN", "Try out grades in “What if”; enter real results in the [Exam overview|KLAUSUREN]."),
                java.util.Map.entry("PROGNOSE_ZIEL", "Set your target average in the Target grade tab to see what open [modules|MODULE] need."),
                java.util.Map.entry("PROGNOSE_WERTUNG", "Change the weighting in the Weightings tab, it applies at once; areas: [Module areas|MODULBEREICHE]."),
                java.util.Map.entry("PLANER_VERSCHIEBEN", "Move a module to another semester with ↔; check dates in the [Exam overview|KLAUSUREN]."),
                java.util.Map.entry("PLANER_GRAU", "Gray modules have a missing prerequisite; add it under [Modules|MODULE]."),
                java.util.Map.entry("PLANER_LEGENDE", "Tell areas apart by the legend color; change it under [Module areas|MODULBEREICHE]."),
                java.util.Map.entry("KALENDER_ABHAKEN", "Check off slides and sheets here and the material plan shows “x of n” under [Modules|MODULE]."),
                java.util.Map.entry("KALENDER_ANSTEHEND", "Read the “Upcoming” list to see near deadlines; set its length in [Settings|OPTIONEN:Anzeige]."),
                java.util.Map.entry("KALENDER_BEARBEITUNGSZEIT", "Include working time for a problem set; set the default in [Settings|OPTIONEN:Lern-Planer]."),
                java.util.Map.entry("KALENDER_SERIE", "Change just one event in a series, the rest stays; for work this also works in [Shifts|ARBEIT_EINSAETZE]."),
                java.util.Map.entry("LERN_HEUTE", "Click “Catch up overdue” in the Today tab so missed sessions come before the [exam|KLAUSUREN]."),
                java.util.Map.entry("LERN_VORSCHAU", "Check old and new in the preview; only your confirmation moves sessions in the [Calendar|KALENDER]."),
                java.util.Map.entry("LERN_ZIEHEN", "Drag a session to another time in the week plan; warnings follow [Settings|OPTIONEN:Lern-Planer]."),
                java.util.Map.entry("LERN_STUFE", "Pick Rookie, Boss or Nerd per module so study time fits you; details: [Modules|MODULE]."),
                java.util.Map.entry("LERN_FREI", "Enter vacation as study-free time and the app won't plan into it; work: [Shifts|ARBEIT_EINSAETZE]."),
                java.util.Map.entry("LERN_OPTIONEN", "Set daily limit and study window in [Settings|OPTIONEN:Lern-Planer] so no day overloads you."),
                java.util.Map.entry("LERN_ABHAKEN", "Check off each session in the [Calendar|KALENDER] so progress and balance are right."),
                java.util.Map.entry("EINSATZ_STATUS", "Change the status at a shift's icon so monthly figures and the [hour balance|ARBEIT_STUNDENKONTO] are right."),
                java.util.Map.entry("EINSATZ_BEARBEITEN", "Double-click title, date or time to edit a shift; set pay in [Job profiles|ARBEIT_JOBPROFILE]."),
                java.util.Map.entry("EINSATZ_MONAT", "Click a month heading to jump there and check the [hour balance|ARBEIT_STUNDENKONTO]."),
                java.util.Map.entry("JOB_VERGUETUNG", "Choose wage or salary in the job profile so [shifts|ARBEIT_EINSAETZE] are settled correctly."),
                java.util.Map.entry("JOB_STUNDEN", "Enter agreed hours and the [hour balance|ARBEIT_STUNDENKONTO] tracks your target."),
                java.util.Map.entry("JOB_ENDE", "Set “Employed until” when a job ends; the [shifts|ARBEIT_EINSAETZE] are kept."),
                java.util.Map.entry("KONTO_BUCHUNG", "Book vacation, sick days and holidays in the balance; log shifts under [Shifts|ARBEIT_EINSAETZE]."),
                java.util.Map.entry("KONTO_BALKEN", "Look at the monthly bars for trends; find the causes in the [shifts|ARBEIT_EINSAETZE]."),
                java.util.Map.entry("KONTO_MINUS", "Deficit hours don't reduce your salary; set the calculation in the [job profile|ARBEIT_JOBPROFILE]."),
                java.util.Map.entry("STUDIUM_UEB_KACHELN", "Click a tile to open its page; start with the [modules|MODULE]."),
                java.util.Map.entry("STUDIUM_UEB_KLAUSUR", "Open the [Exam overview|KLAUSUREN] to see dates and results in one place."),
                java.util.Map.entry("STUDIUM_UEB_PROGNOSE", "Check the [Forecast|PROGNOSE] for how far along you are and how long it will take."),
                java.util.Map.entry("PLANUNG_UEB_KACHELN", "Click a tile, such as the [Calendar|KALENDER], to open the page."),
                java.util.Map.entry("PLANUNG_UEB_LERNEN", "Plan your study time in the [Study planner|LERNPLANER] and it shows up in the calendar."),
                java.util.Map.entry("PLANUNG_UEB_NOTIZEN", "Write tasks in [Notes|NOTIZEN] so nothing gets lost."),
                java.util.Map.entry("ARBEIT_UEB_FRIST", "Click the “Next step” card to land in your [applications|BEWERBUNGEN]."),
                java.util.Map.entry("ARBEIT_UEB_JOB", "Create a [job profile|ARBEIT_JOBPROFILE] first and the app calculates pay and hours."),
                java.util.Map.entry("ARBEIT_UEB_KONTO", "Open the [hour balance|ARBEIT_STUNDENKONTO] to see surplus and deficit hours per month."),
                java.util.Map.entry("BEWERBUNG_FRIST", "Enter a job's deadline on the saved list and it shows in the [Calendar|KALENDER]."),
                java.util.Map.entry("BEWERBUNG_WEITER", "Click › on a card to advance the application; write notes about the job in [Notes|NOTIZEN]."),
                java.util.Map.entry("BEWERBUNG_GESPRAECH", "Enter the interview date with time and the [Calendar|KALENDER] schedules it."),
                java.util.Map.entry("ZIELE_GEWOHNHEIT", "Pick only days you can manage for a habit; plan it next to your events in the [Calendar|KALENDER]."),
                java.util.Map.entry("ZIELE_TEILSCHRITT", "Split a goal into steps or link it to a [module|MODULE]; then it shows progress."),
                java.util.Map.entry("ZIELE_REFLEXION", "Write two sentences of daily reflection in the evening and plan tomorrow in the [Study planner|LERNPLANER]."),
                java.util.Map.entry("JAHR_MODULE", "Your Year counts passed modules; enter grades under [Modules|MODULE] so nothing is missing."),
                java.util.Map.entry("JAHR_LERNZEIT", "Start the [Study timer|LERN_TIMER] while studying and the time counts in your Year."),
                java.util.Map.entry("JAHR_ZIELE", "Completed [goals|ZIELE] and habits also count toward your Year."),
                java.util.Map.entry("OPTION_EINHEIT", "Set the session length here and the [Study planner|LERNPLANER] uses your length."),
                java.util.Map.entry("OPTION_PUNKTE", "Choose what the points are called; your [profile|PROFIL_BEARBEITEN] and all pages adopt it."),
                java.util.Map.entry("OPTION_STANDARD", "“Reset to default” restores everything as at the start; the [Calendar|KALENDER] shows it at once."),
                java.util.Map.entry("OPTION_ZWISCHEN", "Keep draft saving on so you lose nothing when leaving the [modules|MODULE]."),
                java.util.Map.entry("OPTION_DATENORDNER", "Change the data folder and restart; the app copies the database first, your [profile|PROFIL_BEARBEITEN] stays."),
                java.util.Map.entry("OPTION_STINE", "Read in modules and status with the Stine import and check them under [Modules|MODULE]."),
                java.util.Map.entry("PROFIL_PUNKTE", "Enter total points and standard study time so progress and [Forecast|PROGNOSE] are right."),
                java.util.Map.entry("PROFIL_BEGINN", "Enter your study start so the semesters in the [Exam planner|PLANER] are right."),
                java.util.Map.entry("PROFIL_LAGE", "Confirm the shift in the position dialog so planned attempts fit in the [Exam overview|KLAUSUREN]."),
                java.util.Map.entry("PROFIL_FEHLT", "If something is missing, click the gray button, the bubble says what; more profiles in the [profile menu|PROFILMENUE]."),
                java.util.Map.entry("IMPORT_KOPIEREN", "Copy the whole My Exams page in Stine and the app finds all dates for the [Exam overview|KLAUSUREN]."),
                java.util.Map.entry("IMPORT_FEHLER", "Check cells outlined in red, the reason is at the ⚠; then the dates land in the [Calendar|KALENDER]."),
                java.util.Map.entry("IMPORT_SEMESTER", "Import again for another semester; set the current one in the [profile|PROFIL_BEARBEITEN]."),
                java.util.Map.entry("IMPORT_DOPPELT", "Orange dates already exist in another semester; clean them up in the [Exam overview|KLAUSUREN]."),
                java.util.Map.entry("ICS_DATEI", "Choose the .ics file from Stine or Moodle and the preview shows all events for the [Calendar|KALENDER]."),
                java.util.Map.entry("ICS_NEU_ALT", "Import the same file again later and nothing is duplicated in the [Calendar|KALENDER]."),
                java.util.Map.entry("ICS_LERNZEIT", "Tick Attendance required if you must go; otherwise the [Study planner|LERNPLANER] puts sessions into the event."),
                java.util.Map.entry("ALLE_NEULADEN", "Click the current page in the bar to reload it, for example the [Calendar|KALENDER]."),
                java.util.Map.entry("ALLE_BLASE", "Click a gray button and a bubble says what is missing; profiles: [profile menu|PROFILMENUE]."),
                java.util.Map.entry("ALLE_DATENORDNER", "Check data folder and last backup in [Settings|OPTIONEN] to know where your data lives."),
                java.util.Map.entry("ALLE_ZWISCHENSPEICHERN", "Turn on draft saving in [Settings|OPTIONEN] so the app never asks in vain."),
                java.util.Map.entry("ALLE_WIEDERHERSTELLEN", "If the app asks about the SQL export at start, choose Restore; folder: [Settings|OPTIONEN]."),
                java.util.Map.entry("ALLE_SICHERUNG", "If the start warns of missing data, take the latest backup in [Settings|OPTIONEN]."),
                java.util.Map.entry("ALLE_ZWEITER_START", "Start the app only once; a second start aborts to protect data; profiles: [profile menu|PROFILMENUE]."),
                java.util.Map.entry("ALLE_ABHAKEN", "Check off sessions, sheets and slides in the [Calendar|KALENDER] so they count toward progress."),
                java.util.Map.entry("ALLE_MENUE", "“Menu” at top left reaches every page; switch profiles in the [profile menu|PROFILMENUE]."),
                java.util.Map.entry("ALLE_LISTEN", "Hover over a group in the bar to open its list, such as [Modules|MODULE]."),
                java.util.Map.entry("ALLE_STRG_K", "Press Ctrl + K to find any page or module by quick search, such as [Modules|MODULE]."),
                java.util.Map.entry("ALLE_STRG_N", "Press Ctrl + N to quickly add a to-do, expense or study time; all in the [Calendar|KALENDER]."),
                java.util.Map.entry("ALLE_RUECKGAENGIG", "Ctrl + Z undoes a paste in a text field; import: [Settings|OPTIONEN]."),
                java.util.Map.entry("ALLE_LOESCHEN", "Click ✕ to delete, the app asks first; for series in the [Calendar|KALENDER] you pick the scope."),
                java.util.Map.entry("ALLE_ZWEITES_PROFIL", "Create a second degree as its own profile in the [profile menu|PROFILMENUE] to keep data separate."),
                java.util.Map.entry("ALLE_WARNUNG", "Look for the ⚠ in the first column, it names the reason; open warnings are in the [Exam overview|KLAUSUREN]."));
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
