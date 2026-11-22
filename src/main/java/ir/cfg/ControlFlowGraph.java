package ir.cfg;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record ControlFlowGraph(List<BasicBlock> blocks, Map<Integer, Set<Integer>> successors) {
    public ControlFlowGraph {
        blocks = List.copyOf(blocks);
        Map<Integer, Set<Integer>> copy = new HashMap<>();
        successors.forEach((blockId, targets) -> copy.put(blockId, Set.copyOf(targets)));
        successors = Map.copyOf(copy);
    }
}
