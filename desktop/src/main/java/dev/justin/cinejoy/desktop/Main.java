package dev.justin.cinejoy.desktop;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.plaf.ColorUIResource;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Locale;

/**
 * CineJoy desktop entry point: a dark Swing window listing the user's media
 * sources (same JSON storage shape as the Android app) with add / play /
 * remove / settings actions.
 */
public final class Main extends JFrame {

    private static final Color DARK_BACKGROUND = new Color(18, 18, 18);
    private static final Color DARK_FOREGROUND = new Color(232, 232, 232);
    private static final Color ACCENT = new Color(229, 9, 20);

    private final SourceStore sourceStore = new SourceStore();
    private final SettingsStore settingsStore = new SettingsStore();

    private final DefaultListModel<SourceStore.Source> listModel = new DefaultListModel<>();
    private final JList<SourceStore.Source> sourceList = new JList<>(listModel);
    private final JButton playButton = new JButton("Play");
    private final JButton removeButton = new JButton("Remove");

    public Main() {
        super("CineJoy");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        JButton addButton = new JButton("Add source");
        addButton.addActionListener(e -> onAdd());
        playButton.addActionListener(e -> onPlay());
        removeButton.addActionListener(e -> onRemove());
        JButton settingsButton = new JButton("Settings");
        settingsButton.addActionListener(e -> onSettings());
        toolbar.add(addButton);
        toolbar.add(playButton);
        toolbar.add(removeButton);
        toolbar.add(settingsButton);
        add(toolbar, BorderLayout.NORTH);

        sourceList.setVisibleRowCount(12);
        sourceList.setBackground(DARK_BACKGROUND);
        sourceList.setForeground(DARK_FOREGROUND);
        sourceList.setSelectionBackground(ACCENT);
        sourceList.setSelectionForeground(Color.WHITE);
        sourceList.setCellRenderer(new SourceCellRenderer());
        sourceList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    onPlay();
                }
            }
        });
        add(new JScrollPane(sourceList), BorderLayout.CENTER);

        JLabel statusLabel = new JLabel("Data directory: " + SourceStore.dataDirectory());
        statusLabel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        add(statusLabel, BorderLayout.SOUTH);

        setSize(640, 480);
        setLocationRelativeTo(null);

        refresh();
    }

    public static void main(String[] args) {
        applyDarkTheme();
        SwingUtilities.invokeLater(() -> new Main().setVisible(true));
    }

    /**
     * Best-effort dark theme: overrides any default L&F color whose key looks
     * like a background / foreground / selection color. Must never crash.
     */
    private static void applyDarkTheme() {
        try {
            // Copy keys first: mutating UIManager while iterating is unsafe.
            for (Object key : new ArrayList<>(UIManager.getLookAndFeelDefaults().keySet())) {
                Object value = UIManager.getLookAndFeelDefaults().get(key);
                if (!(value instanceof ColorUIResource)) {
                    continue;
                }
                String keyText = String.valueOf(key).toLowerCase(Locale.ROOT);
                if (keyText.contains("selectionbackground")) {
                    UIManager.put(key, new ColorUIResource(ACCENT));
                } else if (keyText.contains("background")) {
                    UIManager.put(key, new ColorUIResource(DARK_BACKGROUND));
                } else if (keyText.contains("foreground")) {
                    UIManager.put(key, new ColorUIResource(DARK_FOREGROUND));
                }
            }
        } catch (RuntimeException e) {
            System.err.println("CineJoy: theming skipped: " + e.getMessage());
        }
    }

    private void onAdd() {
        String name = JOptionPane.showInputDialog(this, "Source name:", "Add source",
                JOptionPane.PLAIN_MESSAGE);
        if (name == null) {
            return; // cancelled
        }
        name = name.trim();
        if (name.isEmpty()) {
            return;
        }
        String url = JOptionPane.showInputDialog(this, "Source URL:", "Add source",
                JOptionPane.PLAIN_MESSAGE);
        if (url == null) {
            return; // cancelled
        }
        url = url.trim();
        if (url.isEmpty()) {
            return;
        }
        if (!url.contains("://")) {
            url = "http://" + url;
        }
        sourceStore.add(name, url);
        refresh();
    }

    private void onPlay() {
        SourceStore.Source source = sourceList.getSelectedValue();
        if (source == null) {
            JOptionPane.showMessageDialog(this, "Add a source first, then select it to play.",
                    "CineJoy", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        PlayerWindow.open(this, source.getName(), source.getUrl(),
                settingsStore.getNetworkCachingSeconds());
    }

    private void onRemove() {
        SourceStore.Source source = sourceList.getSelectedValue();
        if (source == null) {
            JOptionPane.showMessageDialog(this, "Select a source to remove.",
                    "CineJoy", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Remove \"" + source.getName() + "\"?", "Remove source",
                JOptionPane.YES_NO_OPTION);
        if (choice == JOptionPane.YES_OPTION) {
            sourceStore.remove(source.getId());
            refresh();
        }
    }

    private void onSettings() {
        String input = JOptionPane.showInputDialog(this,
                "Network caching seconds (0-120):", settingsStore.getNetworkCachingSeconds());
        if (input == null) {
            return; // cancelled
        }
        try {
            int seconds = Integer.parseInt(input.trim());
            settingsStore.setNetworkCachingSeconds(seconds); // clamped inside
            JOptionPane.showMessageDialog(this,
                    "Network caching set to " + settingsStore.getNetworkCachingSeconds() + " seconds.",
                    "Settings", JOptionPane.INFORMATION_MESSAGE);
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Please enter a whole number between 0 and 120.",
                    "Settings", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void refresh() {
        listModel.clear();
        for (SourceStore.Source source : sourceStore.load()) {
            listModel.addElement(source);
        }
        boolean empty = listModel.isEmpty();
        playButton.setEnabled(!empty);
        removeButton.setEnabled(!empty);
    }

    /** Renders each source as "name - url" in the dark list colors. */
    private static final class SourceCellRenderer extends JLabel
            implements javax.swing.ListCellRenderer<SourceStore.Source> {

        private SourceCellRenderer() {
            setOpaque(true);
        }

        @Override
        public java.awt.Component getListCellRendererComponent(
                JList<? extends SourceStore.Source> list, SourceStore.Source value, int index,
                boolean selected, boolean focused) {
            setText(value.getName() + "  -  " + value.getUrl());
            if (selected) {
                setBackground(ACCENT);
                setForeground(Color.WHITE);
            } else {
                setBackground(DARK_BACKGROUND);
                setForeground(DARK_FOREGROUND);
            }
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return this;
        }
    }
}
