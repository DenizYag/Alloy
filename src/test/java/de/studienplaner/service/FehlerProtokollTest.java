package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FehlerProtokollTest {

    @Test
    void nenntKlasseUndEigeneStelleAberNieDieMeldung() {
        Throwable t = new IllegalStateException("geheimer Wert 123");
        String kurz = FehlerProtokoll.kurz(t);
        assertThat(kurz).startsWith("java.lang.IllegalStateException bei de.studienplaner.service.FehlerProtokollTest")
                .doesNotContain("geheimer");
    }

    @Test
    void ohneEigeneStelleFragezeichen() {
        Throwable t = new RuntimeException("x");
        t.setStackTrace(new StackTraceElement[] {new StackTraceElement("java.util.X", "m", "X.java", 1)});
        assertThat(FehlerProtokoll.kurz(t)).isEqualTo("java.lang.RuntimeException bei ?");
    }
}
