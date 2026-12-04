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
                        WunschRechnung.Plan plan, Optional<PreisPrognose.Ergebnis> prognose, List<PreisPrognose.Punkt> verlauf,
                        boolean wirdGelesen, String abrufStatus, java.time.LocalDateTime abrufZeit, BigDecimal seitWoche) {

        /** Runde 10: der sichtbare Stand des Abrufs (nie die Adresse, nie Werte). */
        public String abrufText() {
            if (wirdGelesen) {
                return Sprache.t("Wird gelesen", "Being read");
            }
            if (abrufStatus == null) {
                return link == null ? "" : Sprache.t("Wird bald gelesen", "Will be read soon");
            }
            return switch (abrufStatus) {
                case OK -> Sprache.t("Zuletzt gelesen am ", "Last read on ") + java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy").format(abrufZeit);
                case KEIN_PREIS -> Sprache.t("Auf der Seite steht gerade kein Preis (z. B. nicht lieferbar). Wird morgen erneut versucht.",
                        "The page shows no price right now (e.g. not in stock). Will be tried again tomorrow.");
                case GESPERRT -> Sprache.t("Der Shop erlaubt Programmen nicht, diese Seite zu lesen (robots.txt). Trag den Preis von Hand ein.",
                        "The shop does not allow programs to read this page (robots.txt). Enter the price by hand.");
                case ROBOTERSPERRE -> Sprache.t("Der Shop lehnt den automatischen Abruf ab (Roboter-Prüfung). Die App umgeht das nicht: "
                        + "trag den Preis von Hand ein.",
                        "The shop rejects automatic access (bot check). The app does not bypass this: "
                        + "enter the price by hand.");
                default -> Sprache.t("Seite nicht erreichbar, wird morgen erneut versucht.", "Page not reachable, will be tried again tomorrow.");
            };
        }
    }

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
        return s.saldo().add(leben.zusatzEinnahmen(profilId)).subtract(BigDecimal.valueOf(sparraten)).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public List<Zeile> liste(Long profilId) {
        List<Wunsch> alle = wuensche.findByStudiengangId(profilId).stream()
                .sorted(Comparator.comparing(w -> w.getReihenfolge() == null ? Integer.MAX_VALUE : w.getReihenfolge())).toList();
        // Runde 10: ohne eigenes Kaufdatum zählt der Tag aus der Prognose (Trend oder bekannte Rabattzeit); Artikel ohne Preis fehlen im Plan
        List<WunschRechnung.Plan> plaene = WunschRechnung.planen(alle.stream().filter(w -> aktuellerPreis(w) != null)
                .map(w -> new WunschRechnung.Artikel(w.getId(), w.getName(), aktuellerPreis(w), w.getGespart(), w.getKaufdatum() != null
                        ? w.getKaufdatum() : PreisPrognose.rechnen(verlauf(w.getId()), w.getWunschpreis(), leben.heute())
                        .flatMap(PreisPrognose.Ergebnis::sparenBis).orElse(null))).toList(), freiJeMonat(profilId), leben.heute());
        return alle.stream().map(w -> {
            List<PreisPrognose.Punkt> verlauf = verlauf(w.getId());
            return new Zeile(w.getId(), w.getName(), w.getLink(), aktuellerPreis(w), w.getWunschpreis(), w.getKaufdatum(), w.getGespart(),
                    plaene.stream().filter(p -> p.id().equals(w.getId())).findFirst().orElse(null),
                    PreisPrognose.rechnen(verlauf, w.getWunschpreis(), leben.heute()), verlauf, laufend.contains(w.getId()), w.getAbrufStatus(),
                    w.getAbrufZeit(), seitWoche(verlauf));
        }).toList();
    }

    private BigDecimal aktuellerPreis(Wunsch w) {
        return preise.findByWunschId(w.getId()).stream().max(Comparator.comparing(WunschPreis::getDatum).thenComparing(WunschPreis::getId))
                .map(WunschPreis::getPreis).orElse(w.getPreis());
    }

    /** Änderung gegenüber dem Preis von vor einer Woche (▲/▼); null, wenn es keinen so alten Preis gibt. */
    private BigDecimal seitWoche(List<PreisPrognose.Punkt> verlauf) {
        if (verlauf.isEmpty()) {
            return null;
        }
        LocalDate grenze = leben.heute().minusDays(7);
        return verlauf.stream().filter(p -> !p.datum().isAfter(grenze)).reduce((a, b) -> b)
                .map(alt -> verlauf.get(verlauf.size() - 1).preis().subtract(alt.preis())).orElse(null);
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
            throw new IllegalArgumentException(Sprache.t("Gib dem Artikel einen Namen (höchstens 80 Zeichen).", "Give the item a name (at most 80 characters)."));
        }
        if (preis == null || preis.signum() <= 0 || preis.compareTo(BigDecimal.valueOf(1_000_000)) > 0) {
            throw new IllegalArgumentException(Sprache.t("Der Preis liegt über 0 und höchstens bei 1.000.000 €.", "The price is above 0 and at most €1,000,000."));
        }
        if (wunschpreis != null && (wunschpreis.signum() <= 0 || wunschpreis.compareTo(preis) > 0)) {
            throw new IllegalArgumentException(Sprache.t("Der Wunschpreis liegt über 0 und höchstens beim Preis.", "The target price is above 0 and at most the price."));
        }
        if (gespart != null && (gespart.signum() < 0 || gespart.compareTo(preis) > 0)) {
            throw new IllegalArgumentException(Sprache.t("Schon gespart: zwischen 0 und dem Preis.", "Already saved: between 0 and the price."));
        }
        if (kaufdatum != null && kaufdatum.isBefore(leben.heute())) {
            throw new IllegalArgumentException(Sprache.t("Das Kaufdatum liegt in der Vergangenheit.", "The purchase date is in the past."));
        }
        String l = link == null || link.isBlank() ? null : link.strip();
        if (l != null && (!l.matches("(?i)https?://\\S+") || l.length() > 500)) {
            throw new IllegalArgumentException(Sprache.t("Der Link beginnt mit http:// oder https://.", "The link starts with http:// or https://."));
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
            throw new IllegalArgumentException(Sprache.t("Der Preis liegt über 0.", "The price is above 0."));
        }
        Optional<WunschPreis> gleich = preise.findByWunschId(w.getId()).stream().filter(p -> p.getDatum().equals(tag)).findFirst();
        if (gleich.isPresent()) {
            // Runde 10: ausdrücklich speichern (ohne Transaktion, z. B. aus dem Abruf, ging die Änderung sonst verloren)
            gleich.get().setPreis(preis.setScale(2, RoundingMode.HALF_UP));
            gleich.get().setQuelle(quelle);
            preise.save(gleich.get());
        } else {
            preise.save(new WunschPreis(profilId, w.getId(), tag, preis.setScale(2, RoundingMode.HALF_UP), quelle));
        }
    }

    /** Ein Preis von Hand für heute, auch so von der Shop-Seite kopiert („47,99 €“, „1.299,00“). */
    public void preisVonHand(Long profilId, Long id, String eingabe) {
        BigDecimal preis = PreisLeser.zahl(eingabe == null ? "" : eingabe)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Gib den Preis als Zahl ein, z. B. 47,99.", "Enter the price as a number, e.g. 47.99.")));
        preisEintragen(profilId, id, preis, leben.heute(), WunschPreis.HAND);
    }

    /** Ist „Preise abrufen“ an (Einstellungen › Allgemein)? Standard aus: ohne die Option geht die App nie ins Netz. */
    @Transactional(readOnly = true)
    public boolean abrufErlaubt(Long profilId) {
        return einstellungen.wert(profilId, Option.PREISE_ABRUFEN) == 1;
    }

    // ---------------------------------------------------------------- Runde 10 (Teil 5): automatisch aus dem Link

    /** Ehrliche Kennung beim Abruf (kein Browser-Name, keine persönlichen Daten). */
    public static final String KENNUNG = "Studienplaner-Wishlist/1.0 (privat, höchstens ein Abruf je Artikel und Tag)";
    static final String OK = "OK";
    static final String KEIN_PREIS = "KEIN_PREIS";
    static final String GESPERRT = "GESPERRT";
    static final String NICHT_ERREICHBAR = "NICHT_ERREICHBAR";
    /** Der Shop zeigt eine Roboter-Prüfung (CAPTCHA) oder lehnt mit 403/429/503 ab; wird nie umgangen. */
    static final String ROBOTERSPERRE = "ROBOTERSPERRE";
    /** Pause zwischen zwei Artikeln beim täglichen Abruf. */
    static long pauseMs = 3000;

    /** Lädt eine Seite; leer, wenn sie nicht geladen werden darf oder kann (dann mit Grund). Im Test ersetzbar (nie Internet in Tests). */
    public interface Seitenlader {
        Geladen laden(URI adresse);
    }

    /** Die Seite oder (ohne Seite) der Grund: GESPERRT, ROBOTERSPERRE oder NICHT_ERREICHBAR. */
    public record Geladen(Optional<String> seite, String grund) {
        static Geladen seite(String html) {
            return new Geladen(Optional.of(html), null);
        }

        static Geladen nicht(String grund) {
            return new Geladen(Optional.empty(), grund);
        }
    }

    private Seitenlader seitenlader = WunschService::ehrlichLaden;
    /** Artikel, die gerade gelesen werden (eine Sperre für Klick und täglichen Abruf). */
    private final java.util.Set<Long> laufend = java.util.concurrent.ConcurrentHashMap.newKeySet();

    void seitenladerSetzen(Seitenlader lader) {
        this.seitenlader = lader;
    }

    /**
     * Nur die Seite, die der Nutzer eingefügt hat; robots.txt wird beachtet, auch für jedes Ziel einer Weiterleitung (Kurzlinks wie amzn.eu),
     * 10 s Zeitlimit, höchstens 4 MB entpackt, keine Umgehung von Sperren. Shops schicken gzip auch ungefragt (Amazon über HTTP/2).
     */
    static Geladen ehrlichLaden(URI adresse) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
            URI ziel = adresse;
            for (int sprung = 0; sprung <= 5; sprung++) {
                String sperre = robotsSperre(client, ziel);
                if (sperre != null) {
                    return Geladen.nicht(sperre);
                }
                HttpResponse<java.io.InputStream> antwort = client.send(anfrage(ziel), HttpResponse.BodyHandlers.ofInputStream());
                try (java.io.InputStream in = antwort.body()) {
                    int code = antwort.statusCode();
                    Optional<String> weiter = antwort.headers().firstValue("location");
                    if (code >= 300 && code < 400 && weiter.isPresent()) {
                        ziel = ziel.resolve(weiter.get());
                        continue;
                    }
                    if (code == 403 || code == 429 || code == 503) {
                        return Geladen.nicht(ROBOTERSPERRE);
                    }
                    String packung = antwort.headers().firstValue("content-encoding").orElse("identity").strip().toLowerCase(java.util.Locale.ROOT);
                    if (code != 200 || !packung.equals("gzip") && !packung.equals("identity")) {
                        return Geladen.nicht(NICHT_ERREICHBAR);
                    }
                    java.io.InputStream text = packung.equals("gzip") ? new java.util.zip.GZIPInputStream(in) : in;
                    byte[] daten = text.readNBytes(4 * 1024 * 1024); // große Shop-Seiten sind über 2 MB; Grenze gilt entpackt
                    return Geladen.seite(new String(daten, java.nio.charset.StandardCharsets.UTF_8));
                }
            }
            return Geladen.nicht(NICHT_ERREICHBAR); // zu viele Weiterleitungen
        } catch (java.io.IOException | IllegalArgumentException nichtErreichbar) {
            return Geladen.nicht(NICHT_ERREICHBAR);
        } catch (InterruptedException unterbrochen) {
            Thread.currentThread().interrupt();
            return Geladen.nicht(NICHT_ERREICHBAR);
        }
    }

    /** null = erlaubt; sonst der Grund (robots.txt verbietet den Pfad, oder Server-Fehler bei robots.txt: nach RFC 9309 nichts laden). */
    private static String robotsSperre(HttpClient client, URI ziel) throws java.io.IOException, InterruptedException {
        HttpResponse<String> r = client.send(anfrage(ziel.resolve("/robots.txt")), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() >= 500) {
            return NICHT_ERREICHBAR;
        }
        String pfad = ziel.getRawPath() + (ziel.getRawQuery() == null ? "" : "?" + ziel.getRawQuery());
        boolean erlaubt = r.statusCode() != 200 || RobotsRegeln.erlaubt(r.body(), pfad.isEmpty() ? "/" : pfad, KENNUNG);
        return erlaubt ? null : GESPERRT;
    }

    private static HttpRequest anfrage(URI adresse) {
        return HttpRequest.newBuilder(adresse).timeout(Duration.ofSeconds(10)).header("User-Agent", KENNUNG)
                .header("Accept-Language", "de-DE,de").header("Accept", "text/html").header("Accept-Encoding", "gzip").GET().build();
    }

    /** Ein Artikel nur aus dem Link: Name erst die Adresse (vorläufig), Name und Preis kommen im Hintergrund ({@link #preisAbrufen}). */
    public Long anlegen(Long profilId, String link) {
        String l = link == null ? "" : link.strip();
        if (!l.matches("(?i)https?://\\S+") || l.length() > 500) {
            throw new IllegalArgumentException(Sprache.t("Füg einen Link ein, der mit http:// oder https:// beginnt.", "Paste a link that starts with http:// or https://."));
        }
        Wunsch w = new Wunsch(profilId);
        String host = URI.create(l.replace(" ", "%20")).getHost();
        w.setName(host == null || host.isBlank() ? Sprache.t("Neuer Artikel", "New item") : host.length() > 80 ? host.substring(0, 80) : host);
        w.setNameVorlaeufig(true);
        w.setLink(l);
        w.setReihenfolge(wuensche.findByStudiengangId(profilId).size());
        return wuensche.save(w).getId();
    }

    /** Von Hand geändert ist nur der Name; leer = der gelesene bleibt. */
    public void umbenennen(Long profilId, Long id, String name) {
        Wunsch w = eigener(profilId, id);
        String n = name == null ? "" : name.strip();
        if (n.isEmpty()) {
            return;
        }
        if (n.length() > 80) {
            throw new IllegalArgumentException(Sprache.t("Der Name hat höchstens 80 Zeichen.", "The name has at most 80 characters."));
        }
        w.setName(n);
        w.setNameVorlaeufig(false);
        wuensche.save(w);
    }

    /**
     * Liest Name und Preis von der Seite des Artikels (nur mit Option, höchstens einmal am Tag je Artikel) und trägt den Preis für heute ein.
     * Läuft im Hintergrund (nie im FX-Thread). Links und Preise werden nie geloggt.
     *
     * @return der Preis; leer, wenn die Seite keinen lesbaren Preis hat, gesperrt ist oder nicht erreichbar
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public Optional<BigDecimal> preisAbrufen(Long profilId, Long id) {
        Wunsch w = eigener(profilId, id);
        if (!abrufErlaubt(profilId) || w.getLink() == null || !laufend.add(id)) {
            return Optional.empty();
        }
        try {
            Geladen geladen = seitenlader.laden(URI.create(w.getLink().replace(" ", "%20")));
            Optional<String> seite = geladen.seite();
            PreisLeser.Gelesen g = seite.map(PreisLeser::lesen).orElse(new PreisLeser.Gelesen(Optional.empty(), Optional.empty()));
            Wunsch frisch = eigener(profilId, id);
            frisch.setAbrufTag(leben.heute());
            frisch.setAbrufStatus(seite.isEmpty() ? geladen.grund() : g.preis().isPresent() ? OK
                    : PreisLeser.roboterPruefung(seite.get()) ? ROBOTERSPERRE : KEIN_PREIS);
            if (g.preis().isPresent()) {
                frisch.setAbrufZeit(leben.jetzt());
            }
            if (frisch.isNameVorlaeufig() && g.name().isPresent()) {
                frisch.setName(g.name().get());
                frisch.setNameVorlaeufig(false);
            }
            wuensche.save(frisch);
            g.preis().ifPresent(p -> preisEintragen(profilId, id, p, leben.heute(), WunschPreis.ABRUF));
            return g.preis();
        } finally {
            laufend.remove(id);
        }
    }

    /** Der tägliche Lauf: jeder Artikel mit Link, der heute noch nicht versucht wurde (alle Profile, die Option ist global), mit Pausen. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public int abrufFaellige() {
        if (einstellungen.global(Option.PREISE_ABRUFEN) != 1) {
            return 0;
        }
        int n = 0;
        for (Wunsch w : wuensche.findAll()) {
            if (w.getLink() == null || leben.heute().equals(w.getAbrufTag())) {
                continue;
            }
            if (n > 0 && pauseMs > 0) {
                try {
                    Thread.sleep(pauseMs);
                } catch (InterruptedException beendet) {
                    Thread.currentThread().interrupt();
                    return n;
                }
            }
            preisAbrufen(w.getStudiengangId(), w.getId());
            n++;
        }
        return n;
    }

    /**
     * Runde 10 (Prüfung 22.11.): „Aktualisieren“: alle Artikel des Profils mit Link sofort neu lesen (auch wenn sie heute schon dran waren),
     * mit kurzer Pause dazwischen. @return wie viele Preise gelesen wurden
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public int alleAbrufen(Long profilId) {
        int gelesen = 0;
        boolean erster = true;
        for (Wunsch w : wuensche.findByStudiengangId(profilId)) {
            if (w.getLink() == null) {
                continue;
            }
            if (!erster && pauseMs > 0) {
                try {
                    Thread.sleep(Math.min(pauseMs, 1000));
                } catch (InterruptedException beendet) {
                    Thread.currentThread().interrupt();
                    return gelesen;
                }
            }
            erster = false;
            if (preisAbrufen(profilId, w.getId()).isPresent()) {
                gelesen++;
            }
        }
        return gelesen;
    }

    /** Wann zuletzt ein Preis gelesen wurde (über alle Artikel des Profils); leer = noch nie. */
    @Transactional(readOnly = true)
    public Optional<java.time.LocalDateTime> zuletztAbgerufen(Long profilId) {
        return wuensche.findByStudiengangId(profilId).stream().map(Wunsch::getAbrufZeit).filter(java.util.Objects::nonNull)
                .max(java.util.Comparator.naturalOrder());
    }

    /** Eine Aufgabe im Kalender „Kaufen: Name“ am Kaufdatum (sonst heute), nur auf Klick. */
    public void alsAufgabe(Long profilId, Long id) {
        Wunsch w = eigener(profilId, id);
        LocalDate tag = w.getKaufdatum() == null || w.getKaufdatum().isBefore(leben.heute()) ? leben.heute() : w.getKaufdatum();
        kalender.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.SONSTIGE_FRIST, Sprache.t("Kaufen: ", "Buy: ") + w.getName(), null, null, null, null, null,
                null, null, null, null, null, null, null, tag, LocalTime.of(18, 0), null), false);
    }

    private Wunsch eigener(Long profilId, Long id) {
        Wunsch w = wuensche.findById(id).orElseThrow(() -> new IllegalArgumentException(Sprache.t("Den Artikel gibt es nicht mehr.", "The item no longer exists.")));
        if (!w.getStudiengangId().equals(profilId)) {
            throw new IllegalArgumentException(Sprache.t("Den Artikel gibt es nicht mehr.", "The item no longer exists."));
        }
        return w;
    }
}
