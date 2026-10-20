package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.StatusDatenFreigabe.Feld;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Welche Datumsfelder der Status bei welchem Status frei sind (5 Status mal 3 Felder). */
class StatusDatenFreigabeTest {

    private static String frei(ArbeitStatus status) {
        StringBuilder sb = new StringBuilder();
        for (Feld feld : Feld.values()) {
            sb.append(StatusDatenFreigabe.frei(status, feld) ? '1' : '0');
        }
        return sb.toString(); // Reihenfolge: Fertig am, Abgeschickt am, Erhalten am
    }

    @Test
    void geplantSperrtAlle() {
        assertThat(frei(ArbeitStatus.GEPLANT)).isEqualTo("000");
    }

    @Test
    void fertigGibtNurFertigAmFrei() {
        assertThat(frei(ArbeitStatus.FERTIG)).isEqualTo("100");
    }

    @Test
    void abgeschicktGibtFertigAmUndAbgeschicktAmFrei() {
        assertThat(frei(ArbeitStatus.ABGESCHICKT)).isEqualTo("110");
    }

    @Test
    void erhaltenGibtAlleFrei() {
        assertThat(frei(ArbeitStatus.ERHALTEN)).isEqualTo("111");
    }

    @Test
    void ausgefallenSperrtAlle() {
        assertThat(frei(ArbeitStatus.AUSGEFALLEN)).isEqualTo("000");
    }

    @Test
    void keinStatusGiltWieGeplant() {
        assertThat(frei(null)).isEqualTo("000");
    }

    @Test
    void gesperrteFelderNennenWannSieFreiWerden() {
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.GEPLANT, Feld.FERTIG))
                .isEqualTo("Wird frei, sobald der Status Fertig erreicht ist.");
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.GEPLANT, Feld.ABGESCHICKT))
                .isEqualTo("Wird frei, sobald der Status Abgeschickt erreicht ist.");
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.FERTIG, Feld.ERHALTEN))
                .isEqualTo("Wird frei, sobald der Status Erhalten erreicht ist.");
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.AUSGEFALLEN, Feld.FERTIG))
                .isEqualTo("Ein ausgefallener Einsatz hat keine Daten.");
    }

    @Test
    void freieFelderHabenKeinenGrund() {
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.ERHALTEN, Feld.FERTIG)).isNull();
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.ABGESCHICKT, Feld.ABGESCHICKT)).isNull();
    }

    @Test
    void keinGrundTextEnthaeltDasWortTermin() {
        for (ArbeitStatus status : ArbeitStatus.values()) {
            for (Feld feld : Feld.values()) {
                String grund = StatusDatenFreigabe.grund(status, feld);
                if (grund != null) {
                    assertThat(grund).doesNotContain("Termin");
                }
            }
        }
        assertThat(StatusDatenFreigabe.GEHALT_GRUND).doesNotContain("Termin");
    }
}
