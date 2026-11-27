package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Paket P2, Zielrechner (rein, ohne Datenbank, erfundene Module): Restgewicht nur aus Modulen, die noch zählen können. */
class P2PrognoseTest {

    private final PrognoseService service = new PrognoseService(null);

    private static Modul modul(String name, int cp, int maxVersuche, Versuchsergebnis... ergebnisse) {
        Modul m = new Modul(name, cp, 1);
        m.setMaxVersuche(maxVersuche);
        int semester = 1;
        for (Versuchsergebnis e : ergebnisse) {
            Versuch v = new Versuch(semester++);
            v.setErgebnis(e);
            if (e == Versuchsergebnis.BESTANDEN) {
                v.setNote(2.0);
            }
            m.addVersuch(v);
        }
        return m;
    }

    private static int restLp(PrognoseDaten d) {
        return d.offeneEintraege().stream().mapToInt(Notenrechnung.Eintrag::lp).sum();
    }

    /** 3: Ein endgültig nicht bestandenes Modul zählt nicht zum Rest; seine LP fehlen noch („noch nicht angelegt“). */
    @Test
    void aufgebrauchteModuleZaehlenNichtZumRest() {
        Studiengang profil = new Studiengang("Beispielstudium", 30, 6);
        profil.addModul(modul("Bestanden", 6, 3, Versuchsergebnis.BESTANDEN));
        profil.addModul(modul("Offen", 6, 3));
        profil.addModul(modul("Endgültig", 6, 1, Versuchsergebnis.NICHT_BESTANDEN));

        PrognoseDaten d = service.berechne(profil);

        assertThat(d.offen()).extracting(PrognoseDaten.OffenesModul::name).containsExactly("Offen");
        assertThat(restLp(d)).isEqualTo(6);
        assertThat(d.fehlendeCp()).as("30 − 6 erreicht − 6 offen").isEqualTo(18);
    }

    /** 3: Überzählige Wahlpflicht: das Restgewicht ist höchstens die offenen LP des Profils. */
    @Test
    void restgewichtHoechstensDieOffenenLp() {
        Studiengang profil = new Studiengang("Beispielstudium", 12, 6);
        profil.addModul(modul("Bestanden", 6, 3, Versuchsergebnis.BESTANDEN));
        profil.addModul(modul("Wahl A", 6, 3));
        profil.addModul(modul("Wahl B", 6, 3));

        PrognoseDaten d = service.berechne(profil);

        assertThat(d.offen()).hasSize(2); // die Tabelle zeigt weiter beide
        assertThat(restLp(d)).isEqualTo(6);
        assertThat(d.fehlendeCp()).isZero();
    }
}
