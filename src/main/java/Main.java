// In the default package...

import data.*;
import servers.*;
import sniffer.*;

import java.net.SocketException;
import java.nio.channels.AsynchronousCloseException;
import java.nio.file.Paths;

public class Main {
    public static void main(String[] args) throws Exception {
        // Core components
        PacketQueue packetQueue = new PacketQueue();
        LogFile logFile = new LogFile(Paths.get("packets.log"));
        PacketSniffer sniffer = new PacketSniffer(packetQueue, logFile);

        // Emulated game server (handles UDP requests only)
        XonoticMITMServer emuServer = new XonoticMITMServer(26002);

        new Thread(() -> {
            try {
                emuServer.start();
            }

            catch (Exception e) {
                e.printStackTrace();
            }
        }).start();

        // Proxy between client and emulated server
        CachingProxyServer proxy = new CachingProxyServer(
                26001,          // proxy listens here
                "localhost",   // target host
                26000,          // target port (emu server)
                sniffer
        );

        try { proxy.start(); }
        // Both catch clauses do nothing as they are simply meant to progress
        // program execution to the "cleanup" tasks in the following try block
        catch (SocketException e) {}
        catch (AsynchronousCloseException e) {}

        // This point is only reached when the proxy detects disconnections
        try {
            emuServer.stop();
            logFile.close();
        }

        catch (Exception e) {
            e.printStackTrace();
        }
    }
}
