# Projektübersicht Studienplaner

Stand: 3790 Tests (gezählt: `@Test` in `src/test`), alle grün. Die Liste aller Runden steht in `docs/REGELN-DETAIL.md`.
Diese Datei erklärt in einfachen Sätzen, wie das Programm aufgebaut ist. Sie ist zum Nachschlagen und zum Erklären im
Vorstellungsgespräch gedacht.

---

## 1. Was ist fertig?

| Block | Inhalt |
|-------|--------|
| 1–3   | Profil, Modulbereiche, Module, Versuche, Planer, Notenschnitt, Warnungen. |
| 4a    | Klausurtermine mit Prüfungsphase, Klausurübersicht in Semestergruppen. |
| 4b    | Kalender (Monat, Woche, Tag) mit festen Terminen, Aufgaben und Fristen als Puzzle-Teile, Serien und Ausnahmen. |
| 4b-4  | Klausuren erscheinen automatisch im Kalender. |
| 4c    | Notenspiegel, Prozentrang, Statistik zur Klausur. |
| Menü  | Dashboard mit 3 x 3 Kacheln, Info-Box „Heute“, Zitat des Tages. |
| Arbeit | Job-Profile (Lohn oder Gehalt), Einsätze mit Status, Monatsstatistik, offene Beträge aus Vormonaten. |
| Runden 11 und 12 | Online-Test, einheitliche Formulare, ein Dialog für Änderungen, Von-Bis-Abgleich, Gehalt nach Ist-Stunden. |
| Runde 13 | Überschrift „Weisheit des Tages“; Stundenkonto (Soll, Ist, Saldo, Kontostand, Korrekturen); Gehalt nach Soll-Stunden. |
| Runde 9 (21.11.2026) | Profil ohne Studium und Onboarding nach Bereichen; Stammdaten nach Bereichen ohne Scrollen; Seite „Studiengang“; „Profil bearbeiten“ mit Bild; Umbuchungen zwischen eigenen Konten (zählen nirgends); Brutto aus Job-Profilen, Netto-Schätzung, Werkstudent-Warnungen; Steuern mit Vorsorgeaufwand; Fixkosten-Fenster neu; Wishlist mit Preisverlauf; Widget als Stoppuhr. |
| Runde 10 (22.11.2026) | Dunkles Design mit Sternenhimmel (Tokens nur in studienplaner.css, Lesbarkeit per Test); Startanimation; Bereich Planung (Lern-Planer, Notizen, Lern-Timer), Lifestyle ohne Unterbereiche; Seite „Studiengang“ entfällt (Zahlen in Stammdaten › Studium); Profilseite zweispaltig mit Bild-Zuschnitt; Stammdaten mit BAföG, Wohnen, Ernährung, Schlafziel und Warnungen; Wishlist liest Name und Preis aus dem Link (täglich, „Aktualisieren“); Widget als Fitness-Stoppuhr; neues App-Symbol. |
| Runde 11 (26.11.2026) | App heißt sichtbar „Alloy“; Fehler beim Seitenaufbau als Meldung statt still; Texte mit Punkte-Bezeichnung als Methoden; Beispielprofil mit Trainingsdaten; CPU des Sternenhimmels gemessen. |
| Runde 12 (26.11.2026) | Programm als eigenes `Alloy\Alloy.exe` (jpackage, eigene Java-Laufzeit; Task-Manager zeigt „Alloy“); ✕ fragt nur „Wirklich beenden?“; − und ✕ in Cyan; Hauptknopf im Fokus lesbar; Stine-Import in ein leeres Profil ohne Ergänzen/Ersetzen („Neu hinzufügen“); IBAN-Teil kommt aus dem Kontoauszug; Gewicht mit Zeitraum (Woche bis 1 Jahr, `GewichtZeitraum`) und Mittel beim Hover; violette Nebula hinter den Sternen (`Sternenfeld.nebel`). |
| Runde 13 (Optimierung, 26.11.2026) | Prüfung aller Bereiche, Fixes nur mit vorher rotem Test. Geld: Jahresbrutto bei Gehalt nach Stunden, Beträge mit Punkt, Minijob nach Beschäftigungsmonaten, Steuer rollt monatliche Buchungen aus, anteiliges Gehalt im ersten/letzten Monat, kJ-Import. Studium: EINE Quelle für WiSe/SoSe (`SemesterDatum.lage`), Hinweis „Neues Semester“ (`StudiengangService.semesterHinweis`), LP je Modul einmal, Zielrechner ohne endgültig nicht bestandene, eine Versuchsnummer (`FehlversuchService.versuchNummer`), eine Rechnung für erreichte LP. Planung: Timer zählt nur bis zum letzten Sichern, Profil löschen ohne Rückfrage-Falle, Modul löschen räumt offene Lerneinheiten auf. Struktur: Klausur- und Semester-Planer in der Gruppe „Planung“ (`AppBereiche.GRUPPE_ABWEICHEND`), Menü-Box „Dieses Semester“ (`SemesterBox`, `DiesesSemester`), Filter „Nur dieses Semester“, Kachel Lern-Timer. Leistung: gesammelte Abfragen (`LeistungP5Test`), Hintergrund für Würfeln und Kontoauszug, Indizes auf `studiengang_id`, Sternenhimmel 15 fps. Neu: Nachtschichten (`ArbeitRechnung.minuten/tagesstuecke`), „Läuft bis“ für monatliche Buchungen, Lohneingang-Abgleich (`LohnAbgleich`), Budgets je Kategorie (`BudgetRechnung`, `BudgetFenster`). |
| Runde 13b/c und Phase 2 (27.11.2026) | 13b: Einsätze neueste zuerst, Lohn/Gehalt einem Job-Profil zuordnen (`FinanzEintrag.job_id`, Lernen über `finanz_merker` LOHN_JOB), Abgleich offener Posten (`LohnTeilsumme`, `LohnAbgleichDialog`; offen = `StatusRegeln.wartetAufGeld`). 13c: Menü kompakt (Kürzel, Termin-Badge, „Termin eintragen ›“ → Klausur-Planer mit Modul), lesbare Kategorie-Chips, EIN Baustein für Rückfragen (`DialogFrage`, `Formularbausteine.bestaetigen/loeschen`), Master-Detail per Einzelklick (`FormularAuswahl.einzelklickLaden`). Phase 2: Lern-Serie, Erfolge (Profilseite), Wochenrückblick, Nächster Schritt (`MotivationService`); Klausur-Bereitschaft, Pomodoro mit Tagesziel, Semester-Rückblick, Notenbedarf je Modul; Schnellsuche Strg+K (`Schnellsuche`, `SuchEbene`), Schnellerfassung Strg+N, Monatsabschluss, Tray-Erinnerungen (Option, Standard aus). |
| Runde 14 | Kompakte Vergütungsspalte; Auswahlmenü „Berechnung“ mit Sofort-Hinweis; Tab „Stundenkonto“ mit Buchungen (Urlaub, Krank, Feiertag, Sonstiges); einzelne Einsätze und Termine einer Serie auf ein anderes Datum verschieben; Zellbearbeitung für alle Einsätze; Standarddatum heute. |
| Runde 15 | Fehler beim Öffnen des Einsatz-Formulars behoben (Rückruf vor vollständigem Aufbau); Status Krank bei Gehalt-Einsätzen (Gutschrift im Stundenkonto); Statuswerte je Vergütung; Monatszeile „Gehalt …“ nur mit Status und Formular; Datum erst nach dem Job-Profil und innerhalb der Beschäftigung wählbar; Warnungen blockieren die Zellbearbeitung nie; kompakter Block JOB-PROFIL, Hinweiszeilen nie abgeschnitten; neue Sätze der Berechnungsarten. |
| Runde 16 | Zentrale Statusregeln (`StatusRegeln`); das Datum eines Einsatzes ist immer änderbar (der Status passt sich mit HINWEIS an, Eintrag und Status in einer Transaktion); Gehaltszeile mit Geplant/Erhalten, Datum = Erhalten am, Stunden = Ist; Erinnerungen bei offenen Vormonats-Einsätzen; Block „Aus früheren Monaten“ in der Statistik; Zeile „Art“ im Job-Profil; „Festes Monatsgehalt“ nur noch im Altbestand; Sackgassen behoben (Klausur-Datum, ✕ bei Gehalt); Smoke-Test erweitert. |
| Runde 17 | Status-Daten nie vor dem Einsatz (Klammern, Anheben beim Verschieben); Monatszeile für jedes Job-Profil (Lohn und Gehalt) mit automatisch abgeleitetem Status und Bedienung bei Gehalt (Erhalten, Fertig als Sammelaktion); Statistik nur für den gewählten Monat, kompakt ohne Bildlauf (Ø-Liste auf drei Zeilen gekürzt), „+“ bei Offen; „Auszahlungsart“; ⓘ nur in der Tipp-Zeile unter einer Tabelle. |
| Runde 18 | Zellbearbeitung endet bei jedem Klick außerhalb (auch ins Leere); Gehalt-Monatszeile: „Fertig“ und „Erhalten“ setzen alle Einsätze auf Fertig mit Sicherung, „Geplant“ macht rückgängig (`MonatFertigSicherung`); Stundenkonto mit Spalte „Geplant“, anteiligem Soll, Kopf- und Tooltip-Erklärungen und Hilfetext im leeren Zustand. |
| Runde 19 | Einsätze-Tabelle mit Gruppenköpfen je Monat, einem Block je Job-Profil (Monatszeile, Einsätze), Trennzeilen und gedämpften Farben aus der CSS-Datei (`ZeilenFolge`); zweiter Tipp zur Monatszeile; Stundenkonto neu: Klartext-Zusammenfassung, fünf Spalten (Vereinbart, Angerechnet, Differenz, Stand), Prognose in der Zeile, rechts nur Buchungen mit vorgewähltem laufendem Monat. |
| Runde 20 | Einheitliche Einsätze-Tabelle (drei Ebenen, Gruppenfarben Orange/Blau/Grau, keine Zebra-Streifen, ✕ und ✎ einheitlich per CSS-Klasse, Titel-Zusatz); Monatszeilen-Formular mit „Fertig am“ und „Erhalten am“ und Vergleichs-Tooltip; Stundenkonto mit Platzhalter-Auswahl, Statuskarte, Mini-Balkendiagramm. |
| Runde 21 | Monatszeilen-Titel ohne Jahr (Tooltip mit Jahr); Monatszeilen-Formular mit Status-Dropdown, Felder live nach dem gewählten Status, derselbe Servicepfad wie das Menü (`monatsStatusMitDatenSetzen`); Seitenbalken an den Einsätze-Zeilen entfernt; Stundenkonto-Karte ohne Doppelung (`StundenkontoText`), neue Tipp-Zeilen. |
| Runde 22 | Text des Gruppenkopfs gehört der ganzen Zeile (beginnt in der Spalte nach ⚠, nie abgeschnitten); Monatszeile heißt nur „Lohn“/„Gehalt“ (voller Name im Tooltip); Monatszeilen und Gruppenköpfe etwas dunkler, Hierarchie und Kontrast per Test. |
| Runde 23 | Klick auf eine Monatsüberschrift der Einsätze-Tabelle wechselt zu diesem Monat (`GruppenKopfKlick`, derselbe Weg wie die Pfeile), Hand-Zeiger und Tooltip; dritter Satz in der Tipp-Zeile. |
| Runde 24/25 | Prognose Lauf A: `Wertung` (Faktor) pro Bereich und Modul, `Notenrechnung` als einzige Stelle für Gesamtnote, Rundung, Stufen, Prädikat und Zielrechner, `PrognoseService`/`PrognoseText`. Runde 25: einheitliches Rechtspanel für Modulbereiche, Module und Profilauswahl (`RechtspanelSteuerung`, `PanelInhalte`, `PanelTexte`, `ModulUebersicht`): rechts die Statistik, „hinzufügen“ und ✎ ersetzen sie durch das schmale Formular. |
| Runde 26 | Prognose-Seite: Notenkarte (Note groß, Durchschnitt klein, Technik im Tooltip) und drei Reiter „Zielnote“, „Was wäre wenn“ (nur im Speicher) und „Wertungen“ (speichert sofort über `ModulService.wertungSetzen` und `ModulbereichService.wertungSetzen`). `PrognoseService` liefert Daten, Ziel, Was-wäre-wenn und die Gruppen der Wertungen, `PrognoseText` alle Sätze, `Notenrechnung` rechnet. |
| Runde 27 | Prognose-Korrekturen: Dropdowns in Tabellenzellen über `Formularbausteine.zellenAuswahl` (Ursache des abgeschnittenen Textes: fette 13-px-Schrift und 30-px-Zeile), ⓘ ohne Ausnahme, „So wird gerechnet ›“ als Popover, keine doppelten Aufforderungen, Farbe + Zeichen bei Zielnote und Was-wäre-wenn. Wertung ist beim Modulbereich Pflicht (`WertungReparatur` füllt Altdaten mit NORMAL), „nicht gesetzt“ entfällt. Meldungen als Overlay (`Statusband` + `MeldungsAblauf`), gleitet ein und aus, ersetzt die laufende. |
| Runde 28 | Ergebniskarte „Was wäre wenn“ neu: aus der Aussage (▲/●/▼), zwei Blöcken „Jetzt“ → „Mit deinen Annahmen“ und einer Detailzeile; jede Zahl genau einmal (`PrognoseText.wennAussage/wennDetail`). Das Rechen-Popover setzt den Block „Deine Wertungen“ (aus deinem Profil, Zahlen blau und fett, Gesamtgewicht) vom Allgemeinen ab. |
| Runde 29 | Prognose: vollständige Sätze („würde sich verbessern“), klare Größenfolge der Ergebniskarte (CSS `wenn-*`), Modulfilter „Anzeigen:“ in „Was wäre wenn“ (Offene Module / Aktuelles Semester aus dem Planer, Logik in `PrognoseService`), alle Notenstufen als Tabelle im Rechen-Popover (aus `Notenrechnung.stufenGrenzen`). |
| Runde 30 | Wertungs-Hilfe (Tipp-Zeile mit Tooltip, zentraler Text `WertungsHilfe`) in Modulbereich, Modul und Reiter „Wertungen“; Aktions-Symbole in allen Tabellen gleichfarbig (Graustufen-Glättung). |
| Runde 31 | Wertungs-Hinweise: sichtbare Tipp-Zeile mit Verweis auf Prüfungsordnung und Fachspezifische Bestimmungen statt Tooltip-Versteck (`WertungsHilfe`), neue Tooltips der Wertungen (`Wertung`), Zusatz im Rechen-Popover. |
| Runde 32 | Wertungs-Hilfe als Link mit Popover statt langer Tipp-Zeile; neuer gemeinsamer Baustein `HilfeLink` (auch für „So wird gerechnet ›“), `WertungsHilfeLink` für Formulare und Reiter „Wertungen“. |
| Lauf L4 | Aufwandsrechnung: `Aufwandsrechnung` (Gesamt, Lernaufwand, Präsenz-Schätzung CP × 28 ÷ 3, Übungen nur als Anzeige, Eigener Wert), `Lernstufe`, `AufwandText`; Block „Aufwand“ im Modul-Panel (`AufwandBlock`). |
| Lauf N9b | Aufwand: Lernzeit = LP × Stufe (Rookie 20, Boss 25, Nerd 30) OHNE Präsenzabzug; Vorlesungen und Übungen sind darin enthalten, egal wie sie bearbeitet werden; Präsenzschätzung, Übungsanteil und „entspricht Nerd“ entfallen; der Block zeigt nur die drei Tempos (oder „Dein Wert“) und den Link „Wie wird das gerechnet ›“. |
| Lauf N9 | Listen und Popups bleiben im Fenster (`ListenPosition`: 8 px Rand, Profil-Liste rechtsbündig); Profil-Knopf schlicht wie die Gruppen (Ursache des Doppelrands: `.button:focused`; Fokusrand nur bei Tastatur, Klasse `nav-fokus`); Voraussetzungen im Formular als eine Liste ohne „und/oder“ (Alt-Gruppen bleiben lesbar); Tooltip „Voraussetzung nicht erfüllt: A und B.“ an gesperrten Modulen (`VoraussetzungText.tooltip`). |
| Lauf L6 | Sperre im Planer: Ein Modul mit unerfüllten verbindlichen Voraussetzungen lässt sich nicht einplanen und nicht in ein Semester verschieben, in dem eine Zeile fehlt (`ModulService.pruefeEinplanen/pruefeVerschieben`, reine Prüfung `Voraussetzungen.fehlend` gegen den `Planerstand`: bestanden oder streng früher eingeplant, Schwelle mit früh eingeplanten LP); gesperrte Module stehen in der Auswahl ausgegraut mit Grund (`EinplanKandidat`, `gesperrt-eintrag`), bestehende Pläne werden nicht gelöscht, sondern mit „Voraussetzung fehlt: …“ markiert (`WarnFeld.MODUL`). |
| Lauf LP | Die Punkte heißen in der UI standardmäßig „LP“ und sind pro Profil einstellbar (LP, CP, ECTS, Credits): neue Option `EINHEIT_BEZEICHNUNG`, reine Klasse `Leistungseinheit` als einzige Stelle für das Wort (Platzhalter {LP} in Vorlagen), alle sichtbaren Texte der Services und Ansichten nutzen sie; Quelltext-Regel gegen ein festes „CP“ in Textliteralen. |
| Lauf N8 | Profil als Pille wie die Gruppen mit eigener Liste im selben Overlay (`LeistenListe`, `ProfilAktion`, `HoverIntent<T>`, `NavigationsTastatur.profilTaste`; kein MenuButton mehr, er schnitt die untere Texthälfte ab) und Pixeltest der Leistenknöpfe auf dem gezeichneten Bild (`NavigationsleistePixelTest`); Aufwand-Block schlank (nur Lernzeit je Tempo, „Dazu: Vorlesung und Übung“, Link „Wie wird das gerechnet ›“ direkt darunter, Zahlen des Moduls aus `AufwandText.rechnenSaetze`); Voraussetzungen im Formular als Zeilen (und) mit Alternativen (oder), lesbarer Ausdruck im Panel („A und (B oder C)“); neue Gestaltungsregel „Jeder Block beantwortet eine Frage“. |
| Lauf L5 | Verbindliche Voraussetzungen im Modul-Formular: Entity `Voraussetzungsgruppe` (Join-Tabelle `voraussetzung_ziel`) und `modul.voraussetzung_mindest_cp`; reine Regeln in `Voraussetzungen` (ODER innerhalb, UND zwischen den Gruppen, Selbstverweis und Doppelte abgelehnt, Kreise nur gemeldet), Texte in `VoraussetzungText`; Formularbaustein `VoraussetzungenFelder` (Chips, Dropdown, „Gruppe hinzufügen“, „Mindestens bestandene CP“); Anzeige im Modul-Panel; Rückfrage beim Löschen eines Ziels. Die Warnung im Planer folgt in L6. |
| Lauf N7 | Klausurübersicht: „Weiteren Versuch eintragen“ belegt immer das Modul vor (Semester aus dem Datum, `SemesterDatum.nummerZuDatum`) und ist bei bestandenem Modul oder erreichter Höchstzahl gesperrt (`VersuchVorschlag.sperrgrund`, `ModulService.weitererVersuchSperre`, GrundKnopf); Link „Versuch für dieses Modul einplanen ›“; Tabellen: gewählte Zeile hellblau mit dunkler Schrift, Hover auf bearbeitbaren Zellen grau (kein weißer Text auf hellem Grund); Plausibilität im Modul-Formular (`ModulPlausibilitaet`: unmöglich = nicht speichern, Fehler am Feld; ungewöhnlich = Hinweis vorher); Aufwand-Block in Klartext mit Raster aus drei Spalten und Link „So wird gerechnet ›“; Navigationsleiste 40 px mit vollständig sichtbaren Knöpfen. |
| Lauf N6 | Klausurübersicht: „Versuch eintragen“ fest unten im rechten Feld, „Weiteren Versuch eintragen“ mit Vorbelegung (`VersuchVorschlag`); Navigationsmarke als blauer Balken; Tab im Kreis durch die Leiste, Esc in Stufen (`NavigationsTastatur.tab/esc`). |
| Lauf N5 | Weiche Gestaltung: Design-Tokens im `.root` von `studienplaner.css` (Farben, Radien 6/8/10/12/16/18), Karten 12 px, Reiter als Pillen (`reiter-knopf`), weiche Knöpfe (Hauptaktion `hauptknopf`), Eingabefelder und Dropdowns mit runden Ecken, Tooltips und Popover 8 px. |
| Lauf N10 | Menü-Listen der Leiste: Breite = breitester Eintrag (`Navigationsleiste.positionieren`, keine Bindung der Zeilenbreite), Profilmenü rechtsbündig am Knopf, Gruppen linksbündig, Klemmung in `ListenPosition`; `NavigationsListenLesbarTest` prüft den angezeigten Text. |
| Lauf N11 | Wechsel zwischen den Menü-Listen sofort: `HoverIntent.imBereich` (Lücken zählen zur Leiste), Liste mit `pickOnBounds` false und direkt unter der Leiste (Schatten fing die Maus über den Nachbarknöpfen ab, `NavigationsWechselTest`); alle Tooltips über `TooltipFabrik` (500 ms). Tests: 1382. |
| Lauf L7 | Bereichsfarbe: `service/BereichsFarbe` (acht Farben, Schlüssel in `modulbereich.farbe`, wirksame Farbe nach Position, nächste freie beim Anlegen), Töne nur in `studienplaner.css` (`bereich-chip-*`), `ui/BereichsChip` (Modulliste, Modulbereiche, Modul-Panel) und `ui/BereichsFarbWahl` (Farbfelder im Bereichsformular). Tests: 1394. |
| Lauf Palette | `BereichsFarbe` hat zehn Farben (Blau, Lila, Grün, Orange, Rot, Gelb, Türkis, Rosa, Grau, Sand) in Zuweisungsreihenfolge; alte Schlüssel werden zugeordnet; Farbfelder umbrechen in `FlowPane`. Tests: 1398. |
| Lauf B1 | Stine-Import: `service/LeistungskontoParser` (Zeilenautomat) mit `LeistungskontoErgebnis`, `ImportWarnung`, `ImportFehler`, `ImportText`. Tests: 1408. |
| Lauf B2 | Stine-Import: `service/HandbuchTextQuelle` (PDFBox 3, einzige Stelle), `HandbuchParser` mit `HandbuchModul` und `HandbuchErgebnis`; `StineProbeTest` (nur lokal mit `-Dstine.probe=true`). Tests: 1426. |
| Lauf B3 | Stine-Import: `service/ImportAbgleich` (Konto gegen Handbuch über das normalisierte Kürzel, Arten, Warnungen), `BereichsSchluesselwort`. Echte Beispiele in älteren Tests durch erfundene ersetzt. Tests: 1434. |
| Lauf B4a | Stine-Import: `ImportVorschau` (Vorschau-Modell), `ImportAuswahl`, `ImportPaket`, `BereichsFarbVorschlag`, `WertungsVorschlag`. Tests: 1452. |
| Lauf B5 | Stine-Import: `service/ImportService` (neues Profil, eine Transaktion), `ImportErgebnis`; Rollback-Test ohne Test-Transaktion; lokaler Probelauf `StineProbeImportTest`. Tests: 1464. |
| Lauf B4b | Stine-Import: `ui/ImportVorschauAnsicht` (Vorschau mit Auswahl, Farbe, Wertung, Hinweisen; ändert nur `ImportAuswahl`), `ImportWarnung.Stufe`, Farbvorschlag „Wirtschaftswissenschaft“ Grün. Tests: 1475. |
| Lauf B6 | Stine-Import: `ui/ImportAblauf` (Schritte Konto, Handbuch, Vorschau, Import), `HintergrundArbeit`, Einstieg über den Knopf in `OptionenAnsicht`, Verdrahtung in `StudienplanerFx`. Teil B ist fertig. Tests: 1489. |
| Lauf B7 (1) | `LeistungskontoParser` liest die ganze Seite (Zellen, Tabellenkopf, Vor- und Nachspann ignoriert). Tests: 1500. |
| Lauf B7 (2) | Stine-Import: Handbuch als Grundlage, Konto als Stand (`ImportVorschau` mit Kapitel-Zuordnung, „Nicht zugeordnet“, „Fehlt“-Angaben, `ImportAuswahl.modulBereichSetzen`), Hinweise in einfachen Worten. Tests: 1508. |
| Lauf H1 | Hover-Erklärungen mit ?-Symbol (`Formularbausteine.erklaert`), Texte über die Leistungseinheit. Tests: 1751. |
| Lauf C2c | Lernplaner Schritt 1 „Module“ (`LernplanSemester`, `LernplanStatus`, Semester-Dropdown, klare Status, Probleme mit Knöpfen). Tests: 1760. |
| Lauf C2d | Lernplaner Schritt 2 „Wochenplan“ (`LernplanWochenplanAnsicht`, `LernplanWochenplan`, Uhrzeiten über `LernplanAnalyse.slot`). Tests: 1770. |
| Lauf C4 | Entwürfe: `Entwurf`, `EntwurfService`, `EntwurfAblauf`, `EntwurfJson`, `ImportEntwurfDaten`, `ui/EntwurfSteuerung`, `ui/EntwurfDialoge`; Zwischenspeichern und Weitermachen für Import und Lernplan. |
| Lauf C3e | Plan-Statistik als Blöcke (`lern-modulblock`), Ziel nur in der Tabelle plus „Ziel für alle Module“, Texte mit Einheitsdauer des Profils (`Einheitsdauer`), Optionen als Reiter (`ReiterLeiste`), Links mit Kontext (`NavigationsSteuerung.geheZu(ziel, kontext)`, `VerweisText`), Planer mit Semester. |
| Lauf C3d | feste Pausen und Abstände (Option `LERN_MAX_MODULE`, `LERN_EINHEITEN_MODUL_TAG`) und Wegzeit bei der Arbeit (`Wegzeit`, `job.weg_minuten`) im Verteiler (`LernplanAnalyse.slot`). |
| Lauf C3c | Lernzeit in Lerneinheiten (`Lernstufe`, `Aufwandsrechnung.lernminuten`), Empfehlung nur bei echter Verbesserung (Eigenschaftstest `LernplanMonotonTest`), ein Modul pro Plan, Fortschritt aus dem Kalender mit Bonus (`LernFortschritt`), `TabellenHinweis`. |
| Lauf C3b | Lernplaner-Korrekturen: Lernfreie Zeit als Liste (`LernfreieZeit`, `LernplanLernfrei`), Panel für das gewählte Modul mit einer Empfehlung, Prüfungsversuch-Fenster (`VersuchDialog`), Links in Texten (`VerweisText`), Tabelle „Dein Plan“ (`LernplanUebersicht`). |
| Lauf C3 | Lernplan speichern (`Lernplan`, `LernplanModul`, `LernplanService.speichern/aktivSetzen/loeschen`, Schritt 3, Bearbeiten, Fortschritt). Tests: 1783. |
| Lauf C2b | Lernplaner-Seite (`LernplanAnsicht`, `LernplanPlan`), Ablauf Schritt Analyse (`LernplanAssistent`, `SchrittAnzeige` aus dem Import extrahiert, `LernplanEntwurf`, `LernplanService`), Navigation und Tipps. Tests: 1750. |
| Lauf O2 | Optionen kompakt (Titel plus Auswahl, Erklärung im Tooltip), Weisheit des Tages bei Profilen ohne Nutzername, keine verschachtelten Scrollleisten. Tests: 1738. |
| Lauf C2a-K | Lernplan-Regeln: Danger-Zone erst unter 85 Prozent der Rookie-Zeit, Stundengrenze (5 h) pro Modul und Tag in der Intensivphase. Tests: 1735. |
| Lauf O1 | Optionen-Seite: `SeitenRahmen` (jede Unterseite scrollt in sich), lesbare Wochentage, kürzere Texte. Tests: 1732. |
| Lauf C2a | Lernplaner-Analyse (`LernplanAnalyse`, `Einheitenspanne`, `Abstandsregel`, `Lernstufenbewertung`, `Rueckstand`, `LernOptionen`, `LernOptionenRegeln`) und Lernplaner-Optionen. Tests: 1728. |
| Lauf M2 | Modulbereiche: aussagekräftige Statistik (`DeinStudiumDaten`, `BereichFortschritt`, Fortschrittsbalken), „Nötig“ statt „Mindest“, Hinweis bei gekappten nötigen LP im Import, „?“ nur noch bei drei Zeilen. Tests: 1704. |
| Lauf M1 | Modulbereiche: gespeicherte Reihenfolge (`modulbereich.position`, `BereichsReihenfolge`, `BereichsPosition`, `BereichsPositionReparatur`), Import setzt sie nach dem Konto, Dropdown „Steht an Stelle“. Tests: 1686. |
| Lauf C1 | Lernplaner C1: `KalenderArt.LERNEINHEIT` (Einzeltermin mit Modul, Standardname, Abhaken wie Übungsblatt), Heute-Box mit zwei Überschriften (`TagesZeilen.gruppen`), `LernplanText`. Tests: 1674. |
| Lauf B12 | Module: Standardreihenfolge nach Bereich (`ModulReihenfolge`), offene LP aus einer Rechnung (`OffeneLp`), Kurzwerte und ?-Erklärungen in „Weitere Angaben“ (`BenotungAnzeige`, `ModulInfoText`, `HilfeSymbol`). Tests: 1661. |
| Lauf B11 | Import-Fuß links (Zurück, Weiter, Abbrechen), Titel-Abweichung beim Ergänzen als Hinweis (`ImportErgaenzen.ModulPlan.titelAbweicht`). Tests: 1640. |
| Lauf B10 (3) | Import-Ziel: `service/ImportZiel`, `ImportErgaenzen` (Plan zum Ergänzen), `ErsetzenFolgen`, `ModulBestand`, `ImportService.importieren(paket, ziel)` mit Ersetzen/Ergänzen in einer Transaktion, Schritt „Ziel“ mit zwei Karten, Status in der Vorschau, drei Rückfragen. Tests: 1637. |
| Lauf B10 (2) | Import: `service/ImportSitzung` (Zwischenspeicher, Erreichbarkeit, `ImportAuswahl.uebertragen`), klickbare Schritte, `ui/ImportFuss` (Zurück/Weiter/Abbrechen), Reihenfolge Modulhandbuch, Konto, Ziel, Vorschau. Tests: 1605. |
| Lauf B10 (1) | Statuskarte höchstens 460 px breit, Tipp-Anzeige ohne Tooltip. Tests: 1590. |
| Lauf B9 (2) | Tipps als Diashow: `TippText` mit 80 Tipps und Link-Wörtern (`[Wort|ZIEL]`), `TippAuswahl` mischt ohne Wiederholung, Seitenvorrang, Pause, `TippAnzeige` als `TextFlow`, Profilmenü-Link. Tests: 1589. |
| Lauf B9 (1) | Konto-Schritt hängt nicht mehr: Zeitgeber in `StatusKarte` vor dem frühen Ausstieg, Wachhund 10 s in `EinleseZustand` mit „Erneut versuchen“, `HintergrundArbeit` fängt Throwable. Tests: 1577. |
| Lauf B8 (4) | Tipps in der Leiste: `service/TippText`, `service/TippAuswahl`, `ui/TippAnzeige`, Option „Tipps anzeigen“. Tests: 1568. |
| Lauf B8 (3) | Stine-Import: Schritt „Profil“ (`ProfilFormular` im Import-Modus, `ProfilEingabe`, `ImportService.importieren(paket, profil)`, kein Platzhaltername mehr), Einstieg „Stine-Daten importieren“ und „Manuelles Profil anlegen“ in Meine Profile. Tests: 1548. |
| Lauf B8 (2) | Stine-Import: sichtbares Feedback beim Einlesen (`service/EinleseZustand`, `ui/StatusKarte`, Lesen sofort nach Dateiwahl, Konto mit Entprellung, „Überspringen“), ⓘ am Ende der Optionen-Beschreibung. Tests: 1539. |
| Lauf B8 (1) | Stine-Import: Regelsemester wird mitgeschrieben (`ImportPaket.Modul.regelsemester`), Bereichszeile „X LP nötig“, Einheit im Ablauf fest auf Standard, Wertungs-Dropdown mit Kurztext im Knopf, neuer Wortlaut der Konto-Anleitung. Tests: 1531. |
| Lauf B7 (3) | Stine-Import: Reihenfolge Handbuch → Leistungskonto, Optionen-Zeile, Zurücksetzen mit Undo, `StineHilfe` (Hilfe mit optionalem GIF), Bereichs-Dropdown und „Fehlt“-Zeile in der Vorschau. Tests: 1514. |
| Lauf N12 | Menü-Listen: Ein Klick pinnt die Liste (`HoverIntent.klick/gepinnt`), `NavigationsKlickTest`. Tests: 1527. |
| Lauf L8 | Bereichsfarbe im Planer: Chips in allen Planer-Tabellen und in `PlanerStatistik`, `ui/BereichsLegende` unter der Planer-Mitte (nur Bereiche des Profils). Teil A ist damit fertig. Tests: 1394. |
| Lauf N3 | Schnellnavigation: Hover (`HoverIntent`: 120/250 ms), kurze Animation, Tastatur (`NavigationsTastatur`), weiche Optik der Leiste und Liste (Pillen, Radius 12, Tokens `-token-*`). |
| Lauf N4b | Panel-Knöpfe „… hinzufügen“ fest unten (`PanelFuss`, eingebaut in `TrackerRechts.zeige`); die Profilauswahl öffnet wieder per Doppelklick (kein Link „Profil öffnen ›“). |
| Lauf N1+N2 | Schnellnavigation: Leiste mit Gruppen Studium, Planung, Arbeit und Liste als Overlay (`Navigationsleiste`), EIN Wechselweg `NavigationsSteuerung.geheZu` über den Schutz, reine Logik `Navigationsziel`, `NavigationsGruppe`, `NavigationsModell`, `NavigationText`. |
| Lauf N4 | Doppelklick auf Modul und Profil bearbeitet im Rechtspanel; Links „Versuch für dieses Modul einplanen ›“ und „Profil öffnen ›“ (`HilfeLink.aktion`, Texte in `PanelTexte`). |
| Lauf L3b (Teil A) | Modul: Prüfungsdauer als ein Wert in Minuten (alte Spalte „bis“ bleibt ungenutzt). |
| Lauf L3 (Teil A) | Modul: weitere Angaben (Kürzel eindeutig pro Profil, Semesterlage als Dropdown mit „Unbekannt“, Prüfungsform, -dauer, Präsenz in SWS, Übungs-CP u. a.), Herkunft je Feld (`modul_herkunft`), Record `ModulEingabe`, `ModulService.detail`, Formularbereich „Weitere Angaben“, Marke `HerkunftMarke`. |
| Lauf L2c (Teil A) | Serien-Ausnahmen: Formular-Schlüssel Eintrag + Vorkommen (`BearbeitenZustand`), „Verfügbar ab“ und „Abgabe bis“ je Termin mit eigenem Datum (`einsatz_abweichung.frist_datum`, `neues_datum`, `AufgabenTerminRegeln`, `KalenderService.aufgabeTerminSetzen/fristDatum`), Dropdown-Texte der Bearbeitungszeit. |
| Lauf L2b (Teil A) | Kalender: Standarddatum vom gewählten Tag (`StandardDatum`, `KalenderFormular.tagWaehlen`), Bearbeitungszeit je Termin als Ausnahme (`einsatz_abweichung.dauer_minuten`, `KalenderService.dauerAusnahmeSetzen/wirksameDauer`), Hilfetext als Tooltip, einheitliche Sperr-Regel für Serien-Ausnahmen. |
| Lauf L2 (Teil A) | Übungsblatt: geplante Bearbeitungszeit (Dropdown im Kalender-Formular, Spalte `dauer_minuten`, reine Klasse `Bearbeitungszeit`, vorbelegt mit der Einheitsdauer, Altbestand „Nicht festgelegt“, gilt für die Serie). |
| Lauf L1 (Teil A) | Einstellungen pro Profil: Menüpunkt im Dropdown des Profilnamens, Seite `OptionenAnsicht` (sofort gespeichert, „Auf Standard zurücksetzen“ mit Rückfrage), Entity `Einstellung` mit `EinstellungService` und der Liste `Option`; Optionen: Einheitsdauer und die beiden Werte der Liste „Anstehend“ im Kalender. |
| Block B | Datenschutz (`DatenZaehler`, `DatenSperre`, `DatenWiederherstellung`), Doppelte Versuche (`DoppelteVersuche`), Weisheiten (`WeisheitText`), Spalte „Bilanz“ (`Lernbilanz`), Materialplan (`Materialplan`, `Materialtermine`, `MaterialplanService`), Verteilerregeln (`Verteilerregeln`), Heute und Nachholen (`NachholenService`, `LernplanSeite`, `LernfortschrittBox`), Ziehen im Wochenplan, Tipps mit IDs (`TippText`). Details: `docs/REGELN-DETAIL.md` (Block B). Tests: 2535. |
| Fix-Runde 3 | Fehler im Materialplan-Fenster als Rand und Blase (`MaterialplanDialog`, `Materialtermine.fehlerStelle`), grauer Link bei bestandenem Modul (`HilfeLink.gesperrt`), berechnetes Modul-Kürzel (`ModulKuerzel`, geliefert von `ModulService.anzeigeNamen`), feste Spaltenbreiten der Tabelle Module (`ModulAnsicht.spaltenAnInhaltLegen`, `Formularbausteine.zellenBreite`, `BereichsChip.breite`). Details: `docs/REGELN-DETAIL.md` (Fix-Runde 3). |
| Abschluss Block B | Materialplan-Sperre (`MaterialplanSperre`, `MaterialplanLink`, Sprechblase mit Link), Spalte „Material“ im Lern-Planer, Kalenderfarben als CSS-Tokens (`KalenderFarben`), Fehler als Blasen, Verschiebungen im Entwurf, Material im Fortschritt (`MaterialZaehlung`) und im Verteiler (`MaterialPlatzierung`, Option „Lernmaterial als Einheiten verwenden“, `LernplanService.analyseDetail`). Details: `docs/REGELN-DETAIL.md` (Abschluss Block B). |
| Nachbesserung 4 | Planer-Einstieg mit Versuch (`PlanerEinstieg.versuchId`, `PlanerEinstiegWahl`), harte Sperre für Material-Einheiten im Wochenplan (`MaterialPlatzierung.fensterSperre`), Nachholen überfälliger Blätter (`NachholenService`), „Neu mischen“ mit bis zu 20 Startwerten, `SemesterListeText`, kurze Namen als Kürzel, Beispielprofil (`BeispielProfil`, Abschnitt in den Optionen). Details: `docs/REGELN-DETAIL.md` (Nachbesserung 4). |
| Nachbesserung 5 | Material-Fenster mit Uhrzeit (`MaterialPlatzierung.Stueck.faelligZeit`), Abschnitt „Material“ im Wochenplan, Nachholen ab (`NachholenService.Ab`, Tageslimit-Schalter, `Verteilerregeln.grundKeinPlatz`), einheitliche Bezeichnung „Jedes Semester“ (`Semesterlage`), leere Tabellenzellen, kompakte Material-Spalte (`SchalterZelle.klein`). Details: `docs/REGELN-DETAIL.md` (Nachbesserung 5). |
| Wiederkehr | Eine Regel, ein Ort: Materialplan speichert über `MaterialPlatzierung.platziere` (gleicher Platz wie Schritt 2, Grund bei fehlendem Platz), Fenster-Sperre `MaterialPlatzierung.fensterSperre` auch im Kalender und beim Nachholen (`KalenderService.materialSperre`), eine Überfällig-Liste `NachholenService.ueberfaellige` für Karte, Box und Fenster, kurze Nachholen-Texte. Test: `WiederkehrTest`. Details: `docs/REGELN-DETAIL.md` (Wiederkehr). |
| Block E | Bereiche pro Profil (Studium, Lernen, Arbeit; Kalender immer an): Register `AppBereiche` mit `AppBereich` (Seiten, Menügruppe, Kacheln, Tipps, Abhängigkeiten), Abschnitt „Bereiche“ auf der Seite „Anzeige“ der Einstellungen (`BereicheAbschnitt`), Kacheln ohne Lücke (`KachelRaster`), Leiste, Tipps und Links nur für eingeschaltete Bereiche. Details: `docs/REGELN-DETAIL.md` (Block E). |
| Block F | Semester-Planer: Pläne als Entwürfe je Semester, drei Schritte (Einstellungen mit Prio-Reglern, Module mit Anwesend und Kleingruppen aus Stine, Wochenplan mit Würfeln, Schlössern, Gruppenstatus), Aktivieren trägt Serien und Prüfungsversuche ein, ICS-Import erkennt sie. Details: `docs/REGELN-DETAIL.md` (Block F). |
| Block G | Produktivität: To-dos und Notizen, Lern-Timer (ein Zustand für App und Widget, Absturzschutz), Tray, Widget im Barren-Stil. Details: `docs/REGELN-DETAIL.md` (Block G). |
| Block H | Leben: Gewicht, Schlaf, Fitness-Import (CSV/JSON), Kalorien und BMI, Finanzen; Kalender-Art Sport. Details: `docs/REGELN-DETAIL.md` (Block H). |

