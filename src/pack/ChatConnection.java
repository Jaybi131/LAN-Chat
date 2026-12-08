package pack;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.PortUnreachableException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

import static java.nio.charset.StandardCharsets.UTF_8;

final class ChatConnection implements AutoCloseable {
    private final DatagramSocket socket;
    private final LinkedBlockingDeque<String> inbox = new LinkedBlockingDeque<>(256);
    private volatile String error = "Chat-Sitzung beendet.";

    private ChatConnection(DatagramSocket socket) {
        this.socket = socket;
    }

    static ChatConnection join(InetSocketAddress server, String nickname) throws IOException {
        ChatConnection client = new ChatConnection(new DatagramSocket());

        try {
            client.socket.connect(server);
            client.socket.setReceiveBufferSize(256 * 1024);
            client.send("JOIN " + nickname.trim());
            client.awaitJoin();
            client.socket.setSoTimeout(500);

            Thread.startVirtualThread(client::listen);
            return client;
        } catch (SocketTimeoutException | PortUnreachableException e) {
            client.close();
            throw new SocketTimeoutException("Server1 antwortet nicht.");
        } catch (IOException | RuntimeException e) {
            client.close();
            throw e;
        }
    }

    private void awaitJoin() throws IOException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        byte[] buffer = new byte[65507];
        long remaining;

        while ((remaining = deadline - System.nanoTime()) > 0) {
            socket.setSoTimeout((int) Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining)));
            String answer = receive(buffer);

            if (answer.equals("JOIN_OK")) {
                return;
            }
            if (answer.startsWith("ERROR: ")) {
                throw new IOException(answer);
            }

            inbox.offerLast(answer);
        }

        throw new SocketTimeoutException();
    }

    synchronized void send(String message) throws IOException {
        byte[] data = message.getBytes(UTF_8);
        if (data.length > Server1.MAX_TEXT_BYTES) {
            throw new IOException("Maximal 1024 UTF-8-Bytes.");
        }

        socket.send(new DatagramPacket(data, data.length));
    }

    List<String> readMessages() throws InterruptedException {
        String first = inbox.poll(600, TimeUnit.MILLISECONDS);
        if (first == null) {
            return List.of();
        }

        List<String> messages = new ArrayList<>();
        messages.add(first);
        inbox.drainTo(messages);
        return messages;
    }

    boolean isOpen() {
        return !socket.isClosed();
    }

    String error() {
        return error;
    }

    private void listen() {
        byte[] buffer = new byte[65507];
        long lastPong = System.nanoTime();
        long lastPing = lastPong;

        try {
            while (isOpen()) {
                long now = System.nanoTime();

                if (now - lastPong >= TimeUnit.SECONDS.toNanos(25)) {
                    throw new IOException("Verbindung verloren.");
                }
                if (now - lastPing >= TimeUnit.SECONDS.toNanos(10)) {
                    send("PING");
                    lastPing = now;
                }

                String message;
                try {
                    message = receive(buffer);
                } catch (SocketTimeoutException ignored) {
                    continue;
                }

                if (message.equals("PONG")) {
                    lastPong = System.nanoTime();
                } else if (message.equals(Server1.NOT_JOINED)) {
                    throw new IOException("Verbindung verloren. Bitte erneut beitreten.");
                } else if (!inbox.offerLast(message)) {
                    inbox.pollFirst();
                    inbox.offerLast(message);
                }
            }
        } catch (IOException e) {
            if (isOpen()) {
                error = e.getMessage();
            }
        } finally {
            close();
        }
    }

    private String receive(byte[] buffer) throws IOException {
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        socket.receive(packet);
        return new String(packet.getData(), packet.getOffset(), packet.getLength(), UTF_8);
    }

    @Override
    public synchronized void close() {
        if (isOpen()) {
            try (socket) {
                send("LEAVE");
            } catch (IOException ignored) {
                // Server1 entfernt den Benutzer nach seinem Timeout.
            }
        }
    }
}