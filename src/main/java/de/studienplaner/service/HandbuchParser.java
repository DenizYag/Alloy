package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.HandbuchModul.Typ;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest die Seitentexte eines Modulhandbuchs (rein, ohne PDFBox und ohne Oberfläche). Der Rohtext von PDFBox hat KEINE festen
 * Spalten: Jede Angabe beginnt mit ihrer Bezeichnung am Zeilenanfang ("Sigle ZZ-X"), Folgezeilen haben keine Einrückung. Darum
 * werden Schlüsselwörter am Zeilenanfang gesucht, nicht Positionen. Ein Modul beginnt mit der Zeile "Modultyp" und reicht bis
 * zum nächsten "Modultyp" (auch über Seitengrenzen). Was nicht lesbar ist, bleibt leer.
 */
public final class HandbuchParser {

    // Die Bezeichnungen in der Reihenfolge, in der sie im Handbuch stehen; eine Bezeichnung zählt nur, wenn sie hinter der
    // vorigen kommt (so stört ein Satz, der zufällig mit "Dauer" beginnt, nicht).
    private static final List<Pattern> BEZEICHNUNGEN = List.of(
            // bleibt deutsch: Überschriften und Muster des deutschen Modulhandbuchs (Eingabeformat, kein Anzeigetext)
            bez("Modultyp"), bez("Titel"), bez("Sigle"), bez("Qualifikationsziele"), bez("Inhalte"),
            bez("Lehr- und Lernformen"), bez("Unterrichtssprache"), bez("Voraussetzungen für die Teilnahme"),
            bez("Verwendbarkeit des Moduls"), bez("Modulabschluss"), bez("Arbeitsaufwand in den einzelnen"),
            bez("Gesamtarbeitsaufwand des Moduls"), Pattern.compile("^Dauer\\s+(?:\\p{L}+|\\d+)\\s+Semester.*$"),
            bez("Häufigkeit des Angebots"), bez("Modulverantwortliche(r)"), bez("Hinweis"));
    private static final int MODULTYP = 0, TITEL = 1, SIGLE = 2, VORAUSSETZUNG = 7, ABSCHLUSS = 9, AUFWAND = 10, GESAMT = 11,
            DAUER = 12, HAEUFIGKEIT = 13;

    private static final Pattern TYP = Pattern.compile("^(Wahlpflicht|Pflicht)(?:\\W+empfohlenes Semester:\\s*(\\d+))?.*$");
    private static final Pattern PUNKTE = Pattern.compile("^(\\d+(?:,\\d+)?)\\s*[A-Z]{2}\\b.*$");
    private static final Pattern UEBUNG = Pattern.compile("(?:^|[A-Z]{2}\\s+)Übung\\w*\\s[^:]*?:\\s*(\\d+(?:,\\d+)?)\\s*[A-Z]{2}\\b");
    private static final Pattern PRAESENZ = Pattern.compile("Präsenzstudium:\\s*(\\d+(?:,\\d+)?)\\s*SWS(?:\\s*/\\s*ca\\.\\s*(\\d+)\\s*Stunden)?");
    private static final Pattern SELBSTSTUDIUM = Pattern.compile("Selbststudium[^:]*:\\s*(?:ca\\.\\s*)?(\\d+)\\s*Stunden");
    private static final Pattern DAUER_MINUTEN = Pattern.compile(
            "(?:Dauer|Klausurdauer)\\s+(?:beträgt\\s+)?(?:i\\.\\s?d\\.\\s?R\\.\\s+)?(?:ca\\.\\s+)?(\\d+)(?:\\s*[-–]\\s*(\\d+))?\\s*Minuten");
    private static final Pattern MINDEST_PUNKTE = Pattern.compile("(\\d+)\\s*[A-Z]{2}\\b");
    private static final Pattern STAND = Pattern.compile("Stand:\\s*(\\d{1,2}\\.\\d{1,2}\\.\\d{4})");
    private static final int SWS_STUNDEN = 14;
    // "2 Module der Lehreinheit BWL und ... 25": die Überschrift eines Kapitels (am Ende evtl. die Seitenzahl)
    private static final Pattern KAPITEL = Pattern.compile("^\\d+ Module der (.+?)( \\d+)?$");

    private record Zeile(int seite, String text, String kapitel) {
    }

    private final List<ImportWarnung> warnungen = new ArrayList<>();

    private HandbuchParser() {
    }

    private static Pattern bez(String text) {
        return Pattern.compile("^" + Pattern.quote(text) + "(?:\\s+(.*))?$");
    }

