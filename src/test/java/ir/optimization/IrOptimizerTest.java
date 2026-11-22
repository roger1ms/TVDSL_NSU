package ir.optimization;

import ir.instruction.Binary;
import ir.instruction.Instruction;
import ir.instruction.Return;
import ir.operand.Constant;
import ir.operand.Temp;
import ir.operand.Variable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IrOptimizerTest {
    @Test
    void removesTemporaryAfterPropagatingItsConstant() {
        Temp sum = new Temp(1);
        Temp product = new Temp(2);
        Variable x = new Variable("x");
        Return exit = new Return(List.of(product));
        List<Instruction> original = List.of(
                new Binary(sum, "+", new Constant(2), new Constant(3)),
                new Binary(product, "*", sum, x),
                exit);

        assertEquals(List.of(new Binary(product, "*", new Constant(5), x), exit),
                new IrOptimizer().optimize(original));
    }
}
