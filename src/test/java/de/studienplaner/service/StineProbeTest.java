package de.studienplaner.service;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Nur lokal, nur mit -Dstine.probe=true und nur, wenn die echten Dateien in docs/intern liegen. Schreibt den Rohtext des
 * PDFs nach docs/intern/handbuch-rohtext.txt (ignoriert) und gibt für beide Dateien NUR Zahlen aus (keine Namen, kein Inhalt).
 * Befehl: mvn test -Dtest=StineProbeTest -Dstine.probe=true
 */
class StineProbeTest {

    @Test
    void rohtextDesHandbuchsSchreiben() throws IOException {
        Path pdf = Path.of("docs/intern/Modulhandbuch.pdf");
        Assumptions.assumeTrue(Boolean.getBoolean("stine.probe") && Files.exists(pdf));
        List<String> seiten = HandbuchTextQuelle.seiten(pdf);
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < seiten.size(); i++) {
            text.append("=== SEITE ").append(i + 1).append(" ===\n").append(seiten.get(i));
        }
        Files.writeString(Path.of("docs/intern/handbuch-rohtext.txt"), text.toString());
    }

    /** Beide Fassungen des Kontos (alt: nur die Tabelle, neu: ganze Seite) müssen dieselben Zahlen ergeben. */
    @Test
    void kontoZahlenAusgeben() throws IOException {
        Assumptions.assumeTrue(Boolean.getBoolean("stine.probe"));
        for (String datei : new String[] {"leistungskonto-original.txt", "leistungskonto-ganze-seite.txt"}) {
            Path konto = Path.of("docs/intern", datei);
            if (!Files.exists(konto)) {
                System.out.println("PROBE Konto " + datei.hashCode() + ": Datei nicht vorhanden");
                continue;
            }
            long beginn = System.nanoTime();
            var k = LeistungskontoParser.lesen(Files.readString(konto));
            System.out.println("PROBE Konto Lesezeit: " + (System.nanoTime() - beginn) / 1_000_000 + " ms");
            var alle = k.bereiche().stream().flatMap(b -> b.module().stream()).toList();
            var summe = alle.stream().filter(m -> m.istBestanden() && m.cp() != null).map(m -> m.cp())
                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
            System.out.println("PROBE Konto " + datei.hashCode() + ": Bereiche=" + k.bereiche().size() + ", Module=" + alle.size()
                    + ", bestanden=" + alle.stream().filter(m -> m.istBestanden()).count()
                    + ", mit Note=" + alle.stream().filter(m -> m.istBestanden() && m.note() != null).count()
                    + ", nur b=" + alle.stream().filter(m -> m.ohneNote()).count()
                    + ", offen=" + alle.stream().filter(m -> m.istOffen()).count()
                    + ", Summe bestandener Punkte=" + summe + ", Gesamtnote=" + k.gesamtnote()
                    + ", Pflicht-Punkte je Bereich=" + k.bereiche().stream().map(b -> b.mindestCp().toPlainString()).toList()
                    + ", Warnungen=" + k.warnungen().size());
            org.assertj.core.api.Assertions.assertThat(k.bereiche()).hasSize(8);
            org.assertj.core.api.Assertions.assertThat(alle).hasSize(27);
            org.assertj.core.api.Assertions.assertThat(alle.stream().filter(m -> m.istBestanden()).count()).isEqualTo(11);
            org.assertj.core.api.Assertions.assertThat(alle.stream().filter(m -> m.istBestanden() && m.note() != null).count()).isEqualTo(8);
            org.assertj.core.api.Assertions.assertThat(alle.stream().filter(m -> m.ohneNote()).count()).isEqualTo(3);
            org.assertj.core.api.Assertions.assertThat(alle.stream().filter(m -> m.istOffen()).count()).isEqualTo(16);
            org.assertj.core.api.Assertions.assertThat(summe).isEqualByComparingTo("63.0");
            org.assertj.core.api.Assertions.assertThat(k.gesamtnote()).isEqualByComparingTo("3.38");
            org.assertj.core.api.Assertions.assertThat(k.warnungen()).isEmpty();
        }
    }

    @Test
    void zahlenDerEchtenDateienAusgeben() throws IOException {
        Path pdf = Path.of("docs/intern/Modulhandbuch.pdf");
        Path konto = Path.of("docs/intern/leistungskonto-original.txt");
        Assumptions.assumeTrue(Boolean.getBoolean("stine.probe") && Files.exists(pdf) && Files.exists(konto));

        var k = LeistungskontoParser.lesen(Files.readString(konto));
        var alle = k.bereiche().stream().flatMap(b -> b.module().stream()).toList();
        System.out.println("PROBE Leistungskonto: Bereiche=" + k.bereiche().size() + ", Module=" + alle.size()
                + ", bestanden=" + alle.stream().filter(m -> m.istBestanden()).count()
                + ", offen=" + alle.stream().filter(m -> m.istOffen()).count()
                + ", mit Note=" + alle.stream().filter(m -> m.note() != null).count()
                + ", nur b=" + alle.stream().filter(m -> m.ohneNote()).count()
                + ", unvollstaendig=" + alle.stream().filter(m -> m.unvollstaendig()).count()
                + ", Summe bestandener Punkte=" + alle.stream().filter(m -> m.istBestanden() && m.cp() != null)
                        .map(m -> m.cp()).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)
                + ", Gesamtnote=" + k.gesamtnote() + ", Warnungen=" + k.warnungen().size());

        var h = HandbuchParser.lesen(HandbuchTextQuelle.seiten(pdf));
        var m = h.module();
        System.out.println("PROBE Handbuch: Module=" + m.size() + ", Vollform=" + m.stream().filter(x -> !x.kurzform()).count()
                + ", Kurzform=" + m.stream().filter(x -> x.kurzform()).count()
                + ", Pflicht=" + m.stream().filter(x -> x.typ() == HandbuchModul.Typ.PFLICHT).count()
                + ", Wahlpflicht=" + m.stream().filter(x -> x.typ() == HandbuchModul.Typ.WAHLPFLICHT).count()
                + ", mit Punkten=" + m.stream().filter(x -> x.cp() != null).count()
                + ", mit Voraussetzung=" + m.stream().filter(x -> x.voraussetzungText() != null).count()
                + ", davon verbindlich nicht leer=" + m.stream().filter(x -> !x.voraussetzungKuerzel().isEmpty()
                        || x.voraussetzungMindestCp() != null).count()
                + ", mit Pruefungsdauer=" + m.stream().filter(x -> x.pruefungMinuten() != null).count()
                + ", mit Selbststudium=" + m.stream().filter(x -> x.selbststudiumStunden() != null).count()
                + ", mit Praesenz=" + m.stream().filter(x -> x.praesenzStunden() != null).count()
                + ", mit Pruefungsform=" + m.stream().filter(x -> x.pruefungsform() != null).count()
                + ", Semesterlage bekannt=" + m.stream().filter(x -> x.semesterlage() != de.studienplaner.model.Semesterlage.UNBEKANNT).count()
                + ", Summe Pflicht-Punkte=" + m.stream().filter(x -> x.typ() == HandbuchModul.Typ.PFLICHT && x.cp() != null)
                        .map(x -> x.cp()).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)
                + ", Summe Wahlpflicht-Punkte=" + m.stream().filter(x -> x.typ() == HandbuchModul.Typ.WAHLPFLICHT && x.cp() != null)
                        .map(x -> x.cp()).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)
                + ", Warnungen=" + h.warnungen().size() + ", Titelseite: Studiengang=" + (h.studiengang() != null)
                + ", Stand=" + (h.stand() != null));

        System.out.println("PROBE Felder von " + m.size() + ": Kuerzel=" + m.stream().filter(x -> x.kuerzel() != null).count()
                + ", Name=" + m.stream().filter(x -> x.titel() != null).count()
                + ", Punkte=" + m.stream().filter(x -> x.cp() != null).count()
                + ", Semesterlage=" + m.stream().filter(x -> x.semesterlage() != de.studienplaner.model.Semesterlage.UNBEKANNT).count()
                + ", empfohlenes Semester=" + m.stream().filter(x -> x.empfohlenesSemester() != null).count()
                + ", Pruefungsform=" + m.stream().filter(x -> x.pruefungsform() != null).count()
                + ", Pruefungsdauer=" + m.stream().filter(x -> x.pruefungMinuten() != null).count()
                + ", Praesenz=" + m.stream().filter(x -> x.praesenzStunden() != null).count()
                + ", Selbststudium=" + m.stream().filter(x -> x.selbststudiumStunden() != null).count()
                + ", Studienleistung=" + m.stream().filter(x -> x.studienleistung() != null).count()
                + ", Muendlich=" + m.stream().filter(x -> x.muendlichMoeglich() != null).count()
                + ", Benotung=" + m.stream().filter(x -> x.benotung() != null).count()
                + ", Uebungs-Punkte=" + m.stream().filter(x -> x.uebungsCp() != null).count()
                + ", Voraussetzungen=" + m.stream().filter(x -> !x.voraussetzungKuerzel().isEmpty()).count()
                + ", Schwelle=" + m.stream().filter(x -> x.voraussetzungMindestCp() != null).count()
                + ", mit Herkunft=" + m.stream().filter(x -> !x.herkunft().isEmpty()).count());

        var abgleich = ImportAbgleich.abgleichen(k, h);
        var arten = new java.util.EnumMap<ImportAbgleich.Art, Long>(ImportAbgleich.Art.class);
        abgleich.eintraege().forEach(x -> arten.merge(x.art(), 1L, Long::sum));
        System.out.println("PROBE Abgleich: Arten=" + arten + ", nur im Handbuch=" + abgleich.nurImHandbuch().size()
                + ", Warnungen=" + abgleich.warnungen().size());
    }

    /** Nur Zahlen: wie viele verschiedene Benotungstexte es gibt und wie viele Module je Kurzwert herauskommen. */
    @Test
    void benotungstexteZaehlen() throws IOException {
        Path pdf = Path.of("docs/intern/Modulhandbuch.pdf");
        Assumptions.assumeTrue(Boolean.getBoolean("stine.probe") && Files.exists(pdf));
        var h = HandbuchParser.lesen(HandbuchTextQuelle.seiten(pdf));
        java.util.Set<String> verschieden = new java.util.HashSet<>();
        java.util.Map<BenotungAnzeige.Art, Integer> jeKurzwert = new java.util.EnumMap<>(BenotungAnzeige.Art.class);
        java.util.Map<BenotungAnzeige.Art, java.util.Set<String>> formulierungenJeArt = new java.util.EnumMap<>(BenotungAnzeige.Art.class);
        int ohneText = 0;
        for (var m : h.module()) {
            var a = BenotungAnzeige.von(m.benotung());
            if (a == null) {
                ohneText++;
                continue;
            }
            verschieden.add(m.benotung().strip());
            jeKurzwert.merge(a.art(), 1, Integer::sum);
            formulierungenJeArt.computeIfAbsent(a.art(), k -> new java.util.HashSet<>()).add(m.benotung().strip());
        }
        System.out.println("PROBE Benotung: verschiedene Formulierungen=" + verschieden.size() + ", Module ohne Text=" + ohneText
                + ", Module je Kurzwert=" + jeKurzwert + ", Formulierungen je Kurzwert="
                + formulierungenJeArt.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().size()).toList());
    }
}