    /** Liest die Seitentexte; wirft {@link ImportFehler}, wenn nichts oder kein Modulhandbuch erkennbar ist. */
    public static HandbuchErgebnis lesen(List<String> seiten) {
        if (seiten == null || seiten.stream().allMatch(s -> s == null || s.isBlank())) {
            throw new ImportFehler(ImportText.HANDBUCH_LEER);
        }
        return new HandbuchParser().verarbeiten(seiten);
    }

    private HandbuchErgebnis verarbeiten(List<String> seiten) {
        List<Zeile> zeilen = new ArrayList<>();
        String kapitel = null;
        for (int i = 0; i < seiten.size(); i++) {
            for (String roh : (seiten.get(i) == null ? "" : seiten.get(i)).split("\\r\\n|\\r|\\n")) {
                String text = bereinigen(roh);
                Matcher ueberschrift = KAPITEL.matcher(text);
                if (ueberschrift.matches()) {
                    // Mit Seitenzahl am Ende ist es eine Zeile des Inhaltsverzeichnisses, ohne die Überschrift im Text.
                    if (ueberschrift.group(2) == null) {
                        kapitel = ueberschrift.group(1).strip();
                    }
                } else if (!text.isEmpty() && !text.matches("\\d{1,3}")) {
                    zeilen.add(new Zeile(i + 1, text, kapitel));
                }
            }
        }
        List<List<Zeile>> bloecke = bloecke(zeilen);
        List<Map<Integer, List<String>>> felder = new ArrayList<>();
        Set<String> sigle = new LinkedHashSet<>();
        List<Integer> seitenListe = new ArrayList<>();
        List<String> kapitelListe = new ArrayList<>();
        for (List<Zeile> block : bloecke) {
            Map<Integer, List<String>> f = felderLesen(block);
            felder.add(f);
            seitenListe.add(block.get(0).seite());
            kapitelListe.add(block.get(0).kapitel());
            String k = text(f, SIGLE);
            if (k != null) {
                sigle.add(k);
            }
        }
        if (sigle.isEmpty()) {
            throw new ImportFehler(ImportText.HANDBUCH_UNLESBAR);
        }
        List<HandbuchModul> module = new ArrayList<>();
        Set<String> gesehen = new LinkedHashSet<>();
        for (int i = 0; i < felder.size(); i++) {
            HandbuchModul modul = modul(felder.get(i), seitenListe.get(i), kapitelListe.get(i), sigle);
            if (modul == null) {
                continue;
            }
            if (!gesehen.add(Kuerzel.normalisiert(modul.kuerzel()))) {
                warnungen.add(ImportWarnung.nichtUebernommen(modul.seite(), ImportText.doppeltesModul(modul.kuerzel())));
            } else {
                module.add(modul);
            }
        }
        return titelseite(seiten.get(0), module);
    }

    private HandbuchErgebnis titelseite(String seite, List<HandbuchModul> module) {
        String studiengang = null;
        String[] zeilen = seite == null ? new String[0] : seite.split("\\r\\n|\\r|\\n");
        for (int i = 0; i < zeilen.length - 1; i++) {
            if (bereinigen(zeilen[i]).equals("Studiengang") && studiengang == null) {
                studiengang = bereinigen(zeilen[i + 1]);
            }
        }
        Matcher stand = STAND.matcher(seite == null ? "" : seite);
        boolean entwurf = seite != null && seite.contains("Entwurfsfassung");
        return new HandbuchErgebnis(studiengang == null || studiengang.isEmpty() ? null : studiengang,
                stand.find() ? stand.group(1) : null, entwurf, module, warnungen);
    }

    /** Entfernt das Wasserzeichen (klebt teils an Wörtern), geschützte Leerzeichen und doppelte Leerzeichen. */
    private static String bereinigen(String roh) {
        return roh.replace(' ', ' ').replace("Entwurfsfassung", " ").replaceAll("\\s+", " ").strip();
    }

    private static List<List<Zeile>> bloecke(List<Zeile> zeilen) {
        List<List<Zeile>> bloecke = new ArrayList<>();
        List<Zeile> aktuell = null;
        for (Zeile zeile : zeilen) {
            if (BEZEICHNUNGEN.get(MODULTYP).matcher(zeile.text()).matches()) {
                aktuell = new ArrayList<>();
                bloecke.add(aktuell);
            }
            if (aktuell != null) {
                aktuell.add(zeile);
            }
        }
        return bloecke;
    }

