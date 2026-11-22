package ir.operand;

public record Constant(int value) implements Operand {
    @Override
    public String toString() {
        return Integer.toString(value);
    }
}
