package ir.instruction;

import ir.operand.Destination;
import ir.operand.Operand;

import java.util.List;

public record Copy(Destination target, Operand value) implements Instruction {
    @Override
    public List<Operand> reads() {
        return List.of(value);
    }

    @Override
    public List<Destination> writes() {
        return List.of(target);
    }

    @Override
    public String toString() {
        return target + " = " + value;
    }
}
