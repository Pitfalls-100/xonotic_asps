package sniffer;

import data.Packet;
import java.util.ArrayDeque;
import java.util.Queue;

/*
* A simple class that obfuscates the method internals of the Data
* Structure used in conjunction with the Packet Sniffer
*/
public class PacketQueue {
    private final Queue<Packet> queue = new ArrayDeque<>();

    public synchronized void enqueue(Packet packet) {
        queue.offer(packet);
    }

    public synchronized Packet dequeue() {
        return queue.poll();
    }

    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }
}
