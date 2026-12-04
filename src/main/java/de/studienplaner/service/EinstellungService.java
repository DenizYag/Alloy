package de.studienplaner.service;

import de.studienplaner.model.Einstellung;
import de.studienplaner.repository.EinstellungRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Einstellungen pro Profil. Die EINZIGE Stelle, die Optionen liest oder schreibt; die Standardwerte stehen in
 * {@link Option}. Die Oberfläche ruft nur diesen Service auf.
 */
@Service
@Transactional
public class EinstellungService {

    /** Eine Option mit dem Wert, der für das Profil gilt. */
    public record OptionsZeile(Option option, int wert, boolean istStandard) { }

    private final EinstellungRepository repository;

    public EinstellungService(EinstellungRepository repository) {
        this.repository = repository;
    }

    /** Platzhalter-Id der Optionen, die für die ganze App gelten (wie {@code EntwurfService.OHNE_PROFIL}); kein Profil hat sie. */
    public static final Long GLOBAL_ID = 0L;

    /** Der Wert einer App-weiten Option (Standard, wenn nichts oder Unbrauchbares gespeichert ist). */
    @Transactional(readOnly = true)
    public int global(Option option) {
        return wert(GLOBAL_ID, option);
    }

    /** Der Wert, der für das Profil gilt (Standard, wenn nichts oder Unbrauchbares gespeichert ist); App-weite Optionen ignorieren das Profil. */
    @Transactional(readOnly = true)
    public int wert(Long studiengangId, Option option) {
        if (option.istGlobal()) {
            studiengangId = GLOBAL_ID;
        }
        if (studiengangId == null) {
            return option.getStandard();
        }
        return repository.findByStudiengangIdAndSchluessel(studiengangId, option.getSchluessel())
                .map(Einstellung::getWert)
                .map(option::lesen)
                .orElse(option.getStandard());
    }

    /** Wie das Profil seine Punkte nennt (LP, wenn nichts gespeichert ist). */
    @Transactional(readOnly = true)
    public Leistungseinheit.Bezeichnung einheit(Long studiengangId) {
        return Leistungseinheit.Bezeichnung.von(wert(studiengangId, Option.EINHEIT_BEZEICHNUNG));
    }

    /** Alle Lernplaner-Optionen des Profils (Standard, wo nichts gespeichert ist). */
    @Transactional(readOnly = true)
    public LernOptionen lernOptionen(Long studiengangId) {
        return new LernOptionen(wert(studiengangId, Option.LERN_INTENSIV_WOCHEN), wert(studiengangId, Option.LERN_TAGESLIMIT),
                wert(studiengangId, Option.LERN_MAX_MODULE), wert(studiengangId, Option.LERN_FENSTER_BEGINN),
                wert(studiengangId, Option.LERN_FENSTER_ENDE), wert(studiengangId, Option.LERN_FREIE_TAGE),
                Lernstufe.values()[wert(studiengangId, Option.LERN_ZIEL_STUFE)], wert(studiengangId, Option.EINHEITSDAUER),
                wert(studiengangId, Option.LERN_EINHEITEN_MODUL_TAG));
    }

    /** Wie die Lernplaner-Regeln einen neuen Wert bewerten (die Oberfläche fragt bei UNGEWOEHNLICH vor dem Speichern nach). */
    @Transactional(readOnly = true)
    public LernOptionenRegeln.Pruefung pruefen(Long studiengangId, Option option, int wert) {
        return LernOptionenRegeln.pruefe(option, wert, lernOptionen(studiengangId));
    }

    /** Zeigt die Leiste Tipps? (Standard ja; ohne Profil nein) */
    @Transactional(readOnly = true)
    public boolean tippsAn(Long studiengangId) {
        return studiengangId != null && wert(studiengangId, Option.TIPPS_ANZEIGEN) == 1;
    }

    /**
     * Speichert einen Wert.
     *
     * @throws IllegalArgumentException wenn das Profil fehlt oder der Wert für die Option nicht erlaubt ist
     */
    public void setzen(Long studiengangId, Option option, int wert) {
        if (option.istGlobal()) {
            studiengangId = GLOBAL_ID;
        }
        if (studiengangId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst ein Profil auswählen.", "Please choose a profile first."));
        }
        LernOptionenRegeln.Pruefung regel = pruefen(studiengangId, option, wert);
        if (regel.art() == LernOptionenRegeln.Pruefung.Art.UNMOEGLICH) {
            throw new IllegalArgumentException(regel.text());
        }
        if (!option.istErlaubt(wert)) {
            throw new IllegalArgumentException(Sprache.t("Dieser Wert ist für die Option nicht erlaubt.", "This value is not allowed for the setting."));
        }
        Optional<Einstellung> vorhanden = repository.findByStudiengangIdAndSchluessel(studiengangId, option.getSchluessel());
        if (vorhanden.isPresent()) {
            vorhanden.get().setWert(String.valueOf(wert));
        } else {
            repository.save(new Einstellung(studiengangId, option.getSchluessel(), String.valueOf(wert)));
        }
    }

    /** Alle Optionen in der Reihenfolge der Liste, mit dem geltenden Wert. */
    @Transactional(readOnly = true)
    public List<OptionsZeile> alle(Long studiengangId) {
        return List.of(Option.values()).stream()
                .map(option -> {
                    int wert = wert(studiengangId, option);
                    return new OptionsZeile(option, wert, wert == option.getStandard());
                })
                .toList();
    }

