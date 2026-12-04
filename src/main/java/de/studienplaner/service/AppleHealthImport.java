package de.studienplaner.service;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Apple Health in einem Durchgang (rein, ohne JavaFX und Spring): export.xml („Alle Gesundheitsdaten exportieren“) wird Element für Element
 * gelesen, auch bei mehreren hundert MB. Daraus: Schritte je Tag, Gegessenes je Tag, Gewicht je Tag und Schlaf je Nacht. Was fehlt, bleibt eine
 * leere Liste (kein Fehler): Ein Export ohne Ernährung liefert trotzdem Schritte, Gewicht und Schlaf.
 * <p>
 * Doppelt zählen verhindern: iPhone und Watch messen dasselbe. Je Tag (Schritte, Essen) bzw. je Nacht (Schlaf) zählt nur die Quelle mit dem
 * größten Wert, wie in der Health-App. Gewicht: der letzte Wert des Tages. Die Datei wird nur gelesen, nie gespeichert.
 */
public final class AppleHealthImport {

    public record Gewicht(LocalDate datum, double kg) { }

    /** Eine Nacht: {@code datum} ist der Abend (wie auf der Seite Schlaf), Uhrzeiten in der Zeitzone des Rechners. */
    public record Nacht(LocalDate datum, java.time.LocalTime einschlafen, java.time.LocalTime aufwachen) { }

    public record Gesamt(List<Schritte.Tag> schritte, List<Ernaehrung.Eintrag> essen, List<Gewicht> gewichte, List<Nacht> naechte) {
        public boolean leer() {
            return schritte.isEmpty() && essen.isEmpty() && gewichte.isEmpty() && naechte.isEmpty();
        }
    }

    private static final String SCHRITTE = "HKQuantityTypeIdentifierStepCount";
    private static final String GEWICHT = "HKQuantityTypeIdentifierBodyMass";
    private static final String SCHLAF = "HKCategoryTypeIdentifierSleepAnalysis";
    private static final Map<String, Integer> ESSEN = Map.of("HKQuantityTypeIdentifierDietaryEnergyConsumed", 0,
            "HKQuantityTypeIdentifierDietaryProtein", 1, "HKQuantityTypeIdentifierDietaryCarbohydrates", 2, "HKQuantityTypeIdentifierDietaryFatTotal", 3);
    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z");
    /** Schlaf nach Mitternacht gehört zum Abend davor: 12 Stunden zurück, dann das Datum. */
    private static final int NACHT_VERSATZ_STUNDEN = 12;

    private AppleHealthImport() {
    }

