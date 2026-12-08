package pack;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;

public class Server1 implements Runnable, AutoCloseable {
    static final int MAX_TEXT_BYTES = 1024;
    static final String NOT_JOINED = "ERROR: Nicht angemeldet.";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private record User(String nickname, long lastSeen) {}

    private final DatagramSocket socket;
    private final long idleTimeout;
    private final Map<SocketAddress, User> users = new LinkedHashMap<>();
    private final Deque<String> history = new ArrayDeque<>();

    public Server1(InetSocketAddress address) throws SocketException {
        this(address, Duration.ofSeconds(30));
    }

    Server1(InetSocketAddress address, Duration idleTimeout) throws SocketException {
        this.idleTimeout = idleTimeout.toNanos();
        socket = new DatagramSocket(address);
        socket.setSoTimeout(250);
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.out.println("Argumente: <address> <port>");
            return;
        }

        InetSocketAddress address =
            new InetSocketAddress(args[0], Integer.parseInt(args[1]));

        try (Server1 server = new Server1(address)) {
            System.out.println("UDP: " + server.port());
            server.run();
        }
    }

    public int port() {
        return socket.getLocalPort();
    }

    @Override
    public void run() {
        byte[] buffer = new byte[MAX_TEXT_BYTES + 1];

        while (!socket.isClosed()) {
            removeInactiveUsers();
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

            try {
                socket.receive(packet);
                SocketAddress sender = packet.getSocketAddress();

                if (packet.getLength() > MAX_TEXT_BYTES) {
                    send(sender, "ERROR: Maximal 1024 UTF-8-Bytes.");
                    continue;
                }

                String text = new String(
                    packet.getData(), packet.getOffset(), packet.getLength(), UTF_8
                );

                if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
                    send(sender, "ERROR: Bitte eine einzelne Zeile senden.");
                    continue;
                }

                handle(sender, text);
            } catch (SocketTimeoutException ignored) {
                // Der nächste Schleifendurchlauf prüft inaktive Teilnehmer.
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    System.err.println("UDP: " + e.getMessage());
                }
            }
        }
    }

    private void handle(SocketAddress sender, String text) {
        if (text.startsWith("JOIN ")) {
            join(sender, text.substring(5).trim());
            return;
        }

        User user = users.get(sender);
        if (user == null) {
            send(sender, NOT_JOINED);
            return;
        }

        users.put(sender, new User(user.nickname(), System.nanoTime()));

        switch (text) {
            case "PING" -> send(sender, "PONG");
            case "LEAVE" -> {
                users.remove(sender);
                announce(user.nickname() + " hat den Chat verlassen.", null);
                broadcast(roster(), null);
            }
            case "/users" -> send(sender, roster());
            case "/history" -> history.forEach(line -> send(sender, line));
            default -> chat(sender, user.nickname(), text);
        }
    }

    private void join(SocketAddress sender, String nickname) {
        User current = users.get(sender);

        if (current != null && current.nickname().equals(nickname)) {
            users.put(sender, new User(nickname, System.nanoTime()));
            send(sender, "JOIN_OK");
            return;
        }

        if (!nickname.matches("[A-Za-z0-9_]{3,16}")) {
            send(sender, "ERROR: Ungültiger Benutzername.");
        } else if (current != null) {
            send(sender, "ERROR: Bereits registriert.");
        } else if (users.values().stream().anyMatch(user -> user.nickname().equals(nickname))) {
            send(sender, "ERROR: Benutzername bereits vergeben.");
        } else {
            users.put(sender, new User(nickname, System.nanoTime()));

            send(sender, "JOIN_OK");
            send(sender, roster());
            history.forEach(line -> send(sender, line));

            announce(nickname + " ist dem Chat beigetreten.", sender);
            broadcast(roster(), sender);
        }
    }

    private void chat(SocketAddress sender, String nickname, String text) {
        String[] parts = text.split(" ", 2);
        String argument = parts.length == 2 ? parts[1] : "";

        String message = switch (parts[0]) {
            case "/reverse" -> new StringBuilder(argument).reverse().toString();
            case "/lower" -> argument.toLowerCase(Locale.ROOT);
            default -> text;
        };

        if (message.isBlank()) {
            send(sender, "ERROR: Bitte eine Nachricht eingeben.");
            return;
        }

        if (text.startsWith("/") && !parts[0].equals("/reverse") && !parts[0].equals("/lower")) {
            send(sender, "ERROR: Unbekannter Befehl.");
            return;
        }

        String line = "[" + LocalTime.now().format(TIME) + "] " + nickname + ": " + message;

        if (history.size() == 50) {
            history.removeFirst();
        }
        history.addLast(line);

        broadcast(line, null);
    }

    private void removeInactiveUsers() {
        long now = System.nanoTime();
        List<String> expired = new ArrayList<>();

        users.values().removeIf(user -> {
            if (now - user.lastSeen() < idleTimeout) {
                return false;
            }
            expired.add(user.nickname());
            return true;
        });

        if (!expired.isEmpty()) {
            expired.forEach(name -> announce(name + " hat die Verbindung verloren.", null));
            broadcast(roster(), null);
        }
    }

    private String roster() {
        String names = users.values().stream()
            .map(User::nickname)
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .collect(Collectors.joining(", "));

        return "USERS " + names;
    }

    private void announce(String message, SocketAddress except) {
        System.out.println(message);
        broadcast(message, except);
    }

    private void broadcast(String message, SocketAddress except) {
        for (SocketAddress address : users.keySet()) {
            if (!address.equals(except)) {
                send(address, message);
            }
        }
    }

    private void send(SocketAddress address, String text) {
        byte[] data = text.getBytes(UTF_8);

        try {
            socket.send(new DatagramPacket(data, data.length, address));
        } catch (IOException e) {
            if (!socket.isClosed()) {
                System.err.println("UDP send: " + e.getMessage());
            }
        }
    }

    @Override
    public void close() {
        socket.close();
    }
}