    /** Teilt einen Block nach den Bezeichnungen in Felder (Index der Bezeichnung auf die Zeilen). */
    private static Map<Integer, List<String>> felderLesen(List<Zeile> block) {
        Map<Integer, List<String>> felder = new TreeMap<>();
        int aktuell = -1;
        for (Zeile zeile : block) {
            int gefunden = -1;
            for (int i = aktuell + 1; i < BEZEICHNUNGEN.size() && gefunden < 0; i++) {
                Matcher m = BEZEICHNUNGEN.get(i).matcher(zeile.text());
                if (m.matches()) {
                    gefunden = i;
                    aktuell = i;
                    List<String> zeilenDesFelds = new ArrayList<>();
                    String rest = i == DAUER ? zeile.text() : m.group(1);
                    if (rest != null && !rest.isBlank()) {
                        zeilenDesFelds.add(rest.strip());
                    }
                    felder.put(i, zeilenDesFelds);
                }
            }
            if (gefunden < 0 && aktuell >= 0) {
                felder.get(aktuell).add(zeile.text());
            }
        }
        return felder;
    }

    private static String text(Map<Integer, List<String>> felder, int feld) {
        List<String> zeilen = felder.get(feld);
        if (zeilen == null || zeilen.isEmpty()) {
            return null;
        }
        return verbinden(zeilen);
    }

    /** Fügt Zeilen zusammen; ein Trennstrich am Zeilenende vor einem Kleinbuchstaben wird entfernt ("Daten-" + "banken"). */
    static String verbinden(List<String> zeilen) {
        StringBuilder text = new StringBuilder();
        for (String zeile : zeilen) {
            if (text.length() == 0) {
                text.append(zeile);
            } else if (text.toString().matches("(?s).*\\p{L}-$") && Character.isLowerCase(zeile.charAt(0))
                    && !zeile.matches("^(und|oder|bzw\\.|sowie)\\b.*")) {
                text.setLength(text.length() - 1);
                text.append(zeile);
            } else {
                text.append(' ').append(zeile);
            }
        }
        return text.toString().strip();
    }

