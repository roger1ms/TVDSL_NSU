package ir.instruction;

import ir.operand.Operand;
import ir.operand.Variable;

import java.util.List;

public record ArrayUpdate(Variable target, Operand index, Operand value) implements Instruction {
    @Override
    public List<Operand> reads() {
        return List.of(target, index, value);
    }

    @Override
    public List<Variable> writes() {
        return List.of(target);
    }

    @Override
    public String toString() {
        return target + " = set(" + target + ", " + index + ", " + value + ")";
    }
}
