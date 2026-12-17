package exceptions;

// A custom exception for Packet Validation
public class InvalidPacket extends Exception {
    // A simple parameterized constructor for my custom exception
    public InvalidPacket(String message) {
        super(message);
    }
}
