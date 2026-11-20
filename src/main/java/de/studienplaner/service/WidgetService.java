package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

/**
 * Die Daten des Widgets (Block G): was heute ansteht, die nächste Klausur, die Lernzeit dieser Woche, dazu die gewählten Inhalte und die Position
 * (für die ganze App gespeichert, Präfix DATEN_). Das Widget selbst rechnet nichts.
 */
@Service
@Transactional(readOnly = true)
public class WidgetService {

    public record Zeile(String zeit, String text) { }

    /** Der Lernfortschritt eines Moduls im aktiven Lernplan (Minuten erledigt gegen geplant). */
    public record Lernstand(String modul, int prozent, int erledigtMin, int geplantMin) { }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.");
    private static final String INHALTE = "WIDGET_INHALTE";
    private static final String POSITION = "WIDGET_POS";
    public static final int HOECHSTENS = 30;

    private final KalenderService kalender;
    private final EinstellungService einstellungen;
    private final org.springframework.beans.factory.ObjectProvider<LernplanService> lernplan;

    public WidgetService(KalenderService kalender, EinstellungService einstellungen,
                         org.springframework.beans.factory.ObjectProvider<LernplanService> lernplan) {
        this.kalender = kalender;
        this.einstellungen = einstellungen;
        this.lernplan = lernplan;
    }

    /**
     * Der Lernfortschritt des Moduls, das man gerade lernt: das Modul des laufenden Timers, wenn es im aktiven Lernplan steht, sonst das Modul
     * mit dem kleinsten Fortschritt (am meisten zu tun). Leer ohne aktiven Lernplan.
     */
    public Optional<Lernstand> lernstand(Long profilId, String timerModul) {
        LernplanService dienst = lernplan.getIfAvailable();
        if (dienst == null) {
            return Optional.empty();
        }
        Optional<LernplanPlan> aktiv = dienst.plaene(profilId).stream().filter(LernplanPlan::aktiv).findFirst();
        if (aktiv.isEmpty()) {
            return Optional.empty();
        }
        List<LernplanPlan.ModulFortschritt> module = aktiv.get().module().stream().filter(m -> m.geplantMin() > 0).toList();
        return module.stream().filter(m -> m.modul().equals(timerModul)).findFirst()
                .or(() -> module.stream().min(java.util.Comparator.comparingInt(LernplanPlan.ModulFortschritt::prozent)))
                .map(m -> new Lernstand(m.modul(), m.prozent(), m.erledigtMin(), m.geplantMin()));
    }

    /** Was heute im Kalender steht (Zeit und Titel), höchstens {@value #HOECHSTENS}. */
    public List<Zeile> heute(Long profilId) {
        return kalender.tagesZeilen(profilId, kalender.heute()).stream().limit(HOECHSTENS)
                .map(z -> new Zeile(z.zeitKurz() == null ? "" : z.zeitKurz(), z.titel())).toList();
    }

    /** Die Inhalte des Widgets in der gespeicherten Reihenfolge. */
    public List<WidgetRegeln.Eintrag> inhalte() {
        return WidgetRegeln.lesen(einstellungen.datenLesen(null, INHALTE).orElse(null));
    }

    @Transactional
    public void inhalteSetzen(List<WidgetRegeln.Eintrag> liste) {
        einstellungen.datenSetzen(null, INHALTE, WidgetRegeln.schreiben(liste));
    }

    public double[] position() {
        return WidgetRegeln.position(einstellungen.datenLesen(null, POSITION).orElse(null));
    }

    @Transactional
    public void positionSetzen(double x, double y) {
        einstellungen.datenSetzen(null, POSITION, WidgetRegeln.position(x, y));
    }
}
