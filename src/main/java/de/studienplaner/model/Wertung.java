package de.studienplaner.model;

/**
 * Wie ein Modul in die Gesamtnote eingeht (Faktor). Gilt für einen Modulbereich und kann am Modul
 * überschrieben werden. Der Faktor steht NUR hier; gerechnet wird in {@code service/Notenrechnung}.
 */
public enum Wertung {
    NORMAL(1, "Zählt normal", "Zählt normal","Das Modul geht mit seinen Leistungspunkten einfach in die Gesamtnote ein."),
    VIERFACH(4, "Zählt vierfach (z. B. Bachelorarbeit)", "Zählt vierfach",
            "Das Modul zählt vierfach: Seine Note wiegt viermal so viel wie bei einem normalen Modul."),
    OHNE(0, "Zählt nicht (z. B. Proseminar, Freier Wahlbereich)", "Zählt nicht",
            "Das Modul zählt für die Credit Points, aber nicht für die Gesamtnote.");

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
    public String getErklaerung() { return erklaerung; }
}
