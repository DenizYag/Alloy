package de.studienplaner.ui;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.ErsetzenFolgen;
import de.studienplaner.service.ImportErgaenzen;
import de.studienplaner.service.ImportErgebnis;
import de.studienplaner.service.ImportPaket;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.ImportZiel;
import de.studienplaner.service.ModulBestand;
import de.studienplaner.service.ModulInfo;
import de.studienplaner.service.ProfilKurz;
import javafx.scene.Node;
import javafx.scene.control.Labeled;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static de.studienplaner.ui.ImportAblaufTest.DIREKT;
import static de.studienplaner.ui.ImportAblaufTest.bis;
import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static de.studienplaner.ui.ImportAblaufTest.start;
import static de.studienplaner.ui.ImportAblaufTest.texte;
import static de.studienplaner.ui.ImportAblaufTest.warten;
import static org.assertj.core.api.Assertions.assertThat;

/** Der Schritt Ziel (neues oder bestehendes Profil, Ersetzen oder Ergänzen), die Vorschau dazu und die drei Rückfragen. */
class ImportZielAblaufTest {

    private static final ProfilKurz MEIN = new ProfilKurz(1L, "Mein Studium");
    private static final ProfilKurz ANDERES = new ProfilKurz(2L, "Zweites Studium");

    /** Die Dienste des Ziels, mit Aufzeichnung und einem Bestand, den der Test bestimmt. */
    private static final class Dienste implements ImportAblauf.Ziele {
        final List<ImportZiel> importiert = new ArrayList<>();
        List<ModulBestand> module = List.of();
        ErsetzenFolgen folgen = new ErsetzenFolgen(5, 40, 12, 3, 7);
        java.util.Set<Long> bereichsLp = new java.util.HashSet<>();

        @Override
        public List<ProfilKurz> profile() {
            return List.of(MEIN, ANDERES);
        }

        @Override
        public ImportErgebnis importieren(ImportPaket paket, ImportZiel ziel) {
            importiert.add(ziel);
            return new ImportErgebnis(ziel.istNeu() ? 9L : ziel.profilId(), ziel.istNeu() ? "Neu" : "Mein Studium", 1, 1, 0, 0, 0,
                    List.of(), 2, 3);
        }

        @Override
        public ImportErgaenzen.Plan plan(ImportPaket paket, Long profilId) {
            return ImportErgaenzen.planen(paket, new ImportErgaenzen.Bestand(180, List.of(), module));
        }

        @Override
        public ErsetzenFolgen folgen(Long profilId) {
            return folgen;
        }

        @Override
        public boolean hatBereichsLp(Long profilId) {
            return bereichsLp.contains(profilId);
        }
    }

    private static ModulBestand leeresModul(String kuerzel) {
        return new ModulBestand(5L, kuerzel, "Alpha eigen", 6, null, null, Semesterlage.UNBEKANNT, false, 0, 0, 0, false, ModulInfo.LEER,
                Map.of(), null);
    }

    private static ImportAblaufTest.Umgebung mitZielen(Dienste dienste, Long aktuell, boolean ausOptionen) throws Exception {
        ImportAblaufTest.Umgebung u = start(DIREKT);
        imFx(() -> u.ablauf.zielSetzen(dienste, aktuell, ausOptionen));
        return u;
    }

    private static String alleTexte(Node wurzel) {
        return texte(wurzel).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
    }

    /** Sichtbar heißt: der Knoten und alle Eltern sind sichtbar. */
    private static boolean sichtbar(Node knoten) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private static String sichtbareTexte(Node wurzel) {
        return texte(wurzel).stream().filter(ImportZielAblaufTest::sichtbar).map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
    }

