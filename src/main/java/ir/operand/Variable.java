package ir.operand;

public record Variable(String name) implements Destination {
    @Override
    public String toString() {
        return name;
    }
}
