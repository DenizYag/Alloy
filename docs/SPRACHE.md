# Sprache (Deutsch / Englisch)

Die App spricht Deutsch (Standard) oder Englisch. Die Sprache wird einmal beim Start festgelegt und gilt bis zum Neustart.

## Muster
- Einzige Quelle: `service/Sprache` mit `englisch()`, `t(deutsch, englisch)`, `locale()`.
- Feste Texte bleiben `static final` in ihrer `*Text`-Klasse:
  `public static final String SPEICHERN = Sprache.t("Speichern", "Save");`
- Texte mit Zahlen sind Methoden: `wert + Sprache.t(" Tage", " days")` oder `Sprache.englisch() ? … : …`.
- Datums-, Monats- und Wochentagsnamen über `Sprache.locale()`, z. B.
  `DayOfWeek.MONDAY.getDisplayName(TextStyle.FULL, Sprache.locale())`.
- Vorbilder: `FensterText`, `OptionenText`.

## Woher die Sprache kommt
1. Systemeigenschaft `-Dsprache=de|en` (Tests, Screenshots) hat Vorrang.
2. Sonst die Wahl aus Einstellungen › Allgemein › „Sprache / Language“ (Java-Preferences, Knoten `alloy`, Schlüssel `sprache`).
3. Sonst Deutsch.

`Launcher.main` legt die Sprache als Erstes fest. Ohne Launcher (Tests) zählt nur die Systemeigenschaft,
damit Tests deutsch bleiben, auch wenn auf dem Rechner Englisch gewählt ist.
Keine `Option` in der DB: Die Sprache muss vor Spring und vor jeder Text-Klasse feststehen.

## Regeln für Übersetzer
- Kurz, Klartext, Antwort zuerst; gleiche Länge anstreben (feste Fenstergröße).
- Gleiche Platzhalter in beiden Sprachen (`%s`, `%d`, `{LP}`), gleiche Reihenfolge.
- Punkte (LP/CP/ECTS/Credits) nie als Wort, nur über `Leistungseinheit` (`UiRegelnTest`).
- Konstanten nie umbenennen oder verschieben; nur den Wert in `Sprache.t(…)` einpacken.
- Keine „…“ in festen Texten; Anführungszeichen englisch “ ”, deutsch „ “.
- Name „Alloy“ und der Untertitel bleiben in beiden Sprachen gleich.

## Begriffe (immer gleich übersetzen)
| Deutsch | English |
|---|---|
| Studium / Studiengang | Studies / Degree program |
| Profil | Profile |
| Modul / Modulbereich | Module / Module area |
| Note / Gesamtnote | Grade / Overall grade |
| Klausur / Prüfung | Exam |
| Versuch / Fehlversuch | Attempt / Failed attempt |
| Prognose | Forecast |
| Lernplan / Lerneinheit | Study plan / Study session |
| Karteikarte | Flashcard |
| Kalender / Termin / Frist | Calendar / Event / Deadline |
| Arbeit / Job / Einsatz | Work / Job / Shift |
| Stundenkonto | Hour balance |
| Werkstudent / Minijob | Working student / Minijob |
| Auszahlung / Brutto / Netto | Payout / Gross / Net |
| Bewerbung / Merkliste / Zusage / Absage | Application / Saved / Offer / Rejection |
| Lifestyle / Gewohnheit / Ziel / Reflexion | Lifestyle / Habit / Goal / Reflection |
| Finanzen / Buchung / Einnahme / Ausgabe | Finances / Entry / Income / Expense |
| Vertrag / Kündigungsfrist | Contract / Notice period |
| Wunschliste / Sparziel | Wishlist / Savings goal |
| Stammdaten | Personal details |
| Einstellungen / Optionen | Settings |
| Speichern / Abbrechen / Löschen / Bearbeiten | Save / Cancel / Delete / Edit |
| Nächster Schritt | Next step |

## Testen
- Englisch starten: `java -Dsprache=en …` bzw. in IntelliJ unter VM-Optionen `-Dsprache=en`.
- Maven-Test englisch: `& $mvn -q test "-Dsprache=en" "-Dtest=XTest"` (die deutschen Text-Tests schlagen dann erwartungsgemäß fehl).
- Standard-Tests laufen ohne `-Dsprache` und damit deutsch.
