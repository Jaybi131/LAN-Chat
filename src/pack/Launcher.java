
package pack;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import java.net.URI;
import java.util.concurrent.ExecutionException;

public final class Launcher extends JFrame {

    // Design

    private static final Color PEACH = Color.decode("#F69A73");
    private static final Color FIELD = Color.decode("#E9EFF6");
    private static final Color TEXT = Color.decode("#34434C");
    private static final Color MUTED = Color.decode("#56636D");
    private static final Color SHADOW = Color.decode("#D87D56");
    private static final Color BUTTON_TEXT = Color.decode("#522D20");
    private static final Color HOVER = Color.decode("#F7A783");
    private static final Color ONLINE = Color.decode("#27864A");

    private final ServerManager manager = new ServerManager();


    // Access modes

    private enum AccessMode {

        LAN("Local Network"),
        PRIVATE("Private Internet"),
        PUBLIC("Public Internet");

        private final String title;

        AccessMode(String title) {
            this.title = title;
        }

        @Override
        public String toString() {
            return title;
        }
    }


    // Interface components

    private final JComboBox<AccessMode> modeBox =
        new JComboBox<>(AccessMode.values());

    private final JTextField httpPort = field("8080", true);
    private final JTextField udpPort = field("1052", true);
    private final JTextField emails = field("", true);

    private final JTextField localAddress = field("—", false);
    private final JTextField remoteAddress = field("—", false);

    private final JLabel serverStatus =
        label("● Offline", 13, MUTED);

    private final JLabel tunnelStatus =
        label("● Offline", 13, MUTED);

    private final JLabel remoteTitle =
        label("NETWORK ADDRESS", 11, MUTED);

    private final JButton startButton =
        new RoundedButton("Start Server", true);

    private final JButton openButton =
        new RoundedButton("Open Chat", false);

    private final JButton copyButton =
        new RoundedButton("Copy URL", false);

    private final JPanel emailPanel =
        tile("ALLOWED EMAILS (comma-separated)", emails);

    private final JPanel tunnelRow =
        statusRow("Cloudflare tunnel", tunnelStatus);

    private boolean busy, closeRequested;

    private final Timer timer = new Timer(1000, e -> {

        if (!busy)
            updateInterface();
    });


    // Constructor

