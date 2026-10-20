# Projektübersicht Studienplaner

Stand: nach Block 4c (Klausuren im Kalender, Notenspiegel und Statistik, Menü-Dashboard), 573 Tests, alle grün.
Diese Datei erklärt in einfachen Sätzen, wie das Programm aufgebaut ist. Sie ist zum Nachschlagen und zum Erklären im
Vorstellungsgespräch gedacht.

---

## 1. Die vier Schichten

| Schicht      | Aufgabe in einem Satz                                         | Beispiel aus diesem Projekt                                   |
|--------------|---------------------------------------------------------------|---------------------------------------------------------------|
| `model`      | Beschreibt, welche Daten es gibt und wie sie verknüpft sind.  | `Versuch` hat Semester, Ergebnis, Note, Prüfungsdatum.        |
| `repository` | Liest und schreibt Daten in der Datenbank (Spring baut den Code). | `ModulRepository` lädt die Module eines Profils.          |
| `service`    | Prüft die Regeln und entscheidet, was gespeichert wird.       | `KlausurService.terminSetzen` lehnt ein Datum außerhalb der Prüfungsphase ab. |
| `ui`         | Zeigt Fenster, nimmt Eingaben an, prüft keine Regeln.         | `VersuchFormular` liest die Felder und ruft den Service.      |

Zwei Grundregeln:
- Die `ui` spricht nur mit `service`, nie direkt mit `repository`.
- Reine Logik ohne JavaFX (Layout, Zustände, Texte, Freigaben) steht in eigenen Klassen und ist mit Unit-Tests abgedeckt.
  Beispiel: `FormularSchritte` entscheidet, welche Felder frei sind; das Formular schaltet sie nur ein oder aus.

---

## 2. Die Klassen pro Paket

### Start
| Datei                      | Aufgabe                                                                 |
|----------------------------|-------------------------------------------------------------------------|
| `Launcher`                 | Startet das Programm (grüner Pfeil in IntelliJ).                        |
| `StudienplanerApplication` | Sagt Spring, wo es suchen soll; liefert die `Clock` (Uhr für „heute“).  |

### `model` (Entities und Enums)
| Datei                          | Aufgabe                                                                |
|--------------------------------|------------------------------------------------------------------------|
| `Studiengang`                  | Ein Profil: Abschluss, aktuelles Semester, Startwert der CP, Lage des 1. Semesters (WiSe/SoSe). |
| `Modulbereich`                 | Ein Bereich mit Mindest-CP, optional Pflichtbereich.                   |
| `Modul`                        | Ein Modul mit CP; Status, Note und Fehlversuche werden aus den Versuchen berechnet. |
| `Versuch`                      | Ein Prüfungsversuch: Semester, Termin (1./2.), Ergebnis, Note, Klausurdatum, Uhrzeit, Ort, Notenspiegel, Kommentar. |
| `Kalendereintrag`, `KalenderArt`, `KalenderTyp` | Ein Eintrag im Kalender (Termin, Aufgabe, Frist), seine Arten und Typen. |
| `Abschluss`, `ModulStatus`, `Semesterlage`, `Versuchsergebnis` | Enums mit festen Werten. |

### `service` (Regeln, Berechnungen, Datenzeilen)
| Gruppe | Dateien | Aufgabe |
|--------|---------|---------|
| Profil und Bereiche | `StudiengangService`, `ModulbereichService` | Anlegen, Ändern, Löschen mit allen Eingaberegeln. |
| Module und Versuche | `ModulService`, `FehlversuchService`, `ModulZeile`, `VersuchZeile`, `VersuchDetail`, `PlanerZeile`, `ErgebnisFolgen`, `Versuchsinfo`, `Warnstufe` | Einplanen, Verschieben, Ergebnisse, Nachtragen, Auswahllisten, Sperrgründe, Warnungen. |
| Warnungen | `Warnung`, `WarnFeld` | Eine Warnung mit der Spalte, die sie betrifft (für die Zellmarkierung). |
| Planer und Statistik | `PlanerService`, `PlanerKnoten`, `StatistikService`, `Statistik`, `BereichStatistik` | Semesterbaum, CP, Notenschnitt, Fortschritt. |
| Klausuren | `KlausurService`, `KlausurZeile`, `KlausurGruppen`, `KlausurStatistik`, `SemesterDatum`, `DatumsAnzeige` | Termine setzen, Klausurübersicht in Semestergruppen, Prüfungsphase, Statistik zur Klausur. |
| Notenspiegel | `Notenspiegel` | Reine Rechnung: Top X %, besser als Y %, Durchschnitt, Quote. |
| Kalender | `KalenderService`, `KalenderEingabe`, `EintragZeile`, `KalenderTermin`, `KalenderText` | Einträge verwalten, Vorkommen im Zeitraum (inkl. Klausuren), Texte. |
| Kalender-Logik (ohne Spring) | `KalenderLayout`, `TagesLayout`, `AufgabenTeile`, `AufgabenAnzeige`, `KalenderNavigation`, `TagesZeilen`, `FristDringlichkeit` | Wo etwas im Raster steht, Puzzle-Teile, Dringlichkeit von Fristen, Listen „Mein Tag“ und „Anstehend“. |

