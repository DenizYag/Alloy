package de.studienplaner.ui;

import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.StudienplanerApplication;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.ImportService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.List;

/**
 * Hauptfenster. JavaFX ruft die Methoden in dieser Reihenfolge auf: init() -> start() -> stop().
 * <p>
 * Navigation in 3 Ebenen, alles im selben Fenster:
 * <ol>
 *   <li>Profilauswahl (Startseite)</li>
 *   <li>Profilmenü mit Kacheln</li>
 *   <li>Unterseiten (Modulbereiche, Module, Planer)</li>
 * </ol>
 * Ein BorderPane bleibt die ganze Zeit bestehen. Die zeige...()-Methoden tauschen nur
 * den Inhalt in der Mitte (setCenter) und die Leiste oben (setTop) aus.
 */
public class StudienplanerFx extends Application {

    private ConfigurableApplicationContext spring;

    // Als Felder gespeichert, weil die zeige...()-Methoden sie brauchen.
    private final BorderPane layout = new BorderPane();
    private StudiengangService studiengangService;
    private ModulbereichService modulbereichService;
    private ModulService modulService;
    private de.studienplaner.service.EntwurfService entwurfService;
    private KlausurService klausurService;
    private de.studienplaner.service.KlausurTerminImportService klausurTerminImportService;
    private KalenderService kalenderService;
    private JobService jobService;
    private StatistikService statistikService;
    private PlanerService planerService;
    private PrognoseService prognoseService;
    private de.studienplaner.service.LernplanService lernplanService;
    private EinstellungService einstellungService;
    private ImportService importService;
    private Runnable statusAktualisieren;
    private ProfilAuswahl profilAuswahl;
    private Navigationsleiste navigationsleiste;
    // Der EINE Wechselweg (geheZu): Kacheln, Leiste, Links und Profilmenü rufen ihn; er fragt den Schutz vor jedem Wechsel.
    private final NavigationsSteuerung nav = new NavigationsSteuerung(this::darfVerlassen, this::arbeitReiterWechseln);
    // Das gerade geöffnete Profil (null auf der Startseite).
    private Studiengang aktuellesProfil;

    // Ergebnis der Datensicherung beim Start: die Warnung kommt nach dem Aufbau des Statusbands, der Ordner in die Optionen.
    private de.studienplaner.service.DatenStart.Ergebnis datenStart = de.studienplaner.service.DatenStart.LEER;

    /** Läuft vor dem Fenster: setzt den Datenpfad und sichert die Datenbank, dann startet Spring (und damit die Datenbank). */
    @Override
    public void init() {
        datenStart = de.studienplaner.service.DatenStart.starten(StudienplanerFx.class, java.time.LocalDateTime.now());
        LOG.info("Start: Prozess {}, Datenordner {}", ProcessHandle.current().pid(),
                datenStart.ort().map(de.studienplaner.service.DatenPfad.Ort::datenordner).orElse(null)); // nur Nummer und Pfad
        if (datenStart.laeuftSchon()) { // zweiter Start: Spring und die Datenbank bleiben unberührt, start() zeigt die Meldung
            LOG.warn("Zweiter Start auf demselben Datenordner: {}", datenStart.warnung().orElse(""));
            return;
        }
        spring = new SpringApplicationBuilder(StudienplanerApplication.class)
                .web(WebApplicationType.NONE)
                .run();
        // Eine Logzeile mit dem Ordner, den die Datenbank wirklich geöffnet hat (und dem, der für die Sicherung ermittelt wurde).
        LOG.info("Datenordner geöffnet: {} (gesichert wird: {})", geoeffneterOrdner().orElse(null),
                datenStart.ort().map(de.studienplaner.service.DatenPfad.Ort::datenordner).orElse(null));
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(StudienplanerFx.class);

    /** Der Ordner, den die Datenbank wirklich geöffnet hat (aus der URL, die Spring benutzt); sonst der für die Sicherung ermittelte. */
    private java.util.Optional<java.nio.file.Path> geoeffneterOrdner() {
        String url = spring == null ? null : spring.getEnvironment().getProperty(de.studienplaner.service.DatenStart.URL_EIGENSCHAFT);
        return de.studienplaner.service.DatenPfad.ordnerAusUrl(url)
                .or(() -> datenStart.ort().map(de.studienplaner.service.DatenPfad.Ort::datenordner));
    }

    /** "Stand übernehmen" in der Verlust-Warnung: der aktuelle Stand wird der neue Höchststand. */
    private void standUebernehmen() {
        datenStart.ort().ifPresent(ort -> {
            de.studienplaner.service.DatenStandDatei.uebernehmen(ort,
                    spring.getBean(de.studienplaner.service.DatenStandService.class).aktuell());
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.DatenSicherungText.UEBERNOMMEN);
        });
    }

