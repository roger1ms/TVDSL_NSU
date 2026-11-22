package ir.optimization;

import ir.cfg.BasicBlock;
import ir.cfg.ControlFlowGraph;
import ir.instruction.Instruction;
import ir.operand.Destination;
import ir.operand.Temp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GraphOfConflicts {
    public Map<Temp, Set<Temp>> build(ControlFlowGraph graph) {
        Map<Integer, Set<Destination>> liveOut = new LivenessAnalysis().liveOut(graph);
        Map<Temp, Set<Temp>> graphOfConflicts = new HashMap<>();
        for (BasicBlock block : graph.blocks()) {
            buildBlock(graphOfConflicts, block, liveOut.get(block.id()));
        }
        return graphOfConflicts;
    }

    public void buildBlock(Map<Temp, Set<Temp>> graph, BasicBlock block, Set<Destination> liveOut) {
        List<Instruction> instructions = block.instructions();
        Set<Destination> live = new HashSet<>(liveOut);

        for (int i = instructions.size() - 1; i >= 0; i--) {
            Instruction instruction = instructions.get(i);
            for (Destination target : instruction.writes()) {
                if (target instanceof Temp temp) {
                    addConflicts(graph, temp, live);
                }
            }
            LivenessAnalysis.updateLive(live, instruction);
        }
    }

    private void addConflicts(Map<Temp, Set<Temp>> graph, Temp temp, Set<Destination> live) {
        Set<Temp> conflicts = graph.computeIfAbsent(temp, key -> new HashSet<>());
        for (Destination destination : live) {
            if (destination instanceof Temp neighbor && !temp.equals(neighbor)) {
                conflicts.add(neighbor);
                graph.computeIfAbsent(neighbor, key -> new HashSet<>()).add(temp);
            }
        }
    }
}