Alle Seiten sind gebaut (keine Kachel ist mehr gesperrt).

### Lifestyle, Karriere, Ziele (Runde 15)

Neue Bereiche mit Karriere (Bewerbungen, Ziel-Erinnerung), Ziele und Gewohnheiten (Habits mit Heatmap), Karteikarten (Anki-Import), Lernzeit, Notizen je Modul, Verträge, Sparziele, Erste Schritte und Jahresrückblick („Dein Jahr“). Dazu Akzentfarbe je Profil, Glas-Panels und die Arbeit-Übersicht mit Kennzahlen (`BereichKennzahlen`, `ArbeitUebersichtText`). Texte stehen in `KarriereText`, `VertragText`, `MotivationText`.

### Runde 16

| Thema | Klassen |
|-------|---------|
| Verträge | `VertragErkennung` schlägt Verträge aus bestehenden Buchungen vor. |
| Fenster | `FensterMass` merkt und prüft Größe und Lage, kleine Bildschirme werden berücksichtigt. |
| Fehler | `FehlerProtokoll` schreibt eine Logdatei, `FehlerFaenger` (ui) fängt unerwartete Fehler ab. |
| Export | `IcsExport` (Kalender als ICS, Texte in `IcsText`), `NotenPdf` (Notenübersicht als PDF, Texte in `NotenPdfText`). |
| Karteikarten | `KartenKacheln` und `KartenText`. |
| Daten | `DatenBeenden.zwischenExport` (Export während die App lange läuft), Sicherung wählen in `DatenOrdnerDialog` (mit `DatenOrdnerPruefung`). |
| Suche | `Schnellsuche` mit weiteren Quellen. |
| Aufräumen | Löschen von Modulen und Modulbereichen räumt abhängige Daten auf (`ModulService`, `ModulbereichService`, `MaterialplanRepository`). |
| Oberfläche | Karriere-Layout, Profil-Seite und Barrierefreiheit (`KarriereAnsicht`, `ProfilSeite`, `Formularbausteine`). |

