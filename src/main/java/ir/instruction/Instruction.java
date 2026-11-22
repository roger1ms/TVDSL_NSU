package ir.instruction;

import ir.operand.Destination;
import ir.operand.Operand;

import java.util.List;

public interface Instruction {
    default List<Operand> reads() {
        return List.of();
    }

    default List<? extends Destination> writes() {
        return List.of();
    }
}
