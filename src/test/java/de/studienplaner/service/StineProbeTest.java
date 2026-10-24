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

        var kuerzelHandbuch = m.stream().map(x -> vergleich(x.kuerzel())).collect(java.util.stream.Collectors.toSet());
        System.out.println("PROBE Treffer: Konto-Module mit Kuerzel im Handbuch="
                + alle.stream().filter(x -> kuerzelHandbuch.contains(vergleich(x.kuerzel()))).count() + " von " + alle.size());
    }

    // Einfache Normalisierung nur für diese Probe (die echte folgt in B3): groß, ohne Leerzeichen, ohne "(..)" und "/Zahl".
    private static String vergleich(String kuerzel) {
        return kuerzel.toUpperCase().replaceAll("\\s+", "").replaceAll("\\(.*\\)$", "").replaceAll("/\\d+$", "");
    }
}
