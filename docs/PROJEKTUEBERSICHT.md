# Projektübersicht Studienplaner

Stand: nach Schritt B1 (Entity `Versuch`).
Diese Datei erklärt, wie das Programm aufgebaut ist. Sie ist zum Nachschlagen gedacht.

---

## 1. Die Schichten in einem Satz

Bild: ein Restaurant.

| Schicht      | Im Restaurant | Aufgabe in einem Satz                                          |
|--------------|---------------|----------------------------------------------------------------|
| `ui`         | Gast + Kellner | Zeigt Fenster und nimmt Eingaben an, rechnet aber nichts.     |
| `service`    | Küche         | Prüft die Regeln und entscheidet, was gespeichert wird.        |
| `repository` | Lager         | Holt Daten aus der Datenbank und legt sie dort ab.             |
| `model`      | Zutaten       | Beschreibt, welche Daten es gibt (Profil, Modul, Versuch ...). |

Wichtige Regel: Der Gast geht nie selbst ins Lager.
Die `ui` spricht nur mit `service`, nie direkt mit `repository`.

---

## 2. Die Dateien pro Paket

### Start (`de.studienplaner`)

| Datei                          | Aufgabe in einem Satz                     | Wer ruft wen?                     | Merkwort  |
|--------------------------------|-------------------------------------------|-----------------------------------|-----------|
| `Launcher`                     | Startet das Programm (grüner Pfeil).      | ruft `StudienplanerFx` auf        | main      |
| `StudienplanerApplication`     | Sagt Spring, wo es suchen soll.           | wird von `StudienplanerFx` gestartet | Spring |

### `model` – die Daten

| Datei              | Aufgabe in einem Satz                                     | Wer ruft wen?                          | Merkwort |
|--------------------|-----------------------------------------------------------|----------------------------------------|----------|
| `Studiengang`      | Ein Profil (z. B. „B.Sc. Informatik“) mit Modulen und Bereichen. | wird von allen Services benutzt   | Entity   |
| `Modulbereich`     | Ein Bereich wie „Pflicht“ mit Mindest-CP.                 | gehört zu `Studiengang`                | Entity   |
| `Modul`            | Ein Modul mit CP, Semester, Versuchen und Status.         | gehört zu `Studiengang`, optional zu `Modulbereich` | Entity |
| `Versuch`          | Ein Prüfungsversuch in einem Semester (neu seit B1).      | gehört zu `Modul`; noch von keinem Service benutzt | Entity |
| `Abschluss`        | Bachelor oder Master mit Kürzel („B.Sc.“).                | Feld in `Studiengang`                  | Enum     |
| `ModulStatus`      | OFFEN, BESTANDEN oder NICHT_BESTANDEN.                     | Feld in `Modul`                        | Enum     |
| `Semesterlage`     | Wann ein Modul angeboten wird (WiSe, SoSe, beide).         | Feld in `Modul`; `ausAuswahl` für die UI | Enum   |
| `Versuchsergebnis` | GEPLANT, BESTANDEN oder NICHT_BESTANDEN pro Versuch.       | Feld in `Versuch`                      | Enum     |

Hinweis: `Modul` hat noch die alten Felder `status`, `note`, `fehlversuche`.
In Schritt B2 werden sie aus den Versuchen berechnet.

### `repository` – das Lager

| Datei                    | Aufgabe in einem Satz                                  | Wer ruft wen?                             | Merkwort   |
|--------------------------|--------------------------------------------------------|-------------------------------------------|------------|
| `StudiengangRepository`  | Speichert und lädt Profile.                            | von `StudiengangService` und anderen Services | Repository |
| `ModulbereichRepository` | Lädt Bereiche eines Profils, sortiert nach Name.       | von `ModulbereichService`, `ModulService` | Repository |
| `ModulRepository`        | Lädt Module eines Profils, sortiert nach Semester.     | von `ModulService`                        | Repository |

Es gibt hier fast keinen Code: Spring baut die Abfragen aus dem Methodennamen.

### `service` – die Küche

