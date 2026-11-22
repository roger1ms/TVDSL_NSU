package ir.instruction;

import ir.operand.Operand;
import ir.operand.Temp;

import java.util.List;
import java.util.StringJoiner;

public record InvokeTuple(List<Temp> targets, String function, List<Operand> arguments) implements Instruction {
    public InvokeTuple {
        targets = List.copyOf(targets);
        arguments = List.copyOf(arguments);
    }

    @Override
    public List<Operand> reads() {
        return arguments;
    }

    @Override
    public List<Temp> writes() {
        return targets;
    }

    @Override
    public String toString() {
        StringJoiner results = new StringJoiner(", ");
        for (Temp target : targets) {
            results.add(target.toString());
        }
        StringJoiner call = new StringJoiner(", ", "call " + function + "(", ")");
        for (Operand argument : arguments) {
            call.add(argument.toString());
        }
        return results + " = " + call;
    }
}
