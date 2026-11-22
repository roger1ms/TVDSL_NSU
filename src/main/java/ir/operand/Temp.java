package ir.operand;

public record Temp(int id) implements Destination {
    @Override
    public String toString() {
        return "t" + id;
    }
}
