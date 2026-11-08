package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.ProfilText;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nach dem Speichern im Profil bearbeiten steht die grüne Meldung im ECHTEN Statusband (gerenderter Text und sichtbare Karte), über den
 * Speichern-Knopf ("Profil gespeichert") und beim Seitenwechsel mit "Automatisch zwischenspeichern" ("Automatisch zwischengespeichert"),
 * und sie bleibt nach dem Seitenwechsel stehen. Der Besitzer des Formulars ist wie in StudienplanerFx gebaut: Der Rückruf zeigt selbst
 * keine Meldung und wechselt zum Menü (mit der Prüfung "darf verlassen"). Erfundene Daten, Speicher-Datenbank.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, StatistikService.class, ModulService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class})
@Tag("ui")
class SpeichermeldungTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Autowired
    private StudiengangService service;
    @Autowired
    private StatistikService statistikService;

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    @AfterEach
    void aufraeumen() throws Exception {
        AutoSpeichern.an = () -> false;
        FormularAuswahl.standardFrage = AenderungenDialog::fragen;
        fx(() -> {
            FormularAuswahl.waechterZuruecksetzen();
            return null;
        });
    }

    /** Das Fenster wie in der App: Seite, darüber das Statusband. */
    private record Fenster(ProfilFormular formular, StackPane wurzel, NavigationsSteuerung nav) {

        String sichtbarerText() {
            Label text = (Label) wurzel.lookup(".meldung-text");
            Node karte = wurzel.lookup(".meldung-karte");
            return karte.isVisible() ? text.getText() : "";
        }
    }

    /** Öffnet das Profil im Formular; der Rückruf verhält sich wie {@code StudienplanerFx.profilGeaendert} (Menü zeigen, keine Meldung). */
    private Fenster oeffnen(Studiengang profil) {
        Node ebene = Statusband.installieren();
        ProfilFormular[] formular = new ProfilFormular[1];
        NavigationsSteuerung nav = new NavigationsSteuerung(() -> formular[0].verlassenErlaubt(), z -> { });
        Runnable zeigeMenue = () -> {
            if (formular[0].verlassenErlaubt()) {
                nav.setzeAktuell(Navigationsziel.MENUE);
            }
        };
        formular[0] = new ProfilFormular(service, statistikService, gespeichert -> zeigeMenue.run(), zeigeMenue, p -> true, () -> { }, true);
        formular[0].bearbeiten(service.alleProfile().stream().filter(s -> s.getId().equals(profil.getId())).findFirst().orElseThrow());
        nav.setzeAktuell(Navigationsziel.PROFIL_BEARBEITEN);
        nav.registrieren(Navigationsziel.KLAUSUREN,
                () -> nav.seiteZeigen(Navigationsziel.KLAUSUREN, () -> { }));
        StackPane wurzel = new StackPane(formular[0], ebene);
        new Scene(wurzel, 1280, 820);
        FormularAuswahl.waechterZuruecksetzen();
        return new Fenster(formular[0], wurzel, nav);
    }

    private Studiengang profil(String name) {
        return service.profilAnlegen(name, Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER, "Beispielname");
    }

    private static void namenAendern(ProfilFormular f) {
        ((TextField) f.lookup("#nutzer-name")).setText("Anderer Name");
    }

    @Test
    void speichernKnopfZeigtProfilGespeichertImStatusband() throws Exception {
        Studiengang p = profil("Meldung Knopf");
        fx(() -> {
            Fenster fenster = oeffnen(p);
            namenAendern(fenster.formular());
            Button speichern = fenster.formular().lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b -> "Speichern".equals(b.getText())).findFirst().orElseThrow();
            speichern.fire();
            assertThat(fenster.sichtbarerText()).isEqualTo(ProfilText.GESPEICHERT).isEqualTo("Profil gespeichert");
            assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.ERFOLG);
            return null;
        });
    }

    @Test
    void seitenwechselMitOptionAnZeigtAutomatischZwischengespeichertUndEsBleibtNachDemWechsel() throws Exception {
        Studiengang p = profil("Meldung Auto");
        AutoSpeichern.an = () -> true;
        fx(() -> {
            Fenster fenster = oeffnen(p);
            namenAendern(fenster.formular());
            assertThat(fenster.nav().geheZu(Navigationsziel.KLAUSUREN)).isTrue();
            assertThat(fenster.nav().aktuell()).as("der Wechsel ist durch").isEqualTo(Navigationsziel.KLAUSUREN);
            assertThat(fenster.sichtbarerText()).isEqualTo(EntwurfText.AUTO_GESPEICHERT);
            assertThat(fenster.formular().hatAenderungen()).isFalse();
            return null;
        });
        assertThat(service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow().getNutzerName())
                .isEqualTo("Anderer Name");
    }

    @Test
    void seitenwechselMitOptionAusUndAntwortSpeichernZeigtProfilGespeichert() throws Exception {
        Studiengang p = profil("Meldung Frage");
        AutoSpeichern.an = () -> false;
        FormularAuswahl.standardFrage = () -> FormularAuswahl.Antwort.SPEICHERN;
        fx(() -> {
            Fenster fenster = oeffnen(p);
            namenAendern(fenster.formular());
            assertThat(fenster.nav().geheZu(Navigationsziel.KLAUSUREN)).isTrue();
            assertThat(fenster.sichtbarerText()).isEqualTo(ProfilText.GESPEICHERT);
            return null;
        });
    }

    @Test
    void scheitertDasSpeichernZeigtKeinGruenesProfilGespeichert() throws Exception {
        Studiengang p = profil("Meldung Fehler");
        fx(() -> {
            Fenster fenster = oeffnen(p);
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, "Vorher");
            ((TextField) fenster.formular().lookup("#nutzer-name")).setText("");
            assertThat(fenster.formular().speichernOk()).isFalse();
            assertThat(fenster.sichtbarerText()).isNotEqualTo(ProfilText.GESPEICHERT);
            return null;
        });
    }
}
