package campus.model;

/** Anything that can answer a free-text query. */
public interface Searchable {

    boolean matches(String query);
}
