package servers;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Random;

public class XonoticMITMServer {

    private final int port;
    private volatile boolean running = false;
    private final Random random = new Random();

    public XonoticMITMServer(int port) {
        this.port = port;
    }

    // Similar to the start() method use by the Caching Proxy Server
    public void start() throws IOException {
        running = true;
        DatagramSocket socket;
        try {
            socket = new DatagramSocket(port);
            System.out.println("XonoticEmuServer listening on " + port);
        }

        catch (SocketException e) {
            throw new IOException(e);
        }

        byte[] buffer = new byte[65535];

        while (running) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            socket.receive(packet);

            String cmd = new String(packet.getData(), packet.getOffset(),
                                    packet.getLength(),
                                    StandardCharsets.US_ASCII).trim();

            if (!cmd.startsWith("\u00FF\u00FF\u00FF\u00FF")) {
                continue;
            }

            String payload = cmd.substring(4).trim();

            /*
            * The following sequence of conditional control-flow statements
            * are simply a (very) rudimentary implementation (or rather
            * emulation) of Xonotic's UDP based commands based on kphillisjr's
            * documentation at...
            * https://github.com/kphillisjr/dpmaster/blob/master/doc/techinfo.txt
            */

            if (payload.startsWith("getchallenge")) {
                int challenge = random.nextInt(100000);
                String response = "\u00FF\u00FF\u00FF\u00FFchallengeResponse " + challenge + "\n";
                sendString(socket, response, packet.getSocketAddress());
            }

            else if (payload.startsWith("getinfo")) {
                String response = "\u00FF\u00FF\u00FF\u00FFinfoResponse\n" +
                                  "\\hostname\\Xonotic Test MITM Server" +
                                  "\\map\\testmap\\players\\0\n";

                sendString(socket, response, packet.getSocketAddress());
            }

            else {
                String response = "\u00FF\u00FF\u00FF\u00FFprint\n" +
                                  "Not implemented...\n";

                sendString(socket, response, packet.getSocketAddress());
            }
        }

        if (running == false) socket.close(); // Because I'm using just "try"
    }

    // A private method that sends a static (for now) string response
    // to the Caching Proxy Server and client
    private void sendString(DatagramSocket socket, String s,
                            SocketAddress addr) throws IOException {
        byte[] data = s.getBytes(StandardCharsets.ISO_8859_1);
        DatagramPacket dataOut = new DatagramPacket(data, data.length, addr);
        socket.send(dataOut);
    }

    public void stop() {
        running = false;
    }
}