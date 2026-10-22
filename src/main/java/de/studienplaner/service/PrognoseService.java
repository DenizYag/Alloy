package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Holt die Daten für die Seite Prognose. Gerechnet wird in {@link Notenrechnung}. */
@Service
public class PrognoseService {

    private final StudiengangRepository studiengangRepository;

    public PrognoseService(StudiengangRepository studiengangRepository) {
        this.studiengangRepository = studiengangRepository;
    }

    @Transactional(readOnly = true)
    public PrognoseDaten datenVon(Long studiengangId) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException("Das Profil wurde nicht gefunden."));
        return berechne(studiengang);
    }

    /** Ein Modul im Reiter "Wertungen": die eigene Wertung (null = wie der Bereich) und die, die gilt. */
    public record WertungsModul(Long id, String name, int cp, Wertung eigene, Wertung wirksam) {
    }

    /** Ein Modulbereich mit seinen Modulen; {@code bereichId} null = "Ohne Bereich" (dort gibt es keine Bereichs-Wertung). */
    public record WertungsGruppe(Long bereichId, String name, Wertung wertung, List<WertungsModul> module) {
        /** Was ein Modul mit "Wie der Bereich" bekommt: die Wertung des Bereichs, sonst normal. */
        public Wertung wirksamVomBereich() {
            return wertung == null ? Wertung.NORMAL : wertung;
        }
    }

    @Transactional(readOnly = true)
    public List<WertungsGruppe> wertungenVon(Long studiengangId) {
        return wertungen(studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException("Das Profil wurde nicht gefunden.")));
    }

    /** Ohne Datenbank: die Bereiche (nach Name) mit ihren Modulen, zuletzt "Ohne Bereich" (nur wenn es solche Module gibt). */
    public List<WertungsGruppe> wertungen(Studiengang studiengang) {
        List<WertungsGruppe> gruppen = new ArrayList<>();
        for (de.studienplaner.model.Modulbereich bereich : studiengang.getModulbereiche()) {
            gruppen.add(new WertungsGruppe(bereich.getId(), bereich.getName(), bereich.getWertung(),
                    wertungsModule(studiengang, bereich)));
        }
        List<WertungsModul> ohne = wertungsModule(studiengang, null);
        if (!ohne.isEmpty()) {
            gruppen.add(new WertungsGruppe(null, PrognoseText.OHNE_BEREICH, null, ohne));
        }
        return gruppen;
    }

    private static List<WertungsModul> wertungsModule(Studiengang studiengang, de.studienplaner.model.Modulbereich bereich) {
        return studiengang.getModule().stream()
                .filter(m -> m.getModulbereich() == bereich)
                .sorted(Comparator.comparing(Modul::getName, String.CASE_INSENSITIVE_ORDER))
                .map(m -> new WertungsModul(m.getId(), m.getName(), m.getCreditPoints(), m.getWertung(), m.getWirksameWertung()))
                .toList();
    }

    /** Die Gesamtnote der bestandenen, benoteten Module; leer ohne Note. */
    public Optional<BigDecimal> aktuelleGesamtnote(PrognoseDaten daten) {
        return Notenrechnung.gesamtnote(daten.bestanden());
    }

    /** Zielrechner: welcher Schnitt in den offenen Modulen für die Zielstufe nötig ist. */
    public Notenrechnung.Ziel ziel(PrognoseDaten daten, BigDecimal zielStufe) {
        return Notenrechnung.ziel(daten.bestanden(), daten.offeneEintraege(), zielStufe);
    }

    /** Ergebnis des Was-wäre-wenn: die Gesamtnote heute und mit den Annahmen. */
    public record WasWaereWenn(Optional<BigDecimal> aktuell, Optional<BigDecimal> neu, int annahmen) {
    }

    /**
     * Was-wäre-wenn, nur im Speicher: Die Annahme-Note gilt für ein OFFENES Modul (Schlüssel = Modul-Id). Eine echte Note wird nie
     * ersetzt (bestandene Module stehen nicht in "offen"); Annahmen für unbekannte Module und leere Werte zählen nicht.
     *
     * @throws IllegalArgumentException wenn eine Annahme nicht zwischen 1,0 und 4,0 liegt
     */
    public WasWaereWenn wasWaereWenn(PrognoseDaten daten, Map<Long, BigDecimal> annahmen) {
        List<Notenrechnung.Eintrag> alle = new ArrayList<>(daten.bestanden());
        int gezaehlt = 0;
        for (PrognoseDaten.OffenesModul modul : daten.offen()) {
            BigDecimal note = annahmen.get(modul.id());
            if (note == null) {
                continue;
            }
            if (note.compareTo(new BigDecimal("1.0")) < 0 || note.compareTo(new BigDecimal("4.0")) > 0) {
                throw new IllegalArgumentException("Eine Note liegt zwischen 1,0 und 4,0.");
            }
            alle.add(new Notenrechnung.Eintrag(note, modul.cp(), modul.faktor()));
            gezaehlt++;
        }
        return new WasWaereWenn(aktuelleGesamtnote(daten), Notenrechnung.gesamtnote(alle), gezaehlt);
    }

    /** Ohne Datenbank, deshalb als Unit-Test prüfbar. */
    public PrognoseDaten berechne(Studiengang studiengang) {
        List<Notenrechnung.Eintrag> bestanden = new ArrayList<>();
        List<PrognoseDaten.OffenesModul> offen = new ArrayList<>();
        int lpNormal = 0;
        int lpVierfach = 0;
        int lpOhne = 0;
        List<String> ohneWertungNamen = new ArrayList<>();
        int angelegteCp = 0;

        for (Modul modul : studiengang.getModule()) {
            Wertung wertung = modul.getWirksameWertung();
            int cp = modul.getCreditPoints();
            angelegteCp += cp;
            switch (wertung) {
                case NORMAL -> lpNormal += cp;
                case VIERFACH -> lpVierfach += cp;
                case OHNE -> lpOhne += cp;
            }
            if (!modul.isWertungGesetzt()) {
                ohneWertungNamen.add(modul.getName());
            }
            if (modul.getStatus() == ModulStatus.BESTANDEN) {
                bestanden.add(Notenrechnung.Eintrag.von(modul.getNote(), cp, wertung.getFaktor()));
            } else if (wertung.getFaktor() > 0) {
                offen.add(new PrognoseDaten.OffenesModul(modul.getId(), modul.getName(), cp, wertung.getFaktor(),
                        modul.getRegelsemester(), modul.isWertungGesetzt(), wertung));
            }
        }
        offen.sort(Comparator.comparing((PrognoseDaten.OffenesModul m) -> m.regelsemester() == null ? 99 : m.regelsemester())
                .thenComparing(PrognoseDaten.OffenesModul::name));

        List<String> hinweise = new ArrayList<>();
        int fehlend = studiengang.getGesamtCp() - studiengang.getErreichteCp() - angelegteCp;
        if (fehlend > 0) {
            hinweise.add(PrognoseText.fehlendeCp(fehlend));
        }
        if (studiengang.getErreichteCp() > 0) {
            hinweise.add(PrognoseText.startwert(studiengang.getErreichteCp()));
        }
        if (studiengang.getAbschluss() == Abschluss.MASTER) {
            hinweise.add(PrognoseText.MASTER_HINWEIS);
        }
        return new PrognoseDaten(bestanden, offen, lpNormal, lpVierfach, lpOhne, hinweise, ohneWertungNamen);
    }
}
