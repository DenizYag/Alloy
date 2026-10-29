package de.studienplaner.ui;

import de.studienplaner.service.EntwurfService;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import java.time.Clock;

/** Ein Entwurfsdienst im Speicher für die Oberflächentests (ohne Datenbank), mit einstellbarem "heute" und einstellbarer Speicherzeit. */
final class FakeEntwurfService extends EntwurfService {

    LocalDate heute = LocalDate.of(2027, 1, 25);
    LocalDateTime speicherzeit = LocalDateTime.of(2027, 1, 24, 10, 0);
    final Map<String, Gespeichert> speicher = new HashMap<>();
    int speicherungen;

    FakeEntwurfService() {
        super(null, new StaticListableBeanFactory().getBeanProvider(Clock.class));
    }

    private static String schluessel(Long profilId, Art art) {
        return profilId + "|" + art;
    }

    @Override
    public LocalDate heute() {
        return heute;
    }

    @Override
    public void speichern(Long profilId, Art art, int schritt, String beschreibung, String daten) {
        speicherungen++;
        speicher.put(schluessel(profilId, art), new Gespeichert(art, schritt, beschreibung, daten, speicherzeit));
    }

    @Override
    public Optional<Gespeichert> laden(Long profilId, Art art) {
        return Optional.ofNullable(speicher.get(schluessel(profilId, art)));
    }

    @Override
    public boolean vorhanden(Long profilId, Art art) {
        return speicher.containsKey(schluessel(profilId, art));
    }

    @Override
    public void loeschen(Long profilId, Art art) {
        speicher.remove(schluessel(profilId, art));
    }
}
