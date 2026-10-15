# Projektübersicht Studienplaner

Stand: nach Block 4b (Kalender mit Monat, Woche, Tag, Einträge), 402 Tests, alle grün. Nächster Schritt: 4b-4 (Klausurtermine erscheinen automatisch im Kalender), dann 4c Notenspiegel/Prozentrang.
Diese Datei erklärt, wie das Programm aufgebaut ist. Sie ist zum Nachschlagen gedacht.

---

## 1. Die Schichten in einem Satz

| Schicht      | Aufgabe in einem Satz                                        | Beispiel aus diesem Projekt                                   |
|--------------|--------------------------------------------------------------|---------------------------------------------------------------|
| `ui`         | Zeigt Fenster und nimmt Eingaben an, prüft aber keine Regeln. | `ModulbereichAnsicht` liest das Formular und zeigt Meldungen. |
| `service`    | Prüft die Regeln und entscheidet, was gespeichert wird.       | `ModulbereichService.pruefen` lehnt einen doppelten Namen ab. |
| `repository` | Liest und schreibt Daten in der Datenbank.                    | `ModulRepository.findByStudiengangIdOrderBySemesterAscNameAsc` lädt die Module eines Profils. |
| `model`      | Beschreibt, welche Daten es gibt und wie sie verknüpft sind.  | `Modul` hat Name, CP, Semester und eine Liste von `Versuch`.  |

Wichtige Regel: Die `ui` spricht nur mit `service`, nie direkt mit `repository`.

---

## 2. Die Dateien pro Paket

### Start (`de.studienplaner`)

| Datei                          | Aufgabe in einem Satz                     | Wer ruft wen?                     | Merkwort  |
|--------------------------------|-------------------------------------------|-----------------------------------|-----------|
| `Launcher`                     | Startet das Programm (grüner Pfeil).      | ruft `StudienplanerFx` auf        | main      |
| `StudienplanerApplication`     | Sagt Spring, wo es suchen soll; liefert die `Clock` (Uhr für „heute“). | wird von `StudienplanerFx` gestartet | Spring, Bean |

### `model` – Datenmodell

| Datei              | Aufgabe in einem Satz                                     | Wer ruft wen?                          | Merkwort |
|--------------------|-----------------------------------------------------------|----------------------------------------|----------|
| `Studiengang`      | Ein Profil (z. B. „B.Sc. Informatik“) mit Modulen, Bereichen, optionalem `nutzerName` und Lage des 1. Fachsemesters; `semesterlage(n)` berechnet WiSe/SoSe jedes Semesters. | wird von allen Services benutzt   | Entity   |
| `Modulbereich`     | Ein Bereich wie „Pflicht“ mit Mindest-CP (`pflichtbereich`: alle Module müssen angelegt sein, sonst Warnung). | gehört zu `Studiengang`                | Entity   |
| `Modul`            | Ein Modul mit CP, optionalem Regelsemester und Versuchen; Status, Note und Fehlversuche werden aus den Versuchen berechnet. | gehört zu `Studiengang`, optional zu `Modulbereich` | Entity |
| `Versuch`          | Ein Prüfungsversuch in einem Semester mit Ergebnis, Note, `terminNr` (1. oder 2. Termin im Semester, null = 1), Klausurtermin (`pruefungsdatum`, `pruefungsuhrzeit`, `pruefungsort`), `aenderungsvermerk` (neueste automatische Notiz, max. 200) und Kommentar des Nutzers (max. 500 Zeichen). | gehört zu `Modul`; `FehlversuchService` trägt Ergebnisse ein | Entity |
| `Abschluss`        | Bachelor oder Master mit Kürzel („B.Sc.“).                | Feld in `Studiengang`                  | Enum     |
| `ModulStatus`      | OFFEN, BESTANDEN oder NICHT_BESTANDEN.                     | berechnet von `Modul.getStatus()`      | Enum     |
| `Semesterlage`     | WiSe, SoSe oder beide; für Module und Semester; `andere()` tauscht WiSe/SoSe; `getKuerzel()` liefert „WiSe“. | Feld in `Modul` und `Studiengang`; `ausAuswahl` für die UI | Enum   |
| `Versuchsergebnis` | GEPLANT, BESTANDEN oder NICHT_BESTANDEN pro Versuch (Anzeige „Geplant“ usw.). | Feld in `Versuch`                      | Enum     |
| `Kalendereintrag`  | Ein Eintrag im Kalender (Termin oder Aufgabe) mit Art, Titel, optionalem Modul, Ort, Zeiten und Fristen; `getTyp()` leitet den Typ ab. | von `KalenderService` gespeichert |
| `KalenderArt`      | Die Arten (Vorlesung, Übung, Arbeit, Sonstiger Termin, Übungsblatt, Folien, Hausarbeit, Präsentation, Sonstige Frist) mit Regeln: Modul/Ort erlaubt, Haken „Wöchentlich“. | Feld in `Kalendereintrag` |
| `KalenderTyp`      | FEST (Termin mit Beginn/Ende), WOECHENTLICHE_AUFGABE, EINMALIGE_FRIST. | berechnet aus Art und Feldern |


### `repository` – Datenzugriff

| Datei                    | Aufgabe in einem Satz                                  | Wer ruft wen?                             | Merkwort   |
|--------------------------|--------------------------------------------------------|-------------------------------------------|------------|
| `StudiengangRepository`  | Speichert und lädt Profile.                            | von `StudiengangService` und anderen Services | Repository |
| `ModulbereichRepository` | Lädt Bereiche eines Profils, sortiert nach Name.       | von `ModulbereichService`, `ModulService` | Repository |
| `ModulRepository`        | Lädt Module eines Profils, sortiert nach Regelsemester (ohne Angabe am Ende, eigene `@Query`). | von `ModulService`                        | Repository |
| `VersuchRepository`       | Findet einen Versuch über seine Id (Speichern und Löschen laufen über das Modul). | von `ModulService`                        | Repository |
| `KalendereintragRepository` | Lädt die Einträge eines Profils. | von `KalenderService` |

