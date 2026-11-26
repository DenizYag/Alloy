package de.studienplaner.ui;

import de.studienplaner.service.ProfilAvatar;
import javafx.scene.control.Label;

/** Der Initialen-Kreis eines Profils; Größe und Farbe stehen im Stylesheet (Klassen avatar-klein, avatar-gross, avatar-0 bis -5). */
final class AvatarKreis extends Label {

    private final String groesse;

    private AvatarKreis(String groesse) {
        this.groesse = groesse;
        setMouseTransparent(true);
    }

    static AvatarKreis klein() {
        return new AvatarKreis("avatar-klein");
    }

    static AvatarKreis gross() {
        return new AvatarKreis("avatar-gross");
    }

    /** Runde 10 (4.2): der große Kreis auf „Profil bearbeiten“ (128 px). */
    static AvatarKreis profil() {
        return new AvatarKreis("avatar-profil");
    }

    /** Runde 9: mit Profilbild (rund zugeschnitten); ohne Bild Initialen und Farbe wie bisher. */
    AvatarKreis setzen(String name, Integer farbe, byte[] bild) {
        setzen(name, farbe);
        if (bild != null && bild.length > 0) {
            javafx.scene.image.ImageView v = new javafx.scene.image.ImageView(new javafx.scene.image.Image(new java.io.ByteArrayInputStream(bild)));
            // Runde 10 (1.2): das Bild liegt im Kreis, der Ring in der Profilfarbe bleibt sichtbar (Größe und Ring wie in studienplaner.css)
            double d = switch (groesse) {
                case "avatar-profil" -> 128 - 2 * 4;
                case "avatar-gross" -> 40 - 2 * 3;
                default -> 24 - 2 * 2;
            };
            v.setFitWidth(d);
            v.setFitHeight(d);
            v.setSmooth(true);
            v.setClip(new javafx.scene.shape.Circle(d / 2, d / 2, d / 2));
            setText(null);
            setGraphic(v);
            getStyleClass().add("avatar-mit-bild");
        } else {
            setGraphic(null);
        }
        return this;
    }

    /** Zeigt die Initialen des Namens in der Farbe (null = Standardgrau). */
    AvatarKreis setzen(String name, Integer farbe) {
        setText(ProfilAvatar.initialen(name));
        getStyleClass().removeIf(klasse -> klasse.startsWith("avatar"));
        getStyleClass().addAll("avatar", groesse, ProfilAvatar.farbKlasse(farbe));
        return this;
    }
}
