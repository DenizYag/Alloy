package de.studienplaner.service;

/** Der Text oder die Datei des Stine-Imports ist nicht lesbar; die Meldung ist für den Nutzer in einfachen Worten. */
public class ImportFehler extends IllegalArgumentException {

    public ImportFehler(String meldung) {
        super(meldung);
    }
}
