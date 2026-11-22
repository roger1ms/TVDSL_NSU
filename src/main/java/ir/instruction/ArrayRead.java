package ir.instruction;

import ir.operand.Operand;
import ir.operand.Temp;

import java.util.List;

public record ArrayRead(Temp target, Operand array, Operand index) implements Instruction {
    @Override
    public List<Operand> reads() {
        return List.of(array, index);
    }

    @Override
    public List<Temp> writes() {
        return List.of(target);
    }

    @Override
    public String toString() {
        return target + " = " + array + "[" + index + "]";
    }
}
