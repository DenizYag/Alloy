package de.studienplaner.model;

/**
 * Wie ein Modul in die Gesamtnote eingeht (Faktor). Gilt für einen Modulbereich und kann am Modul
 * überschrieben werden. Der Faktor steht NUR hier; gerechnet wird in {@code service/Notenrechnung}.
 */
public enum Wertung {
    NORMAL(1, "Zählt normal", "Zählt normal","Die Note geht mit den {LP} des Moduls in die Gesamtnote ein. Das ist der Normalfall."),
    VIERFACH(4, "Zählt vierfach (z. B. Bachelorarbeit)", "Zählt vierfach",
            "Die Note geht mit dem Vierfachen der {LP} in die Gesamtnote ein, wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei der Abschlussarbeit)."),
    OHNE(0, "Zählt nicht (z. B. Proseminar, Freier Wahlbereich)", "Zählt nicht",
            "Die Note geht nicht in die Gesamtnote ein, wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei einem Proseminar).");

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
