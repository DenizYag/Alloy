package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Wunsch;
import de.studienplaner.model.WunschPreis;
import de.studienplaner.repository.WunschPreisRepository;
import de.studienplaner.repository.WunschRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Runde 9 (6W): die Wishlist (Lifestyle › Finanzen › Wishlist): Artikel anlegen, ändern, löschen; Preise eintragen oder (nur mit Option
 * „Preise abrufen“, Standard aus) von der Shop-Seite lesen; Sparrate je Artikel ({@link WunschRechnung}) und Prognose ({@link PreisPrognose});
 * auf Wunsch eine Aufgabe im Kalender. Beim Abruf geht nur die Adresse des Artikels ins Netz, keine persönlichen Daten.
 */
@Service
@Transactional
public class WunschService {

    /** Eine Zeile der Liste: Artikel, sein Plan und (wenn Preise da sind) die Prognose. */
    public record Zeile(Long id, String name, String link, BigDecimal preis, BigDecimal wunschpreis, LocalDate kaufdatum, BigDecimal gespart,
                        WunschRechnung.Plan plan, Optional<PreisPrognose.Ergebnis> prognose, List<PreisPrognose.Punkt> verlauf) { }

    private final WunschRepository wuensche;
    private final WunschPreisRepository preise;
    private final LebenService leben;
    private final KalenderService kalender;
    private final EinstellungService einstellungen;

    public WunschService(WunschRepository wuensche, WunschPreisRepository preise, LebenService leben, KalenderService kalender,
                         EinstellungService einstellungen) {
        this.wuensche = wuensche;
        this.preise = preise;
        this.leben = leben;
        this.kalender = kalender;
        this.einstellungen = einstellungen;
    }

