package ir.optimization;

import ir.cfg.BasicBlock;
import ir.instruction.Binary;
import ir.instruction.Copy;
import ir.instruction.Instruction;
import ir.instruction.Invoke;
import ir.instruction.Unary;
import ir.operand.Constant;
import ir.operand.Temp;
import ir.operand.Variable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConstantPropagationTest {
    private final ConstantPropaganation optimization = new ConstantPropaganation();

    @Test
    void preservesUnknownCopyAndForgetsPreviousValue() {
        Variable result = new Variable("r");
        List<Instruction> original = List.of(
                new Copy(result, new Constant(2)),
                new Copy(result, new Variable("x")),
                new Binary(new Temp(1), "+", result, new Constant(1)));

        assertEquals(original, optimization.optimizeBlock(new BasicBlock(0, original)));
    }

    @Test
    void substitutesEachOperandAndFoldsComparisons() {
        Variable x = new Variable("x");
        Variable y = new Variable("y");
        Constant two = new Constant(2);
        Temp product = new Temp(1);
        Temp comparison = new Temp(2);
        Copy initialize = new Copy(x, two);

        assertEquals(List.of(
                        initialize,
                        new Binary(product, "*", two, y),
                        new Copy(comparison, new Constant(1))),
                optimize(initialize, new Binary(product, "*", x, y),
                        new Binary(comparison, "<", x, new Constant(3))));
    }

    @Test
    void simplifiesOperationsWithIdentityOperands() {
        Variable x = new Variable("x");
        Variable oneVariable = new Variable("unit");
        Constant zero = new Constant(0);
        Constant one = new Constant(1);
        Copy initialize = new Copy(oneVariable, one);
        List<Instruction> optimized = optimize(initialize,
                new Binary(new Temp(1), "+", x, zero),
                new Binary(new Temp(2), "+", zero, x),
                new Binary(new Temp(3), "-", x, zero),
                new Binary(new Temp(4), "*", x, one),
                new Binary(new Temp(5), "*", oneVariable, x),
                new Binary(new Temp(6), "/", x, oneVariable));

        assertEquals(List.of(initialize,
                        new Copy(new Temp(1), x), new Copy(new Temp(2), x), new Copy(new Temp(3), x),
                        new Copy(new Temp(4), x), new Copy(new Temp(5), x), new Copy(new Temp(6), x)),
                optimized);
    }

    @Test
    void simplifiesSubtractionFromZeroAndPreservesDivision() {
        Variable x = new Variable("x");
        Constant zero = new Constant(0);
        Temp result = new Temp(1);
        Binary subtraction = new Binary(result, "-", zero, x);
        Binary reciprocal = new Binary(new Temp(2), "/", new Constant(1), x);
        Binary divisionByZero = new Binary(new Temp(3), "/", x, zero);

        assertEquals(List.of(new Unary(result, "-", x), reciprocal, divisionByZero),
                optimize(subtraction, reciprocal, divisionByZero));
    }

    @Test
    void simplifiesSubtractionAfterPropagatingZero() {
        Variable zero = new Variable("zero");
        Variable x = new Variable("x");
        Temp result = new Temp(1);
        Copy initializeZero = new Copy(zero, new Constant(0));
        Copy initializeResult = new Copy(result, new Constant(2));
        Binary useResult = new Binary(new Temp(2), "+", result, new Constant(1));

        assertEquals(List.of(initializeZero, initializeResult, new Unary(result, "-", x), useResult),
                optimize(initializeZero, initializeResult, new Binary(result, "-", zero, x), useResult));
    }

    @Test
    void simplifiesMultiplicationByZeroOnEitherSide() {
        Variable x = new Variable("x");
        Variable zeroVariable = new Variable("zero");
        Constant zero = new Constant(0);
        Temp left = new Temp(1);
        Temp right = new Temp(2);
        Temp sum = new Temp(3);
        Copy initialize = new Copy(zeroVariable, zero);

        assertEquals(List.of(initialize, new Copy(left, zero), new Copy(right, zero), new Copy(sum, zero)),
                optimize(initialize, new Binary(left, "*", x, zeroVariable),
                        new Binary(right, "*", zero, x), new Binary(sum, "+", left, right)));
    }

    @Test
    void foldsKnownNonzeroSelfDivisionAndPreservesZeroOverZero() {
        Variable x = new Variable("x");
        Variable result = new Variable("r");
        Constant zero = new Constant(0);
        Temp quotient = new Temp(1);
        Temp invalid = new Temp(2);
        Copy initialize = new Copy(x, new Constant(-7));
        Binary divisionByZero = new Binary(invalid, "/", zero, zero);
        Copy useInvalid = new Copy(result, invalid);

        assertEquals(List.of(initialize, new Copy(quotient, new Constant(1)), divisionByZero, useInvalid),
                optimize(initialize, new Binary(quotient, "/", x, x), divisionByZero, useInvalid));
    }

    @Test
    void preservesDivisionAndRemainderByZeroWithSubstitutedOperands() {
        Variable x = new Variable("x");
        Constant one = new Constant(1);
        Constant zero = new Constant(0);
        Temp quotient = new Temp(1);
        Temp remainder = new Temp(2);
        Copy initialize = new Copy(x, one);

        assertEquals(List.of(initialize, new Binary(quotient, "/", one, zero),
                        new Binary(remainder, "%", one, zero)),
                optimize(initialize, new Binary(quotient, "/", x, zero),
                        new Binary(remainder, "%", x, zero)));
    }

    @Test
    void foldsUnaryOperatorsAndTracksTheirResults() {
        Temp negated = new Temp(1);
        Temp inverted = new Temp(2);
        Temp result = new Temp(3);

        assertEquals(List.of(
                        new Copy(negated, new Constant(-3)),
                        new Copy(inverted, new Constant(1)),
                        new Copy(result, new Constant(-2))),
                optimize(new Unary(negated, "-", new Constant(3)),
                        new Unary(inverted, "not", new Constant(0)),
                        new Binary(result, "+", negated, inverted)));
    }

    @Test
    void forgetsTemporariesOverwrittenByUnknownResults() {
        Temp target = new Temp(1);
        Variable x = new Variable("x");
        Constant one = new Constant(1);
        Copy initialize = new Copy(target, one);
        Binary useTarget = new Binary(new Temp(2), "+", target, one);
        List<Instruction> writes = List.of(
                new Unary(target, "-", x),
                new Binary(target, "+", x, one),
                new Invoke(target, "f", List.of(x)));

        for (Instruction write : writes) {
            assertEquals(List.of(initialize, write, useTarget), optimize(initialize, write, useTarget));
        }
    }

    private List<Instruction> optimize(Instruction... instructions) {
        return optimization.optimizeBlock(new BasicBlock(0, List.of(instructions)));
    }
}
