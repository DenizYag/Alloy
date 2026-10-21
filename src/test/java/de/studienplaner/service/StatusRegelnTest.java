package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.StatusRegeln.Ebene;
import de.studienplaner.service.StatusRegeln.Zeit;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Matrix der Statusregeln: jede Kombination aus Ebene, Status, Zeit (Vergangenheit, heute, Zukunft), Aktion (direkt
 * setzen, Datum ändern) und vorhandenen Daten. Die Regeln dürfen sich nie widersprechen und eine Datumsänderung nie blockieren.
 */
class StatusRegelnTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);
    private static final LocalDate VERGANGEN = LocalDate.of(2026, 10, 5);
    private static final LocalDate ZUKUNFT = LocalDate.of(2026, 10, 20);
    private static final List<LocalDate> TAGE = List.of(VERGANGEN, HEUTE, ZUKUNFT);

    private static final StatusDaten VOLL = new StatusDaten(LocalDate.of(2026, 10, 6), LocalDate.of(2026, 10, 8),
            LocalDate.of(2026, 10, 12));

    @Test
    void dieWerteJeEbene() {
        assertThat(StatusRegeln.alle(Ebene.EINSATZ_LOHN)).containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG,
                ArbeitStatus.ABGESCHICKT, ArbeitStatus.ERHALTEN, ArbeitStatus.AUSGEFALLEN);
        assertThat(StatusRegeln.alle(Ebene.EINSATZ_OHNE_PROFIL)).isEqualTo(StatusRegeln.alle(Ebene.EINSATZ_LOHN));
        assertThat(StatusRegeln.alle(Ebene.EINSATZ_GEHALT)).containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG,
                ArbeitStatus.KRANK, ArbeitStatus.AUSGEFALLEN);
        assertThat(StatusRegeln.alle(Ebene.MONAT_GEHALT)).containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG,
                ArbeitStatus.ERHALTEN);
        assertThat(StatusRegeln.alle(Ebene.MONAT_LOHN)).isEqualTo(StatusRegeln.alle(Ebene.MONAT_GEHALT));
        // Die Monatszeile bei Lohn ist nicht bedienbar
        assertThat(StatusRegeln.bedienbar(Ebene.MONAT_LOHN)).isFalse();
        assertThat(StatusRegeln.erlaubt(Ebene.MONAT_LOHN, Zeit.VERGANGENHEIT)).isEmpty();
        assertThat(StatusRegeln.kannSetzen(Ebene.MONAT_LOHN, ArbeitStatus.ERHALTEN, VERGANGEN, HEUTE))
                .isEqualTo(StatusRegeln.LOHN_MONAT_GRUND);
    }

    @Test
    void inDerZukunftNurGeplantUndAusgefallenBeiGehaltMonatJederzeitAlles() {
        assertThat(StatusRegeln.erlaubt(Ebene.EINSATZ_LOHN, Zeit.ZUKUNFT))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.AUSGEFALLEN);
        assertThat(StatusRegeln.erlaubt(Ebene.EINSATZ_GEHALT, Zeit.ZUKUNFT))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.AUSGEFALLEN);
        // Die Monatszeile bei Gehalt: "Erhalten" geht jederzeit
        assertThat(StatusRegeln.erlaubt(Ebene.MONAT_GEHALT, Zeit.ZUKUNFT)).isEqualTo(StatusRegeln.alle(Ebene.MONAT_GEHALT));
        for (Ebene ebene : List.of(Ebene.EINSATZ_LOHN, Ebene.EINSATZ_GEHALT, Ebene.EINSATZ_OHNE_PROFIL, Ebene.MONAT_GEHALT)) {
            assertThat(StatusRegeln.erlaubt(ebene, Zeit.HEUTE)).isEqualTo(StatusRegeln.alle(ebene));
            assertThat(StatusRegeln.erlaubt(ebene, Zeit.VERGANGENHEIT)).isEqualTo(StatusRegeln.alle(ebene));
        }
    }

    /** kannSetzen und erlaubt widersprechen sich nie; jede Ablehnung hat einen Satz mit Ausweg. */
    @Test
    void direktSetzenPasstZuDenErlaubtenWerten() {
        for (Ebene ebene : Ebene.values()) {
            for (LocalDate tag : TAGE) {
                for (ArbeitStatus status : ArbeitStatus.values()) {
                    String grund = StatusRegeln.kannSetzen(ebene, status, tag, HEUTE);
                    boolean erlaubt = StatusRegeln.erlaubt(ebene, tag, HEUTE).contains(status);
                    String wo = ebene + " " + status + " " + tag;
                    assertThat(grund == null).as(wo).isEqualTo(erlaubt);
                    if (grund != null) {
                        assertThat(grund).as(wo).matches(".*(Wähle|trägst|Ergibt sich).*");
                    }
                }
            }
        }
    }

    /** Eine Datumsänderung blockiert nie und endet immer in einem erlaubten, in sich stimmigen Zustand. */
    @Test
    void eineDatumsaenderungIstNieEinFehler() {
        for (Ebene ebene : List.of(Ebene.EINSATZ_LOHN, Ebene.EINSATZ_GEHALT, Ebene.EINSATZ_OHNE_PROFIL)) {
            for (ArbeitStatus status : StatusRegeln.alle(ebene)) {
                for (StatusDaten daten : List.of(StatusDaten.LEER, VOLL)) {
                    for (LocalDate neu : TAGE) {
                        String wo = ebene + " " + status + " -> " + neu + " " + (daten == VOLL ? "mit Daten" : "ohne Daten");
                        StatusRegeln.Ergebnis e = StatusRegeln.nachDatumsaenderung(ebene, status,
                                StatusDaten.bereinigen(daten, status), neu, HEUTE);
                        assertThat(StatusRegeln.erlaubt(ebene, neu, HEUTE)).as(wo).contains(e.status());
                        assertThat(StatusDaten.pruefen(e.daten(), neu, HEUTE)).as(wo).isNull();
                        assertThat(e.daten()).as(wo).isEqualTo(StatusDaten.bereinigen(e.daten(), e.status()));
                        boolean zurueckGesetzt = e.status() != status;
                        if (zurueckGesetzt) {
                            assertThat(e.status()).as(wo).isEqualTo(ArbeitStatus.GEPLANT);
                            assertThat(e.daten()).as(wo).isEqualTo(StatusDaten.LEER);
                            assertThat(e.hinweis()).as(wo).isEqualTo(StatusRegeln.HINWEIS_ZUKUNFT);
                        }
                    }
                }
            }
        }
    }

    @Test
    void fertigInDerZukunftWirdGeplantMitHinweisUndLeerenDaten() {
        StatusRegeln.Ergebnis e = StatusRegeln.nachDatumsaenderung(Ebene.EINSATZ_LOHN, ArbeitStatus.FERTIG,
                new StatusDaten(VERGANGEN, null, null), ZUKUNFT, HEUTE);
        assertThat(e.status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(e.daten()).isEqualTo(StatusDaten.LEER);
        assertThat(e.hinweis()).isEqualTo("Status wurde auf Geplant gesetzt, weil das Datum in der Zukunft liegt.");
        // Ausgefallen und Geplant bleiben ohne Hinweis
        assertThat(StatusRegeln.nachDatumsaenderung(Ebene.EINSATZ_LOHN, ArbeitStatus.AUSGEFALLEN, StatusDaten.LEER, ZUKUNFT,
                HEUTE).hinweis()).isNull();
        assertThat(StatusRegeln.nachDatumsaenderung(Ebene.EINSATZ_LOHN, ArbeitStatus.GEPLANT, StatusDaten.LEER, ZUKUNFT,
                HEUTE).hinweis()).isNull();
    }

    @Test
    void erhaltenBleibtBeiVergangenemDatumUndDieDatenRuecken() {
        // Einsatz am 03.10. auf den 10.10. verschoben: Fertig am (06.10.) liegt davor und rückt auf den Einsatztag
        StatusRegeln.Ergebnis e = StatusRegeln.nachDatumsaenderung(Ebene.EINSATZ_LOHN, ArbeitStatus.ERHALTEN, VOL(),
                LocalDate.of(2026, 10, 10), HEUTE);
        assertThat(e.status()).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(e.daten()).isEqualTo(new StatusDaten(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 10),
                LocalDate.of(2026, 10, 12)));
        assertThat(e.hinweis()).isEqualTo(StatusRegeln.HINWEIS_DATEN);
        // Passen die Daten schon, bleibt alles ohne Hinweis
        assertThat(StatusRegeln.nachDatumsaenderung(Ebene.EINSATZ_LOHN, ArbeitStatus.ERHALTEN, VOL(), VERGANGEN, HEUTE).hinweis())
                .isNull();
    }

    private static StatusDaten VOL() {
        return VOLL;
    }

    @Test
    void offenIstEineDefinitionFuerAlle() {
        assertThat(StatusRegeln.offen(Ebene.EINSATZ_LOHN, ArbeitStatus.GEPLANT, VERGANGEN, HEUTE)).isTrue();
        assertThat(StatusRegeln.offen(Ebene.EINSATZ_LOHN, ArbeitStatus.GEPLANT, HEUTE, HEUTE)).isFalse();
        assertThat(StatusRegeln.offen(Ebene.EINSATZ_LOHN, ArbeitStatus.FERTIG, VERGANGEN, HEUTE)).isTrue();
        assertThat(StatusRegeln.offen(Ebene.EINSATZ_LOHN, ArbeitStatus.ABGESCHICKT, VERGANGEN, HEUTE)).isTrue();
        assertThat(StatusRegeln.offen(Ebene.EINSATZ_LOHN, ArbeitStatus.ERHALTEN, VERGANGEN, HEUTE)).isFalse();
        assertThat(StatusRegeln.offen(Ebene.EINSATZ_LOHN, ArbeitStatus.AUSGEFALLEN, VERGANGEN, HEUTE)).isFalse();
        for (ArbeitStatus status : ArbeitStatus.values()) {
            assertThat(StatusRegeln.offen(Ebene.EINSATZ_GEHALT, status, VERGANGEN, HEUTE)).isFalse();
            assertThat(StatusRegeln.offen(Ebene.EINSATZ_OHNE_PROFIL, status, VERGANGEN, HEUTE)).isFalse();
        }
        // Gehalt-Monat: vergangener Monat nicht Erhalten = offen; der laufende Monat nicht
        LocalDate september = LocalDate.of(2026, 9, 1);
        assertThat(StatusRegeln.offen(Ebene.MONAT_GEHALT, ArbeitStatus.GEPLANT, september, HEUTE)).isTrue();
        assertThat(StatusRegeln.offen(Ebene.MONAT_GEHALT, ArbeitStatus.FERTIG, september, HEUTE)).isTrue(); // Altwert
        assertThat(StatusRegeln.offen(Ebene.MONAT_GEHALT, ArbeitStatus.ERHALTEN, september, HEUTE)).isFalse();
        assertThat(StatusRegeln.offen(Ebene.MONAT_GEHALT, ArbeitStatus.GEPLANT, LocalDate.of(2026, 10, 1), HEUTE)).isFalse();
    }

    @Test
    void dieErinnerungHatFuerJedenOffenenZustandEinenSatz() {
        for (ArbeitStatus status : ArbeitStatus.values()) {
            boolean offen = StatusRegeln.offen(Ebene.EINSATZ_LOHN, status, VERGANGEN, HEUTE);
            assertThat(StatusRegeln.erinnerung(status, VERGANGEN, VERGANGEN, HEUTE) != null).as(status.name()).isEqualTo(offen);
        }
        assertThat(StatusRegeln.erinnerung(ArbeitStatus.GEPLANT, VERGANGEN, null, HEUTE))
                .isEqualTo("Noch nicht als fertig markiert.");
        assertThat(StatusRegeln.erinnerung(ArbeitStatus.FERTIG, VERGANGEN, null, HEUTE)).isEqualTo("Noch nicht abgeschickt.");
        assertThat(StatusRegeln.erinnerung(ArbeitStatus.ABGESCHICKT, VERGANGEN, LocalDate.of(2026, 10, 3), HEUTE))
                .isEqualTo("Noch nicht erhalten, seit 12 Tagen abgeschickt.");
    }

    @Test
    void derStatusDerMonatszeileBeiLohnFolgtDenEinsaetzen() {
        List<ArbeitStatus> alle = List.of(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.ABGESCHICKT,
                ArbeitStatus.ERHALTEN, ArbeitStatus.KRANK, ArbeitStatus.AUSGEFALLEN);
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_LOHN, List.of(), false)).isNull(); // keine Einsätze: keine Zeile
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_LOHN, List.of(ArbeitStatus.AUSGEFALLEN), false)).isNull();
        // alle Kombinationen aus drei Einsätzen
        for (ArbeitStatus a : alle) {
            for (ArbeitStatus b : alle) {
                for (ArbeitStatus c : alle) {
                    List<ArbeitStatus> liste = List.of(a, b, c);
                    List<ArbeitStatus> zaehlt = liste.stream().filter(s -> s != ArbeitStatus.AUSGEFALLEN).toList();
                    ArbeitStatus erwartet = zaehlt.isEmpty() ? null
                            : zaehlt.stream().allMatch(s -> s == ArbeitStatus.ERHALTEN) ? ArbeitStatus.ERHALTEN
                            : zaehlt.stream().allMatch(s -> s == ArbeitStatus.FERTIG || s == ArbeitStatus.ABGESCHICKT
                            || s == ArbeitStatus.ERHALTEN) ? ArbeitStatus.FERTIG : ArbeitStatus.GEPLANT;
                    assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_LOHN, liste, false)).as(liste.toString())
                            .isEqualTo(erwartet);
                }
            }
        }
        // Beispiele
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_LOHN, List.of(ArbeitStatus.ERHALTEN, ArbeitStatus.ERHALTEN,
                ArbeitStatus.AUSGEFALLEN), false)).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_LOHN, List.of(ArbeitStatus.ERHALTEN, ArbeitStatus.FERTIG), false))
                .isEqualTo(ArbeitStatus.FERTIG);
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_LOHN, List.of(ArbeitStatus.ABGESCHICKT, ArbeitStatus.GEPLANT), false))
                .isEqualTo(ArbeitStatus.GEPLANT);
    }

    @Test
    void derStatusDerMonatszeileBeiGehaltFolgtDenEinsaetzenOderDemGesetztenErhalten() {
        List<ArbeitStatus> alle = List.of(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.KRANK,
                ArbeitStatus.AUSGEFALLEN);
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_GEHALT, List.of(), false)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_GEHALT, List.of(ArbeitStatus.AUSGEFALLEN), false))
                .isEqualTo(ArbeitStatus.GEPLANT);
        for (ArbeitStatus a : alle) {
            for (ArbeitStatus b : alle) {
                for (ArbeitStatus c : alle) {
                    List<ArbeitStatus> liste = List.of(a, b, c);
                    List<ArbeitStatus> zaehlt = liste.stream().filter(s -> s != ArbeitStatus.AUSGEFALLEN).toList();
                    ArbeitStatus erwartet = !zaehlt.isEmpty() && zaehlt.stream().allMatch(s -> s == ArbeitStatus.FERTIG
                            || s == ArbeitStatus.KRANK) ? ArbeitStatus.FERTIG : ArbeitStatus.GEPLANT;
                    assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_GEHALT, liste, false)).as(liste.toString())
                            .isEqualTo(erwartet);
                    // ein vom Nutzer gesetztes Erhalten gilt immer, egal wie die Einsätze stehen
                    assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_GEHALT, liste, true)).as(liste + " erhalten")
                            .isEqualTo(ArbeitStatus.ERHALTEN);
                }
            }
        }
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_GEHALT, List.of(ArbeitStatus.FERTIG, ArbeitStatus.KRANK), false))
                .isEqualTo(ArbeitStatus.FERTIG);
        assertThat(StatusRegeln.monatsStatus(Ebene.MONAT_GEHALT, List.of(ArbeitStatus.FERTIG, ArbeitStatus.GEPLANT), false))
                .isEqualTo(ArbeitStatus.GEPLANT);
    }
}
