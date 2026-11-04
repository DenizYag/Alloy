package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Hochschule und die anderen persönlichen Felder kommen nie in einen Import-Entwurf (wie der Name); alte Entwürfe bleiben lesbar. */
class ProfilEntwurfDatenschutzTest {

    @Test
    void entwurfEnthaeltWederNameNochHochschuleNochAndereNeueFelder() {
        ImportSitzung s = new ImportSitzung();
        s.handbuch(true, ImportSitzung.Stand.FERTIG, new HandbuchErgebnis("Bachelor Beispielkunde", "01.01.2030", true, List.of(), List.of()));
        s.profil(new ProfilEingabe("Beispielkunde", Abschluss.BACHELOR, 2, 180, 6, 0, 4, Semesterlage.WINTER, "Beispielname",
                "Hochschule Geheim", "2025W", 2, new BigDecimal("1.3"), 4));

        ImportEntwurfDaten daten = s.entwurfDaten();
        String text = EntwurfJson.schreiben(daten);

        ProfilEingabe p = daten.profil();
        assertThat(p.nutzerName()).isNull();
        assertThat(p.hochschule()).isNull();
        assertThat(p.studienbeginn()).isNull();
        assertThat(p.angerechneteFachsemester()).isNull();
        assertThat(p.wunschNote()).isNull();
        assertThat(p.avatarFarbe()).isNull();
        assertThat(text).doesNotContain("Hochschule Geheim").doesNotContain("Beispielname");
        assertThat(p.name()).isEqualTo("Beispielkunde"); // der Studiengang bleibt
    }

    @Test
    void eingabeUeberlebtDenRundlaufUndEinAlterEntwurfOhneNeueFelderBleibtLesbar() {
        ProfilEingabe voll = new ProfilEingabe("Beispielkunde", Abschluss.BACHELOR, 2, 180, 6, 0, 4, Semesterlage.WINTER, null,
                "Hochschule", "2025W", 2, new BigDecimal("1.3"), 4);
        assertThat(EntwurfJson.lesen(EntwurfJson.schreiben(voll), ProfilEingabe.class)).isEqualTo(voll);

        String alt = "{\"name\":\"Beispielkunde\",\"abschluss\":\"BACHELOR\",\"aktuellesSemester\":2,\"gesamtCp\":180,"
                + "\"regelstudienzeit\":6,\"erreichteCp\":0,\"erlaubteVersuche\":4,\"ersteSemesterLage\":\"WINTER\",\"nutzerName\":null}";
        ProfilEingabe gelesen = EntwurfJson.lesen(alt, ProfilEingabe.class);
        assertThat(gelesen.name()).isEqualTo("Beispielkunde");
        assertThat(gelesen.hochschule()).isNull();
        assertThat(gelesen.hatDetails()).isFalse();
    }
}
