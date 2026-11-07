package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Höchststand in stand.txt (A4v-4): wird nie gesenkt, Warnung wiederholt sich, Bestätigung, bewusstes Löschen. Nur @TempDir, erfundene Zahlen. */
class DatenHoechststandTest {

    @TempDir
    Path data;

    private static DatenStand stand(int profile, int module, int versuche, Long... ids) {
        return new DatenStand(profile, module, versuche, Set.of(ids));
    }

    private static final DatenStand GUT = stand(5, 202, 77, 6L, 7L, 8L, 9L, 10L);
    private static final DatenStand VERLUST = stand(2, 8, 10, 6L, 7L);

    // ---------- reine Regel ----------

    @Test
    void nichtNiedrigerErsetztNiedrigerNicht() {
        assertThat(DatenHoechststand.ersetzt(Optional.empty(), VERLUST)).isTrue();
        assertThat(DatenHoechststand.ersetzt(Optional.of(GUT), GUT)).isTrue();
        assertThat(DatenHoechststand.ersetzt(Optional.of(GUT), stand(6, 210, 80, 6L, 7L, 8L, 9L, 10L, 11L))).isTrue();
        assertThat(DatenHoechststand.ersetzt(Optional.of(GUT), VERLUST)).isFalse();
    }

    @Test
    void einEinzigerNiedrigerWertGenuegtZumNichtErsetzen() {
        assertThat(DatenHoechststand.ersetzt(Optional.of(GUT), stand(5, 202, 76, 6L, 7L, 8L, 9L, 10L))).as("ein Versuch weniger").isFalse();
        assertThat(DatenHoechststand.ersetzt(Optional.of(GUT), stand(5, 201, 90, 6L, 7L, 8L, 9L, 10L))).as("ein Modul weniger").isFalse();
        // Gleich viele Profile, aber eines wurde ersetzt: die Nummer 10 fehlt.
        assertThat(DatenHoechststand.ersetzt(Optional.of(GUT), stand(5, 300, 100, 6L, 7L, 8L, 9L, 11L))).as("Profil-Nummer fehlt").isFalse();
    }

    // ---------- Datei: beim Beenden ----------

    @Test
    void einVerlustSenktDenHoechststandNichtAberDerStandBeimBeendenWirdNotiert() {
        DatenStandDatei.schreiben(data, GUT);
        assertThat(DatenStandDatei.beimBeenden(data, VERLUST)).isFalse();
        assertThat(DatenStandDatei.lesen(data)).contains(GUT);
        assertThat(DatenStandDatei.lesenLetzter(data)).contains(VERLUST);
    }