---

## 2. Die vier Schichten

| Schicht      | Aufgabe in einem Satz                                         | Beispiel aus diesem Projekt                                   |
|--------------|---------------------------------------------------------------|---------------------------------------------------------------|
| `model`      | Beschreibt, welche Daten es gibt und wie sie verknüpft sind.  | `Job` hat Name, Vergütung, Betrag, Beschäftigt seit/bis.      |
| `repository` | Liest und schreibt Daten in der Datenbank (Spring baut den Code). | `JobRepository` lädt die Job-Profile eines Profils.       |
| `service`    | Prüft die Regeln und entscheidet, was gespeichert wird.       | `JobService.jobAnlegen` lehnt einen Betrag von 0 ab.          |
| `ui`         | Zeigt Fenster, nimmt Eingaben an, prüft keine Regeln.         | `EinsatzFormular` liest die Felder und ruft den Service.      |

Zwei Grundregeln:
- Die `ui` spricht nur mit `service`, nie direkt mit `repository`.
- Reine Logik ohne JavaFX (Layout, Zustände, Texte, Freigaben, Von-Bis) steht in eigenen Klassen und hat Unit-Tests.
  Beispiel: `VonBisAbgleich` rechnet, wie ein „Ende“ nach einem neuen „Beginn“ aussieht; `VonBisFelder` hängt die Regel an die Felder.

