package ir.optimization;

import ir.cfg.CfgBuilder;
import ir.instruction.Binary;
import ir.instruction.Instruction;
import ir.instruction.InvokeTuple;
import ir.instruction.Jump;
import ir.instruction.Label;
import ir.instruction.Return;
import ir.operand.Constant;
import ir.operand.Temp;
import ir.operand.Variable;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class GraphOfConflictsTest {
    @Test
    void findsConflictsInsideBlockAndKeepsIsolatedTemps() {
        Temp left = new Temp(1);
        Temp right = new Temp(2);
        Temp product = new Temp(3);
        List<Instruction> instructions = List.of(
                new Binary(left, "+", new Variable("x"), new Constant(1)),
                new Binary(right, "+", new Variable("y"), new Constant(2)),
                new Binary(product, "*", left, right),
                new Return(List.of(product)));

        Map<Temp, Set<Temp>> graph = new GraphOfConflicts().build(new CfgBuilder(instructions).build());

        assertEquals(Map.of(left, Set.of(right), right, Set.of(left), product, Set.of()), graph);
    }

    @Test
    void findsConflictsAcrossBlocksWithoutSelfEdges() {
        Temp left = new Temp(1);
        Temp right = new Temp(2);
        Temp product = new Temp(3);
        List<Instruction> instructions = List.of(
                new Binary(left, "+", new Variable("x"), new Constant(1)),
                new Jump(10),
                new Label(10),
                new Binary(right, "+", new Variable("y"), new Constant(2)),
                new Jump(20),
                new Label(20),
                new Binary(product, "*", left, right),
                new Return(List.of(product)));

        Map<Temp, Set<Temp>> graph = new GraphOfConflicts().build(new CfgBuilder(instructions).build());

        assertEquals(Map.of(left, Set.of(right), right, Set.of(left), product, Set.of()), graph);
    }

    @Test
    void preventsAnUnusedTupleResultFromOverwritingALiveResult() {
        Temp used = new Temp(1);
        Temp unused = new Temp(2);
        List<Instruction> instructions = List.of(
                new InvokeTuple(List.of(used, unused), "pair", List.of()),
                new Return(List.of(used)));

        Map<Temp, Set<Temp>> graph = new GraphOfConflicts().build(new CfgBuilder(instructions).build());
        Map<Temp, Integer> slots = new GraphColoring().build(graph);

        assertEquals(Map.of(used, Set.of(unused), unused, Set.of(used)), graph);
        assertNotEquals(slots.get(used), slots.get(unused));
    }
}
