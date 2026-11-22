package ir.instruction;

import ir.operand.Operand;
import ir.operand.Temp;

import java.util.List;

public record Unary(Temp target, String op, Operand operand) implements Instruction {
    @Override
    public List<Operand> reads() {
        return List.of(operand);
    }

    @Override
    public List<Temp> writes() {
        return List.of(target);
    }

    @Override
    public String toString() {
        return target + " = " + op + " " + operand;
    }
}