---

## 3. Die Klassen pro Paket

### Start
| Datei                      | Aufgabe                                                                 |
|----------------------------|-------------------------------------------------------------------------|
| `Launcher`                 | Startet das Programm (grüner Pfeil in IntelliJ).                        |
| `StudienplanerApplication` | Sagt Spring, wo es suchen soll; liefert die `Clock` (Uhr für „heute“).  |

### `model` (Entities und Enums)
| Datei                          | Aufgabe                                                                |
|--------------------------------|------------------------------------------------------------------------|
| `Studiengang`                  | Ein Profil: Abschluss, aktuelles Semester, Startwert der CP, Lage des 1. Semesters. |
| `Modulbereich`, `Modul`        | Ein Bereich mit Mindest-CP; ein Modul mit CP (Status, Note, Fehlversuche kommen aus den Versuchen). |
| `Versuch`                      | Ein Prüfungsversuch: Semester, Termin, Ergebnis, Note, Klausurdatum, Uhrzeit, Ort, Notenspiegel. |
| `Kalendereintrag`, `KalenderArt`, `KalenderTyp` | Ein Eintrag im Kalender, seine Arten (Vorlesung … Online-Test, Arbeit) und Typen. |
| `AufgabeErledigt`              | Merkt, welches Vorkommen einer Aufgabe erledigt ist.                    |
| `Einstellung`                  | Eine Option eines Profils (Schlüssel, Wert als Text); keine Zeile = Standardwert. |
| `EinsatzAbweichung`            | Eine Ausnahme: ein einzelner Tag einer Serie weicht ab, entfällt oder ist auf ein anderes Datum verschoben (`neues_datum`). |
| `Job`, `Verguetung`, `Gehaltsart` | Ein Job-Profil; Lohn oder Gehalt; Gehalt fest, nach Ist-Stunden oder nach Soll-Stunden; Soll-Stunden, Wochen pro Monat und Startsaldo für das Stundenkonto. |
| `StundenkontoBuchung`, `BuchungsGrund` | Eine Buchung im Stundenkonto: Datum, Grund (Urlaub, Krank, Feiertag, Sonstiges), Stunden, Kommentar. |
| `StundenkontoKorrektur`        | Die alte Korrektur aus Runde 13; ihre Zeilen werden beim Start einmal als Buchung übernommen und bleiben liegen. |
| `ArbeitStatus`, `ArbeitStatusEintrag`, `JobMonatStatus` | Status eines Einsatzes bzw. einer Gehaltszahlung (mit Daten). |
| `MonatFertigSicherung` | Sicherung der Sammelaktion einer Gehalt-Monatszeile: Status und Daten der Einsätze von vorher (für „Geplant“ = Rückgängig). |
| `Abschluss`, `ModulStatus`, `Semesterlage`, `Versuchsergebnis`, `Pruefungsform`, `Herkunft`, `ModulFeld` | Enums mit festen Werten (`Semesterlage` mit „Unbekannt“). |

