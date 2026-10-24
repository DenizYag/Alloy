package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.ImportSitzung.Schritt;
import de.studienplaner.service.ImportSitzung.Stand;
import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Sitzung des Imports: Erreichbarkeit der Schritte, Ungültigwerden der Vorschau, Erhalt der Auswahl, Neubeginn. Alles erfunden. */
class ImportSitzungTest {

    private static Modul km(String kuerzel, String titel, String cp, boolean bestanden) {
        return new Modul(kuerzel, titel, false, cp == null ? null : new BigDecimal(cp), null, false, bestanden ? "Bestanden" : "Offen", 5);
    }

    private static HandbuchModul hm(String kuerzel, String titel) {
        return new HandbuchModul(kuerzel, titel, HandbuchModul.Typ.PFLICHT, null, new BigDecimal("6"), null, 56, 124, "Keine", List.of(),
                false, null, null, 90, null, null, null, Semesterlage.WINTER, false,
                Map.of(de.studienplaner.model.ModulFeld.SEMESTERLAGE, de.studienplaner.model.Herkunft.PDF), 3);
    }

    private static LeistungskontoErgebnis konto(boolean mitZweitem) {
        List<Bereich> bereiche = new ArrayList<>();
        bereiche.add(new Bereich("Grundlagen Pflicht", new BigDecimal("12"), null, "Offen",
                List.of(km("QQ-A", "Alpha", "6", true), km("QQ-B", "Beta", null, false)), 2));
        if (mitZweitem) {
            bereiche.add(new Bereich("Vertiefung", new BigDecimal("6"), null, "Offen", List.of(km("QQ-C", "Gamma", null, false)), 2));
        }
        return new LeistungskontoErgebnis("Beispielkunde", bereiche, null, new BigDecimal("18"), null, List.of());
    }

    private static HandbuchErgebnis handbuch(String... kuerzel) {
        List<HandbuchModul> module = new ArrayList<>();
        for (String k : kuerzel) {
            module.add(hm(k, "Titel " + k));
        }
        return new HandbuchErgebnis("Bachelor Beispielkunde", "01.01.2030", true, module, List.of());
    }

    private static ProfilEingabe profil() {
        return new ProfilEingabe("Mein Studium", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null);
    }

    private static ImportVorschau vorschau(boolean mitZweitem, String... handbuchKuerzel) {
        return ImportVorschau.erstellen(konto(mitZweitem), handbuch(handbuchKuerzel));
    }

    private static void fertig(ImportSitzung s) {
        s.handbuch(true, Stand.FERTIG, handbuch("QQ-A"));
    }

    @Test
    void amAnfangIstNurDasHandbuchErreichbarMitGrundFuerDieAnderen() {
        ImportSitzung s = new ImportSitzung();

        assertThat(s.aktuell()).isEqualTo(Schritt.HANDBUCH);
        assertThat(s.erreichbar(Schritt.HANDBUCH)).isTrue();
        for (Schritt schritt : List.of(Schritt.KONTO, Schritt.ZIEL, Schritt.VORSCHAU)) {
            assertThat(s.erreichbar(schritt)).isFalse();
            assertThat(s.sperrGrund(schritt)).isEqualTo("Zuerst das Modulhandbuch einlesen.");
        }
        assertThat(s.wechseln(Schritt.KONTO)).isFalse();
        assertThat(s.aktuell()).isEqualTo(Schritt.HANDBUCH);
    }

    @Test
    void mitFertigemHandbuchSindKontoUndZielErreichbarDieVorschauErstMitGueltigemZiel() {
        ImportSitzung s = new ImportSitzung();
        fertig(s);

        assertThat(s.erreichbar(Schritt.KONTO)).isTrue();
        assertThat(s.erreichbar(Schritt.ZIEL)).as("das Konto ist freiwillig").isTrue();
        assertThat(s.erreichbar(Schritt.VORSCHAU)).isFalse();
        assertThat(s.sperrGrund(Schritt.VORSCHAU)).isEqualTo(ImportText.SPERRE_ZIEL);

        s.profil(profil());
        assertThat(s.erreichbar(Schritt.VORSCHAU)).isTrue();
        assertThat(s.wechseln(Schritt.VORSCHAU)).isTrue();
        assertThat(s.aktuell()).isEqualTo(Schritt.VORSCHAU);
        assertThat(s.besucht(Schritt.VORSCHAU)).isTrue();
    }

