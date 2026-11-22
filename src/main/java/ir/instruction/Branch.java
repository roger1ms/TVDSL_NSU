package ir.instruction;

import ir.operand.Operand;

import java.util.List;

public record Branch(Operand cond, int id_true, int id_false) implements Instruction {
    @Override
    public List<Operand> reads() {
        return List.of(cond);
    }

    @Override
    public String toString() {
        return "branch " + cond + ", L" + id_true + ", L" + id_false;
    }
}
