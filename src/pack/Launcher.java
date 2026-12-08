
package pack;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;

import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import java.io.IOException;
import java.net.URI;
import java.net.SocketException;

public class Launcher extends JFrame {

    // ==============================
    // Color palette
    // ==============================

    private static final Color PEACH = Color.decode("#F69A73");
    private static final Color PAPER = Color.WHITE;
    private static final Color FIELD = Color.decode("#E9EFF6");
    private static final Color TEXT = Color.decode("#34434C");
    private static final Color MUTED = Color.decode("#56636D");
    private static final Color SHADOW = Color.decode("#D87D56");
    private static final Color BUTTON_TEXT = Color.decode("#522D20");
    private static final Color HOVER = Color.decode("#F7A783");
    private static final Color ONLINE = Color.decode("#27864A");

    // ==============================
    // Server manager
    // ==============================

    private final ServerManager manager = new ServerManager();

    // ==============================
    // Interface components
    // ==============================

    private final JLabel statusLabel =
            label("● Offline", 13, MUTED);

    private final JTextField httpPort =
            new JTextField("8080");

    private final JTextField udpPort =
            new JTextField("1052");

    private final JLabel localAddress =
            label("—", 14, TEXT);

    private final JLabel networkAddress =
            label("—", 14, TEXT);

    private final JButton startButton =
            new RoundedButton("Start Server", true);

    private final JButton openButton =
            new RoundedButton("Open Chat", false);


    // ==============================
    // Constructor
    // ==============================

