package ir.optimization;

import ir.cfg.BasicBlock;
import ir.cfg.ControlFlowGraph;
import ir.instruction.Instruction;
import ir.operand.Destination;
import ir.operand.Operand;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LivenessAnalysis {
    public Map<Integer, Set<Destination>> liveOut(ControlFlowGraph graph) {
        Map<Integer, Set<Destination>> liveIn = new HashMap<>();
        Map<Integer, Set<Destination>> liveOut = new HashMap<>();
        List<BasicBlock> blocks = graph.blocks();

        boolean changed;
        do {
            changed = false;
            for (int i = blocks.size() - 1; i >= 0; i--) {
                BasicBlock block = blocks.get(i);
                Set<Destination> out = new HashSet<>();
                for (int successor : graph.successors().get(block.id())) {
                    out.addAll(liveIn.getOrDefault(successor, Set.of()));
                }
                liveOut.put(block.id(), Set.copyOf(out));

                Set<Destination> in = new HashSet<>(out);
                List<Instruction> instructions = block.instructions();
                for (int j = instructions.size() - 1; j >= 0; j--) {
                    updateLive(in, instructions.get(j));
                }
                if (!in.equals(liveIn.put(block.id(), in))) {
                    changed = true;
                }
            }
        } while (changed);

        return Map.copyOf(liveOut);
    }

    static void updateLive(Set<Destination> live, Instruction instruction) {
        live.removeAll(instruction.writes());
        for (Operand operand : instruction.reads()) {
            if (operand instanceof Destination destination) {
                live.add(destination);
            }
        }
    }
}