    @Test
    void einLesendesOderFehlerhaftesKontoSperrtZielUndVorschauEinLeeresNicht() {
        ImportSitzung s = new ImportSitzung();
        fertig(s);
        s.profil(profil());

        s.konto(true, Stand.LAEDT, null);
        assertThat(s.sperrGrund(Schritt.ZIEL)).isEqualTo(ImportText.KONTO_LIEST_GRUND);
        assertThat(s.erreichbar(Schritt.VORSCHAU)).isFalse();
        assertThat(s.erreichbar(Schritt.KONTO)).isTrue();

        s.konto(true, Stand.FEHLER, null);
        assertThat(s.sperrGrund(Schritt.ZIEL)).isEqualTo(ImportText.KONTO_FEHLER_GRUND);

        s.konto(false, Stand.OFFEN, null);
        assertThat(s.erreichbar(Schritt.ZIEL)).isTrue();
        s.konto(true, Stand.FERTIG, konto(false));
        assertThat(s.erreichbar(Schritt.VORSCHAU)).isTrue();
        assertThat(s.fertig(Schritt.KONTO)).isTrue();
    }

    @Test
    void einLesendesOderFehlerhaftesHandbuchSperrtAlleFolgenden() {
        ImportSitzung s = new ImportSitzung();
        s.handbuch(true, Stand.LAEDT, null);
        assertThat(s.sperrGrund(Schritt.KONTO)).isEqualTo(ImportText.HANDBUCH_LIEST_GRUND);
        s.handbuch(true, Stand.FEHLER, null);
        assertThat(s.sperrGrund(Schritt.ZIEL)).isEqualTo(ImportText.HANDBUCH_FEHLER_GRUND);
    }

    @Test
    void eineAenderungImFrueherenSchrittMachtDieVorschauUngueltigGleicheDatenNicht() {
        ImportSitzung s = new ImportSitzung();
        HandbuchErgebnis h = handbuch("QQ-A", "QQ-B");
        LeistungskontoErgebnis k = konto(false);
        s.handbuch(true, Stand.FERTIG, h);
        s.konto(true, Stand.FERTIG, k);
        s.vorschau(ImportVorschau.erstellen(k, h));
        assertThat(s.vorschau()).isNotNull();

        // dasselbe Ergebnis noch einmal gemeldet: nichts wird ungültig
        s.handbuch(true, Stand.FERTIG, h);
        s.konto(true, Stand.FERTIG, k);
        assertThat(s.vorschau()).isNotNull();

        s.konto(true, Stand.FERTIG, konto(true));
        assertThat(s.vorschau()).as("Konto geändert: Vorschau neu").isNull();

        s.vorschau(ImportVorschau.erstellen(konto(true), h));
        s.handbuch(true, Stand.FERTIG, handbuch("QQ-A"));
        assertThat(s.vorschau()).as("Handbuch geändert: Vorschau neu").isNull();
    }

