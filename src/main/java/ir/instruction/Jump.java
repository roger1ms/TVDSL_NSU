package ir.instruction;

public record Jump(int id) implements Instruction {
    @Override
    public String toString() {
        return "jump L" + id;
    }
}
