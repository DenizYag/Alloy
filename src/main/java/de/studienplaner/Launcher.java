package de.studienplaner;

import de.studienplaner.ui.StudienplanerFx;
import javafx.application.Application;

/**
 * Einstiegspunkt des Programms (hier den grünen Pfeil klicken).
 * <p>
 * Warum eine extra Klasse? Ab Java 11 startet eine Klasse, die selbst von
 * {@code Application} erbt und eine main-Methode hat, nur mit zusätzlicher
 * JavaFX-Konfiguration. Ein schlanker Launcher umgeht das Problem.
 */
public class Launcher {

    public static void main(String[] args) {
        // Runde 17: zuerst die Sprache, vor jeder Text-Klasse (deren static-final-Texte werden beim Laden gebildet)
        de.studienplaner.service.Sprache.beimStartFestlegen();
        de.studienplaner.ui.FehlerFaenger.installieren();
        // Runde 10: die Startanimation läuft als Preloader, während Spring startet
        System.setProperty("javafx.preloader", "de.studienplaner.ui.StartAnimation");
        Application.launch(StudienplanerFx.class, args);
    }
}
