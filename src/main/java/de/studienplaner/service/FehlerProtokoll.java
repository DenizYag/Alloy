package de.studienplaner.service;

import java.util.Arrays;

/** Was von einem Fehler ins Log darf: nur Klasse und erste eigene Stelle, nie der Meldungstext (könnte Daten enthalten). */
public final class FehlerProtokoll {

    private FehlerProtokoll() {
    }

    public static String kurz(Throwable fehler) {
        return fehler.getClass().getName() + " bei " + Arrays.stream(fehler.getStackTrace())
                .filter(s -> s.getClassName().startsWith("de.studienplaner")).findFirst().map(Object::toString).orElse("?");
    }
}
