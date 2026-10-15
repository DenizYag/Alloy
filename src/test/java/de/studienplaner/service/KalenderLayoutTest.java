package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.AufgabenTeile.Platziert;
import de.studienplaner.service.KalenderLayout.Balken;
import de.studienplaner.service.KalenderLayout.WochenLayout;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testet Monatsraster, Balken, Chips und die Vergabe der Zeilen ohne JavaFX und ohne Datenbank.
 * Der 19.10.2026 ist ein Montag.
 */
class KalenderLayoutTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);

    private static KalenderTermin termin(long id, KalenderArt art, LocalDateTime start, LocalDateTime ende,
                                         boolean frist) {
        return new KalenderTermin(id, "T" + id, art, art.getAnzeigename(), art.getTyp(), null, null, start, ende,
                frist, id, "");
    }

    /** Ein fester Termin an einem Tag von 15 bis 17 Uhr. */
    private static KalenderTermin arbeit(long id, LocalDate tag) {
        return termin(id, KalenderArt.ARBEIT, tag.atTime(15, 0), tag.atTime(17, 0), false);
    }

    /** Eine Frist (ein EINZEL-Teil) an einem Tag. */
    private static KalenderTermin frist(long id, LocalDate tag, int stunde) {
        return termin(id, KalenderArt.HAUSARBEIT, tag.atTime(stunde, 0), tag.atTime(stunde, 0), true);
    }

    // ---------- Monatsraster ----------

    @Test
    void oktober2026BeginntAmMontagDes28SeptemberUndEndetAmSonntagDes1November() {
        YearMonth monat = YearMonth.of(2026, 10);

        assertThat(KalenderLayout.rasterStart(monat)).isEqualTo(LocalDate.of(2026, 9, 28));
        assertThat(KalenderLayout.rasterEnde(monat)).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(KalenderLayout.wochenAnzahl(monat)).isEqualTo(5);
    }

    @Test
    void februar2027HatVierWochen() {
        YearMonth monat = YearMonth.of(2027, 2);

        assertThat(KalenderLayout.rasterStart(monat)).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(KalenderLayout.rasterEnde(monat)).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(KalenderLayout.wochenAnzahl(monat)).isEqualTo(4);
    }

    @Test
    void mai2027HatSechsWochen() {
        // Der 1. Mai 2027 ist ein Samstag, der 31. Mai ein Montag.
        YearMonth monat = YearMonth.of(2027, 5);

        assertThat(KalenderLayout.rasterStart(monat)).isEqualTo(LocalDate.of(2027, 4, 26));
        assertThat(KalenderLayout.rasterEnde(monat)).isEqualTo(LocalDate.of(2027, 6, 6));
        assertThat(KalenderLayout.wochenAnzahl(monat)).isEqualTo(6);
    }

    // ---------- Balken ----------

    @Test
    void arbeitDienstagUndMittwochMitGleichenZeitenIstEinBalken() {
        List<KalenderTermin> termine = List.of(arbeit(1, MO.plusDays(1)), arbeit(1, MO.plusDays(2)));

        List<Balken> balken = KalenderLayout.wochenLayout(MO, termine).balken();

        assertThat(balken).hasSize(1);
        assertThat(balken.get(0).spalteStart()).isEqualTo(1);
        assertThat(balken.get(0).spalteEnde()).isEqualTo(2);
        assertThat(balken.get(0).text()).isEqualTo("T1");
    }

    @Test
    void arbeitDienstagUndDonnerstagSindZweiBalken() {
        List<KalenderTermin> termine = List.of(arbeit(1, MO.plusDays(1)), arbeit(1, MO.plusDays(3)));

        assertThat(KalenderLayout.wochenLayout(MO, termine).balken()).hasSize(2);
    }

    @Test
    void gleicherTagMitAndererUhrzeitWirdNichtZusammengefasst() {
        LocalDate di = MO.plusDays(1);
        LocalDate mi = MO.plusDays(2);
        List<KalenderTermin> termine = List.of(
                termin(1, KalenderArt.ARBEIT, di.atTime(15, 0), di.atTime(17, 0), false),
                termin(1, KalenderArt.ARBEIT, mi.atTime(9, 0), mi.atTime(10, 0), false));

        assertThat(KalenderLayout.wochenLayout(MO, termine).balken()).hasSize(2);
    }

    @Test
    void termineAusAnderenWochenWerdenIgnoriert() {
        List<KalenderTermin> termine = List.of(arbeit(1, MO.plusDays(7)));

        WochenLayout layout = KalenderLayout.wochenLayout(MO, termine);

        assertThat(layout.balken()).isEmpty();
        assertThat(layout.teile()).isEmpty();
    }

    // ---------- Zeilen ----------

    @Test
    void zweiBalkenDienstagBisMittwochLiegenInZeile0Und1UndEinChipAmMontagInZeile0() {
        List<KalenderTermin> termine = List.of(
                arbeit(1, MO.plusDays(1)), arbeit(1, MO.plusDays(2)),
                arbeit(2, MO.plusDays(1)), arbeit(2, MO.plusDays(2)),
                frist(3, MO, 12));

        WochenLayout layout = KalenderLayout.wochenLayout(MO, termine);

        assertThat(layout.balken()).extracting(Balken::lane).containsExactlyInAnyOrder(0, 1);
        assertThat(layout.teile()).hasSize(1);
        assertThat(layout.teile().get(0).spalte()).isEqualTo(0);
        assertThat(layout.teile().get(0).lane()).isEqualTo(0);
    }

    @Test
    void chipAmDonnerstagLiegtInZeile0TrotzDreiBalkenDienstagBisMittwoch() {
        List<KalenderTermin> termine = new ArrayList<>(List.of(
                arbeit(1, MO.plusDays(1)), arbeit(1, MO.plusDays(2)),
                arbeit(2, MO.plusDays(1)), arbeit(2, MO.plusDays(2)),
                arbeit(3, MO.plusDays(1)), arbeit(3, MO.plusDays(2))));
        termine.add(frist(4, MO.plusDays(3), 12));

        WochenLayout layout = KalenderLayout.wochenLayout(MO, termine);

        assertThat(layout.balken()).extracting(Balken::lane).containsExactlyInAnyOrder(0, 1, 2);
        assertThat(layout.teile()).hasSize(1);
        assertThat(layout.teile().get(0).lane()).isEqualTo(0);
        assertThat(layout.versteckt()).isEmpty();
    }

    @Test
    void mehrtaegigeBalkenBekommenVorEinzeltagenIhreZeile() {
        // Ein einzelner Termin am Mittwoch und ein Balken Di-Do: Der Balken steht oben.
        List<KalenderTermin> termine = List.of(
                arbeit(1, MO.plusDays(2)),
                arbeit(2, MO.plusDays(1)), arbeit(2, MO.plusDays(2)), arbeit(2, MO.plusDays(3)));

        WochenLayout layout = KalenderLayout.wochenLayout(MO, termine);

        Balken lang = layout.balken().stream().filter(b -> b.eintragId() == 2).findFirst().orElseThrow();
        Balken kurz = layout.balken().stream().filter(b -> b.eintragId() == 1).findFirst().orElseThrow();
        assertThat(lang.lane()).isEqualTo(0);
        assertThat(kurz.lane()).isEqualTo(1);
    }

    @Test
    void vierElementeAnEinemTagErgebenDreiSichtbareUndEinsInPlusN() {
        LocalDate di = MO.plusDays(1);
        List<KalenderTermin> termine = List.of(
                termin(1, KalenderArt.ARBEIT, di.atTime(8, 0), di.atTime(9, 0), false),
                termin(2, KalenderArt.ARBEIT, di.atTime(10, 0), di.atTime(11, 0), false),
                frist(3, di, 12),
                frist(4, di, 13));

        WochenLayout layout = KalenderLayout.wochenLayout(MO, termine);

        assertThat(layout.balken().size() + layout.teile().size()).isEqualTo(3);
        assertThat(layout.ueberlaufProTag().get(1)).isEqualTo(1);
        assertThat(layout.ueberlaufProTag().get(0)).isEqualTo(0);
        assertThat(layout.versteckt()).hasSize(1);
        assertThat(layout.versteckt().get(0).spalte()).isEqualTo(1);
        assertThat(layout.versteckt().get(0).termin().titel()).isEqualTo("T4");
    }

    @Test
    void zeilenWerdenNachUhrzeitVergeben() {
        LocalDate di = MO.plusDays(1);
        List<KalenderTermin> termine = List.of(frist(1, di, 18), frist(2, di, 9));

        List<Platziert> chips = KalenderLayout.wochenLayout(MO, termine).teile();

        assertThat(chips.stream().filter(p -> p.teil().termin().eintragId() == 2).findFirst().orElseThrow().lane())
                .isEqualTo(0);
        assertThat(chips.stream().filter(p -> p.teil().termin().eintragId() == 1).findFirst().orElseThrow().lane())
                .isEqualTo(1);
    }

    // ---------- Aufgaben im Monat ----------

    @Test
    void uebungsblattDonnerstagBisSamstagHatStartUndEndeChipInDerselbenWoche() {
        KalenderTermin blatt = termin(1, KalenderArt.UEBUNGSBLATT, MO.plusDays(3).atTime(8, 0),
                MO.plusDays(5).atTime(23, 59), true);

        WochenLayout layout = KalenderLayout.wochenLayout(MO, List.of(blatt));

        assertThat(layout.balken()).isEmpty();
        assertThat(layout.teile()).extracting(Platziert::spalte).containsExactly(3, 5);
        assertThat(layout.teile()).extracting(Platziert::lane).containsOnly(0);
    }

    @Test
    void fuenfWochenMitWoechentlichemUebungsblattSindInAllenWochenSichtbar() {
        List<KalenderTermin> termine = new ArrayList<>();
        for (int woche = 0; woche < 5; woche++) {
            LocalDate montag = MO.plusWeeks(woche);
            termine.add(termin(1, KalenderArt.UEBUNGSBLATT, montag.plusDays(3).atTime(8, 0),
                    montag.plusDays(5).atTime(23, 59), true));
        }

        for (int woche = 0; woche < 5; woche++) {
            WochenLayout layout = KalenderLayout.wochenLayout(MO.plusWeeks(woche), termine);
            assertThat(layout.teile()).as("Woche %d", woche).hasSize(2);
            assertThat(layout.versteckt()).isEmpty();
        }
    }

    @Test
    void aufgabeUeberDieWochengrenzeZeigtInJederWocheNurIhrenTeil() {
        KalenderTermin blatt = termin(1, KalenderArt.UEBUNGSBLATT, MO.plusDays(4).atTime(10, 0),
                MO.plusDays(8).atTime(12, 0), true);

        WochenLayout erste = KalenderLayout.wochenLayout(MO, List.of(blatt));
        WochenLayout zweite = KalenderLayout.wochenLayout(MO.plusWeeks(1), List.of(blatt));

        assertThat(erste.teile()).extracting(p -> p.teil().typ()).containsExactly(AufgabenTeile.Typ.START);
        assertThat(zweite.teile()).extracting(p -> p.teil().typ()).containsExactly(AufgabenTeile.Typ.ENDE);
    }
}
