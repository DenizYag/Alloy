package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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

    /** Ohne Datenbank, deshalb als Unit-Test prüfbar. */
    public PrognoseDaten berechne(Studiengang studiengang) {
        List<Notenrechnung.Eintrag> bestanden = new ArrayList<>();
        List<PrognoseDaten.OffenesModul> offen = new ArrayList<>();
        int lpNormal = 0;
        int lpVierfach = 0;
        int lpOhne = 0;
        int ohneWertung = 0;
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
                ohneWertung++;
            }
            if (modul.getStatus() == ModulStatus.BESTANDEN) {
                bestanden.add(Notenrechnung.Eintrag.von(modul.getNote(), cp, wertung.getFaktor()));
            } else if (wertung.getFaktor() > 0) {
                offen.add(new PrognoseDaten.OffenesModul(modul.getId(), modul.getName(), cp, wertung.getFaktor(),
                        modul.getRegelsemester(), modul.isWertungGesetzt()));
            }
        }
        offen.sort(Comparator.comparing((PrognoseDaten.OffenesModul m) -> m.regelsemester() == null ? 99 : m.regelsemester())
                .thenComparing(PrognoseDaten.OffenesModul::name));

        List<String> hinweise = new ArrayList<>();
        if (ohneWertung > 0) {
            hinweise.add(PrognoseText.ohneWertung(ohneWertung));
        }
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
        return new PrognoseDaten(bestanden, offen, lpNormal, lpVierfach, lpOhne, hinweise);
    }
}
