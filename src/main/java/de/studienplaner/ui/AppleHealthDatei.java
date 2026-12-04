package de.studienplaner.ui;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Öffnet den Apple-Health-Export: export.zip (darin apple_health_export/export.xml, auch „Export.xml“ oder in einem anderen Ordner) oder
 * export.xml selbst, und gibt den Strom an einen Leser. Die Datei wird nur gelesen, nie gespeichert.
 * <p>
 * Die .zip wird über ihr Inhaltsverzeichnis geöffnet ({@link ZipFile}), nicht als Strom: Der Strom scheitert an großen Archiven (ZIP64), an
 * Einträgen mit nachgestellter Größe und an Dateinamen, die nicht UTF-8 sind (Apple legt z. B. Namen mit Umlauten für EKG- und Routen-Dateien
 * an). Die Namen werden als ISO-8859-1 gelesen: Das scheitert nie, und „export.xml“ ist in jeder Codierung gleich.
 */
final class AppleHealthDatei {

    private AppleHealthDatei() {
    }

    static <T> T lesen(File datei, Function<InputStream, T> leser) throws IOException {
        if (!datei.getName().toLowerCase(Locale.ROOT).endsWith(".zip")) {
            try (InputStream in = new BufferedInputStream(Files.newInputStream(datei.toPath()), 1 << 16)) {
                return leser.apply(in);
            }
        }
        try (ZipFile zip = new ZipFile(datei, StandardCharsets.ISO_8859_1)) {
            ZipEntry export = exportXml(zip).orElseThrow(() -> new IllegalArgumentException(de.studienplaner.service.Sprache.t("In der ZIP-Datei fehlt export.xml.", "The ZIP file does not contain export.xml.")));
            try (InputStream in = new BufferedInputStream(zip.getInputStream(export), 1 << 16)) {
                return leser.apply(in);
            }
        }
    }

    /** export.xml (nicht export_cda.xml); stehen mehrere da, der kürzeste Pfad (der Hauptordner). */
    static Optional<ZipEntry> exportXml(ZipFile zip) {
        return zip.stream().map(e -> (ZipEntry) e).filter(e -> !e.isDirectory()).filter(e -> {
            String name = e.getName().replace('\\', '/').toLowerCase(Locale.ROOT);
            return name.equals("export.xml") || name.endsWith("/export.xml");
        }).min(Comparator.comparingInt(e -> e.getName().length()));
    }
}
