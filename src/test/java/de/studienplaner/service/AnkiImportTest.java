package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15b (9): Anki-Text und CSV werden zu Paaren (erfundene Beispielzeilen). */
class AnkiImportTest {

    @Test
    void ankiTextMitKopfzeilenUndHtml() {
        String text = "#separator:tab\n#html:true\n#tags column:3\n"
                + "Was ist <b>Zins</b>?\tPreis&nbsp;des Geldes<br>pro Jahr\tTag1\n"
                + "A &amp; B\tC &lt;D&gt;\n";
        assertThat(AnkiImport.lesen(text)).containsExactly(
                new AnkiImport.Paar("Was ist Zins?", "Preis des Geldes\npro Jahr"),
                new AnkiImport.Paar("A & B", "C <D>"));
    }

    @Test
    void kennungUndNotiztypSpaltenWerdenUebersprungen() {
        String text = "#separator:tab\n#guid column:1\n#notetype column:2\nab12cd\tBasic\tFrage\tAntwort\n";
        assertThat(AnkiImport.lesen(text)).containsExactly(new AnkiImport.Paar("Frage", "Antwort"));
    }

    @Test
    void csvMitKommaAnfuehrungszeichenUndZeilenumbruch() {
        String text = "\"Frage, eins\",\"Antwort \"\"A\"\"\"\r\nZwei,\"Zeile 1\nZeile 2\"\r\n";
        assertThat(AnkiImport.lesen(text)).containsExactly(
                new AnkiImport.Paar("Frage, eins", "Antwort \"A\""),
                new AnkiImport.Paar("Zwei", "Zeile 1\nZeile 2"));
    }

    @Test
    void semikolonOhneKopfUndLeereZeilenFallenWeg() {
        String text = "﻿Vorne;Hinten\n\nNurEins\nLeer;\n;Leer\nX;Y";
        assertThat(AnkiImport.lesen(text)).containsExactly(new AnkiImport.Paar("Vorne", "Hinten"), new AnkiImport.Paar("X", "Y"));
    }

    @Test
    void trennerAusKopfzeile() {
        assertThat(AnkiImport.lesen("#separator:pipe\nA|B")).containsExactly(new AnkiImport.Paar("A", "B"));
        assertThat(AnkiImport.lesen(null)).isEmpty();
    }
}
