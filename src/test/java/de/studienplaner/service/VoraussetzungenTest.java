package de.studienplaner.service;

import de.studienplaner.service.Voraussetzungen.Gruppe;
import de.studienplaner.service.Voraussetzungen.Teil;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VoraussetzungenTest {

    // Ids: 1 = SE1, 2 = IKON, 3 = Seminar, 4 = WI 5
    private static final Set<Long> PROFIL = Set.of(1L, 2L, 3L, 4L, 10L);

    @Test
    void igmoBrauchtSe1UndIkon() {
        List<Gruppe> igmo = List.of(new Gruppe(List.of(1L)), new Gruppe(List.of(2L)));

        assertThat(Voraussetzungen.fehlend(igmo, null, Set.of(), 0)).hasSize(2);
        assertThat(Voraussetzungen.fehlend(igmo, null, Set.of(1L), 0)).containsExactly(new Teil(List.of(2L), null, null));
        assertThat(Voraussetzungen.fehlend(igmo, null, Set.of(1L, 2L), 0)).isEmpty();
    }

    @Test
    void innerhalbEinerGruppeGiltOderZwischenGruppenUnd() {
        List<Gruppe> wiBa = List.of(new Gruppe(List.of(3L, 4L)));

        assertThat(Voraussetzungen.fehlend(wiBa, null, Set.of(), 0)).containsExactly(new Teil(List.of(3L, 4L), null, null));
        assertThat(Voraussetzungen.fehlend(wiBa, null, Set.of(4L), 0)).isEmpty(); // eines genügt
        assertThat(Voraussetzungen.fehlend(wiBa, null, Set.of(3L), 0)).isEmpty();
    }

    @Test
    void wiBaMitHundertzwanzigCp() {
        List<Gruppe> wiBa = List.of(new Gruppe(List.of(3L, 4L)));

        List<Teil> fehlt = Voraussetzungen.fehlend(wiBa, 120, Set.of(3L), 63);
        assertThat(fehlt).containsExactly(new Teil(List.of(), 120, 63));
        assertThat(fehlt.get(0).istSchwelle()).isTrue();
        assertThat(Voraussetzungen.fehlend(wiBa, 120, Set.of(3L), 120)).isEmpty(); // genau die Schwelle zählt
        assertThat(Voraussetzungen.fehlend(wiBa, 120, Set.of(), 63)).hasSize(2);
    }

    @Test
    void eineLeereGruppeVerlangtNichts() {
        assertThat(Voraussetzungen.fehlend(List.of(new Gruppe(List.of())), null, Set.of(), 0)).isEmpty();
        assertThat(Voraussetzungen.fehlend(List.of(), null, Set.of(), 0)).isEmpty();
        assertThat(Voraussetzungen.bereinigt(List.of(List.of(), List.of(1L), List.of()))).containsExactly(List.of(1L));
        assertThat(Voraussetzungen.bereinigt(null)).isEmpty();
    }

    @Test
    void selbstverweisDoppelteZieleFremdeModuleUndSchwelleWerdenAbgelehnt() {
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(1L, 10L)), null, PROFIL))
                .hasMessage("Ein Modul kann nicht sich selbst voraussetzen.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(1L), List.of(1L)), null, PROFIL))
                .hasMessage("Ein Modul steht nur einmal in den Voraussetzungen.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(1L, 1L)), null, PROFIL))
                .hasMessage("Ein Modul steht nur einmal in den Voraussetzungen.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(99L)), null, PROFIL))
                .hasMessage("Voraussetzungen können nur Module dieses Profils sein.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(), 0, PROFIL)).hasMessageContaining("zwischen 1 und 1000");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(), -5, PROFIL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(), 1001, PROFIL)).isInstanceOf(IllegalArgumentException.class);
        // gültig: mehrere Gruppen, Schwelle 120, ein neues Modul (ohne Id)
        Voraussetzungen.pruefen(10L, List.of(List.of(1L), List.of(3L, 4L)), 120, PROFIL);
        Voraussetzungen.pruefen(null, List.of(List.of(1L, 2L)), null, PROFIL);
    }

    @Test
    void einKreisWirdNurGemeldetNieAbgelehnt() {
        // 1 braucht 2, 2 braucht 3: Soll 3 das Modul 1 brauchen, entsteht ein Kreis über zwei Schritte.
        Map<Long, Set<Long>> graph = Map.of(1L, Set.of(2L), 2L, Set.of(3L), 3L, Set.of());

        assertThat(Voraussetzungen.bildetKreis(3L, List.of(1L), graph)).isTrue();
        assertThat(Voraussetzungen.bildetKreis(1L, List.of(2L), graph)).isFalse();
        assertThat(Voraussetzungen.bildetKreis(2L, List.of(1L), graph)).isTrue();
        assertThat(Voraussetzungen.bildetKreis(null, List.of(1L), graph)).isFalse();
        // pruefen lehnt einen Kreis nicht ab
        Voraussetzungen.pruefen(3L, List.of(List.of(1L)), null, PROFIL);
    }

    @Test
    void zeilenSindUndModuleEinerZeileSindOderUndDerAusdruckIstLesbar() {
        assertThat(VoraussetzungText.anzeige(List.of(List.of("A")), null)).isEqualTo("A");
        assertThat(VoraussetzungText.anzeige(List.of(List.of("A"), List.of("B")), null)).isEqualTo("A und B");
        assertThat(VoraussetzungText.anzeige(List.of(List.of("A", "B")), null)).isEqualTo("A oder B");
        assertThat(VoraussetzungText.anzeige(List.of(List.of("A"), List.of("B", "C")), null)).isEqualTo("A und (B oder C)");
        assertThat(VoraussetzungText.anzeige(List.of(List.of("A"), List.of("B", "C"), List.of("D")), null))
                .isEqualTo("A und (B oder C) und D");
        // mit Schwelle
        assertThat(VoraussetzungText.anzeige(List.of(List.of("A")), 60)).isEqualTo("A und mind. 60 LP");
        assertThat(VoraussetzungText.anzeige(List.of(List.of("A", "B")), 60)).isEqualTo("(A oder B) und mind. 60 LP");
        assertThat(VoraussetzungText.anzeige(List.of(), 60)).isEqualTo("mind. 60 LP");
        // keine Voraussetzungen: die Zeile im Panel entfällt
        assertThat(VoraussetzungText.anzeige(List.of(), null)).isNull();
        assertThat(VoraussetzungText.anzeige(List.of(List.of()), null)).isNull();
    }

    @Test
    void texteHabenKeineAuslassungspunkteUndDieErklaerungIstEinfach() {
        for (String text : List.of(VoraussetzungText.ABSCHNITT, VoraussetzungText.ERKLAERUNG, VoraussetzungText.KEINE,
                VoraussetzungText.MODUL_HINZUFUEGEN, VoraussetzungText.mindestCp(), VoraussetzungText.KREIS,
                VoraussetzungText.schwelleBereich(), VoraussetzungText.SELBSTVERWEIS, VoraussetzungText.DOPPELT,
                VoraussetzungText.PANEL_ZEILE, VoraussetzungText.TIPP_PANEL)) {
            assertThat(text).doesNotContain("…").doesNotContain("...");
        }
        assertThat(VoraussetzungText.ABSCHNITT).isEqualTo("Verbindliche Voraussetzungen");
        // Das Formular kennt nur eine Liste: kein "und", kein "oder", kein Erklärsatz dazu.
        assertThat(VoraussetzungText.ERKLAERUNG).isEqualTo("Diese Module musst du vorher bestehen.").doesNotContain("und").doesNotContain("oder");
        assertThat(VoraussetzungText.MODUL_HINZUFUEGEN).isEqualTo("Modul hinzufügen");
        assertThat(VoraussetzungText.PANEL_ZEILE).isEqualTo("Setzt voraus:");
        assertThat(VoraussetzungText.loeschenHinweis(List.of("Mathe II", "Info 3")))
                .isEqualTo("Dieses Modul ist Voraussetzung für Mathe II, Info 3. Die Voraussetzung wird entfernt.");
        assertThat(VoraussetzungText.loeschenHinweis(List.of())).isNull();
        assertThat(new VoraussetzungenDetail.Ziel(1L, "Softwareentwicklung 1", "InfB-SE1").bezeichnung()).isEqualTo("InfB-SE1");
        assertThat(new VoraussetzungenDetail.Ziel(1L, "Softwareentwicklung 1", null).bezeichnung())
                .isEqualTo("Softwareentwicklung 1");
        assertThat(new VoraussetzungenDetail.Ziel(1L, "Softwareentwicklung 1", "InfB-SE1").auswahlText())
                .isEqualTo("Softwareentwicklung 1 (InfB-SE1)");
    }

    // ---------- Die Sperre im Planer: Prüfung gegen den Planerstand ----------

    private static final Map<Long, Integer> CP = Map.of(1L, 6, 2L, 6, 3L, 6, 4L, 6);

    private static Voraussetzungen.Planerstand stand(Set<Long> bestanden, Map<Long, Integer> frueh, int erreicht) {
        return new Voraussetzungen.Planerstand(bestanden, frueh, CP, erreicht);
    }

    private static List<Teil> fehlt(List<Gruppe> gruppen, Integer mindestCp, Voraussetzungen.Planerstand stand, int semester) {
        return Voraussetzungen.fehlend(gruppen, mindestCp, stand, semester);
    }

    @Test
    void eineZeileMitOderBrauchtNurEinModulBestandenOderFruehEingeplant() {
        List<Gruppe> zeile = List.of(new Gruppe(List.of(3L, 4L)));

        assertThat(fehlt(zeile, null, stand(Set.of(), Map.of(), 0), 3)).hasSize(1);
        assertThat(fehlt(zeile, null, stand(Set.of(4L), Map.of(), 0), 3)).isEmpty(); // bestanden
        assertThat(fehlt(zeile, null, stand(Set.of(), Map.of(3L, 2), 0), 3)).isEmpty(); // früher eingeplant
    }

    @Test
    void zweiZeilenMitUndBrauchenBeide() {
        List<Gruppe> igmo = List.of(new Gruppe(List.of(1L)), new Gruppe(List.of(2L)));

        assertThat(fehlt(igmo, null, stand(Set.of(1L), Map.of(), 0), 3)).containsExactly(new Teil(List.of(2L), null, null));
        assertThat(fehlt(igmo, null, stand(Set.of(1L), Map.of(2L, 2), 0), 3)).isEmpty(); // bestanden und früh eingeplant
        assertThat(fehlt(igmo, null, stand(Set.of(1L, 2L), Map.of(), 0), 1)).isEmpty(); // beide bestanden: jedes Semester
    }

    @Test
    void nurEinStrengFruehereresSemesterZaehltGleichesOderSpaeteresNicht() {
        List<Gruppe> zeile = List.of(new Gruppe(List.of(1L)));

        assertThat(fehlt(zeile, null, stand(Set.of(), Map.of(1L, 2), 0), 3)).isEmpty(); // 2 liegt vor 3
        assertThat(fehlt(zeile, null, stand(Set.of(), Map.of(1L, 3), 0), 3)).hasSize(1); // gleiches Semester
        assertThat(fehlt(zeile, null, stand(Set.of(), Map.of(1L, 4), 0), 3)).hasSize(1); // späteres Semester
        // das früheste eingeplante Semester entscheidet
        assertThat(fehlt(zeile, null, stand(Set.of(), Map.of(1L, 1), 0), 2)).isEmpty();
    }

    @Test
    void dieSchwelleZaehltStartwertBestandeneUndFruehEingeplanteCp() {
        List<Gruppe> keine = List.of();

        // erreichte CP 108 (Startwert plus bestanden), dazu zwei früh eingeplante Module à 6 CP
        assertThat(fehlt(keine, 120, stand(Set.of(), Map.of(), 108), 3)).containsExactly(new Teil(List.of(), 120, 108));
        assertThat(fehlt(keine, 120, stand(Set.of(), Map.of(1L, 2), 108), 3)).containsExactly(new Teil(List.of(), 120, 114));
        assertThat(fehlt(keine, 120, stand(Set.of(), Map.of(1L, 2, 2L, 1), 108), 3)).isEmpty();
        // im selben oder späteren Semester eingeplante Module zählen nicht
        assertThat(fehlt(keine, 120, stand(Set.of(), Map.of(1L, 3, 2L, 4), 108), 3)).hasSize(1);
        // ein bestandenes Modul zählt nicht doppelt, auch wenn noch ein alter Plan dazu vorliegt
        assertThat(fehlt(keine, 120, stand(Set.of(1L), Map.of(1L, 1), 114), 3)).containsExactly(new Teil(List.of(), 120, 114));
    }

    @Test
    void ohneVoraussetzungenFehltNichts() {
        assertThat(fehlt(List.of(), null, stand(Set.of(), Map.of(), 0), 1)).isEmpty();
        assertThat(fehlt(List.of(new Gruppe(List.of())), null, stand(Set.of(), Map.of(), 0), 1)).isEmpty();
    }

    @Test
    void dieSperrtexteNennenKuerzelOderNameInEinfachenWorten() {
        Map<Long, String> namen = Map.of(1L, "A", 2L, "B", 3L, "C");
        var aUndBoderC = List.of(new Teil(List.of(1L), null, null), new Teil(List.of(2L, 3L), null, null));

        assertThat(VoraussetzungText.sperrGrund(aUndBoderC, namen::get)).isEqualTo("Zuerst musst du A und (B oder C) bestehen.");
        assertThat(VoraussetzungText.sperrGrund(List.of(new Teil(List.of(2L, 3L), null, null)), namen::get))
                .isEqualTo("Zuerst musst du B oder C bestehen.");
        assertThat(VoraussetzungText.sperrGrund(List.of(new Teil(List.of(), 60, 40)), namen::get))
                .isEqualTo("Dafür brauchst du mindestens 60 LP (bisher 40 LP).");
        assertThat(VoraussetzungText.sperrGrund(List.of(new Teil(List.of(1L), null, null), new Teil(List.of(), 60, 40)), namen::get))
                .isEqualTo("Zuerst musst du A bestehen. Dafür brauchst du außerdem mindestens 60 LP (bisher 40 LP).");
        // Der kurze Tooltip an gesperrten Modulen in der Auswahl: nur die tatsächlich fehlenden Module, Schwelle als "Dir fehlen noch X LP."
        assertThat(VoraussetzungText.tooltip(List.of(new Teil(List.of(1L), null, null), new Teil(List.of(2L), null, null)), namen::get))
                .isEqualTo("Voraussetzung nicht erfüllt: A und B.");
        assertThat(VoraussetzungText.tooltip(List.of(new Teil(List.of(1L), null, null)), namen::get))
                .isEqualTo("Voraussetzung nicht erfüllt: A.");
        assertThat(VoraussetzungText.tooltip(List.of(new Teil(List.of(), 60, 40)), namen::get)).isEqualTo("Dir fehlen noch 20 LP.");
        assertThat(VoraussetzungText.tooltip(List.of(new Teil(List.of(1L), null, null), new Teil(List.of(), 60, 40)), namen::get))
                .isEqualTo("Voraussetzung nicht erfüllt: A. Dir fehlen noch 20 LP.");
        assertThat(VoraussetzungText.tooltip(List.of(), namen::get)).isEmpty();
        assertThat(VoraussetzungText.warnung(aUndBoderC, namen::get))
                .isEqualTo("Voraussetzung fehlt: A und (B oder C). Plane das Modul erst nach dem Bestehen.");
        assertThat(VoraussetzungText.warnung(List.of(new Teil(List.of(1L), null, null), new Teil(List.of(), 60, 40)), namen::get))
                .isEqualTo("Voraussetzung fehlt: A und mind. 60 LP (bisher 40 LP). Plane das Modul erst nach dem Bestehen.");
    }
}