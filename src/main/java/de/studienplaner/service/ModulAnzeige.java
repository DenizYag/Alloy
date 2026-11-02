package de.studienplaner.service;

/**
 * Wie ein Modul in einer Spalte "Modul" erscheint: das Kürzel, wenn eines eingetragen ist, sonst der Name. Der Tooltip zeigt immer den
 * vollen Namen.
 */
public record ModulAnzeige(String kuerzel, String name) {

    public String text() {
        return kuerzel != null && !kuerzel.isBlank() ? kuerzel.strip() : name;
    }

    /** Aus dem Namen und dem Anzeigenamen des Dienstes ({@code LernplanService#anzeigeNamen}: Kürzel, sonst Name). */
    public static ModulAnzeige von(String name, String anzeigeName) {
        return new ModulAnzeige(anzeigeName == null || anzeigeName.equals(name) ? null : anzeigeName, name);
    }
}
