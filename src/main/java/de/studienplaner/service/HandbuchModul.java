package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Ein Modul aus dem Modulhandbuch (unveränderlich). Was nicht lesbar war, ist null; nichts wird geraten. Die Herkunft nennt je
 * Feld, woher der Wert stammt: PDF (aus dem Handbuch gelesen) oder VORSCHLAG (z. B. Semesterlage eines kurz beschriebenen Moduls).
 *
 * @param voraussetzungText         der Text hinter "Verbindlich:" (z. B. "Keine"), null wenn nicht gelesen
 * @param voraussetzungKuerzel      erkannte Kürzel (nur solche, die selbst im Handbuch stehen); die Zuordnung zu Modulen folgt später
 * @param voraussetzungOder         der Text enthält "oder": die Liste allein gibt ihn dann nicht genau wieder
 * @param voraussetzungMindestCp    verlangte Punkte (z. B. "120 LP"), sonst null
 * @param praesenzStunden           in Stunden (0 bei "Kein Präsenzstudium")
 * @param kurzform                  nur Typ, Titel, Sigle, Voraussetzungen und Gesamtaufwand sind beschrieben
 * @param seite                     Seite im PDF, auf der das Modul beginnt
 * @param kapitel                   Kapitelüberschrift vor dem Modul ("Lehreinheit Informatik"), null wenn keine
 */
public record HandbuchModul(String kuerzel, String titel, Typ typ, Integer empfohlenesSemester, BigDecimal cp,
                            BigDecimal uebungsCp, Integer praesenzStunden, Integer selbststudiumStunden,
                            String voraussetzungText, List<String> voraussetzungKuerzel, boolean voraussetzungOder,
                            Integer voraussetzungMindestCp, Pruefungsform pruefungsform, Integer pruefungMinuten,
                            Boolean muendlichMoeglich, String studienleistung, String benotung, Semesterlage semesterlage,
                            boolean kurzform, Map<ModulFeld, Herkunft> herkunft, int seite, String kapitel) {

    public enum Typ { PFLICHT, WAHLPFLICHT }

    /** Ohne Kapitel. */
    public HandbuchModul(String kuerzel, String titel, Typ typ, Integer empfohlenesSemester, BigDecimal cp, BigDecimal uebungsCp,
                         Integer praesenzStunden, Integer selbststudiumStunden, String voraussetzungText,
                         List<String> voraussetzungKuerzel, boolean voraussetzungOder, Integer voraussetzungMindestCp,
                         Pruefungsform pruefungsform, Integer pruefungMinuten, Boolean muendlichMoeglich, String studienleistung,
                         String benotung, Semesterlage semesterlage, boolean kurzform, Map<ModulFeld, Herkunft> herkunft, int seite) {
        this(kuerzel, titel, typ, empfohlenesSemester, cp, uebungsCp, praesenzStunden, selbststudiumStunden, voraussetzungText,
                voraussetzungKuerzel, voraussetzungOder, voraussetzungMindestCp, pruefungsform, pruefungMinuten, muendlichMoeglich,
                studienleistung, benotung, semesterlage, kurzform, herkunft, seite, null);
    }

    public HandbuchModul {
        voraussetzungKuerzel = List.copyOf(voraussetzungKuerzel);
        herkunft = Map.copyOf(herkunft);
    }
}
