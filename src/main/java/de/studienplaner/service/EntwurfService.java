package de.studienplaner.service;

import de.studienplaner.model.Entwurf;
import de.studienplaner.repository.EntwurfRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Zwischenspeichern und Weitermachen: höchstens ein Entwurf je Profil und Art (Stine-Import, Lernplan). Gespeichert wird der
 * ausgewertete Stand als Text, nie der Rohtext eines Imports. Ein Ablauf ohne geöffnetes Profil (Import aus "Meine Profile") nutzt
 * {@link #OHNE_PROFIL}.
 */
@Service
@Transactional
public class EntwurfService {

    /** Profil-Nummer für Abläufe, die ohne geöffnetes Profil starten. */
    public static final Long OHNE_PROFIL = 0L;

    public enum Art { IMPORT, LERNPLAN }

    /** Ein gespeicherter Entwurf. */
    public record Gespeichert(Art art, int schritt, String beschreibung, String daten, LocalDateTime zuletzt) { }

    private final EntwurfRepository repository;
    private final Clock uhr;

    public EntwurfService(EntwurfRepository repository, ObjectProvider<Clock> uhr) {
        this.repository = repository;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Legt den Entwurf an oder ersetzt den vorhandenen (nie mehr als einer je Profil und Art). */
    public void speichern(Long profilId, Art art, int schritt, String beschreibung, String daten) {
        List<Entwurf> vorhanden = repository.findByStudiengangIdAndArt(profilId, art.name());
        Entwurf entwurf = vorhanden.isEmpty() ? new Entwurf(profilId, art.name()) : vorhanden.get(0);
        for (int i = 1; i < vorhanden.size(); i++) {
            repository.delete(vorhanden.get(i)); // Sicherheit: keine Doppelten
        }
        entwurf.setzen(schritt, beschreibung, daten, LocalDateTime.now(uhr));
        repository.save(entwurf);
    }

    @Transactional(readOnly = true)
    public Optional<Gespeichert> laden(Long profilId, Art art) {
        return repository.findByStudiengangIdAndArt(profilId, art.name()).stream().findFirst()
                .map(e -> new Gespeichert(art, e.getSchritt(), e.getBeschreibung(), e.getDaten(), e.getZuletztGeaendert()));
    }

    @Transactional(readOnly = true)
    public boolean vorhanden(Long profilId, Art art) {
        return !repository.findByStudiengangIdAndArt(profilId, art.name()).isEmpty();
    }

    public void loeschen(Long profilId, Art art) {
        repository.deleteAll(repository.findByStudiengangIdAndArt(profilId, art.name()));
    }

    /** Beim Löschen eines Profils gehen auch seine Entwürfe. */
    public void loeschenFuerProfil(Long profilId) {
        repository.deleteByStudiengangId(profilId);
    }
}
