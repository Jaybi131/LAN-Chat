
package pack;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import static java.nio.charset.StandardCharsets.UTF_8;

public class FirstHttpServer implements AutoCloseable {

    private static final long SESSION_TIMEOUT =
        TimeUnit.SECONDS.toNanos(30);

    private static final int MAX_SESSIONS = 20;
    private static final int MAX_REQUESTS = 64;

    private static final Pattern SESSION_ID = Pattern.compile(
        "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
    );


    // Token Bucket

    private static final class RateLimiter {

        private final double capacity, perSecond;

        private double tokens;

        private long last = System.nanoTime();

        RateLimiter(double capacity, double perSecond) {

            this.capacity = capacity;
            this.perSecond = perSecond;
            tokens = capacity;
        }

        synchronized boolean allow() {

            long now = System.nanoTime();

            tokens = Math.min(
                capacity,
                tokens + (now - last)
                    / 1_000_000_000.0 * perSecond
            );

            last = now;

            if (tokens < 1) return false;

            tokens--;

            return true;
        }
    }


    // Session management

    private static final class Session {

        final ChatConnection connection;

        volatile long lastRequest = System.nanoTime();

        final RateLimiter sends =
            new RateLimiter(6, 3);

        final AtomicBoolean polling =
            new AtomicBoolean(false);

        Session(ChatConnection connection) {
            this.connection = connection;
        }
    }


    // Server components

    private final HttpServer server;
    private final InetSocketAddress udpAddress;
    private final String page;

    private final Map<String, Session> sessions =
        new ConcurrentHashMap<>();

    private final ExecutorService requests =
        Executors.newVirtualThreadPerTaskExecutor();

    private final ScheduledExecutorService cleanup =
        Executors.newSingleThreadScheduledExecutor();

    private final Semaphore sessionSlots =
        new Semaphore(MAX_SESSIONS);

    private final Semaphore requestSlots =
        new Semaphore(MAX_REQUESTS);

    private final RateLimiter joins =
        new RateLimiter(10, 1);

    private final Object lifecycleLock =
        new Object();

    private boolean closing;


    // Constructors

    FirstHttpServer(
        int port,
        InetSocketAddress udpAddress
    ) throws IOException {

        this(port, udpAddress, "127.0.0.1");
    }


    FirstHttpServer(
        int port,
        InetSocketAddress udpAddress,
        String bindAddress
    ) throws IOException {

        this.udpAddress = udpAddress;

        try (var resource =
            FirstHttpServer.class
                .getResourceAsStream("/chat.html")) {

            if (resource == null) {

                throw new IOException(
                    "chat.html fehlt im Klassenpfad."
                );
            }

            page = new String(
                resource.readAllBytes(),
                UTF_8
            );
        }

        server = HttpServer.create(
            new InetSocketAddress(bindAddress, port),
            0
        );

        server.setExecutor(requests);

        server.createContext("/", this::handle);
    }


    // Alternative entry point

    public static void main(String[] args)
        throws IOException {

        var web = new FirstHttpServer(
            8080,
            new InetSocketAddress("127.0.0.1", 1052)
        );

        Runtime.getRuntime().addShutdownHook(
            new Thread(web::close)
        );

        web.start();

        System.out.println(
            "HTTP: http://127.0.0.1:" + web.port() + "/"
        );
    }


    // Server lifecycle

    int port() {
        return server.getAddress().getPort();
    }


    void start() {

        server.start();

        cleanup.scheduleWithFixedDelay(
            this::expireSessions,
            1,
            1,
            TimeUnit.SECONDS
        );
    }


    // HTTP routing

    private void handle(HttpExchange exchange)
        throws IOException {

        try (exchange) {

            if (!requestSlots.tryAcquire()) {

                reply(exchange, 503, "Server ausgelastet.");

                return;
            }

            try {

                String route =
                    exchange.getRequestMethod()
                    + " "
                    + exchange.getRequestURI().getPath();

                switch (route) {

                    case "GET /" ->
                        reply(exchange, 200, "text/html", page);

                    case "POST /join" ->
                        join(exchange);

                    case "POST /leave" -> {

                        removeSession(sessionId(exchange));

                        reply(exchange, 204, "");
                    }

                    case "GET /messages", "POST /send" ->
                        chat(exchange, route);

                    default ->
                        reply(exchange, 404, "Nicht gefunden.");
                }

            } finally {

                requestSlots.release();
            }
        }
    }


    // Create session

