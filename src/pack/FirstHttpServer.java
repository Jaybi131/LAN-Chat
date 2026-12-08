package pack;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static java.nio.charset.StandardCharsets.UTF_8;

public class FirstHttpServer implements AutoCloseable {
    private static final long SESSION_TIMEOUT = TimeUnit.SECONDS.toNanos(30);

    private static final class Session {
        final ChatConnection connection;
        volatile long lastRequest = System.nanoTime();

        Session(ChatConnection connection) {
            this.connection = connection;
        }
    }

    private final HttpServer server;
    private final InetSocketAddress udpAddress;
    private final String page;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final ExecutorService requests = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService cleanup = Executors.newSingleThreadScheduledExecutor();

    FirstHttpServer(int port, InetSocketAddress udpAddress) throws IOException {
        this.udpAddress = udpAddress;

        try (var resource = FirstHttpServer.class.getResourceAsStream("/chat.html")) {
            if (resource == null) {
                throw new IOException("chat.html fehlt im Klassenpfad.");
            }
            page = new String(resource.readAllBytes(), UTF_8);
        }

        server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.setExecutor(requests);
        server.createContext("/", this::handle);
    }

    public static void main(String[] args) throws IOException {
        FirstHttpServer web = new FirstHttpServer(
            8080,
            new InetSocketAddress("127.0.0.1", 1052)
        );

        Runtime.getRuntime().addShutdownHook(new Thread(web::close));
        web.start();
        System.out.println("HTTP: http://127.0.0.1:" + web.port() + "/");
    }

    int port() {
        return server.getAddress().getPort();
    }

    void start() {
        server.start();
        cleanup.scheduleWithFixedDelay(this::expireSessions, 1, 1, TimeUnit.SECONDS);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String route = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();

            switch (route) {
                case "GET /" -> reply(exchange, 200, "text/html", page);
                case "POST /join" -> join(exchange);
                case "POST /leave" -> {
                    removeSession(sessionId(exchange));
                    reply(exchange, 204, "");
                }
                case "GET /messages", "POST /send" -> chat(exchange, route);
                default -> reply(exchange, 404, "Nicht gefunden.");
            }
        }
    }

    private void join(HttpExchange exchange) throws IOException {
        String nickname = readBody(exchange);
        if (nickname == null) {
            return;
        }

        Session session;
        try {
            session = new Session(ChatConnection.join(udpAddress, nickname));
        } catch (SocketTimeoutException e) {
            reply(exchange, 504, e.getMessage());
            return;
        } catch (IOException e) {
            reply(exchange, 409, e.getMessage());
            return;
        }

        String id = UUID.randomUUID().toString();
        sessions.put(id, session);

        try {
            reply(exchange, 200, id);
        } catch (IOException e) {
            removeSession(id);
            throw e;
        }
    }

    private void chat(HttpExchange exchange, String route) throws IOException {
        String id = sessionId(exchange);
        Session session = sessions.get(id);

        if (session == null) {
            reply(exchange, 410, "Chat-Sitzung beendet. Bitte erneut beitreten.");
            return;
        }

        session.lastRequest = System.nanoTime();
        ChatConnection connection = session.connection;

        if (!connection.isOpen()) {
            removeSession(id);
            reply(exchange, 410, connection.error());
            return;
        }

        if (route.equals("POST /send")) {
            String text = readBody(exchange);
            if (text == null) {
                return;
            }

            try {
                connection.send(text);
            } catch (IOException e) {
                reply(exchange, 503, e.getMessage());
                return;
            }

            reply(exchange, 204, "");
        } else {
            try {
                var messages = connection.readMessages();
                reply(exchange, messages.isEmpty() ? 204 : 200, String.join("\n", messages));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                reply(exchange, 503, "HTTP-Server wird beendet.");
            }
        }
    }

    private static String sessionId(HttpExchange exchange) {
        String query = exchange.getRequestURI().getRawQuery();
        return query != null && query.startsWith("id=") ? query.substring(3) : "";
    }

    private void expireSessions() {
        long now = System.nanoTime();

        sessions.forEach((id, session) -> {
            if (now - session.lastRequest >= SESSION_TIMEOUT && sessions.remove(id, session)) {
                session.connection.close();
            }
        });
    }

    private void removeSession(String id) {
        Session session = sessions.remove(id);
        if (session != null) {
            session.connection.close();
        }
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        byte[] data = exchange.getRequestBody().readNBytes(Server1.MAX_TEXT_BYTES + 1);

        if (data.length > Server1.MAX_TEXT_BYTES) {
            reply(exchange, 413, "Maximal 1024 UTF-8-Bytes.");
            return null;
        }

        return new String(data, UTF_8);
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        reply(exchange, status, "text/plain", body);
    }

    private static void reply(HttpExchange exchange, int status, String type, String body)
        throws IOException {
        byte[] bytes = body.getBytes(UTF_8);

        exchange.getResponseHeaders().set("Content-Type", type + "; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);

        if (bytes.length > 0) {
            exchange.getResponseBody().write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
        cleanup.shutdownNow();
        sessions.keySet().forEach(this::removeSession);
        requests.shutdownNow();
    }
}