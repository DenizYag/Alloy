package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Der reine Plan zum Ergänzen: Treffer, nur leere Felder, Versuche, Namen, Punktegrenze. Alles erfunden. */
class ImportErgaenzenTest {

    private static ModulInfo info(String kuerzel, String leistung, Integer dauer) {
        return new ModulInfo(kuerzel, leistung, null, null, dauer, null, null, null, null, null, null);
    }

    private static ImportPaket.Modul pm(int nr, String kuerzel, String name, ModulInfo info, boolean bestanden, Double note) {
        return new ImportPaket.Modul(nr, kuerzel, name, 6, Semesterlage.WINTER, info, Map.of(), bestanden, note, List.of(), null, 2);
    }

    private static ImportPaket paket(int gesamt, ImportPaket.Bereich... bereiche) {
        return new ImportPaket("Beispielkunde", Abschluss.BACHELOR, gesamt, 6, List.of(bereiche), List.of());
    }

    private static ImportPaket.Bereich bereich(String name, int mindest, ImportPaket.Modul... module) {
        return new ImportPaket.Bereich(name, mindest, false, "BLAU", Wertung.NORMAL, List.of(module));
    }

    private static ModulBestand mb(long id, String kuerzel, String name, ModulInfo info, int versuche, int bestandene) {
        return new ModulBestand(id, kuerzel, name, 6, null, 1L, Semesterlage.UNBEKANNT, false, versuche, bestandene, 0, false, info,
                Map.of(), null);
    }

    private static ImportErgaenzen.Bestand bestand(int gesamt, List<ImportErgaenzen.BereichBestand> bereiche, ModulBestand... module) {
        return new ImportErgaenzen.Bestand(gesamt, bereiche, List.of(module));
    }

    @Test
    void einKuerzelTrefferIstVorhandenOhneUnterscheidungVonGrossKleinUndLeerzeichen() {
        ImportPaket.Modul modul = new ImportPaket.Modul(0, "xa 1", "Eins", 6, Semesterlage.UNBEKANNT, info("xa 1", null, null),
                Map.of(), false, null, List.of(), null, null);
        ImportPaket p = paket(60, bereich("Grundlagen", 12, modul));
        var plan = ImportErgaenzen.planen(p, bestand(60, List.of(new ImportErgaenzen.BereichBestand(1L, " grundlagen ", 12)),
                mb(5, "XA1", "Mein Eins", info("XA1", "x", 90), 0, 0)));

        assertThat(plan.modul(0).status()).isEqualTo(ImportErgaenzen.Status.VORHANDEN);
        assertThat(plan.modul(0).modulId()).isEqualTo(5L);
        assertThat(plan.bereiche().get(0).status()).isEqualTo(ImportErgaenzen.Status.VORHANDEN);
        assertThat(plan.modul(0).titelAbweicht()).as("\"Mein Eins\" statt \"Eins\"").isTrue();
        assertThat(plan.hinweise()).hasSize(1);
        assertThat(plan.hinweise().get(0).text()).contains("Titel weicht ab").contains("XA1").contains("Mein Eins").contains("Eins");
    }

