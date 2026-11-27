package de.studienplaner.service;

/**
 * Runde 14 (B5): Wie bereit bin ich für eine eingeplante Klausur? (rein) Erledigte Lernzeit des Moduls gegen die Ziel-Lernzeit
 * ({@link Lernstufenbewertung#zielMinuten}: Stufe des Lernplans, sonst die Standard-Ziel-Stufe des Profils; ein Eigener Lernaufwand ersetzt sie).
 * Stufen mit Zeichen (nie nur Farbe): unter 40 % ⚠, 40 bis 79 % ●, ab 80 % ✓. Gezählt wird wie im Lernfortschritt ({@link MaterialZaehlung}).
 *
 * @param erledigtMin abgehakte Lernzeit des Moduls im Semester, in Minuten
 * @param zielMin     Ziel-Lernzeit in Minuten (größer 0)
 */
public record KlausurBereitschaft(int erledigtMin, long zielMin) {

    public static final int MITTEL_AB = 40;
    public static final int BEREIT_AB = 80;

    /** Die Stufe mit Zeichen und CSS-Klasse (Farben nur als Tokens in studienplaner.css). */
    public enum Stufe {
        WENIG("⚠", "bereitschaft-wenig"), MITTEL("●", "bereitschaft-mittel"), BEREIT("✓", "bereitschaft-bereit");

        private final String zeichen;
        private final String klasse;

        Stufe(String zeichen, String klasse) {
            this.zeichen = zeichen;
            this.klasse = klasse;
        }

        public String zeichen() {
            return zeichen;
        }

        public String klasse() {
            return klasse;
        }
    }

    /** Erledigt ÷ Ziel in ganzen Prozent, höchstens 100 (mehr als das Ziel macht nicht bereiter als bereit). */
    public int prozent() {
        return zielMin <= 0 ? 0 : (int) Math.min(100, Math.round(Math.max(0, erledigtMin) * 100.0 / zielMin));
    }

    public Stufe stufe() {
        int p = prozent();
        return p >= BEREIT_AB ? Stufe.BEREIT : p >= MITTEL_AB ? Stufe.MITTEL : Stufe.WENIG;
    }
}