    @Test
    void einHoehererOderGleicherStandWirdDerNeueHoechststand() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand mehr = stand(6, 220, 90, 6L, 7L, 8L, 9L, 10L, 11L);
        assertThat(DatenStandDatei.beimBeenden(data, mehr)).isTrue();
        assertThat(DatenStandDatei.lesen(data)).contains(mehr);
        assertThat(DatenStandDatei.beimBeenden(data, mehr)).isTrue();
        assertThat(DatenStandDatei.lesenLetzter(data)).contains(mehr);
    }

    @Test
    void beimErstenBeendenOhneDateiWirdGeschrieben() {
        assertThat(DatenStandDatei.lesen(data)).isEmpty();
        assertThat(DatenStandDatei.beimBeenden(data, VERLUST)).isTrue();
        assertThat(DatenStandDatei.lesen(data)).contains(VERLUST);
        assertThat(DatenStandDatei.lesenLetzter(data)).contains(VERLUST);
    }

    @Test
    void dieWarnungKommtBeiJedemStartWiederBisDerNutzerBestaetigt() {
        DatenStandDatei.schreiben(data, GUT);
        for (int start = 1; start <= 3; start++) {
            // Start: Vergleich mit dem Höchststand; Beenden: darf ihn nicht überschreiben.
            assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), VERLUST)).as("Start " + start).isPresent();
            DatenStandDatei.beimBeenden(data, VERLUST);
        }
        // Bestätigung ("Stand übernehmen"): der aktuelle Stand gilt, die Warnung ist weg und bleibt weg.
        assertThat(DatenStandDatei.uebernehmen(data, VERLUST)).isTrue();
        assertThat(DatenStandDatei.lesen(data)).contains(VERLUST);
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), VERLUST)).isEmpty();
        DatenStandDatei.beimBeenden(data, VERLUST);
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), VERLUST)).isEmpty();
    }

    @Test
    void auchEineWarnungWegenEinerFehlendenProfilNummerBleibt() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand ersetzt = stand(5, 202, 77, 6L, 7L, 8L, 9L, 11L);
        DatenStandDatei.beimBeenden(data, ersetzt);
        assertThat(DatenStandDatei.lesen(data)).contains(GUT);
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), ersetzt)).isPresent();
    }

    // ---------- bewusstes Löschen ----------

    @Test
    void einBewusstGeloeschtesProfilSenktDenHoechststandSofort() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand nachher = stand(4, 147, 47, 7L, 8L, 9L, 10L); // Profil 6 mit 55 Modulen und 30 Versuchen ist weg
        // Ohne die Anpassung gäbe es einen falschen Alarm (147 von 202 Modulen).
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), nachher)).isPresent();
        assertThat(DatenStandDatei.nachBewusstemLoeschen(data, GUT, nachher)).isTrue();
        assertThat(DatenStandDatei.lesen(data)).contains(nachher);
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), nachher)).isEmpty();
        assertThat(DatenStandDatei.beimBeenden(data, nachher)).isTrue();
    }

    @Test
    void einSchonVorhandenerVerlustBleibtNachEinemBewusstenLoeschenSichtbar() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand vorher = stand(3, 150, 60, 6L, 7L, 8L); // 9 und 10 gingen verloren
        DatenStand nachher = stand(2, 100, 40, 6L, 7L); // der Nutzer löscht bewusst Profil 8 (50 Module, 20 Versuche)
        DatenStandDatei.nachBewusstemLoeschen(data, vorher, nachher);
        DatenStand hoechst = DatenStandDatei.lesen(data).orElseThrow();
        assertThat(hoechst.profilIds()).containsExactlyInAnyOrder(6L, 7L, 9L, 10L);
        assertThat(hoechst.profile()).isEqualTo(4);
        assertThat(hoechst.module()).isEqualTo(152);
        assertThat(hoechst.versuche()).isEqualTo(57);
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), nachher)).isPresent();
    }

    @Test
    void ohneHoechststandPassiertBeimLoeschenNichts() {
        assertThat(DatenStandDatei.nachBewusstemLoeschen(data, GUT, VERLUST)).isFalse();
        assertThat(DatenStandDatei.datei(data)).doesNotExist();
    }

    @Test
    void dieZahlenWerdenNieUnterNullGerechnet() {
        DatenStand klein = stand(1, 5, 3, 6L);
        DatenStand weg = DatenHoechststand.nachLoeschen(klein, stand(3, 500, 400, 6L, 7L, 8L), stand(0, 0, 0));
        assertThat(weg.profile()).isZero();
        assertThat(weg.module()).isZero();
        assertThat(weg.versuche()).isZero();
        assertThat(weg.profilIds()).isEmpty();
    }

    // ---------- bewusstes Löschen einzelner Module und Versuche (80-Prozent-Regel) ----------

    @Test
    void einBewusstGeloeschtesModulSenktDenHoechststandWennNochNeunzigProzentDaSind() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand nachher = stand(5, 201, 74, 6L, 7L, 8L, 9L, 10L); // ein Modul mit drei Versuchen ist weg

        assertThat(DatenStandDatei.nachBewusstemLoeschenEinzelner(data, GUT, nachher)).isTrue();

        assertThat(DatenStandDatei.lesen(data)).contains(nachher);
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), nachher)).isEmpty();
    }

    @Test
    void einEinzelnerVersuchSenktNurDieVersuche() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand nachher = stand(5, 202, 76, 6L, 7L, 8L, 9L, 10L);
        assertThat(DatenStandDatei.nachBewusstemLoeschenEinzelner(data, GUT, nachher)).isTrue();
        assertThat(DatenStandDatei.lesen(data)).contains(nachher);
    }

    @Test
    void wirdVielAufEinmalGeloeschtBleibtDerHoechststandUndDieWarnung() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand nachher = stand(5, 150, 60, 6L, 7L, 8L, 9L, 10L); // 52 Module weg: unter 80 Prozent
        assertThat(DatenStandDatei.nachBewusstemLoeschenEinzelner(data, GUT, nachher)).isFalse();
        assertThat(DatenStandDatei.lesen(data)).contains(GUT);
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), nachher)).isPresent();
    }

    @Test
    void dieGrenzeBeiAchtzigProzentGiltFuerModuleUndVersucheJeFuerSich() {
        DatenStand vorher = stand(1, 100, 50, 1L);
        assertThat(DatenHoechststand.nachEinzelnemLoeschen(vorher, vorher, stand(1, 80, 40, 1L))).as("genau 80 Prozent").isPresent();
        assertThat(DatenHoechststand.nachEinzelnemLoeschen(vorher, vorher, stand(1, 79, 40, 1L))).as("Module darunter").isEmpty();
        assertThat(DatenHoechststand.nachEinzelnemLoeschen(vorher, vorher, stand(1, 80, 39, 1L))).as("Versuche darunter").isEmpty();
        assertThat(DatenHoechststand.nachEinzelnemLoeschen(vorher, vorher, vorher)).as("nichts gelöscht: unverändert").isEmpty();
    }

    @Test
    void einSchonVorhandenerVerlustBleibtAuchNachEinemEinzelnenLoeschenSichtbar() {
        DatenStandDatei.schreiben(data, GUT);
        DatenStand vorher = stand(5, 150, 60, 6L, 7L, 8L, 9L, 10L); // schon verdächtig
        DatenStand nachher = stand(5, 149, 59, 6L, 7L, 8L, 9L, 10L); // der Nutzer löscht bewusst ein Modul
        DatenStandDatei.nachBewusstemLoeschenEinzelner(data, vorher, nachher);
        assertThat(DatenStandDatei.lesen(data)).contains(stand(5, 201, 76, 6L, 7L, 8L, 9L, 10L));
        assertThat(DatenStandPruefung.pruefen(DatenStandDatei.lesen(data), nachher)).isPresent();
    }

    @Test
    void ohneHoechststandPassiertBeimEinzelnenLoeschenNichts() {
        assertThat(DatenStandDatei.nachBewusstemLoeschenEinzelner(data, GUT, stand(5, 201, 76, 6L, 7L, 8L, 9L, 10L))).isFalse();
        assertThat(DatenStandDatei.datei(data)).doesNotExist();
    }

    @Test
    void esBleibtKeineTmpDateiLiegen() throws Exception {
        DatenStandDatei.beimBeenden(data, GUT);
        DatenStandDatei.beimBeenden(data, VERLUST);
        DatenStandDatei.uebernehmen(data, VERLUST);
        try (Stream<Path> dateien = Files.list(data.resolve("sicherung"))) {
            assertThat(dateien.map(p -> p.getFileName().toString())).containsExactlyInAnyOrder("stand.txt", "letzter-stand.txt");
        }
    }
}