    /** Setzt alle Optionen des Profils auf den Standard (löscht seine gespeicherten Zeilen); die Bereiche bleiben, wie sie sind. */
    public void zuruecksetzen(Long studiengangId) {
        if (studiengangId != null) {
            repository.findByStudiengangId(studiengangId).stream()
                    .filter(zeile -> !zeile.getSchluessel().startsWith(AppBereiche.SCHLUESSEL_PRAEFIX))
                    .filter(zeile -> !zeile.getSchluessel().startsWith(DATEN_PRAEFIX))
                    .forEach(repository::delete);
        }
    }

    // ---------- Gespeicherte Werte, die keine Option sind (aktiver Semesterplan, Timer, Körperdaten): Präfix DATEN_

    /** Präfix der Werte, die „Auf Standard zurücksetzen“ nie löscht (sie sind Daten des Nutzers, keine Optionen). */
    public static final String DATEN_PRAEFIX = "DATEN_";
    /** Höchstlänge eines Werts (Spalte einstellung.wert). */
    public static final int DATEN_MAX = 200;

    /** Ein gespeicherter Wert; leer, wenn es keinen gibt. {@code studiengangId} null = global. */
    @Transactional(readOnly = true)
    public Optional<String> datenLesen(Long studiengangId, String schluessel) {
        return repository.findByStudiengangIdAndSchluessel(studiengangId == null ? GLOBAL_ID : studiengangId, DATEN_PRAEFIX + schluessel)
                .map(Einstellung::getWert);
    }

    /** Alle gespeicherten Werte, deren Schlüssel mit {@code praefix} beginnt, in EINER Abfrage: Rest des Schlüssels → Wert. */
    @Transactional(readOnly = true)
    public java.util.Map<String, String> datenAlle(Long studiengangId, String praefix) {
        String p = DATEN_PRAEFIX + praefix;
        java.util.Map<String, String> werte = new java.util.HashMap<>();
        repository.findByStudiengangId(studiengangId == null ? GLOBAL_ID : studiengangId).stream()
                .filter(zeile -> zeile.getSchluessel().startsWith(p)).forEach(zeile -> werte.put(zeile.getSchluessel().substring(p.length()), zeile.getWert()));
        return werte;
    }

    /** Speichert einen Wert (null oder leer löscht ihn). @throws IllegalArgumentException wenn er zu lang ist */
    public void datenSetzen(Long studiengangId, String schluessel, String wert) {
        Long id = studiengangId == null ? GLOBAL_ID : studiengangId;
        String key = DATEN_PRAEFIX + schluessel;
        Optional<Einstellung> vorhanden = repository.findByStudiengangIdAndSchluessel(id, key);
        if (wert == null || wert.isEmpty()) {
            vorhanden.ifPresent(repository::delete);
            return;
        }
        if (wert.length() > DATEN_MAX) {
            throw new IllegalArgumentException(Sprache.t("Der Wert ist zu lang.", "The value is too long."));
        }
        if (vorhanden.isPresent()) {
            vorhanden.get().setWert(wert);
        } else {
            repository.save(new Einstellung(id, key, wert));
        }
    }

    // ---------- Bereiche (Register in AppBereiche; eine Zeile je Bereich mit 0 = aus, 1 = an; keine Zeile = an)

    /** Die Schlüssel der Bereiche, die im Profil ausgeschaltet sind (gespeicherter Wert; leer ohne Profil). */
    @Transactional(readOnly = true)
    public java.util.Set<String> bereicheAus(Long studiengangId) {
        java.util.Set<String> aus = new java.util.HashSet<>();
        if (studiengangId == null) {
            return aus;
        }
        for (AppBereich bereich : AppBereiche.alleSchalter()) {
            // Runde 10: alte Schlüssel (BEREICH_LERNEN, BEREICH_PRODUKTIVITAET) zählen für Planung, solange es keine eigene Zeile gibt
            if (AppBereiche.gespeichertAus(bereich.schluessel(), k -> repository.findByStudiengangIdAndSchluessel(studiengangId,
                    AppBereiche.SCHLUESSEL_PRAEFIX + k).map(de.studienplaner.model.Einstellung::getWert))) {
                aus.add(bereich.schluessel());
            }
        }
        return aus;
    }

    /**
     * Schaltet einen Bereich des Profils ein oder aus; Daten des Bereichs bleiben unberührt.
     *
     * @return die ausgeschalteten Bereiche danach
     * @throws IllegalArgumentException ohne Profil, bei unbekanntem oder festem Bereich und wenn der Schalter gesperrt ist (Text = Grund)
     */
    public java.util.Set<String> bereichSetzen(Long studiengangId, String schluessel, boolean an) {
        if (studiengangId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst ein Profil auswählen.", "Please choose a profile first."));
        }
        java.util.Set<String> neu = AppBereiche.umschalten(schluessel, an, bereicheAus(studiengangId));
        String key = AppBereiche.SCHLUESSEL_PRAEFIX + schluessel;
        String wert = an ? "1" : "0";
        Optional<Einstellung> vorhanden = repository.findByStudiengangIdAndSchluessel(studiengangId, key);
        if (vorhanden.isPresent()) {
            vorhanden.get().setWert(wert);
        } else {
            repository.save(new Einstellung(studiengangId, key, wert));
        }
        return neu;
    }
}
