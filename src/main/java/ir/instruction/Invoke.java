package ir.instruction;

import ir.operand.Operand;
import ir.operand.Temp;

import java.util.List;
import java.util.StringJoiner;

public record Invoke(Temp target, String function, List<Operand> arguments) implements Instruction {
    public Invoke {
        arguments = List.copyOf(arguments);
    }

    @Override
    public List<Operand> reads() {
        return arguments;
    }

    @Override
    public List<Temp> writes() {
        return List.of(target);
    }

    @Override
    public String toString() {
        StringJoiner joined = new StringJoiner(", ", target + " = call " + function + "(", ")");
        for (Operand argument : arguments) {
            joined.add(argument.toString());
        }
        return joined.toString();
    }
}