Es gibt hier fast keinen Code: Spring baut die Abfragen aus dem Methodennamen.

### `service` – Regeln und Berechnungen

| Datei                 | Aufgabe in einem Satz                                         | Wer ruft wen?                                  | Merkwort    |
|-----------------------|---------------------------------------------------------------|------------------------------------------------|-------------|
| `StudiengangService`  | Profile anlegen, ändern (mit optionalem Nutzernamen), löschen, auflisten; `aktuellesSemesterSetzen` ändert nur das aktuelle Semester.                  | von `ProfilAuswahl`, `ProfilFormular`, `StudienplanerFx` | Service |
| `ModulbereichService` | Bereiche anlegen, ändern (mit Pflichtbereich-Angabe), löschen, auflisten. | von `ModulbereichAnsicht`                      | Service     |
| `ModulService`        | Module anlegen (nachgetragen mit Note), ändern, löschen; Versuche einplanen (mehrfach, R1/R2), verschieben und ausplanen pro Semester (R5); `versucheImSemester` liefert alle Versuche eines Semesters, `nichtEingeplant` die Module ohne Einplanung (R6); Ergebnisse für den gewählten eingeplanten Versuch eintragen (mit Folgen, Vorschau `ergebnisFolgen`); Semester eines Versuchs ändern (`versuchSemesterAendern`); Note korrigieren; Kommentar ändern; Ergebnis JEDES Versuchs mit Ergebnis ändern (mit Folgen); Ergebnis auf „Geplant“ zurücksetzen (`ergebnisZuruecksetzen(versuchId, semester)`, für jeden Versuch mit Ergebnis); Sperrgründe für Knöpfe (`einplanenSperre`, `nachtragenSperre`); Auswahllisten nur mit Passendem (`einplanbareModule`, `einplanbareSemester`, `semesterFuerVersuch`, `nachtragbareSemester`, dazu `freieTermine`, `einplanbareTermine`, `nachtragbareTermine`, `termineFuerVersuch` für die Auswahl „Termin“); 1. und 2. Termin je Semester (`einplanen`/`fehlversuchNachtragen`/`planungVerschieben`/`versuchSemesterAendern` mit `terminNr`, `versuchTerminAendern`); Reihenfolge und „früher/später“ nach (Semester, Termin); Versuch löschen; einen früheren Fehlversuch nachtragen (Semester optional, Kommentar); Warnungen je Versuch (`warnung`, `semesterMitWarnung`); liefert `ModulZeile`, `VersuchZeile`, `PlanerZeile` und `ErgebnisFolgen`. | von `ModulAnsicht`, `VersuchAnsicht`, `PlanerSeite` | Service |
| `KlausurService`      | Klausurtermine eines Versuchs setzen und entfernen (`terminSetzen`, `terminEntfernen`, Regeln für Datum, Uhrzeit, Ort); `klausurUebersicht(studiengangId, auchMitErgebnis)` liefert pro Modul eine Zeile mit dem relevanten Versuch, Resttagen und Warnungen; `heute()` aus der `Clock`. | von `KlausurAnsicht`, `KlausurFormular` | Service, Clock |
| `KlausurZeile`        | Eine Zeile der Klausurübersicht: Modul, Semester, Termin, Versuch x von y, Datum, Uhrzeit, Ort, `resttage`, `resttageText`, `warnungen` (Liste). | gebaut von `KlausurService` | Record, DTO |
| `PlanerService`       | Knoten des Semesterbaums: Name, Eingeplant-CP, Bestanden-CP, Warnungen (`knoten`). | von `PlanerSeite` | Service |
| `PlanerKnoten`        | Ein Baumknoten (Wurzel, Anerkannt, Nicht eingeplant, Semester) als Record.     | gebaut von `PlanerService` | Record, DTO |
| `KalenderService`     | Einträge anlegen, ändern (auch Art-Wechsel), löschen, auflisten; `termineImZeitraum` macht aus Einträgen konkrete Vorkommen; `semesterOptionen` liefert die Semester mit Datum. | von `KalenderAnsicht`, `KalenderFormular` |
| `KalenderEingabe`     | Alle Formularwerte als Record; `typ()` ergibt sich aus Art und Haken „Wöchentlich“. | von UI an `KalenderService` |
| `EintragZeile`        | Ein Eintrag als Datenzeile für die Tabelle „Einträge“ (fertige Texte). | gebaut von `KalenderService` |
| `KalenderTermin`      | Ein Vorkommen an einem Datum (Beginn, Ende, Art, Titel, Modul, Ort). | gebaut von `KalenderService` |
| `SemesterDatum`       | Ein Semester mit Nummer, WiSe/SoSe und Datumsgrenzen (aus dem Kalendersemester von „heute“). | von `KalenderService` |
| `AufgabenTeile`       | Zerlegt eine Aufgabe in Puzzle-Teile START/ENDE (oder EINZEL) und ordnet sie nach Tag und Uhrzeit. | von `KalenderLayout`, UI |
| `AufgabenAnzeige`     | Begrenzt die Teile je Tag (Woche 2, Tag 8) und liefert die versteckten für „+n“. | von `KalenderZeitansicht` |
| `KalenderLayout`      | Monatsraster und Zeilenvergabe: Jedes Element bekommt die oberste freie Zeile (3 Zeilen, Rest „+n weitere“). | von `KalenderMonatsansicht` |
| `TagesLayout`         | Ordnet feste Termine und Marker nebeneinander, wenn sie sich überlappen. | von `KalenderZeitansicht` |
| `KalenderText`        | Alle Kalendertexte (Zeit, Info-Zeile, Tooltip) an einer Stelle. | von UI-Klassen |
| `KalenderNavigation`  | Ansicht (Tag, Woche, Monat), Vor/Zurück, Titel („KW 42 · 12.10. – 18.10.2026“), Grenzen 2000 bis 2100. | von `KalenderKopf` |
| `FehlversuchService`  | Trägt Ergebnisse am geplanten Versuch ein und berechnet Warnungen. | von `ModulService`                            | Service     |
| `StatistikService`    | Rechnet CP, Notenschnitt und Fortschritt aus, auch pro Modulbereich. `statistikVon(id)` lädt das Profil in einer readOnly-Transaktion. | von `PlanerSeite` | Service, Transaktion |
| `ModulZeile`          | Ein Modul als einfache Datenzeile für die UI (mit sortierter Liste `geplanteSemester`, `hatKommentar`, `nachtragbareFehlversuche` und `haertefallHinweis`). | gebaut von `ModulService`                 | Record, DTO |
| `VersuchZeile`        | Ein Versuch als einfache Datenzeile für die UI (mit `ergebnisAenderbar`, `warnungen`, `aenderungsvermerk`, `zuruecksetzenSperre`, `terminNr` und Klausurtermin `datum`, `uhrzeit`, `ort`). | gebaut von `ModulService.versuche`             | Record, DTO |
| `PlanerZeile`         | Ein Versuch in einem Semester für die Planer-Tabelle: Modul, versuchId, Ergebnis, Note, „x von y · n. Termin“, Warnstufe, Warnungen (⚠ n). | gebaut von `ModulService.versucheImSemester` | Record, DTO |
| `ErgebnisFolgen`      | Folgen eines Ergebnisses: Semester auf „Nicht bestanden“, gelöschte Versuche (als `VersuchZeile`, auch mit Ergebnis), letzter Versuch, Modul danach. | von `ModulService` (auch als Vorschau) | Record |
| `Statistik`           | Ergebnis der Statistik: CP (gesamt und `modulCp` aus Modulen), Schnitt, Fortschritt, Gesamt-CP, `eingeplanteCpJeSemester`, Liste `BereichStatistik`, `hatDaten`. | gebaut von `StatistikService` | Record |
| `BereichStatistik`    | Ein Bereich: Id, Name, `modulCp`, erreichte CP, Mindest-CP, Prozent, bestandene Module, Modulvorgaben, erfüllt. | Teil von `Statistik` | Record |
| `Versuchsinfo`        | Welcher Versuch ansteht und ob gewarnt wird.                  | gebaut von `FehlversuchService`                | Record      |
| `Warnstufe`           | KEINE, LETZTER_VERSUCH oder AUFGEBRAUCHT.                     | Teil von `Versuchsinfo`                        | Enum        |

