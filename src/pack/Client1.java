package pack;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Scanner;

public class Client1 {
    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.out.println("Argumente: <address> <port>");
            return;
        }

        InetSocketAddress server = new InetSocketAddress(args[0], Integer.parseInt(args[1]));

        try (Scanner scanner = new Scanner(System.in)) {
            ChatConnection connection = join(scanner, server);
            if (connection == null) {
                return;
            }

            try (connection) {
                System.out.println("Erfolgreich angemeldet. Nachricht oder exit eingeben.");
                Thread.startVirtualThread(() -> showMessages(connection));

                while (connection.isOpen() && scanner.hasNextLine()) {
                    String message = scanner.nextLine();

                    if (message.equalsIgnoreCase("exit") || !connection.isOpen()) {
                        break;
                    }

                    try {
                        connection.send(message);
                    } catch (IOException e) {
                        System.err.println(e.getMessage());
                    }
                }
            }
        }
    }

    private static ChatConnection join(Scanner scanner, InetSocketAddress server) {
        while (true) {
            System.out.print("Benutzername: ");

            if (!scanner.hasNextLine()) {
                return null;
            }

            try {
                return ChatConnection.join(server, scanner.nextLine());
            } catch (IOException e) {
                System.err.println(e.getMessage());
            }
        }
    }

    private static void showMessages(ChatConnection connection) {
        try {
            while (connection.isOpen()) {
                for (String line : connection.readMessages()) {
                    if (line.startsWith("USERS ")) {
                        System.out.println("Online: " + line.substring(6));
                    } else {
                        System.out.println(line);
                    }
                }
            }
            System.out.println(connection.error());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}