### `repository`
Je Entity ein Interface (`ModulRepository`, `VersuchRepository`, `KalendereintragRepository`, `JobRepository`,
`ArbeitStatusRepository`, `JobMonatStatusRepository`, `MonatFertigSicherungRepository`, `StundenkontoKorrekturRepository`, `StundenkontoBuchungRepository`, `EinsatzAbweichungRepository`,
`AufgabeErledigtRepository`, `EinstellungRepository` u. a.).

### `service` (Regeln, Berechnungen, Datenzeilen)
| Gruppe | Dateien | Aufgabe |
|--------|---------|---------|
| Profil und Bereiche | `StudiengangService`, `ModulbereichService` | Anlegen, Ändern, Löschen mit allen Eingaberegeln. |
| Einstellungen | `Option` (rein), `EinstellungService`, `OptionenText` (rein) | `Option`: die einzige Liste der Optionen mit Standardwert und erlaubten Werten. `EinstellungService`: liest und schreibt sie je Profil (unbrauchbarer Wert = Standard). `OptionenText`: alle Texte der Seite. |
| Module und Versuche | `ModulService`, `FehlversuchService`, `ModulZeile`, `VersuchZeile`, `PlanerZeile`, `ErgebnisFolgen` | Einplanen, Verschieben, Ergebnisse, Auswahllisten, Sperrgründe, Warnungen. |
| Aufwand (ohne Spring) | `Aufwandsrechnung`, `Lernstufe`, `AufwandText` | Einzige Stelle für Gesamt- und Lernaufwand je Stufe; Texte des Blocks „Aufwand“. |
| Weitere Modulangaben (ohne Spring) | `ModulEingabe`, `ModulInfo`, `ModulDetail`, `ModulInfoRegeln`, `ModulHerkunft`, `ModulFeldText`, `Kuerzel` | `ModulEingabe` bündelt alle Eingaben, `ModulInfo` die weiteren Angaben, `ModulDetail` liest sie samt Herkunft. `ModulInfoRegeln`: bereinigen, prüfen, warnen. `ModulHerkunft`: Herkunft je Feld. `ModulFeldText`: Texte, SWS ↔ Stunden, Zeilen der Detailansicht. `Kuerzel`: Eindeutigkeit. |
| Warnungen | `Warnung`, `WarnFeld` | Eine Warnung mit der Spalte, die sie betrifft. |
| Planer und Statistik | `PlanerService`, `PlanerKnoten`, `StatistikService`, `Statistik` | Semesterbaum, CP, Notenschnitt. |
| Klausuren | `KlausurService`, `KlausurGruppen`, `KlausurStatistik`, `SemesterDatum`, `Notenspiegel` | Termine, Prüfungsphase, Übersicht, Prozentrang. |
| Kalender | `KalenderService`, `KalenderEingabe`, `KalenderTermin`, `EintragZeile`, `VorkommenZusammenbau`, `ModulAuswahl`, `SerienBegriffe`, `AufgabenBegriffe`, `Bearbeitungszeit` | Einträge, Vorkommen im Zeitraum (mit Ausnahmen und Klausuren), Wörter je Art, geplante Bearbeitungszeit der Übungsblätter. |
| Kalender-Logik (ohne Spring) | `KalenderLayout`, `TagesLayout`, `AufgabenTeile`, `FristDringlichkeit`, `TagesZeilen` | Wo etwas im Raster steht, Puzzle-Teile, Dringlichkeit, Listen „Heute“ und „Anstehend“. |
| Arbeit | `JobService`, `JobFilter`, `JobProfilPflicht`, `ArbeitInfo`, `EinsatzDatum` | Job-Profile, Einsätze, Status (`ArbeitStatus.fuerLohn/fuerGehaltEinsatz/fuerGehaltMonat`, Krank nur bei Gehalt), Monatszeilen mit Tooltip der Berechnung, Statistik. `EinsatzDatum` (rein): Datum erst nach dem Job-Profil, Grenzen „Beschäftigt seit/bis“ im Datumspicker. |
| Arbeit, Rechnung (ohne Spring) | `StatusRegeln`, `ArbeitRechnung`, `ArbeitVorkommen`, `GehaltsMonat`, `MonatsStatistik`, `JobStatistik`, `VormonatsOffen`, `StatusDaten`, `StatusDatenFreigabe`, `StatusText`, `AbgeschicktStufe` | Verdienst (Lohn, Gehalt, Gehalt nach Stunden), Monats- und Gesamtstatistik, offene Vormonate, Status-Daten und Texte. |
| Zeilenfolge (ohne Spring) | `ZeilenFolge`, `TitelZusatz`, `GruppenKopfKlick` | `ZeilenFolge`: Reihenfolge der Zeilen in der Einsätze-Tabelle (Gruppenkopf je Monat, Block je Job-Profil mit Monatszeile und Einsätzen, Trennzeilen) und die Art der Gruppe (früher, aktuell, gewählt) für die Farben. `GruppenKopfKlick`: wohin ein Klick auf die Monatsüberschrift wechselt (gewählter Monat: nichts). `TitelZusatz`: was die Titelspalte zeigt, wenn der Titel nur den Namen des Job-Profils wiederholt. |
| Stundenkonto-Diagramm, -Auswahl und -Texte (ohne Spring) | `KontoBalken`, `StundenkontoAuswahl`, `StundenkontoText` | `KontoBalken`: Werte und Skalierung des Mini-Balkendiagramms (letzte 6 abgeschlossene Monate plus laufender Monat). `StundenkontoAuswahl`: Platzhalter „Wähle ein Job-Profil“ (nicht wählbar) und die gemerkte Wahl. `StundenkontoText`: die Texte der Statuskarte (Zahl mit Worten „165,57 h im Minus“, ein Satz ohne die Zahl, „Gezählt bis Ende September“, Prognose, Vereinbart; ausgeglichen nach der Rundung auf zwei Stellen). |
| Von-Bis | `VonBisAbgleich` | Reine Regeln für alle Paare „Von … Bis“ (Datum, Uhrzeit, Zeitpunkt, Status-Daten). |
| Stundenkonto (ohne Spring) | `Stundenkonto` (auch `Anteil`, `Monat.angerechnetMinuten/differenzMinuten`) | Reine Rechnung in Minuten: Soll (auch anteilig im ersten und letzten Monat), Ist, Saldo, Kontostand der abgeschlossenen Monate, laufender Monat „voraussichtlich“, Gehalt nach Soll-Stunden, Vorzeichen-Anzeige. `JobService` liefert die Daten (`stundenkonto`, `kontoGruppen`) und verwaltet die Buchungen. `StundenkontoUebernahme` übernimmt beim Start die alten Korrekturen einmal als Buchung. |
| Datum und Verschieben | `StandardDatum`, `KalenderService.vorkommenVerschieben`, `KalenderTermin.ursprung` | Reine Regeln, welches Datum ein neuer Eintrag bekommt (heute); ein Vorkommen steht am neuen Tag, seine Identität ist der ursprüngliche Tag. |
| Prognose (ohne Spring) | `Notenrechnung`, `PrognoseService`, `PrognoseDaten`, `PrognoseText`, `Wertung` | `Notenrechnung`: einzige Stelle für Gesamtnote, Abschneiden, Stufen, Prädikat und Zielrechner. `PrognoseService`: Daten der Module, Ziel und Was-wäre-wenn. `PrognoseDaten`: bestandene und offene Module als Zahlen. `PrognoseText`: alle Sätze der Seite. `Wertung`: Faktor 1, 4 oder 0 je Bereich oder Modul. `WertungReparatur`: füllt beim Start Bereiche ohne Wertung mit NORMAL. `MeldungsAblauf`: Dauer, Ersetzen und Pausieren des Meldungs-Overlays. |
| Rechtes Feld (Texte, ohne Spring) | `PanelTexte`, `ModulUebersicht` | Sätze und Zahlen der Statistik rechts bei Modulbereichen, Modulen und Profilen. |
| Menü und Start | `WeisheitText` (40 Philosophen-Zitate, `WeisheitText.Zitat`), `ZitatReihenfolge`, `EnumSpaltenReparatur` | Zitat des Tages ohne Wiederholung; Schema-Reparatur beim Start (ENUM zu VARCHAR, CHECK-Regeln löschen). |