### `ui` – Oberfläche

| Datei                  | Aufgabe in einem Satz                                        | Wer ruft wen?                         | Merkwort        |
|------------------------|--------------------------------------------------------------|---------------------------------------|-----------------|
| `StudienplanerFx`      | Hauptfenster; tauscht die Mitte aus (Navigation).            | startet Spring, holt Services         | Bean, Lambda    |
| `Navigationsleiste`    | Leiste oben mit „Zurück zum Menü“ und dem Profilnamen als Dropdown („Profil bearbeiten“, „Profil wechseln“).             | von `StudienplanerFx`                 | Runnable        |
| `ProfilAuswahl`        | Startseite: Tabelle „Meine Profile“ (Spalte „Semester 1 (WiSe)“, „CP erreicht“ = Gesamtwert aus der Statistik), öffnen, neu, roter Knopf „Profil löschen“ unten rechts; pro Zeile ✎ Bearbeiten und ✕ Löschen. | ruft `StudiengangService`             | Consumer, Binding |
| `ProfilFormular`       | Formular für ein Profil, Modus „Neu“ oder „Bearbeiten“; 1. Fachsemester per RadioButtons; „Dein Name“ (optional); „Bereits erreichte CP“ mit grauem Hilfetext, beim Bearbeiten zusätzlich „Aus Modulen: … · Gesamt: …“ aus der Statistik. | ruft `StudiengangService`             | Consumer        |
| `ProfilMenue`          | Menü eines Profils mit Kurzinfo („Semester 1 (WiSe)“, erreichte CP aus der Statistik) , Begrüßung „Hallo <Name>!“ bzw. „Willkommen im Studienplaner“ und Kacheln; letzte Kachel „Profil wechseln“. | von `StudienplanerFx`                 | Runnable        |
| `ModulbereichAnsicht`  | Tabelle der Bereiche mit „Neuer Modulbereich“, ✎/✕ und „CP erreicht“ (Gesamtwert); Warnspalte links (Pflichtbereich ohne alle Module), im Formular Checkbox „Pflichtbereich (alle Module müssen angelegt sein)“ und Checkbox „Bereits erreichte CP angeben“ (Feld nur mit Haken, sonst 0; beim Bearbeiten bei Wert > 0 gesetzt) und Übersicht; das Formular ersetzt die Tabelle (Muster wie `ModulAnsicht`); Speichern, Abbrechen und Löschen führen zurück. | ruft `ModulbereichService`            | Binding, Listener |
| `ModulAnsicht`         | Tabelle aller Module mit ✎/✕, Spalte „Semester“ (alle eingeplanten Semester, Tooltip ausgeschrieben), Spalte „Note“ (nach Zahl sortiert, leer wenn nicht bestanden), Spalte „Versuch“ (bei bestanden nur die Nummer, Tooltip „Bestanden im n. Versuch“) und Spalte „Semester“ („3. Semester (WiSe)“ oder „–“), Doppelklick öffnet `VersuchAnsicht`; Formular „Neues Modul“ bzw. „Modul bearbeiten“ (Bereich Pflicht, SoSe/WiSe; nachgetragen mit Note nur beim Anlegen; Regelsemester ausgeblendet). | ruft `ModulService`, `ModulbereichService` | Record, Binding, Listener |
| `VersuchAnsicht`       | Versuche eines Moduls (aus Modulseite oder Planer): Tabelle mit „⚠ n“-Spalte, Knopfzeile Einplanen, Bestanden, Fehlversuch, Auf geplant zurücksetzen (immer aktiv bei gewähltem Versuch, sonst ausgegraut mit Grund-Tooltip über `GrundKnopf`), „Früheren Fehlversuch eintragen“ in eigener Zeile; Versuchsformular für jeden Versuch (Ergebnis Geplant/Nicht bestanden/Bestanden, Note, Semester nur passende freie, Kommentar, Löschen); Rückfrage mit Liste der gelöschten Versuche; Callback `onGeaendert` nach jeder Änderung. | ruft `ModulService` | Enum, Listener |
| `Notenformat`          | Noten anzeigen („4,0“, immer Komma; `ergebnisAnzeige` für die Planer-Spalte „Ergebnis“: Note, „B“, „Nicht bestanden“, „Geplant“; `ergebnisAnzeigeLang` für Rückfragen: „Bestanden 2,0“; `anzeige(bestanden, note)` ergibt „1,7“, „B“ oder leer), Hinweis „leer = unbenotet bestanden“ und Tooltip für Notenfelder (eingerichtet über `Formularbausteine.notenfeldEinrichten`) und einlesen („1,7“ oder „1.7“, leer = null); ohne JavaFX. | von `ModulAnsicht`, `VersuchAnsicht` | static |
| `PlanerSeite`          | Planer: Auswahl „Aktuelles Semester“, Semesterbaum als `TreeTableView` (Spalten Warnungen „⚠ n“, Name, Eingeplant, Bestanden; Daten von `PlanerService`), Mitte mit der Semestertabelle (alle Versuche des Semesters, ✎ Versuchsseite, ↔ nur bei eingeplanten, ✕ entfernt jeden Versuch mit Rückfrage), „Anerkannt“ und „Nicht eingeplant“; Einplanen mit passenden Modulen (`einplanbareModule`); Abschnitt „Modul einplanen“ (Modul, Termin, Einplanen) über der Semestertabelle; rechts `PlanerStatistik`. Lädt nach jeder Änderung auf der Versuchsseite sofort Baum und Statistik neu (`nachAenderungAktualisieren`). | ruft `ModulService`, `PlanerService`, `StatistikService` | Enum, Record, Listener |
| `PlanerStatistik`      | Rechter Bereich im Planer (ScrollPane, 220 px): Gesamtfortschritt (Balken, „x von y CP“), „Ø Note“ oder „–“, pro Modulbereich Balken, „x von y CP“, ✓ und ggf. „x von y Modulen“, gewähltes Semester. Rechnet nichts, zeigt nur das DTO. Ohne Module und Bereiche: „Noch keine Daten.“ | von `PlanerSeite` | ScrollPane, ProgressBar |
| `KlausurAnsicht`       | Klausurübersicht (Kachel im Profilmenü): Tabelle mit einer Zeile pro Modul, „Nächste Klausur“, Checkbox für vergangene Termine, Knöpfe „Termin bearbeiten“ und „Versuche des Moduls“ (gesperrt ohne Auswahl), ✎/✕; das Formular ersetzt die Liste. | ruft `KlausurService`, `ModulService` | Record, Listener |
| `KlausurFormular`      | Formular „Klausurtermin“ für einen Versuch: Datum, Checkbox „Uhrzeit angeben“ mit Maske HH:mm, Ort, Speichern, Abbrechen, „Termin entfernen“; auch von der Versuchsseite aus erreichbar. | von `KlausurAnsicht`, `VersuchAnsicht` | Consumer |
| `Datumsformat`         | Datum (dd.MM.yyyy), Uhrzeit (HH:mm), Wochentag („Mo“) anzeigen und einlesen; ohne JavaFX. | von den Klausur-Ansichten, `VersuchAnsicht` | static |
| `KalenderAnsicht`      | Kalenderseite: Formular links, Mitte mit Tag/Woche/Monat/Einträge, rechts Tagesliste im Monat. | ruft `KalenderService` |
| `KalenderFormular`     | Formular „Eintrag“ (Art, Titel, Modul, Ort, Zeiten, Haken „Wöchentlich“, „Verfügbar ab“). | ruft `KalenderService` |
| `KalenderKopf`         | Titel, Vor/Zurück und „Heute“ über der Ansicht. | nutzt `KalenderNavigation` |
| `KalenderMonatsansicht`| Monatsraster: Kacheln mit Tageszahl, Balken, Chips, „+n weitere“. | nutzt `KalenderLayout` |
| `KalenderZeitansicht`  | Woche und Tag: Aufgabenbereich oben, Zeitraster (24 h ohne Scrollen) mit Blöcken und Markern. | nutzt `TagesLayout`, `AufgabenAnzeige` |
| `KalenderTagesliste`   | Liste der Einträge des gewählten Tages (rechts im Monat). | ruft `KalenderService` |
| `AufgabenTeil`         | Zeichnet ein Puzzle-Teil (Pfeil, Kerbe) mit Titel und Zeit. | von Monat und Zeitansicht |
| `AufgabenPopup`        | Popup mit Aufgabenkarten für „+n“ und für den Marker-Hover. | von Monat und Zeitansicht |
| `VorkommenAuswahl`     | Hover und Auswahl eines Vorkommens: beide Teile leuchten gemeinsam. | von allen Kalenderansichten |
| `PlatzhalterSeite`     | Einfache Seite „kommt später“ (derzeit nicht benutzt).       | –                                     | –               |
| `Formularbausteine`    | Gemeinsame Teile: Formularraster mit fester Beschriftungsbreite, Zahlenfelder ohne Pfeile (`zahlenFeld`, `zahl`, `zahlOderNull`), Uhrzeit-Maske (`uhrzeitFeldEinrichten`), Warnspalte „⚠ n“ mit Kopfsymbol (`warnKopf`) und Warnzeile, Spaltenbreiten (`spaltenBreiten`), Leerklick löscht Auswahl (`auswahlBeiLeerklickLoeschen`), Auswahl „Termin“ (`terminAuswahlFuellen`), `GrundKnopf` (gesperrter Knopf mit Tooltip), `semesterWaehlen` (Dialog), Spalten, Aktionsspalte (`TabellenAktion`), Auswahlliste, Knopfzeile für Formulare, Sicherheitsabfrage, Ein-/Ausblenden. | von allen Formularen | static |

