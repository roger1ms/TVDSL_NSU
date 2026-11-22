package ir.optimization;

import ir.cfg.BasicBlock;
import ir.cfg.ControlFlowGraph;
import ir.instruction.Binary;
import ir.instruction.Copy;
import ir.instruction.CopyArray;
import ir.instruction.Instruction;
import ir.instruction.Unary;
import ir.operand.Constant;
import ir.operand.Destination;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DeadCodeElimination {
    public List<Instruction> optimize(ControlFlowGraph graph) {
        Map<Integer, Set<Destination>> liveOut = new LivenessAnalysis().liveOut(graph);
        List<Instruction> optimized = new ArrayList<>();
        for (BasicBlock block : graph.blocks()) {
            optimized.addAll(optimizeBlock(block, liveOut.get(block.id())));
        }
        return optimized;
    }

    public List<Instruction> optimizeBlock(BasicBlock block, Set<Destination> liveOut) {
        List<Instruction> instructions = block.instructions();
        List<Instruction> optimized = new ArrayList<>();
        Set<Destination> live = new HashSet<>(liveOut);

        for (int i = instructions.size() - 1; i >= 0; i--) {
            Instruction instruction = instructions.get(i);
            if (canDiscard(instruction) && Collections.disjoint(live, instruction.writes())) {
                continue;
            }
            LivenessAnalysis.updateLive(live, instruction);
            optimized.add(instruction);
        }

        Collections.reverse(optimized);
        return optimized;
    }

    private boolean canDiscard(Instruction instruction) {
        return switch (instruction) {
            case Copy copy -> true;
            case CopyArray copy -> true;
            case Unary unary -> unary.op().equals("-") || unary.op().equals("not");
            case Binary binary -> switch (binary.op()) {
                case "+", "-", "*", "==", "!=", "<", "<=", ">", ">=", "and", "or", "->" -> true;
                case "/", "%" -> binary.right() instanceof Constant divisor && divisor.value() != 0;
                default -> false;
            };
            default -> false;
        };
    }
}
