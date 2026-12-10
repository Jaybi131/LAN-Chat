
package pack;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.*;
import java.util.regex.Pattern;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class TunnelManager implements AutoCloseable {

    private static final String HOMEBREW_PATH =
        "/opt/homebrew/opt/cloudflared/bin/cloudflared";

    private static final int START_TIMEOUT = 30;

    private static final Pattern PUBLIC_URL = Pattern.compile(
        "https://[a-z0-9-]+\\.trycloudflare\\.com\\b"
    );

    private static final Pattern EMAIL = Pattern.compile(
        "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"
    );

    private Process process;
    private String publicAddress;


    // null = public; non-null = private email list.

    public synchronized String start(
        int httpPort,
        String emails
    ) throws IOException {

        if (process != null && process.isAlive())
            throw new IllegalStateException("Tunnel already running.");

        if (httpPort < 1 || httpPort > 65535)
            throw new IllegalArgumentException("Invalid HTTP port.");

        publicAddress = null;

        boolean privateMode = emails != null;

        List<String> recipients = parseEmails(emails);

        String origin = "http://127.0.0.1:" + httpPort;

        checkOrigin(origin);


        // Build Cloudflare command

        List<String> command = new ArrayList<>(List.of(
            executable(),
            "tunnel",
            "--url",
            origin
        ));

        for (String email : recipients) {

            command.add("--allowed-mail");

            command.add(email);
        }


        // Start external process

        process = new ProcessBuilder(command)
            .redirectErrorStream(true)
            .start();

        Process child = process;

        CompletableFuture<String> ready =
            new CompletableFuture<>();

        Thread.startVirtualThread(
            () -> readOutput(child, ready, privateMode)
        );

        try {

            publicAddress = ready.get(
                START_TIMEOUT,
                TimeUnit.SECONDS
            );

            if (!child.isAlive())
                throw new IOException("Cloudflare process has stopped.");

            return publicAddress;

        } catch (TimeoutException e) {

            close();

            throw new IOException(
                "Tunnel startup timed out.", e
            );

        } catch (ExecutionException e) {

            close();

            throw new IOException(
                "Tunnel startup failed: "
                    + e.getCause().getMessage(),
                e.getCause()
            );

        } catch (InterruptedException e) {

            close();

            Thread.currentThread().interrupt();

            throw new IOException(
                "Tunnel startup interrupted.", e
            );

        } catch (IOException e) {

            close();

            throw e;
        }
    }


    // Validate allowed email addresses

    private static List<String> parseEmails(String emails) {

        if (emails == null)
            return List.of();

        var result = new LinkedHashSet<String>();

        for (String entry : emails.split(",", -1)) {

            String email = entry.trim();

            if (!EMAIL.matcher(email).matches())
                throw new IllegalArgumentException(
                    "Enter valid email addresses separated by commas."
                );

            result.add(email);
        }

        return List.copyOf(result);
    }


    // Locate cloudflared executable

    private static String executable() {

        return Files.isExecutable(Path.of(HOMEBREW_PATH))

            ? HOMEBREW_PATH

            : "cloudflared";
    }


    // Check local HTTP server

    private static void checkOrigin(String origin)
        throws IOException {

        HttpURLConnection connection =
            (HttpURLConnection) URI.create(
                origin + "/"
            ).toURL().openConnection();

        try {

            connection.setConnectTimeout(2000);

            connection.setReadTimeout(2000);

            connection.setInstanceFollowRedirects(false);

            connection.setRequestMethod("GET");

            if (connection.getResponseCode() != 200)
                throw new IOException(
                    "Local HTTP server did not return 200."
                );

        } finally {

            connection.disconnect();
        }
    }


    // Read Cloudflare output

    private static void readOutput(
        Process child,
        CompletableFuture<String> ready,
        boolean privateMode
    ) {

        String address = null;
        String lastLine = "";

        boolean created = false;
        boolean registered = false;

        try (var reader = child.inputReader(UTF_8)) {

            String line;

            while ((line = reader.readLine()) != null) {

                lastLine = line;

                System.out.println("[cloudflared] " + line);

                boolean protectedBanner = line.contains(
                    "Your protected quick Tunnel has been created!"
                );

                boolean publicBanner = line.contains(
                    "Your quick Tunnel has been created!"
                );


                // Verify requested access mode

                if (protectedBanner || publicBanner) {

                    if (protectedBanner != privateMode) {

                        child.destroyForcibly();

                        ready.completeExceptionally(
                            new IOException("Unexpected tunnel access mode.")
                        );

                        return;
                    }

                    created = true;
                }


                // Extract generated HTTPS address

                if (created && address == null) {

                    var matcher = PUBLIC_URL.matcher(line);

                    if (matcher.find())
                        address = matcher.group();
                }


                // Detect registered connection

                if (line.contains("Registered tunnel connection"))
                    registered = true;

                if (created && registered && address != null)
                    ready.complete(address);
            }

            ready.completeExceptionally(
                new IOException("cloudflared stopped: " + lastLine)
            );

        } catch (IOException e) {

            ready.completeExceptionally(e);
        }
    }


    // Tunnel status

    public synchronized boolean isRunning() {

        return process != null
            && process.isAlive()
            && publicAddress != null;
    }


    // Public URL

    public synchronized String publicAddress() {

        return isRunning() ? publicAddress : "";
    }


    // Stop tunnel

    @Override
    public synchronized void close() {

        publicAddress = null;

        if (process == null)
            return;

        try {

            if (process.isAlive()) {

                process.destroy();

                if (!process.waitFor(3, TimeUnit.SECONDS)) {

                    process.destroyForcibly();

                    process.waitFor(3, TimeUnit.SECONDS);
                }
            }

        } catch (InterruptedException e) {

            process.destroyForcibly();

            Thread.currentThread().interrupt();

        } finally {

            if (!process.isAlive())
                process = null;
        }
    }


    // Standalone private tunnel test

    public static void main(String[] args)
        throws IOException {

        try (var tunnel = new TunnelManager();
             var scanner = new Scanner(System.in)) {

            Runtime.getRuntime().addShutdownHook(
                new Thread(tunnel::close)
            );

            System.out.print(
                "Allowed emails (comma-separated): "
            );

            String emails = scanner.nextLine().trim();

            System.out.println(
                "Public address: " + tunnel.start(8080, emails)
            );

            System.out.println(
                "Press Enter to stop the tunnel."
            );

            scanner.nextLine();
        }
    }
}
