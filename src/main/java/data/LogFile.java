package data;

import java.time.Instant;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/*
* An important (though not critical) class in this project that
* asynchronously logs packets captured by the Packet Sniffer
*/
public class LogFile implements AutoCloseable {
    private final BlockingQueue<String> logQueue = new LinkedBlockingQueue<>();
    private final Thread worker;
    private volatile boolean running = true;
    private final Path logPath;

    public LogFile(Path logPath) throws IOException {
        this.logPath = logPath;

        BufferedWriter writer = Files.newBufferedWriter(logPath);

        worker = new Thread(() -> {
            try (writer) {
                while (running || !logQueue.isEmpty()) {
                    String line = logQueue.take();
                    writer.write(line);
                    writer.newLine();
                    writer.flush();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }, "LogFile-Worker");

        worker.start();
    }

    public void logPacket(Packet packet) {
        String line = String.format(
                "%s | %s -> %s | len=%d",
                packet.time().toString(),
                packet.src(),
                packet.dst(),
                packet.payload().length
        );
        logQueue.offer(line);
    }

    /*
    * A private method that is implemented purely for presentation purposes.
    * As a proper project of this type wouldn't display information about its
    * processing. Simply prints a summary of the log contents to demonstrate
    * the functionality of this class (in relation to its operability with the
    * classes that communicate with its instances.
    */
    private void printSummary() {
        try {
            long count = 0;
            long totalBytes = 0;
            Instant first = null;
            Instant last = null;

            for (String line : Files.readAllLines(logPath)) {
                count++;

                // Parse timestamp
                String timestampStr = line.substring(0, line.indexOf(" |"));
                Instant ts = Instant.parse(timestampStr);

                if (first == null) first = ts;
                last = ts;

                int lenIndex = line.lastIndexOf("len=");
                if (lenIndex != -1) {
                    String lenStr = line.substring(lenIndex + 4).trim();
                    totalBytes += Long.parseLong(lenStr);
                }
            }

            System.out.println("\n===== Log Summary =====");
            System.out.println("Packets logged: " + count);
            System.out.println("Total bytes:    " + totalBytes);
            if (first != null) {
                System.out.println("First packet:   " + first);
                System.out.println("Last packet:    " + last);
            }
            System.out.println("=======================\n");

        }

        catch (IOException e) {
            System.err.println("Failed to read log for summary: " + e.getMessage());
        }
    }

    @Override
    public void close() {
        try {
            running = false;
            worker.interrupt();
            worker.join(); // Waiting for the thread to finish writing

            printSummary();
        }

        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}