    public Launcher() {

        super("LAN Chat — Server Manager");

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        setResizable(false);


        // Background

        JPanel outer = new JPanel(new BorderLayout());

        outer.setBackground(PEACH);

        outer.setBorder(
            new EmptyBorder(28, 28, 28, 28)
        );


        // White card

        JPanel card = new RoundedPanel(Color.WHITE, 54);

        card.setBorder(
            new EmptyBorder(26, 26, 26, 26)
        );

        card.setLayout(new GridBagLayout());

        outer.add(card);

        setContentPane(outer);


        // Layout

        GridBagConstraints g = new GridBagConstraints();

        g.gridx = 0;
        g.gridy = 0;
        g.weightx = 1;

        g.fill = GridBagConstraints.HORIZONTAL;

        g.insets = new Insets(0, 0, 10, 0);


        // Title

        JLabel title = label("LAN Chat", 27, TEXT);

        title.setFont(
            title.getFont().deriveFont(Font.BOLD)
        );

        addRow(card, title, g);

        addRow(
            card,
            label("NETWORK MESSENGER", 11, MUTED),
            g
        );

        addRow(card, modeBox, g);


        // Server status

        addRow(
            card,
            statusRow("Server status", serverStatus),
            g
        );

        addRow(card, tunnelRow, g);


        // Ports

        JPanel ports = new JPanel(
            new GridLayout(1, 2, 10, 0)
        );

        ports.setOpaque(false);

        ports.add(tile("HTTP PORT", httpPort));

        ports.add(tile("UDP PORT", udpPort));

        addRow(card, ports, g);


        // Email addresses

        addRow(card, emailPanel, g);


        // Network addresses

        JPanel addresses = new RoundedPanel(FIELD, 36);

        addresses.setBorder(
            new EmptyBorder(12, 14, 12, 14)
        );

        addresses.setLayout(
            new BoxLayout(addresses, BoxLayout.Y_AXIS)
        );

        addresses.add(label("LOCAL ADDRESS", 11, MUTED));

        addresses.add(localAddress);

        addresses.add(Box.createVerticalStrut(6));

        addresses.add(remoteTitle);

        addresses.add(remoteAddress);

        addRow(card, addresses, g);

        addRow(card, startButton, g);


        // Action buttons

        JPanel actions = new JPanel(
            new GridLayout(1, 2, 10, 0)
        );

        actions.setOpaque(false);

        actions.add(openButton);

        actions.add(copyButton);

        addRow(card, actions, g);


        // Footer

        addRow(
            card,
            statusRow(
                "LAN Chat v2.1.0",
                label("HTTP / UDP", 11, MUTED)
            ),
            g
        );


        // Event listeners

        modeBox.addActionListener(e -> {

            updateInterface();

            pack();
        });

        startButton.addActionListener(e -> {

            if (busy) return;

            if (manager.isRunning())
                stopServer();
            else
                startServer();
        });

        openButton.addActionListener(e -> openChat());

        copyButton.addActionListener(e -> copyAddress());


        // Window lifecycle

        addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosing(WindowEvent e) {

                closeRequested = true;

                if (!busy)
                    stopServer();
            }
        });

        Runtime.getRuntime().addShutdownHook(
            new Thread(manager::close)
        );

        updateInterface();

        pack();

        setLocationRelativeTo(null);

        timer.start();
    }


    // Selected access mode

    private AccessMode selectedMode() {

        return (AccessMode) modeBox.getSelectedItem();
    }


    // Start server

    private void startServer() {

        final int h, u;

        try {

            h = readPort(httpPort);
            u = readPort(udpPort);

        } catch (IllegalArgumentException e) {

            showError(e);

            return;
        }

        AccessMode access = selectedMode();

        String recipients = access == AccessMode.PRIVATE

            ? emails.getText().trim()

            : null;


        // Require email in private mode

        if (access == AccessMode.PRIVATE
                && recipients.isEmpty()) {

            showError(
                new IllegalArgumentException(
                    "Enter at least one email."
                )
            );

            return;
        }


        // Confirm public access

        if (access == AccessMode.PUBLIC) {

            int answer = JOptionPane.showConfirmDialog(

                this,

                "Anyone with the URL can read and send chat messages.\n"
                    + "Start public test server without email authentication?",

                "Public Internet",

                JOptionPane.YES_NO_OPTION,

                JOptionPane.WARNING_MESSAGE
            );

            if (answer != JOptionPane.YES_OPTION)
                return;
        }


        // Select underlying server mode

        ServerManager.Mode mode = access == AccessMode.LAN

            ? ServerManager.Mode.LAN

            : ServerManager.Mode.INTERNET;

        busy = true;

        updateInterface();


        // Start server in background

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground()
                throws Exception {

                manager.start(h, u, mode, recipients);

                return null;
            }

            @Override
            protected void done() {

                finishWork(this);
            }

        }.execute();
    }


    // Stop server

    private void stopServer() {

        busy = true;

        updateInterface();

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() {

                manager.close();

                return null;
            }

            @Override
            protected void done() {

                finishWork(this);
            }

        }.execute();
    }


    // Finish background operation

    private void finishWork(
        SwingWorker<Void, Void> worker
    ) {

        try {

            worker.get();

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            showError(e);

        } catch (ExecutionException e) {

            showError(e.getCause());

        } finally {

            busy = false;
        }

        updateInterface();

        if (closeRequested) {

            if (manager.isRunning()) {

                stopServer();

            } else {

                timer.stop();

                dispose();
            }
        }
    }


    // Update interface

    private void updateInterface() {

        AccessMode access = selectedMode();

        boolean internet = access != AccessMode.LAN;

        emailPanel.setVisible(
            access == AccessMode.PRIVATE
        );

        tunnelRow.setVisible(internet);

        remoteTitle.setText(
            internet ? "PUBLIC ADDRESS" : "NETWORK ADDRESS"
        );


        // Starting or stopping

        if (busy) {

            modeBox.setEnabled(false);

            httpPort.setEnabled(false);

            udpPort.setEnabled(false);

            emails.setEnabled(false);

            startButton.setEnabled(false);

            openButton.setEnabled(false);

            copyButton.setEnabled(false);

            serverStatus.setText("● Working…");

            serverStatus.setForeground(MUTED);

            tunnelStatus.setText("● Working…");

            tunnelStatus.setForeground(MUTED);

            startButton.setText("Please wait…");

            return;
        }


        // Server state

        boolean running = manager.isRunning();

        boolean tunnelRunning =
            internet && manager.isTunnelRunning();

        modeBox.setEnabled(!running);

        httpPort.setEnabled(!running);

        udpPort.setEnabled(!running);

        emails.setEnabled(!running);

        startButton.setEnabled(true);

        startButton.setText(
            running ? "Stop Server" : "Start Server"
        );

        serverStatus.setText(
            running ? "● Online" : "● Offline"
        );

        serverStatus.setForeground(
            running ? ONLINE : MUTED
        );


        // Tunnel state

        tunnelStatus.setText(

            tunnelRunning

                ? "● Started"

                : running && internet

                    ? "● Stopped"

                    : "● Offline"
        );

        tunnelStatus.setForeground(
            tunnelRunning ? ONLINE : MUTED
        );


        // Remote address

        String remote = "";
        String tooltip = null;

        if (running) {

            if (internet) {

                remote = manager.publicAddress();

            } else {

                try {

                    var addresses =
                        manager.networkAddresses();

                    if (!addresses.isEmpty()) {

                        remote = addresses.getFirst();

                        tooltip =
                            String.join(" | ", addresses);
                    }

                } catch (java.net.SocketException e) {

                    tooltip = e.getMessage();
                }
            }
        }

        setAddress(
            localAddress,
            manager.localAddress()
        );

        setAddress(remoteAddress, remote);

        remoteAddress.setToolTipText(
            tooltip == null ? remote : tooltip
        );

        openButton.setEnabled(
            running && (!internet || !remote.isEmpty())
        );

        copyButton.setEnabled(
            !remote.isEmpty()
        );
    }


    // Display address

    private static void setAddress(
        JTextField field,
        String address
    ) {

        String value = address.isEmpty()
            ? "—"
            : address;

        if (!value.equals(field.getText())) {

            field.setText(value);

            field.setCaretPosition(0);
        }
    }


    // Open chat

    private void openChat() {

        String address = selectedMode() == AccessMode.LAN

            ? manager.localAddress()

            : manager.publicAddress();

        if (address.isEmpty()) return;

        try {

            if (!Desktop.isDesktopSupported()
                || !Desktop.getDesktop()
                    .isSupported(Desktop.Action.BROWSE))

                throw new IllegalStateException(
                    "Browser opening unavailable. Use Copy URL."
                );

            Desktop.getDesktop().browse(
                URI.create(address)
            );

        } catch (Exception e) {

            showError(e);
        }
    }


    // Copy address

    private void copyAddress() {

        String address = remoteAddress.getText();

        if (address.equals("—")) return;

        try {

            Toolkit.getDefaultToolkit()
                .getSystemClipboard()
                .setContents(
                    new StringSelection(address),
                    null
                );

        } catch (RuntimeException e) {

            showError(e);
        }
    }


    // Error handling

    private void showError(Throwable e) {

        JOptionPane.showMessageDialog(

            this,

            e.getMessage() == null
                ? e.toString()
                : e.getMessage(),

            "Server error",

            JOptionPane.ERROR_MESSAGE
        );
    }


    // Port validation

    private static int readPort(JTextField field) {

        try {

            int port = Integer.parseInt(
                field.getText().trim()
            );

            if (port >= 1 && port <= 65535)
                return port;

        } catch (NumberFormatException ignored) {
        }

        throw new IllegalArgumentException(
            "Port must be between 1 and 65535."
        );
    }


    // Layout helper

    private static void addRow(
        JPanel panel,
        Component component,
        GridBagConstraints g
    ) {

        panel.add(component, g);

        g.gridy++;
    }


    // Label

    private static JLabel label(
        String value,
        int size,
        Color color
    ) {

        JLabel label = new JLabel(value);

        label.setFont(
            new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                size
            )
        );

        label.setForeground(color);

        return label;
    }


    // Text field

    private static JTextField field(
        String value,
        boolean editable
    ) {

        JTextField f = new JTextField(value, 16);

        f.setEditable(editable);

        f.setOpaque(false);

        f.setBorder(
            new EmptyBorder(4, 0, 4, 0)
        );

        f.setFont(
            new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                14
            )
        );

        f.setForeground(TEXT);

        f.setMaximumSize(
            new Dimension(Integer.MAX_VALUE, 32)
        );

        return f;
    }


    // Rounded information tile

    private static JPanel tile(
        String title,
        JTextField input
    ) {

        JPanel p = new RoundedPanel(FIELD, 36);

        p.setBorder(
            new EmptyBorder(10, 14, 10, 14)
        );

        p.setLayout(new BorderLayout());

        p.add(
            label(title, 11, MUTED),
            BorderLayout.NORTH
        );

        p.add(input, BorderLayout.CENTER);

        return p;
    }


    // Status row

    private static JPanel statusRow(
        String title,
        JLabel value
    ) {

        JPanel p = new JPanel(
            new BorderLayout(8, 0)
        );

        p.setOpaque(false);

        p.add(
            label(title, 13, MUTED),
            BorderLayout.WEST
        );

        p.add(value, BorderLayout.EAST);

        return p;
    }


    // Rounded panel

    private static final class RoundedPanel extends JPanel {

        private final Color color;
        private final int radius;

        RoundedPanel(Color color, int radius) {

            this.color = color;

            this.radius = radius;

            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D p = (Graphics2D) g.create();

            p.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            p.setColor(color);

            p.fillRoundRect(
                0, 0,
                getWidth(),
                getHeight(),
                radius,
                radius
            );

            p.dispose();

            super.paintComponent(g);
        }
    }


    // Rounded button

    private static final class RoundedButton extends JButton {

        private final boolean primary;

        RoundedButton(String text, boolean primary) {

            super(text);

            this.primary = primary;

            setContentAreaFilled(false);

            setBorderPainted(false);

            setOpaque(false);

            setForeground(
                primary ? BUTTON_TEXT : TEXT
            );

            setFont(
                new Font(
                    Font.SANS_SERIF,
                    Font.BOLD,
                    14
                )
            );

            setPreferredSize(
                new Dimension(150, 44)
            );

            setCursor(
                Cursor.getPredefinedCursor(
                    Cursor.HAND_CURSOR
                )
            );
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D p = (Graphics2D) g.create();

            p.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            int h = getHeight();
            int w = getWidth();

            if (primary && isEnabled()) {

                p.setColor(SHADOW);

                p.fillRoundRect(
                    0, 0, w, h, 36, 36
                );
            }

            p.setColor(

                !isEnabled()

                    ? FIELD

                    : primary

                        ? (getModel().isRollover()
                            ? HOVER
                            : PEACH)

                        : FIELD
            );

            p.fillRoundRect(
                0,
                0,
                w,
                primary && isEnabled() ? h - 4 : h,
                36,
                36
            );

            p.dispose();

            super.paintComponent(g);
        }
    }


    // Entry point

    public static void main(String[] args) {

        SwingUtilities.invokeLater(
            () -> new Launcher().setVisible(true)
        );
    }
}
