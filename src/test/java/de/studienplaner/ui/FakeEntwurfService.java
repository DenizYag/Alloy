package de.studienplaner.ui;

import de.studienplaner.service.EntwurfService;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import java.time.Clock;

/** Ein Entwurfsdienst im Speicher für die Oberflächentests (ohne Datenbank), mit einstellbarem "heute" und einstellbarer Speicherzeit. */
final class FakeEntwurfService extends EntwurfService {

    LocalDate heute = LocalDate.of(2027, 1, 25);
    LocalDateTime speicherzeit = LocalDateTime.of(2027, 1, 24, 10, 0);
    final List<Gespeichert> speicher = new ArrayList<>();
    private long naechste = 1;
    int speicherungen;
    private final Map<Long, Long> profilJeNummer = new HashMap<>();

    FakeEntwurfService() {
        super(null, new StaticListableBeanFactory().getBeanProvider(Clock.class));
    }

    @Override
    public LocalDate heute() {
        return heute;
    }

    @Override
    public Long speichern(Long profilId, Art art, String schluessel, int schritt, String beschreibung, String daten) {
        speicherungen++;
        Gespeichert alt = liste(profilId, art).stream().filter(g -> Objects.equals(g.schluessel(), schluessel)).findFirst().orElse(null);
        Long id = alt == null ? naechste++ : alt.id();
        speicher.removeIf(g -> g.id().equals(id));
        speicher.add(new Gespeichert(id, art, schluessel, schritt, beschreibung, daten, speicherzeit));
        profilJeNummer.put(id, profilId);
        return id;
    }

    @Override
    public List<Gespeichert> liste(Long profilId, Art art) {
        return speicher.stream().filter(g -> g.art() == art && profilId.equals(profilJeNummer.get(g.id()))).toList();
    }

    @Override
    public void loeschen(Long id) {
        speicher.removeIf(g -> g.id().equals(id));
    }
}
