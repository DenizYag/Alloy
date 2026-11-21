package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runde 9 (6.0): Ein Profil ohne Studium (Onboarding) geht; die Einstiege von Statistik und Menü stürzen nicht ab; „Studium anlegen“ setzt den Zustand. */
@DataJpaTest
@Import({StudiengangService.class, StatistikService.class, ModulService.class, FehlversuchService.class, KlausurService.class,
        ModulbereichService.class, KalenderService.class, EinstellungService.class})
class ProfilOhneStudiumTest {

    @Autowired
    private StudiengangService profile;
    @Autowired
    private StatistikService statistik;

    @Test
    void profilOhneStudiumUndSpaeterAnlegen() {
        assertThatThrownBy(() -> profile.profilOhneStudium(" ", null)).hasMessage("Gib deinen Namen ein.");
        Studiengang p = profile.profilOhneStudium("Max Muster", 2);
        assertThat(p.isStudiumAngelegt()).isFalse();
        assertThat(profile.studiumAngelegt(p.getId())).isFalse();
        assertThat(ProfilName.kopf(p)).isEqualTo("Max Muster");
        assertThat(p.getProfilName()).isEqualTo("kein Studium");
        // die Statistik des Menüs rechnet ohne Gesamt-LP, ohne Fehler
        assertThat(statistik.statistikVon(p.getId())).isNotNull();
        assertThat(statistik.modulUebersichtVon(p.getId())).isNotNull();
        // Studium anlegen (Seite „Studiengang“): erst mit Bezeichnung (aus den Stammdaten), dann ist es angelegt
        ProfilEingabe ohneName = new ProfilEingabe("", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, "Max Muster", null, null, null,
                null, 2);
        assertThatThrownBy(() -> profile.profilAendern(p.getId(), ohneName)).isInstanceOf(IllegalArgumentException.class);
        assertThat(profile.studiumAngelegt(p.getId())).isFalse();
        ProfilEingabe mitName = new ProfilEingabe("Beispielstudium", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, "Max Muster", null,
                null, null, null, 2);
        Studiengang angelegt = profile.profilAendern(p.getId(), mitName);
        assertThat(angelegt.isStudiumAngelegt()).isTrue();
        assertThat(angelegt.getGesamtCp()).isEqualTo(180);
    }
}
