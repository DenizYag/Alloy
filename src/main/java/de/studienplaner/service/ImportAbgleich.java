package de.studienplaner.service;

import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Gleicht das Leistungskonto mit dem Modulhandbuch ab (rein). Schlüssel ist das normalisierte Kürzel; nur wenn das nicht passt,
 * hilft ein gleicher Titel. Der Titel aus dem Handbuch gewinnt, Abweichungen sind Hinweise (Warnungen), nie Fehler. Module eines
 * freien Wahlbereichs stehen nicht im Handbuch: Das ist der Normalfall und keine Warnung.
 */
public final class ImportAbgleich {

    /** Wie ein Konto-Modul zum Handbuch steht. */
    public enum Art {
        TREFFER(Sprache.t("Im Handbuch gefunden", "Found in the handbook")),
        TREFFER_UEBER_TITEL(Sprache.t("Über den Titel im Handbuch gefunden", "Found in the handbook by title")),
        FREIER_WAHLBEREICH(Sprache.t("Freier Wahlbereich, nicht im Handbuch", "Free elective area, not in the handbook")),
        ANERKENNUNG(Sprache.t("Anerkennung", "Recognition")),
        OHNE_KUERZEL(Sprache.t("Ohne Kürzel im Leistungskonto", "No code in the transcript")),
        NICHT_IM_HANDBUCH(Sprache.t("Nicht im Handbuch", "Not in the handbook"));

        private final String text;

        Art(String text) {
            this.text = text;
        }

        public String getText() {
            return text;
        }
    }

    /** Ein Moduleintrag des Kontos mit seinem Bereich und dem Handbuch-Treffer (null ohne Treffer). */
    public record Eintrag(Bereich bereich, Modul modul, HandbuchModul handbuch, Art art) {
        public boolean hatTreffer() {
            return handbuch != null;
        }
    }

    /** nurImHandbuch: Handbuch-Module, die im Konto fehlen (bei Wahlpflicht der Normalfall). */
    public record Ergebnis(List<Eintrag> eintraege, List<HandbuchModul> nurImHandbuch, List<ImportWarnung> warnungen) {
        public Ergebnis {
            eintraege = List.copyOf(eintraege);
            nurImHandbuch = List.copyOf(nurImHandbuch);
            warnungen = List.copyOf(warnungen);
        }
    }

    private ImportAbgleich() {
    }

    /**
     * Der Vergleichsschlüssel eines Kürzels: Großbuchstaben, ohne Leerzeichen und Bindestriche, ohne Endung "(...)" und ohne
     * Endung "/Zahl" ("WX-AB 1(J)" und "WX-AB1" sind gleich; "XY-Inf/DM" bleibt, weil nach "/" keine reine Zahl folgt).
     */
    public static String schluessel(String kuerzel) {
        String k = Kuerzel.normalisiert(kuerzel);
        if (k == null) {
            return null;
        }
        k = k.replaceAll("\\(.*\\)$", "").replaceAll("/\\d+$", "").replace("-", "");
        return k.isEmpty() ? null : k;
    }

