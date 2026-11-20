package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Spuren am Äquator (keine echten Orte): GPX, TCX und der Strava-Datenexport. */
class LaufImportTest {

    private static final ZoneId UTC = ZoneId.of("UTC");

    private static String gpx(int punkte) {
        StringBuilder b = new StringBuilder("<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"Beispiel\"><trk><trkseg>");
        for (int i = 0; i < punkte; i++) {
            b.append("<trkpt lat=\"0.0\" lon=\"").append(String.format(java.util.Locale.ROOT, "%.5f", i * 0.009))
                    .append("\"><time>2026-11-13T18:").append(String.format("%02d", i * 5)).append(":00Z</time></trkpt>");
        }
        return b.append("</trkseg></trk></gpx>").toString();
    }

    @Test
    void gpxStreckeDauerDatumUndLinie() {
        // 0,009° Länge am Äquator ≈ 1,0 km; 6 Punkte = 5 Abschnitte ≈ 5,0 km in 25 Minuten
        Optional<LaufImport.Gelesen> l = LaufImport.spur(new ByteArrayInputStream(gpx(6).getBytes(StandardCharsets.UTF_8)), UTC);
        assertThat(l).hasValueSatisfying(g -> {
            assertThat(g.datum()).isEqualTo(LocalDate.of(2026, 11, 13));
            assertThat(g.km()).isBetween(4.95, 5.05);
            assertThat(g.sekunden()).isEqualTo(25 * 60);
            assertThat(g.punkte()).hasSize(6);
        });
        assertThat(LaufImport.ausText(LaufImport.alsText(l.get().punkte()))).hasSize(6);
        assertThat(LaufImport.spur(new ByteArrayInputStream("<gpx/>".getBytes(StandardCharsets.UTF_8)), UTC)).as("ohne Zeit kein Lauf").isEmpty();
    }

    @Test
    void tcxNimmtDieStreckeDerUhr() {
        String tcx = "<TrainingCenterDatabase><Activities><Activity Sport=\"Running\"><Lap>"
                + "<Track><Trackpoint><Time>2026-11-12T07:00:00Z</Time><Position><LatitudeDegrees>0.0</LatitudeDegrees><LongitudeDegrees>0.0"
                + "</LongitudeDegrees></Position></Trackpoint><Trackpoint><Time>2026-11-12T07:30:00Z</Time><Position><LatitudeDegrees>0.0"
                + "</LatitudeDegrees><LongitudeDegrees>0.045</LongitudeDegrees></Position><DistanceMeters>5100.0</DistanceMeters></Trackpoint>"
                + "</Track></Lap></Activity></Activities></TrainingCenterDatabase>";
        assertThat(LaufImport.spur(new ByteArrayInputStream(tcx.getBytes(StandardCharsets.UTF_8)), UTC)).hasValueSatisfying(g -> {
            assertThat(g.km()).isEqualTo(5.1);
            assertThat(g.sekunden()).isEqualTo(1800);
        });
    }

    @Test
    void stravaExportNurLaeufeMitStreckeAusDerGpx() {
        String csv = "Activity ID,Activity Date,Activity Name,Activity Type,Elapsed Time,Distance,Filename\n"
                + "1,\"Nov 13, 2026, 6:30:00 PM\",Beispiellauf,Run,1500,5.02,activities/1.gpx\n"
                + "2,\"Nov 12, 2026, 7:00:00 AM\",Beispielrad,Ride,3600,25.0,activities/2.gpx\n";
        List<LaufImport.Gelesen> l = LaufImport.stravaCsv(csv, name -> name.equals("activities/1.gpx")
                ? LaufImport.spur(new ByteArrayInputStream(gpx(3).getBytes(StandardCharsets.UTF_8)), UTC) : Optional.empty());
        assertThat(l).singleElement().satisfies(g -> {
            assertThat(g.datum()).isEqualTo(LocalDate.of(2026, 11, 13));
            assertThat(g.km()).isEqualTo(5.02);
            assertThat(g.sekunden()).isEqualTo(1500);
            assertThat(g.punkte()).hasSize(3);
        });
        assertThat(LaufImport.ausduennen(java.util.Collections.nCopies(1000, new double[] {0, 0}))).hasSize(LaufImport.MAX_PUNKTE);
    }