    @Test
    void nurLeereFelderWerdenErgaenztGefuelltesNie() {
        ImportPaket p = paket(60, bereich("G", 12, pm(0, "A", "Eins", info("A", "aus dem Handbuch", 90), false, null)));
        var plan = ImportErgaenzen.planen(p, bestand(60, List.of(), mb(5, "A", "Eins", info("A", "meine eigene", null), 0, 0)));

        var m = plan.modul(0);
        assertThat(m.status()).isEqualTo(ImportErgaenzen.Status.ERGAENZT);
        assertThat(m.neueInfo().studienleistung()).isEqualTo("meine eigene");
        assertThat(m.neueInfo().pruefungMinuten()).isEqualTo(90);
        assertThat(m.felder()).contains("Prüfungsdauer", "Empfohlenes Semester", "Angeboten").doesNotContain("Studienleistung");
        assertThat(m.regelsemester()).isEqualTo(2);
        assertThat(m.lage()).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void einNeuesModulOhneTrefferUndEinKuerzelloserTrefferUeberDenNamen() {
        ImportPaket p = paket(60, bereich("G", 12, pm(0, "N-1", "Neu", info("N-1", null, null), false, null),
                pm(1, null, "Ohne Kürzel", info(null, null, null), false, null)));
        var plan = ImportErgaenzen.planen(p, bestand(60, List.of(), mb(7, null, "ohne kürzel", info(null, null, null), 0, 0)));

        assertThat(plan.modul(0).status()).isEqualTo(ImportErgaenzen.Status.NEU);
        assertThat(plan.modul(1).modulId()).isEqualTo(7L);
        assertThat(plan.modul(1).status()).as("nur Regelsemester und Angeboten fehlen").isEqualTo(ImportErgaenzen.Status.ERGAENZT);
    }

    @Test
    void versuchNurNachtragenWennNochKeinerDaIstBestandenerBleibtAnderesGibtEinenHinweis() {
        ImportPaket.Modul a = pm(0, "A", "Eins", info("A", null, null), true, 2.0);
        ImportPaket.Modul b = pm(1, "B", "Zwei", info("B", null, null), true, 1.0);
        ImportPaket.Modul c = pm(2, "C", "Drei", info("C", null, null), true, 1.7);
        ImportPaket p = paket(60, bereich("G", 12, a, b, c));
        var plan = ImportErgaenzen.planen(p, bestand(60, List.of(), mb(1, "A", "Eins", info("A", "x", 1), 0, 0),
                mb(2, "B", "Zwei", info("B", "x", 1), 1, 1), mb(3, "C", "Drei", info("C", "x", 1), 2, 0)));

        assertThat(plan.modul(0).versuch()).isEqualTo(ImportErgaenzen.Versuch.NACHTRAGEN);
        assertThat(plan.modul(1).versuch()).isEqualTo(ImportErgaenzen.Versuch.KEINER);
        assertThat(plan.modul(2).versuch()).isEqualTo(ImportErgaenzen.Versuch.PRUEFEN);
        assertThat(plan.hinweise()).hasSize(1);
        assertThat(plan.hinweise().get(0).stufe()).isEqualTo(ImportWarnung.Stufe.PRUEFEN);
        assertThat(plan.hinweise().get(0).text()).contains("C").contains("Drei");
    }

    @Test
    void einNeuerBereichBekommtHoechstensDieNochFreienPunkte() {
        ImportPaket p = paket(60, bereich("Vorhanden", 30), bereich("Neu A", 20, pm(0, "A", "Eins", info("A", null, null), false, null)),
                bereich("Neu B", 20, pm(1, "B", "Zwei", info("B", null, null), false, null)));
        var plan = ImportErgaenzen.planen(p, bestand(60, List.of(new ImportErgaenzen.BereichBestand(1L, "Vorhanden", 30)),
                mb(9, "X", "Anderes", info("X", null, null), 0, 0)));

        assertThat(plan.bereiche().get(1).mindestCp()).isEqualTo(20);
        assertThat(plan.bereiche().get(2).mindestCp()).as("nur noch 10 frei").isEqualTo(10);
        assertThat(plan.hinweise()).anyMatch(h -> h.stufe() == ImportWarnung.Stufe.PRUEFEN && h.text().equals(
                "Nötige LP für Neu B: 20 LP laut Konto, 10 LP im Profil, weil das Profil sonst mehr als 60 LP verlangt. "
                        + "Du kannst das nach dem Import im Bereich ändern."));
        assertThat(plan.hinweise()).as("Neu A passt noch hinein: kein Hinweis").noneMatch(h -> h.text().contains("Neu A"));
    }

    @Test
    void einBereichMitAbweichenderPflichtPunktzahlBleibtMitHinweis() {
        ImportPaket p = paket(60, bereich("Grundlagen", 12));
        var plan = ImportErgaenzen.planen(p, bestand(60, List.of(new ImportErgaenzen.BereichBestand(1L, "Grundlagen", 24))));

        assertThat(plan.bereiche().get(0).status()).isEqualTo(ImportErgaenzen.Status.VORHANDEN);
        assertThat(plan.hinweise()).hasSize(1);
        assertThat(plan.hinweise().get(0).stufe()).isEqualTo(ImportWarnung.Stufe.INFO);
        assertThat(plan.hinweise().get(0).text()).contains("24").contains("12").contains("Grundlagen");
    }

    @Test
    void zweiModuleDesPaketsMitDemselbenNamenBekommenEindeutigeNamenImProfil() {
        ImportPaket p = paket(60, bereich("G", 12, pm(0, "A", "Gleich", info("A", null, null), false, null),
                pm(1, "B", "Gleich", info("B", null, null), false, null)));
        var plan = ImportErgaenzen.planen(p, bestand(60, List.of()));

        assertThat(plan.modul(0).name()).isEqualTo("Gleich");
        assertThat(plan.modul(1).name()).isEqualTo("Gleich (2)");
        assertThat(plan.hinweise()).hasSize(1);
    }
}
