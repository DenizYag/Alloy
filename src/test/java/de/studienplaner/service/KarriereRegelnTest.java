package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Statistik im Kopf der Karriere-Seite und Regeln der Bewerbungen (rein, „heute“ als Parameter). */
class KarriereRegelnTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 3, 10);

    private static BewerbungZeile b(long id, BewerbungStatus status, LocalDate seit, LocalDate frist, LocalDate gespraech) {
        return new BewerbungZeile(id, "Firma" + id, null, status, seit, null, frist, gespraech, null, null, null);
    }

    @Test
    void leereListeHatKeineQuoten() {
        KarriereRegeln.Stand s = KarriereRegeln.stand(List.of(), HEUTE);

        assertThat(s.offen()).isZero();
        assertThat(s.quoteGespraech()).isNull();
        assertThat(s.quoteZusage()).isNull();
        assertThat(s.tageSeitAntwort()).isNull();
    }

    @Test
    void quotenOffeneUndTageSeitLetzterAntwort() {
        List<BewerbungZeile> liste = List.of(
                b(1, BewerbungStatus.MERKLISTE, HEUTE.minusDays(30), null, null),
                b(2, BewerbungStatus.BEWORBEN, HEUTE.minusDays(20), null, null),
                b(3, BewerbungStatus.BEWORBEN, HEUTE.minusDays(15), null, null),
                b(4, BewerbungStatus.GESPRAECH, HEUTE.minusDays(4), null, HEUTE.plusDays(2)),
                b(5, BewerbungStatus.ZUSAGE, HEUTE.minusDays(9), null, null),
                b(6, BewerbungStatus.ABSAGE, HEUTE.minusDays(12), null, null));

        KarriereRegeln.Stand s = KarriereRegeln.stand(liste, HEUTE);

        assertThat(s.offen()).isEqualTo(3);                 // 2 x beworben, 1 x Gespräch
        assertThat(s.beworben()).isEqualTo(5);              // alles außer Merkliste
        assertThat(s.gespraech()).isEqualTo(2);             // Gespräch + Zusage
        assertThat(s.zusage()).isEqualTo(1);
        assertThat(s.quoteGespraech()).isEqualTo(40);       // 2 von 5
        assertThat(s.quoteZusage()).isEqualTo(50);          // 1 von 2
        assertThat(s.tageSeitAntwort()).isEqualTo(4);       // jüngste Antwort ist das Gespräch
    }

    @Test
    void absageNachGespraechZaehltAlsGespraech() {
        KarriereRegeln.Stand s = KarriereRegeln.stand(
                List.of(b(1, BewerbungStatus.ABSAGE, HEUTE.minusDays(1), null, HEUTE.minusDays(3))), HEUTE);

        assertThat(s.gespraech()).isEqualTo(1);
        assertThat(s.quoteGespraech()).isEqualTo(100);
    }

    @Test
    void naechsterStatus() {
        assertThat(KarriereRegeln.naechster(BewerbungStatus.MERKLISTE)).isEqualTo(BewerbungStatus.BEWORBEN);
        assertThat(KarriereRegeln.naechster(BewerbungStatus.BEWORBEN)).isEqualTo(BewerbungStatus.GESPRAECH);
        assertThat(KarriereRegeln.naechster(BewerbungStatus.GESPRAECH)).isEqualTo(BewerbungStatus.ZUSAGE);
        assertThat(KarriereRegeln.naechster(BewerbungStatus.ZUSAGE)).isNull();
        assertThat(KarriereRegeln.naechster(BewerbungStatus.ABSAGE)).isNull();
    }

    @Test
    void dringendeFristNurAufDerMerklisteUndInnerhalbDerTage() {
        List<BewerbungZeile> liste = List.of(
                b(1, BewerbungStatus.MERKLISTE, HEUTE, HEUTE.plusDays(5), null),          // zu spät dran im Sinn von zu weit weg
                b(2, BewerbungStatus.MERKLISTE, HEUTE, HEUTE.plusDays(3), null),
                b(3, BewerbungStatus.MERKLISTE, HEUTE, HEUTE.minusDays(1), null),         // schon vorbei
                b(4, BewerbungStatus.BEWORBEN, HEUTE, HEUTE.plusDays(1), null));          // nicht mehr auf der Merkliste

        assertThat(KarriereRegeln.dringendeFrist(liste, HEUTE)).map(BewerbungZeile::id).contains(2L);
        assertThat(KarriereRegeln.dringendeFrist(liste.subList(0, 1), HEUTE)).isEmpty();
    }
}
