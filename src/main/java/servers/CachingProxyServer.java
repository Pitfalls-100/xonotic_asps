package servers;

import data.Packet;
import exceptions.InvalidPacket;
import sniffer.PacketSniffer;

import java.io.IOException;
import java.net.*;
// Could alternatively increment a long type...but why do that though???
import java.time.Instant;
import java.util.Objects;

/*
* One of the 3 main components of this project, this is a Caching Proxy Server
* that initializes a UDP connection to a client instance of Xonotic and a
* self-hosted dedicated server. It could also use a public server, but decided
* against it for environment security purposes.
*/
public class CachingProxyServer {
    // These are explained in the constructor...
    private final int listenPort;
    private final InetSocketAddress gameServer;
    private final PacketSniffer wedgeSniffer;

    /*
     * Additional Fields (...that aren't explained in the constructor)
     *
     *   - running: The loop control variable that initiates/terminates the
     *              server's running process
     *   - clientAddr: The IPv4 address of the client application's host
     *   - lastClientPacket: The time since the last client packet was received
     *                       by the proxy (tracked in a Thread in main)
     *   - lastServerPacket: The time since the last server packet was received
     *                       by the proxy (tracked in a Thread in main)
     *   - TIMEOUT_MS: A static method that will be used in termination logic
     */
    private volatile boolean running = false;
    private volatile InetSocketAddress clientAddr = null;
    private volatile long lastClientPacket = System.currentTimeMillis();
    private volatile long lastServerPacket = System.currentTimeMillis();
    private DatagramSocket socket;

    private static final long TIMEOUT_MS = 10000; // 10 seconds

    /*
     * A public constructor for my Caching Proxy Server class that demonstrates
     * the potential to enable connection between various game clients (or
     * target applications) and host servers
     *
     * @param listenPort - Use the port the server listens on (can also be
     *                     determined using Process Monitor/Explorer)
     * @param serverHost - Can be determined from a DNS query or (if lucky) can
     *                     be self-hosted
     * @param serverPort - Can be found in the network documentation/config file
     *                     of the application
     * @param packetSniffer - Just an instance of the PacketSniffer object...
     */
    public CachingProxyServer(int listenPort, // Don't use 0
                              String serverHost,
                              int serverPort, // Don't use 0
                              PacketSniffer packetSniffer) {
        this.listenPort = listenPort;
        this.gameServer = new InetSocketAddress(serverHost, serverPort);
        this.wedgeSniffer = packetSniffer;
    }

