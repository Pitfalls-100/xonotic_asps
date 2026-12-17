package sniffer;

import data.*;
import exceptions.InvalidPacket;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/*
 * Another of the 3 main components of this project, this is a Packet Sniffer
 * that utilizes the "wedge method" (as described in Intro to SSE) to read
 * captured packets from the Caching Proxy Server for later cryptographic
 * analysis. I have not yet implemented this within the project as I'm waiting
 * until I take CS-UY 4783 Applied Cryptography to actually implement the
 * decryption logic.
 */
public class PacketSniffer {
    private final PacketQueue packetQueue;
    private final LogFile logFile;

    public PacketSniffer(PacketQueue packetQueue, LogFile logFile) {
        this.packetQueue = packetQueue;
        this.logFile = logFile;
    }

    public void onPacketCaptured(Packet packet) throws InvalidPacket {
        // 1. Basic validation (placeholder)
        if (!validatePacket(packet)) {
            // Handling invalid packet using a custom exception
            String message = "Invalid packet dropped: " + packet;
            throw new InvalidPacket(message);
        }

        // Queueing for future cryptographic processing
        packetQueue.enqueue(packet);

        // Logging the packet
        logFile.logPacket(packet);
    }

    private boolean validatePacket(Packet packet) {
        byte[] data = packet.payload();

        /*
        * Validation is based on DarkPlaces Networking Protocol which Xonotic
        * (and Quake by extension) rely on for packet validation
        */
        int header = ByteBuffer.wrap(data, 0, 4)
                               .order(ByteOrder.LITTLE_ENDIAN).getInt();

        return header < 0; // if -1, UDP packet (which is valid)

        //return packet.payload() != null && packet.payload().length > 0;
    }
}
