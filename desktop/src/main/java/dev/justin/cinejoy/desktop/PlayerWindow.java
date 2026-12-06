package dev.justin.cinejoy.desktop;

import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery;
import uk.co.caprica.vlcj.player.component.EmbeddedMediaPlayerComponent;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Frame;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * A native video playback window built on vlcj's EmbeddedMediaPlayerComponent
 * (which wraps libVLC from an installed VLC Media Player).
 *
 * <p>The component is created and released on the EDT, as vlcj requires.</p>
 */
public final class PlayerWindow {

    private static final String VLC_REQUIRED_MESSAGE =
            "VLC Media Player is required for desktop playback.\n"
            + "Install it from https://www.videolan.org/vlc/ and try again.";

    private PlayerWindow() {
    }

    /**
     * Opens a playback window for the given URL, or shows a friendly dialog if
     * the native VLC libraries cannot be found.
     */
    public static void open(Frame owner, String title, String url, int networkCachingSeconds) {
        boolean found = new NativeDiscovery().discover();
        if (!found) {
            JOptionPane.showMessageDialog(owner, VLC_REQUIRED_MESSAGE,
                    "VLC not found", JOptionPane.ERROR_MESSAGE);
            return;
        }
        SwingUtilities.invokeLater(() -> createAndShow(owner, title, url, networkCachingSeconds));
    }

    private static void createAndShow(Frame owner, String title, String url, int networkCachingSeconds) {
        EmbeddedMediaPlayerComponent component =
                new EmbeddedMediaPlayerComponent("--network-caching=" + (networkCachingSeconds * 1000));

        JFrame frame = new JFrame(title);
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setSize(900, 560);
        frame.setLocationRelativeTo(owner);
        frame.setLayout(new BorderLayout());
        // EmbeddedMediaPlayerComponent IS the video surface.
        frame.add(component, BorderLayout.CENTER);

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                // Stop + release on the same (EDT) thread that created the component.
                component.mediaPlayer().controls().stop();
                component.release();
                frame.dispose();
            }
        });

        installFullscreenToggle(frame.getRootPane(), component);
        component.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    toggleFullscreen(component);
                }
            }
        });

        frame.setVisible(true);
        // Start playback once the window (and native video surface) is visible.
        SwingUtilities.invokeLater(() -> component.mediaPlayer().media().play(url));
    }

    private static void installFullscreenToggle(JRootPane rootPane, EmbeddedMediaPlayerComponent component) {
        JComponent content = rootPane;
        content.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "toggleFullscreen");
        content.getActionMap().put("toggleFullscreen", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                toggleFullscreen(component);
            }
        });
    }

    private static void toggleFullscreen(EmbeddedMediaPlayerComponent component) {
        component.mediaPlayer().fullScreen().toggle();
    }
}