    /** Was je Monat frei ist: übrig im Schnitt der letzten 3 vollen Monate (alle Konten) minus die Raten der Sparpläne. */
    @Transactional(readOnly = true)
    public BigDecimal freiJeMonat(Long profilId) {
        FinanzMuster.Schnitt s = FinanzMuster.schnitt(leben.buchungen(profilId), YearMonth.from(leben.heute()), 3);
        double sparraten = leben.plaene(profilId, LebenService.SPARPLAN).stream().mapToDouble(LebenService.PlanZeile::monatlich).sum();
        return s.saldo().subtract(BigDecimal.valueOf(sparraten)).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public List<Zeile> liste(Long profilId) {
        List<Wunsch> alle = wuensche.findByStudiengangId(profilId).stream()
                .sorted(Comparator.comparing(w -> w.getReihenfolge() == null ? Integer.MAX_VALUE : w.getReihenfolge())).toList();
        List<WunschRechnung.Plan> plaene = WunschRechnung.planen(alle.stream().map(w -> new WunschRechnung.Artikel(w.getId(), w.getName(),
                aktuellerPreis(w), w.getGespart(), w.getKaufdatum())).toList(), freiJeMonat(profilId), leben.heute());
        return alle.stream().map(w -> {
            List<PreisPrognose.Punkt> verlauf = verlauf(w.getId());
            return new Zeile(w.getId(), w.getName(), w.getLink(), aktuellerPreis(w), w.getWunschpreis(), w.getKaufdatum(), w.getGespart(),
                    plaene.stream().filter(p -> p.id().equals(w.getId())).findFirst().orElseThrow(),
                    PreisPrognose.rechnen(verlauf, w.getWunschpreis(), leben.heute()), verlauf);
        }).toList();
    }

    private BigDecimal aktuellerPreis(Wunsch w) {
        return preise.findByWunschId(w.getId()).stream().max(Comparator.comparing(WunschPreis::getDatum).thenComparing(WunschPreis::getId))
                .map(WunschPreis::getPreis).orElse(w.getPreis());
    }

    private List<PreisPrognose.Punkt> verlauf(Long wunschId) {
        return preise.findByWunschId(wunschId).stream().sorted(Comparator.comparing(WunschPreis::getDatum))
                .map(p -> new PreisPrognose.Punkt(p.getDatum(), p.getPreis())).toList();
    }

    /** Legt einen Artikel an oder ändert ihn ({@code id} null = neu). Der Preis wird auch der erste Punkt im Verlauf. */
    public Long speichern(Long profilId, Long id, String name, BigDecimal preis, String link, BigDecimal wunschpreis, LocalDate kaufdatum,
                          BigDecimal gespart) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty() || n.length() > 80) {
            throw new IllegalArgumentException("Gib dem Artikel einen Namen (höchstens 80 Zeichen).");
        }
        if (preis == null || preis.signum() <= 0 || preis.compareTo(BigDecimal.valueOf(1_000_000)) > 0) {
            throw new IllegalArgumentException("Der Preis liegt über 0 und höchstens bei 1.000.000 €.");
        }
        if (wunschpreis != null && (wunschpreis.signum() <= 0 || wunschpreis.compareTo(preis) > 0)) {
            throw new IllegalArgumentException("Der Wunschpreis liegt über 0 und höchstens beim Preis.");
        }
        if (gespart != null && (gespart.signum() < 0 || gespart.compareTo(preis) > 0)) {
            throw new IllegalArgumentException("Schon gespart: zwischen 0 und dem Preis.");
        }
        if (kaufdatum != null && kaufdatum.isBefore(leben.heute())) {
            throw new IllegalArgumentException("Das Kaufdatum liegt in der Vergangenheit.");
        }
        String l = link == null || link.isBlank() ? null : link.strip();
        if (l != null && (!l.matches("(?i)https?://\\S+") || l.length() > 500)) {
            throw new IllegalArgumentException("Der Link beginnt mit http:// oder https://.");
        }
        Wunsch w = id == null ? new Wunsch(profilId) : eigener(profilId, id);
        boolean neu = id == null;
        w.setName(n);
        w.setPreis(preis.setScale(2, RoundingMode.HALF_UP));
        w.setLink(l);
        w.setWunschpreis(wunschpreis);
        w.setKaufdatum(kaufdatum);
        w.setGespart(gespart);
        if (neu) {
            w.setReihenfolge(wuensche.findByStudiengangId(profilId).size());
        }
        Wunsch g = wuensche.save(w);
        if (neu) {
            preise.save(new WunschPreis(profilId, g.getId(), leben.heute(), g.getPreis(), WunschPreis.HAND));
        }
        return g.getId();
    }

    public void loeschen(Long profilId, Long id) {
        Wunsch w = eigener(profilId, id);
        preise.deleteByWunschId(w.getId());
        wuensche.delete(w);
    }

    /** Ein Preis von Hand (heute); ein Preis vom selben Tag wird ersetzt. */
    public void preisEintragen(Long profilId, Long id, BigDecimal preis, LocalDate tag, String quelle) {
        Wunsch w = eigener(profilId, id);
        if (preis == null || preis.signum() <= 0) {
            throw new IllegalArgumentException("Der Preis liegt über 0.");
        }
        Optional<WunschPreis> gleich = preise.findByWunschId(w.getId()).stream().filter(p -> p.getDatum().equals(tag)).findFirst();
        if (gleich.isPresent()) {
            gleich.get().setPreis(preis.setScale(2, RoundingMode.HALF_UP));
        } else {
            preise.save(new WunschPreis(profilId, w.getId(), tag, preis.setScale(2, RoundingMode.HALF_UP), quelle));
        }
    }

    /** Ist „Preise abrufen“ an (Einstellungen › Allgemein)? Standard aus: ohne die Option geht die App nie ins Netz. */
    @Transactional(readOnly = true)
    public boolean abrufErlaubt(Long profilId) {
        return einstellungen.wert(profilId, Option.PREISE_ABRUFEN) == 1;
    }

    /**
     * Liest den Preis von der Seite des Artikels (nur mit Option, nur http/https, 10 s Zeitlimit) und trägt ihn für heute ein.
     *
     * @return der Preis; leer, wenn die Seite keinen lesbaren Preis hat oder nicht erreichbar ist (dann Preis von Hand eintragen)
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public Optional<BigDecimal> preisAbrufen(Long profilId, Long id) {
        Wunsch w = eigener(profilId, id);
        if (!abrufErlaubt(profilId) || w.getLink() == null) {
            return Optional.empty();
        }
        Optional<BigDecimal> preis;
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpRequest anfrage = HttpRequest.newBuilder(URI.create(w.getLink())).timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)").header("Accept-Language", "de-DE,de").GET().build();
            HttpResponse<String> antwort = client.send(anfrage, HttpResponse.BodyHandlers.ofString());
            preis = antwort.statusCode() == 200 ? PreisLeser.preis(antwort.body()) : Optional.empty();
        } catch (java.io.IOException | IllegalArgumentException nichtErreichbar) {
            preis = Optional.empty();
        } catch (InterruptedException unterbrochen) {
            Thread.currentThread().interrupt();
            preis = Optional.empty();
        }
        preis.ifPresent(p -> preisEintragen(profilId, id, p, leben.heute(), WunschPreis.ABRUF));
        return preis;
    }

    /** Eine Aufgabe im Kalender „Kaufen: Name“ am Kaufdatum (sonst heute), nur auf Klick. */
    public void alsAufgabe(Long profilId, Long id) {
        Wunsch w = eigener(profilId, id);
        LocalDate tag = w.getKaufdatum() == null || w.getKaufdatum().isBefore(leben.heute()) ? leben.heute() : w.getKaufdatum();
        kalender.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.SONSTIGE_FRIST, "Kaufen: " + w.getName(), null, null, null, null, null,
                null, null, null, null, null, null, null, tag, LocalTime.of(18, 0), null), false);
    }

    private Wunsch eigener(Long profilId, Long id) {
        Wunsch w = wuensche.findById(id).orElseThrow(() -> new IllegalArgumentException("Den Artikel gibt es nicht mehr."));
        if (!w.getStudiengangId().equals(profilId)) {
            throw new IllegalArgumentException("Den Artikel gibt es nicht mehr.");
        }
        return w;
    }
}
