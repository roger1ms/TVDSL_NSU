package ir.optimization;

import ir.cfg.BasicBlock;
import ir.cfg.CfgBuilder;
import ir.instruction.Binary;
import ir.instruction.Branch;
import ir.instruction.Copy;
import ir.instruction.Instruction;
import ir.instruction.Invoke;
import ir.instruction.Jump;
import ir.instruction.Label;
import ir.instruction.Return;
import ir.operand.Constant;
import ir.operand.Temp;
import ir.operand.Variable;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeadCodeEliminationTest {
    private final DeadCodeElimination dce = new DeadCodeElimination();

    @Test
    void removesOverwrittenValuesAndPreservesInstructionOrder() {
        Variable r = new Variable("r");
        Temp result = new Temp(1);
        Copy first = new Copy(r, new Constant(1));
        Copy second = new Copy(r, new Constant(2));
        Binary sum = new Binary(result, "+", r, r);
        Return exit = new Return(List.of(result, new Constant(0)));

        assertEquals(List.of(second, sum, exit), optimizeBlock(first, second, sum, exit));
    }

    @Test
    void keepsCallsAndDefinitionsReadByCallAndBranch() {
        Variable argument = new Variable("a");
        Temp condition = new Temp(2);
        Copy setArgument = new Copy(argument, new Constant(1));
        Invoke call = new Invoke(new Temp(1), "f", List.of(argument, new Constant(2)));
        Binary compare = new Binary(condition, ">", new Variable("x"), new Constant(0));
        Branch branch = new Branch(condition, 10, 20);

        assertEquals(List.of(setArgument, call, compare, branch),
                optimizeBlock(setArgument, call, compare, branch));
    }

    @Test
    void preservesPotentialDivisionErrors() {
        Constant one = new Constant(1);
        Constant zero = new Constant(0);
        Variable denominator = new Variable("x");
        Binary divideByZero = new Binary(new Temp(1), "/", one, zero);
        Binary moduloByZero = new Binary(new Temp(2), "%", one, zero);
        Binary divideByUnknown = new Binary(new Temp(3), "/", one, denominator);
        Binary safeDivision = new Binary(new Temp(4), "/", one, one);
        Return exit = new Return(List.of(zero));

        assertEquals(List.of(divideByZero, moduloByZero, divideByUnknown, exit),
                optimizeBlock(divideByZero, moduloByZero, divideByUnknown, safeDivision, exit));
    }

    @Test
    void keepsValueReadInSuccessorBlock() {
        Variable result = new Variable("r");
        List<Instruction> instructions = List.of(
                new Copy(result, new Constant(2)), new Label(10), new Return(List.of(result)));

        assertEquals(instructions, dce.optimize(new CfgBuilder(instructions).build()));
    }

    @Test
    void keepsValueReadOnNextLoopIteration() {
        Variable x = new Variable("x");
        Variable condition = new Variable("condition");
        List<Instruction> instructions = List.of(
                new Jump(10),
                new Label(10),
                new Invoke(new Temp(1), "f", List.of(x)),
                new Branch(condition, 20, 30),
                new Label(20),
                new Copy(x, new Constant(1)),
                new Jump(10),
                new Label(30),
                new Return(List.of(new Constant(0))));

        assertEquals(instructions, dce.optimize(new CfgBuilder(instructions).build()));
    }

    private List<Instruction> optimizeBlock(Instruction... instructions) {
        return dce.optimizeBlock(new BasicBlock(0, List.of(instructions)), Set.of());
    }
}
