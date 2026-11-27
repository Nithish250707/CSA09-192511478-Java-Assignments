package reg.model;

public record Event(int id, String title) {
    @Override public String toString() { return title; }
}
