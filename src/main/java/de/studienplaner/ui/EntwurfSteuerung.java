package de.studienplaner.ui;

import de.studienplaner.service.EntwurfAblauf;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.EntwurfUnlesbar;

import java.util.Optional;

/**
 * Die EINE Stelle, an der mehrstufige Abläufe (Stine-Import, Lernplan) zwischengespeichert und fortgesetzt werden: Beim Öffnen mit
 * vorhandenem Entwurf die Frage "Weiter machen ...?", beim Verlassen mit Änderungen die Frage "Zwischenspeichern?". Der Entwurf wird
 * nach dem Abschluss des Ablaufs gelöscht ({@link #abgeschlossen}). Die Abläufe selbst setzen {@link EntwurfAblauf} um.
 */
final class EntwurfSteuerung {

    /** Was beim Öffnen herauskam. */
    enum Start { BEGONNEN, FORTGESETZT, ABGEBROCHEN }

    private final EntwurfService service;
    private final Long profilId;

    /** @param profilId das geöffnete Profil; null = Ablauf ohne Profil (Import aus "Meine Profile") */
    EntwurfSteuerung(EntwurfService service, Long profilId) {
        this.service = service;
        this.profilId = profilId == null ? EntwurfService.OHNE_PROFIL : profilId;
    }

    boolean vorhanden(EntwurfService.Art art) {
        return service.vorhanden(profilId, art);
    }

    void speichern(EntwurfAblauf ablauf) {
        service.speichern(profilId, ablauf.art(), ablauf.schritt(), ablauf.beschreibung(), ablauf.entwurfAlsText());
    }

    void loeschen(EntwurfService.Art art) {
        service.loeschen(profilId, art);
    }

    /** Der Ablauf wurde abgeschlossen (Plan gespeichert, Import fertig): Der Entwurf wird nicht mehr gebraucht. */
    void abgeschlossen(EntwurfService.Art art) {
        loeschen(art);
    }

    /**
     * Beim Verlassen: ohne Änderungen still weiter. Sonst fragt der Dialog; "Zwischenspeichern" speichert und geht weiter,
     * "Nicht speichern" verwirft ({@code verwerfen}) und geht weiter, "Zurück" bleibt im Ablauf.
     *
     * @param gespeichert läuft nach dem Zwischenspeichern (der Ablauf merkt sich den neuen Ausgangszustand)
     * @return true = der Ablauf darf verlassen werden
     */
    boolean verlassen(EntwurfAblauf ablauf, boolean aenderungen, Runnable gespeichert, Runnable verwerfen) {
        return FormularAuswahl.pruefen(aenderungen, EntwurfDialoge.zwischenFrage, () -> {
            speichern(ablauf);
            gespeichert.run();
            return true;
        }, verwerfen).weiter();
    }

    /** Setzt einen vorhandenen Entwurf ohne Rückfrage fort (Link "Weitermachen"); ein unlesbarer wird gelöscht, der Ablauf beginnt leer. */
    void direktFortsetzen(EntwurfAblauf ablauf) {
        Optional<EntwurfService.Gespeichert> gespeichert = service.laden(profilId, ablauf.art());
        if (gespeichert.isEmpty()) {
            return;
        }
        try {
            ablauf.entwurfLaden(gespeichert.get().daten(), gespeichert.get().schritt());
        } catch (EntwurfUnlesbar unlesbar) {
            loeschen(ablauf.art());
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, EntwurfText.UNLESBAR);
        }
    }

    /**
     * Beim Öffnen eines frisch gebauten Ablaufs: Besteht ein Entwurf, fragt der Dialog. "Weitermachen" stellt den Stand wieder her
     * (ein unlesbarer Entwurf wird mit einer ruhigen Meldung gelöscht, der Ablauf beginnt leer), "Löschen und neu beginnen" löscht ihn
     * ohne weitere Rückfrage, "Abbrechen" lässt ihn stehen und der Ablauf wird nicht geöffnet.
     */
    Start beimOeffnen(EntwurfAblauf ablauf) {
        Optional<EntwurfService.Gespeichert> gespeichert = service.laden(profilId, ablauf.art());
        if (gespeichert.isEmpty()) {
            return Start.BEGONNEN;
        }
        EntwurfService.Gespeichert g = gespeichert.get();
        String text = EntwurfText.fortsetzenText(g.beschreibung(), g.schritt(), ablauf.schritteGesamt(), g.zuletzt().toLocalDate(),
                service.heute());
        switch (EntwurfDialoge.fortsetzenFrage.apply(text)) {
            case WEITERMACHEN -> {
                try {
                    ablauf.entwurfLaden(g.daten(), g.schritt());
                    return Start.FORTGESETZT;
                } catch (EntwurfUnlesbar unlesbar) {
                    loeschen(ablauf.art());
                    Statusband.zeigen(MeldungBox.Typ.HINWEIS, EntwurfText.UNLESBAR);
                    return Start.BEGONNEN;
                }
            }
            case LOESCHEN -> {
                loeschen(ablauf.art());
                return Start.BEGONNEN;
            }
            default -> {
                return Start.ABGEBROCHEN;
            }
        }
    }
}