    @Test
    void dieAuswahlBleibtSolangeDerSchluesselExistiertSonstVerfaelltSieStill() {
        ImportSitzung s = new ImportSitzung();
        ImportVorschau erste = vorschau(true, "QQ-A", "QQ-B", "QQ-C");
        s.vorschau(erste);
        ImportAuswahl a = s.auswahl();
        int vertiefung = erste.bereiche().stream().filter(b -> b.name().equals("Vertiefung")).findFirst().orElseThrow().index();
        int grundlagen = erste.bereiche().stream().filter(b -> b.name().equals("Grundlagen Pflicht")).findFirst().orElseThrow().index();
        int modulC = erste.module().stream().filter(m -> "QQ-C".equals(m.kuerzel())).findFirst().orElseThrow().id();
        int modulB = erste.module().stream().filter(m -> "QQ-B".equals(m.kuerzel())).findFirst().orElseThrow().id();
        a.bereichWaehlen(vertiefung, false);
        a.modulWaehlen(modulC, false);
        a.modulWaehlen(modulB, false);
        a.farbeSetzen(grundlagen, BereichsFarbe.ROSA);
        a.wertungSetzen(grundlagen, Wertung.VIERFACH);
        a.ergebnisseUebernehmen(false);

        // Das Konto wird geändert: Der Bereich "Vertiefung" und das Modul QQ-C gibt es nicht mehr.
        ImportVorschau zweite = vorschau(false, "QQ-A", "QQ-B");
        s.vorschau(zweite);

        int grundlagenNeu = zweite.bereiche().stream().filter(b -> b.name().equals("Grundlagen Pflicht")).findFirst().orElseThrow().index();
        int modulBNeu = zweite.module().stream().filter(m -> "QQ-B".equals(m.kuerzel())).findFirst().orElseThrow().id();
        int modulANeu = zweite.module().stream().filter(m -> "QQ-A".equals(m.kuerzel())).findFirst().orElseThrow().id();
        ImportAuswahl neu = s.auswahl();
        assertThat(neu).isNotSameAs(a);
        assertThat(neu.farbe(grundlagenNeu, BereichsFarbe.BLAU)).isEqualTo(BereichsFarbe.ROSA);
        assertThat(neu.wertung(grundlagenNeu, Wertung.NORMAL)).isEqualTo(Wertung.VIERFACH);
        assertThat(neu.modulGewaehlt(modulBNeu)).as("abgewählt bleibt abgewählt").isFalse();
        assertThat(neu.modulGewaehlt(modulANeu)).isTrue();
        assertThat(neu.ergebnisseUebernehmen()).isFalse();
        assertThat(neu.bereichGewaehlt(grundlagenNeu)).isTrue();
        // der verfallene Eintrag (Bereich "Vertiefung") wirkt nirgends: alle Bereiche und Module der neuen Vorschau sind gewählt, bis
        // auf das abgewählte QQ-B
        assertThat(zweite.bereiche()).allMatch(b -> neu.bereichGewaehlt(b.index()));
        assertThat(zweite.module().stream().filter(m -> !neu.modulGewaehlt(m.id())).map(ImportVorschau.Modul::kuerzel))
                .containsExactly("QQ-B");
    }

    @Test
    void dasZielBleibtUndWechselnAendertNieDatenNurDenSchritt() {
        ImportSitzung s = new ImportSitzung();
        fertig(s);
        s.profil(profil());
        s.vorschau(vorschau(false, "QQ-A", "QQ-B"));
        s.auswahl().ergebnisseUebernehmen(false);

        assertThat(s.wechseln(Schritt.VORSCHAU)).isTrue();
        assertThat(s.wechseln(Schritt.HANDBUCH)).isTrue();
        assertThat(s.wechseln(Schritt.ZIEL)).isTrue();

        assertThat(s.profil()).isEqualTo(profil());
        assertThat(s.vorschau()).isNotNull();
        assertThat(s.auswahl().ergebnisseUebernehmen()).isFalse();
        assertThat(s.handbuchStand()).isEqualTo(Stand.FERTIG);
    }

    @Test
    void haekchenGibtEsFuerFertigeSchritteUndZuruecksetzenBeginntLeer() {
        ImportSitzung s = new ImportSitzung();
        assertThat(s.hatEingaben()).isFalse();
        fertig(s);
        s.profil(profil());
        assertThat(s.fertig(Schritt.HANDBUCH)).isTrue();
        assertThat(s.fertig(Schritt.ZIEL)).isTrue();
        assertThat(s.fertig(Schritt.KONTO)).isFalse();
        assertThat(s.fertig(Schritt.VORSCHAU)).isFalse();
        assertThat(s.hatEingaben()).isTrue();
        s.wechseln(Schritt.ZIEL);

        s.zuruecksetzen();

        assertThat(s.hatEingaben()).isFalse();
        assertThat(s.aktuell()).isEqualTo(Schritt.HANDBUCH);
        assertThat(s.handbuch()).isNull();
        assertThat(s.profil()).isNull();
        assertThat(s.vorschau()).isNull();
        assertThat(s.besucht(Schritt.ZIEL)).isFalse();
        assertThat(s.erreichbar(Schritt.KONTO)).isFalse();
    }

    @Test
    void eineGeaenderteAuswahlZaehltAlsEingabe() {
        ImportSitzung s = new ImportSitzung();
        assertThat(s.hatEingaben()).isFalse();
        s.auswahl().modulWaehlen(1, false);
        assertThat(s.hatEingaben()).isTrue();
    }
}