    /*
     * A public method that enables the Caching Proxy Server to MITM the
     * client application and host server by listening on the specified
     * ports. Certain aspects of this method can be changed to tailor
     * the proxy to different targets (i.e. using ServerSocket in place
     * of DatagramSocket)
     */
    public void start() throws IOException, InterruptedException {
        running = true;
        startDisconnectMonitor();

        // Using a normal try to avoid creating a massive try-with-resources
        // (though that now means I need to manually close the UDP socket)
        try {
            socket = new DatagramSocket(listenPort);
            socket.setSoTimeout(0);
            // For presentation purposes, ideally the server would just
            // run silently
            System.out.println("UDP proxy listening on " + listenPort +
                    " forwarding to " + gameServer);
            System.out.println(); // For formatting
        }

        catch (SocketException e) {
            throw new IOException(e);
        }

        byte[] buffer = new byte[65535];

        while (running) {
            DatagramPacket incoming = new DatagramPacket(buffer, buffer.length);
            socket.receive(incoming);

            SocketAddress src = incoming.getSocketAddress();

            byte[] payload = new byte[incoming.getLength()];
            System.arraycopy(incoming.getData(), incoming.getOffset(),
                             payload, 0, incoming.getLength());

            boolean fromServer = isFromServer((InetSocketAddress) src);

            if (!fromServer) {// client → server case
                if (clientAddr == null) {
                    // Client registration mechanism (will be my IP, but
                    // is meant to be configurable for any arbitrary host)
                    clientAddr = (InetSocketAddress) src;
                    System.out.println("Registered client: " + clientAddr);
                }

                else if (!clientAddr.equals(src)) {
                    // Not particularly necessary given the environment
                    // setup, but useful for considering an (exceptionally
                    // rare) edge case
                    System.out.println("Ignoring packet from unexpected client: " + src);
                    continue;
                }

                ///  This line is for demonstration purposes only!
                System.out.print("\rC → S " + payload.length + " bytes");
                lastClientPacket = System.currentTimeMillis();
                Thread.sleep(100);

                Packet packet = new Packet(payload,
                                           (InetSocketAddress) src,
                                           gameServer, Instant.now());

                // Prompting the Packet Sniffer to read traffic
                try { wedgeSniffer.onPacketCaptured(packet); }
                catch (InvalidPacket e) {}

                // Sending request from the client to the server
                DatagramPacket clientToServer;
                clientToServer = new DatagramPacket(payload, payload.length,
                                                    gameServer);
                socket.send(clientToServer);
            }

            else if (fromServer) { // server -> client case

                if (clientAddr == null) {
                    // There is no client to forward to, so we can just
                    // continue running and wait for a client to
                    // register
                    System.out.println("Data received from " +
                                       gameServer.getHostName() +
                                       "but no clients are registered"
                                       + "waiting for clients...");
                    continue;
                }

                /// This line is also for demonstration purposes only!
                System.out.print("\rS → C " + payload.length + " bytes\r");
                lastServerPacket = System.currentTimeMillis();
                Thread.sleep(100);

                Packet packet = new Packet(payload,
                                           (InetSocketAddress) src,
                                           clientAddr, Instant.now());

                // Again, prompting the sniffer to read traffic
                try { wedgeSniffer.onPacketCaptured(packet); }
                catch (InvalidPacket e) {}

                // Sending response from the server to the client
                DatagramPacket serverToClient;
                serverToClient = new DatagramPacket(payload,
                                                    payload.length,
                                                    clientAddr);
                socket.send(serverToClient);
            }
        }

        if (running == false) socket.close();
    }

    // A simple method that terminates the Caching Proxy Server start() process
    public void stop() {
        running = false;
        // Because receive is a blocking call, and I'm using normal threads,
        // it needs to be unblocked so that execution can return to main
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }

    // Another (relatively) simple method that determines the source of traffic
    // using the IP address and port
    public boolean isFromServer(InetSocketAddress srcAddr) {
        // Using the game server as that is generally going to remain "static"
        return Objects.equals(srcAddr.getAddress(), gameServer.getAddress())
               && srcAddr.getPort() == gameServer.getPort();
    }

    /*
    * A (slightly more) complex method that tracks packet reception times
    * from start() to determine if either (or both) the client and/or server
    * has disconnected from the proxy.
    *
    * Because Xonotic utilizes UDP, its connectionlessness prevents the use
    * of an acknowledgement (ACK) mechanism for packet validation. This lack
    * of an ACK scheme also makes it difficult to determine disconnections.
    * Thus, we use the "time since last packet" scheme with a (reasonable)
    * timeout value to determine when the proxy should halt. At that point,
    * program cleanup occurs.
    */
    private void startDisconnectMonitor() {
        new Thread(() -> {
            while (running) {
                long now = System.currentTimeMillis();
                long clientTime = now - lastClientPacket;
                long serverTime = now - lastServerPacket;

                if (clientTime > TIMEOUT_MS && serverTime > TIMEOUT_MS) {
                    System.out.println();
                    System.out.println(); // Just for formatting
                    System.out.println("Cannot establish a connection " +
                                       "to any client...");
                    System.out.println("Cannot establish a connection to " +
                                       gameServer + "...");

                    stop();
                }

                try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
            }
        }).start();
    }
}