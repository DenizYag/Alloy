package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.AppBereich;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.ProfilBild;
import de.studienplaner.service.StudiengangService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Runde 9 (6c): „Profil bearbeiten“ zeigt nur noch Profil-Sachen: Name, Profilbild (rund, höchstens 256 Pixel, {@link ProfilBild}),
 * Profilfarbe, die Bereiche (dieselben Karten wie im Onboarding, derselbe Zustand wie Einstellungen › Anzeige › Bereiche, sofort
 * gespeichert), einen Link zu den Stammdaten und „Profil löschen“. Studiendaten stehen auf der Seite „Studiengang“, Uni-Angaben in den
 * Stammdaten. Name, Bild und Farbe speichert „Speichern“ (gesperrt mit Grund, Rückfrage beim Verlassen).
 */
final class ProfilSeite extends VBox implements Verlassbar {

    private final StudiengangService studiengaenge;
    private final EinstellungService einstellungen;
    private Studiengang profil;
    private final Consumer<Studiengang> gespeichert;
    private final Consumer<String> bereicheGeaendert;
    final TextField name = new TextField();
    final AvatarFarbWahl farbe = new AvatarFarbWahl();
    private final AvatarKreis kreis = AvatarKreis.gross();
    private final Formularbausteine.GrundKnopf speichern;
    private final Button bildEntfernen = new Button("Bild entfernen");
    byte[] bild;
    private String ausgang;

    /**
     * @param stammdaten       öffnet Einstellungen › Stammdaten
     * @param loeschen         „Profil löschen“ mit Rückfrage (true = gelöscht); danach {@code geloescht}
     * @param bereicheGeaendert Leiste, Menü und Meldung folgen sofort (wie in den Einstellungen)
     */
    ProfilSeite(StudiengangService studiengaenge, EinstellungService einstellungen, Studiengang profil, Consumer<Studiengang> gespeichert,
                Runnable stammdaten, Predicate<Studiengang> loeschen, Runnable geloescht, Consumer<String> bereicheGeaendert) {
        super(14);
        this.studiengaenge = studiengaenge;
        this.einstellungen = einstellungen;
        this.profil = profil;
        this.gespeichert = gespeichert;
        this.bereicheGeaendert = bereicheGeaendert;
        setPadding(new Insets(4, 0, 0, 0));
        Button knopf = new Button("Speichern");
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
        name.setText(profil.getNutzerName() == null ? "" : profil.getNutzerName());
        name.setPromptText("Pflicht");
        name.setMaxWidth(320);
        farbe.setzen(profil.getAvatarFarbe());
        bild = profil.getProfilbild();
        Button bildWaehlen = new Button("Bild wählen");
        bildWaehlen.setOnAction(e -> bildWaehlen());
        bildEntfernen.setOnAction(e -> {
            bild = null;
            aktualisieren();
        });
        name.textProperty().addListener((o, a, n) -> aktualisieren());
        farbe.beiWahl(f -> aktualisieren());
        HBox kopf = new HBox(16, kreis, new VBox(8, new HBox(8, bildWaehlen, bildEntfernen), farbe));
        kopf.setAlignment(Pos.CENTER_LEFT);

        Set<String> an = new java.util.LinkedHashSet<>();
        Set<String> aus = einstellungen.bereicheAus(profil.getId());
        for (AppBereich b : BereicheAbschnitt.mitUnterbereichen()) {
            if (!aus.contains(b.schluessel())) {
                an.add(b.schluessel());
            }
        }
        BereichKarten karten = new BereichKarten(an, neu -> bereicheSpeichern(neu));
        Hyperlink zuStammdaten = HilfeLink.aktion("Stammdaten ›", stammdaten);
        Button weg = new Button("Profil löschen");
        weg.getStyleClass().add("knopf-loeschen");
        weg.setOnAction(e -> {
            if (loeschen.test(this.profil)) {
                geloescht.run();
            }
        });
        Region luecke = new Region();
        HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        HBox knoepfe = new HBox(8, speichern, luecke, weg);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(Formularbausteine.ueberschrift("Profil bearbeiten"), kopf,
                new VBox(4, Formularbausteine.beschriftung("Dein Name"), name),
                Formularbausteine.abschnittskopf("Wofür nutzt du die App?"), karten, zuStammdaten, knoepfe);
        ausgang = stand();
        aktualisieren();
    }

    private void bildWaehlen() {
        FileChooser wahl = new FileChooser();
        wahl.setTitle("Profilbild wählen");
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter("Bild", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
        File datei = wahl.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (datei == null) {
            return;
        }
        try {
            bildSetzen(Files.readAllBytes(datei.toPath()));
        } catch (java.io.IOException nichtLesbar) {
            FehlerKonzept.amKnopf("Die Datei ließ sich nicht lesen.", speichern);
        }
    }

    /** Ein neues Bild (Datei-Inhalt): zugeschnitten und verkleinert; ein unlesbares Bild nennt den Grund am Knopf. */
    void bildSetzen(byte[] datei) {
        try {
            bild = ProfilBild.aufbereiten(datei);
            aktualisieren();
        } catch (IllegalArgumentException keinBild) {
            FehlerKonzept.amKnopf(keinBild.getMessage(), speichern);
        }
    }

    private void bereicheSpeichern(Set<String> gewaehlt) {
        try {
            for (AppBereich b : BereicheAbschnitt.mitUnterbereichen()) {
                if (gewaehlt.contains(b.schluessel())) {
                    AppBereiche.ausSetzen(einstellungen.bereichSetzen(profil.getId(), b.schluessel(), true));
                }
            }
            for (AppBereich b : BereicheAbschnitt.mitUnterbereichen()) {
                if (!gewaehlt.contains(b.schluessel())) {
                    AppBereiche.ausSetzen(einstellungen.bereichSetzen(profil.getId(), b.schluessel(), false));
                }
            }
            bereicheGeaendert.accept("Bereiche gespeichert.");
        } catch (IllegalArgumentException gesperrt) {
            FehlerKonzept.amKnopf(gesperrt.getMessage(), speichern);
        }
    }

    private void aktualisieren() {
        kreis.setzen(name.getText(), farbe.gewaehlt(), bild);
        Formularbausteine.sichtbar(bildEntfernen, bild != null);
        speichern.setFehler(name.getText().isBlank() ? "Gib deinen Namen ein." : null);
    }

    private String stand() {
        return name.getText() + "|" + farbe.gewaehlt() + "|" + (bild == null ? 0 : Arrays.hashCode(bild));
    }

    boolean hatAenderungen() {
        return !Objects.equals(stand(), ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        try {
            profil = studiengaenge.profilSetzen(profil.getId(), name.getText(), farbe.gewaehlt(), bild);
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        ausgang = stand();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Profil gespeichert.");
        gespeichert.accept(profil);
        return true;
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> ausgang = stand()).weiter();
    }
}
