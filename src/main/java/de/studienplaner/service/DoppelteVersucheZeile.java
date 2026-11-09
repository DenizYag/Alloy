package de.studienplaner.service;

/**
 * Eine Zeile der Vorschau (Texte fertig): {@code versuchId} ist der Doppelte, der auf Wunsch gelöscht wird; {@code loeschbar} = er darf es
 * (sonst weichen die Ergebnisse ab und der Nutzer prüft selbst).
 */
public record DoppelteVersucheZeile(Long versuchId, String modul, String tag, String behalten, String doppelt, boolean loeschbar, String hinweis) {
}