    public Launcher() {

        super("LAN Chat — Server Manager");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        // Window background

        JPanel background = new JPanel(new BorderLayout());

        background.setBackground(PEACH);
        background.setBorder(
                new EmptyBorder(30, 30, 30, 30)
        );

        // Main white card

        RoundedPanel card = new RoundedPanel(PAPER, 30);

        card.setLayout(new GridBagLayout());
        card.setBorder(
                new EmptyBorder(28, 28, 28, 28)
        );

        // Header

        JLabel title = label("LAN Chat", 28, TEXT);

        row(card, title, 0, 0);

        row(card, label(
                "LOCAL NETWORK MESSENGER",
                11,
                MUTED
        ), 1, 3);

        // Server status

        JPanel status = new JPanel(new BorderLayout());

        status.setOpaque(false);

        status.add(
                label("Server status", 14, MUTED),
                BorderLayout.WEST
        );

        status.add(
                statusLabel,
                BorderLayout.EAST
        );

        row(card, status, 2, 24);

        // Port settings

        JPanel ports = new JPanel(
                new GridLayout(1, 2, 12, 0)
        );

        ports.setOpaque(false);

        ports.add(portPanel("HTTP PORT", httpPort));
        ports.add(portPanel("UDP PORT", udpPort));

        row(card, ports, 3, 14);

        // Network addresses

        RoundedPanel addresses =
                new RoundedPanel(FIELD, 20);

        addresses.setLayout(
                new GridLayout(4, 1, 0, 5)
        );

        addresses.setBorder(
                new EmptyBorder(14, 16, 14, 16)
        );

        addresses.add(
                label("LOCAL ADDRESS", 11, MUTED)
        );

        addresses.add(localAddress);

        addresses.add(
                label("NETWORK ADDRESS", 11, MUTED)
        );

        addresses.add(networkAddress);

        row(card, addresses, 4, 14);

        // Buttons

        row(card, startButton, 5, 22);

        openButton.setEnabled(false);

        row(card, openButton, 6, 10);

        // Footer

        JPanel footer = new JPanel(new BorderLayout());

        footer.setOpaque(false);

        footer.add(
                label("LAN Chat v1.0.0", 11, MUTED),
                BorderLayout.WEST
        );

        footer.add(
                label("HTTP / UDP", 11, MUTED),
                BorderLayout.EAST
        );

        row(card, footer, 7, 18);

        // Window size

        Dimension size = card.getPreferredSize();

        card.setPreferredSize(new Dimension(
                Math.max(360, size.width),
                size.height
        ));

        background.add(card, BorderLayout.CENTER);

        setContentPane(background);

        // Button actions

        startButton.addActionListener(
                e -> toggleServer()
        );

        openButton.addActionListener(
                e -> openChat()
        );

        // Stop servers when closing the window

        addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosing(WindowEvent e) {
                manager.close();
            }
        });

        pack();
        setLocationRelativeTo(null);

        updateInterface();
    }


    // ==============================
    // Start and stop servers
    // ==============================

    private void toggleServer() {

        try {

            if (manager.isRunning()) {

                manager.close();

            } else {

                int http = readPort(httpPort);
                int udp = readPort(udpPort);

                manager.start(http, udp);
            }

        } catch (IOException | RuntimeException e) {

            JOptionPane.showMessageDialog(
                    this,
                    e.getMessage(),
                    "Server Error",
                    JOptionPane.ERROR_MESSAGE
            );

        } finally {

            updateInterface();
        }
    }


    // ==============================
    // Port validation
    // ==============================

    private int readPort(JTextField field) {

        int port;

        try {

            port = Integer.parseInt(
                    field.getText().trim()
            );

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "Please enter a valid port number."
            );
        }

        if (port < 1 || port > 65535) {

            throw new IllegalArgumentException(
                    "Port must be between 1 and 65535."
            );
        }

        return port;
    }


    // ==============================
    // Update interface
    // ==============================

    private void updateInterface() {

        boolean running = manager.isRunning();

        // Server status

        statusLabel.setText(
                running ? "● Online" : "● Offline"
        );

        statusLabel.setForeground(
                running ? ONLINE : MUTED
        );

        // Start / Stop button

        startButton.setText(
                running ? "Stop Server" : "Start Server"
        );

        // Disable port editing while running

        httpPort.setEnabled(!running);
        udpPort.setEnabled(!running);

        // Browser button

        openButton.setEnabled(running);

        // Local address

        localAddress.setText(
                manager.localAddress()
        );

        // Network address

        networkAddress.setToolTipText(null);

        if (running) {

            try {

                var addresses = manager.networkAddresses();

                networkAddress.setText(
                        addresses.isEmpty()
                                ? "No LAN address found"
                                : addresses.getFirst()
                );

                if (!addresses.isEmpty()) {

                    networkAddress.setToolTipText(
                            String.join(", ", addresses)
                    );
                }

            } catch (SocketException e) {

                networkAddress.setText(
                        "Network address unavailable"
                );
            }

        } else {

            networkAddress.setText("—");
        }
    }


    // ==============================
    // Open chat in browser
    // ==============================

    private void openChat() {

        if (!manager.isRunning()) {
            return;
        }

        try {

            if (!Desktop.isDesktopSupported()
                    || !Desktop.getDesktop().isSupported(
                            Desktop.Action.BROWSE
                    )) {

                throw new IOException(
                        "Browser launch is not supported."
                );
            }

            Desktop.getDesktop().browse(
                    URI.create(manager.localAddress())
            );

        } catch (IOException | RuntimeException e) {

            JOptionPane.showMessageDialog(
                    this,
                    e.getMessage(),
                    "Browser Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }


    // ==============================
    // Layout helper
    // ==============================

    private static void row(
            JPanel parent,
            Component component,
            int y,
            int top
    ) {

        GridBagConstraints c = new GridBagConstraints();

        c.gridx = 0;
        c.gridy = y;
        c.weightx = 1;

        c.fill = GridBagConstraints.HORIZONTAL;

        c.insets = new Insets(top, 0, 0, 0);

        parent.add(component, c);
    }


    // ==============================
    // Label helper
    // ==============================

    private static JLabel label(
            String text,
            int size,
            Color color
    ) {

        JLabel label = new JLabel(text);

        label.setFont(new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                size
        ));

        label.setForeground(color);

        return label;
    }


    // ==============================
    // Port input panel
    // ==============================

    private static JPanel portPanel(
            String name,
            JTextField input
    ) {

        RoundedPanel panel =
                new RoundedPanel(FIELD, 20);

        panel.setLayout(new BorderLayout(0, 5));

        panel.setBorder(
                new EmptyBorder(12, 16, 12, 16)
        );

        input.setFont(new Font(
                Font.SANS_SERIF,
                Font.BOLD,
                18
        ));

        input.setForeground(TEXT);
        input.setCaretColor(TEXT);
        input.setBackground(FIELD);
        input.setDisabledTextColor(MUTED);

        input.setBorder(
                BorderFactory.createEmptyBorder()
        );

        panel.add(
                label(name, 11, MUTED),
                BorderLayout.NORTH
        );

        panel.add(input, BorderLayout.CENTER);

        return panel;
    }


    // ==============================
    // Custom rounded panel
    // ==============================

    private static class RoundedPanel extends JPanel {

        private final Color color;
        private final int radius;

        RoundedPanel(Color color, int radius) {

            this.color = color;
            this.radius = radius;

            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(color);

            g2.fillRoundRect(
                    0,
                    0,
                    getWidth(),
                    getHeight(),
                    radius * 2,
                    radius * 2
            );

            g2.dispose();

            super.paintComponent(g);
        }
    }


    // ==============================
    // Custom rounded button
    // ==============================

    private static class RoundedButton extends JButton {

        private final boolean primary;

        RoundedButton(String text, boolean primary) {

            super(text);

            this.primary = primary;

            setUI(new BasicButtonUI());

            setFont(new Font(
                    Font.SANS_SERIF,
                    Font.BOLD,
                    14
            ));

            setForeground(
                    primary ? BUTTON_TEXT : TEXT
            );

            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setRolloverEnabled(true);

            setCursor(Cursor.getPredefinedCursor(
                    Cursor.HAND_CURSOR
            ));

            setPreferredSize(new Dimension(200, 46));
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            int w = getWidth();
            int h = getHeight();

            int offset = primary ? 4 : 0;

            // Bottom shadow

            if (primary) {

                g2.setColor(SHADOW);

                g2.fillRoundRect(
                        0, 0, w, h, 40, 40
                );
            }

            // Button background

            if (!isEnabled()) {

                g2.setColor(FIELD);

            } else if (primary) {

                g2.setColor(
                        getModel().isRollover()
                                ? HOVER
                                : PEACH
                );

            } else {

                g2.setColor(
                        getModel().isRollover()
                                ? FIELD.darker()
                                : FIELD
                );
            }

            g2.fillRoundRect(
                    0,
                    0,
                    w,
                    h - offset,
                    40,
                    40
            );

            g2.dispose();

            super.paintComponent(g);
        }
    }


    // ==============================
    // Application entry point
    // ==============================

    public static void main(String[] args) {

        SwingUtilities.invokeLater(
                () -> new Launcher().setVisible(true)
        );
    }
}