### `test` – automatische Tests

| Datei                     | Was wird geprüft?                                         | Art                   |
|---------------------------|-----------------------------------------------------------|-----------------------|
| `ModulTest`               | Status, Note, Fehlversuche aus den Versuchen berechnet.   | ohne Spring           |
| `StudiengangTest`         | WiSe/SoSe jedes Semesters aus dem 1. Fachsemester.       | ohne Spring           |
| `SemesterlageTest`        | Die 4 Kombinationen der Ankreuzfelder.                    | ohne Spring           |
| `VersuchPersistenzTest`   | Versuche speichern, sortieren, mitlöschen.                | mit Datenbank         |
| `RepositoryTest`          | Profil, Bereich, Module speichern und sortiert laden.     | mit Datenbank         |
| `StudiengangServiceTest`  | Profil anlegen, ändern, löschen, Regeln.                  | mit Datenbank         |
| `ModulbereichServiceTest` | Bereiche anlegen, ändern, löschen, Regeln.                | mit Datenbank         |
| `ModulServiceTest`        | Module anlegen, ändern, löschen; einplanen, ausplanen, Ergebnisse, nachtragen; Ergebnis jedes Versuchs ändern (mit Folgen), zurücksetzen, Auswahllisten, Versuch löschen. | mit Datenbank         |
| `FehlversuchServiceTest`  | Ergebnis am geplanten Versuch, Sperren nach 4 Versuchen.  | ohne Spring           |
| `StatistikServiceTest`    | CP-Regel (Startwert + alle bestandenen Module), Notenschnitt, Modulbereiche (CP, Anzahl, erfüllt), leeres Profil. | ohne Spring           |
| `KlausurServiceTest`      | Termine setzen und entfernen (Regeln), Klausurübersicht (eine Zeile pro Modul, Sortierung, Hinweise, Ergebnis-Versuche), Resttage-Texte, Warnfall 7; mit fester Uhr. | mit Datenbank         |
| `TerminNrTest`            | 1. und 2. Termin: `freieTermine`, Einplanen, Ergebnis-Folgen, Versuch Nr., Termin ändern, Verschieben, Versuchszähler, Klausurübersicht. | mit Datenbank         |
| `NotenformatTest`         | Noten formatieren (auch `ergebnisAnzeigeLang`) und einlesen, Fehlermeldung bei Text. | ohne Spring           |
| `KalenderServiceTest`     | Einträge anlegen/ändern/löschen, Regeln, Vorkommen im Zeitraum, Semester. | mit Datenbank |
| `KalenderLayoutTest`      | Monatsraster und Zeilenvergabe (Balken, Chips, Überlauf). | ohne Spring |
| `AufgabenTeileTest`       | Zerlegung in START/ENDE, Sortierung. | ohne Spring |
| `AufgabenAnzeigeTest`     | Begrenzung und versteckte Teile. | ohne Spring |
| `TagesLayoutTest`         | Blöcke und Marker nebeneinander. | ohne Spring |
| `KalenderNavigationTest`  | Verschieben, Titel, Grenzen. | ohne Spring |
| `KalenderTextTest`        | Zeit- und Info-Texte. | ohne Spring |

