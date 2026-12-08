package pack;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;

public class Main {
    public static void main(String[] args) throws IOException {
        int httpPort = args.length >= 1 ? Integer.parseInt(args[0]) : 8080;
        int udpPort = args.length >= 2 ? Integer.parseInt(args[1]) : 1052;

        Server1 udp = new Server1(new InetSocketAddress(udpPort));
        FirstHttpServer web;

        try {
            web = new FirstHttpServer(
                httpPort,
                new InetSocketAddress("127.0.0.1", udp.port())
            );
        } catch (IOException | RuntimeException e) {
            udp.close();
            throw e;
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            web.close();
            udp.close();
        }));

        Thread.ofPlatform().name("udp-chat").start(udp);
        web.start();

        System.out.println("UDP: " + udp.port());
        printAddresses(web.port());
    }

    private static void printAddresses(int port) {
        System.out.printf("Mac:    http://127.0.0.1:%d/%n", port);

        try {
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!network.isUp() || network.isLoopback()) {
                    continue;
                }

                for (var address : Collections.list(network.getInetAddresses())) {
                    if (address instanceof Inet4Address && !address.isLinkLocalAddress()) {
                        System.out.printf(
                            "LAN:    http://%s:%d/%n", address.getHostAddress(), port
                        );
                    }
                }
            }
        } catch (SocketException e) {
            System.out.println("LAN: IPv4-Adresse in den WLAN-Einstellungen nachsehen.");
        }
    }
}