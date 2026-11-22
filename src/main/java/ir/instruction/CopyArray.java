package ir.instruction;

import ir.operand.Operand;
import ir.operand.Variable;

import java.util.List;

public record CopyArray(Variable target, Operand value) implements Instruction {
    @Override
    public List<Operand> reads() {
        return List.of(value);
    }

    @Override
    public List<Variable> writes() {
        return List.of(target);
    }

    @Override
    public String toString() {
        return target + " = copy_array " + value;
    }
}
