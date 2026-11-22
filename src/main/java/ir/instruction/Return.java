package ir.instruction;

import ir.operand.Operand;

import java.util.List;
import java.util.StringJoiner;

public record Return(List<Operand> values) implements Instruction {
    public Return {
        values = List.copyOf(values);
    }

    @Override
    public List<Operand> reads() {
        return values;
    }

    @Override
    public String toString() {
        StringJoiner joined = new StringJoiner(", ", "return ", "").setEmptyValue("return");
        for (Operand value : values) {
            joined.add(value.toString());
        }
        return joined.toString();
    }
}
