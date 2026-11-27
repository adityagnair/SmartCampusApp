package campus.model;

/** Thrown when a room has no free bed left. */
public class RoomFullException extends Exception {

    private static final long serialVersionUID = 1L;

    public RoomFullException(String message) {
        super(message);
    }
}
