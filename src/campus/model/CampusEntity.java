package campus.model;

/**
 * Root of the accommodation hierarchy (Unit II: multilevel inheritance).
 * CampusEntity -> AccommodationUnit -> HostelRoom
 */
public abstract class CampusEntity {

    private final String code;

    protected CampusEntity(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Entity code must not be blank");
        }
        this.code = code.trim().toUpperCase();
    }

    public final String getCode() {
        return code;
    }

    /** Each concrete entity describes itself; subclasses may extend the parent version. */
    public abstract String describe();
}
