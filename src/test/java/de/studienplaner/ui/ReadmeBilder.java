package de.studienplaner.ui;

import de.studienplaner.StudienplanerApplication;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.Option;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Runde 17: erzeugt die animierten GIFs des README ({@code docs/media/*.gif}) aus dem Beispielprofil, Datenbank nur im @TempDir.
 * Kein normaler Test (Name endet nicht auf Test): Aufruf siehe {@code docs/media/README.md}. Baut das echte Hauptfenster
 * ({@link StudienplanerFx#start}) auf, wechselt Seiten über {@link NavigationsSteuerung#geheZu} und nimmt die Szene per Snapshot auf.
 */
@Tag("readme")
class ReadmeBilder {

    private static final int BREITE = 960;
    private static final int PAUSE_MS = 900;
    private static final int DELAY_MS = 1600;
    private static final Path ZIEL = Path.of("docs/media");
    private static final Path ZWISCHEN = Path.of("target/readme-bilder");

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    private StudienplanerFx app;
    private Stage stage;
    private NavigationsSteuerung nav;

    @Test
    void gifsErzeugen(@TempDir Path ordner) throws Exception {
        ConfigurableApplicationContext spring = starten(ordner);
        try {
            Long profilId = spring.getBean(BeispielProfil.class).anlegenMitFinanzen().profilId();
            spring.getBean(EinstellungService.class).setzen(EinstellungService.GLOBAL_ID, Option.ANIMATION, 0); // ruhige Bilder
            Studiengang profil = spring.getBean(StudiengangService.class).alleProfile().stream()
                    .filter(p -> p.getId().equals(profilId)).findFirst().orElseThrow();
            fx(() -> {
                app = new StudienplanerFx();
                feld("spring").set(app, spring);
                stage = new Stage();
                app.start(stage);
                methode("preisTaktAnhalten").invoke(app); // keine Preisabrufe aus der Wishlist ins Netz
                nav = (NavigationsSteuerung) feld("nav").get(app);
                methode("zeigeProfilmenue", Studiengang.class).invoke(app, profil);
                return null;
            });
            Files.createDirectories(ZIEL);
            Files.createDirectories(ZWISCHEN);

            gif("overview", List.of(bild(() -> geheZu(Navigationsziel.MENUE)), bild(() -> geheZu(Navigationsziel.STUDIUM_UEBERSICHT)),
                    bild(() -> geheZu(Navigationsziel.ARBEIT_UEBERSICHT)), bild(() -> geheZu(Navigationsziel.LIFESTYLE))));
            gif("grades", List.of(bild(() -> geheZu(Navigationsziel.KLAUSUREN)),
                    bild(() -> { geheZu(Navigationsziel.PROGNOSE); finde(PrognoseAnsicht.class).get(0).reiterWaehlen(0); }),
                    bild(() -> finde(PrognoseAnsicht.class).get(0).reiterWaehlen(1)),
                    bild(() -> finde(PrognoseAnsicht.class).get(0).reiterWaehlen(2))));
            ModulZeile modul = spring.getBean(ModulService.class).alleModule(profilId).get(0);
            gif("calendar", List.of(bild(() -> geheZu(Navigationsziel.KALENDER)), bild(() -> klicken("Woche", "Week")),
                    bild(() -> klicken("Einträge", "Entries")),
                    mitDialog(() -> TerminDialog.zeigen(stage, spring.getBean(ModulService.class), spring.getBean(KlausurService.class), profil,
                            modul.id(), modul.name(), null, profil.getAktuellesSemester(), null))));
            gif("work", List.of(bild(() -> geheZu(Navigationsziel.ARBEIT_UEBERSICHT)), bild(() -> {
                        geheZu(Navigationsziel.ARBEIT_STUNDENKONTO);
                        List<javafx.scene.control.ComboBox> auswahl = new ArrayList<>();
                        sammeln(finde(StundenkontoAnsicht.class).get(0), javafx.scene.control.ComboBox.class, auswahl);
                        auswahl.get(0).getSelectionModel().select(1); // Eintrag 0 ist der Platzhalter, 1 das erste Job-Profil
                    }),
                    bild(() -> geheZu(Navigationsziel.ARBEIT_EINSAETZE)), bild(() -> geheZu(Navigationsziel.ARBEIT_JOBPROFILE))));
            gif("finance", List.of(bild(() -> geheZu(Navigationsziel.FINANZEN)), bild(() -> innererReiter(1)),
                    bild(() -> innererReiter(5)), bild(() -> innererReiter(6))));
        } finally {
            fx(() -> {
                if (stage != null) {
                    stage.close();
                }
                return null;
            });
            spring.close();
        }
    }

    /** Spring auf einer Datenbank NUR im @TempDir (URL als Startargument, wie ImportProtokollNeustartTest); sonst Abbruch. */
    private static ConfigurableApplicationContext starten(Path ordner) throws Exception {
        String pfad = ordner.resolve("studienplaner").toAbsolutePath().toString().replace('\\', '/');
        ConfigurableApplicationContext app = new SpringApplicationBuilder(StudienplanerApplication.class).web(WebApplicationType.NONE)
                .run("--spring.datasource.url=jdbc:h2:" + pfad + ";DB_CLOSE_ON_EXIT=FALSE", "--logging.level.root=WARN");
        try (java.sql.Connection c = app.getBean(javax.sql.DataSource.class).getConnection()) {
            if (!c.getMetaData().getURL().replace('\\', '/').contains(pfad)) {
                app.close();
                throw new IllegalStateException("Nicht im TempDir: Abbruch, bevor etwas geändert wird");
            }
        }
        return app;
    }

    private void geheZu(Navigationsziel ziel) {
        if (!nav.geheZu(ziel)) {
            throw new IllegalStateException("Seite nicht geöffnet: " + ziel);
        }
    }

    /** Der Unterreiter von Finanzen (die innerste ReiterSeite). */
    private void innererReiter(int index) {
        List<ReiterSeite> seiten = finde(ReiterSeite.class);
        seiten.get(seiten.size() - 1).waehlen(index);
    }

    /** Klickt den ersten Knopf mit einem der Texte (deutsch oder englisch, die Übersetzung läuft noch). */
    private void klicken(String... texte) {
        finde(ButtonBase.class).stream().filter(k -> Set.of(texte).contains(k.getText())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Kein Knopf " + List.of(texte))).fire();
    }

    private <T> List<T> finde(Class<T> art) {
        Parent wurzel = stage.getScene().getRoot();
        wurzel.applyCss();
        wurzel.layout();
        List<T> treffer = new ArrayList<>();
        sammeln(wurzel, art, treffer);
        return treffer;
    }

    private static <T> void sammeln(Node knoten, Class<T> art, List<T> treffer) {
        if (!knoten.isVisible()) {
            return;
        }
        if (art.isInstance(knoten)) {
            treffer.add(art.cast(knoten));
        }
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, art, treffer));
        }
    }

    /** Führt den Schritt aus, wartet, bis die Seite steht, und nimmt die Hauptszene auf. */
    private BufferedImage bild(Runnable schritt) throws Exception {
        fx(() -> {
            schritt.run();
            return null;
        });
        Thread.sleep(PAUSE_MS);
        return fx(() -> alsBild(stage.getScene().snapshot(null)));
    }

    /** Öffnet ein Fenster und legt es abgedunkelt mittig über die Hauptszene (ein Szenen-Snapshot enthält keine anderen Fenster). */
    private BufferedImage mitDialog(Runnable oeffnen) throws Exception {
        BufferedImage hinten = bild(oeffnen);
        BufferedImage vorn = fx(() -> {
            Window dialog = Window.getWindows().stream().filter(w -> w != stage && w instanceof Stage && w.isShowing())
                    .reduce((a, b) -> b).orElseThrow();
            Scene szene = dialog.getScene();
            BufferedImage b = alsBild(szene.snapshot(null));
            ((Stage) dialog).close();
            return b;
        });
        Graphics2D g = hinten.createGraphics();
        g.setColor(new Color(0, 0, 0, 110));
        g.fillRect(0, 0, hinten.getWidth(), hinten.getHeight());
        g.drawImage(vorn, (hinten.getWidth() - vorn.getWidth()) / 2, (hinten.getHeight() - vorn.getHeight()) / 2, null);
        g.dispose();
        return hinten;
    }

    private static BufferedImage alsBild(Image fx) {
        int w = (int) fx.getWidth();
        int h = (int) fx.getHeight();
        int[] punkte = new int[w * h];
        fx.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), punkte, 0, w);
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        b.setRGB(0, 0, w, h, punkte, 0, w);
        return b;
    }

    /** Speichert die Bilder als PNG (target/, zum Prüfen) und als endlos laufendes GIF mit ~960 px Breite. */
    private static void gif(String name, List<BufferedImage> bilder) throws Exception {
        List<BufferedImage> klein = new ArrayList<>();
        for (int i = 0; i < bilder.size(); i++) {
            BufferedImage gross = bilder.get(i);
            ImageIO.write(gross, "png", ZWISCHEN.resolve(name + "-" + i + ".png").toFile());
            BufferedImage k = new BufferedImage(BREITE, gross.getHeight() * BREITE / gross.getWidth(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = k.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(gross, 0, 0, k.getWidth(), k.getHeight(), null);
            g.dispose();
            klein.add(k);
        }
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        Path datei = ZIEL.resolve(name + ".gif");
        Files.deleteIfExists(datei);
        try (ImageOutputStream aus = ImageIO.createImageOutputStream(datei.toFile())) {
            writer.setOutput(aus);
            writer.prepareWriteSequence(null);
            for (int i = 0; i < klein.size(); i++) {
                BufferedImage b = klein.get(i);
                IIOMetadata meta = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(b), null);
                String format = meta.getNativeMetadataFormatName();
                IIOMetadataNode wurzel = (IIOMetadataNode) meta.getAsTree(format);
                IIOMetadataNode gce = knoten(wurzel, "GraphicControlExtension");
                gce.setAttribute("disposalMethod", "none");
                gce.setAttribute("userInputFlag", "FALSE");
                gce.setAttribute("transparentColorFlag", "FALSE");
                gce.setAttribute("delayTime", String.valueOf(DELAY_MS / 10)); // in Hundertstelsekunden
                gce.setAttribute("transparentColorIndex", "0");
                if (i == 0) {
                    IIOMetadataNode schleife = new IIOMetadataNode("ApplicationExtension");
                    schleife.setAttribute("applicationID", "NETSCAPE");
                    schleife.setAttribute("authenticationCode", "2.0");
                    schleife.setUserObject(new byte[] {1, 0, 0}); // Wiederholungen 0 = endlos
                    knoten(wurzel, "ApplicationExtensions").appendChild(schleife);
                }
                meta.setFromTree(format, wurzel);
                writer.writeToSequence(new IIOImage(b, null, meta), null);
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
    }

    private static IIOMetadataNode knoten(IIOMetadataNode wurzel, String name) {
        for (int i = 0; i < wurzel.getLength(); i++) {
            if (wurzel.item(i).getNodeName().equalsIgnoreCase(name)) {
                return (IIOMetadataNode) wurzel.item(i);
            }
        }
        IIOMetadataNode neu = new IIOMetadataNode(name);
        wurzel.appendChild(neu);
        return neu;
    }

    private static Field feld(String name) throws NoSuchFieldException {
        Field f = StudienplanerFx.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Method methode(String name, Class<?>... typen) throws NoSuchMethodException {
        Method m = StudienplanerFx.class.getDeclaredMethod(name, typen);
        m.setAccessible(true);
        return m;
    }

    private static <T> T fx(Callable<T> arbeit) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(arbeit.call());
            } catch (Throwable t) {
                ergebnis.completeExceptionally(t);
            }
        });
        return ergebnis.get(120, TimeUnit.SECONDS);
    }
}
