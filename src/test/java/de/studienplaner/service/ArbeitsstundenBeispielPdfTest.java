package de.studienplaner.service;

import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Mit dem Beispielprofil (erfundene Daten, festes Heute 12.11.2026) entstehen drei PDFs unter {@code target/bilder}: (a) ein Job, ein Monat,
 * (b) alle Jobs, ein ganzes Semester (mehrere Seiten), (c) mit Name und Unterschriftsfeld. Die Summen werden gegen die Arbeitsseite
 * ({@link JobService#monatsStatistik}) geprüft, je eine Seite wird als Bild gerendert.
 */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, ArbeitsstundenBeispielPdfTest.Uhr.class})
class ArbeitsstundenBeispielPdfTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 12);
    private static final Path BILDER = Path.of("target", "bilder");

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private JobService jobService;

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(d);
        }
    }

    private static int seiten(byte[] pdf) throws IOException {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return d.getNumberOfPages();
        }
    }

    private static void ablegen(String name, byte[] pdf, int seite) throws IOException {
        Files.createDirectories(BILDER);
        ArbeitsstundenPdf.schreiben(BILDER.resolve(name + ".pdf"), pdf);
        try (PDDocument d = Loader.loadPDF(pdf)) {
            ImageIO.write(new PDFRenderer(d).renderImageWithDPI(seite, 110), "png", BILDER.resolve(name + ".png").toFile());
        }
    }

    private static int summe(List<ArbeitsstundenEinsatz> eins) {
        return eins.stream().mapToInt(ArbeitsstundenEinsatz::minuten).sum();
    }

    @Test
    void dreiPdfsMitDemBeispielprofil() throws IOException {
        Long profil = beispiel.anlegen().profilId();
        ArbeitsstundenAngaben angaben = jobService.arbeitsstundenAngaben(profil);
        assertThat(angaben.nutzerName()).isEqualTo("Erika Beispiel");

        JobZeile cafe = jobService.jobsListe(profil).stream().filter(j -> j.name().equals("Beispielcafé")).findFirst().orElseThrow();
        JobEingabe e = cafe.eingabe();
        jobService.jobAendern(cafe.id(), new JobEingabe(e.name(), e.arbeitgeber(), e.verguetung(), e.stundenlohn(), e.monatsgehalt(), e.seit(),
                e.bis(), e.festeTage(), e.zeitVon(), e.zeitBis(), e.ort(), e.kommentar(), e.einheitMinuten(), e.gehaltsart(),
                e.sollStundenProWoche(), e.wochenProMonat(), e.startsaldoStunden(), 25));

        // (a) ein Job, ein Monat (Oktober 2026), ohne Name
        YearMonth oktober = YearMonth.of(2026, 10);
        ArbeitsstundenZeitraum.Zeitraum monat = ArbeitsstundenZeitraum.monat(oktober);
        List<ArbeitsstundenEinsatz> a = jobService.arbeitsstundenEinsaetze(profil, monat.von(), monat.bis(), JobFilter.job(cafe.id()));
        int seiteMinuten = jobService.monatsStatistik(profil, oktober, JobFilter.job(cafe.id())).minutenGesamt();
        assertThat(a).isNotEmpty();
        assertThat(summe(a)).as("Summe wie die Arbeitsseite").isEqualTo(seiteMinuten);
        byte[] pdfA = ArbeitsstundenPdf.erzeugen(new ArbeitsstundenPdf.Kopf(monat.von(), monat.bis(), "Beispielcafé", false, HEUTE, null, true, false), a);
        String ta = text(pdfA);
        assertThat(ta).contains("Beispielcafé").contains(ArbeitRechnung.stundenText(seiteMinuten)).contains("Gesamt mit Wegzeit")
                .contains(ArbeitRechnung.stundenText(seiteMinuten + 25 * a.size())).doesNotContain("Name:").doesNotContain("Erika");
        ablegen("arbeitsstunden-a-ein-job-monat", pdfA, 0);

        // (b) alle Jobs, ganzes Semester: mehrere Seiten
        ArbeitsstundenZeitraum.Zeitraum sem = ArbeitsstundenZeitraum.semester(angaben.aktuellesSemester(), angaben.aktuellesSemester(), HEUTE);
        List<ArbeitsstundenEinsatz> b = jobService.arbeitsstundenEinsaetze(profil, sem.von(), sem.bis(), JobFilter.ALLE);
        int summeSeite = 0;
        for (YearMonth m = YearMonth.from(sem.von()); !m.isAfter(YearMonth.from(sem.bis())); m = m.plusMonths(1)) {
            summeSeite += jobService.monatsStatistik(profil, m, JobFilter.ALLE).minutenGesamt();
        }
        assertThat(summe(b)).as("Semestersumme = Summe der Monatsstatistiken der Arbeitsseite").isEqualTo(summeSeite);
        byte[] pdfB = ArbeitsstundenPdf.erzeugen(new ArbeitsstundenPdf.Kopf(sem.von(), sem.bis(), "Alle Jobs", true, HEUTE, null, true, false), b);
        String tb = text(pdfB);
        int n = seiten(pdfB);
        assertThat(n).as("mehrere Seiten").isGreaterThan(1);
        for (int i = 1; i <= n; i++) {
            assertThat(tb).contains("Seite " + i + " von " + n);
        }
        assertThat(tb.split("Wochentag", -1).length - 1).as("Tabellenkopf auf jeder Seite").isEqualTo(n);
        assertThat(tb).contains("Gesamt aller Jobs").contains(ArbeitRechnung.stundenText(summeSeite)).contains("Job: Beispielcafé")
                .contains("Job: Beispielhilfskraft").doesNotContain("Name:").doesNotContain("Erika");
        ablegen("arbeitsstunden-b-alle-jobs-semester", pdfB, 0);
        ablegen("arbeitsstunden-b-alle-jobs-semester-seite-2", pdfB, 1);

        // (c) mit Name und Unterschriftsfeld (ein Job, eigener Zeitraum 01.10. bis 12.11.)
        List<ArbeitsstundenEinsatz> c = jobService.arbeitsstundenEinsaetze(profil, LocalDate.of(2026, 10, 1), HEUTE, JobFilter.ALLE);
        byte[] pdfC = ArbeitsstundenPdf.erzeugen(new ArbeitsstundenPdf.Kopf(LocalDate.of(2026, 10, 1), HEUTE, "Alle Jobs", true, HEUTE,
                angaben.nutzerName(), true, true), c);
        assertThat(text(pdfC)).contains("Name: Erika Beispiel").contains("Ort, Datum").contains("Unterschrift");
        ablegen("arbeitsstunden-c-name-unterschrift", pdfC, seiten(pdfC) - 1);
    }
}