| Datei                 | Aufgabe in einem Satz                                         | Wer ruft wen?                                  | Merkwort    |
|-----------------------|---------------------------------------------------------------|------------------------------------------------|-------------|
| `StudiengangService`  | Profile anlegen, ändern, löschen, auflisten.                  | von `ProfilAuswahl`, `ProfilFormular`, `StudienplanerFx` | Service |
| `ModulbereichService` | Bereiche anlegen, ändern, löschen, auflisten.                 | von `ModulbereichAnsicht`                      | Service     |
| `ModulService`        | Module anlegen, ändern, löschen, als `ModulZeile` liefern.    | noch keine UI (kommt in 3.3b)                  | Service     |
| `FehlversuchService`  | Regeln zu Prüfungsversuchen (Fehlversuch, bestanden, Warnung). | von `ModulService`                            | Service     |
| `StatistikService`    | Rechnet CP, Notenschnitt und Fortschritt aus.                 | noch keine UI                                  | Service     |
| `ModulZeile`          | Ein Modul als einfache Datenzeile für die UI.                 | gebaut von `ModulService`                      | Record, DTO |
| `Statistik`           | Ergebnis der Statistik (5 Zahlen).                            | gebaut von `StatistikService`                  | Record      |
| `Versuchsinfo`        | Welcher Versuch ansteht und ob gewarnt wird.                  | gebaut von `FehlversuchService`                | Record      |
| `Warnstufe`           | KEINE, LETZTER_VERSUCH oder AUFGEBRAUCHT.                     | Teil von `Versuchsinfo`                        | Enum        |

### `ui` – Gast und Kellner

| Datei                  | Aufgabe in einem Satz                                        | Wer ruft wen?                         | Merkwort        |
|------------------------|--------------------------------------------------------------|---------------------------------------|-----------------|
| `StudienplanerFx`      | Hauptfenster; tauscht die Mitte aus (Navigation).            | startet Spring, holt Services         | Bean, Lambda    |
| `Navigationsleiste`    | Leiste oben mit „Zurück“-Knöpfen und Profilname.             | von `StudienplanerFx`                 | Runnable        |
| `ProfilAuswahl`        | Startseite: Tabelle „Meine Profile“, öffnen, löschen, neu.   | ruft `StudiengangService`             | Consumer, Binding |
| `ProfilFormular`       | Formular für ein Profil, Modus „Neu“ oder „Bearbeiten“.      | ruft `StudiengangService`             | Consumer        |
| `ProfilMenue`          | Menü eines Profils mit Kacheln.                              | von `StudienplanerFx`                 | Runnable        |
| `ModulbereichAnsicht`  | Bereiche anzeigen, anlegen, bearbeiten, löschen.             | ruft `ModulbereichService`            | Binding, Listener |
| `PlanerSeite`          | Platzhalter für den Planer (Baum + Statistik).               | von `StudienplanerFx`                 | –               |
| `PlatzhalterSeite`     | Einfache Seite „kommt später“.                               | von `StudienplanerFx`                 | –               |
| `Formularbausteine`    | Gemeinsame Teile: Zahlenfelder, Spalten, Sicherheitsabfrage. | von allen Formularen                  | static          |

### `test` – die Probe

| Datei                     | Was wird geprüft?                                         | Art                   |
|---------------------------|-----------------------------------------------------------|-----------------------|
| `SemesterlageTest`        | Die 4 Kombinationen der Ankreuzfelder.                    | ohne Spring           |
| `VersuchPersistenzTest`   | Versuche speichern, sortieren, mitlöschen.                | mit Datenbank         |
| `RepositoryTest`          | Profil, Bereich, Module speichern und sortiert laden.     | mit Datenbank         |
| `StudiengangServiceTest`  | Profil anlegen, ändern, löschen, Regeln.                  | mit Datenbank         |
| `ModulbereichServiceTest` | Bereiche anlegen, ändern, löschen, Regeln.                | mit Datenbank         |
| `ModulServiceTest`        | Module anlegen, ändern, löschen, Versuchstext.            | mit Datenbank         |
| `FehlversuchServiceTest`  | Fehlversuch, bestanden, Sperren nach 4 Versuchen.         | ohne Spring           |
| `StatistikServiceTest`    | CP, Notenschnitt, nachgetragene Module.                   | ohne Spring           |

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

---

## 4. Wo liegen die Regeln?

