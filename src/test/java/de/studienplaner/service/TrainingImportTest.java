package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Erfundene Trainingsdateien (keine echten Daten). */
class TrainingImportTest {

    private static final String CSV = String.join("\n",
            "Workout DateTime,Exercise,Completed Weight Value,Completed Reps,Program",
            "2026-11-02T18:00:00Z,Kniebeuge,80,5,Beispielprogramm",
            "2026-11-02T18:00:00Z,Kniebeuge,80,5,Beispielprogramm",
            "2026-11-02T18:00:00Z,Bankdrücken,\"60,5\",8,Beispielprogramm",
            "kaputt,,,,");

    @Test
    void csvMitEnglischenNamenWirdErkanntUndGleicheZeilenZaehlenAlsSaetze() {
        TrainingImport.Tabelle t = TrainingImport.lesen(CSV);
        TrainingImport.Zuordnung z = TrainingImport.vorschlag(t.kopf());
        assertThat(z).isEqualTo(new TrainingImport.Zuordnung(0, 1, 2, 3, -1));
        TrainingImport.Ergebnis e = TrainingImport.umsetzen(t, z);
        assertThat(e.uebersprungen()).isEqualTo(1);
        assertThat(e.eintraege()).containsExactly(
                new TrainingImport.Eintrag(LocalDate.of(2026, 11, 2), "Kniebeuge", 80, 5, 2),
                new TrainingImport.Eintrag(LocalDate.of(2026, 11, 2), "Bankdrücken", 60.5, 8, 1));
    }

    @Test
    void liftosaurAufwaermsaetzeFallenWegUndKommasInAnfuehrungszeichenTrennenNicht() {
        String csv = "Workout DateTime,Exercise,Is Warmup Set?,Completed Reps,Completed Weight Value,Synergist Muscles\n"
                + "2026-11-02T10:00:00.000Z,Rudern,1,8,40,\"A,B\"\n"
                + "2026-11-02T10:00:00.000Z,Rudern,0,8,60,\"A,B\"\n"
                + "2026-11-02T10:00:00.000Z,Rudern,0,0,60,\"A,B\"\n";
        TrainingImport.Tabelle t = TrainingImport.lesen(csv);
        TrainingImport.Ergebnis e = TrainingImport.umsetzen(t, TrainingImport.vorschlag(t.kopf()));
        assertThat(e.aufwaermen()).isEqualTo(1);
        assertThat(e.uebersprungen()).isEqualTo(1);
        assertThat(e.eintraege()).containsExactly(new TrainingImport.Eintrag(LocalDate.of(2026, 11, 2), "Rudern", 60, 8, 1));
    }

    @Test
    void deutscheCsvMitSemikolonUndSaetzen() {
        TrainingImport.Tabelle t = TrainingImport.lesen("Datum;Übung;Gewicht;Wdh;Sätze\n02.11.2026;Kreuzheben;100 kg;3;4\n");
        TrainingImport.Ergebnis e = TrainingImport.umsetzen(t, TrainingImport.vorschlag(t.kopf()));
        assertThat(e.eintraege()).containsExactly(new TrainingImport.Eintrag(LocalDate.of(2026, 11, 2), "Kreuzheben", 100, 3, 4));
    }

    @Test
    void jsonListeAuchVerschachteltUndPfundWerdenKg() {
        String json = "{\"history\":[{\"date\":\"2026-11-03\",\"exercise\":\"Rudern\",\"weight\":\"110 lb\",\"reps\":10}]}";
        TrainingImport.Tabelle t = TrainingImport.lesen(json);
        TrainingImport.Ergebnis e = TrainingImport.umsetzen(t, TrainingImport.vorschlag(t.kopf()));
        assertThat(e.eintraege()).singleElement().satisfies(x -> assertThat(x.kg()).isEqualTo(49.9));
        assertThatThrownBy(() -> TrainingImport.lesen("{\"a\":1}")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TrainingImport.lesen("  ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void zuordnungUeberlebtAlsSpaltennamen() {
        List<String> kopf = List.of("A", "Wann", "Was", "Last", "Wdh");
        TrainingImport.Zuordnung z = new TrainingImport.Zuordnung(1, 2, 3, 4, -1);
        String text = TrainingImport.alsText(kopf, z);
        assertThat(TrainingImport.gespeichert(List.of("Wdh", "Last", "Was", "Wann"), text)).isEqualTo(new TrainingImport.Zuordnung(3, 2, 1, 0, -1));
        assertThat(new TrainingImport.Eintrag(LocalDate.of(2026, 1, 1), "Kniebeuge", 80, 5, 1).schluessel())
                .isEqualTo(new TrainingImport.Eintrag(LocalDate.of(2026, 1, 1), "kniebeuge", 80, 5, 3).schluessel());
    }
}
