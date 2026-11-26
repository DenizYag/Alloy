package de.studienplaner.ui;

import de.studienplaner.service.NavigationsModell;
import de.studienplaner.service.Navigationsziel;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Der EINE Wechselweg der App (ohne Spring, testbar): Alles, was die Seite wechselt (Kacheln des Menüs, Schnellnavigation, Links
 * und das Profilmenü), ruft {@link #geheZu}. Die Steuerung weiß, wo der Nutzer ist, und fragt vor jedem Wechsel den Schutz
 * ({@code darfVerlassen}: "Änderungen speichern?" der aktuellen Seite). Ein Klick auf die aktuelle Seite öffnet sie neu (wie
 * Neuladen, frischer Zustand); davor gilt dieselbe Verlassen-Regel wie bei jedem Wechsel, bei "Zurück" bleibt die Seite unverändert.
 * Bei Arbeit springt ein Klick auf einen ANDEREN Reiter nur auf den Reiter (die Seite schützt den Reiterwechsel selbst).
 */
final class NavigationsSteuerung {

    private final BooleanSupplier darfVerlassen;
    private final Consumer<Navigationsziel> reiterWechseln;
    private final Map<Navigationsziel, Runnable> seiten = new EnumMap<>(Navigationsziel.class);
    private final Map<Navigationsziel, java.util.function.Consumer<Object>> kontextSeiten = new EnumMap<>(Navigationsziel.class);
    private Navigationsziel aktuell;
    // Runde 9: Profil ohne Studium: Seiten, die ein Studium brauchen, zeigen stattdessen „Studium noch nicht angelegt“
    private java.util.function.Predicate<Navigationsziel> brauchtStudium = z -> false;
    private Consumer<Navigationsziel> studiumFehlt;

    /** Runde 9: Welche Ziele ein angelegtes Studium brauchen und was dann statt der Seite kommt. */
    void studiumFehltSetzen(java.util.function.Predicate<Navigationsziel> brauchtStudium, Consumer<Navigationsziel> studiumFehlt) {
        this.brauchtStudium = brauchtStudium;
        this.studiumFehlt = studiumFehlt;
    }

    // Runde 11 (offen A4): wer erfährt, dass der Aufbau einer Seite gescheitert ist; ohne Empfänger fliegt die Ausnahme weiter
    private java.util.function.BiConsumer<Navigationsziel, RuntimeException> aufbauFehler;

    /** Runde 11: Empfänger für eine Ausnahme beim Aufbau einer Seite (Meldung statt stillem Nichts). */
    void aufbauFehlerSetzen(java.util.function.BiConsumer<Navigationsziel, RuntimeException> aufbauFehler) {
        this.aufbauFehler = aufbauFehler;
    }

    /**
     * @param darfVerlassen  fragt die aktuelle Seite (Speichern, Verwerfen, Abbrechen); false = der Nutzer bleibt
     * @param reiterWechseln lässt die aktuelle Seite Arbeit den Reiter wechseln
     */
    NavigationsSteuerung(BooleanSupplier darfVerlassen, Consumer<Navigationsziel> reiterWechseln) {
        this.darfVerlassen = darfVerlassen;
        this.reiterWechseln = reiterWechseln;
    }

    /** Legt fest, wie die Seite des Ziels gebaut und gezeigt wird (die Aktion ruft {@link #seiteZeigen}). */
    void registrieren(Navigationsziel ziel, Runnable zeigen) {
        seiten.put(ziel, zeigen);
    }

    /** Wie {@link #registrieren}, aber die Seite bekommt einen Kontext (zum Beispiel einen Reiter oder ein Semester; kann null sein). */
    void registrierenMitKontext(Navigationsziel ziel, java.util.function.Consumer<Object> zeigen) {
        kontextSeiten.put(ziel, zeigen);
        seiten.put(ziel, () -> zeigen.accept(null));
    }

    /** Wo der Nutzer gerade ist; null auf der Profilauswahl. */
    Navigationsziel aktuell() {
        return aktuell;
    }

    /** Merkt den Ort ohne Wechsel (Profilauswahl: null; Reiter einer Seite). */
    void setzeAktuell(Navigationsziel ziel) {
        aktuell = ziel;
    }

    /**
     * Der Wechsel zu einem Ziel.
     *
     * @return true, wenn eine Aktion angestoßen wurde (der Schutz kann sie noch verhindern, dann bleibt {@link #aktuell()} und die Seite
     *         unverändert); auch die aktuelle Seite wird neu geöffnet
     */
    boolean geheZu(Navigationsziel ziel) {
        return geheZu(ziel, null);
    }

    /** Wie {@link #geheZu(Navigationsziel)}; der Kontext (Reiter, Semester ...) geht an die Seite, die ihn kennt. */
    boolean geheZu(Navigationsziel ziel, Object kontext) {
        try {
            return wechseln(ziel, kontext);
        } catch (RuntimeException e) {
            if (aufbauFehler == null) {
                throw e;
            }
            aufbauFehler.accept(ziel, e);
            return false;
        }
    }

    private boolean wechseln(Navigationsziel ziel, Object kontext) {
        if (!NavigationsModell.wechselt(aktuell, ziel) && !NavigationsModell.oeffnetNeu(aktuell, ziel)) {
            return false;
        }
        if (NavigationsModell.nurReiterWechsel(aktuell, ziel)) {
            reiterWechseln.accept(ziel);
            return true;
        }
        if (studiumFehlt != null && brauchtStudium.test(ziel)) {
            studiumFehlt.accept(ziel);
            return true;
        }
        java.util.function.Consumer<Object> mitKontext = kontextSeiten.get(ziel);
        if (mitKontext != null) {
            mitKontext.accept(kontext);
            return true;
        }
        Runnable zeigen = seiten.get(ziel);
        if (zeigen == null) {
            return false;
        }
        zeigen.run();
        return true;
    }

    /**
     * Gehört die offene Seite zu einem ausgeschalteten Bereich (Bereich-Register), geht es ins Menü (über den Schutz wie jeder Wechsel).
     *
     * @return true, wenn ins Menü gewechselt wurde
     */
    boolean unsichtbarVerlassen() {
        Runnable menue = seiten.get(Navigationsziel.MENUE);
        if (aktuell == null || de.studienplaner.service.AppBereiche.sichtbar(aktuell) || menue == null) {
            return false;
        }
        menue.run();
        return aktuell == Navigationsziel.MENUE;
    }

    /**
     * Zeigt eine Seite, wenn die aktuelle verlassen werden darf, und merkt sich das Ziel. Fragt der Schutz und der Nutzer bricht
     * ab, passiert nichts.
     *
     * @return true, wenn gewechselt wurde
     */
    boolean seiteZeigen(Navigationsziel ziel, Runnable anzeigen) {
        if (!darfVerlassen.getAsBoolean()) {
            return false;
        }
        anzeigen.run();
        aktuell = ziel;
        return true;
    }
}
