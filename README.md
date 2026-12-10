
<div align="center">

# LAN Chat

**A lightweight distributed messaging application for local networks and internet-based communication**

Built with Java 21, featuring a custom UDP protocol,
an HTTP gateway, a responsive web client,
a graphical desktop server manager, and Cloudflare Tunnel integration.

![Java](https://img.shields.io/badge/Java-21+-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![UDP](https://img.shields.io/badge/UDP-Networking-2563EB?style=for-the-badge)
![HTTP](https://img.shields.io/badge/HTTP-Server-16A34A?style=for-the-badge)
![Swing](https://img.shields.io/badge/Java-Swing-F69A73?style=for-the-badge)
![JavaScript](https://img.shields.io/badge/JavaScript-ES6-F7DF1E?style=for-the-badge&logo=javascript&logoColor=black)
![Cloudflare](https://img.shields.io/badge/Cloudflare-Tunnel-F38020?style=for-the-badge&logo=cloudflare&logoColor=white)
![Version](https://img.shields.io/badge/Version-2.1.0-2563EB?style=for-the-badge)

[Overview](#overview) •
[Features](#features) •
[Architecture](#system-architecture) •
[Getting Started](#getting-started) •
[Security](#security) •
[Documentation](#network-protocol) •
[Roadmap](#development-roadmap)

</div>

---

## Overview

LAN Chat is a distributed client-server messaging application
designed for real-time communication between devices
connected through local networks or the internet.

Originally developed as a local network messenger,
the application has been extended to support internet-based
communication through Cloudflare Tunnel.

The system combines a UDP-based chat server,
a custom HTTP gateway, a responsive browser-based client,
and a Java Swing desktop interface for server management.

The project demonstrates practical knowledge of:

- Network programming
- Distributed systems
- Concurrent programming
- Client-server architecture
- Session management
- External process management
- Network security mechanisms
- Graphical user interface development

The Java application is implemented using JDK APIs
without external Java frameworks or runtime libraries.

Internet modes require the separately installed
`cloudflared` executable.

---

## Features

### Connection Modes

| Feature | Local Network | Private Internet | Public Internet |
|---|---|---|---|
| Local network access | Yes | Host only directly | Host only directly |
| Internet access | No | Yes | Yes |
| Cloudflare Tunnel | No | Yes | Yes |
| Public HTTPS URL | No | Yes | Yes |
| Email verification | No | Yes | No |
| Multiple authorized emails | No | Yes | Not required |
| Client installation required | No | No | No |

### Desktop Server Manager

- Graphical server management interface
- Three configurable connection modes
- Start and stop servers without console interaction
- Configurable HTTP and UDP ports
- Automatic IPv4 address detection
- Automatic Cloudflare Tunnel initialization
- Automatic public URL extraction
- Server and tunnel status indicators
- Direct browser launch
- Public URL copying
- Asynchronous server startup and shutdown
- Public access confirmation dialog
- Server shutdown and restart

### Messaging

- Multi-user communication
- Unique username validation
- Message exchange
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
- Bearer token authorization
- PING/PONG heartbeat mechanism
- Automatic removal of inactive users
- Token Bucket rate limiting
- Concurrent request and session limits
- Request body size validation
- Concurrent polling protection
- Input validation and exception handling

### Web Client

- Responsive interface for desktop and mobile devices
- Asynchronous HTTP communication
- Automatic message retrieval through polling
- Request timeouts
- Exponential Backoff for recoverable polling failures
- Dedicated styles for sent and received messages
- Browser-based access without additional client software
- No external frontend framework

---

## System Architecture

```mermaid
flowchart TD
    Launcher["Desktop Server Manager"]
    Manager["ServerManager"]
    TunnelManager["TunnelManager"]
    Cloudflared["cloudflared Process"]
    Cloudflare["Cloudflare Network"]

    Internet["Internet Clients"]
    LAN["Local Network Clients"]
    Local["Local Browser"]

    HTTP["HTTP Gateway"]
    Connection["ChatConnection"]
    UDP["UDP Chat Server"]
    History["Message History"]
    Users["User Registry"]

    Launcher --> Manager
    Manager --> HTTP
    Manager --> UDP
    Manager --> TunnelManager

    TunnelManager --> Cloudflared

    Internet <-->|HTTPS| Cloudflare
    Cloudflare <-->|Encrypted Tunnel| Cloudflared
    Cloudflared <-->|Local HTTP| HTTP

    LAN <-->|HTTP - LAN Mode| HTTP
    Local <-->|HTTP| HTTP

    HTTP <--> Connection
    Connection <-->|Local UDP| UDP

    UDP --- History
    UDP --- Users

    style Launcher fill:#F69A73,stroke:#D87D56,color:#522D20
    style Manager fill:#FFDBC9,stroke:#D87D56,color:#522D20
    style TunnelManager fill:#FFDBC9,stroke:#D87D56,color:#522D20
    style HTTP fill:#E9EFF6,stroke:#8293A3,color:#34434C
    style UDP fill:#F69A73,stroke:#D87D56,color:#522D20
    style Cloudflare fill:#F38020,stroke:#C86210,color:#FFFFFF
```

### Architectural Components

| Component | Responsibility |
|---|---|
| `Launcher` | Graphical desktop interface |
| `ServerManager` | Server lifecycle management and network configuration |
| `TunnelManager` | Cloudflare process management and public URL extraction |
| `Server1` | UDP communication, user management and message broadcasting |
| `FirstHttpServer` | HTTP endpoints, session management and rate limiting |
| `ChatConnection` | UDP client communication and connection monitoring |
| `Client1` | Alternative console-based chat client |
| `Main` | Alternative server entry point |
| `chat.html` | Responsive browser-based user interface |
| `module-info.java` | Java module configuration |

### Network Binding

When launched through the graphical server manager,
the network bindings depend on the selected connection mode.

| Component | LAN Mode | Internet Modes |
|---|---|---|
| HTTP Server | `0.0.0.0` | `127.0.0.1` |
| UDP Server | `127.0.0.1` | `127.0.0.1` |
| Cloudflare Tunnel | Disabled | Enabled |

In internet modes, the HTTP gateway remains bound
to the local loopback interface and is exposed through
Cloudflare Tunnel.

The UDP backend is not directly exposed to external networks
when using the graphical server manager.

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
| Background Operations | SwingWorker |
| Thread Safety | ConcurrentHashMap, LinkedBlockingDeque, AtomicBoolean |
| Synchronization | Semaphore, synchronized methods |
| Asynchronous Communication | Fetch API, async/await |
| Session Management | UUID, Bearer Authorization |
| Rate Limiting | Token Bucket |
| Internet Connectivity | Cloudflare Tunnel |
| Process Management | ProcessBuilder, Process |
| Resource Management | AutoCloseable, try-with-resources |
| Module System | Java Platform Module System (JPMS) |
| Development Environment | Eclipse IDE |
| Version Control | Git, GitHub |

---

## Getting Started

### Requirements

Host computer:

- JDK 21 or compatible newer Java version
- Java-compatible IDE, preferably Eclipse
- Modern web browser
- Local network connection for LAN mode
- Internet connection for internet modes
- cloudflared 2026.9.2 or newer for internet modes

Client devices:

- Modern web browser
- Local network or internet connection

Client devices do not require Java, Cloudflare,
or dedicated application software.

### Installing Java

Download and install Eclipse Temurin JDK 21:

https://adoptium.net/temurin/releases/?version=21

Verify the installation:

```bash
java -version
javac -version
```

### Installing Eclipse

Download Eclipse IDE for Java Developers:

https://www.eclipse.org/downloads/packages/

Configure Eclipse to use JDK 21 and
Java compiler compliance level 21.

### Installing Cloudflare Tunnel

This step is only required for Private Internet
and Public Internet modes.

On macOS with Homebrew:

```bash
brew install cloudflared
```

Verify the installation:

```bash
cloudflared --version
```

For Windows and Linux, follow the official
Cloudflare installation instructions:

https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/

The application checks the Homebrew installation path
on Apple Silicon and otherwise attempts to locate
`cloudflared` through the system PATH.

### Running the Application

1. Download or clone this repository.
2. Create a Java project using JDK 21.
3. Copy the contents of `src` into the project's source directory.
4. Ensure that `chat.html` is available at the root of the application classpath.
5. Verify the Java module configuration.
6. Run `pack.Launcher` as a Java application.
7. Select the desired connection mode.
8. Click **Start Server**.
9. Click **Open Chat** to open the web client.

### Java Module Configuration

```java
module portfolio1 {
    requires jdk.httpserver;
    requires java.desktop;
}
```

No additional Java runtime libraries are required.

### Default Configuration

| Protocol | Port |
|---|---:|
| HTTP | 8080 |
| UDP | 1052 |

Both ports can be configured through the
graphical server manager.

---

## Connection Modes

### Local Network

1. Connect the host computer and client devices to the same local network.
2. Launch the desktop application.
3. Select **Local Network**.
4. Click **Start Server**.
5. Locate the displayed network address.
6. Open this address in a browser on another device.
7. Enter a unique username and join the chat.

Example network address:

```text
http://192.168.1.100:8080/
```

The actual IP address depends on the host network
configuration.

Local firewall settings and network isolation
may affect connectivity between devices.

### Private Internet

1. Launch the desktop application.
2. Select **Private Internet**.
3. Enter one or more authorized email addresses.
4. Separate multiple addresses using commas.
5. Click **Start Server**.
6. Copy the generated public HTTPS URL.
7. Share the URL with authorized participants.

Example email configuration:

```text
alice@example.com, bob@example.com
```

Participants must verify their email address
using a one-time PIN before accessing the chat.

### Public Internet

1. Launch the desktop application.
2. Select **Public Internet**.
3. Click **Start Server**.
4. Confirm public access.
5. Copy the generated HTTPS URL.
6. Share the URL with other participants.

Example public URL:

```text
https://example-chat.trycloudflare.com
```

Participants can open the URL directly in their browser,
enter a username, and join the chat.

No email verification is required.

The example URL is illustrative and does not
represent a permanent deployment.

### Client Platforms

The web client is intended to work with modern browsers on:

- macOS
- Windows
- Linux
- iOS
- Android

No dedicated client application is required.

Comprehensive cross-platform compatibility testing
is planned for future releases.

### Stopping the Server

Click **Stop Server** to shut down the managed components.

In internet modes, the Cloudflare process is stopped
before the HTTP and UDP servers.

Cloudflare Quick Tunnel URLs are temporary.
A new URL is normally generated when the tunnel restarts.

---

## Network Protocol

### HTTP API

| Method | Endpoint | Description |
|---|---|---|
| GET | `/` | Serves the web client |
| POST | `/join` | Creates a chat session |
| POST | `/send` | Sends a message |
| GET | `/messages` | Retrieves incoming messages |
| POST | `/leave` | Terminates a session |

After a successful join request, the server returns
a UUID-based session token.

Subsequent chat requests use the following HTTP header:

```http
Authorization: Bearer SESSION_TOKEN
```

Session tokens are transmitted through HTTP headers
instead of URL query parameters.

### HTTP Status Codes

| Code | Description |
|---|---|
| 200 | Successful response |
| 204 | Successful response without content |
| 400 | Invalid input |
| 404 | Unknown endpoint |
| 409 | Conflict |
| 410 | Expired or invalid session |
| 413 | Request body too large |
| 429 | Rate limit exceeded |
| 503 | Server unavailable or capacity exceeded |
| 504 | UDP connection timeout |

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
    participant C as ChatConnection A
    participant S as UDP Chat Server
    participant D as ChatConnection B
    participant B as Web Client B

    A->>H: POST /join
    H->>C: Create UDP connection
    C->>S: JOIN username
    S-->>C: JOIN_OK
    H-->>A: Session UUID

    Note over D,B: Client B has an active session

    A->>H: POST /send with Bearer token
    H->>C: Send message
    C->>S: UDP message
    H-->>A: HTTP 204

    S-->>C: Broadcast message
    S-->>D: Broadcast message

    B->>H: GET /messages
    H->>D: Read buffered messages
    D-->>H: Incoming messages
    H-->>B: HTTP 200
```

HTTP 204 confirms that the gateway submitted the message
to the UDP transport.

It does not guarantee delivery to all recipients.

### Connection Monitoring

The application uses a heartbeat mechanism to
monitor connections between UDP clients and the server.

| Parameter | Value |
|---|---|
| Heartbeat interval | 10 seconds |
| Client connection timeout | 25 seconds |
| Server inactivity timeout | 30 seconds |
| HTTP session inactivity timeout | 30 seconds |
| Browser request timeout | 10 seconds |
| Message polling wait | Up to 600 milliseconds |
| Cloudflare startup timeout | 30 seconds |

Inactive users and expired HTTP sessions
are automatically removed.

---

## Concurrency

The HTTP gateway uses virtual threads introduced in Java 21
for concurrent request handling.

The application combines multiple concurrency
and synchronization mechanisms:

- `ConcurrentHashMap` for HTTP session storage
- `LinkedBlockingDeque` for incoming message buffering
- `AtomicBoolean` for concurrent polling protection
- `Semaphore` for session and request limits
- `ScheduledExecutorService` for periodic session cleanup
- `SwingWorker` for background lifecycle operations
- `CompletableFuture` for tunnel startup coordination
- `synchronized` methods for protected lifecycle operations

The UDP server processes incoming datagrams
through a dedicated server loop.

Resources are managed through `AutoCloseable`,
try-with-resources, and explicit shutdown procedures.

---

## Security

### Implemented Security Mechanisms

| Mechanism | Purpose |
|---|---|
| UUID session tokens | Identify active HTTP sessions |
| Bearer Authorization | Authorize session-associated requests |
| Email verification | Restrict Private Internet access |
| HTTPS through Cloudflare | Encrypt browser communication to the Cloudflare edge |
| Loopback binding | Restrict direct backend access |
| Token Bucket | Limit excessive requests |
| Session expiration | Remove inactive sessions |
| Input validation | Reject invalid usernames and messages |
| Request body limits | Restrict oversized requests |
| Text-based DOM rendering | Reduce HTML injection risks |
| Public access confirmation | Prevent accidental public server activation |

### Resource Limits

| Resource | Configured Limit |
|---|---:|
| HTTP sessions | 20 |
| Concurrent HTTP request slots | 64 |
| Message history | 50 messages |
| Incoming message queue | 256 entries per connection |
| HTTP request body | 1024 UTF-8 bytes |
| Username length | 3–16 characters |
| Join rate | 1 request per second |
| Join burst capacity | 10 requests |
| Send rate per session | 3 requests per second |
| Send burst capacity | 6 requests |

These values represent application configuration limits,
not measured performance or scalability benchmarks.

---

## Project Structure

```text
LAN-Chat/
│
├── src/
│   ├── pack/
│   │   ├── Launcher.java
│   │   ├── ServerManager.java
│   │   ├── TunnelManager.java
│   │   ├── Server1.java
│   │   ├── FirstHttpServer.java
│   │   ├── ChatConnection.java
│   │   ├── Client1.java
│   │   └── Main.java
│   │
│   ├── module-info.java
│   └── chat.html
│
├── .gitignore
└── README.md
```

---

## Testing

The current development stage includes manual
functional testing and local integration checks.

Areas under verification:

- Application startup and shutdown
- Connection mode selection
- UDP communication
- HTTP communication
- Public URL generation
- Cloudflare process management
- Private and public internet access
- Session management
- Resource cleanup
- Multi-device communication

Automated JUnit tests, continuous integration,
load testing, and comprehensive cross-platform
verification are planned for subsequent releases.

No automated test coverage percentage or production
scalability benchmark is currently claimed.

---

## Technical Limitations

The application is designed for educational
and portfolio purposes.

- UDP does not guarantee message delivery,
  ordering, or duplicate prevention.
- Local HTTP communication is not encrypted.
- End-to-end encryption is not implemented.
- Public Internet mode does not verify user identities.
- Users who obtain a public URL can access the chat
  and its available message history.
- Message history is limited to 50 messages
  and is cleared after a server restart.
- Incoming UDP datagrams are limited to
  1024 UTF-8 bytes.
- Incoming messages may be discarded when
  a connection's buffer is full.
- Rate limiting does not provide complete
  denial-of-service protection.
- Cloudflare Quick Tunnels provide temporary URLs.
- Persistent user accounts are not implemented.
- Comprehensive cross-platform testing
  has not yet been completed.
- Internet availability depends on the host computer,
  its network connection, and Cloudflare infrastructure.

The application is not intended for production-grade
secure messaging or confidential communication.

---

## Version History

### Version 2.1.0 — Internet Access Modes

- Added Public Internet mode
- Added multiple authorized email addresses
- Introduced three configurable connection modes
- Updated the Cloudflare process manager
- Added public access confirmation
- Extended the graphical server manager

### Version 2.0.0 — Internet Connectivity

- Added Cloudflare Tunnel integration
- Implemented automatic public URL extraction
- Integrated HTTP, UDP, and Cloudflare lifecycle management
- Added Bearer token authorization
- Introduced Token Bucket rate limiting
- Added concurrent request and session limits
- Added request timeouts and Exponential Backoff
- Implemented asynchronous server startup and shutdown

### Version 1.0.0 — Initial Release

- Custom UDP chat server
- Console-based client
- HTTP gateway
- Responsive web interface
- Web session management
- Connection monitoring
- Message history
- Graphical server manager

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

### Internet Connectivity

- [x] Cloudflare Tunnel integration
- [x] External process management
- [x] Public HTTPS URL generation
- [x] Bearer token authorization
- [x] Token Bucket rate limiting
- [x] Concurrent request and session limits
- [x] Private Internet mode
- [x] Multiple authorized email addresses
- [x] Public Internet mode

### Future Improvements

- [ ] JUnit 5 automated unit tests
- [ ] Automated integration testing
- [ ] Maven build configuration
- [ ] GitHub Actions CI pipeline
- [ ] Performance and load testing
- [ ] Comprehensive cross-platform testing
- [ ] Standalone macOS application
- [ ] Standalone Windows application
- [ ] Cross-platform release distribution
- [ ] Detailed academic project documentation

---

## References

The following technical references provide background
information about the technologies and concepts
used in this project.

### Java

- [Java 21 API Documentation](https://docs.oracle.com/en/java/javase/21/docs/api/)
- [JEP 444 — Virtual Threads](https://openjdk.org/jeps/444)
- [Oracle Java Networking Tutorial](https://docs.oracle.com/javase/tutorial/networking/)
- [DatagramSocket API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/DatagramSocket.html)
- [HttpServer API](https://docs.oracle.com/en/java/javase/21/docs/api/jdk.httpserver/com/sun/net/httpserver/HttpServer.html)
- [ProcessBuilder API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/ProcessBuilder.html)
- [Oracle Swing Tutorial](https://docs.oracle.com/javase/tutorial/uiswing/)

### Networking

- [RFC 768 — User Datagram Protocol](https://www.rfc-editor.org/rfc/rfc768)
- [RFC 9110 — HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110)
- [Cloudflare Quick Tunnels](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/)

### Web Development

- [MDN Fetch API](https://developer.mozilla.org/en-US/docs/Web/API/Fetch_API)
- [MDN JavaScript Guide](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Guide)
- [MDN CSS Media Queries](https://developer.mozilla.org/en-US/docs/Web/CSS/CSS_media_queries)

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
- Concurrent Programming
- Game Development

[GitHub Profile](https://github.com/Jaybi131)

---

<div align="center">

**LAN Chat v2.1.0**

Built with Java — Designed for local and internet-based communication.

</div>
