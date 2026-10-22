package de.studienplaner.model;

/**
 * Wie ein Modul in die Gesamtnote eingeht (Faktor). Gilt für einen Modulbereich und kann am Modul
 * überschrieben werden. Der Faktor steht NUR hier; gerechnet wird in {@code service/Notenrechnung}.
 */
public enum Wertung {
    NORMAL(1, "Zählt normal", "Das Modul geht mit seinen Leistungspunkten einfach in die Gesamtnote ein."),
    VIERFACH(4, "Zählt vierfach (z. B. Bachelorarbeit)",
            "Das Modul zählt vierfach: Seine Note wiegt viermal so viel wie bei einem normalen Modul."),
    OHNE(0, "Zählt nicht (z. B. Proseminar, Freier Wahlbereich)",
            "Das Modul zählt für die Credit Points, aber nicht für die Gesamtnote.");

    private final int faktor;
    private final String anzeigename;
    private final String erklaerung;

    Wertung(int faktor, String anzeigename, String erklaerung) {
        this.faktor = faktor;
        this.anzeigename = anzeigename;
        this.erklaerung = erklaerung;
    }

    public int getFaktor() { return faktor; }
    public String getAnzeigename() { return anzeigename; }
    public String getErklaerung() { return erklaerung; }
}
