package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import org.springframework.stereotype.Service;

/**
 * Berechnet CP, Notenschnitt und Fortschritt eines Studiengangs.
 * <p>
 * Der Service rechnet nur mit den Objekten, die er bekommt. Er lädt und speichert nichts,
 * deshalb braucht er kein Repository und lässt sich ohne Datenbank testen.
 * {@code @Service} meldet die Klasse bei Spring an, damit die Oberfläche sie später nutzen kann.
 */
@Service
public class StatistikService {

    public Statistik berechne(Studiengang studiengang) {
        int startCp = studiengang.getErreichteCp();

        // CP der bestandenen Module, getrennt nach "neu" und "nachgetragen".
        int neueCp = 0;
        int nachgetrageneCp = 0;

        // Für den gewichteten Schnitt: Summe (Note * CP) und Summe der CP mit Note.
        double summeNoteMalCp = 0;
        int cpMitNote = 0;

        for (Modul modul : studiengang.getModule()) {
            // Offene und nicht bestandene Module zählen nirgends mit.
            if (modul.getStatus() != ModulStatus.BESTANDEN) {
                continue;
            }

            if (modul.isNachgetragen()) {
                nachgetrageneCp += modul.getCreditPoints();
            } else {
                neueCp += modul.getCreditPoints();
            }

            // Die Note zählt auch bei nachgetragenen Modulen: Sie gehört zum Studium dazu.
            if (modul.getNote() != null) {
                summeNoteMalCp += modul.getNote() * modul.getCreditPoints();
                cpMitNote += modul.getCreditPoints();
            }
        }

        int erreichteCp = startCp + neueCp;
        int verbleibendeCp = Math.max(0, studiengang.getGesamtCp() - erreichteCp);
        int nochEinzutragendeCp = Math.max(0, startCp - nachgetrageneCp);

        // Ohne Noten gibt es keinen Schnitt (null statt einer irreführenden 0,0).
        Double notenschnitt = cpMitNote > 0 ? summeNoteMalCp / cpMitNote : null;

        return new Statistik(erreichteCp, verbleibendeCp, nochEinzutragendeCp,
                notenschnitt, fortschritt(erreichteCp, studiengang.getGesamtCp()));
    }

    private double fortschritt(int erreichteCp, int gesamtCp) {
        // Schutz vor Division durch 0 (eigentlich verhindert @Min(1) das schon).
        if (gesamtCp <= 0) {
            return 0;
        }
        // 100.0 statt 100: Sonst rechnet Java mit ganzen Zahlen und 90 / 180 wäre 0.
        double prozent = erreichteCp * 100.0 / gesamtCp;
        return Math.min(100.0, prozent);
    }
}
