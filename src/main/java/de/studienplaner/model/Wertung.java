package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/**
 * Wie ein Modul in die Gesamtnote eingeht (Faktor). Gilt für einen Modulbereich und kann am Modul
 * überschrieben werden. Der Faktor steht NUR hier; gerechnet wird in {@code service/Notenrechnung}.
 */
public enum Wertung {
    NORMAL(1, Sprache.t("Zählt normal", "Counts normally"), Sprache.t("Zählt normal", "Counts normally"),
            Sprache.t("Die Note geht mit den {LP} des Moduls in die Gesamtnote ein. Das ist der Normalfall.",
                    "The grade enters the overall grade weighted by the module's {LP}. This is the normal case.")),
    VIERFACH(4, Sprache.t("Zählt vierfach (z. B. Bachelorarbeit)", "Counts fourfold (e.g. bachelor's thesis)"),
            Sprache.t("Zählt vierfach", "Counts fourfold"),
            Sprache.t("Die Note geht mit dem Vierfachen der {LP} in die Gesamtnote ein, wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei der Abschlussarbeit).",
                    "The grade enters the overall grade weighted by four times the {LP} if your exam regulations say so (for example for the final thesis).")),
    OHNE(0, Sprache.t("Zählt nicht (z. B. Proseminar, Freier Wahlbereich)", "Does not count (e.g. proseminar, free electives)"),
            Sprache.t("Zählt nicht", "Does not count"),
            Sprache.t("Die Note geht nicht in die Gesamtnote ein, wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei einem Proseminar).",
                    "The grade does not enter the overall grade if your exam regulations say so (for example for a proseminar)."));

    private final int faktor;
    private final String anzeigename;
    private final String kurzname;
    private final String erklaerung;

    Wertung(int faktor, String anzeigename, String kurzname, String erklaerung) {
        this.kurzname = kurzname;
        this.faktor = faktor;
        this.anzeigename = anzeigename;
        this.erklaerung = erklaerung;
    }

    public int getFaktor() { return faktor; }
    public String getAnzeigename() { return anzeigename; }
    /** Kurz für Tabellen und das rechte Feld, z. B. "Zählt vierfach". */
    public String getKurzname() { return kurzname; }
    /** Die Erklärung als Vorlage; der Platzhalter {LP} wird mit der Leistungseinheit des Profils ersetzt (Leistungseinheit.text). */
    public String getErklaerung() { return erklaerung; }
}
