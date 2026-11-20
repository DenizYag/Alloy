package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Notizen als .txt: Titel, Zeichensatz, erlaubte und freie Dateinamen. */
class NotizDateiTest {

    @Test
    void titelZeichensatzUndDateinamen() {
        assertThat(NotizDatei.istText("Beispiel.TXT")).isTrue();
        assertThat(NotizDatei.istText("Beispiel.pdf")).isFalse();
        assertThat(NotizDatei.titel("Vorlesung 3.txt")).isEqualTo("Vorlesung 3");
        assertThat(NotizDatei.titel(".txt")).isEqualTo("Notiz");
        assertThat(NotizDatei.text("Grüße".getBytes(StandardCharsets.UTF_8))).isEqualTo("Grüße");
        byte[] mitBom = ("﻿" + "Grüße").getBytes(StandardCharsets.UTF_8);
        assertThat(NotizDatei.text(mitBom)).isEqualTo("Grüße");
        assertThat(NotizDatei.text("Grüße".getBytes(Charset.forName("windows-1252")))).isEqualTo("Grüße");
        assertThat(NotizDatei.dateiname("Plan: Woche 1/2?", Set.of())).isEqualTo("Plan_ Woche 1_2_.txt");
        assertThat(NotizDatei.dateiname("Beispiel", Set.of("beispiel.txt", "Beispiel (2).txt"))).isEqualTo("Beispiel (3).txt");
        assertThat(NotizDatei.dateiname("  ...", Set.of())).isEqualTo("Notiz.txt");
    }
}
