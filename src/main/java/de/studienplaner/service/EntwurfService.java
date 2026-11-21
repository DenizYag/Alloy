package de.studienplaner.service;

import de.studienplaner.model.Entwurf;
import de.studienplaner.repository.EntwurfRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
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

    public enum Art { IMPORT, LERNPLAN, KLAUSUR_TERMINE, ICS_IMPORT, SEMESTERPLAN, NEUES_PROFIL }

    /** Ein gespeicherter Entwurf; der Schlüssel unterscheidet mehrere Entwürfe einer Art (Lernplan: die Semesternummer), sonst null. */
    public record Gespeichert(Long id, Art art, String schluessel, int schritt, String beschreibung, String daten, LocalDateTime zuletzt) {

        /** Ohne Nummer und Schlüssel (Tests). */
        public Gespeichert(Art art, int schritt, String beschreibung, String daten, LocalDateTime zuletzt) {
            this(null, art, null, schritt, beschreibung, daten, zuletzt);
        }
    }

    private final EntwurfRepository repository;
    private final Clock uhr;

    public EntwurfService(EntwurfRepository repository, ObjectProvider<Clock> uhr) {
        this.repository = repository;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS) // nur die Uhr lesen: keine Transaktion nötig

    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Legt den Entwurf an oder ersetzt den vorhandenen (nie mehr als einer je Profil und Art). */
    public void speichern(Long profilId, Art art, int schritt, String beschreibung, String daten) {
        speichern(profilId, art, null, schritt, beschreibung, daten);
    }

    /** Legt den Entwurf an oder ersetzt den mit demselben Schlüssel (nie mehr als einer je Profil, Art und Schlüssel). @return seine Nummer */
    public Long speichern(Long profilId, Art art, String schluessel, int schritt, String beschreibung, String daten) {
        List<Entwurf> vorhanden = repository.findByStudiengangIdAndArt(profilId, art.name()).stream()
                .filter(e -> Objects.equals(e.getSchluessel(), schluessel)).toList();
        Entwurf entwurf = vorhanden.isEmpty() ? new Entwurf(profilId, art.name()) : vorhanden.get(0);
        for (int i = 1; i < vorhanden.size(); i++) {
            repository.delete(vorhanden.get(i)); // Sicherheit: keine Doppelten
        }
        entwurf.setzen(schluessel, schritt, beschreibung, daten, LocalDateTime.now(uhr));
        return repository.save(entwurf).getId();
    }

    /** Alle Entwürfe der Art, der zuletzt bearbeitete zuerst. */
    @Transactional(readOnly = true)
    public List<Gespeichert> liste(Long profilId, Art art) {
        return repository.findByStudiengangIdAndArt(profilId, art.name()).stream()
                .map(e -> new Gespeichert(e.getId(), art, e.getSchluessel(), e.getSchritt(), e.getBeschreibung(), e.getDaten(),
                        e.getZuletztGeaendert()))
                .sorted(Comparator.comparing(Gespeichert::zuletzt).reversed()).toList();
    }

    @Transactional(readOnly = true)
    public Optional<Gespeichert> laden(Long profilId, Art art) {
        return liste(profilId, art).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Gespeichert> laden(Long profilId, Art art, String schluessel) {
        return liste(profilId, art).stream().filter(g -> Objects.equals(g.schluessel(), schluessel)).findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Gespeichert> laden(Long profilId, Art art, Long id) {
        return liste(profilId, art).stream().filter(g -> g.id().equals(id)).findFirst();
    }

    @Transactional(readOnly = true)
    public boolean vorhanden(Long profilId, Art art) {
        return !liste(profilId, art).isEmpty();
    }

    /** Löscht alle Entwürfe der Art. */
    public void loeschen(Long profilId, Art art) {
        liste(profilId, art).forEach(g -> loeschen(g.id()));
    }

    public void loeschen(Long id) {
        repository.deleteById(id);
    }

    /** Beim Löschen eines Profils gehen auch seine Entwürfe. */
    public void loeschenFuerProfil(Long profilId) {
        repository.deleteByStudiengangId(profilId);
    }
}
