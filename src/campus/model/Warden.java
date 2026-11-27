package campus.model;

/** Second subclass of Person, so the base class is genuinely polymorphic. */
public class Warden extends Person {

    private final String shift;
    private final String block;

    public Warden(int id, String name, String shift, String block) {
        super(id, name);
        this.shift = shift;
        this.block = block;
    }

    public String getShift() {
        return shift;
    }

    public String getBlock() {
        return block;
    }

    @Override
    public String describe() {
        return "Warden " + getName() + " · " + shift + " shift · block " + block;
    }
}