### `ui` (JavaFX)
| Gruppe | Dateien | Aufgabe |
|--------|---------|---------|
| Prognose | `PrognoseAnsicht` | Seite der Menükarte Prognose: Notenkarte und drei Reiter (Zielnote, Was wäre wenn, Wertungen). |
| Optionen | `OptionenAnsicht` | Seite „Einstellungen“ (Dropdown des Profilnamens): Auswahlfelder, die sofort speichern, „Auf Standard zurücksetzen“, gesperrter Stine-Knopf. |
| Rechtspanel | `RechtspanelSteuerung`, `PanelInhalte`, `WertungAuswahl` | Muster Statistik ↔ Formular für Tabellen mit rechtem Feld; Inhalte der Statistik; Dropdown „Wertung“. |
| Rahmen | `StudienplanerFx`, `Navigationsleiste` (Dropdown: Profil bearbeiten, Einstellungen, Profil wechseln), `ProfilAuswahl`, `ProfilFormular`, `ProfilMenue`, `TagesBox` | Hauptfenster, Navigation, Profile, Menü mit „Heute“. |
| Seiten | `ModulbereichAnsicht`, `ModulAnsicht`, `VersuchAnsicht`, `PlanerSeite`, `KlausurAnsicht`, `KalenderAnsicht`, `JobTrackerAnsicht` | Eine Seite je Kachel; sie rufen nur Services. |
| Arbeit | `TermineAnsicht`, `JobsAnsicht`, `TrackerFormular`, `TrackerRechts`, `TrackerStatistikFelder`, `StatusSymbol`, `EinsatzLoeschen`, `MonatsStatusFormular` | Einsatz-Tabelle, Job-Profil-Tabelle, rechtes Feld mit Statistik, Statussymbole und -menü. |
| Formulare | `VersuchFormular`, `KalenderFormular`, `EinsatzFormular`, `JobFormular`, `MonatsStatusFormular`, `BuchungFormular` | Eingabeformulare; jedes meldet `hatAenderungen()`. |
| Vergütung | `VerguetungFelder` | EINE Komponente für Vergütung und Berechnung (Auswahlmenü mit Sofort-Hinweis, passende Felder, Live-Gehalt) im Job-Profil-Formular und im Block „Neues Job-Profil“; der Rückruf läuft erst nach vollständigem Aufbau (Flag `bereit`). |
| Stundenkonto | `StundenkontoAnsicht`, `StundenkontoKarte`, `StundenkontoDiagramm`, `StundenkontoBlock`, `BuchungFormular` | Der Tab „Stundenkonto“ (Auswahl mit Platzhalter, Statuskarte, Mini-Balkendiagramm, Monatstabelle, Buchungen), die Zusammenfassung im Tab „Job-Profile“ und die Konto-Gruppen in der Monatsstatistik; Vorzeichen immer auch als Zeichen. |
| Kalender-Teile | `KalenderKopf`, `KalenderMonatsansicht`, `KalenderZeitansicht`, `KalenderTagesliste`, `AufgabenTeil`, `AufgabenPopup`, `VorkommenAuswahl`, `FristEtikett`, `ErledigtSymbol`, `KalenderSymbole`, `KachelSymbole`, `BearbeitetAbzeichen`, `ListenFarben` | Raster, Listen, Puzzle-Teile, Symbole, Farben. |
| Bausteine | `HilfeLink`, `Formularbausteine`, `MeldungBox`, `Statusband` (Overlay, Logik in `MeldungsAblauf`), `InfoHinweis`, `RechtesFeld`, `Datumsformat`, `Notenformat`, `VonBisFelder` | Wiederverwendbare Teile: Spalten, Knöpfe mit Grund-Tooltip, Meldungen, ⓘ, Von-Bis-Anbindung der Felder. |
| Verhalten | `Leerklick`, `ZellBearbeitung`, `TerminZellBearbeitung` | Klick ins Leere, Bearbeiten direkt in der Tabelle. |
| Reine Zustandslogik (ohne JavaFX, getestet) | `BearbeitenZustand`, `BearbeitetMarkierung`, `FormularAuswahl`, `FormularSchritte`, `Aenderungswaechter`, `FormularZustand`, `Pflichtfelder`, `TabellenAufbau`, `HeuteAuswahl` | Wann endet der Bearbeiten-Modus, wann kommt die Rückfrage, was fehlt zum Speichern, Spaltenreihenfolge, Auswahl in „Heute“. |
| Rückfrage und Verlassen | `AenderungenDialog`, `Verlassbar` | Der eine Dialog „Änderungen speichern?“ (Speichern, Verwerfen, Abbrechen); Seiten mit Formularen implementieren `Verlassbar`. |