### `ui` (JavaFX)
| Gruppe | Dateien | Aufgabe |
|--------|---------|---------|
| Rahmen | `StudienplanerFx`, `Navigationsleiste`, `ProfilAuswahl`, `ProfilFormular`, `ProfilMenue`, `TagesBox` | Hauptfenster, Navigation, Profile, Menü-Dashboard mit „Mein Tag“. |
| Seiten | `ModulbereichAnsicht`, `ModulAnsicht`, `VersuchAnsicht`, `PlanerSeite`, `PlanerStatistik`, `KlausurAnsicht`, `KalenderAnsicht` | Eine Seite je Kachel; sie rufen nur Services. |
| Formulare | `VersuchFormular`, `KalenderFormular` | Das gemeinsame Versuch-Formular (zwei Layouts) und das Eintrags-Formular. |
| Kalender-Teile | `KalenderKopf`, `KalenderMonatsansicht`, `KalenderZeitansicht`, `KalenderTagesliste`, `AufgabenTeil`, `AufgabenPopup`, `VorkommenAuswahl`, `FristEtikett` | Raster, Listen, Puzzle-Teile; Auswahl und Kennzeichnung „bearbeitet“. |
| Bausteine | `Formularbausteine`, `MeldungBox`, `Statusband`, `InfoHinweis`, `RechtesFeld`, `KlausurStatistikFeld`, `Datumsformat`, `Notenformat` | Wiederverwendbare Teile: Spalten, Knöpfe mit Grund-Tooltip, Meldungen, Info-Symbol ⓘ, rechtes Feld. |
| Verhalten | `Leerklick`, `ZellBearbeitung` | Klick ins Leere, Bearbeiten direkt in der Tabelle. |
| Reine Zustandslogik | `BearbeitenZustand`, `FormularAuswahl`, `FormularSchritte` | Wann endet der Bearbeiten-Modus, wann kommt die Rückfrage, welche Felder sind frei. Ohne JavaFX, getestet. |

Die Datei `PlatzhalterSeite` ist ungenutzt und kann gelöscht werden.

---

## 3. Der Weg einer Klausur (Formular → Service → Datenbank → Kalender)

1. Im Planer wählt der Nutzer ein Modul, ein Semester und einen Termin im `VersuchFormular`.
   `FormularSchritte` schaltet danach das Datum frei, und mit einem Datum auch Uhrzeit und Ort.
2. Ein Klick auf „Einplanen“ ruft `speichern()`: Das Formular liest die Felder (`Datumsformat.datumLesen` prüft das Datum
   streng, 31.02. gibt es nicht) und ruft `ModulService.einplanen(...)`.
3. Der Service prüft alle Regeln (`KlausurService.terminPruefen`, Prüfungsphase, Semesterlage, freie Termine). Bei einem Fehler
   wirft er eine `IllegalArgumentException`; die Transaktion wird zurückgerollt, das Formular zeigt die Meldung rot.
4. Sonst legt er einen `Versuch` an und speichert ihn über das Modul (`INSERT`, danach `COMMIT`).
5. Der Planer lädt neu (`ModulService.versucheImSemester`) und zeigt die Zeile; der Service hängt Warnungen (`Warnung`) an.
6. Der Kalender fragt `KalenderService.termineImZeitraum`; dieser nimmt auch die Klausuren aus den Versuchen (Schlüssel
   `klausur-<id>`, 120 Minuten oder ganztägig). Die Monatsansicht zeichnet daraus Chips, `KalenderLayout` entscheidet die Zeile.
7. Ein Doppelklick auf die Klausur im Kalender lädt dasselbe `VersuchFormular` links; `BearbeitenZustand` kennzeichnet den
   Eintrag in Bernstein, bis man aktualisiert, abbricht, löscht oder ins Leere klickt.

### Beispiel pro Schicht
- `model`: `Versuch.setPruefungsdatum(...)` speichert das Datum.
- `repository`: `ModulRepository.findByStudiengangId...` lädt die Module.
- `service`: `KlausurService.pruefeDatumInPhase` lehnt ein Datum außerhalb von 15.01.–31.03. (WiSe) ab.
- `ui`: `VersuchFormular` zeigt nur die Meldung; die Regel kennt es nicht.

