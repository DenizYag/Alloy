package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.PlanerService;
import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Prognose-Seite wird ohne Fenster in drei Datenlagen aufgebaut (erfundene Daten): Profil ohne Module, Profil mit Modulen
 * ohne gewählte Zielnote, Profil mit Modulen und jeder Zielnote. Eine Exception beim Aufbau lässt den Test fehlschlagen.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, PlanerService.class, PrognoseService.class, StatistikService.class, ModulbereichService.class,
        EinstellungService.class})
@Tag("ui")
class PrognoseDatenlagenTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private PrognoseService prognoseService;

    @Test
    void prognoseOeffnetInAllenDatenlagen() throws Exception {
        Studiengang leer = studiengangService.profilAnlegen("Leer", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        Studiengang mitModulen = studiengangService.profilAnlegen("Mit Modulen", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        Long id = mitModulen.getId();
        Long bereich = modulbereichService.modulbereichAnlegen(id, "Pflicht", 12, true, null, null, 0).getId();
        ModulZeile mathe = modulService.modulAnlegen(id, "Mathe", 6, 1, bereich, Semesterlage.BEIDE, false, null);
        ModulZeile info = modulService.modulAnlegen(id, "Info", 6, 1, bereich, Semesterlage.BEIDE, false, null);
        modulService.einplanen(mathe.id(), 1);
        modulService.einplanen(info.id(), 1);
        modulService.ergebnisAendern(modulService.versuche(info.id()).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);

        imFxThread(() -> {
            // Lage 1: keine Module
            PrognoseAnsicht ohne = neu(leer.getId());
            alleReiter(ohne);
            // Lage 2: Module, Zielnote steht auf dem Platzhalter
            PrognoseAnsicht mit = neu(id);
            alleReiter(mit);
            // Lage 3: Module und jede Zielnote einmal gewählt
            ComboBox<PrognoseAnsicht.ZielEintrag> ziel = zielAuswahl(mit);
            for (PrognoseAnsicht.ZielEintrag eintrag : ziel.getItems()) {
                if (eintrag.waehlbar()) {
                    ziel.setValue(eintrag);
                }
            }
            assertThat(ziel.getValue().waehlbar()).isTrue();
        });
    }

    private PrognoseAnsicht neu(Long profilId) {
        return new PrognoseAnsicht(prognoseService, modulService, modulbereichService, profilId);
    }

    private static void alleReiter(PrognoseAnsicht ansicht) {
        for (int reiter = 0; reiter < 3; reiter++) {
            ansicht.reiterWaehlen(reiter);
        }
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<PrognoseAnsicht.ZielEintrag> zielAuswahl(PrognoseAnsicht ansicht) throws ReflectiveOperationException {
        Field feld = PrognoseAnsicht.class.getDeclaredField("zielAuswahl");
        feld.setAccessible(true);
        return (ComboBox<PrognoseAnsicht.ZielEintrag>) feld.get(ansicht);
    }

    /** Läuft im FX-Thread; jede Exception (auch Assertions) kommt im Test an. */
    private static void imFxThread(ThrowingRunnable aktion) throws Exception {
        CompletableFuture<Void> fertig = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                aktion.run();
                fertig.complete(null);
            } catch (Throwable t) {
                fertig.completeExceptionally(t);
            }
        });
        fertig.get(60, TimeUnit.SECONDS);
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
