package de.studienplaner.service;

import java.time.DayOfWeek;
import java.util.EnumSet;
import java.util.Set;

/**
 * Die Lernplaner-Optionen eines Profils als ein Wert (rein, aus {@link EinstellungService#lernOptionen}).
 *
 * @param freieTageMaske Bit 0 = Montag bis Bit 6 = Sonntag; gesetzte Tage sind lernfrei
 */
public record LernOptionen(int intensivWochen, int tageslimitStunden, int maxModuleProTag, int fensterBeginn, int fensterEnde,
                           int freieTageMaske, Lernstufe zielStufe, int einheitMinuten, int mindestabstand) {

    /** Ohne Mindestabstand (0): so rechnen die Verteilungstests, die den Abstand nicht prüfen. */
    public LernOptionen(int intensivWochen, int tageslimitStunden, int maxModuleProTag, int fensterBeginn, int fensterEnde,
                        int freieTageMaske, Lernstufe zielStufe, int einheitMinuten) {
        this(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe, einheitMinuten, 0);
    }

    public static LernOptionen standard() {
        return new LernOptionen(Option.LERN_INTENSIV_WOCHEN.getStandard(), Option.LERN_TAGESLIMIT.getStandard(),
                Option.LERN_MAX_MODULE.getStandard(), Option.LERN_FENSTER_BEGINN.getStandard(), Option.LERN_FENSTER_ENDE.getStandard(),
                Option.LERN_FREIE_TAGE.getStandard(), Lernstufe.values()[Option.LERN_ZIEL_STUFE.getStandard()],
                Option.EINHEITSDAUER.getStandard(), Option.LERN_MINDESTABSTAND.getStandard());
    }

    public int tageslimitMinuten() {
        return tageslimitStunden * 60;
    }

    public int fensterMinuten() {
        return Math.max(0, (fensterEnde - fensterBeginn) * 60);
    }

    public boolean istFrei(DayOfWeek tag) {
        return (freieTageMaske & (1 << (tag.getValue() - 1))) != 0;
    }

    public Set<DayOfWeek> freieTage() {
        Set<DayOfWeek> tage = EnumSet.noneOf(DayOfWeek.class);
        for (DayOfWeek tag : DayOfWeek.values()) {
            if (istFrei(tag)) {
                tage.add(tag);
            }
        }
        return tage;
    }

    public LernOptionen mitIntensivWochen(int wochen) {
        return new LernOptionen(wochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                einheitMinuten, mindestabstand);
    }

    public LernOptionen mitTageslimit(int stunden) {
        return new LernOptionen(intensivWochen, stunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                einheitMinuten, mindestabstand);
    }

    public LernOptionen mitEinheit(int minuten) {
        return new LernOptionen(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                minuten, mindestabstand);
    }

    public LernOptionen mitZielStufe(Lernstufe stufe) {
        return new LernOptionen(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, stufe,
                einheitMinuten, mindestabstand);
    }

    public LernOptionen mitMindestabstand(int minuten) {
        return new LernOptionen(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                einheitMinuten, minuten);
    }
}