    /** Alle Warnungen vom Start in einer Meldung; bei einer Verlust-Warnung mit dem Link "Stand übernehmen" (sie bleibt dann stehen). */
    private void startWarnungZeigen() {
        var sicherungOrt = datenStart.ort().map(de.studienplaner.service.DatenPfad.Ort::datenordner);
        var offen = geoeffneterOrdner();
        java.util.List<String> teile = new java.util.ArrayList<>();
        datenStart.warnung().ifPresent(teile::add);
        if (sicherungOrt.isPresent() && offen.isPresent() && !offen.get().equals(sicherungOrt.get())) {
            teile.add(de.studienplaner.service.DatenSicherungText.andererOrdner(offen.get(), sicherungOrt.get()));
        }
        var verlust = verlustWarnung();
        verlust.ifPresent(w -> teile.add(offen.map(o -> de.studienplaner.service.DatenSicherungText.mitOrdner(w, o)).orElse(w)));
        String text = String.join(" ", teile);
        if (text.isEmpty()) {
            return;
        }
        if (verlust.isPresent()) {
            Statusband.zeigenMitAktion(MeldungBox.Typ.WARNUNG, text, de.studienplaner.service.DatenSicherungText.UEBERNEHMEN,
                    de.studienplaner.service.DatenSicherungText.UEBERNEHMEN_TIPP, this::standUebernehmen);
        } else {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, text);
        }
    }

    /** Baut das Fenster auf und zeigt es an. */
    @Override
    public void start(Stage stage) {
        if (datenStart.laeuftSchon()) {
            Formularbausteine.hinweis(de.studienplaner.service.DatenSicherungText.LAEUFT_SCHON_TITEL, datenStart.warnung().orElse(""));
            javafx.application.Platform.exit();
            return;
        }
        // Ein Bean ist ein Objekt, das Spring für uns verwaltet. Wir lassen uns die Services geben.
        // Die Oberfläche spricht nur mit Services, nicht direkt mit Repositories.
        studiengangService = spring.getBean(StudiengangService.class);
        modulbereichService = spring.getBean(ModulbereichService.class);
        modulService = spring.getBean(ModulService.class);
        klausurService = spring.getBean(KlausurService.class);
        klausurTerminImportService = spring.getBean(de.studienplaner.service.KlausurTerminImportService.class);
        kalenderService = spring.getBean(KalenderService.class);
        jobService = spring.getBean(JobService.class);
        statistikService = spring.getBean(StatistikService.class);
        planerService = spring.getBean(PlanerService.class);
        prognoseService = spring.getBean(PrognoseService.class);
        lernplanService = spring.getBean(de.studienplaner.service.LernplanService.class);
        entwurfService = spring.getBean(de.studienplaner.service.EntwurfService.class);
        einstellungService = spring.getBean(EinstellungService.class);
        // "Automatisch zwischenspeichern" gilt für die ganze App und wird bei jedem Verlassen frisch gelesen; geht das Lesen schief, fragt die App.
        AutoSpeichern.an = () -> {
            try {
                return einstellungService.global(de.studienplaner.service.Option.AUTO_SPEICHERN) == 1;
            } catch (RuntimeException unlesbar) {
                return false;
            }
        };
        importService = spring.getBean(ImportService.class);

        // Unten: Statusleiste (bleibt auf allen Seiten)
        Label status = new Label();
        status.setPadding(new Insets(6, 10, 6, 10));
        // Kleine Hilfsfunktion (Lambda), damit wir den Text nach dem Speichern neu setzen können.
        statusAktualisieren = () -> status.setText(
                "Gespeicherte Profile: " + studiengangService.alleProfile().size());
        statusAktualisieren.run();
        // Unten bleibt der feste Platz für den Profilzähler; die Meldungen liegen als Overlay darüber (Statusband).
        HBox statusleiste = new HBox(10, status);
        statusleiste.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        layout.setBottom(statusleiste);
        // Die Leiste und ihre Liste (Overlay, kein Popup) entstehen vor dem Fenster: Die Liste liegt über dem Inhalt, unter dem Statusband.
        navigationsleiste = new Navigationsleiste(nav::geheZu, () -> nav.geheZu(Navigationsziel.PROFIL_BEARBEITEN),
                () -> nav.geheZu(Navigationsziel.OPTIONEN), this::zeigeProfilauswahl);
        navigationsleiste.fokusZumInhalt(this::seiteFokussieren);
        navigationsleiste.tippsAnSetzen(() -> aktuellesProfil != null && einstellungService.tippsAn(aktuellesProfil.getId()));
        navigationen();
        StackPane wurzel = new StackPane(layout, navigationsleiste.overlay(), Sprechblase.installieren(), Statusband.installieren());

        // Methodenverweise wie this::zeigeProfilmenue: Die Seiten rufen sie auf,
        // ohne das Hauptfenster selbst zu kennen.
        profilAuswahl = new ProfilAuswahl(studiengangService, statistikService, statusAktualisieren,
                this::zeigeProfilmenue, this::zeigeImportAblaufVonProfilen);
        // Löscht der Nutzer bewusst ein Profil, verschwindet es auch aus dem Höchststand (kein falscher Alarm beim nächsten Start).
        profilAuswahl.loeschUmhuellung(loeschen -> {
            var dienst = spring.getBean(de.studienplaner.service.DatenStandService.class);
            var vorher = dienst.aktuell();
            loeschen.run();
            var nachher = dienst.aktuell();
            datenStart.ort().ifPresent(ort -> de.studienplaner.service.DatenStandDatei.nachBewusstemLoeschen(ort, vorher, nachher));
        });

        // Löscht der Nutzer bewusst einzelne Module oder Versuche, passt sich der Höchststand an (bei höchstens 20 % weniger), sonst bleibt die Warnung.
        LoeschSchutz.umhuellung = loeschen -> {
            var dienst = spring.getBean(de.studienplaner.service.DatenStandService.class);
            var vorher = dienst.aktuell();
            loeschen.run();
            var nachher = dienst.aktuell();
            datenStart.ort().ifPresent(ort -> de.studienplaner.service.DatenStandDatei.nachBewusstemLoeschenEinzelner(ort, vorher, nachher));
        };

        zeigeProfilauswahl();
        // Sicherungs-Fehler und Verlust-Warnung (Stand vom letzten Beenden) in EINER Meldung; beides blockiert nichts.
        startWarnungZeigen();

        stage.setTitle("Studienplaner");
        // Feste Größe 1280 x 820: Das Fenster lässt sich weder ziehen noch maximieren,
        // alle Layouts sind für diese Größe gerechnet (820 statt 760, damit das Zeitraster im Kalender
        // mindestens 19 px pro Stunde bekommt).
        Scene szene = new Scene(wurzel, 1280, 820);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        // Eine zentrale Leerklick-Regel für alle Seiten (Leerklick).
        Leerklick.installieren(szene);
        stage.setScene(szene);
        stage.setResizable(false);
        // Das Kreuz des Fensters fragt wie jeder Seitenwechsel; bei "Abbrechen" bleibt das Fenster offen.
        stage.setOnCloseRequest(event -> {
            if (!darfVerlassen()) {
                event.consume();
            }
        });
        stage.show();
        Vorwaermen.imLeerlauf(); // die erste Seite jeder Art soll nicht das Zehnfache der folgenden kosten
        javafx.application.Platform.runLater(this::wiederherstellenAnbieten);
    }

    /**
     * Fehlen Daten und gibt es einen nachweislich vollständigen SQL-Export, fragt ein Dialog, ob daraus wiederhergestellt werden soll
     * ({@code DatenWiederherstellung}). Ja merkt es nur vor (der Tausch geschieht beim nächsten Start nach einer Kopie); nie automatisch.
     */
    private void wiederherstellenAnbieten() {
        try {
            var ort = datenStart.ort();
            if (ort.isEmpty()) {
                return;
            }
            var jetzt = spring.getBean(de.studienplaner.service.DatenStandService.class).aktuell();
            var angebot = de.studienplaner.service.DatenWiederherstellung.angebot(ort.get(), jetzt);
            if (angebot.isEmpty()) {
                return;
            }
            if (Formularbausteine.bestaetigen(de.studienplaner.service.DatenSicherungText.WIEDERHERSTELLEN_TITEL,
                    de.studienplaner.service.DatenSicherungText.wiederherstellenFrage(angebot.get().export().getFileName().toString(),
                            angebot.get().inhalt(), jetzt),
                    de.studienplaner.service.DatenSicherungText.WIEDERHERSTELLEN_JA, de.studienplaner.service.DatenSicherungText.WIEDERHERSTELLEN_NEIN)) {
                boolean ok = de.studienplaner.service.DatenWiederherstellung.vormerken(ort.get(), angebot.get());
                Statusband.zeigen(ok ? MeldungBox.Typ.ERFOLG : MeldungBox.Typ.WARNUNG, ok
                        ? de.studienplaner.service.DatenSicherungText.VORGEMERKT : de.studienplaner.service.DatenSicherungText.VORMERKEN_FEHLER);
            }
        } catch (RuntimeException keinAngebot) {
            // Das Angebot ist nur eine Hilfe: Fehler hier dürfen den Start nie stören.
        }
    }

    // ---------- Navigation ----------

    /**
     * Fragt die aktuelle Seite, ob sie verlassen werden darf (Verlassbar): Bei ungespeicherten Änderungen kommt "Änderungen
     * speichern?" (Speichern, Verwerfen, Abbrechen). Gilt für jeden Seitenwechsel (Menü, Unterseiten, Profil bearbeiten oder
     * wechseln, die Knöpfe auf den Seiten) und für das Schließen des Fensters.
     */
    private boolean darfVerlassen() {
        return !(SeitenRahmen.seite(layout.getCenter()) instanceof Verlassbar seite) || seite.verlassenErlaubt();
    }

    /** Ebene 1: Startseite mit allen Profilen, ohne Navigationsleiste. */
    private void zeigeProfilauswahl() {
        if (!darfVerlassen()) {
            return;
        }
        aktuellesProfil = null;
        Leistungseinheit.zuruecksetzen(); // ohne geöffnetes Profil gilt der Standard LP
        de.studienplaner.service.Einheitsdauer.zuruecksetzen();
        nav.setzeAktuell(null);
        layout.setTop(null);
        profilAuswahl.tabelleAktualisieren();
        layout.setCenter(profilAuswahl);
    }

    /** Merkt sich das gewählte Profil und zeigt dessen Menü. */
    private void zeigeProfilmenue(Studiengang profil) {
        aktuellesProfil = profil;
        // Die Bezeichnung der Punkte (LP, CP, ECTS, Credits) gilt je Profil: Alle danach gebauten Seiten nutzen sie.
        Leistungseinheit.setzen(einstellungService.einheit(profil.getId()));
        de.studienplaner.service.Einheitsdauer.setzen(einstellungService.wert(profil.getId(), de.studienplaner.service.Option.EINHEITSDAUER));
        zeigeMenue();
    }

    /** Ebene 2: Menü des aktuellen Profils. */
    private void zeigeMenue() {
        if (!darfVerlassen()) {
            return;
        }
        nav.setzeAktuell(Navigationsziel.MENUE);
        navigationsleiste.anzeigen(aktuellesProfil, Navigationsziel.MENUE);
        layout.setTop(navigationsleiste);
        // Jede Kachel bekommt ein Lambda, das die passende Unterseite erst beim Klick erzeugt.
        // Das Lambda liest aktuellesProfil in diesem Moment, also immer den neuesten Stand.
        // Erreichte CP rechnet der StatistikService (Startwert + alle bestandenen Module).
        int erreichteCp = statistikService.statistikVon(aktuellesProfil.getId()).erreichteCp();
        // Weisheit des Tages: ein Lernsatz aus WeisheitText, deterministisch nach dem heutigen Datum (kein Internet).
        de.studienplaner.service.WeisheitText.Zitat zitat = de.studienplaner.service.WeisheitText.fuer(kalenderService.heute());
        layout.setCenter(new ProfilMenue(aktuellesProfil, erreichteCp,
                () -> nav.geheZu(Navigationsziel.MODULBEREICHE),
                () -> nav.geheZu(Navigationsziel.MODULE),
                () -> nav.geheZu(Navigationsziel.KLAUSUREN),
                () -> nav.geheZu(Navigationsziel.KALENDER),
                () -> nav.geheZu(Navigationsziel.PLANER),
                () -> nav.geheZu(Navigationsziel.LERNPLANER),
                () -> nav.geheZu(Navigationsziel.ARBEIT_EINSAETZE),
                () -> nav.geheZu(Navigationsziel.PROGNOSE),
                zitat,
                // Rechte Spalte: Info-Box "Heute" (zeigt heute; "Im Kalender öffnen" geht in die Tagesansicht) und unten die Box "Lernfortschritt".
                menueSeitenleiste()));

    }

    /** Die rechte Spalte des Menüs: oben die Box "Heute" (füllt den Platz), unten die Box "Lernfortschritt". */
    private javafx.scene.layout.VBox menueSeitenleiste() {
        de.studienplaner.service.NachholenService nachholen = spring.getBean(de.studienplaner.service.NachholenService.class);
        Long profilId = aktuellesProfil.getId();
        // Eine Vorschau "Überfälliges nachholen" für Karte "Heute", Box "Lernfortschritt" und Lern-Planer; danach rechnen alle Anzeigen neu.
        Runnable nachholenOeffnen = () -> NachholenDialog.zeigen(layout.getScene().getWindow(), nachholen, profilId, Fortschrittsmelder::melden);
        TagesBox heute = tagesBox();
        heute.nachholenSetzen(() -> nachholen.ueberfaellige(profilId).size(), nachholenOeffnen);
        javafx.scene.layout.VBox.setVgrow(heute, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.VBox leiste = new javafx.scene.layout.VBox(12, heute, new LernfortschrittBox(
                nachholen, profilId, () -> nav.geheZu(Navigationsziel.LERNPLANER), nachholenOeffnen));
        leiste.setMinWidth(TagesBox.BREITE);
        leiste.setPrefWidth(TagesBox.BREITE);
        leiste.setMaxWidth(TagesBox.BREITE);
        return leiste;
    }

    /** Die Info-Box "Heute"; fehlt bei einer aktuellen Klausur der Termin, zeigt sie den Hinweis auf den Klausur-Termin-Import. */
    private TagesBox tagesBox() {
        TagesBox box = new TagesBox(kalenderService, aktuellesProfil.getId(),
                        tag -> zeigeUnterseite(new KalenderAnsicht(kalenderService, jobService, modulService,
                                klausurService, einstellungService, aktuellesProfil, this::zeigeTaetigkeiten, tag),
                                Navigationsziel.KALENDER),
                        termin -> zeigeUnterseite(new KalenderAnsicht(kalenderService, jobService, modulService,
                                klausurService, einstellungService, aktuellesProfil, this::zeigeTaetigkeiten, termin),
                                Navigationsziel.KALENDER),
                        new KachelSymbole(kalenderService, jobService));
        Long profilId = aktuellesProfil.getId();
        box.ueberfaelligSetzen(() -> spring.getBean(de.studienplaner.service.NachholenService.class).ueberfaelligeZeilen(profilId));
        box.importHinweisSetzen(() -> klausurService.aktuelleKlausuren(profilId).stream().anyMatch(z -> z.datum() == null),
                () -> nav.geheZu(Navigationsziel.KLAUSUR_IMPORT));
        return box;
    }

    /**
     * Legt fest, wie jedes Ziel der Navigation gebaut wird. Die Seiten entstehen erst beim Wechsel (mit dem Profil von
     * diesem Moment); alle laufen über {@link #zeigeUnterseite}, also über den Schutz.
     */
    private void navigationen() {
        nav.registrieren(Navigationsziel.MENUE, this::zeigeMenue);
        nav.registrieren(Navigationsziel.MODULBEREICHE, () -> zeigeUnterseite(
                new ModulbereichAnsicht(modulbereichService, statistikService, aktuellesProfil), Navigationsziel.MODULBEREICHE));
        // Kontext: eine Modul-Nummer (Long) öffnet gleich die Versuchsseite dieses Moduls ("Versuch planen ›" im Materialplan-Link)
        nav.registrierenMitKontext(Navigationsziel.MODULE, kontext -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, aktuellesProfil);
            // Link "Materialplan ›" im Modul-Panel: Folien und Übungsblätter planen (Fenster neben dem Hauptfenster).
            ansicht.materialplanOeffnerSetzen(z -> MaterialplanDialog.zeigen(layout.getScene().getWindow(),
                    spring.getBean(de.studienplaner.service.MaterialplanService.class), aktuellesProfil.getId(), z.id(), z.name(),
                    kalenderService.heute()));
            // "Versuch planen ›": der Klausur-Planer mit diesem Modul und seinem Semester; "Abbrechen" führt zurück zum Modul-Panel.
            ansicht.planerOeffnerSetzen(z -> {
                // Ein geplanter Versuch ohne Termin öffnet gleich zum Bearbeiten (in seinem Semester), sonst "Versuch hinzufügen" mit diesem Modul.
                java.util.Optional<de.studienplaner.service.KlausurZeile> versuch = klausurService.geplanterVersuchOhneTermin(aktuellesProfil.getId(), z.id());
                nav.geheZu(Navigationsziel.PLANER, new PlanerEinstieg(
                        versuch.map(v -> v.semester()).orElse(Math.max(1, aktuellesProfil.getAktuellesSemester())),
                        () -> nav.geheZu(Navigationsziel.MODULE), z.id(), false, versuch.map(v -> v.versuchId()).orElse(null)));
            });
            zeigeUnterseite(ansicht, Navigationsziel.MODULE);
            if (kontext instanceof Long modulId) {
                ansicht.versucheFuerModulOeffnen(modulId);
            }
        });
        nav.registrieren(Navigationsziel.KLAUSUREN, () -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, aktuellesProfil);
            ansicht.importOeffnerSetzen(() -> nav.geheZu(Navigationsziel.KLAUSUR_IMPORT));
            // Doppelte Versuche: vor dem Löschen schreibt die App ein SQL-Skript in den Sicherungsordner (ohne Sicherung wird nichts gelöscht).
            ansicht.doppelteOeffnerSetzen(() -> datenStart.ort().flatMap(ort -> de.studienplaner.service.DatenExport.vorLoeschen(ort,
                    java.time.LocalDateTime.now(), datei -> spring.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
                            .execute(de.studienplaner.service.DatenExport.skriptBefehl(datei)))).map(datei -> datei.getFileName().toString()));
            ansicht.lernplanNamenSetzen(nr -> lernplanService.planNamenImSemester(aktuellesProfil.getId(), nr));
            ansicht.lernbilanzSetzen(nr -> lernplanService.lernbilanz(aktuellesProfil.getId(), nr));
            zeigeUnterseite(ansicht, Navigationsziel.KLAUSUREN);
        });
        nav.registrieren(Navigationsziel.PROGNOSE, () -> zeigeUnterseite(new PrognoseAnsicht(prognoseService, modulService,
                modulbereichService, aktuellesProfil.getId()), Navigationsziel.PROGNOSE));
        nav.registrieren(Navigationsziel.KLAUSUR_IMPORT, () -> {
            KlausurTerminImportAnsicht ansicht = new KlausurTerminImportAnsicht(klausurTerminImportService, aktuellesProfil.getId(),
                    () -> nav.geheZu(Navigationsziel.KLAUSUREN));
            EntwurfSteuerung steuerung = new EntwurfSteuerung(entwurfService, aktuellesProfil.getId());
            ansicht.entwurfSteuerungSetzen(steuerung);
            if (steuerung.beimOeffnen(ansicht) != EntwurfSteuerung.Start.ABGEBROCHEN) {
                zeigeUnterseite(ansicht, Navigationsziel.KLAUSUR_IMPORT);
            }
        });
        // Kontext der Planer-Seite: das Semester (Zahl), das dort vorausgewählt wird; ohne Kontext das aktuelle
        // Vom Lernplan kommt ein PlanerEinstieg mit dem Rückweg für den Knopf "Zurück zum Lernplaner"
        nav.registrierenMitKontext(Navigationsziel.PLANER, semester -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService,
                    statistikService, studiengangService, planerService, aktuellesProfil, this::profilAktualisieren,
                    semester instanceof PlanerEinstieg e ? Integer.valueOf(e.semester())
                            : semester instanceof Number n ? n.intValue() : semester instanceof String t && t.matches("\\d+") ? Integer.parseInt(t) : null);
            planer.importOeffnerSetzen(() -> nav.geheZu(Navigationsziel.KLAUSUR_IMPORT));
            planer.lernplanNamenSetzen(nr -> lernplanService.planNamenImSemester(aktuellesProfil.getId(), nr));
            if (semester instanceof PlanerEinstieg e && e.zurueck() != null) {
                if (e.zurueckKnopf()) {
                    planer.zurueckZumLernplanerSetzen(e.zurueck());
                }
                planer.abbrechenRueckwegSetzen(e.zurueck());
            }
            if (semester instanceof PlanerEinstieg e && e.versuchId() != null) {
                planer.versuchBearbeiten(e.versuchId());
            } else if (semester instanceof PlanerEinstieg e && e.modulId() != null) {
                planer.modulVorwaehlen(e.modulId());
            }
            zeigeUnterseite(planer, Navigationsziel.PLANER);
        });
        nav.registrieren(Navigationsziel.KALENDER, () -> zeigeUnterseite(new KalenderAnsicht(kalenderService, jobService,
                modulService, klausurService, einstellungService, aktuellesProfil, this::zeigeTaetigkeiten),
                Navigationsziel.KALENDER));
        for (Navigationsziel reiter : new Navigationsziel[] {Navigationsziel.ARBEIT_EINSAETZE,
                Navigationsziel.ARBEIT_JOBPROFILE, Navigationsziel.ARBEIT_STUNDENKONTO}) {
            nav.registrieren(reiter, () -> zeigeArbeit(reiter));
        }
        nav.registrieren(Navigationsziel.LERNPLANER, this::zeigeLernplaner);
        nav.registrierenMitKontext(Navigationsziel.OPTIONEN, this::zeigeOptionen);
        nav.registrieren(Navigationsziel.PROFIL_BEARBEITEN, this::zeigeProfilBearbeiten);
    }

    /**
     * Die Seite Lernplaner: links die Tabelle der Pläne (gespeichert werden Pläne erst ab dem nächsten Ausbau, bis dahin ist sie leer),
     * rechts Statistik und Aktionen; "Neuer Lernplan" öffnet den Ablauf mit dem Schritt Analyse (ebenfalls unter Lernplaner).
     */
    private void zeigeLernplaner() {
        Long profilId = aktuellesProfil.getId();
        LernplanAnsicht ansicht = new LernplanAnsicht(
                () -> lernplanService.plaeneMitEntwuerfen(profilId, entwurfService.liste(profilId, EntwurfService.Art.LERNPLAN)),
                () -> zeigeLernplanAblauf(null, null),
                plan -> {
                    if (plan.istEntwurf()) {
                        zeigeLernplanAblauf(null, plan.entwurf().entwurfId());
                    } else {
                        zeigeLernplanAblauf(plan.id(), null);
                    }
                }, plan -> {
                    lernplanService.aktivSetzen(plan.id());
                    Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.LernplanText.ERFOLG_AKTIV);
                }, plan -> {
                    if (plan.istEntwurf()) {
                        entwurfService.loeschen(plan.entwurf().entwurfId());
                        Statusband.zeigen(MeldungBox.Typ.ERFOLG, EntwurfText.GELOESCHT);
                    } else {
                        lernplanService.loeschen(plan.id());
                        Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.LernplanText.ERFOLG_GELOESCHT);
                    }
                });
        LernplanHeuteAnsicht heute = new LernplanHeuteAnsicht(spring.getBean(de.studienplaner.service.NachholenService.class), profilId,
                kalenderService::heute, () -> layout.getScene().getWindow());
        zeigeUnterseite(new LernplanSeite(ansicht, heute), Navigationsziel.LERNPLANER);
    }

    /** Ein gespeicherter Plan wird bearbeitet, sonst entsteht ein neuer; mit Entwurfsnummer geht es im gespeicherten Stand weiter. */
    private void zeigeLernplanAblauf(Long planId) {
        zeigeLernplanAblauf(planId, null);
    }

    private void zeigeLernplanAblauf(Long planId, Long entwurfId) {
        zeigeLernplanAblauf(planId, entwurfId, null);
    }

    /** @param zurueckEntwurfId Entwurf, zu dem "Zurück zum vorherigen Lernplan" führt (null = kein Knopf) */
    private void zeigeLernplanAblauf(Long planId, Long entwurfId, Long zurueckEntwurfId) {
        zeigeLernplanAblauf(planId, entwurfId, zurueckEntwurfId, null);
    }

    /** @param schritt Schritt, in dem ein gespeicherter Plan öffnet (null = Schritt 1) */
    private void zeigeLernplanAblauf(Long planId, Long entwurfId, Long zurueckEntwurfId, Integer schritt) {
        Long profilId = aktuellesProfil.getId();
        LernplanAssistent assistent = new LernplanAssistent(lernplanService, profilId, planId,
                this::zeigeLernplaner, nav::geheZu, (versuchId, danach) ->
                VersuchDialog.zeigen(modulService, klausurService, aktuellesProfil, versuchId, danach));
        assistent.navigationMitKontextSetzen(nav::geheZu); // Links tragen Kontext (Semester, Reiter der Optionen)
        assistent.materialplanSetzen(materialZugriff());
        assistent.planOeffnerSetzen(this::zeigeLernplanAblauf);
        assistent.planSchrittOeffnerSetzen((plan, schrittNr) -> zeigeLernplanAblauf(plan, null, null, schrittNr));
        if (planId != null && schritt != null) {
            assistent.schrittOeffnen(schritt);
        }
        assistent.entwurfOeffnerSetzen(entwurf -> zeigeLernplanAblauf(null, entwurf));
        assistent.planVomEntwurfOeffnerSetzen((plan, entwurf) -> zeigeLernplanAblauf(plan, null, entwurf));
        if (planId != null && zurueckEntwurfId != null) {
            assistent.zurueckZumEntwurfSetzen(() -> zeigeLernplanAblauf(null, zurueckEntwurfId));
        }
        if (planId == null) { // nur ein NEUER Plan wird zwischengespeichert; beim Bearbeiten gibt es keinen Entwurf
            EntwurfSteuerung steuerung = new EntwurfSteuerung(entwurfService, profilId);
            assistent.entwurfSteuerungSetzen(steuerung);
            if (entwurfId != null) {
                steuerung.fortsetzen(assistent, entwurfId);
            }
        }
        zeigeUnterseite(assistent, Navigationsziel.LERNPLANER);
    }

    /** Der Materialplan im Lern-Planer: dasselbe Formular wie im Modul-Panel; "Versuch planen ›" führt zur Versuchsseite des Moduls. */
    private MaterialZugriff materialZugriff() {
        Long profilId = aktuellesProfil.getId();
        de.studienplaner.service.MaterialplanService dienst = spring.getBean(de.studienplaner.service.MaterialplanService.class);
        return new MaterialZugriff() {
            @Override
            public java.util.Map<Long, de.studienplaner.model.ModulStatus> stati() {
                java.util.Map<Long, de.studienplaner.model.ModulStatus> karte = new java.util.HashMap<>();
                modulService.alleModule(profilId).forEach(z -> karte.put(z.id(), z.status()));
                return karte;
            }

            @Override
            public java.util.Map<Long, String> kurzstatus(java.util.Collection<Long> modulIds) {
                java.util.Map<Long, String> karte = new java.util.HashMap<>();
                modulIds.forEach(id -> karte.put(id, dienst.kurzstatus(id)));
                return karte;
            }

            @Override
            public void oeffnen(long modulId, String modulName) {
                MaterialplanDialog.zeigen(layout.getScene().getWindow(), dienst, profilId, modulId, modulName, kalenderService.heute());
            }

            @Override
            public void versuchPlanen(long modulId) {
                nav.geheZu(Navigationsziel.MODULE, modulId);
            }

            @Override
            public void klausurPlanerOeffnen(long modulId, Runnable rueckweg, int semester) {
                java.util.Optional<de.studienplaner.service.KlausurZeile> versuch = klausurService.geplanterVersuchOhneTermin(profilId, modulId);
                klausurPlanerOeffnen(modulId, rueckweg, versuch.map(v -> v.semester()).orElse(semester), versuch.map(v -> v.versuchId()).orElse(null));
            }

            @Override
            public void klausurPlanerOeffnen(long modulId, Runnable rueckweg, int semester, Long versuchId) {
                nav.geheZu(Navigationsziel.PLANER, new PlanerEinstieg(semester, rueckweg, modulId, true, versuchId));
            }
        };
    }

    private void zeigeOptionen() {
        zeigeOptionen(null);
    }

    /** @param reiter Name des Reiters (zum Beispiel "Lernplaner"); null = "Anzeige" */
    private void zeigeOptionen(Object reiter) {
        OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, aktuellesProfil.getId(), this::zeigeImportAblauf,
                navigationsleiste::tippsAktualisieren);
        ansicht.klausurImportOeffnerSetzen(() -> nav.geheZu(Navigationsziel.KLAUSUR_IMPORT));
        datenStart.ort().ifPresent(ort -> ansicht.datenOrteZeigen(
                new DatenOrdnerDialog.Angaben(ort, de.studienplaner.service.DatenPfad.einstellungsdatei(StudienplanerFx.class),
                        de.studienplaner.service.DatenPfad.standardDatenordner(StudienplanerFx.class)),
                geoeffneterOrdner().orElse(ort.datenordner()),
                de.studienplaner.service.DatenSicherungText.letzteZeile(de.studienplaner.service.DatenSicherung.letzte(ort))));
        ansicht.beispielSetzen(beispielAktion());
        ansicht.reiterOeffnen(reiter);
        zeigeUnterseite(ansicht, Navigationsziel.OPTIONEN);
    }

    /**
     * Das Beispielprofil in den Optionen: Anlegen und Löschen schreiben vorher ein SQL-Skript in den Sicherungsordner (wie vor dem Löschen doppelter Versuche);
     * ohne Sicherung wird nichts geändert.
     */
    private OptionenAnsicht.BeispielAktion beispielAktion() {
        de.studienplaner.service.BeispielProfil dienst = spring.getBean(de.studienplaner.service.BeispielProfil.class);
        java.util.function.Supplier<java.util.Optional<String>> sicherung = () -> datenStart.ort().flatMap(ort -> de.studienplaner.service.DatenExport.vorLoeschen(ort,
                java.time.LocalDateTime.now(), datei -> spring.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
                        .execute(de.studienplaner.service.DatenExport.skriptBefehl(datei)))).map(datei -> datei.getFileName().toString());
        return new OptionenAnsicht.BeispielAktion() {
            @Override
            public java.util.Optional<Long> vorhanden() {
                return dienst.vorhandenes();
            }

            @Override
            public java.util.Optional<String> anlegen() {
                if (sicherung.get().isEmpty()) {
                    return java.util.Optional.of(de.studienplaner.service.BeispielProfilText.SICHERUNG_FEHLT);
                }
                dienst.anlegen();
                return java.util.Optional.empty();
            }

            @Override
            public java.util.Optional<String> loeschen() {
                if (sicherung.get().isEmpty()) {
                    return java.util.Optional.of(de.studienplaner.service.BeispielProfilText.SICHERUNG_FEHLT);
                }
                dienst.loeschen();
                return java.util.Optional.empty();
            }
        };
    }

    private void zeigeImportAblauf() {
        ImportAblauf ablauf = neuerImportAblauf(this::zeigeOptionen, true);
        if (importEntwurfOeffnen(ablauf)) {
            zeigeUnterseite(ablauf, Navigationsziel.OPTIONEN);
        }
    }

    /** Verbindet den Import mit seinem Entwurf; besteht einer, fragt der Dialog. @return false = Abbrechen (der Import wird nicht geöffnet) */
    private boolean importEntwurfOeffnen(ImportAblauf ablauf) {
        EntwurfSteuerung steuerung = new EntwurfSteuerung(entwurfService, aktuellesProfil == null ? null : aktuellesProfil.getId());
        ablauf.entwurfSteuerungSetzen(steuerung);
        return steuerung.beimOeffnen(ablauf) != EntwurfSteuerung.Start.ABGEBROCHEN;
    }

    /** Der Import aus "Meine Profile" (ohne geöffnetes Profil, ohne Leiste); "Abbrechen" führt dorthin zurück. */
    private void zeigeImportAblaufVonProfilen() {
        if (!darfVerlassen()) {
            return;
        }
        ImportAblauf ablauf = neuerImportAblauf(this::zeigeProfilauswahl, false);
        if (!importEntwurfOeffnen(ablauf)) {
            return;
        }
        layout.setTop(null);
        layout.setCenter(ablauf);
    }

    /** @param ausOptionen true: gestartet in den Allgemeinen Optionen (Standardziel: das aktuelle Profil), sonst aus "Meine Profile" */
    private ImportAblauf neuerImportAblauf(Runnable zurueck, boolean ausOptionen) {
        ImportAblauf ablauf = new ImportAblauf(importService::importieren, this::importiertesProfilOeffnen, zurueck,
                HintergrundArbeit.THREAD, ImportAblauf.echteDialoge(), studiengangService::profilPruefen);
        ablauf.zielSetzen(new ImportAblauf.Ziele() {
            @Override
            public java.util.List<de.studienplaner.service.ProfilKurz> profile() {
                return importService.profile();
            }

            @Override
            public de.studienplaner.service.ImportErgebnis importieren(de.studienplaner.service.ImportPaket paket,
                                                                       de.studienplaner.service.ImportZiel ziel) {
                return importService.importieren(paket, ziel);
            }

            @Override
            public de.studienplaner.service.ImportErgaenzen.Plan plan(de.studienplaner.service.ImportPaket paket, Long profilId) {
                return importService.ergaenzenPlan(paket, profilId);
            }

            @Override
            public de.studienplaner.service.ErsetzenFolgen folgen(Long profilId) {
                return importService.ersetzenFolgen(profilId);
            }

            @Override
            public boolean hatBereichsLp(Long profilId) {
                return importService.bestand(profilId).bereiche().stream().anyMatch(b -> b.mindestCp() > 0);
            }
        }, ausOptionen && aktuellesProfil != null ? aktuellesProfil.getId() : null, ausOptionen);
        return ablauf;
    }

    /** Nach dem Import: das neue Profil öffnen (derselbe Weg wie der Profilwechsel). */
    private void importiertesProfilOeffnen(Long profilId) {
        statusAktualisieren.run();
        studiengangService.alleProfile().stream().filter(p -> p.getId().equals(profilId)).findFirst()
                .ifPresent(this::zeigeProfilmenue);
    }

    /** Die Seite Arbeit auf dem gewählten Reiter; die Leiste folgt jedem Reiterwechsel der Seite. */
    private void zeigeArbeit(Navigationsziel ziel) {
        JobTrackerAnsicht tracker = new JobTrackerAnsicht(jobService, aktuellesProfil);
        tracker.beiReiterwechsel(reiter -> {
            nav.setzeAktuell(reiter);
            navigationsleiste.anzeigen(aktuellesProfil, reiter);
        });
        if (nav.seiteZeigen(ziel, () -> {
            navigationsleiste.anzeigen(aktuellesProfil, ziel);
            layout.setCenter(SeitenRahmen.umhuellen(tracker));
        })) {
            tracker.reiterOeffnen(ziel);
        }
    }

    /** Esc verlässt die Leiste: Der Fokus geht an das erste bedienbare Element der Seite (sonst an die Seite selbst). */
    private void seiteFokussieren() {
        Node mitte = SeitenRahmen.seite(layout.getCenter());
        if (mitte == null) {
            return;
        }
        mitte.lookupAll("*").stream().filter(n -> n.isFocusTraversable() && n.isVisible() && !n.isDisabled())
                .findFirst().ifPresentOrElse(Node::requestFocus, mitte::requestFocus);
    }

    /** Liegt man schon auf Arbeit, wechselt nur der Reiter (Schutz und Rückfrage macht die Seite). */
    private void arbeitReiterWechseln(Navigationsziel ziel) {
        if (SeitenRahmen.seite(layout.getCenter()) instanceof JobTrackerAnsicht tracker) {
            tracker.reiterOeffnen(ziel);
        }
    }

    /** Link "Zu den Job-Profilen ›" im Einsatz-Formular des Kalenders: die Arbeit im Reiter "Job-Profile". */
    private void zeigeTaetigkeiten() {
        nav.geheZu(Navigationsziel.ARBEIT_JOBPROFILE);
    }

    /** Unterseite: das Profilformular im Modus "Bearbeiten", gefüllt mit dem aktuellen Profil. */
    private void zeigeProfilBearbeiten() {
        // Nach dem Speichern: geändertes Profil übernehmen. Abbrechen: einfach zurück zum Menü.
        // Löschen: dieselbe Methode wie das ✕ in der Profilauswahl, danach zur Profilauswahl.
        ProfilFormular formular = new ProfilFormular(studiengangService, statistikService,
                this::profilGeaendert, this::zeigeMenue,
                profilAuswahl::profilLoeschenMitRueckfrage, this::zeigeProfilauswahl, true);
        formular.bearbeiten(aktuellesProfil);
        // Eine Spalte (Klasse formular-spalte), mittig; die Seite selbst bleibt das Formular (Verlassbar, Schutz vor Datenverlust).
        zeigeUnterseite(Formularbausteine.formularSeite(formular), Navigationsziel.PROFIL_BEARBEITEN);
    }

    /**
     * Ersetzt das alte Profil-Objekt durch das gespeicherte. Danach werden Menü,
     * Navigationsleiste und alle Unterseiten mit dem neuen Objekt gebaut.
     */
    /**
     * Übernimmt ein geändertes Profil, ohne die Seite zu wechseln (z. B. aktuelles Semester im
     * Planer). Menü und Unterseiten, die danach gebaut werden, sehen den neuen Stand.
     */
    private void profilAktualisieren(Studiengang geaendert) {
        aktuellesProfil = geaendert;
        navigationsleiste.anzeigen(aktuellesProfil, nav.aktuell());
    }

    private void profilGeaendert(Studiengang geaendert) {
        aktuellesProfil = geaendert;
        statusAktualisieren.run();
        zeigeMenue();
    }

    /** Ebene 3: eine Unterseite; "Menü" und die Gruppen der Leiste sind hier aktiv. Fragt zuerst den Schutz. */
    private void zeigeUnterseite(Node seite, Navigationsziel ziel) {
        nav.seiteZeigen(ziel, () -> {
            navigationsleiste.anzeigen(aktuellesProfil, ziel);
            layout.setCenter(SeitenRahmen.umhuellen(seite));
        });
    }

    /** Vergleicht den echten Stand mit stand.txt vom letzten Beenden; leer bei Gleichstand, erster Installation und jedem Fehler. */
    private java.util.Optional<String> verlustWarnung() {
        try {
            // "Es fehlen Daten": mit dem Rückweg, dem neuesten SQL-Export (Pfad), wenn es einen gibt
            return datenStart.ort().flatMap(ort -> de.studienplaner.service.DatenStandPruefung.pruefen(
                    de.studienplaner.service.DatenStandDatei.lesen(ort),
                    spring.getBean(de.studienplaner.service.DatenStandService.class).aktuell())
                    .map(warnung -> de.studienplaner.service.DatenSicherungText.mitExport(warnung,
                            de.studienplaner.service.DatenExport.neuester(ort))));
        } catch (RuntimeException keinVergleich) {
            return java.util.Optional.empty();
        }
    }

    /**
     * Läuft beim Schließen des Fensters (Fenster-X; ein hartes Beenden des Prozesses führt dies nicht aus): Stand nach stand.txt,
     * CHECKPOINT SYNC, Spring und Datenbank schließen, danach die Kopie "-sauber" ({@code DatenBeenden}). Nie blockierend.
     */
    @Override
    public void stop() {
        if (spring == null) { // der Start ist gescheitert, bevor Spring stand: nichts zu beenden
            return;
        }
        de.studienplaner.service.DatenBeenden.beenden(datenStart.ort(), datenStart.winzig(),
                () -> spring.getBean(de.studienplaner.service.DatenStandService.class).aktuell(),
                () -> spring.getBean(org.springframework.jdbc.core.JdbcTemplate.class).execute("CHECKPOINT SYNC"),
                datei -> spring.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
                        .execute(de.studienplaner.service.DatenExport.skriptBefehl(datei)), // SQL-Export, solange die Datenbank offen ist
                spring::close, java.time.LocalDateTime.now(), de.studienplaner.service.DatenZaehler::ausDatei);
        de.studienplaner.service.DatenSperre.freigeben(); // zuletzt: erst nach Schließen, Export und Prüfung darf ein neuer Start öffnen
    }
}    private void zeigeImportAblauf() {
        ImportAblauf ablauf = neuerImportAblauf(this::zeigeOptionen, true);
        if (importEntwurfOeffnen(ablauf)) {
            zeigeUnterseite(ablauf, Navigationsziel.OPTIONEN);
        }
    }

    /** Verbindet den Import mit seinem Entwurf; besteht einer, fragt der Dialog. @return false = Abbrechen (der Import wird nicht geöffnet) */
    private boolean importEntwurfOeffnen(ImportAblauf ablauf) {
        EntwurfSteuerung steuerung = new EntwurfSteuerung(entwurfService, aktuellesProfil == null ? null : aktuellesProfil.getId());
        ablauf.entwurfSteuerungSetzen(steuerung);
        return steuerung.beimOeffnen(ablauf) != EntwurfSteuerung.Start.ABGEBROCHEN;
    }

    /** Der Import aus "Meine Profile" (ohne geöffnetes Profil, ohne Leiste); "Abbrechen" führt dorthin zurück. */
    private void zeigeImportAblaufVonProfilen() {
        if (!darfVerlassen()) {
            return;
        }
        ImportAblauf ablauf = neuerImportAblauf(this::zeigeProfilauswahl, false);
        if (!importEntwurfOeffnen(ablauf)) {
            return;
        }
        layout.setTop(null);
        layout.setCenter(ablauf);
    }

    /** @param ausOptionen true: gestartet in den Allgemeinen Optionen (Standardziel: das aktuelle Profil), sonst aus "Meine Profile" */
    private ImportAblauf neuerImportAblauf(Runnable zurueck, boolean ausOptionen) {
        ImportAblauf ablauf = new ImportAblauf(importService::importieren, this::importiertesProfilOeffnen, zurueck,
                HintergrundArbeit.THREAD, ImportAblauf.echteDialoge(), studiengangService::profilPruefen);
        ablauf.zielSetzen(new ImportAblauf.Ziele() {
            @Override
            public java.util.List<de.studienplaner.service.ProfilKurz> profile() {
                return importService.profile();
            }

            @Override
            public de.studienplaner.service.ImportErgebnis importieren(de.studienplaner.service.ImportPaket paket,
                                                                       de.studienplaner.service.ImportZiel ziel) {
                return importService.importieren(paket, ziel);
            }

            @Override
            public de.studienplaner.service.ImportErgaenzen.Plan plan(de.studienplaner.service.ImportPaket paket, Long profilId) {
                return importService.ergaenzenPlan(paket, profilId);
            }

            @Override
            public de.studienplaner.service.ErsetzenFolgen folgen(Long profilId) {
                return importService.ersetzenFolgen(profilId);
            }

            @Override
            public boolean hatBereichsLp(Long profilId) {
                return importService.bestand(profilId).bereiche().stream().anyMatch(b -> b.mindestCp() > 0);
            }
        }, ausOptionen && aktuellesProfil != null ? aktuellesProfil.getId() : null, ausOptionen);
        return ablauf;
    }

    /** Nach dem Import: das neue Profil öffnen (derselbe Weg wie der Profilwechsel). */
    private void importiertesProfilOeffnen(Long profilId) {
        statusAktualisieren.run();
        studiengangService.alleProfile().stream().filter(p -> p.getId().equals(profilId)).findFirst()
                .ifPresent(this::zeigeProfilmenue);
    }

    /** Die Seite Arbeit auf dem gewählten Reiter; die Leiste folgt jedem Reiterwechsel der Seite. */
    private void zeigeArbeit(Navigationsziel ziel) {
        JobTrackerAnsicht tracker = new JobTrackerAnsicht(jobService, aktuellesProfil);
        tracker.beiReiterwechsel(reiter -> {
            nav.setzeAktuell(reiter);
            navigationsleiste.anzeigen(aktuellesProfil, reiter);
        });
        if (nav.seiteZeigen(ziel, () -> {
            navigationsleiste.anzeigen(aktuellesProfil, ziel);
            layout.setCenter(SeitenRahmen.umhuellen(tracker));
        })) {
            tracker.reiterOeffnen(ziel);
        }
    }

    /** Esc verlässt die Leiste: Der Fokus geht an das erste bedienbare Element der Seite (sonst an die Seite selbst). */
    private void seiteFokussieren() {
        Node mitte = SeitenRahmen.seite(layout.getCenter());
        if (mitte == null) {
            return;
        }
        mitte.lookupAll("*").stream().filter(n -> n.isFocusTraversable() && n.isVisible() && !n.isDisabled())
                .findFirst().ifPresentOrElse(Node::requestFocus, mitte::requestFocus);
    }

    /** Liegt man schon auf Arbeit, wechselt nur der Reiter (Schutz und Rückfrage macht die Seite). */
    private void arbeitReiterWechseln(Navigationsziel ziel) {
        if (SeitenRahmen.seite(layout.getCenter()) instanceof JobTrackerAnsicht tracker) {
            tracker.reiterOeffnen(ziel);
        }
    }

    /** Link "Zu den Job-Profilen ›" im Einsatz-Formular des Kalenders: die Arbeit im Reiter "Job-Profile". */
    private void zeigeTaetigkeiten() {
        nav.geheZu(Navigationsziel.ARBEIT_JOBPROFILE);
    }

    /** Unterseite: das Profilformular im Modus "Bearbeiten", gefüllt mit dem aktuellen Profil. */
    private void zeigeProfilBearbeiten() {
        // Nach dem Speichern: geändertes Profil übernehmen. Abbrechen: einfach zurück zum Menü.
        // Löschen: dieselbe Methode wie das ✕ in der Profilauswahl, danach zur Profilauswahl.
        ProfilFormular formular = new ProfilFormular(studiengangService, statistikService,
                this::profilGeaendert, this::zeigeMenue,
                profilAuswahl::profilLoeschenMitRueckfrage, this::zeigeProfilauswahl, true);
        formular.bearbeiten(aktuellesProfil);
        // Eine Spalte (Klasse formular-spalte), mittig; die Seite selbst bleibt das Formular (Verlassbar, Schutz vor Datenverlust).
        zeigeUnterseite(Formularbausteine.formularSeite(formular), Navigationsziel.PROFIL_BEARBEITEN);
    }

    /**
     * Ersetzt das alte Profil-Objekt durch das gespeicherte. Danach werden Menü,
     * Navigationsleiste und alle Unterseiten mit dem neuen Objekt gebaut.
     */
    /**
     * Übernimmt ein geändertes Profil, ohne die Seite zu wechseln (z. B. aktuelles Semester im
     * Planer). Menü und Unterseiten, die danach gebaut werden, sehen den neuen Stand.
     */
    private void profilAktualisieren(Studiengang geaendert) {
        aktuellesProfil = geaendert;
        navigationsleiste.anzeigen(aktuellesProfil, nav.aktuell());
    }

    private void profilGeaendert(Studiengang geaendert) {
        aktuellesProfil = geaendert;
        statusAktualisieren.run();
        zeigeMenue();
    }

    /** Ebene 3: eine Unterseite; "Menü" und die Gruppen der Leiste sind hier aktiv. Fragt zuerst den Schutz. */
    private void zeigeUnterseite(Node seite, Navigationsziel ziel) {
        nav.seiteZeigen(ziel, () -> {
            navigationsleiste.anzeigen(aktuellesProfil, ziel);
            layout.setCenter(SeitenRahmen.umhuellen(seite));
        });
    }

    /** Vergleicht den echten Stand mit stand.txt vom letzten Beenden; leer bei Gleichstand, erster Installation und jedem Fehler. */
    private java.util.Optional<String> verlustWarnung() {
        try {
            // "Es fehlen Daten": mit dem Rückweg, dem neuesten SQL-Export (Pfad), wenn es einen gibt
            return datenStart.ort().flatMap(ort -> de.studienplaner.service.DatenStandPruefung.pruefen(
                    de.studienplaner.service.DatenStandDatei.lesen(ort),
                    spring.getBean(de.studienplaner.service.DatenStandService.class).aktuell())
                    .map(warnung -> de.studienplaner.service.DatenSicherungText.mitExport(warnung,
                            de.studienplaner.service.DatenExport.neuester(ort))));
        } catch (RuntimeException keinVergleich) {
            return java.util.Optional.empty();
        }
    }

    /**
     * Läuft beim Schließen des Fensters (Fenster-X; ein hartes Beenden des Prozesses führt dies nicht aus): Stand nach stand.txt,
     * CHECKPOINT SYNC, Spring und Datenbank schließen, danach die Kopie "-sauber" ({@code DatenBeenden}). Nie blockierend.
     */
    @Override
    public void stop() {
        if (spring == null) { // der Start ist gescheitert, bevor Spring stand: nichts zu beenden
            return;
        }
        de.studienplaner.service.DatenBeenden.beenden(datenStart.ort(), datenStart.winzig(),
                () -> spring.getBean(de.studienplaner.service.DatenStandService.class).aktuell(),
                () -> spring.getBean(org.springframework.jdbc.core.JdbcTemplate.class).execute("CHECKPOINT SYNC"),
                datei -> spring.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
                        .execute(de.studienplaner.service.DatenExport.skriptBefehl(datei)), // SQL-Export, solange die Datenbank offen ist
                spring::close, java.time.LocalDateTime.now(), de.studienplaner.service.DatenZaehler::ausDatei);
        de.studienplaner.service.DatenSperre.freigeben(); // zuletzt: erst nach Schließen, Export und Prüfung darf ein neuer Start öffnen
    }
}
