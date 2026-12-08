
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

    private Server1 udp;
    private FirstHttpServer web;

    // Server status

    public boolean isRunning() {
        return web != null;
    }

    // Start both servers

    public void start(int httpPort, int udpPort)
            throws IOException {

        if (isRunning()) {
            throw new IllegalStateException(
                    "Server is already running."
            );
        }

        Server1 newUdp = new Server1(
                new InetSocketAddress(udpPort)
        );

        FirstHttpServer newWeb = null;

        try {

            newWeb = new FirstHttpServer(
                    httpPort,
                    new InetSocketAddress(
                            "127.0.0.1",
                            newUdp.port()
                    )
            );

            Thread.ofPlatform()
                    .name("udp-chat")
                    .start(newUdp);

            newWeb.start();

            udp = newUdp;
            web = newWeb;

        } catch (IOException | RuntimeException e) {

            try {
                if (newWeb != null) {
                    newWeb.close();
                }
            } finally {
                newUdp.close();
            }

            throw e;
        }
    }

    // Local browser address

    public String localAddress() {

        if (!isRunning()) {
            return "—";
        }

        return "http://127.0.0.1:"
                + web.port() + "/";
    }

    // Available network addresses

    public List<String> networkAddresses()
            throws SocketException {

        List<String> addresses = new ArrayList<>();

        if (!isRunning()) {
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

    // Stop both servers

    @Override
    public void close() {

        try {

            if (web != null) {
                web.close();
            }

        } finally {

            if (udp != null) {
                udp.close();
            }

            web = null;
            udp = null;
        }
    }
}
