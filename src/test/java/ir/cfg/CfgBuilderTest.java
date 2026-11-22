package ir.cfg;

import ir.instruction.Binary;
import ir.instruction.Branch;
import ir.instruction.Copy;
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
import static org.junit.jupiter.api.Assertions.assertThrows;

class CfgBuilderTest {
    @Test
    void buildsLoopWithFallthroughAndBackEdge() {
        Variable result = new Variable("r");
        Variable limit = new Variable("limit");
        Temp condition = new Temp(1);
        Temp incremented = new Temp(2);
        Copy initialize = new Copy(result, new Constant(0));
        Label check = new Label(10);
        Binary compare = new Binary(condition, "<", result, limit);
        Branch branch = new Branch(condition, 20, 30);
        Label loop = new Label(20);
        Binary increment = new Binary(incremented, "+", result, new Constant(1));
        Copy update = new Copy(result, incremented);
        Jump repeat = new Jump(10);
        Label end = new Label(30);
        Return exit = new Return(List.of(result));

        CfgBuilder builder = new CfgBuilder(List.of(
                initialize, check, compare, branch, loop, increment, update, repeat, end, exit));
        ControlFlowGraph graph = builder.build();

        assertEquals(List.of(
                new BasicBlock(0, List.of(initialize)),
                new BasicBlock(1, List.of(check, compare, branch)),
                new BasicBlock(2, List.of(loop, increment, update, repeat)),
                new BasicBlock(3, List.of(end, exit))), graph.blocks());
        assertEquals(Map.of(0, Set.of(1), 1, Set.of(2, 3), 2, Set.of(1), 3, Set.of()),
                graph.successors());
        assertEquals(graph, builder.build());
    }

    @Test
    void separatesConsecutiveLabelsAndCodeAfterTerminators() {
        Variable result = new Variable("r");
        Jump jump = new Jump(20);
        Copy write = new Copy(result, new Constant(0));
        Label first = new Label(10);
        Label second = new Label(20);
        Return exit = new Return(List.of(result));
        ControlFlowGraph graph = new CfgBuilder(List.of(jump, write, first, second, exit, write)).build();

        assertEquals(List.of(
                new BasicBlock(0, List.of(jump)),
                new BasicBlock(1, List.of(write)),
                new BasicBlock(2, List.of(first)),
                new BasicBlock(3, List.of(second, exit)),
                new BasicBlock(4, List.of(write))), graph.blocks());
        assertEquals(Map.of(0, Set.of(3), 1, Set.of(2), 2, Set.of(3), 3, Set.of(), 4, Set.of()),
                graph.successors());
    }

    @Test
    void addsOneEdgeWhenBranchTargetsCoincide() {
        Branch branch = new Branch(new Constant(1), 10, 10);
        Return exit = new Return(List.of(new Constant(0)));

        ControlFlowGraph graph = new CfgBuilder(List.of(branch, new Label(10), exit)).build();

        assertEquals(Map.of(0, Set.of(1), 1, Set.of()), graph.successors());
    }

    @Test
    void rejectsMissingAndDuplicateLabels() {
        assertThrows(IllegalArgumentException.class, () -> new CfgBuilder(List.of(new Jump(10))).build());
        assertThrows(IllegalArgumentException.class, () -> new CfgBuilder(List.of(new Label(10), new Label(10))).build());
    }
}