    /** Vergleichswert eines Titels: nur Buchstaben und Ziffern, klein. */
    private static String titelSchluessel(String titel) {
        return titel == null ? "" : titel.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /**
     * Gleicht ab. Das Handbuch ist die Grundlage; das Leistungskonto liefert den Stand und darf null sein (dann gibt es keine
     * Einträge). {@code handbuch} darf ebenfalls null sein (nur Konto): dann gibt es keine Treffer und keine Warnungen dazu.
     */
    public static Ergebnis abgleichen(LeistungskontoErgebnis konto, HandbuchErgebnis handbuch) {
        if (konto == null) {
            konto = new LeistungskontoErgebnis(handbuch == null ? null : handbuch.studiengang(), List.of(), null, null, null, List.of());
        }
        List<ImportWarnung> warnungen = new ArrayList<>();
        List<Eintrag> eintraege = new ArrayList<>();
        List<HandbuchModul> module = handbuch == null ? List.of() : handbuch.module();
        Map<String, HandbuchModul> nachKuerzel = new HashMap<>();
        for (HandbuchModul m : module) {
            nachKuerzel.putIfAbsent(schluessel(m.kuerzel()), m);
        }
        Set<HandbuchModul> benutzt = new HashSet<>();
        Set<String> gesehen = new HashSet<>();

        if (handbuch != null && konto.studiengang() != null && handbuch.studiengang() != null) {
            String a = konto.studiengang().toLowerCase(Locale.ROOT);
            String b = handbuch.studiengang().toLowerCase(Locale.ROOT);
            if (!a.contains(b) && !b.contains(a)) {
                warnungen.add(new ImportWarnung(0, ImportText.andererStudiengang(konto.studiengang(), handbuch.studiengang())));
            }
        }

        for (Bereich bereich : konto.bereiche()) {
            for (Modul modul : bereich.module()) {
                String key = schluessel(modul.kuerzel());
                if (key != null && !gesehen.add(key)) {
                    warnungen.add(new ImportWarnung(modul.zeile(), ImportText.doppeltImKonto(modul.kuerzel())));
                }
                HandbuchModul treffer = key == null ? null : nachKuerzel.get(key);
                Art art = Art.TREFFER;
                if (treffer == null && handbuch != null && !BereichsSchluesselwort.istFreierWahlbereich(bereich.name())) {
                    treffer = ueberTitel(modul, module, benutzt);
                    art = Art.TREFFER_UEBER_TITEL;
                }
                if (treffer != null) {
                    benutzt.add(treffer);
                    if (art == Art.TREFFER_UEBER_TITEL) {
                        warnungen.add(ImportWarnung.info(modul.zeile(), ImportText.kuerzelWeichtAb(modul.kuerzel(), treffer.kuerzel())));
                    }
                    abweichungen(modul, treffer, warnungen);
                } else {
                    art = ohneTreffer(bereich, modul, key, handbuch != null, warnungen);
                }
                eintraege.add(new Eintrag(bereich, modul, treffer, art));
            }
        }

        List<HandbuchModul> nur = new ArrayList<>();
        for (HandbuchModul m : module) {
            if (!benutzt.contains(m)) {
                nur.add(m);
            }
        }
        return new Ergebnis(eintraege, nur, warnungen);
    }

    private static HandbuchModul ueberTitel(Modul modul, List<HandbuchModul> module, Set<HandbuchModul> benutzt) {
        String titel = titelSchluessel(modul.titel());
        if (titel.isEmpty()) {
            return null;
        }
        HandbuchModul gefunden = null;
        for (HandbuchModul m : module) {
            if (!benutzt.contains(m) && titelSchluessel(m.titel()).equals(titel)) {
                if (gefunden != null) {
                    return null; // nicht eindeutig: nicht raten
                }
                gefunden = m;
            }
        }
        return gefunden;
    }

    private static Art ohneTreffer(Bereich bereich, Modul modul, String key, boolean handbuchDa, List<ImportWarnung> warnungen) {
        if (BereichsSchluesselwort.istFreierWahlbereich(bereich.name())) {
            return Art.FREIER_WAHLBEREICH;
        }
        if ("anerkannt".equalsIgnoreCase(modul.status()) || BereichsSchluesselwort.enthaelt(modul.titel(), "anerkennung")) {
            return Art.ANERKENNUNG;
        }
        Art art = key == null ? Art.OHNE_KUERZEL : Art.NICHT_IM_HANDBUCH;
        if (handbuchDa) {
            warnungen.add(ImportWarnung.info(modul.zeile(), key == null ? ImportText.ohneKuerzel(modul.titel())
                    : ImportText.nichtImHandbuch(modul.kuerzel(), modul.titel())));
        }
        return art;
    }

    private static void abweichungen(Modul modul, HandbuchModul treffer, List<ImportWarnung> warnungen) {
        if (modul.titel() != null && treffer.titel() != null
                && !titelSchluessel(modul.titel()).equals(titelSchluessel(treffer.titel()))) {
            warnungen.add(ImportWarnung.info(modul.zeile(), ImportText.titelWeichtAb(treffer.kuerzel(), modul.titel(), treffer.titel())));
        }
        if (modul.cp() != null && treffer.cp() != null && modul.cp().compareTo(treffer.cp()) != 0) {
            warnungen.add(new ImportWarnung(modul.zeile(), ImportText.punkteWeichenAb(treffer.kuerzel(),
                    modul.cp().stripTrailingZeros().toPlainString().replace('.', ','),
                    treffer.cp().stripTrailingZeros().toPlainString().replace('.', ','))));
        }
    }
}
