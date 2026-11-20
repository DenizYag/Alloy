package de.studienplaner.ui;

import de.studienplaner.service.ProduktivText;
import javafx.application.Platform;

import java.awt.GraphicsEnvironment;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;

/**
 * Das Symbol im Infobereich (Tray) von Windows: Menü „Öffnen“, „Widget an/aus“, „Beenden“, Doppelklick öffnet. Nur, wenn das System einen Tray hat
 * und Java nicht headless läuft ({@link #moeglich}); sonst minimiert „–“ wie gewohnt. AWT-Ereignisse laufen über {@link Platform#runLater} in den
 * FX-Thread. Kein Autostart mit Windows.
 */
final class TraySteuerung {

    private final TrayIcon symbol;

    private TraySteuerung(TrayIcon symbol) {
        this.symbol = symbol;
    }

    /** Gibt es einen Tray? (Spring Boot würde headless setzen; StudienplanerFx startet Spring mit headless=false.) */
    static boolean moeglich() {
        try {
            return !GraphicsEnvironment.isHeadless() && SystemTray.isSupported();
        } catch (RuntimeException | Error keinTray) {
            return false;
        }
    }

    /** Legt das Symbol an; leer, wenn es keinen Tray gibt oder das Anlegen scheitert. */
    static java.util.Optional<TraySteuerung> anlegen(Runnable oeffnen, Runnable widget, Runnable beenden) {
        if (!moeglich()) {
            return java.util.Optional.empty();
        }
        try {
            PopupMenu menue = new PopupMenu();
            menue.add(eintrag(ProduktivText.TRAY_OEFFNEN, oeffnen));
            menue.add(eintrag(ProduktivText.TRAY_WIDGET, widget));
            menue.addSeparator();
            menue.add(eintrag(ProduktivText.TRAY_BEENDEN, beenden));
            TrayIcon icon = new TrayIcon(bild(), "Studienplaner", menue);
            icon.setImageAutoSize(true);
            icon.addActionListener(e -> Platform.runLater(oeffnen));
            SystemTray.getSystemTray().add(icon);
            return java.util.Optional.of(new TraySteuerung(icon));
        } catch (Exception | Error keinTray) {
            return java.util.Optional.empty();
        }
    }

    private static MenuItem eintrag(String text, Runnable aktion) {
        MenuItem m = new MenuItem(text);
        m.addActionListener(e -> Platform.runLater(aktion));
        return m;
    }

    /** Das App-Symbol in Tray-Größe (AWT kennt kein CSS). */
    private static BufferedImage bild() {
        return AppSymbol.awt(32);
    }

    /** Kurze Meldung am Symbol ("Das Widget läuft weiter."). */
    void melden(String text) {
        symbol.displayMessage("Studienplaner", text, TrayIcon.MessageType.NONE);
    }

    void entfernen() {
        try {
            SystemTray.getSystemTray().remove(symbol);
        } catch (RuntimeException schonWeg) {
            // nichts zu tun
        }
    }
}