---

## 4. Wie die Schichten zusammenarbeiten

- Die `ui` holt Zeilen (Records wie `TerminZeile`, `JobZeile`) vom Service und zeichnet sie. Sie rechnet nichts selbst.
- Der Service prüft Regeln. Bei einem Fehler wirft er eine `IllegalArgumentException`; die Transaktion wird zurückgerollt und das
  Formular zeigt die Meldung rot (`MeldungBox`).
- Reine Klassen ohne JavaFX und ohne Datenbank (zum Beispiel `ArbeitRechnung`, `VonBisAbgleich`, `FormularSchritte`) sind der Teil,
  den man leicht testen kann. Die Oberfläche selbst wird nicht automatisch getestet; `UiRegelnTest` prüft aber per Quelltext,
  dass wichtige Regeln überall gelten (ein Dialog, `hatAenderungen` in jedem Formular, `VonBisFelder` in jedem Formular mit Paaren).
- Die Uhr („heute“) kommt aus einer `Clock`; Tests stellen sie fest ein.

---

## 5. Der Weg eines Einsatzes (Formular → Service → Datenbank → Kalender und Statistik)

Beispiel: Eine Hilfskraft mit Gehalt (monatlich), 16 Soll-Stunden pro Woche, trägt einen Einsatz von 8:00 bis 16:00 Uhr ein.

1. **Formular (`EinsatzFormular`).** Der Nutzer wählt das Job-Profil, Datum, Beginn und Ende. Ändert er den Beginn so, dass das Ende
   davor liegt, zieht `VonBisFelder` das Ende nach (die Regel steht in `VonBisAbgleich`) und zeigt „Ende wurde angepasst.“ im Statusband.
   „Speichern“ bleibt gesperrt, solange ein Pflichtfeld fehlt (`Pflichtfelder`, der Tooltip nennt den Grund).
2. **Service (`JobService.einsatzAnlegen`).** Das Formular liest die Felder in eine `TerminEingabe` (Datum streng geprüft,
   `Datumsformat.datumLesen`). Der Service verlangt ein Job-Profil, legt bei Bedarf in derselben Transaktion ein neues an und ruft
   `KalenderService.eintragAnlegen` mit der Art Arbeit.
3. **Datenbank.** Der `KalenderService` prüft die Regeln und speichert über das `KalendereintragRepository` einen `Kalendereintrag`
   (Art Arbeit, Job, Wochentage, Beginn, Ende). Danach `COMMIT`. Der Status liegt später in `ArbeitStatusEintrag`, bei Gehalt in
   `JobMonatStatus` (pro Monat). Beim Ändern speichert `JobService.einsatzSpeichern` Eintrag und Status in EINER Transaktion; ändert sich
   das Datum, fragt der Service `StatusRegeln.nachDatumsaenderung` (Zukunft: Status wird Geplant mit HINWEIS, sonst bleiben Status und Daten).
4. **Kalender.** `KalenderService.termineImZeitraum` erzeugt die Vorkommen einer Serie, setzt Ausnahmen darauf (`VorkommenZusammenbau`)
   und liefert `KalenderTermin`. Die Monatsansicht zeichnet daraus Chips; `KalenderLayout` entscheidet die Zeile. Dieselben Daten
   zeigt die Seite Arbeit (`TermineAnsicht`).
5. **Statistik.** `JobService.termineImMonat` baut je Job-Profil die Monatszeile („Gehalt Oktober 2026“ bzw. „Lohn Oktober 2026“, Status aus den Einsätzen abgeleitet). `ArbeitRechnung.gehaltImMonat` liefert den
   Monatsbetrag: fest, oder bei „Stundenlohn × Ist-Stunden“ die Summe der Minuten aller Einsätze des Monats (ohne Ausgefallene) × Stundenlohn
   (40 h 30 min × 13,50 € = 546,75 €), oder bei „Stundenlohn × Soll-Stunden“ jeden Monat gleich (16 × 4,33 × 20 € = 1.385,60 €).
   `MonatsStatistik` und `JobStatistik` verwenden denselben Betrag. Ändert man einen Einsatz, lädt die Seite neu und der Betrag stimmt sofort.