„Mit Datenbank“ heißt: `@DataJpaTest`, eine leere Datenbank im Arbeitsspeicher.
Der Ordner `data/` wird dabei nie angefasst.

---

## 3. Der Weg eines Klicks: „Modulbereich speichern“

1. Der Knopf `speichernKnopf` in `ModulbereichAnsicht` wird geklickt.
   Hinterlegt ist ein Lambda: `event -> speichern()`.
2. `ModulbereichAnsicht.speichern()` liest die Felder.
   Zahlen kommen über `Formularbausteine.zahl(...)` und `optionaleZahl(...)`.
3. Weil `bearbeiteteId` leer ist, ruft sie
   `ModulbereichService.modulbereichAnlegen(studiengangId, ...)` auf.
4. `@Transactional` startet eine Transaktion (alles oder nichts).
5. `studiengangLaden(id)` holt das Profil über `StudiengangRepository.findById(...)`.
   Die Datenbank führt ein `SELECT` aus.
6. `pruefen(...)` prüft alle Regeln.
   Dabei werden die Bereiche des Profils nachgeladen (LAZY, `getModulbereiche()`).
7. Alles gültig: `new Modulbereich(...)`, dann `studiengang.addModulbereich(...)`.
8. `ModulbereichRepository.save(...)` schreibt den Bereich (`INSERT`).
   Danach hat er eine Id.
9. Die Methode endet, die Transaktion wird abgeschlossen (`COMMIT`).
10. Zurück in `ModulbereichAnsicht`: grüne Meldung, `zuruecksetzen()`,
    dann `tabelleAktualisieren()`.
11. `tabelleAktualisieren()` ruft `ModulbereichService.modulbereicheVon(...)` auf.
    Tabelle, Infozeile und Spalte „Modulanzahl“ werden neu gefüllt.

Fehlerfall: `pruefen(...)` wirft eine `IllegalArgumentException`.
Die Transaktion wird zurückgerollt, nichts wird gespeichert.
`speichern()` fängt den Fehler und zeigt die Meldung rot an.

### Weg zur Versuchsseite (Doppelklick auf ein Modul)

1. `ModulAnsicht` hat eine RowFactory. Ein Doppelklick ruft `versucheOeffnen(zeile)` auf.
2. Tabelle und Formular werden ausgeblendet, eine neue `VersuchAnsicht` wird eingefügt.
3. `VersuchAnsicht` zeigt die Kopfzeile aus der `ModulZeile` und lädt die Versuche
   über `ModulService.versuche(modulId)` (Liste von `VersuchZeile`).
4. Eine Aktion (z. B. „Bestanden eintragen“) ruft eine Methode des `ModulService` auf.
   Sie gibt eine neue `ModulZeile` zurück; damit werden Kopfzeile und Tabelle erneuert.
5. „Zurück zu den Modulen“ ruft `ModulAnsicht.versucheSchliessen()` auf:
   Versuchsseite entfernen, Modultabelle neu laden (Status, Versuch, Kommentar-✓).
6. „Modul bearbeiten“ ruft `ModulAnsicht.modulAusVersuchenBearbeiten(zeile)` auf: dasselbe
   Formular wie ✎ in der Tabelle. Nach Speichern oder Abbrechen öffnet
   `formularBeenden(...)` wieder die Versuchsseite, mit der neuen `ModulZeile`.