| Regel                                              | Datei / Methode                                  |
|----------------------------------------------------|--------------------------------------------------|
| Profil: Name, Abschluss, Zahlenbereiche            | `StudiengangService.pruefen`                     |
| Erreichte CP höchstens Gesamt-CP                   | `StudiengangService.pruefen`                     |
| Gesamt-CP nicht unter Summe der Mindest-CP         | `StudiengangService.profilAendern`               |
| Profil löschen nimmt Bereiche, Module, Versuche mit | Kaskade in `Studiengang` und `Modul`            |
| Bereichsname eindeutig (Groß/Klein egal)           | `ModulbereichService.pruefen`                    |
| Summe der Mindest-CP höchstens Gesamt-CP           | `ModulbereichService.pruefen`                    |
| Mindestanzahl Module höchstens Höchstanzahl        | `ModulbereichService.pruefen`                    |
| Bereich löschen: Module bleiben erhalten           | `ModulbereichService.modulbereichLoeschen`       |
| Modulname eindeutig, CP > 0, Semester 1 bis 20     | `ModulService.pruefen`                           |
| Bereich muss zum selben Profil gehören             | `ModulService.bereichLaden`                      |
| 4 Versuche insgesamt (Standard)                    | `Studiengang.erlaubteVersuche`, übernommen in `FehlversuchService.erstelleModul` |
| Letzter Versuch / Versuche aufgebraucht            | `Modul.isLetzterVersuch`, `Modul.isVersucheAufgebraucht` |
| Kein Fehlversuch nach „bestanden“ oder Ende        | `FehlversuchService.registriereFehlversuch`      |
| Note beim Bestehen zwischen 1,0 und 4,0            | `FehlversuchService.markiereBestanden`           |
| „Versuch Nr.“ höchstens Anzahl erlaubter Versuche  | `FehlversuchService.versuchsInfo`                |
| Text „Versuch 2 von 4“ / „bestanden“               | `ModulService.versuchText`                       |
| Erreichte CP = Start-CP + bestandene neue Module   | `StatistikService.berechne`                      |
| Notenschnitt nach CP gewichtet                     | `StatistikService.berechne`                      |
| Ankreuzfelder → WiSe / SoSe / beide                | `Semesterlage.ausAuswahl`                        |
| Löschen nur nach Bestätigung, Standard „Abbrechen“ | `Formularbausteine.bestaetigen`                  |

---

## 5. Mini-Glossar

| Begriff        | Erklärung                                                    | Beispiel hier                         |
|----------------|--------------------------------------------------------------|---------------------------------------|
| Entity         | Eine Klasse, deren Objekte als Zeile in der Datenbank landen. | `Modul` wird zur Tabelle `MODUL`.    |
| Repository     | Ein „Lagerist“: lädt und speichert Entities.                 | `ModulRepository.findById(...)`       |
| Service        | Die „Küche“: hier stehen die Regeln.                         | `ModulService.modulAnlegen(...)`      |
| Transaktion    | Mehrere Datenbankschritte als Paket: alles klappt oder nichts. | `@Transactional` am `ModulService`  |
| LAZY           | Verknüpfte Daten werden erst geladen, wenn man sie braucht.  | `studiengang.getModule()`             |
| Kaskade        | Eine Aktion wird an verknüpfte Objekte weitergegeben.        | Profil löschen löscht seine Module mit. |
| Enum           | Eine feste Liste von erlaubten Werten.                       | `Abschluss`: BACHELOR, MASTER         |
| Record         | Eine kurze Klasse nur für Daten, die sich nicht ändern.      | `Statistik`, `ModulZeile`             |
| Lambda         | Ein kurzes Stück Code ohne Namen, das man weitergibt.        | `event -> speichern()`                |
| Bean / Spring  | Spring erzeugt Objekte selbst und reicht sie weiter.         | `spring.getBean(ModulbereichService.class)` |
| DTO            | Ein Objekt nur zum Transportieren von Daten zwischen Schichten. | `ModulZeile` bringt Moduldaten zur UI. |
| Binding        | Ein Wert folgt automatisch einem anderen Wert.               | Knopf „Profil öffnen“ ist aus, solange keine Zeile gewählt ist. |

---

## 6. Wie starte ich die App, wie die Tests?

| Was              | So geht's                                                                 |
|------------------|---------------------------------------------------------------------------|
| App starten      | In IntelliJ `Launcher.java` öffnen und auf den grünen Pfeil klicken.      |
| Alle Tests       | Im Terminal `mvn test` (oder in IntelliJ: Maven → Lifecycle → test).      |
| Einen Test       | In IntelliJ die Testdatei öffnen und auf den grünen Pfeil neben der Klasse klicken. |