    @Test
    void deutscherStravaExportMitKommazahlUndUmbruchInDerBeschreibung() {
        String csv = "Aktivitäts-ID,Aktivitätsdatum,Name der Aktivität,Aktivitätsart,Aktivitätsbeschreibung,Verstrichene Zeit,Distanz,Dateiname\n"
                + "1,\"13.11.2026, 18:30:00\",Abendlauf,Lauf,\"Zeile eins\nZeile zwei\",1500,\"5,02\",\n"
                + "2,\"14.11.2026, 09:00:00\",Rad,Radfahrt,,3600,\"20,0\",\n";
        assertThat(LaufImport.stravaCsv(csv, name -> Optional.empty())).singleElement().satisfies(g -> {
            assertThat(g.datum()).isEqualTo(LocalDate.of(2026, 11, 13));
            assertThat(g.km()).isEqualTo(5.02);
        });
    }

    /**
     * Runde 8: Der Lauf vom 14.11. fehlte nach dem Strava-.zip. Strava schreibt das Datum in UTC (ein Lauf kurz nach Mitternacht landete am
     * Vortag), Zeiten mit Komma, Monatsnamen ohne Punkt, ein schmales Leerzeichen vor PM, eine unmögliche Bewegungszeit. Kein Lauf geht
     * verloren, keiner bekommt ein falsches Datum. Erfundene Werte.
     */
    @Test
    void stravaZipVerliertKeinenLaufUndNimmtDenLokalenTag() {
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        String csv = "Activity ID,Activity Date,Activity Name,Activity Type,Elapsed Time,Distance,Filename,Moving Time\n"
                + "1,\"Nov 13, 2026, 11:30:00 PM\",Mitternacht,Run,1800,5.00,,1750.0\n"
                + "2,\"Nov 12, 2026, 6:00:00 PM\",Schmal,Run,\"1834,0\",5.10,,\n"
                + "3,\"Nov 11, 2026, 6:00:00 PM\",Uhrfehler,Run,1900,5.00,,30.0\n"
                + "4,\"Nov 10, 2026, 6:00:00 PM\",Ohne Strecke,Run,1900,,activities/4.gpx,\n";
        List<LaufImport.Gelesen> l = LaufImport.stravaCsv(csv, name -> name.equals("activities/4.gpx")
                ? LaufImport.spur(new ByteArrayInputStream(gpx(6).getBytes(StandardCharsets.UTF_8)), berlin) : Optional.empty(), berlin);
        assertThat(l).hasSize(4);
        assertThat(l.get(0).datum()).as("23:30 UTC ist in Berlin schon der 14.").isEqualTo(LocalDate.of(2026, 11, 14));
        assertThat(l.get(1).sekunden()).isEqualTo(1834);
        assertThat(l.get(2).sekunden()).as("unmögliche Bewegungszeit: die Gesamtzeit").isEqualTo(1900);
        assertThat(l.get(3).km()).as("Strecke aus der Spur").isBetween(4.95, 5.05);
        assertThat(l.get(3).datum()).as("Tag der Spur").isEqualTo(LocalDate.of(2026, 11, 13));

        String deutsch = "Aktivitäts-ID,Aktivitätsdatum,Name der Aktivität,Aktivitätsart,Verstrichene Zeit,Distanz,Dateiname\n"
                + "1,\"14. Nov. 2026, 07:00:00\",A,Lauf,1800,\"5,00\",\n"
                + "2,\"14. Nov 2026, 17:00:00\",B,Lauf,1800,\"8,00\",\n"
                + "3,\"3. Sept. 2026, 17:00:00\",C,Lauf,1800,\"6,00\",\n";
        assertThat(LaufImport.stravaCsv(deutsch, name -> Optional.empty(), berlin)).extracting(LaufImport.Gelesen::datum)
                .containsExactly(LocalDate.of(2026, 11, 14), LocalDate.of(2026, 11, 14), LocalDate.of(2026, 9, 3));
    }

    @Test
    void eineKaputteSpurDateiVerwirftDenLaufNicht() {
        // Runde 7: Ein Lauf fehlte nach dem Import; wirft das Lesen der Spur, zählt der Lauf trotzdem (dann ohne Karte). Erfundene Werte.
        String csv = "Activity ID,Activity Date,Activity Name,Activity Type,Elapsed Time,Distance,Filename\n"
                + "1,\"Nov 14, 2026, 9:00:00 AM\",Lauf,Run,1800,5.00,activities/1.fit.gz\n";
        assertThat(LaufImport.stravaCsv(csv, name -> { throw new IllegalStateException("Spur unlesbar"); })).singleElement()
                .satisfies(g -> assertThat(g.punkte()).isEmpty());
    }
}
