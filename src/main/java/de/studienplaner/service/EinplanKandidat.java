package de.studienplaner.service;

/**
 * Ein Modul in der Auswahl "Versuch einplanen". {@code sperrgrund} ist null, wenn es sich einplanen lässt; sonst der Grund in
 * einfachen Worten (verbindliche Voraussetzung nicht erfüllt): Die Oberfläche zeigt das Modul ausgegraut mit diesem Tooltip.
 */
public record EinplanKandidat(ModulZeile modul, String sperrgrund) {

    public boolean gesperrt() {
        return sperrgrund != null;
    }
}