### Zusammenspiel im Kalender
`KalenderFormular` sammelt die Eingaben in einer `KalenderEingabe` und ruft `KalenderService`; der prüft und speichert über
`KalendereintragRepository`. Die UI-Klassen zeichnen nur, was die reine Logik liefert.

---

## 4. Wo liegen welche Regeln?

| Thema | Wo |
|-------|----|
| Profil, Bereiche: Namen, Zahlenbereiche, Summen | `StudiengangService.pruefen`, `ModulbereichService.pruefen` |
| 4 Versuche; Status, Note, Fehlversuche aus Versuchen | `Modul`, `FehlversuchService` |
| Einplanen, Verschieben, Semesterlage, 1./2. Termin | `ModulService` (`einplanen`, `planungVerschieben`, `freieTermine`) |
| Ergebnis eintragen/ändern/zurücksetzen mit Folgen | `ModulService` (`ergebnisAendern`, `ergebnisFolgen`, `ergebnisZuruecksetzen`) |
| Auswahllisten und Sperrgründe der Knöpfe | `ModulService` (`einplanbare…`, `einplanenSperre`) |
| Warnungen (Fälle 1, 2, 4–8) mit Spalte | `ModulService.warnungenMitFeld`, `WarnFeld` |
| Pflichtbereich-Warnung, CP, Notenschnitt | `StatistikService` |
| Klausurtermin, Prüfungsphase, Klausurübersicht | `KlausurService`, `SemesterDatum` |
| Notenspiegel und Prozentrang | `Notenspiegel`, `KlausurService.klausurStatistik` |
| Kalendereinträge, Vorkommen, Fristen | `KalenderService`, `FristDringlichkeit` |
| Freigabe der Formularfelder, Bearbeiten-Modus, Rückfrage | `FormularSchritte`, `BearbeitenZustand`, `FormularAuswahl` |
| Streng geprüftes Datum, Uhrzeit-Maske | `Datumsformat` |

### Bedienregeln (für alle Bildschirme, Kurzfassung)
Wichtig: ✎/✕ rechts in jeder Tabelle, Formulare mit Speichern/Abbrechen/
Löschen, Löschen nur nach Rückfrage, Rückfrage „Änderungen speichern?“, Meldungen über `MeldungBox`, Hinweise zu Knöpfen als
Tooltip, Klick ins Leere hebt die Auswahl auf (`Leerklick`).

---

## 5. Tests (573, alle grün)

| Art | Beispiele | Was wird geprüft? |
|-----|-----------|-------------------|
| ohne Spring (reine Logik) | `ModulTest`, `NotenspiegelTest`, `KalenderLayoutTest`, `FristDringlichkeitTest`, `BearbeitenZustandTest`, `FormularSchritteTest`, `DatumStrengTest` | Rechnungen, Layout, Zustände, Datumsprüfung. |
| mit Datenbank (`@DataJpaTest`, Speicher-DB) | `ModulServiceTest`, `KlausurServiceTest`, `TerminNrTest`, `PruefungsphaseTest`, `KalenderServiceTest`, `StatistikServiceTest` | Services mit echten Entities und fester Uhr. |

Der Ordner `data/` wird bei Tests nie angefasst.

---

## 6. Mini-Glossar

| Begriff     | Was es ist                                                        | Beispiel |
|-------------|-------------------------------------------------------------------|----------|
| Entity      | Klasse, deren Objekte als Zeilen in der Datenbank liegen.         | `Modul` |
| Repository  | Interface zum Lesen und Speichern von Entities.                   | `ModulRepository.findById(id)` |
| Service     | Klasse mit den Regeln.                                            | `ModulService.einplanen(...)` |
| Transaktion | Datenbankschritte, die nur gemeinsam gelten; bei Fehler alles zurück. | `@Transactional` |
| LAZY        | Verknüpfte Daten werden erst beim Zugriff geladen (nie in der UI). | `studiengang.getModule()` |
| DTO / Record| Reine Datenzeile zwischen Schichten.                              | `ModulZeile`, `Statistik` |
| Bean        | Objekt, das Spring erzeugt und weitergibt.                        | `Clock` |

---

## 7. Starten und Testen

| Was | So geht's |
|-----|-----------|
| App starten | In IntelliJ `Launcher.java` öffnen, grüner Pfeil. |
| Alle Tests | Im Terminal `mvn test` (Maven liegt im IntelliJ-Ordner). |