### Kalender: Zusammenspiel der Schichten

1. `KalenderFormular` sammelt die Eingaben in einer `KalenderEingabe` und ruft `KalenderService`.
2. Der Service prüft die Regeln (Art, Pflichtfelder, Zeiten) und speichert über `KalendereintragRepository`.
3. Zum Anzeigen holt die UI `KalenderTermin`-Listen (`termineImZeitraum`). Der Service rechnet wöchentliche
   Aufgaben auf konkrete Daten um.
4. Reine Logik ohne JavaFX (`KalenderLayout`, `TagesLayout`, `AufgabenTeile`, `AufgabenAnzeige`,
   `KalenderNavigation`, `KalenderText`) entscheidet, WO etwas steht. Sie ist mit Unit-Tests abgedeckt.
5. Die UI-Klassen zeichnen nur, was diese Logik liefert (Kacheln, Balken, Teile, Marker) und rufen nur Services.

### Bedienregeln (für alle Bildschirme)

| Regel                              | Umsetzung                                     |
|------------------------------------|-----------------------------------------------|
| ✎ und ✕ rechts in jeder Tabelle    | `Formularbausteine.aktionsSpalte`             |
| Formulare: Speichern, Abbrechen,   | `Formularbausteine.formularKnoepfe`; jede     |
| rot „<Objekt> löschen“             | Ansicht baut die Zeile in `setzeModus` bzw.   |
| (nur beim Bearbeiten)              | `oeffneFormular` neu                          |
| Löschen nur nach Rückfrage, eine   | `profilLoeschenMitRueckfrage`,                |
| Methode für ✕ und Knopf            | `bereichLoeschen`, `modulLoeschenMitRueckfrage`, |
|                                    | `versuchLoeschenMitRueckfrage`                |
| Doppelklick: tiefere Ebene, sonst  | RowFactory in jeder Ansicht, mit              |
| bearbeiten                         | `!zeile.isEmpty()`                            |
| Klick auf ✎/✕ ist kein Zeilenklick | `symbolKnopf` verbraucht MOUSE_CLICKED        |
| Formular ersetzt die Liste; Abbrechen führt immer zur Liste | `zeigeFormular(...)` in jeder Ansicht bzw. `schliesseFormular` |
| Klick auf leeren Raum löscht die Tabellenauswahl | `Formularbausteine.auswahlBeiLeerklickLoeschen` |
| Nur „Name“ und „Kommentar“ wachsen, andere Spalten fest; Aktionsspalte nie verdrängt | `Formularbausteine.spaltenBreiten`, `aktionsSpalte` |
| Warnspalte mit Kopfsymbol ⚠ | `Formularbausteine.warnSpalte`, `warnKopf` |
| Auswahl „Termin“ nie leer und nie ausgegraut (außer ohne Semester) | `Formularbausteine.terminAuswahlFuellen` |
| Mindestfenster 1280 x 650 | `StudienplanerFx.start` |

---

## 4. Wo liegen die Regeln?

