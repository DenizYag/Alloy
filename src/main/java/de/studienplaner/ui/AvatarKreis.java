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

    /** Zeigt die Initialen des Namens in der Farbe (null = Standardgrau). */
    AvatarKreis setzen(String name, Integer farbe) {
        setText(ProfilAvatar.initialen(name));
        getStyleClass().removeIf(klasse -> klasse.startsWith("avatar"));
        getStyleClass().addAll("avatar", groesse, ProfilAvatar.farbKlasse(farbe));
        return this;
    }
}