    /**
     * Runde 10 (Prüfung 26.11.): Aus den Einstellungen geht der Import ohne Wahl in das Profil, in dem man gerade ist; wählbar bleibt nur
     * Ergänzen oder Ersetzen. Die Vorschau sagt nicht mehr „neues Profil“.
     */
    @Test
    void ausDenEinstellungenGehtDerImportOhneProfilwahlInsAktuelleProfil() throws Exception {
        Dienste dienste = new Dienste();
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 2L, true);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.applyCss();
            u.ablauf.layout();
            assertThat(sichtbar(u.ablauf.zielNeuFuerTest())).as("kein neues Profil").isFalse();
            assertThat(sichtbar(u.ablauf.zielProfilFuerTest())).as("keine Profilwahl").isFalse();
            assertThat(sichtbar(u.ablauf.profilFormularFuerTest())).isFalse();
            assertThat(sichtbar(u.ablauf.zielErgaenzenFuerTest())).isTrue();
            assertThat(sichtbar(u.ablauf.zielErsetzenFuerTest())).isTrue();
            String sichtbar = sichtbareTexte(u.ablauf);
            assertThat(sichtbar).contains(ImportText.zielAktuell(ANDERES.name())).doesNotContain(ImportText.ZIEL_NEU, MEIN.name());
            u.ablauf.fussFuerTest().weiter().knopf().fire();
        });
        warten();
        imFx(() -> {
            assertThat(sichtbareTexte(u.ablauf.vorschauFuerTest())).doesNotContain(ImportText.SEITE_SATZ)
                    .contains(ImportText.SEITE_SATZ_ERGAENZEN);
            u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire();
        });
        warten();
        imFx(() -> {
            assertThat(dienste.importiert).hasSize(1);
            assertThat(dienste.importiert.get(0).profilId()).isEqualTo(2L);
        });
    }

    /**
     * Runde 12 (R10-4): Hat das offene Profil noch keine Bereiche, Module oder Versuche, ist Ergänzen oder Ersetzen sinnlos. Statt der Wahl
     * steht „Neu hinzufügen“ mit einem Satz; importiert wird wie beim Ergänzen.
     */
    @Test
    void inEinLeeresProfilGibtEsKeineWahlNurNeuHinzufuegen() throws Exception {
        Dienste dienste = new Dienste();
        dienste.folgen = new ErsetzenFolgen(0, 0, 0, 0, 0);
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 2L, true);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.applyCss();
            u.ablauf.layout();
            assertThat(sichtbar(u.ablauf.zielErgaenzenFuerTest())).isFalse();
            assertThat(sichtbar(u.ablauf.zielErsetzenFuerTest())).isFalse();
            assertThat(sichtbareTexte(u.ablauf)).contains(ImportText.ZIEL_NEU_HINZU, ImportText.ZIEL_NEU_HINZU_SATZ);
            u.ablauf.fussFuerTest().weiter().knopf().fire();
        });
        warten();
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(dienste.importiert).hasSize(1);
            assertThat(dienste.importiert.get(0).modus()).isEqualTo(de.studienplaner.service.ImportZiel.Modus.ERGAENZEN);
        });
    }

    /** Runde 10 (Prüfung 26.11.): Geht der Import ins offene Profil, nennt er die Punkte so wie dieses Profil (hier CP), nicht LP. */
    @Test
    void imOffenenProfilGiltSeineBezeichnungDerPunkte() throws Exception {
        de.studienplaner.service.Leistungseinheit.setzen(de.studienplaner.service.Leistungseinheit.Bezeichnung.CP);
        try {
            ImportAblaufTest.Umgebung u = mitZielen(new Dienste(), 1L, true);
            bis(u, 3);
            imFx(() -> assertThat(de.studienplaner.service.Leistungseinheit.name()).isEqualTo("CP"));
        } finally {
            de.studienplaner.service.Leistungseinheit.zuruecksetzen();
        }
    }

    /**
     * Runde 11 (Befund 13): Der Hinweis zu Bereichen mit nötigen Punkten nennt die Bezeichnung des offenen Profils, auch wenn die
     * Text-Klasse schon vorher (ohne Profil, also mit „LP“) geladen wurde.
     */
    @Test
    void derHinweisZuBereichenNenntDieBezeichnungDesOffenenProfils() throws Exception {
        Class.forName("de.studienplaner.service.ImportText"); // wie beim App-Start: Klasse geladen, bevor ein Profil mit CP offen ist
        de.studienplaner.service.Leistungseinheit.setzen(de.studienplaner.service.Leistungseinheit.Bezeichnung.CP);
        try {
            ImportAblaufTest.Umgebung u = mitZielen(new Dienste(), 1L, true);
            bis(u, 2);
            imFx(() -> assertThat(u.ablauf.zielBereicheHinweisFuerTest().getText()).contains("nötigen CP").doesNotContain("LP"));
        } finally {
            de.studienplaner.service.Leistungseinheit.zuruecksetzen();
        }
    }

    /** Runde 10 (Prüfung 26.11.): Ziel-Schritt und Vorschau des Imports sind im dunklen Design lesbar (wie alle Seiten im Rundlauf). */
    @Test
    void zielUndVorschauSindImDunklenDesignLesbar() throws Exception {
        Dienste dienste = new Dienste();
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 1L, true);
        bis(u, 2);
        List<String> probleme = new ArrayList<>();
        imFx(() -> {
            u.ablauf.getScene().setRoot(new javafx.scene.layout.Region()); // die Prüfung hängt den Ablauf in ihre eigene Szene
            probleme.addAll(LesbarkeitPruefung.pruefe("Import Ziel", u.ablauf));
            u.ablauf.fussFuerTest().weiter().knopf().fire();
        });
        warten();
        imFx(() -> probleme.addAll(LesbarkeitPruefung.pruefe("Import Vorschau", u.ablauf)));
        assertThat(probleme).isEmpty();
    }

    @Test
    void ausMeineProfileGiltDasNeueProfilMitDemFormularAusDenOptionenDasAktuelleProfilOhneFormular() throws Exception {
        ImportAblaufTest.Umgebung profile = mitZielen(new Dienste(), null, false);
        bis(profile, 2);
        imFx(() -> {
            assertThat(profile.ablauf.zielNeuFuerTest().isSelected()).isTrue();
            assertThat(profile.ablauf.zielBestehendFuerTest().isSelected()).isFalse();
            assertThat(profile.ablauf.profilFormularFuerTest().isManaged()).isTrue();
            assertThat(profile.ablauf.profilFormularFuerTest().getParent().isVisible()).isTrue();
        });

        ImportAblaufTest.Umgebung optionen = mitZielen(new Dienste(), 2L, true);
        bis(optionen, 2);
        imFx(() -> {
            assertThat(optionen.ablauf.zielBestehendFuerTest().isSelected()).isTrue();
            assertThat(optionen.ablauf.zielProfilFuerTest().getValue()).isEqualTo(ANDERES);
            assertThat(optionen.ablauf.zielErgaenzenFuerTest().isSelected()).as("Ergänzen ist vorgewählt").isTrue();
            assertThat(optionen.ablauf.zielErsetzenFuerTest().isSelected()).isFalse();
            // das Profilformular erscheint nur beim neuen Profil
            assertThat(optionen.ablauf.profilFormularFuerTest().getParent().isVisible()).isFalse();
            assertThat(optionen.ablauf.profilFormularFuerTest().getParent().isManaged()).isFalse();
            String alle = alleTexte(optionen.ablauf);
            assertThat(alle).contains(ImportText.ZIEL_NEU, ImportText.ZIEL_BESTEHEND, ImportText.ZIEL_PROFIL, ImportText.ZIEL_ERSETZEN,
                    ImportText.ZIEL_ERSETZEN_SATZ, ImportText.ZIEL_ERGAENZEN, ImportText.ZIEL_ERGAENZEN_SATZ);
            assertThat(ImportText.ZIEL_ERSETZEN_SATZ).isEqualTo("Löscht Bereiche, Module und Versuche dieses Profils und legt sie neu an.");
            assertThat(ImportText.ZIEL_ERGAENZEN_SATZ).isEqualTo("Behält alles, was schon da ist, und fügt nur Neues hinzu.");
            assertThat(optionen.ablauf.fussFuerTest().weiter().grund()).isNull();
        });
    }

    @Test
    void dieWahlBleibtInDerSitzungWennManDenSchrittVerlaesst() throws Exception {
        // Runde 10 (Anforderung geändert): Aus den Einstellungen gibt es keine Profilwahl mehr; gewählt wird nur im Ablauf ohne offenes Profil.
        ImportAblaufTest.Umgebung u = mitZielen(new Dienste(), null, false);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.zielBestehendFuerTest().setSelected(true);
            u.ablauf.zielErsetzenFuerTest().setSelected(true);
            u.ablauf.zielProfilFuerTest().setValue(ANDERES);
            u.ablauf.schrittKnoepfeFuerTest().get(1).fire();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(1);
            u.ablauf.schrittKnoepfeFuerTest().get(2).fire();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
            assertThat(u.ablauf.zielBestehendFuerTest().isSelected()).isTrue();
            assertThat(u.ablauf.zielErsetzenFuerTest().isSelected()).isTrue();
            assertThat(u.ablauf.zielProfilFuerTest().getValue()).isEqualTo(ANDERES);
            assertThat(u.ablauf.sitzungFuerTest().zielProfilId()).isEqualTo(2L);
            assertThat(u.ablauf.sitzungFuerTest().modus()).isEqualTo(ImportZiel.Modus.ERSETZEN);
            // noch nicht mit "Weiter" bestätigt: Die Vorschau bleibt gesperrt
            assertThat(u.ablauf.sitzungFuerTest().ziel()).isNull();
            assertThat(u.ablauf.schrittKnoepfeFuerTest().get(3).getStyleClass()).contains("import-schritt-gesperrt");
        });
    }

    @Test
    void beimErgaenzenZeigtDieVorschauNeuErgaenztUndVorhandenMitZahlen() throws Exception {
        Dienste dienste = new Dienste();
        dienste.module = List.of(leeresModul("XA-ONE"));
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 1L, true);
        bis(u, 2);
        imFx(() -> u.ablauf.fussFuerTest().weiter().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            assertThat(u.ablauf.vorschauFuerTest().zusammenfassungFuerTest().getText())
                    .isEqualTo("0 neue Module, 1 wird ergänzt, 0 schon vorhanden");
            String alle = alleTexte(u.ablauf.vorschauFuerTest());
            assertThat(alle).contains("wird ergänzt (").contains(ImportText.BEREICH_NEU);
        });
    }

    @Test
    void beimNeuenProfilUndBeimErsetzenIstAllesNeuWieBisher() throws Exception {
        Dienste dienste = new Dienste();
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 1L, true);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.zielErsetzenFuerTest().setSelected(true);
            u.ablauf.fussFuerTest().weiter().knopf().fire();
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.vorschauFuerTest().zusammenfassungFuerTest().getText())
                    .isEqualTo("1 Bereich · 1 Modul · keine bestandenen Module");
            u.ablauf.applyCss();
            u.ablauf.layout();
            assertThat(u.ablauf.vorschauFuerTest().lookupAll(".import-plan")).as("kein Status je Zeile").isEmpty();
            assertThat(alleTexte(u.ablauf.vorschauFuerTest())).doesNotContain("wird ergänzt");
        });
    }

    @Test
    void dieRueckfrageBeimNeuenProfilNenntNurDasNeueProfil() throws Exception {
        Dienste dienste = new Dienste();
        ImportAblaufTest.Umgebung u = mitZielen(dienste, null, false);
        bis(u, 3);
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.dialoge.bestaetigt).containsExactly(
                    "Importieren?|Es wird ein neues Profil angelegt. Dein bisheriges Profil bleibt unverändert.|Importieren");
            assertThat(dienste.importiert).hasSize(1);
            assertThat(dienste.importiert.get(0).istNeu()).isTrue();
            assertThat(u.dialoge.geoeffnet.get(0)).contains("Neues Profil jetzt öffnen?");
        });
    }

    @Test
    void dieRueckfrageBeimErgaenzenNenntDasProfilUndDassVorhandenesBleibt() throws Exception {
        Dienste dienste = new Dienste();
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 1L, true);
        bis(u, 3);
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.dialoge.bestaetigt).containsExactly(
                    "Importieren?|Die Daten werden deinem Profil Mein Studium hinzugefügt. Vorhandenes bleibt unverändert.|Importieren");
            assertThat(dienste.importiert).hasSize(1);
            assertThat(dienste.importiert.get(0).ergaenzt()).isTrue();
            assertThat(dienste.importiert.get(0).profilId()).isEqualTo(1L);
            // im aktuellen Profil bleibt man: kein Profilwechsel, keine Frage, es geht zurück
            assertThat(u.dialoge.geoeffnet).isEmpty();
            assertThat(u.geoeffnet).isEmpty();
            assertThat(u.zurueck.get()).isTrue();
        });
    }

    @Test
    void dieRueckfrageBeimErsetzenIstStrengMitZahlenUndKnopfErsetzen() throws Exception {
        Dienste dienste = new Dienste();
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 1L, true);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.zielErsetzenFuerTest().setSelected(true);
            u.ablauf.fussFuerTest().weiter().knopf().fire();
        });
        warten();
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            // Runde 13c: neuer, kürzerer Dialogtext (Zahlen statt Sätze)
            assertThat(u.dialoge.bestaetigt).containsExactly("Bisherige Studiumsdaten ersetzen?|Gelöscht: "
                    + "5 Bereiche, 40 Module, 12 Versuche (3 im Semesterplan)\n\n7 Kalendereinträge bleiben ohne "
                    + "Modulbezug\n\nNicht rückgängig zu machen. Nichts verlieren: „Ergänzen“ wählen.|Ersetzen");
            assertThat(dienste.importiert.get(0).ersetzt()).isTrue();
        });
    }

    @Test
    void sagtDerNutzerNeinWirdNichtsImportiertBeiAllenDreiArten() throws Exception {
        for (int art = 0; art < 3; art++) {
            Dienste dienste = new Dienste();
            ImportAblaufTest.Umgebung u = mitZielen(dienste, art == 0 ? null : 1L, art != 0);
            u.dialoge.bestaetigenAntwort = false;
            bis(u, 2);
            int welche = art;
            imFx(() -> {
                if (welche == 2) {
                    u.ablauf.zielErsetzenFuerTest().setSelected(true);
                }
                u.ablauf.fussFuerTest().weiter().knopf().fire();
                u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire();
            });
            warten();
            imFx(() -> {
                assertThat(dienste.importiert).isEmpty();
                assertThat(u.dialoge.bestaetigt).hasSize(1);
                assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            });
        }
    }

    @Test
    void importiertManInEinAnderesProfilFragtDieAppObDiesesProfilGeoeffnetWerdenSoll() throws Exception {
        // Runde 10 (Anforderung geändert): ein anderes Profil wählt man nur im Ablauf ohne offenes Profil, nicht aus den Einstellungen.
        Dienste dienste = new Dienste();
        ImportAblaufTest.Umgebung u = mitZielen(dienste, null, false);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.zielBestehendFuerTest().setSelected(true);
            u.ablauf.zielProfilFuerTest().setValue(ANDERES);
            u.ablauf.fussFuerTest().weiter().knopf().fire();
            u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire();
        });
        warten();
        imFx(() -> {
            assertThat(dienste.importiert.get(0).profilId()).isEqualTo(2L);
            assertThat(u.dialoge.geoeffnet).hasSize(1);
            assertThat(u.dialoge.geoeffnet.get(0)).contains("Dieses Profil jetzt öffnen?");
            assertThat(u.geoeffnet).containsExactly(2L);
        });
    }

    @Test
    void beimErgaenzenStehtEinSatzNurWennDasProfilSchonBereicheMitNoetigenLpHat() throws Exception {
        Dienste dienste = new Dienste();
        dienste.bereichsLp.add(1L);
        ImportAblaufTest.Umgebung u = mitZielen(dienste, 1L, true);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.applyCss();
            u.ablauf.layout();
            var hinweis = u.ablauf.zielBereicheHinweisFuerTest();
            // Runde 11 (Befund 9, Wunsch des Besitzers): der Satz sagt nur, dass die importierten Bereiche dazukommen
            assertThat(hinweis.getText()).isEqualTo("Dein Profil hat schon Bereiche mit nötigen LP. "
                    + "Beim Ergänzen kommen die importierten Bereiche dazu, deine bisherigen bleiben unverändert.");
            assertThat(hinweis.isVisible()).isTrue();
            // Ersetzen: der Satz entfällt (es wird ja alles neu angelegt)
            u.ablauf.zielErsetzenFuerTest().setSelected(true);
            assertThat(hinweis.isVisible()).isFalse();
            u.ablauf.zielErgaenzenFuerTest().setSelected(true);
            assertThat(hinweis.isVisible()).isTrue();
            // ein Profil ohne Bereichs-LP: kein Satz
            u.ablauf.zielProfilFuerTest().setValue(ANDERES);
            assertThat(hinweis.isVisible()).isFalse();
            assertThat(hinweis.isManaged()).isFalse();
        });
    }
}
