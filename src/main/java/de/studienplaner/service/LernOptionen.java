package de.studienplaner.service;

import java.time.DayOfWeek;
import java.util.EnumSet;
import java.util.Set;

/**
 * Die Lernplaner-Optionen eines Profils als ein Wert (rein, aus {@link EinstellungService#lernOptionen}).
 *
 * @param freieTageMaske Bit 0 = Montag bis Bit 6 = Sonntag; gesetzte Tage sind lernfrei
 * @param einheitenProModulTag höchstens so viele Lerneinheiten eines Moduls an einem Tag
 */
public record LernOptionen(int intensivWochen, int tageslimitStunden, int maxModuleProTag, int fensterBeginn, int fensterEnde,
                           int freieTageMaske, Lernstufe zielStufe, int einheitMinuten, int einheitenProModulTag) {

    /** Mit dem Standard für die Einheiten pro Modul und Tag. */
    public LernOptionen(int intensivWochen, int tageslimitStunden, int maxModuleProTag, int fensterBeginn, int fensterEnde,
                        int freieTageMaske, Lernstufe zielStufe, int einheitMinuten) {
        this(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe, einheitMinuten,
                Option.LERN_EINHEITEN_MODUL_TAG.getStandard());
    }

    public static LernOptionen standard() {
        return new LernOptionen(Option.LERN_INTENSIV_WOCHEN.getStandard(), Option.LERN_TAGESLIMIT.getStandard(),
                Option.LERN_MAX_MODULE.getStandard(), Option.LERN_FENSTER_BEGINN.getStandard(), Option.LERN_FENSTER_ENDE.getStandard(),
                Option.LERN_FREIE_TAGE.getStandard(), Lernstufe.values()[Option.LERN_ZIEL_STUFE.getStandard()],
                Option.EINHEITSDAUER.getStandard(), Option.LERN_EINHEITEN_MODUL_TAG.getStandard());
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
                einheitMinuten, einheitenProModulTag);
    }

    public LernOptionen mitTageslimit(int stunden) {
        return new LernOptionen(intensivWochen, stunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                einheitMinuten, einheitenProModulTag);
    }

    public LernOptionen mitEinheit(int minuten) {
        return new LernOptionen(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                minuten, einheitenProModulTag);
    }

    public LernOptionen mitZielStufe(Lernstufe stufe) {
        return new LernOptionen(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, stufe,
                einheitMinuten, einheitenProModulTag);
    }

    public LernOptionen mitMaxModule(int module) {
        return new LernOptionen(intensivWochen, tageslimitStunden, module, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                einheitMinuten, einheitenProModulTag);
    }

    public LernOptionen mitEinheitenProModulTag(int einheiten) {
        return new LernOptionen(intensivWochen, tageslimitStunden, maxModuleProTag, fensterBeginn, fensterEnde, freieTageMaske, zielStufe,
                einheitMinuten, einheiten);
    }
}
