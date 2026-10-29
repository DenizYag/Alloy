package de.studienplaner.service;

/** Ein gespeicherter Entwurf passt nicht mehr (kaputt oder von einer älteren Fassung): Er wird verworfen, der Ablauf beginnt neu. */
public class EntwurfUnlesbar extends RuntimeException {

    public EntwurfUnlesbar(Throwable ursache) {
        super(EntwurfText.UNLESBAR, ursache);
    }

    public EntwurfUnlesbar(String grund) {
        super(EntwurfText.UNLESBAR + " (" + grund + ")");
    }
}
