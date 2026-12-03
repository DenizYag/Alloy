package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.FensterText;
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
                .headless(false) // AWT ohne headless (z. B. Ordner öffnen über Desktop); Spring Boot setzt sonst java.awt.headless=true
                .run();
        notifyPreloader(new javafx.application.Preloader.ProgressNotification(0.75)); // Runde 10: Datenbank steht, Ladebalken weiter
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
            notifyPreloader(new StartAnimation.Fertig());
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
        // Runde 10: „Animationen“ gilt für die ganze App (Übergänge, Hintergrund) und für den nächsten Start (StartAnimation liest den Merker)
        Bewegung.an = () -> {
            try {
                return einstellungService.global(de.studienplaner.service.Option.ANIMATION) == 1;
            } catch (RuntimeException unlesbar) {
                return true;
            }
        };
        importService = spring.getBean(ImportService.class);

        // Unten: Statusleiste (bleibt auf allen Seiten)
        Label status = new Label();
        status.setPadding(new Insets(6, 10, 6, 10));
        // Kleine Hilfsfunktion (Lambda), damit wir den Text nach dem Speichern neu setzen können.
        statusAktualisieren = () -> status.setText(
                de.studienplaner.service.FensterText.profile(studiengangService.alleProfile().size()));
        statusAktualisieren.run();
        // Unten bleibt der feste Platz für den Profilzähler; die Meldungen liegen als Overlay darüber (Statusband).
        // Runde 10: links die Profile, rechts immer die Version der App
        Label version = new Label(de.studienplaner.service.FensterText.version());
        version.setPadding(new Insets(6, 10, 6, 10));
        version.getStyleClass().add("fuss-version");
        javafx.scene.layout.Region fussLuecke = new javafx.scene.layout.Region();
        HBox.setHgrow(fussLuecke, javafx.scene.layout.Priority.ALWAYS);
        HBox statusleiste = new HBox(10, status, fussLuecke, version);
        statusleiste.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        layout.setBottom(statusleiste);
        // Die Leiste und ihre Liste (Overlay, kein Popup) entstehen vor dem Fenster: Die Liste liegt über dem Inhalt, unter dem Statusband.
        navigationsleiste = new Navigationsleiste(nav::geheZu, () -> nav.geheZu(Navigationsziel.PROFIL_BEARBEITEN),
                () -> nav.geheZu(Navigationsziel.OPTIONEN), this::zeigeProfilauswahl);
        navigationsleiste.kontextNavigationSetzen(nav::geheZu);
        navigationsleiste.fokusZumInhalt(this::seiteFokussieren);
        navigationsleiste.tippsAnSetzen(() -> aktuellesProfil != null && einstellungService.tippsAn(aktuellesProfil.getId()));
        navigationen();
        // Runde 11 (offen A4): scheitert der Aufbau einer Seite, sagt das Statusband es; ins Log nur Klasse und Stelle, nie die Meldung (Daten)
        nav.aufbauFehlerSetzen((ziel, fehler) -> {
            org.slf4j.LoggerFactory.getLogger(StudienplanerFx.class).error("Seite {} nicht aufgebaut: {}", ziel,
                    de.studienplaner.service.FehlerProtokoll.kurz(fehler));
            Statusband.zeigen(MeldungBox.Typ.FEHLER, de.studienplaner.service.NavigationText.seiteNichtGeoeffnet(ziel));
        });
        himmel = new SternenHimmel(1280, 820);
        suche = new SuchEbene(nav::geheZu); // Phase 2 (9): Schnellsuche über dem Inhalt, unter Sprechblase und Statusband
        StackPane wurzel = new StackPane(himmel, layout, // Runde 10 (Teil 9): Weltraum hinter allem
                 navigationsleiste.overlay(), suche, Sprechblase.installieren(), Statusband.installieren());

        // Methodenverweise wie this::zeigeProfilmenue: Die Seiten rufen sie auf,
        // ohne das Hauptfenster selbst zu kennen.
        profilAuswahl = new ProfilAuswahl(studiengangService, statistikService, statusAktualisieren, this::zeigeProfilmenue);
        // Runde 9 (6a): „Neues Profil erstellen“ = Onboarding-Fenster; danach öffnet das neue Profil
        profilAuswahl.onboardingSetzen(() -> OnboardingFenster.zeigen(layout.getScene() == null ? null : layout.getScene().getWindow(),
                studiengangService, leben(), einstellungService, spring.getBean(de.studienplaner.service.EntwurfService.class), neu -> {
                    profilAuswahl.neuLaden();
                    statusAktualisieren.run();
                    zeigeProfilmenue(neu);
                }));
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

        stage.setTitle(FensterText.NAME);
        // Feste Größe 1280 x 820: Das Fenster lässt sich weder ziehen noch maximieren,
        // alle Layouts sind für diese Größe gerechnet (820 statt 760, damit das Zeitraster im Kalender
        // mindestens 19 px pro Stunde bekommt).
        // Runde 10: eigene Titelleiste (nur − und ✕) über dem Inhalt; der Inhalt bleibt 1280 x 820
        stage.initStyle(javafx.stage.StageStyle.UNDECORATED);
        BorderPane fenster = new BorderPane(wurzel);
        fenster.setTop(new FensterLeiste(stage, this::beendenFragen));
        fenster.getStyleClass().add("fenster-rahmen");
        var flaeche = javafx.stage.Screen.getPrimary().getVisualBounds();
        double faktor = de.studienplaner.service.FensterMass.faktor(flaeche.getWidth(), flaeche.getHeight());
        Scene szene;
        if (faktor < 1) {
            // Kleiner Bildschirm: Layouts bleiben 1280 x 820, nur das Bild wird verkleinert.
            // Die Pane-Wurzel trägt .root (Hintergrund, Akzentfarbe); das Fenster selbst wird nicht mehr von ihr vergrößert.
            fenster.setManaged(false);
            fenster.resize(1280, 820 + FensterLeiste.HOEHE);
            fenster.getTransforms().add(new javafx.scene.transform.Scale(faktor, faktor, 0, 0));
            szene = new Scene(new javafx.scene.layout.Pane(fenster), 1280 * faktor, (820 + FensterLeiste.HOEHE) * faktor);
            stage.setX(flaeche.getMinX());
            stage.setY(flaeche.getMinY());
        } else {
            szene = new Scene(fenster, 1280, 820 + FensterLeiste.HOEHE);
        }
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        // Eine zentrale Leerklick-Regel für alle Seiten (Leerklick).
        Leerklick.installieren(szene);
        effizienzTasten(szene);
        stage.setScene(szene);
        stage.setResizable(false);
        if (Bewegung.an.getAsBoolean()) { // Runde 10: weicher Übergang von der Startanimation ins Fenster
            wurzel.setOpacity(0);
            stage.setOnShown(e -> Bewegung.blenden(wurzel, true));
        }
        // Das Kreuz des Fensters fragt wie jeder Seitenwechsel; bei "Abbrechen" bleibt das Fenster offen.
        stage.setOnCloseRequest(event -> {
            event.consume(); // Block G: "X" fragt "Die App wird beendet." und beendet dann ausdrücklich
            beendenFragen();
        });
        fensterVerhaltenEinrichten(stage);
        stage.show();
        notifyPreloader(new StartAnimation.Fertig()); // Runde 10: die Startanimation endet erst, wenn das Fenster steht
        Vorwaermen.imLeerlauf(); // die erste Seite jeder Art soll nicht das Zehnfache der folgenden kosten
        preisTaktStarten();
        exportTaktStarten();
        erinnerungenStarten();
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
        AppBereiche.ausSetzen(java.util.Set.of()); // ohne Profil sind alle Bereiche an
        Akzent.anwenden(de.studienplaner.service.AkzentFarbe.TUERKIS); // Runde 15d
        erinnerungProfil = null;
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
        // Die Bereiche gelten je Profil: Leiste, Kacheln, Tipps und Links fragen danach das Register.
        AppBereiche.ausSetzen(einstellungService.bereicheAus(profil.getId()));
        // Runde 15d: die Akzentfarbe gilt je Profil
        Akzent.anwenden(de.studienplaner.service.AkzentFarbe.von(
                einstellungService.datenLesen(profil.getId(), de.studienplaner.service.AkzentFarbe.EINSTELLUNG).orElse(null)));
        profilGeoeffnetEffizienz(profil.getId());
        if (darfVerlassen()) {
            menueAufbauen(true);
        }
    }

    /**
     * Ein Bereich wurde in den Einstellungen umgeschaltet: Register, Leiste und Tipps folgen sofort. Gehört die offene Seite jetzt zu
     * einem ausgeschalteten Bereich, geht es ins Menü (mit grüner Meldung); sonst kommt die Meldung zum Schalter.
     */
    private void bereicheGeaendert(String meldung) {
        AppBereiche.ausSetzen(einstellungService.bereicheAus(aktuellesProfil.getId()));
        if (nav.unsichtbarVerlassen()) {
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.BereichText.SEITE_AUS);
            return;
        }
        navigationsleiste.anzeigen(aktuellesProfil, nav.aktuell());
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, meldung);
    }

    /** Ebene 2: Menü des aktuellen Profils. */
    private void zeigeMenue() {
        if (!darfVerlassen()) {
            return;
        }
        menueAufbauen(false);
    }

    /** Baut das Menü; {@code profilGeoeffnet}: das Profil wurde eben geöffnet (nur dann kann die Checkliste zum Monatsende erscheinen). */
    private void menueAufbauen(boolean profilGeoeffnet) {
        nav.setzeAktuell(Navigationsziel.MENUE);
        navigationsleiste.anzeigen(aktuellesProfil, Navigationsziel.MENUE);
        layout.setTop(navigationsleiste);
        // Jede Kachel bekommt ein Lambda, das die passende Unterseite erst beim Klick erzeugt.
        // Das Lambda liest aktuellesProfil in diesem Moment, also immer den neuesten Stand.
        // Erreichte CP rechnet der StatistikService (Startwert + alle bestandenen Module).
        int erreichteCp = statistikService.statistikVon(aktuellesProfil.getId()).erreichteCp();
        // Weisheit des Tages: ein Lernsatz aus WeisheitText, deterministisch nach dem heutigen Datum (kein Internet).
        de.studienplaner.service.WeisheitText.Zitat zitat = de.studienplaner.service.WeisheitText.fuer(kalenderService.heute());
        // Die Kacheln kommen aus dem Bereich-Register (nur eingeschaltete Bereiche); jede wechselt über den einen Weg geheZu.
        // Phase 2 (Gruppe A): nächster Schritt, Lern-Serie, neue Erfolge und Wochenrückblick aus einem Aufruf
        de.studienplaner.service.MotivationService.MenueDaten motivation = spring.getBean(de.studienplaner.service.MotivationService.class)
                .menue(aktuellesProfil.getId());
        navigationsleiste.level(motivation.level()); // Runde 15d: Level-Badge oben neben dem Profil-Knopf
        ProfilMenue menue = new ProfilMenue(aktuellesProfil, erreichteCp, ziel -> () -> nav.geheZu(ziel),
                zitat,
                // Rechte Spalte: Info-Box "Heute" (zeigt heute; "Im Kalender öffnen" geht in die Tagesansicht) und unten die Box "Dieses Semester".
                menueSeitenleiste(), menueMotivation(motivation));
        menue.setErsteSchritte(spring.getBean(de.studienplaner.service.ErsteSchritte.class).zeilen(aktuellesProfil.getId()), ziel -> () -> nav.geheZu(ziel));
        layout.setCenter(menue);
        motivationMelden(motivation, profilGeoeffnet);
    }

    // ---------- Phase 2 (Gruppe A): Motivation im Menü

    private javafx.scene.control.Dialog<Void> wochenDialog;
    private MonatsabschlussDialog monatsDialog;

    private ProfilMenue.Motivation menueMotivation(de.studienplaner.service.MotivationService.MenueDaten m) {
        Navigationsziel ziel = m.schritt().ziel();
        de.studienplaner.service.LernSerie.Ergebnis serie = m.serie();
        boolean mitSerie = serie != null && serie.aktuell() > 0;
        return new ProfilMenue.Motivation(m.schritt().text(), ziel == null ? null : () -> nav.geheZu(ziel),
                mitSerie ? de.studienplaner.service.MotivationText.serie(serie.aktuell()) : null,
                mitSerie ? de.studienplaner.service.MotivationText.serieTooltip(serie.rekord(), serie.heuteErfuellt()) : null);
    }

    /**
     * Neue Erfolge als Meldung; dazu höchstens ein automatischer Dialog ({@link de.studienplaner.service.AutoDialogRegel}: Checkliste zum
     * Monatsende vor Wochenrückblick, nie in Tests mit -Dtestruhe=an).
     */
    private void motivationMelden(de.studienplaner.service.MotivationService.MenueDaten m, boolean profilGeoeffnet) {
        Long profil = aktuellesProfil.getId();
        javafx.application.Platform.runLater(() -> {
            String meldung = de.studienplaner.service.MotivationText.meldung(m.neueErfolge(), m.aufgestiegen() ? m.level().level() : null);
            if (meldung != null) {
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, meldung);
            }
            if (!de.studienplaner.service.StartAblauf.zeigen(true, System.getProperty("testruhe")) || layout.getScene() == null) {
                return;
            }
            var stand = profilGeoeffnet ? monatsabschlussFaellig(profil) : java.util.Optional.<de.studienplaner.service.Monatsabschluss.Stand>empty();
            boolean offen = (wochenDialog != null && wochenDialog.isShowing()) || (monatsDialog != null && monatsDialog.offen());
            var dialog = de.studienplaner.service.AutoDialogRegel.waehlen(stand.isPresent(), m.rueckblick() != null, offen);
            if (dialog.isEmpty()) {
                return;
            }
            switch (dialog.get()) {
                case MONATSABSCHLUSS -> monatsabschlussZeigen(profil, stand.get());
                case WOCHENRUECKBLICK -> wochenDialog = WochenRueckblickDialog.zeigen(layout.getScene().getWindow(), m.rueckblick(),
                        () -> spring.getBean(de.studienplaner.service.MotivationService.class).rueckblickGeschlossen(profil));
            }
        });
    }

    /** Runde 13c: Abstand zwischen „Heute“ und „Dieses Semester“ (8 statt 12, damit „Heute“ vier Einträge zeigt). */
    static final double MENUE_SPALTE_ABSTAND = 8;

    /** Die rechte Spalte des Menüs: oben die Box "Heute" (füllt den Platz), unten die Box "Dieses Semester". */
    private javafx.scene.layout.VBox menueSeitenleiste() {
        de.studienplaner.service.NachholenService nachholen = spring.getBean(de.studienplaner.service.NachholenService.class);
        Long profilId = aktuellesProfil.getId();
        // Eine Vorschau "Überfälliges nachholen" für Karte "Heute" und Lern-Planer; danach rechnen alle Anzeigen neu.
        Runnable nachholenOeffnen = () -> NachholenDialog.zeigen(layout.getScene().getWindow(), nachholen, profilId, Fortschrittsmelder::melden);
        // Nachholen und Abschnitt "Überfällig" gehören zum Lern-Planer (Register); Überfälliges steht im Menü nur in "Heute" (Runde 13).
        // P5: die Karte bekommt alle Quellen beim Aufbau und rechnet die Überfällig-Liste je Aufbau und Meldung einmal (der Knopf zählt dieselbe).
        boolean lernen = AppBereiche.sichtbar(Navigationsziel.LERNPLANER);
        TagesBox heute = tagesBox(lernen ? () -> nachholen.ueberfaelligeZeilen(profilId) : null, lernen ? nachholenOeffnen : null);
        javafx.scene.layout.VBox.setVgrow(heute, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.VBox leiste = new javafx.scene.layout.VBox(MENUE_SPALTE_ABSTAND, heute);
        // Runde 13 (P4): Box "Dieses Semester" nur mit Studium (Module), der Lernplan-Teil nur mit sichtbarem Lern-Planer.
        if (AppBereiche.sichtbar(Navigationsziel.PLANER)) {
            leiste.getChildren().add(new SemesterBox(studiengangService, lernen ? nachholen : null, profilId,
                    () -> nav.geheZu(Navigationsziel.PLANER), () -> nav.geheZu(Navigationsziel.LERNPLANER),
                    p -> { // Runde 14 (B7): nach „Erhöhen“ der Rückblick auf das abgeschlossene Semester
                        profilGeaendert(p);
                        semesterRueckblick(p.getAktuellesSemester() - 1);
                    },
                    // Runde 13c: „Termin eintragen“ öffnet den Klausur-Planer mit dem Modul (wie „Versuch planen“ im Modul-Panel), zurück ins Menü
                    modulId -> nav.geheZu(Navigationsziel.PLANER, PlanerEinstieg.fuerModul(klausurService.geplanterVersuchOhneTermin(profilId, modulId),
                            aktuellesProfil.getAktuellesSemester(), () -> nav.geheZu(Navigationsziel.MENUE), modulId))));
        }
        leiste.setMinWidth(TagesBox.BREITE);
        leiste.setPrefWidth(TagesBox.BREITE);
        leiste.setMaxWidth(TagesBox.BREITE);
        return leiste;
    }

    /** Das Ziehen im Kalender speichert über den Lern-Planer-Dienst (er liefert auch die weichen Warnungen der Lerneinheiten). */
    private KalenderAnsicht kalenderVerdrahtet(KalenderAnsicht ansicht) {
        ansicht.verschiebenSetzen((termin, datum, beginn) -> lernplanService.kalenderVerschieben(aktuellesProfil.getId(), termin, datum, beginn));
        ansicht.importOeffnerSetzen(() -> nav.geheZu(Navigationsziel.ICS_IMPORT));
        de.studienplaner.service.IcsImportService ics = spring.getBean(de.studienplaner.service.IcsImportService.class);
        Long profil = aktuellesProfil.getId();
        ansicht.importAlleSetzen(new ImportTerminPanel.AlleZuordnen() {
            @Override
            public List<Long> gleiche(Long eintragId) {
                return ics.gleicheTermine(profil, eintragId);
            }

            @Override
            public void zuordnen(Long eintragId, Long modulId) {
                ics.alleZuordnen(profil, eintragId, modulId);
            }
        });
        return ansicht;
    }

    /** Die Info-Box "Heute"; fehlt bei einer aktuellen Klausur der Termin, zeigt sie den Hinweis auf den Klausur-Termin-Import. */
    private TagesBox tagesBox(java.util.function.Supplier<List<de.studienplaner.service.TagesZeilen.TagesZeile>> ueberfaellig, Runnable nachholenOeffnen) {
        TagesBox.Quellen quellen = new TagesBox.Quellen(null, null, ueberfaellig, nachholenOeffnen);
        if (AppBereiche.sichtbar(Navigationsziel.NOTIZEN)) { // Block G: fällige To-dos nur mit Bereich Produktivität
            de.studienplaner.service.ProduktivService produktiv = spring.getBean(de.studienplaner.service.ProduktivService.class);
            Long profil = aktuellesProfil.getId();
            quellen = new TagesBox.Quellen(() -> produktiv.faellige(profil), id -> produktiv.todoErledigt(id, true), ueberfaellig, nachholenOeffnen);
        }
        return new TagesBox(kalenderService, aktuellesProfil.getId(),
                        tag -> zeigeUnterseite(kalenderVerdrahtet(new KalenderAnsicht(kalenderService, jobService, modulService,
                                klausurService, einstellungService, aktuellesProfil, taetigkeitenLink(), tag)),
                                Navigationsziel.KALENDER),
                        termin -> zeigeUnterseite(kalenderVerdrahtet(new KalenderAnsicht(kalenderService, jobService, modulService,
                                klausurService, einstellungService, aktuellesProfil, taetigkeitenLink(), termin)),
                                Navigationsziel.KALENDER),
                        new KachelSymbole(kalenderService, jobService), quellen);
    }

    /**
     * Legt fest, wie jedes Ziel der Navigation gebaut wird. Die Seiten entstehen erst beim Wechsel (mit dem Profil von
     * diesem Moment); alle laufen über {@link #zeigeUnterseite}, also über den Schutz.
     */
    private void navigationen() {
        nav.registrieren(Navigationsziel.MENUE, this::zeigeMenue);
        // Runde 9/10: ohne Studium zeigen die Seiten von Studium und der Lern-Planer „Studium noch nicht angelegt“
        nav.studiumFehltSetzen(ziel -> aktuellesProfil != null && !aktuellesProfil.isStudiumAngelegt()
                && (AppBereiche.besitzer(ziel).map(b -> b == AppBereiche.STUDIUM).orElse(false) || ziel == Navigationsziel.LERNPLANER),
                ziel -> zeigeUnterseite(studiumFehltSeite(ziel), ziel));
        nav.registrieren(Navigationsziel.MODULBEREICHE, () -> zeigeUnterseite(
                new ModulbereichAnsicht(modulbereichService, statistikService, aktuellesProfil), Navigationsziel.MODULBEREICHE));
        // Kontext: eine Modul-Nummer (Long) öffnet gleich die Versuchsseite dieses Moduls ("Versuch planen ›" im Materialplan-Link)
        nav.registrierenMitKontext(Navigationsziel.MODULE, kontext -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, aktuellesProfil);
            // Link "Materialplan ›" im Modul-Panel: Folien und Übungsblätter planen (Fenster neben dem Hauptfenster); gehört zu Lernen.
            if (AppBereiche.sichtbar(Navigationsziel.LERNPLANER)) {
                ansicht.materialplanOeffnerSetzen(z -> MaterialplanDialog.zeigen(layout.getScene().getWindow(),
                        spring.getBean(de.studienplaner.service.MaterialplanService.class), aktuellesProfil.getId(), z.id(), z.name(),
                        kalenderService.heute()));
            }
            if (AppBereiche.sichtbar(Navigationsziel.PROGNOSE)) { // Runde 14 (B8): Notenbedarf mit der gemerkten Zielnote
                ansicht.notenbedarfSetzen(modulId -> prognoseService.notenbedarf(aktuellesProfil.getId(), modulId));
            }
            // "Versuch planen ›": der Klausur-Planer mit diesem Modul und seinem Semester; "Abbrechen" führt zurück zum Modul-Panel.
            ansicht.planerOeffnerSetzen(z -> {
                // Ein geplanter Versuch ohne Termin öffnet gleich zum Bearbeiten (in seinem Semester), sonst "Versuch hinzufügen" mit diesem Modul.
                nav.geheZu(Navigationsziel.PLANER, PlanerEinstieg.fuerModul(klausurService.geplanterVersuchOhneTermin(aktuellesProfil.getId(), z.id()),
                        aktuellesProfil.getAktuellesSemester(), () -> nav.geheZu(Navigationsziel.MODULE), z.id()));
            });
            if (AppBereiche.sichtbar(Navigationsziel.NOTIZEN)) { // Runde 15: Notizen je Modul
                de.studienplaner.service.ProduktivService notizen = spring.getBean(de.studienplaner.service.ProduktivService.class);
                ansicht.notizenOeffnerSetzen(modulId -> notizen.notizAnzahl(aktuellesProfil.getId(), modulId),
                        z -> nav.geheZu(Navigationsziel.NOTIZEN, z.id()));
            }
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
            if (AppBereiche.sichtbar(Navigationsziel.LERNPLANER)) { // Spalten Lernplan und Bilanz, Lernbilanz-Panel: Bereich Lernen
                ansicht.lernplanNamenSetzen(nr -> lernplanService.planNamenImSemester(aktuellesProfil.getId(), nr));
                ansicht.lernbilanzSetzen(nr -> lernplanService.lernbilanz(aktuellesProfil.getId(), nr));
                ansicht.lernbilanzPanelSetzen(lernplanService::lernbilanzPanel, () -> nav.geheZu(Navigationsziel.LERNPLANER),
                        b -> lernplanService.ausPlanNehmen(b.planId(), b.modulId()));
                ansicht.bereitschaftSetzen(() -> lernplanService.bereitschaft(aktuellesProfil.getId())); // Runde 14 (B5)
            }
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
        nav.registrieren(Navigationsziel.ICS_IMPORT, () -> {
            IcsImportAnsicht ansicht = new IcsImportAnsicht(spring.getBean(de.studienplaner.service.IcsImportService.class), aktuellesProfil.getId(),
                    () -> nav.geheZu(Navigationsziel.KALENDER));
            if (AppBereiche.sichtbar(Navigationsziel.KLAUSUR_IMPORT)) { // ohne Studium kein Link zum Klausur-Termin-Import
                ansicht.klausurImportOeffnerSetzen(() -> nav.geheZu(Navigationsziel.KLAUSUR_IMPORT));
            }
            EntwurfSteuerung steuerung = new EntwurfSteuerung(entwurfService, aktuellesProfil.getId());
            ansicht.entwurfSteuerungSetzen(steuerung);
            if (steuerung.beimOeffnen(ansicht) != EntwurfSteuerung.Start.ABGEBROCHEN) {
                zeigeUnterseite(ansicht, Navigationsziel.ICS_IMPORT);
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
            planer.semesterErhoehtSetzen(this::semesterRueckblick); // Runde 14 (B7)
            if (AppBereiche.sichtbar(Navigationsziel.LERNPLANER)) {
                planer.lernplanNamenSetzen(nr -> lernplanService.planNamenImSemester(aktuellesProfil.getId(), nr));
            }
            if (semester instanceof PlanerEinstieg e) {
                planer.einstiegAnwenden(e);
            }
            zeigeUnterseite(planer, Navigationsziel.PLANER);
        });
        // Kontext: ein Tag (LocalDate, aus der Schnellsuche) öffnet die Tagesansicht dieses Tages
        nav.registrierenMitKontext(Navigationsziel.KALENDER, tag -> zeigeUnterseite(kalenderVerdrahtet(tag instanceof java.time.LocalDate t
                ? new KalenderAnsicht(kalenderService, jobService, modulService, klausurService, einstellungService, aktuellesProfil, taetigkeitenLink(), t)
                : new KalenderAnsicht(kalenderService, jobService, modulService, klausurService, einstellungService, aktuellesProfil, taetigkeitenLink())),
                Navigationsziel.KALENDER));
        for (Navigationsziel reiter : new Navigationsziel[] {Navigationsziel.ARBEIT_EINSAETZE,
                Navigationsziel.ARBEIT_JOBPROFILE, Navigationsziel.ARBEIT_STUNDENKONTO}) {
            nav.registrieren(reiter, () -> zeigeArbeit(reiter));
        }
        nav.registrieren(Navigationsziel.LERNPLANER, this::zeigeLernplaner);
        nav.registrieren(Navigationsziel.SEMESTERPLANER, this::zeigeSemesterplaner);
        // Block G und H: Produktivität und Leben
        nav.registrierenMitKontext(Navigationsziel.NOTIZEN, kontext -> {
            Long startModul = kontext instanceof Long id ? id : null; // vom Link „Notizen (n) ›“ im Modul-Panel
            zeigeUnterseite(new NotizenAnsicht(spring.getBean(de.studienplaner.service.ProduktivService.class),
                    aktuellesProfil.getId(), modulService.alleModule(aktuellesProfil.getId()), modulService.anzeigeNamen(aktuellesProfil.getId()),
                    startModul), Navigationsziel.NOTIZEN);
        });
        nav.registrieren(Navigationsziel.BEWERBUNGEN, () -> zeigeUnterseite(
                new KarriereAnsicht(spring.getBean(de.studienplaner.service.KarriereService.class), aktuellesProfil.getId()), Navigationsziel.BEWERBUNGEN));
        nav.registrieren(Navigationsziel.ZIELE, () -> zeigeUnterseite(new ZieleSeite(spring.getBean(de.studienplaner.service.ZieleService.class),
                spring.getBean(de.studienplaner.service.JahresrueckblickService.class), aktuellesProfil.getId(), modulService.alleModule(aktuellesProfil.getId()), () -> { }), Navigationsziel.ZIELE));
        nav.registrieren(Navigationsziel.JAHRESRUECKBLICK, () -> zeigeUnterseite(new JahresrueckblickAnsicht(
                spring.getBean(de.studienplaner.service.JahresrueckblickService.class), aktuellesProfil.getId()), Navigationsziel.JAHRESRUECKBLICK));
        // Runde 15b: die Bereichs-Übersichten der Gruppen (Lifestyle hat seine eigene: LIFESTYLE)
        java.util.Map.of(Navigationsziel.STUDIUM_UEBERSICHT, de.studienplaner.service.NavigationsGruppe.STUDIUM,
                Navigationsziel.PLANUNG_UEBERSICHT, de.studienplaner.service.NavigationsGruppe.PLANUNG,
                Navigationsziel.ARBEIT_UEBERSICHT, de.studienplaner.service.NavigationsGruppe.ARBEIT).forEach((ziel, gruppe) ->
                nav.registrieren(ziel, () -> {
                    var schritt = spring.getBean(de.studienplaner.service.MotivationService.class).naechsterSchritt(aktuellesProfil.getId());
                    if (gruppe != de.studienplaner.service.NavigationsGruppe.ARBEIT) {
                        zeigeUnterseite(new BereichsUebersicht(gruppe, schritt, nav::geheZu), ziel);
                        return;
                    }
                    var daten = de.studienplaner.service.BereichKennzahlen.arbeitEingabe(spring.getBean(de.studienplaner.service.JobService.class),
                            spring.getBean(de.studienplaner.service.KarriereService.class), aktuellesProfil.getId());
                    zeigeUnterseite(new BereichsUebersicht(gruppe, schritt, nav::geheZu, de.studienplaner.service.BereichKennzahlen.arbeitBlick(daten),
                            de.studienplaner.service.BereichKennzahlen.arbeitKarten(daten), de.studienplaner.service.BereichKennzahlen.arbeitVerlauf(daten)), ziel);
                }));
        nav.registrieren(Navigationsziel.LERN_TIMER, () -> zeigeUnterseite(new LernTimerSeite(timerSteuerung(), this::profilNummer), Navigationsziel.LERN_TIMER));
        // Lifestyle: eine Seite mit Reitern; jedes Thema öffnet sie beim passenden Reiter
        for (Navigationsziel ziel : java.util.List.of(Navigationsziel.LIFESTYLE, Navigationsziel.FITNESS, Navigationsziel.GEWICHT, Navigationsziel.KOERPER,
                Navigationsziel.ERNAEHRUNG, Navigationsziel.SCHLAF, Navigationsziel.FINANZEN)) {
            nav.registrieren(ziel, () -> zeigeUnterseite(LifestyleSeite.bauen(leben(), spring.getBean(de.studienplaner.service.LifestyleService.class),
                    spring.getBean(de.studienplaner.service.WunschService.class), aktuellesProfil.getId(), ziel, () -> layout.getScene().getWindow(), nav::geheZu, navigationsleiste::tippSeite), ziel));
        }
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
        ansicht.bestandenSetzen(() -> lernplanService.bestandeneImPlan(profilId), b -> {
            lernplanService.ausPlanNehmen(b.planId(), b.modulId());
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.LernbilanzText.AUS_PLAN_GENOMMEN);
        });
        LernplanHeuteAnsicht heute = new LernplanHeuteAnsicht(spring.getBean(de.studienplaner.service.NachholenService.class), profilId,
                kalenderService::heute, () -> layout.getScene().getWindow());
        zeigeUnterseite(new LernplanSeite(ansicht, heute, spring.getBean(de.studienplaner.service.KarteikartenService.class), profilId,
                modulService.alleModule(profilId)), Navigationsziel.LERNPLANER);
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
        assistent.terminOeffnerSetzen((modulId, name, versuchId, semester, danach) -> TerminDialog.zeigen(layout.getScene().getWindow(), modulService,
                klausurService, aktuellesProfil, modulId, name, versuchId, semester, danach));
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
        if (modulNachRueckkehr != null) { // zurück aus dem Klausur-Planer: das Modul, mit dem man ihn geöffnet hat, bleibt gewählt
            assistent.modulWaehlen(modulNachRueckkehr);
            modulNachRueckkehr = null;
        }
        zeigeUnterseite(assistent, Navigationsziel.LERNPLANER);
    }

    // ---------- Produktivität und Leben (Block G, H): Timer (Runde 10, 26.11.: Widget und Tray entfernt)

    private TimerSteuerung timer;
    private Stage hauptfenster;

    private de.studienplaner.service.LebenService leben() {
        return spring.getBean(de.studienplaner.service.LebenService.class);
    }

    /** Das geöffnete Profil (null = Profilauswahl). */
    private Long profilNummer() {
        return aktuellesProfil == null ? null : aktuellesProfil.getId();
    }

    /** Der EINE Timer der App. */
    private TimerSteuerung timerSteuerung() {
        if (timer == null) {
            timer = new TimerSteuerung(spring.getBean(de.studienplaner.service.LernTimerService.class));
        }
        return timer;
    }

    /** Fenster-Symbol und Absturzschutz des Timers einrichten (beim Start). */
    private void fensterVerhaltenEinrichten(Stage stage) {
        hauptfenster = stage;
        stage.getIcons().setAll(AppSymbol.fenster()); // statt des Java-Symbols in Titelleiste und Taskleiste
        // Absturzschutz: Lief beim letzten Mal ein Timer, fragt die App, ob die Zeit gespeichert wird.
        javafx.application.Platform.runLater(this::timerNachAbsturz);
    }

    private void timerNachAbsturz() {
        TimerSteuerung t = timerSteuerung();
        if (!t.liefNoch()) {
            return;
        }
        de.studienplaner.service.LernTimer stand = t.timer().orElseThrow();
        int minuten = stand.minuten(t.dienst().jetztMillis());
        boolean ja = Formularbausteine.bestaetigen(
                de.studienplaner.service.ProduktivText.timerFrage(minuten, t.dienst().modulName(stand.profilId(), stand.modulId())),
                de.studienplaner.service.ProduktivText.TIMER_LIEF,
                de.studienplaner.service.ProduktivText.SPEICHERN, de.studienplaner.service.ProduktivText.NICHT_SPEICHERN);
        if (ja) {
            if (t.nachAbsturzSpeichern()) {
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.ProduktivText.LERNZEIT_GESPEICHERT);
            } else {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, de.studienplaner.service.ProduktivText.TIMER_NICHT_GESPEICHERT);
            }
        } else {
            t.verwerfen();
        }
    }

    /** Das Hauptfenster kommt zurück (die Rückfrage beim Beenden braucht es). */
    private void hervorholen() {
        if (hauptfenster == null) {
            return;
        }
        hauptfenster.show();
        hauptfenster.setIconified(false);
        hauptfenster.toFront();
    }

    /**
     * „✕“: nur „Wirklich beenden?“ (Runde 12; minimieren geht über „−“). Ungespeicherte Änderungen fragt danach {@code darfVerlassen}
     * über den {@code AenderungenDialog}; das Schließen der Frage ändert nichts.
     */
    private void beendenFragen() {
        if (Formularbausteine.bestaetigen(de.studienplaner.service.ProduktivText.BEENDEN_FRAGE, "",
                de.studienplaner.service.ProduktivText.BEENDEN, de.studienplaner.service.ProduktivText.ABBRECHEN)) {
            beenden();
        }
    }

    /**
     * Runde 10 (Teil 5): die Wishlist liest Preise im Hintergrund: 30 s nach dem Start, danach stündlich nachsehen; je Artikel höchstens ein
     * Abruf am Tag ({@code WunschService.abrufFaellige}, prüft die Option). Ein eigener Daemon-Thread, nie der FX-Thread; Fehler werden nicht
     * geloggt (Links und Preise bleiben privat).
     */
    private java.util.concurrent.ScheduledExecutorService preisTakt;

    private void preisTaktStarten() {
        de.studienplaner.service.WunschService wuensche = spring.getBean(de.studienplaner.service.WunschService.class);
        preisTakt = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(arbeit -> {
            Thread t = new Thread(arbeit, "preis-abruf");
            t.setDaemon(true);
            return t;
        });
        preisTakt.scheduleWithFixedDelay(() -> {
            try {
                wuensche.abrufFaellige();
            } catch (RuntimeException uebersprungen) {
                // nächster Versuch in einer Stunde
            }
        }, 30, 3600, java.util.concurrent.TimeUnit.SECONDS);
    }

    private void preisTaktAnhalten() {
        if (preisTakt != null) {
            preisTakt.shutdownNow();
            preisTakt = null;
        }
    }

    /**
     * Runde 16 (B1): läuft die App lange (Tray), entsteht alle 2 h ein SQL-Export, aber nur bei geändertem Stand ({@code DatenBeenden.zwischenExport}).
     * Eigener Daemon-Thread, nie der FX-Thread; Fehler ins Log nur kurz ({@code FehlerProtokoll}), nie ins Statusband.
     */
    private java.util.concurrent.ScheduledExecutorService exportTakt;

    private void exportTaktStarten() {
        if (datenStart.ort().isEmpty()) {
            return;
        }
        exportTakt = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(arbeit -> {
            Thread t = new Thread(arbeit, "zwischen-export");
            t.setDaemon(true);
            return t;
        });
        exportTakt.scheduleWithFixedDelay(() -> {
            try {
                de.studienplaner.service.DatenBeenden.zwischenExport(datenStart.ort().get(), datenStart.winzig(),
                        spring.getBean(de.studienplaner.service.DatenStandService.class).aktuell(),
                        datei -> spring.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
                                .execute(de.studienplaner.service.DatenExport.skriptBefehl(datei)),
                        java.time.LocalDateTime.now());
            } catch (RuntimeException fehler) {
                LOG.warn("Zwischen-Export fehlgeschlagen: {}", de.studienplaner.service.FehlerProtokoll.kurz(fehler));
            }
        }, 2, 2, java.util.concurrent.TimeUnit.HOURS);
    }

    /** Vor dem Schließen der Datenbank: ein laufender Export darf fertig werden (höchstens 30 s), ein geplanter entfällt. */
    private void exportTaktAnhalten() {
        if (exportTakt == null) {
            return;
        }
        exportTakt.shutdown();
        try {
            if (!exportTakt.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {
                exportTakt.shutdownNow();
            }
        } catch (InterruptedException unterbrochen) {
            exportTakt.shutdownNow();
            Thread.currentThread().interrupt();
        }
        exportTakt = null;
    }

    private void beenden() {
        if (hauptfenster != null && (!hauptfenster.isShowing() || hauptfenster.isIconified())) {
            hervorholen(); // die Rückfrage braucht das Fenster
        }
        if (darfVerlassen()) {
            try {
                if (timer != null) {
                    timer.pausieren(); // P3: die Zeit bis jetzt zählt, die Zeit bei geschlossener App nicht
                }
            } catch (RuntimeException ohneTimer) {
                // das Beenden geht vor; der Start zählt dann bis zum letzten Sichern
            }
            javafx.application.Platform.exit(); // stop() sichert und exportiert wie bisher
        }
    }

    // ---------- Phase 2 (Gruppe C): Schnellsuche, Schnellerfassung, Monatsabschluss, Erinnerungen

    private SuchEbene suche;
    private TrayErinnerung erinnerungen;
    /** Das offene Profil für den Zeitgeber der Erinnerungen (eigener Thread); null auf der Profilauswahl. */
    private volatile Long erinnerungProfil;

    private de.studienplaner.service.EffizienzService effizienz() {
        return spring.getBean(de.studienplaner.service.EffizienzService.class);
    }

    /** Strg + K öffnet die Schnellsuche, Strg + N die Schnellerfassung; beides nur mit offenem Profil. */
    private void effizienzTasten(Scene szene) {
        var suchen = new javafx.scene.input.KeyCodeCombination(javafx.scene.input.KeyCode.K, javafx.scene.input.KeyCombination.SHORTCUT_DOWN);
        var erfassen = new javafx.scene.input.KeyCodeCombination(javafx.scene.input.KeyCode.N, javafx.scene.input.KeyCombination.SHORTCUT_DOWN);
        szene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (aktuellesProfil == null) {
                return;
            }
            if (suchen.match(e)) {
                e.consume();
                suche.oeffnen(effizienz().suchEintraege(aktuellesProfil.getId()));
            } else if (erfassen.match(e)) {
                e.consume();
                schnellErfassen();
            }
        });
    }

    private void schnellErfassen() {
        Long profil = aktuellesProfil.getId();
        de.studienplaner.service.EffizienzService.Vorbelegung v = effizienz().vorbelegung(profil);
        if (SchnellErfassungFenster.arten(v).isEmpty()) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, de.studienplaner.service.EffizienzText.ERFASSUNG_NICHTS);
            return;
        }
        SchnellErfassungFenster.zeigen(layout.getScene().getWindow(), new SchnellErfassungFenster.Dienste(leben(),
                spring.getBean(de.studienplaner.service.ProduktivService.class), jobService, kalenderService), profil, v, () -> {
                    if (nav.aktuell() == Navigationsziel.MENUE) {
                        zeigeMenue(); // „Heute“ und Co. zeigen das Neue gleich
                    }
                });
    }

    /** Ein Profil wurde geöffnet: Erinnerungen gleich prüfen (die Checkliste zum Monatsende bietet danach {@link #motivationMelden} an). */
    private void profilGeoeffnetEffizienz(Long profilId) {
        erinnerungProfil = profilId;
        if (erinnerungen != null) {
            erinnerungen.jetztPruefen();
        }
    }

    /** Die Checkliste zum Monatsende, wenn sie (einmal je Öffnen) erscheinen soll; leer sonst oder bei einem Fehler. */
    private java.util.Optional<de.studienplaner.service.Monatsabschluss.Stand> monatsabschlussFaellig(Long profil) {
        try {
            return effizienz().monatsabschluss(profil).filter(de.studienplaner.service.Monatsabschluss.Stand::zeigen);
        } catch (RuntimeException keineListe) {
            // die Liste ist nur eine Hilfe: Fehler hier dürfen das Öffnen des Profils nie stören
            return java.util.Optional.empty();
        }
    }

    private void monatsabschlussZeigen(Long profil, de.studienplaner.service.Monatsabschluss.Stand erster) {
        try {
            java.time.YearMonth monat = erster.monat();
            monatsDialog = MonatsabschlussDialog.zeigen(layout.getScene().getWindow(), new MonatsabschlussDialog.Aktionen() {
                @Override
                public de.studienplaner.service.Monatsabschluss.Stand stand() {
                    return effizienz().monatsabschluss(profil).orElse(erster);
                }

                @Override
                public void merken(String eintrag, boolean an) {
                    effizienz().abschlussMerken(profil, monat, eintrag, an);
                }

                @Override
                public void gehen(Navigationsziel ziel) {
                    nav.geheZu(ziel);
                }
            });
        } catch (RuntimeException keineListe) {
            // die Liste ist nur eine Hilfe: Fehler hier dürfen das Öffnen des Profils nie stören
        }
    }

    /** Der Zeitgeber der Erinnerungen (stündlich; beim Öffnen eines Profils sofort); gestoppt in {@link #stop()}. */
    private void erinnerungenStarten() {
        erinnerungen = new TrayErinnerung(this::hervorholen, () -> {
            Long p = erinnerungProfil;
            return p != null && effizienz().erinnerungenAn(p);
        }, () -> {
            Long p = erinnerungProfil;
            return p == null ? List.of() : effizienz().erinnerungenMelden(p);
        });
        erinnerungen.starten();
    }

    // ---------- Semester-Planer (Block F)

    /** Die Seite Semester-Planer: Liste der Pläne; „Neuer Semesterplan“ und Öffnen führen in den Ablauf. */
    private void zeigeSemesterplaner() {
        Long profilId = aktuellesProfil.getId();
        de.studienplaner.service.SemesterplanService dienst = spring.getBean(de.studienplaner.service.SemesterplanService.class);
        SemesterplanSeite seite = new SemesterplanSeite(() -> dienst.plaene(profilId), nummer -> dienst.semesterName(profilId, nummer),
                () -> zeigeSemesterplanAblauf(null), p -> zeigeSemesterplanAblauf(p.id()), p -> {
                    dienst.loeschen(profilId, p.id());
                    Statusband.zeigen(MeldungBox.Typ.ERFOLG, EntwurfText.GELOESCHT);
                }, p -> Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.SemesterplanText.deaktiviert(dienst.deaktivieren(profilId, p.semester()))));
        zeigeUnterseite(seite, Navigationsziel.SEMESTERPLANER);
    }

    /** Der Ablauf; mit Nummer öffnet er den gespeicherten Plan. Nach dem Aktivieren auf Wunsch der Lern-Planer mit den Modulen des Plans. */
    private void zeigeSemesterplanAblauf(Long planId) {
        Long profilId = aktuellesProfil.getId();
        de.studienplaner.service.SemesterplanService dienst = spring.getBean(de.studienplaner.service.SemesterplanService.class);
        EntwurfSteuerung steuerung = new EntwurfSteuerung(entwurfService, profilId);
        java.util.function.BiConsumer<Integer, java.util.List<Long>> lernplan = AppBereiche.sichtbar(Navigationsziel.LERNPLANER)
                ? this::zeigeLernplanMitModulen : (semester, module) -> nav.geheZu(Navigationsziel.SEMESTERPLANER);
        SemesterplanAssistent assistent = new SemesterplanAssistent(dienst, profilId, modulService.anzeigeNamen(profilId), steuerung,
                () -> nav.geheZu(Navigationsziel.SEMESTERPLANER), lernplan, () -> layout.getScene().getWindow());
        if (planId != null) {
            steuerung.fortsetzen(assistent, planId);
        }
        zeigeUnterseite(assistent, Navigationsziel.SEMESTERPLANER);
    }

    /** Neuer Lernplan im Semester des Plans mit genau diesen Modulen angehakt (Übergang aus dem Semester-Planer); Abbrechen führt zurück. */
    private void zeigeLernplanMitModulen(int semester, java.util.List<Long> module) {
        Long profilId = aktuellesProfil.getId();
        LernplanAssistent assistent = new LernplanAssistent(lernplanService, profilId, null,
                () -> nav.geheZu(Navigationsziel.SEMESTERPLANER), nav::geheZu, (versuchId, danach) ->
                VersuchDialog.zeigen(modulService, klausurService, aktuellesProfil, versuchId, danach));
        assistent.navigationMitKontextSetzen(nav::geheZu);
        assistent.materialplanSetzen(materialZugriff());
        assistent.entwurfSteuerungSetzen(new EntwurfSteuerung(entwurfService, profilId));
        assistent.ausSemesterplan(semester, module);
        zeigeUnterseite(assistent, Navigationsziel.LERNPLANER);
    }

    /** Das Modul, mit dem der Klausur-Planer aus dem Lern-Planer geöffnet wurde; der Rückweg wählt es dort wieder (null = keins). */
    private Long modulNachRueckkehr;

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
            public java.util.Map<Long, String> kurzsumme(java.util.Collection<Long> modulIds) {
                java.util.Map<Long, String> karte = new java.util.HashMap<>();
                modulIds.forEach(id -> karte.put(id, dienst.kurzSumme(id)));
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
                Runnable mitModul = rueckweg == null ? null : () -> {
                    modulNachRueckkehr = modulId;
                    rueckweg.run();
                };
                nav.geheZu(Navigationsziel.PLANER, new PlanerEinstieg(semester, mitModul, modulId, true, versuchId));
            }
        };
    }

    private void zeigeOptionen() {
        zeigeOptionen(null);
    }

    /** @param reiter Name des Reiters (zum Beispiel "Lern-Planer"); null = "Allgemein" */
    private void zeigeOptionen(Object reiter) {
        Runnable tipps = navigationsleiste::tippsAktualisieren;
        OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, aktuellesProfil.getId(), this::zeigeImportAblauf,
                () -> {
                    tipps.run();
                    himmel.laufen(); // Runde 10: „Animationen“ aus blendet die Sterne sofort aus
                });
        ansicht.klausurImportOeffnerSetzen(() -> nav.geheZu(Navigationsziel.KLAUSUR_IMPORT));
        // Runde 8: Reiter „Stammdaten“; Runde 9: Link zur Seite Arbeit nur, wenn sie sichtbar ist
        ansicht.stammdatenSetzen(leben(), studiengangService, AppBereiche.sichtbar(Navigationsziel.ARBEIT_JOBPROFILE) ? () -> nav.geheZu(Navigationsziel.ARBEIT_JOBPROFILE) : null);
        ansicht.stammdatenGespeichertSetzen(this::profilAktualisieren); // Runde 10: Studium angelegt öffnet sofort Module und Co.
        ansicht.icsImportOeffnerSetzen(() -> nav.geheZu(Navigationsziel.ICS_IMPORT));
        ansicht.bereicheGeaendertSetzen(this::bereicheGeaendert); // Abschnitt "Bereiche" in "Anzeige": Leiste, Menü und Meldung folgen sofort
        de.studienplaner.service.IcsImportService ics = spring.getBean(de.studienplaner.service.IcsImportService.class);
        Long profil = aktuellesProfil.getId();
        ansicht.zuordnungenSetzen(new OptionenAnsicht.ZuordnungenAktion() {
            @Override
            public int anzahl() {
                return ics.regelnAnzahl(profil);
            }

            @Override
            public void zuruecksetzen() {
                ics.regelnZuruecksetzen(profil);
            }
        });
        datenStart.ort().ifPresent(ort -> ansicht.datenOrteZeigen(
                new DatenOrdnerDialog.Angaben(ort, de.studienplaner.service.DatenPfad.einstellungsdatei(StudienplanerFx.class),
                        de.studienplaner.service.DatenPfad.standardDatenordner(StudienplanerFx.class)),
                geoeffneterOrdner().orElse(ort.datenordner()),
                de.studienplaner.service.DatenSicherungText.letzteZeile(de.studienplaner.service.DatenSicherung.letzte(ort))));
        ansicht.beispielSetzen(beispielAktion(), statusAktualisieren); // der Profilzähler unten zählt das neue Beispielprofil gleich mit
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
                dienst.anlegenMitFinanzen();
                statusAktualisieren.run(); // der Profilzähler unten zählt das neue Beispielprofil gleich mit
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

            @Override
            public void oeffnen(Long profilId) {
                // Runde 15: nach dem Zurücksetzen des gerade benutzten Beispielprofils das neue öffnen
                studiengangService.alleProfile().stream().filter(p -> p.getId().equals(profilId)).findFirst()
                        .ifPresent(StudienplanerFx.this::zeigeProfilmenue);
            }
        };
    }

    private void zeigeImportAblauf() {
        ImportAblauf ablauf = neuerImportAblauf(this::nachImportZuOptionen);
        if (importEntwurfOeffnen(ablauf)) {
            zeigeUnterseite(ablauf, Navigationsziel.OPTIONEN);
        }
    }

    /** Runde 10 (Prüfung 26.11.): Der Import kann das Studium des offenen Profils anlegen oder ändern; das Hauptfenster lädt es neu. */
    private void nachImportZuOptionen() {
        Long id = aktuellesProfil.getId();
        studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().ifPresent(this::profilAktualisieren);
        zeigeOptionen();
    }

    /** Verbindet den Import mit seinem Entwurf; besteht einer, fragt der Dialog. @return false = Abbrechen (der Import wird nicht geöffnet) */
    private boolean importEntwurfOeffnen(ImportAblauf ablauf) {
        EntwurfSteuerung steuerung = new EntwurfSteuerung(entwurfService, aktuellesProfil == null ? null : aktuellesProfil.getId());
        ablauf.entwurfSteuerungSetzen(steuerung);
        return steuerung.beimOeffnen(ablauf) != EntwurfSteuerung.Start.ABGEBROCHEN;
    }

    /** Der Stine-Import aus den Einstellungen: geht immer in das offene Profil (Runde 11, Befund 10: kein Einstieg „Meine Profile“ mehr). */
    private ImportAblauf neuerImportAblauf(Runnable zurueck) {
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
        }, aktuellesProfil.getId(), true);
        return ablauf;
    }

    /** Nach dem Import: das neue Profil öffnen (derselbe Weg wie der Profilwechsel). */
    private void importiertesProfilOeffnen(Long profilId) {
        statusAktualisieren.run();
        studiengangService.alleProfile().stream().filter(p -> p.getId().equals(profilId)).findFirst()
                .ifPresent(this::zeigeProfilmenue);
    }

    /** Runde 9: Brutto/Netto des Jahres (Schätzung) und Werkstudent-Hinweise nach den tatsächlichen Stunden im Kopf der Seite Arbeit; dazu die Lohneingänge laut Konto. */
    private void geldUndHinweise(JobTrackerAnsicht tracker) {
        int jahr = leben().heute().getYear();
        tracker.geldUndHinweiseSetzen(leben().netto(aktuellesProfil.getId(), jahr).orElse(null), jobService.werkstudentHinweise(aktuellesProfil.getId()));
        if (AppBereiche.sichtbar(Navigationsziel.FINANZEN)) { // Lohneingang laut Konto in der Monatsstatistik: nur mit sichtbaren Finanzen
            Long profil = aktuellesProfil.getId();
            tracker.eingaengeSetzen((monat, filter) -> leben().lohnEingaenge(profil, monat, filter));
        }
    }

    /** Die Seite Arbeit auf dem gewählten Reiter; die Leiste folgt jedem Reiterwechsel der Seite. */
    private void zeigeArbeit(Navigationsziel ziel) {
        JobTrackerAnsicht tracker = new JobTrackerAnsicht(jobService, aktuellesProfil);
        geldUndHinweise(tracker);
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

    /** Der Link zu den Job-Profilen, solange der Bereich Arbeit an ist; sonst null (das Formular zeigt dann keinen Link). */
    private Runnable taetigkeitenLink() {
        return AppBereiche.sichtbar(Navigationsziel.ARBEIT_JOBPROFILE) ? this::zeigeTaetigkeiten : null;
    }

    /** Runde 9: statt einer Seite von Studium oder Lernen, solange das Profil kein Studium hat. */
    private Node studiumFehltSeite(Navigationsziel ziel) {
        javafx.scene.control.Label titel = Formularbausteine.ueberschrift(ziel.getTitel());
        javafx.scene.control.Label satz = new javafx.scene.control.Label(de.studienplaner.service.ProfilText.STUDIUM_FEHLT + ". "
                + de.studienplaner.service.Leistungseinheit.text(de.studienplaner.service.ProfilText.STUDIUM_FEHLT_SATZ));
        satz.setWrapText(true);
        javafx.scene.control.Button anlegen = new javafx.scene.control.Button(de.studienplaner.service.ProfilText.STUDIUM_ANLEGEN);
        anlegen.getStyleClass().add("hauptknopf");
        // Runde 10 (Prüfung 22.11.): das Studium legt man in Einstellungen › Stammdaten › Studium an (keine eigene Seite mehr)
        anlegen.setOnAction(e -> zeigeOptionen(de.studienplaner.service.StammdatenFelder.Abschnitt.STUDIUM));
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(12, titel, satz, anlegen);
        box.setPadding(new javafx.geometry.Insets(24));
        return box;
    }

    /** Unterseite: das Profilformular im Modus "Bearbeiten", gefüllt mit dem aktuellen Profil. */
    private void zeigeProfilBearbeiten() {
        // Nach dem Speichern: geändertes Profil übernehmen. Abbrechen: einfach zurück zum Menü.
        // Löschen: dieselbe Methode wie das ✕ in der Profilauswahl, danach zur Profilauswahl.
        // Runde 9 (6c): nur Profil-Sachen (Name, Bild, Farbe, Bereiche, Link zu den Stammdaten, Löschen); das Studium steht in Einstellungen › Stammdaten › Studium
        ProfilSeite seite = new ProfilSeite(studiengangService, einstellungService, aktuellesProfil, this::profilAktualisieren,
                () -> zeigeOptionen(de.studienplaner.service.OptionenText.REITER_STAMMDATEN), profilAuswahl::profilLoeschenMitRueckfrage,
                this::zeigeProfilauswahl, this::bereicheGeaendert,
                spring.getBean(de.studienplaner.service.MotivationService.class).profil(aktuellesProfil.getId())); // Phase 2 (A2), Runde 15: mit Level
        seite.setDeinJahr(() -> nav.geheZu(Navigationsziel.JAHRESRUECKBLICK));
        zeigeUnterseite(Formularbausteine.formularSeite(seite), Navigationsziel.PROFIL_BEARBEITEN);
    }

    /**
     * Ersetzt das alte Profil-Objekt durch das gespeicherte. Danach werden Menü,
     * Navigationsleiste und alle Unterseiten mit dem neuen Objekt gebaut.
     */
    /**
     * Übernimmt ein geändertes Profil, ohne die Seite zu wechseln (z. B. aktuelles Semester im
     * Planer). Menü und Unterseiten, die danach gebaut werden, sehen den neuen Stand.
     */
    /**
     * Runde 14 (B7): der Semester-Rückblick nach dem Erhöhen des aktuellen Semesters (Menü-Box oder Klausur-Planer); „Neues Semester planen“ öffnet
     * den Klausur-Planer. Erst nach dem laufenden Klick, damit Menü und Seite schon neu stehen.
     */
    private void semesterRueckblick(int abgeschlossen) {
        if (abgeschlossen < 1 || aktuellesProfil == null) {
            return;
        }
        Long id = aktuellesProfil.getId();
        boolean lernen = AppBereiche.sichtbar(Navigationsziel.LERNPLANER);
        javafx.application.Platform.runLater(() -> {
            if (Formularbausteine.mitteilungMitAktion(de.studienplaner.service.SemesterRueckblickText.frage(lernplanService.semesterRueckblick(id, abgeschlossen),
                    lernen), de.studienplaner.service.SemesterRueckblickText.PLANEN, de.studienplaner.service.SemesterRueckblickText.SCHLIESSEN)) {
                nav.geheZu(Navigationsziel.PLANER);
            }
        });
    }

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
    private SternenHimmel himmel;

    @Override
    public void stop() {
        preisTaktAnhalten();
        exportTaktAnhalten(); // vor DatenBeenden: ein Export läuft nie in das Schließen der Datenbank
        if (erinnerungen != null) {
            erinnerungen.anhalten();
        }
        if (spring != null) {
            StartAnimation.merken(Bewegung.an.getAsBoolean()); // der nächste Start weiß es, bevor die Datenbank steht
        }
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
