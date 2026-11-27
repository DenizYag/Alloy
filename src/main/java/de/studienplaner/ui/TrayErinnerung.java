package de.studienplaner.ui;

import de.studienplaner.service.Erinnerungen;
import de.studienplaner.service.FensterText;
import javafx.application.Platform;

import java.awt.GraphicsEnvironment;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Phase 2 (12): Erinnerungen als Windows-Benachrichtigung am Symbol im Infobereich (Tray). Das Symbol gibt es nur, solange die Option
 * „Erinnerungen“ an ist und es etwas zu melden gab; ein Klick darauf holt das Fenster nach vorn. Ein Zeitgeber (eigener Daemon-Thread, nie der
 * FX-Thread) prüft stündlich, dazu sofort beim Öffnen eines Profils ({@link #jetztPruefen}); beim Beenden wird er gestoppt und das Symbol
 * entfernt. Welche Erinnerungen fällig sind, entscheidet {@link Erinnerungen}; Fehler werden nicht geloggt (Daten bleiben privat).
 */
final class TrayErinnerung {

    /** Abstand der Prüfungen. */
    static final long TAKT_MINUTEN = 60;

    private final Runnable oeffnen;
    private final BooleanSupplier an;
    private final Supplier<List<Erinnerungen.Erinnerung>> faellige;
    private ScheduledExecutorService takt;
    private TrayIcon symbol;

    /**
     * @param oeffnen  holt das Hauptfenster nach vorn (läuft im FX-Thread)
     * @param an       ist die Option im offenen Profil an?
     * @param faellige die fälligen Erinnerungen; sie gelten danach als gemeldet
     */
    TrayErinnerung(Runnable oeffnen, BooleanSupplier an, Supplier<List<Erinnerungen.Erinnerung>> faellige) {
        this.oeffnen = oeffnen;
        this.an = an;
        this.faellige = faellige;
    }

    /** Gibt es einen Tray? (StudienplanerFx startet Spring mit headless=false.) */
    static boolean moeglich() {
        try {
            return !GraphicsEnvironment.isHeadless() && SystemTray.isSupported();
        } catch (RuntimeException | Error keinTray) {
            return false;
        }
    }

    /** Startet die stündliche Prüfung (ohne Tray nichts). */
    void starten() {
        if (!moeglich() || takt != null) {
            return;
        }
        takt = Executors.newSingleThreadScheduledExecutor(arbeit -> {
            Thread t = new Thread(arbeit, "erinnerungen");
            t.setDaemon(true);
            return t;
        });
        takt.scheduleWithFixedDelay(this::pruefen, TAKT_MINUTEN, TAKT_MINUTEN, TimeUnit.MINUTES);
    }

    /** Prüft gleich (im Hintergrund), zum Beispiel nach dem Öffnen eines Profils. */
    void jetztPruefen() {
        if (takt != null) {
            takt.execute(this::pruefen);
        }
    }

    private void pruefen() {
        try {
            if (!an.getAsBoolean()) {
                entfernen();
                return;
            }
            for (Erinnerungen.Erinnerung e : faellige.get()) {
                symbol().displayMessage(e.titel(), e.text(), TrayIcon.MessageType.INFO);
            }
        } catch (Exception | Error uebersprungen) {
            // nächster Versuch beim nächsten Takt
        }
    }

    private synchronized TrayIcon symbol() throws java.awt.AWTException {
        if (symbol == null) {
            TrayIcon neu = new TrayIcon(AppSymbol.awt(32), FensterText.NAME);
            neu.setImageAutoSize(true);
            neu.addActionListener(e -> Platform.runLater(oeffnen));
            SystemTray.getSystemTray().add(neu);
            symbol = neu;
        }
        return symbol;
    }

    private synchronized void entfernen() {
        if (symbol != null) {
            try {
                SystemTray.getSystemTray().remove(symbol);
            } catch (RuntimeException schonWeg) {
                // nichts zu tun
            }
            symbol = null;
        }
    }

    /** Beim Beenden: Zeitgeber stoppen, Symbol entfernen. */
    void anhalten() {
        if (takt != null) {
            takt.shutdownNow();
            takt = null;
        }
        entfernen();
    }
}
