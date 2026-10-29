package de.studienplaner.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Zustand von Entwürfen als Text schreiben und lesen (eine Stelle für alle Abläufe). Unlesbares ergibt {@link EntwurfUnlesbar}. */
public final class EntwurfJson {

    // Maps in fester Reihenfolge: gleicher Stand = gleicher Text (daran erkennt man Änderungen seit dem Zwischenspeichern)
    private static final ObjectMapper MAPPER = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(com.fasterxml.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);

    private EntwurfJson() {
    }

    public static String schreiben(Object daten) {
        try {
            return MAPPER.writeValueAsString(daten);
        } catch (Exception fehler) {
            throw new IllegalStateException("Der Entwurf konnte nicht geschrieben werden.", fehler);
        }
    }

    public static <T> T lesen(String text, Class<T> typ) {
        try {
            T wert = MAPPER.readValue(text, typ);
            if (wert == null) {
                throw new EntwurfUnlesbar("leer");
            }
            return wert;
        } catch (EntwurfUnlesbar unlesbar) {
            throw unlesbar;
        } catch (Exception fehler) {
            throw new EntwurfUnlesbar(fehler);
        }
    }
}
