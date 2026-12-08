
<div align="center">

# LAN Chat

**A lightweight local network messaging application**

Built with Java, featuring a custom UDP protocol,
an HTTP gateway, a responsive web client,
and a graphical desktop server manager.

![Java](https://img.shields.io/badge/Java-21+-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![UDP](https://img.shields.io/badge/UDP-Networking-2563EB?style=for-the-badge)
![HTTP](https://img.shields.io/badge/HTTP-Server-16A34A?style=for-the-badge)
![Swing](https://img.shields.io/badge/Java-Swing-F69A73?style=for-the-badge)
![JavaScript](https://img.shields.io/badge/JavaScript-ES6-F7DF1E?style=for-the-badge&logo=javascript&logoColor=black)

[Overview](#overview) •
[Features](#features) •
[Architecture](#system-architecture) •
[Getting Started](#getting-started) •
[Documentation](#network-protocol)

</div>

---

## Overview

LAN Chat is a client-server messaging application
designed for real-time communication between devices
connected to the same local network.

The application combines a UDP-based chat server,
a custom HTTP gateway, a responsive browser-based
client, and a Java Swing desktop interface for
server management.

The project demonstrates practical knowledge of
network programming, concurrent programming,
client-server architecture, session management,
and user interface development.

The application is implemented using the Java
Standard Library without external frameworks
or third-party runtime dependencies.

---

## Features

### Desktop Server Manager

- Graphical server management interface
- Start and stop servers without console interaction
- Configurable HTTP and UDP ports
- Automatic IPv4 address detection
- Visual server status indicator
- Direct browser launch
- Server shutdown and restart

### Messaging

- Multi-user communication
- Unique username validation
- Real-time message exchange
- Online participant list
- Timestamped messages
- In-memory message history
- User connection and disconnection notifications
- Built-in chat commands

### Network and Backend

- Custom UDP-based messaging protocol
- HTTP gateway for browser-based communication
- Virtual threads for concurrent request handling
- Thread-safe message queues
- UUID-based session management
- PING/PONG heartbeat mechanism
- Automatic removal of inactive users
- Input validation and exception handling

### Web Client

- Responsive interface for desktop and mobile devices
- Asynchronous HTTP communication
- Automatic message retrieval through polling
- Dedicated styles for sent and received messages
- Browser-based access without additional client software

---

## System Architecture

```mermaid
flowchart TD
    Launcher["Desktop Server Manager"]
    Manager["ServerManager"]
    Browser["Web Client"]
    Console["Console Client"]
    HTTP["HTTP Gateway"]
    WebConnection["ChatConnection"]
    ConsoleConnection["ChatConnection"]
    UDP["UDP Chat Server"]
    History["Message History"]
    Users["User Registry"]

    Launcher --> Manager
    Manager --> HTTP
    Manager --> UDP

    Browser <-->|HTTP| HTTP
    HTTP <--> WebConnection

    Console <--> ConsoleConnection

    WebConnection <-->|UDP| UDP
    ConsoleConnection <-->|UDP| UDP

    UDP --- History
    UDP --- Users

    style Launcher fill:#F69A73,stroke:#D87D56,color:#522D20
    style Manager fill:#FFDBC9,stroke:#D87D56,color:#522D20
    style HTTP fill:#E9EFF6,stroke:#8293A3,color:#34434C
    style UDP fill:#F69A73,stroke:#D87D56,color:#522D20
```

### Architectural Components

| Component | Responsibility |
|---|---|
| `Launcher` | Graphical desktop interface |
| `ServerManager` | Server lifecycle management and network address detection |
| `Server1` | UDP communication, user management and message broadcasting |
| `FirstHttpServer` | HTTP endpoints and web session management |
| `ChatConnection` | UDP client communication and connection monitoring |
| `Client1` | Alternative console-based chat client |
| `Main` | Alternative server entry point |
| `chat.html` | Responsive browser-based user interface |

---

## Technology Stack

| Category | Technologies |
|---|---|
| Programming Language | Java 21+ |
| Network Programming | UDP, DatagramSocket |
| Web Communication | HTTP, HttpServer |
| Desktop GUI | Java Swing, AWT, Graphics2D |
| Frontend | HTML5, CSS3, JavaScript |
| Concurrency | Virtual Threads, ExecutorService |
| Thread Safety | ConcurrentHashMap, LinkedBlockingDeque |
| Asynchronous Communication | Fetch API, async/await |
| Session Management | UUID |
| Resource Management | AutoCloseable, try-with-resources |
| Module System | Java Platform Module System (JPMS) |

---

## Getting Started

### Requirements

- JDK 21 or newer
- Java-compatible IDE (Eclipse or IntelliJ IDEA)
- Modern web browser
- Local network connection for communication
  between multiple devices

### Running the Application

1. Download or clone this repository.
2. Create a Java project using JDK 21 or newer.
3. Copy the contents of `src` into the project's
   source directory.
4. Ensure that `chat.html` is available at the root
   of the application classpath.
5. Run `pack.Launcher` as a Java application.
6. Click **Start Server**.
7. Click **Open Chat** to open the web client.

### Default Configuration

| Protocol | Port |
|---|---:|
| HTTP | 8080 |
| UDP | 1052 |

Both ports can be configured through the
graphical server manager.

### Connecting Other Devices

1. Connect the host computer and the client devices
   to the same local network.
2. Start the server using the desktop application.
3. Locate the network address displayed in
   the server manager.
4. Open this address in a browser on another device.
5. Enter a unique username and join the chat.

Example network address:

```text
http://192.168.1.100:8080/
```

The actual IP address depends on the host network
configuration.

Local firewall settings and network isolation
may affect connectivity between devices.

---

## Network Protocol

### HTTP API

| Method | Endpoint | Description |
|---|---|---|
| GET | `/` | Serves the web client |
| POST | `/join` | Creates a chat session |
| POST | `/send?id=SESSION_ID` | Sends a message |
| GET | `/messages?id=SESSION_ID` | Retrieves incoming messages |
| POST | `/leave?id=SESSION_ID` | Terminates a session |

### UDP Commands

| Command | Description |
|---|---|
| `JOIN username` | Registers a new user |
| `JOIN_OK` | Confirms successful registration |
| `PING` | Checks server availability |
| `PONG` | Responds to a heartbeat request |
| `LEAVE` | Disconnects a user |
| `/users` | Retrieves the online user list |
| `/history` | Retrieves recent messages |
| `/reverse text` | Reverses the supplied text |
| `/lower text` | Converts text to lowercase |

Regular text messages are broadcast to all
connected participants.

### Message Flow

```mermaid
sequenceDiagram
    participant A as Web Client A
    participant H as HTTP Gateway
    participant S as UDP Chat Server
    participant B as Web Client B

    A->>H: POST /send
    H->>S: UDP message
    S-->>H: Broadcast to session connections
    H-->>A: Message retrieved via polling
    H-->>B: Message retrieved via polling
```

### Connection Monitoring

The application uses a heartbeat mechanism to
monitor the connection between UDP clients
and the server.

- Heartbeat interval: 10 seconds
- Client connection timeout: 25 seconds
- Server inactivity timeout: 30 seconds
- HTTP session inactivity timeout: 30 seconds

Inactive users and expired HTTP sessions
are automatically removed.

---

## Project Structure

```text
LAN-Chat/
│
├── src/
│   ├── pack/
│   │   ├── Launcher.java
│   │   ├── ServerManager.java
│   │   ├── Server1.java
│   │   ├── FirstHttpServer.java
│   │   ├── ChatConnection.java
│   │   ├── Client1.java
│   │   └── Main.java
│   │
│   ├── module-info.java
│   └── chat.html
│
└── README.md
```

---

## Technical Limitations

The application is designed for trusted local
networks and educational purposes.

- UDP does not guarantee message delivery,
  ordering, or duplicate prevention.
- Communication is not encrypted.
- Usernames provide identification rather
  than secure authentication.
- Message history is limited to 50 messages
  and is cleared after a server restart.
- Incoming UDP datagrams are limited to
  1024 UTF-8 bytes.
- Public internet deployment is not recommended
  without additional security measures.

---

## Development Roadmap

### Core Application

- [x] UDP chat server
- [x] Console-based client
- [x] Custom network protocol
- [x] HTTP gateway
- [x] Web session management
- [x] Responsive web interface
- [x] Connection monitoring
- [x] Graphical server manager
- [x] Configurable server ports

### Future Improvements

- [ ] Automated unit tests
- [ ] Integration testing
- [ ] Maven build configuration
- [ ] GitHub Actions CI/CD pipeline
- [ ] Standalone macOS application
- [ ] Standalone Windows application
- [ ] Cross-platform release distribution

---

## Author

**Denis Shegay**

Applied Computer Science (B.Sc.)  
Hochschule Bochum, Germany

Areas of interest:

- Software Engineering
- Network Programming
- Distributed Systems
- Backend Development
- Game Development

[GitHub Profile](https://github.com/Jaybi131)

---

<div align="center">

**LAN Chat**

Built with Java — Designed for local communication.

</div>
