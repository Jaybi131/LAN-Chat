
package pack;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ServerManager implements AutoCloseable {

    public enum Mode {
        LAN,
        INTERNET
    }

    private Server1 udp;
    private FirstHttpServer web;
    private TunnelManager tunnel;
    private Mode mode;

    public synchronized void start(
            int httpPort,
            int udpPort,
            Mode mode,
            String email
    ) throws IOException {

        if (isRunning()) {
            throw new IllegalStateException(
                "Server already running."
            );
        }

        if (mode == null
                || httpPort < 1 || httpPort > 65535
                || udpPort < 1 || udpPort > 65535) {

            throw new IllegalArgumentException(
                "Invalid server configuration."
            );
        }

        try {

            udp = new Server1(
                new InetSocketAddress(
                    "127.0.0.1",
                    udpPort
                )
            );

            String bind = mode == Mode.LAN
                ? "0.0.0.0"
                : "127.0.0.1";

            web = new FirstHttpServer(
                httpPort,
                new InetSocketAddress(
                    "127.0.0.1",
                    udp.port()
                ),
                bind
            );

            Thread.ofPlatform()
                .name("udp-chat")
                .start(udp);

            web.start();

            if (mode == Mode.INTERNET) {

                tunnel = new TunnelManager();

                tunnel.start(
                    web.port(),
                    email
                );
            }

            this.mode = mode;

        } catch (IOException | RuntimeException e) {

            try {
                close();
            } catch (RuntimeException cleanupError) {
                e.addSuppressed(cleanupError);
            }

            throw e;
        }
    }


    public synchronized boolean isRunning() {
        return web != null;
    }


    public synchronized Mode mode() {
        return mode;
    }


    public synchronized boolean isTunnelRunning() {

        return tunnel != null
            && tunnel.isRunning();
    }


    public synchronized String publicAddress() {

        return tunnel == null
            ? ""
            : tunnel.publicAddress();
    }


    public synchronized String localAddress() {

        return web == null
            ? ""
            : "http://127.0.0.1:"
                + web.port() + "/";
    }


    public synchronized List<String> networkAddresses()
            throws SocketException {

        List<String> addresses = new ArrayList<>();

        if (web == null || mode != Mode.LAN) {
            return addresses;
        }

        for (NetworkInterface network :
                Collections.list(
                    NetworkInterface.getNetworkInterfaces()
                )) {

            if (!network.isUp() || network.isLoopback()) {
                continue;
            }

            for (var address :
                    Collections.list(
                        network.getInetAddresses()
                    )) {

                if (address instanceof Inet4Address
                        && !address.isLinkLocalAddress()
                        && !address.isLoopbackAddress()) {

                    addresses.add(
                        "http://"
                        + address.getHostAddress()
                        + ":"
                        + web.port()
                        + "/"
                    );
                }
            }
        }

        return addresses;
    }


    @Override
    public synchronized void close() {

        try {

            if (tunnel != null) {
                tunnel.close();
            }

        } finally {

            tunnel = null;

            try {

                if (web != null) {
                    web.close();
                }

            } finally {

                web = null;

                try {

                    if (udp != null) {
                        udp.close();
                    }

                } finally {

                    udp = null;
                    mode = null;
                }
            }
        }
    }
}
