package data;

import java.net.InetSocketAddress;
import java.time.Instant;

// A POJO that represents a network data packet
public record Packet(byte[] payload, InetSocketAddress src,
                     InetSocketAddress dst, Instant time) {

    // Used to represent a packet on the CLI, similar to Python's __repr__()
    public String toString() {
        return "Packet{" +
                "len=" + (payload != null ? payload.length : 0) +
                ", src=" + src +
                ", dst=" + dst +
                ", time=" + time +
                '}';
    }
}