    /** @throws IllegalArgumentException wenn die Datei kein lesbares XML ist */
    public static Gesamt lesen(InputStream xml, ZoneId zone) {
        Map<LocalDate, Map<String, Double>> schritte = new TreeMap<>();
        Map<LocalDate, Map<String, double[]>> essen = new TreeMap<>();
        Map<LocalDate, Object[]> gewicht = new TreeMap<>(); // [Zeitpunkt, kg]
        Map<LocalDate, Map<String, LocalDateTime[]>> schlaf = new TreeMap<>(); // je Quelle: erster Beginn, letztes Ende
        Map<LocalDate, Map<String, Long>> schlafMinuten = new HashMap<>();
        try {
            XMLInputFactory f = XMLInputFactory.newFactory();
            f.setProperty(XMLInputFactory.SUPPORT_DTD, false); // die Datei hat eine DTD; nie nachladen
            f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader r = f.createXMLStreamReader(xml);
            while (r.hasNext()) {
                if (r.next() != XMLStreamConstants.START_ELEMENT || !"Record".equals(r.getLocalName())) {
                    continue;
                }
                String typ = r.getAttributeValue(null, "type");
                String start = r.getAttributeValue(null, "startDate");
                String wert = r.getAttributeValue(null, "value");
                String quelle = r.getAttributeValue(null, "sourceName");
                String q = quelle == null ? "" : quelle;
                if (typ == null || start == null || wert == null || start.length() < 10) {
                    continue;
                }
                try {
                    if (SCHRITTE.equals(typ)) {
                        schritte.computeIfAbsent(LocalDate.parse(start.substring(0, 10)), t -> new HashMap<>()).merge(q, Double.parseDouble(wert), Double::sum);
                    } else if (ESSEN.containsKey(typ)) {
                        double v = Double.parseDouble(wert);
                        if (ESSEN.get(typ) == 0 && "kJ".equalsIgnoreCase(r.getAttributeValue(null, "unit"))) {
                            v = v / 4.184;
                        }
                        essen.computeIfAbsent(LocalDate.parse(start.substring(0, 10)), t -> new HashMap<>()).computeIfAbsent(q, x -> new double[4])[ESSEN.get(typ)] += v;
                    } else if (GEWICHT.equals(typ)) {
                        double kg = Double.parseDouble(wert);
                        String einheit = r.getAttributeValue(null, "unit");
                        if (einheit != null && einheit.toLowerCase(java.util.Locale.ROOT).startsWith("lb")) {
                            kg = kg * 0.45359237;
                        }
                        LocalDateTime zeit = zeit(start, zone);
                        Object[] alt = gewicht.get(zeit.toLocalDate());
                        if (alt == null || !zeit.isBefore((LocalDateTime) alt[0])) {
                            gewicht.put(zeit.toLocalDate(), new Object[] {zeit, kg});
                        }
                    } else if (SCHLAF.equals(typ) && wert.contains("Asleep")) {
                        String ende = r.getAttributeValue(null, "endDate");
                        LocalDateTime von = zeit(start, zone);
                        LocalDateTime bis = zeit(ende, zone);
                        if (!bis.isAfter(von)) {
                            continue;
                        }
                        LocalDate abend = von.minusHours(NACHT_VERSATZ_STUNDEN).toLocalDate();
                        LocalDateTime[] spanne = schlaf.computeIfAbsent(abend, t -> new HashMap<>()).computeIfAbsent(q, x -> new LocalDateTime[] {von, bis});
                        spanne[0] = von.isBefore(spanne[0]) ? von : spanne[0];
                        spanne[1] = bis.isAfter(spanne[1]) ? bis : spanne[1];
                        schlafMinuten.computeIfAbsent(abend, t -> new HashMap<>()).merge(q, java.time.Duration.between(von, bis).toMinutes(), Long::sum);
                    }
                } catch (RuntimeException unlesbar) {
                    // ein kaputter Eintrag hält den Rest nicht auf
                }
            }
            r.close();
        } catch (XMLStreamException kaputt) {
            throw new IllegalArgumentException(Sprache.t("Die Datei ist kein Apple-Health-Export (export.xml).", "The file is not an Apple Health export (export.xml)."));
        }
        List<Schritte.Tag> tage = new ArrayList<>();
        schritte.forEach((tag, quellen) -> tage.add(new Schritte.Tag(tag, (int) Math.round(quellen.values().stream().mapToDouble(Double::doubleValue).max().orElse(0)))));
        List<Ernaehrung.Eintrag> gegessen = new ArrayList<>();
        essen.forEach((tag, quellen) -> quellen.values().stream().max((a, b) -> Double.compare(a[0], b[0])).ifPresent(s -> {
            if (s[0] > 0) {
                gegessen.add(new Ernaehrung.Eintrag(null, tag, ErnaehrungImport.APPLE_NAME, (int) Math.round(s[0]), runden(s[1]), runden(s[2]), runden(s[3])));
            }
        }));
        List<Gewicht> gewichte = new ArrayList<>();
        gewicht.forEach((tag, w) -> gewichte.add(new Gewicht(tag, LebenRechnung.runden((double) w[1], 1))));
        List<Nacht> naechte = new ArrayList<>();
        schlaf.forEach((abend, quellen) -> schlafMinuten.get(abend).entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(beste -> {
            LocalDateTime[] s = quellen.get(beste.getKey());
            if (beste.getValue() >= 60 && beste.getValue() <= 16 * 60) { // ein Nickerchen ist keine Nacht
                naechte.add(new Nacht(abend, s[0].toLocalTime().withSecond(0).withNano(0), s[1].toLocalTime().withSecond(0).withNano(0)));
            }
        }));
        return new Gesamt(tage, gegessen, gewichte, naechte);
    }

    private static LocalDateTime zeit(String text, ZoneId zone) {
        return OffsetDateTime.parse(text, ZEIT).atZoneSameInstant(zone).toLocalDateTime();
    }

    private static Double runden(double v) {
        return v <= 0 ? null : LebenRechnung.runden(v, 1);
    }
}