| Regel                                              | Datei / Methode                                  |
|----------------------------------------------------|--------------------------------------------------|
| Profil: Name, Abschluss, Zahlenbereiche            | `StudiengangService.pruefen`                     |
| 1. Fachsemester ist WINTER oder SOMMER (nicht BEIDE) | `StudiengangService.pruefen`                   |
| Lage des 1. Fachsemesters ändern nur, wenn alle Versuche mit Semester weiter passen | `StudiengangService.pruefeLagenwechsel` |
| Ungerade Semester = Lage des 1., gerade = andere   | `Studiengang.semesterlage`                       |
| Erreichte CP höchstens Gesamt-CP                   | `StudiengangService.pruefen`                     |
| Gesamt-CP nicht unter Summe der Mindest-CP         | `StudiengangService.profilAendern`               |
| Profil löschen nimmt Bereiche, Module, Versuche mit | Kaskade in `Studiengang` und `Modul`            |
| Bereichsname eindeutig (Groß/Klein egal)           | `ModulbereichService.pruefen`                    |
| Summe der Mindest-CP höchstens Gesamt-CP           | `ModulbereichService.pruefen`                    |
| Mindestanzahl Module höchstens Höchstanzahl        | `ModulbereichService.pruefen`                    |
| Bereich löschen: Module bleiben erhalten           | `ModulbereichService.modulbereichLoeschen`       |
| Modulname eindeutig, CP > 0, Regelsemester leer oder 1 bis 20 | `ModulService.pruefen`                |
| Bereich muss zum selben Profil gehören             | `ModulService.bereichLaden`                      |
| 4 Versuche insgesamt (Standard)                    | `Studiengang.erlaubteVersuche`, übernommen in `FehlversuchService.erstelleModul` |
| Fehlversuche = Anzahl NICHT_BESTANDEN-Versuche     | `Modul.getFehlversuche`                          |
| Status aus den Versuchen (BESTANDEN / NICHT_BESTANDEN / OFFEN) | `Modul.getStatus`                    |
| Note = Note des BESTANDEN-Versuchs                 | `Modul.getNote`                                  |
| Letzter Versuch / Versuche aufgebraucht            | `Modul.isLetzterVersuch`, `Modul.isVersucheAufgebraucht` |
| Ergebnis für den GEWÄHLTEN eingeplanten Versuch: frühere eingeplante werden „Nicht bestanden“, bei Bestanden alle späteren Versuche gelöscht (auch mit Ergebnis, ohne Semester bleiben) | `ModulService.fehlversuchEintragen`, `bestandenEintragen`, `ergebnisFolgen` |
| Einplanen nur, wenn nicht bestanden und nicht aufgebraucht | `FehlversuchService.pruefeWeitererVersuchMoeglich` |
| Mehrfach einplanen: verschiedene Semester (R1), höchstens so viele wie Versuche frei (R2) | `ModulService.einplanen` |
| Neues Semester nach dem letzten Versuch MIT ERGEBNIS (eingeplante zählen nicht) | `ModulService.pruefeSemester`                    |
| Nur-SoSe/-WiSe-Modul nur in passendes Semester (Einplanen, Verschieben) | `ModulService.pruefeSemesterlage` |
| Ausplanen/Verschieben wirkt auf den Versuch in einem bestimmten Semester (R5) | `ModulService.ausplanen`, `planungVerschieben` |
| Versuchsnummer = Position in der Versuchsliste (Planer pro Semester) | `ModulService.versucheImSemester` |
| Semester eines Versuchs ändern: eingeplant wie Verschieben, sonst optional, Lage, nicht belegt | `ModulService.versuchSemesterAendern` |
| „Nicht eingeplant“: nicht bestanden, ohne Einplanung, nicht aufgebraucht | `ModulService.nichtEingeplant` |
| Eingeplante CP je Semester (Modul zählt in jedem seiner Semester) | `StatistikService.berechne` |
| Nachtragen: pro Aufruf ein Fehlversuch, Semester optional (Lage, nicht belegt), bis zur erlaubten Versuchszahl | `ModulService.fehlversuchNachtragen` |
| Warnungen ⚠ (geplant in vergangenem Semester, Ergebnis in künftigem Semester, bestanden aber noch eingeplant, alle Versuche verbraucht) | `ModulService.warnung` |
| Nach jeder Aktion neu laden, Auswahl auf den nächsten eingeplanten Versuch | `VersuchAnsicht.nachAktionNeuLaden` |
| Nachgetragenes Modul: 1 BESTANDEN-Versuch ohne Semester, Note optional (leer = B) | `ModulService.modulAnlegen`, `pruefeNoteZumNachtragen` |
| Note beim Anlegen nur bei nachgetragenen Modulen, dort optional (leer = B) | `ModulService.pruefeNoteZumNachtragen`           |
| „B“ = BESTANDEN ohne Note; Note überall optional, 1,0–4,0 nur wenn angegeben | `FehlversuchService.pruefeOptionaleNote` |
| Änderungsvermerk mit „B“ („Note von 1,7 auf B geändert“, „… auf Bestanden (B) geändert“) | `ModulService.noteAlsText` |
| Haken „nachgetragen“ nach dem Anlegen fest         | `ModulService.modulAendern`                      |
| Bestanden eintragen nur bei nicht bestandenem Modul | `FehlversuchService.markiereBestanden`          |
| Kommentar optional, höchstens 500 Zeichen          | `ModulService.bereinigterKommentar`, `Versuch.MAX_KOMMENTAR_LAENGE` |
| Note korrigieren nur bei BESTANDEN, nicht gleich   | `ModulService.noteKorrigieren`                   |
| Note 1,0 bis 4,0 (Bestehen und Korrektur)          | `FehlversuchService.pruefeNote`                  |
| Korrektur-Vermerk oben im Kommentar                | `ModulService.noteKorrigieren`                   |
| Kommentar nur an Versuchen des eigenen Moduls      | `ModulService.kommentarAendern`                  |
| Kein Fehlversuch nach „bestanden“ oder Ende        | `FehlversuchService.registriereFehlversuch`      |
| Note beim Bestehen eintragen                       | `FehlversuchService.markiereBestanden`           |
| „Versuch Nr.“ höchstens Anzahl erlaubter Versuche  | `FehlversuchService.versuchsInfo`                |
| Text „Versuch 2 von 4“ / bei bestanden die Nummer | `ModulService.versuchText`                       |
| Erreichte CP = Startwert + ALLE bestandenen Module (auch nachgetragene) | `StatistikService.berechne` |
| Notenschnitt nur aus Modulen MIT Note (B zählt zu den CP, nicht zum Schnitt), nach CP gewichtet, exakt (BigDecimal), zwei Stellen, weitere ohne Rundung gestrichen (`NOTEN_RUNDUNG` = DOWN; PO § 15 Abs. 3 Satz 3; FSB WI noch nicht geprüft) | `StatistikService.notenschnitt` |
| Spalte „Versuch“ bei bestanden: Nummer des bestandenen Versuchs (Fehlversuche + 1) | `ModulService.versuchText` |
| Bereich: Startwert + alle bestandenen Module darin; erfüllt = Mindest-CP und ggf. Mindestanzahl Module | `StatistikService.berechneBereich` |
| Kommentar beim Anlegen nur bei nachgetragenen Modulen, max. 500 Zeichen | `ModulService.modulAnlegen` |
| Änderungsvermerk: nur der neueste, eigenes Feld; Kommentar bleibt Nutzertext | `ModulService.noteKorrigieren`, `ergebnisAendern` |
| Fehlversuche nachtragen bis zur erlaubten Versuchszahl (minus vorhandene Fehlversuche und alle eingeplanten Versuche) | `ModulService.nachtragbareFehlversuche` |
| Aktuelles Semester setzen: gleiche Grenze wie beim Profil | `StudiengangService.pruefeAktuellesSemester` |
| Nutzername: optional, max. 50 Zeichen, strip, leer = null | `StudiengangService.bereinigterNutzerName` |
| Härtefall-Hinweis, wenn alle Versuche aufgebraucht sind | `ModulService.haertefallHinweis` → `ModulZeile` |
| 1. und 2. Termin je Modul und Semester: wählbare Termine (kein Versuch: 1 und 2; nur 1. GEPLANT/NICHT_BESTANDEN: 2; nur 2. GEPLANT: 1; sonst keiner) | `ModulService.freieTermine`, `pruefeTermin` |
| Versuch Nr. und „früher/später“ nach (Semester, Termin) | `ModulService.VERSUCH_REIHENFOLGE`, `vorher` |
| Termin 1 <-> 2 im selben Semester ändern, wenn der Zieltermin frei ist | `ModulService.versuchTerminAendern` |
| Klausurtermin: Datum Pflicht bei Uhrzeit/Ort, 2000 bis 2100, Ort höchstens 100, alles leer = entfernen | `KlausurService.terminSetzen` |
| Klausurübersicht: ein relevanter Versuch pro Modul, Hinweise auf weitere, Sortierung | `KlausurService.klausurUebersicht` |
| Warnfall 7: Prüfungstermin vorbei, kein Ergebnis | `ModulService.warnungen` |
| Resttage-Text (heute, morgen, in n Tagen, gestern, vor n Tagen, kein Termin) | `KlausurService.resttageText` |
| Ankreuzfelder → WiSe / SoSe / beide                | `Semesterlage.ausAuswahl`                        |
| Löschen nur nach Bestätigung, Standard „Abbrechen“ | `Formularbausteine.bestaetigen`                  |
| Neues Modul in der UI nur mit Bereich (im Service optional) | `ModulAnsicht.speichern`                |
| Ergebnis-Knöpfe nur bei eingeplantem, offenem Modul | `VersuchAnsicht.knoepfeAnpassen`                |
| Einplanen/Verschieben: WiSe/SoSe, nach dem letzten Versuch mit Ergebnis, nicht bestanden, nicht aufgebraucht | `ModulService.einplanen`, `planungVerschieben` |
| Rausnehmen entfernt nur den Versuch im gewählten Semester | `ModulService.ausplanen` |
| Ergebnis ändern: jeder Versuch mit Ergebnis, nicht nachgetragen; BESTANDEN mit optionaler Note (leer = B) löscht spätere Versuche, NICHT_BESTANDEN lässt sie stehen; frühere eingeplante werden „Nicht bestanden“ | `ModulService.ergebnisAendern`, `istErgebnisAenderbar` |
| Auf „Geplant“ zurücksetzen: für jeden Versuch mit Ergebnis; ohne Semester wird eines mitgegeben; spätere Ergebnisse erzeugen nur Warnungen | `ModulService.ergebnisZuruecksetzen`, `zuruecksetzenSperre` |
| Pflichtbereich: angelegte CP (alle Module + Startwert) unter den Mindest-CP → Warnung | `StatistikService.berechneBereich` |
| Warnungen als Liste, Fälle 1, 2, 4, 5, 6, 7 | `ModulService.warnungen` |
| Baumknoten: Summen und Warnungen | `PlanerService.knoten` |
| Auswahllisten zeigen nur, was die Aktion annehmen würde (gleiche Prüfmethoden) | `ModulService.einplanbareModule`, `einplanbareSemester`, `semesterFuerVersuch`, `nachtragbareSemester` |
| Versuch löschen: erlaubt (GEPLANT wirkt wie Rausnehmen); nur nicht BESTANDEN eines nachgetragenen Moduls | `ModulService.versuchLoeschen`, `versuchEntfernen` |
| Noten in der UI immer mit Komma, Eingabe mit Komma oder Punkt | `Notenformat`                    |
| Rückfrage vor dem letzten Fehlversuch (Warnstufe aus `ModulZeile`) | `VersuchAnsicht.ausfuehren`     |
| „nachgetragen“ und Note nur beim Anlegen, nicht beim Bearbeiten | `ModulAnsicht.setzeModus`, `ModulService.modulAendern` |

