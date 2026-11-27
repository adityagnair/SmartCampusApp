package campus.model;

/**
 * Base class for people on campus (Unit I: object references, this, encapsulation).
 */
public abstract class Person {

    private final int id;
    private String name;
    private String phone;

    protected Person(int id, String name) {
        this.id = id;
        setName(name);
    }

    public final int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /** this.name distinguishes the field from the setName parameter. */
    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name must not be blank");
        }
        this.name = name.trim();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone == null ? null : phone.trim();
    }

    public String describe() {
        return "#" + id + " " + name;
    }

    @Override
    public String toString() {
        return describe();
    }
}
