package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/** Wie eine Job-Profil bezahlt wird: direkt pro Einheit (LOHN) oder mit festem Monatsgehalt (GEHALT). */
public enum Verguetung {
    GEHALT(Sprache.t("Gehalt (monatlich)", "Salary (monthly)")),
    LOHN(Sprache.t("Lohn (direkt)", "Wage (direct)"));

    private final String anzeigename;

    Verguetung(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
