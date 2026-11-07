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
    /** Nummer des Entwurfs, aus dem der Ablauf geöffnet oder in den er zuletzt gespeichert wurde. */
    private Long geoeffnet;

    /** @param profilId das geöffnete Profil; null = Ablauf ohne Profil (Import aus "Meine Profile") */
    EntwurfSteuerung(EntwurfService service, Long profilId) {
        this.service = service;
        this.profilId = profilId == null ? EntwurfService.OHNE_PROFIL : profilId;
    }

    boolean vorhanden(EntwurfService.Art art) {
        return service.vorhanden(profilId, art);
    }

    /**
     * Speichert den Stand. Gibt es für denselben Schlüssel (Lernplan: Semester) schon einen anderen Entwurf, fragt der Dialog;
     * "Behalten" speichert nichts. Wurde der Ablauf aus einem Entwurf geöffnet, den der Schlüssel inzwischen verlassen hat
     * (anderes Semester), wird der alte gelöscht.
     *
     * @return false = nicht gespeichert (Behalten)
     */
    boolean speichern(EntwurfAblauf ablauf) {
        String schluessel = ablauf.schluessel();
        Optional<EntwurfService.Gespeichert> vorhanden = schluessel == null ? Optional.empty()
                : service.laden(profilId, ablauf.art(), schluessel);
        if (vorhanden.isPresent() && !vorhanden.get().id().equals(geoeffnet) && !EntwurfDialoge.ersetzenFrage.get()) {
            return false;
        }
        Long id = service.speichern(profilId, ablauf.art(), schluessel, ablauf.schritt(), ablauf.beschreibung(), ablauf.entwurfAlsText());
        if (geoeffnet != null && !geoeffnet.equals(id)) {
            service.loeschen(geoeffnet);
        }
        geoeffnet = id;
        return true;
    }

    /** Nummer des Entwurfs, in den zuletzt gespeichert wurde (null = noch keiner). */
    Long geoeffnetId() {
        return geoeffnet;
    }

    void loeschen(EntwurfService.Art art) {
        service.loeschen(profilId, art);
    }

    /** Der Ablauf wurde abgeschlossen (Plan gespeichert, Import fertig): Der Entwurf wird nicht mehr gebraucht. */
    void abgeschlossen(EntwurfService.Art art) {
        loeschen(art);
    }

    /** Wie {@link #abgeschlossen(EntwurfService.Art)}, aber nur der eigene Entwurf (und der zum selben Schlüssel). */
    void abgeschlossen(EntwurfAblauf ablauf) {
        if (geoeffnet != null) {
            service.loeschen(geoeffnet);
        }
        service.laden(profilId, ablauf.art(), ablauf.schluessel()).ifPresent(g -> service.loeschen(g.id()));
        geoeffnet = null;
    }

    /**
     * Beim Verlassen: ohne Änderungen still weiter. Sonst fragt der Dialog; "Zwischenspeichern" speichert und geht weiter,
     * "Nicht speichern" verwirft ({@code verwerfen}) und geht weiter, "Zurück" bleibt im Ablauf.
     *
     * @param gespeichert läuft nach dem Zwischenspeichern (der Ablauf merkt sich den neuen Ausgangszustand)
     * @return true = der Ablauf darf verlassen werden
     */
    boolean verlassen(EntwurfAblauf ablauf, boolean aenderungen, Runnable gespeichert, Runnable verwerfen) {
        return verlassen(ablauf, aenderungen, false, gespeichert, verwerfen);
    }

    /**
     * Wie oben. Ist "Automatisch zwischenspeichern" an, wird still gespeichert (mit der grünen Meldung) und nicht gefragt; die Frage
     * "Entwurf ersetzen?" bleibt dabei erhalten (kein stilles Überschreiben), "Behalten" verlässt den Ablauf ohne Speichern und ohne Meldung.
     *
     * @param immerFragen fragt unabhängig von der Option (neuer Lernplan, der noch nie zwischengespeichert wurde)
     */
    boolean verlassen(EntwurfAblauf ablauf, boolean aenderungen, boolean immerFragen, Runnable gespeichert, Runnable verwerfen) {
        boolean[] wirklich = new boolean[1];
        return FormularAuswahl.pruefen(aenderungen, immerFragen, EntwurfDialoge.zwischenFrage, () -> {
            wirklich[0] = speichern(ablauf);
            if (wirklich[0]) {
                gespeichert.run();
            }
            return true;
        }, verwerfen, () -> wirklich[0]).weiter();
    }

    /** Setzt den Entwurf mit dieser Nummer ohne Rückfrage fort (Liste der Lernpläne); ein unlesbarer wird gelöscht, der Ablauf beginnt leer. */
    void fortsetzen(EntwurfAblauf ablauf, Long entwurfId) {
        Optional<EntwurfService.Gespeichert> gespeichert = service.laden(profilId, ablauf.art(), entwurfId);
        if (gespeichert.isEmpty()) {
            return;
        }
        try {
            ablauf.entwurfLaden(gespeichert.get().daten(), gespeichert.get().schritt());
            geoeffnet = entwurfId;
        } catch (EntwurfUnlesbar unlesbar) {
            service.loeschen(entwurfId);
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