6. **Stundenkonto.** `JobService.stundenkonto` sammelt die Einsätze des Job-Profils (mit Serien, Ausnahmen und Verschiebungen) und die Buchungen und
   übergibt sie an die reine Klasse `Stundenkonto`. Die rechnet pro Monat Soll (16 × 4,33 × 60 = 4.157 min), Ist (Einsätze bis heute,
   ohne Ausgefallene) und Saldo = Ist − Soll + Buchungen. Der Kontostand ist der Startsaldo plus die Salden aller abgeschlossenen Monate;
   der laufende Monat steht getrennt als „voraussichtlich“. Der 8-Stunden-Einsatz verändert so das Ist des Monats und damit den Saldo.
   `StundenkontoAnsicht` zeigt das mit „+“ oder „−“ und Farbe; ein Urlaub von 8 Stunden ist eine Buchung und erhöht den Saldo seines Monats.
   Wird ein Einsatz in einen anderen Monat verschoben (`vorkommenVerschieben`), steht er dort im Ist: Das Konto folgt dem tatsächlichen Datum.

### Beispiel pro Schicht
- `model`: `Job.istGehaltNachStunden()` sagt, wie das Gehalt berechnet wird.
- `repository`: `KalendereintragRepository.findByJobId` lädt die Einsätze eines Job-Profils.
- `service`: `JobService` lehnt „Stundenlohn 0“ ab (`betragPruefen`).
- `ui`: `JobFormular` blendet je nach Berechnung „Monatsgehalt (€)“ oder „Stundenlohn (€ pro Stunde)“ ein; die Regel kennt es nicht.

### Der Weg einer Klausur (Kurzfassung)
Im Planer wählt der Nutzer Modul, Semester, Termin (`VersuchFormular`, `FormularSchritte` gibt Datum, Uhrzeit und Ort nacheinander
frei). `ModulService.einplanen` prüft Prüfungsphase, Semesterlage und freie Termine (`KlausurService`) und speichert einen `Versuch`.
Der Kalender nimmt Klausuren automatisch aus den Versuchen (Schlüssel `klausur-<id>`).

---

## 6. Wo liegen welche Regeln?

| Thema | Wo |
|-------|----|
| Profil, Bereiche: Namen, Zahlenbereiche, Summen | `StudiengangService.pruefen`, `ModulbereichService.pruefen` |
| 4 Versuche; Status, Note, Fehlversuche | `Modul`, `FehlversuchService` |
| Einplanen, Verschieben, Ergebnisse, Sperrgründe | `ModulService` |
| Warnungen mit Spalte | `ModulService.warnungenMitFeld`, `WarnFeld` |
| Klausurtermin, Prüfungsphase, Notenspiegel | `KlausurService`, `SemesterDatum`, `Notenspiegel` |
| Kalendereinträge, Vorkommen, Serien, Ausnahmen | `KalenderService`, `VorkommenZusammenbau`, `FristDringlichkeit` |
| Job-Profile, Einsätze, Status, Monatszeilen | `JobService` |
| Stundenkonto, Buchungen | `Stundenkonto` (Rechnung), `JobService.stundenkonto` und `buchungAnlegen` (Daten, Regeln) |
| Verschieben eines Vorkommens | `KalenderService.vorkommenVerschieben`, `EinsatzAbweichung.neues_datum` |
| Welches Datum ein neues Formular vorbelegt | `StandardDatum` |
| Verdienst, Statistik, offene Vormonate | `ArbeitRechnung`, `MonatsStatistik`, `JobStatistik`, `VormonatsOffen` |
| Status-Regeln (Werte je Ebene, Zukunft, Datumsänderung, Status der Monatszeile, offen, Erinnerung) | `StatusRegeln`: EINE Stelle, die Service und Oberfläche fragen; `Kuerzung`: lange Listen der Statistik auf drei Zeilen kürzen |
| Status-Daten (Reihenfolge, Freigabe, Texte) | `StatusDaten` (auch `klammern`: Daten nie vor dem Einsatz, Reihenfolge), `StatusDatenFreigabe`, `StatusText` |
| Von-Bis-Paare (Datum, Uhrzeit, Status-Daten) | `VonBisAbgleich` (Regeln), `VonBisFelder` (Felder) |
| Freigabe der Felder, Bearbeiten-Modus, Rückfrage | `FormularSchritte`, `BearbeitenZustand`, `FormularAuswahl`, `Pflichtfelder`, `AenderungenDialog` |
| Streng geprüftes Datum, Uhrzeit-Maske | `Datumsformat` |
| Einstellungen (Standardwerte, erlaubte Werte, Lesen und Speichern je Profil) | `Option`, `EinstellungService` |

---

## 7. Tests (3790, alle grün)

| Art | Beispiele | Was wird geprüft? |
|-----|-----------|-------------------|
| ohne Spring (reine Logik) | `ModulTest`, `OptionTest`, `OptionenTextTest`, `NotenspiegelTest`, `KalenderLayoutTest`, `FristDringlichkeitTest`, `BearbeitenZustandTest`, `FormularSchritteTest`, `VonBisAbgleichTest`, `StundenkontoTest`, `StatusRegelnTest` (Matrix: Werte, Datumsänderung, Klammern, Status der Monatszeile), `KuerzungTest`, `StandardDatumTest`, `EinsatzDatumTest`, `GehaltsartTest`, `ArbeitRechnungTest`, `TabellenAufbauTest` | Rechnungen, Layout, Zustände, Datumsprüfung, Von-Bis. |
| mit Datenbank (`@DataJpaTest`, Speicher-DB) | `ModulServiceTest`, `EinstellungServiceTest`, `AnstehendEinstellungTest`, `KlausurServiceTest`, `KalenderServiceTest`, `JobServiceTest`, `GehaltNachStundenTest`, `StundenkontoServiceTest`, `StundenkontoIstTest` (Ist gegen die Tabelle), `GehaltStatusTest`, `DatumStatusTest`, `GehaltMonatsStatusTest` (Monatszeilen, Sammelaktion, Altdaten), `VormonatsErinnerungTest`, `VorkommenVerschiebenTest`, `SerienAusnahmenTest`, `EinsatzTransaktionTest` | Services mit echten Entities und fester Uhr. |
| Quelltext-Prüfungen und Smoke-Test | `UiRegelnTest`, `ZellBearbeitungKlickTest` (Klick außerhalb), `ZeilenFolgeTest` (Reihenfolge der Zeilen), `KontoBalkenTest`, `StundenkontoAuswahlTest`, `StundenkontoTextTest`, `GruppenKopfKlickTest`, `TitelZusatzTest`, `MonatsDatenTest` (Fertig am und Erhalten am der Monatszeile, Vergleichstext), `KalenderArtVollstaendigTest`, `UiAufbauTest` (baut alle Ansichten und Formulare mit Beispieldaten im JavaFX-Toolkit auf, ohne Fenster, misst die Höhe der Statistik; ohne Toolkit übersprungen) | Regeln, die in der Oberfläche überall gelten müssen (ein Dialog, Spaltenreihenfolge, CSS-Regeln, Farben und Kontrast). |

Der Ordner `data/` wird bei Tests nie angefasst. Die Oberfläche wird nicht automatisch gestartet; sie wird von Hand geprüft.

---

## 8. Mini-Glossar

| Begriff     | Was es ist                                                        | Beispiel |
|-------------|-------------------------------------------------------------------|----------|
| Entity      | Klasse, deren Objekte als Zeilen in der Datenbank liegen.         | `Job` |
| Repository  | Interface zum Lesen und Speichern von Entities.                   | `JobRepository.findById(id)` |
| Service     | Klasse mit den Regeln.                                            | `JobService.einsatzAnlegen(...)` |
| Transaktion | Datenbankschritte, die nur gemeinsam gelten; bei Fehler alles zurück. | `@Transactional` |
| LAZY        | Verknüpfte Daten werden erst beim Zugriff geladen (nie in der UI). | `studiengang.getModule()` |
| Record      | Reine Datenzeile zwischen Schichten.                              | `TerminZeile`, `JobEingabe` |
| Serie, Ausnahme | Ein wiederholender Eintrag; ein einzelner Tag, der abweicht.   | `EinsatzAbweichung` |
| Bean        | Objekt, das Spring erzeugt und weitergibt.                        | `Clock` |

---

## 9. Starten und Testen

| Was | So geht's |
|-----|-----------|
| App starten | In IntelliJ `Launcher.java` öffnen, grüner Pfeil. |
| Alle Tests | Im Terminal `mvn test` (Maven liegt im IntelliJ-Ordner). |

| Block D | Arbeitsstunden als PDF: `ArbeitsstundenPdf` (PDFBox), `ArbeitsstundenSummen`, `ArbeitsstundenZeitraum`, `JobService.arbeitsstundenEinsaetze`, Dialog `ArbeitsstundenDialog` (Knopf in `TermineAnsicht`). |
