package ir.instruction;

import ir.operand.Operand;
import ir.operand.Temp;

import java.util.List;

public record Binary(Temp target, String op, Operand left, Operand right) implements Instruction {
    @Override
    public List<Operand> reads() {
        return List.of(left, right);
    }

    @Override
    public List<Temp> writes() {
        return List.of(target);
    }

    @Override
    public String toString() {
        return target + " = " + left + " " + op + " " + right;
    }
}