---

## 5. Mini-Glossar

| Begriff       | Was es ist                                                         | Beispiel aus dem Projekt                                        |
|---------------|--------------------------------------------------------------------|-----------------------------------------------------------------|
| Entity        | Eine Klasse mit `@Entity`, deren Objekte als Zeilen in einer Datenbanktabelle gespeichert werden. | `Modul` wird in der Tabelle `MODUL` gespeichert. |
| Repository    | Ein Interface, über das Entities gelesen, gespeichert und gelöscht werden. | `ModulRepository.findById(id)` lädt ein Modul.         |
| Service       | Eine Klasse mit `@Service`, in der die Regeln stehen.              | `ModulService.modulAnlegen(...)` prüft und speichert ein Modul. |
| Transaktion   | Mehrere Datenbankschritte, die nur gemeinsam übernommen werden: bei einem Fehler wird alles zurückgenommen. | `@Transactional` an `ModulbereichService.modulbereichAnlegen`. |
| LAZY          | Verknüpfte Daten werden erst beim ersten Zugriff aus der Datenbank geladen. | `studiengang.getModule()` lädt die Module erst bei diesem Aufruf. |
| Kaskade       | Speichern oder Löschen wird automatisch an verknüpfte Objekte weitergegeben. | `profilLoeschen` löscht auch Bereiche, Module und Versuche. |
| Enum          | Ein Typ mit einer festen Liste erlaubter Werte.                    | `Abschluss` hat nur BACHELOR und MASTER.                        |
| Record        | Eine Klasse nur für Daten, deren Werte nach dem Erzeugen nicht mehr geändert werden. | `Statistik` enthält die berechneten Werte für den Planer.   |
| Lambda        | Ein Stück Code ohne Namen, das als Wert an eine Methode übergeben wird. | `speichernKnopf.setOnAction(event -> speichern())`.        |
| Bean / Spring | Ein Objekt, das Spring selbst erzeugt und an andere Klassen übergibt. | `spring.getBean(ModulbereichService.class)` in `StudienplanerFx`. |
| DTO           | Ein Objekt, das nur Daten zwischen zwei Schichten transportiert, ohne Logik. | `ModulZeile` bringt die Daten eines Moduls zur UI.  |
| Binding       | Eine Verknüpfung, durch die ein Wert automatisch einem anderen Wert folgt. | „Profil öffnen“ ist gesperrt, solange keine Zeile gewählt ist. |

---


| Was                   | Wo / Wirkung                                                  |
|-----------------------|---------------------------------------------------------------|
| Git-Hooks             | `.git/hooks/post-commit`, `post-checkout`: Graph lokal neu    |

Token (zuletzt ca. 71.000).

---

## 6. Wie starte ich die App, wie die Tests?

| Was              | So geht's                                                                 |
|------------------|---------------------------------------------------------------------------|
| App starten      | In IntelliJ `Launcher.java` öffnen und auf den grünen Pfeil klicken.      |
| Alle Tests       | Im Terminal `mvn test` (oder in IntelliJ: Maven → Lifecycle → test).      |
| Einen Test       | In IntelliJ die Testdatei öffnen und auf den grünen Pfeil neben der Klasse klicken. |