    private HandbuchModul modul(Map<Integer, List<String>> f, int seite, String kapitel, Set<String> alleSigle) {
        String kuerzel = text(f, SIGLE);
        if (kuerzel == null) {
            warnungen.add(ImportWarnung.nichtUebernommen(seite, ImportText.kuerzelFehlt(seite)));
            return null;
        }
        Map<ModulFeld, Herkunft> herkunft = new EnumMap<>(ModulFeld.class);
        herkunft.put(ModulFeld.KUERZEL, Herkunft.PDF);
        boolean kurzform = !f.containsKey(ABSCHLUSS);

        // Typ und empfohlenes Semester
        Typ typ = null;
        Integer empfohlen = null;
        String typText = text(f, MODULTYP);
        Matcher t = typText == null ? null : TYP.matcher(typText);
        if (t != null && t.matches()) {
            typ = t.group(1).equals("Pflicht") ? Typ.PFLICHT : Typ.WAHLPFLICHT;
            empfohlen = t.group(2) == null ? null : Integer.valueOf(t.group(2));
        } else {
            warnungen.add(new ImportWarnung(seite, ImportText.feldUnlesbar(kuerzel, "Modultyp")));
        }

        // Gesamtaufwand
        BigDecimal cp = null;
        String gesamt = text(f, GESAMT);
        Matcher g = gesamt == null ? null : PUNKTE.matcher(gesamt);
        if (g != null && g.matches()) {
            cp = zahl(g.group(1));
        }

        // Arbeitsaufwand: Übungen, Präsenz, Selbststudium
        BigDecimal uebungsCp = null;
        Integer praesenz = null;
        Integer selbst = null;
        String aufwand = f.containsKey(AUFWAND) ? aufwandText(f.get(AUFWAND)) : null;
        if (aufwand != null) {
            Matcher u = UEBUNG.matcher(aufwand);
            uebungsCp = u.find() ? zahl(u.group(1)) : null;
            Matcher p = PRAESENZ.matcher(aufwand);
            if (p.find()) {
                praesenz = p.group(2) != null ? Integer.valueOf(p.group(2))
                        : (int) Math.round(zahl(p.group(1)).doubleValue() * SWS_STUNDEN);
            } else if (aufwand.contains("Kein Präsenzstudium")) {
                praesenz = 0;
            }
            Matcher s = SELBSTSTUDIUM.matcher(aufwand);
            selbst = s.find() ? Integer.valueOf(s.group(1)) : null;
        }

        // Modulabschluss
        List<String> abschluss = f.get(ABSCHLUSS);
        String studienleistung = null;
        String benotung = null;
        Pruefungsform form = null;
        Integer minuten = null;
        Boolean muendlich = null;
        if (abschluss != null) {
            // Die Abschnitte beginnen mit einer Zeile "Modulprüfung ..." und "Benotung:" (der Satz darüber kann das Wort auch enthalten).
            int pruefung = zeileMit(abschluss, "Modulprüfung", 0);
            int note = zeileMit(abschluss, "Benotung:", Math.max(pruefung, 0));
            studienleistung = studienleistung(verbinden(abschluss.subList(0, pruefung < 0 ? abschluss.size() : pruefung)));
            String pruefText = pruefung < 0 ? "" : verbinden(abschluss.subList(pruefung, note > pruefung ? note : abschluss.size()));
            if (note >= 0) {
                List<String> rest = new ArrayList<>(abschluss.subList(note, abschluss.size()));
                rest.set(0, rest.get(0).substring("Benotung:".length()).strip());
                rest.removeIf(String::isBlank);
                benotung = rest.isEmpty() ? null : verbinden(rest);
            }
            form = pruefungsform(pruefText);
            minuten = pruefungMinuten(pruefText);
            muendlich = pruefText.matches("(?s).*mündlich\\w*\\s+Prüfung\\s+(?:ist\\s+)?möglich.*") ? Boolean.TRUE : null;
        }

        // Voraussetzungen
        String voraus = text(f, VORAUSSETZUNG);
        String verbindlich = null;
        List<String> vKuerzel = List.of();
        boolean oder = false;
        Integer mindestCp = null;
        if (voraus != null && voraus.contains("Verbindlich:")) {
            int von = voraus.indexOf("Verbindlich:") + "Verbindlich:".length();
            int bis = voraus.indexOf("Empfohlen:", von);
            verbindlich = voraus.substring(von, bis < 0 ? voraus.length() : bis).strip();
            if (!verbindlich.equalsIgnoreCase("Keine") && !verbindlich.isEmpty()) {
                StringBuilder rest = new StringBuilder();
                vKuerzel = kuerzelIn(verbindlich, alleSigle, rest);
                Matcher m = MINDEST_PUNKTE.matcher(rest);
                mindestCp = m.find() ? Integer.valueOf(m.group(1)) : null;
                oder = verbindlich.contains(" oder ");
            }
            if (verbindlich.isEmpty()) {
                verbindlich = null;
            }
        } else {
            warnungen.add(new ImportWarnung(seite, ImportText.feldUnlesbar(kuerzel, "Voraussetzungen")));
        }

        // Semesterlage: aus der Häufigkeit; bei kurz beschriebenen Modulen ein Vorschlag aus dem empfohlenen Semester
        Semesterlage lage = Semesterlage.UNBEKANNT;
        Herkunft lageHerkunft = null;
        String haeufig = text(f, HAEUFIGKEIT);
        if (haeufig != null) {
            String h = haeufig.toLowerCase(Locale.ROOT);
            lage = h.contains("jedes semester") ? Semesterlage.BEIDE : h.contains("winter") ? Semesterlage.WINTER
                    : h.contains("sommer") ? Semesterlage.SOMMER : Semesterlage.UNBEKANNT;
            lageHerkunft = Herkunft.PDF;
        } else if (kurzform && empfohlen != null) {
            lage = empfohlen % 2 == 1 ? Semesterlage.WINTER : Semesterlage.SOMMER;
            lageHerkunft = Herkunft.VORSCHLAG;
        }

        if (lage != Semesterlage.UNBEKANNT && lageHerkunft != null) {
            herkunft.put(ModulFeld.SEMESTERLAGE, lageHerkunft);
        }
        herkunftSetzen(herkunft, ModulFeld.STUDIENLEISTUNG, studienleistung);
        herkunftSetzen(herkunft, ModulFeld.PRUEFUNGSFORM, form);
        herkunftSetzen(herkunft, ModulFeld.PRUEFUNGSDAUER, minuten);
        herkunftSetzen(herkunft, ModulFeld.MUENDLICH_MOEGLICH, muendlich);
        herkunftSetzen(herkunft, ModulFeld.BENOTUNG, benotung);
        herkunftSetzen(herkunft, ModulFeld.UEBUNGS_CP, uebungsCp);
        herkunftSetzen(herkunft, ModulFeld.PRAESENZ, praesenz);
        herkunftSetzen(herkunft, ModulFeld.SELBSTSTUDIUM, selbst);

        return new HandbuchModul(kuerzel, text(f, TITEL), typ, empfohlen, cp, uebungsCp, praesenz, selbst, verbindlich, vKuerzel,
                oder, mindestCp, form, minuten, muendlich, studienleistung, benotung, lage, kurzform, herkunft, seite, kapitel);
    }

