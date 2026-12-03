package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Notizen mit Modulbezug: Zuordnung, Filter nach Modul und Zahl für „Notizen (n) ›“ (erfundene Nummern, eigene Testdatenbank). */
@DataJpaTest
@Import(ProduktivService.class)
class NotizModulTest {

    @Autowired
    private ProduktivService dienst;

    @Test
    void filterUndZahlJeModul() {
        dienst.notizSpeichern(1L, null, "Mathe A", "Ableitungen", 10L);
        dienst.notizSpeichern(1L, null, "Mathe B", "Integrale", 10L);
        dienst.notizSpeichern(1L, null, "Info", "Schleifen", 20L);
        dienst.notizSpeichern(1L, null, "Ohne Modul", "frei", null);
        dienst.notizSpeichern(2L, null, "Anderes Profil", "x", 10L);

        assertThat(dienst.notizen(1L, "", 10L)).extracting(ProduktivService.NotizZeile::titel).containsExactlyInAnyOrder("Mathe A", "Mathe B");
        assertThat(dienst.notizen(1L, "integrale", 10L)).extracting(ProduktivService.NotizZeile::titel).containsExactly("Mathe B");
        assertThat(dienst.notizen(1L, "", null)).hasSize(4);
        assertThat(dienst.notizAnzahl(1L, 10L)).isEqualTo(2);
        assertThat(dienst.notizAnzahl(1L, 99L)).isZero();
    }

    @Test
    void zuordnungAendernUndLoesen() {
        Long id = dienst.notizSpeichern(1L, null, "Titel", "Text", 10L);
        dienst.notizSpeichern(1L, id, "Titel", "Text", 20L);
        assertThat(dienst.notizAnzahl(1L, 10L)).isZero();
        assertThat(dienst.notizAnzahl(1L, 20L)).isEqualTo(1);
        dienst.notizSpeichern(1L, id, "Titel", "Text", null);
        assertThat(dienst.notizen(1L, "", null).get(0).modulId()).isNull();
        assertThat(ProduktivText.notizenLink(3)).isEqualTo("Notizen (3) ›");
    }
}
