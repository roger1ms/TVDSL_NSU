package ir.instruction;

public record Label(int id) implements Instruction {
    @Override
    public String toString() {
        return "L" + id + ":";
    }
}
