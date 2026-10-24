package de.studienplaner.service;

/**
 * Reine Zeitregeln für das Aufklappen der Schnellnavigation beim Darüberfahren (ohne JavaFX, die Zeit kommt als Parameter in
 * Millisekunden): Die Liste (Gruppe oder Profil; der Schlüssel {@code T} ist beliebig) öffnet, wenn die Maus 120 ms auf einem Knopf verweilt, und schließt, wenn die Maus 250 ms
 * weder auf einem Gruppenknopf noch in der Liste ist. Gruppenknopf und Liste zählen als EIN Bereich: Der Weg vom Knopf in die Liste
 * schließt nicht. Ist schon eine Liste offen, wechselt das Darüberfahren auf eine andere Gruppe SOFORT. Ein Klick öffnet sofort und
 * schließt beim zweiten Klick. Die Oberfläche meldet Ereignisse und fragt mit {@link #wartezeit} nach dem nächsten Zeitpunkt; ein
 * einziger Zeitgeber genügt, es bleiben keine hängenden Timer.
 */
public final class HoverIntent<T> {

    public static final long OEFFNEN_MS = 120;
    public static final long SCHLIESSEN_MS = 250;

    private T offen;
    private T kandidat;
    private long kandidatSeit;
    private Long ausserhalbSeit;

    /** Die Gruppe, deren Liste offen sein soll; null = keine. */
    public T offen() {
        return offen;
    }

    /** Die Maus ist auf dem Knopf einer Gruppe. */
    public void betritt(T gruppe, long jetzt) {
        ausserhalbSeit = null;
        if (offen != null) {
            offen = gruppe; // eine andere Gruppe wechselt sofort, dieselbe bleibt
            kandidat = null;
        } else if (kandidat != gruppe) {
            kandidat = gruppe;
            kandidatSeit = jetzt;
        }
    }

    /** Die Maus ist in der offenen Liste. */
    public void betrittListe(long jetzt) {
        ausserhalbSeit = null;
        kandidat = null;
    }

    /**
     * Die Maus ist irgendwo in der Leiste (auch in einer Lücke zwischen den Knöpfen): Eine offene Liste bleibt offen, ein laufender
     * Close-Timer wird verworfen, ein wartendes Öffnen entfällt.
     */
    public void imBereich() {
        ausserhalbSeit = null;
        kandidat = null;
    }

    /** Die Maus hat die Leiste und die Liste verlassen (ein neues Betreten innerhalb der Frist hebt es auf). */
    public void verlaesst(long jetzt) {
        kandidat = null;
        if (offen != null && ausserhalbSeit == null) {
            ausserhalbSeit = jetzt;
        }
    }

    /** Klick auf einen Gruppenknopf: öffnet sofort, ein Klick auf die offene Gruppe schließt. */
    public void klick(T gruppe) {
        kandidat = null;
        ausserhalbSeit = null;
        offen = offen == gruppe ? null : gruppe;
    }

    /** Öffnet eine Gruppe sofort (Tastatur). */
    public void oeffnen(T gruppe) {
        kandidat = null;
        ausserhalbSeit = null;
        offen = gruppe;
    }

    /** Schließt sofort (Esc, Klick daneben, Seitenwechsel, Auswahl eines Eintrags). */
    public void schliessen() {
        kandidat = null;
        ausserhalbSeit = null;
        offen = null;
    }

    /** Lässt die Zeit laufen: Öffnen und Schließen, deren Frist abgelaufen ist, werden wirksam. Gibt die offene Gruppe zurück. */
    public T tick(long jetzt) {
        if (kandidat != null && jetzt - kandidatSeit >= OEFFNEN_MS) {
            offen = kandidat;
            kandidat = null;
            ausserhalbSeit = null;
        }
        if (offen != null && ausserhalbSeit != null && jetzt - ausserhalbSeit >= SCHLIESSEN_MS) {
            offen = null;
            ausserhalbSeit = null;
        }
        return offen;
    }

    /** Wie viele Millisekunden bis zur nächsten Entscheidung; null, wenn nichts mehr wartet. */
    public Long wartezeit(long jetzt) {
        if (kandidat != null) {
            return Math.max(0, kandidatSeit + OEFFNEN_MS - jetzt);
        }
        if (offen != null && ausserhalbSeit != null) {
            return Math.max(0, ausserhalbSeit + SCHLIESSEN_MS - jetzt);
        }
        return null;
    }
}