    private void join(HttpExchange exchange)
        throws IOException {

        if (!joins.allow()) {

            tooMany(exchange);

            return;
        }

        String nickname = readBody(exchange);

        if (nickname == null) return;

        nickname = nickname.trim();

        if (!nickname.matches("[A-Za-z0-9_]{3,16}")) {

            reply(exchange, 400, "Ungültiger Benutzername.");

            return;
        }

        if (!sessionSlots.tryAcquire()) {

            reply(exchange, 503, "Chat ist voll.");

            return;
        }

        ChatConnection connection = null;

        boolean registered = false;

        try {

            try {

                connection = ChatConnection.join(
                    udpAddress,
                    nickname
                );

            } catch (SocketTimeoutException e) {

                reply(exchange, 504, e.getMessage());

                return;

            } catch (IOException e) {

                reply(exchange, 409, e.getMessage());

                return;
            }

            String id = UUID.randomUUID().toString();

            synchronized (lifecycleLock) {

                if (!closing) {

                    sessions.put(
                        id,
                        new Session(connection)
                    );

                    registered = true;
                }
            }

            if (!registered) {

                reply(exchange, 503, "Server wird beendet.");

                return;
            }

            try {

                reply(exchange, 200, id);

            } catch (IOException e) {

                removeSession(id);

                throw e;
            }

        } finally {

            if (!registered) {

                try {

                    if (connection != null) {
                        connection.close();
                    }

                } finally {

                    sessionSlots.release();
                }
            }
        }
    }


    // Send and receive messages

    private void chat(
        HttpExchange exchange,
        String route
    ) throws IOException {

        String id = sessionId(exchange);

        Session session = sessions.get(id);

        if (session == null) {

            reply(
                exchange,
                410,
                "Chat-Sitzung beendet. Bitte erneut beitreten."
            );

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

            if (!session.sends.allow()) {

                tooMany(exchange);

                return;
            }

            String text = readBody(exchange);

            if (text == null) return;

            if (text.isBlank()
                || text.indexOf('\n') >= 0
                || text.indexOf('\r') >= 0) {

                reply(
                    exchange,
                    400,
                    "Bitte eine einzelne, nicht leere Zeile senden."
                );

                return;
            }

            if (text.equals("PING")
                || text.equals("LEAVE")
                || text.startsWith("JOIN ")) {

                reply(
                    exchange,
                    400,
                    "Reservierter Protokollbefehl."
                );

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

            if (!session.polling.compareAndSet(false, true)) {

                reply(
                    exchange,
                    409,
                    "Nachrichtenabruf läuft bereits."
                );

                return;
            }

            try {

                var messages = connection.readMessages();

                reply(
                    exchange,
                    messages.isEmpty() ? 204 : 200,
                    String.join("\n", messages)
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                reply(
                    exchange,
                    503,
                    "HTTP-Server wird beendet."
                );

            } finally {

                session.polling.set(false);
            }
        }
    }


    // Rate limit response

    private static void tooMany(HttpExchange exchange)
        throws IOException {

        exchange.getResponseHeaders().set(
            "Retry-After",
            "1"
        );

        reply(
            exchange,
            429,
            "Zu viele Anfragen. Bitte kurz warten."
        );
    }


    // Authorization

    private static String sessionId(HttpExchange exchange) {

        String authorization =
            exchange.getRequestHeaders()
                .getFirst("Authorization");

        if (authorization == null
            || !authorization.startsWith("Bearer ")) {

            return "";
        }

        String id = authorization.substring(7);

        return SESSION_ID.matcher(id).matches()
            ? id
            : "";
    }


    // Session cleanup

    private void expireSessions() {

        long now = System.nanoTime();

        sessions.forEach((id, session) -> {

            if (now - session.lastRequest >= SESSION_TIMEOUT
                && sessions.remove(id, session)) {

                releaseSession(session);
            }
        });
    }


    private void removeSession(String id) {

        Session session = sessions.remove(id);

        if (session != null) {
            releaseSession(session);
        }
    }


    private void releaseSession(Session session) {

        try {

            session.connection.close();

        } finally {

            sessionSlots.release();
        }
    }


    // Read request body

    private static String readBody(HttpExchange exchange)
        throws IOException {

        byte[] data =
            exchange.getRequestBody()
                .readNBytes(Server1.MAX_TEXT_BYTES + 1);

        if (data.length > Server1.MAX_TEXT_BYTES) {

            reply(
                exchange,
                413,
                "Maximal 1024 UTF-8-Bytes."
            );

            return null;
        }

        return new String(data, UTF_8);
    }


    // HTTP response helpers

    private static void reply(
        HttpExchange exchange,
        int status,
        String body
    ) throws IOException {

        reply(exchange, status, "text/plain", body);
    }


    private static void reply(
        HttpExchange exchange,
        int status,
        String type,
        String body
    ) throws IOException {

        byte[] bytes =
            (body == null ? "" : body).getBytes(UTF_8);

        exchange.getResponseHeaders().set(
            "Content-Type",
            type + "; charset=UTF-8"
        );

        exchange.getResponseHeaders().set(
            "Cache-Control",
            "no-store"
        );

        exchange.sendResponseHeaders(
            status,
            bytes.length == 0 ? -1 : bytes.length
        );

        if (bytes.length > 0) {

            exchange.getResponseBody().write(bytes);
        }
    }


    // Shutdown

    @Override
    public void close() {

        synchronized (lifecycleLock) {

            if (closing) return;

            closing = true;
        }

        server.stop(0);

        cleanup.shutdownNow();

        sessions.keySet().forEach(this::removeSession);

        requests.shutdownNow();
    }
}