    private static void herkunftSetzen(Map<ModulFeld, Herkunft> herkunft, ModulFeld feld, Object wert) {
        if (wert != null) {
            herkunft.put(feld, Herkunft.PDF);
        }
    }

    /** Der Arbeitsaufwand ohne die Bezeichnung "Modulteilen" am Zeilenanfang, in einer Zeile. */
    private static String aufwandText(List<String> zeilen) {
        List<String> bereinigt = new ArrayList<>();
        for (String zeile : zeilen) {
            bereinigt.add(zeile.startsWith("Modulteilen") ? zeile.substring("Modulteilen".length()).strip() : zeile);
        }
        return String.join(" ", bereinigt).replaceAll("\\s+", " ");
    }

    private static String studienleistung(String davor) {
        String s = davor.replaceFirst("^Voraussetzung und Studienleistungen:\\s*", "").strip();
        return s.isEmpty() || s.equalsIgnoreCase("Keine") ? null : s;
    }

    private static Pruefungsform pruefungsform(String text) {
        if (text.isEmpty()) {
            return null;
        }
        if (text.contains("Praktikumsabschluss")) {
            return Pruefungsform.PRAKTIKUMSABSCHLUSS;
        }
        if (text.contains("Abschlussbericht")) {
            return Pruefungsform.ABSCHLUSSBERICHT;
        }
        if (text.contains("Referat")) {
            return text.matches("(?s).*mündlich\\w*\\s+Prüfung\\s*\\(\\d+\\s*%\\).*") ? Pruefungsform.REFERAT_MUENDLICH
                    : Pruefungsform.REFERAT_AUSARBEITUNG;
        }
        if (text.contains("schriftliche Ausarbeitung") || text.contains("schriftlichen Ausarbeitung")) {
            return Pruefungsform.AUSARBEITUNG;
        }
        if (text.contains("Klausur")) {
            return Pruefungsform.KLAUSUR;
        }
        return null;
    }

    /** Die Prüfungsdauer in Minuten; bei einer Spanne ("80-100 Minuten") der obere Wert (Entscheidung v). */
    private static Integer pruefungMinuten(String text) {
        Matcher m = DAUER_MINUTEN.matcher(text);
        if (!m.find()) {
            return null;
        }
        return Integer.valueOf(m.group(2) != null ? m.group(2) : m.group(1));
    }

    /**
     * Erkennt Kürzel, die selbst im Handbuch stehen, längste zuerst (so wird "ZZ-SEE" nicht als "ZZ-SE" gelesen). Der Rest
     * des Textes ohne die erkannten Kürzel kommt in {@code rest} (dort steht z. B. "120 LP").
     */
    private static List<String> kuerzelIn(String text, Set<String> alleSigle, StringBuilder rest) {
        List<String> sortiert = new ArrayList<>(alleSigle);
        sortiert.sort(Comparator.comparingInt(String::length).reversed());
        char[] maske = text.toCharArray();
        TreeMap<Integer, String> treffer = new TreeMap<>();
        for (String sigle : sortiert) {
            int von = text.indexOf(sigle);
            while (von >= 0) {
                int bis = von + sigle.length();
                boolean frei = true;
                for (int i = von; i < bis; i++) {
                    frei &= maske[i] != '\u0000';
                }
                if (frei && randOk(text, von, bis)) {
                    treffer.put(von, sigle);
                    for (int i = von; i < bis; i++) {
                        maske[i] = '\u0000';
                    }
                }
                von = text.indexOf(sigle, von + 1);
            }
        }
        for (char c : maske) {
            rest.append(c == '\u0000' ? ' ' : c);
        }
        return new ArrayList<>(new LinkedHashSet<>(treffer.values()));
    }

    private static boolean randOk(String text, int von, int bis) {
        boolean davor = von == 0 || !Character.isLetterOrDigit(text.charAt(von - 1)) && text.charAt(von - 1) != '-';
        boolean danach = bis >= text.length() || !Character.isLetterOrDigit(text.charAt(bis)) && text.charAt(bis) != '-';
        return davor && danach;
    }

    private static BigDecimal zahl(String text) {
        return new BigDecimal(text.replace(',', '.'));
    }

    private static int zeileMit(List<String> zeilen, String anfang, int ab) {
        for (int i = ab; i < zeilen.size(); i++) {
            if (zeilen.get(i).startsWith(anfang)) {
                return i;
            }
        }
        return -1;
    }
}
