package ir.optimization;

import ir.cfg.BasicBlock;
import ir.cfg.CfgBuilder;
import ir.cfg.ControlFlowGraph;
import ir.instruction.Instruction;

import java.util.ArrayList;
import java.util.List;

public class IrOptimizer {
    public List<Instruction> optimize(List<Instruction> instructions) {
        ControlFlowGraph graph = new CfgBuilder(instructions).build();
        ConstantPropaganation propagation = new ConstantPropaganation();
        List<Instruction> propagated = new ArrayList<>();
        for (BasicBlock block : graph.blocks()) {
            List<Instruction> optimizedBlock = propagation.optimizeBlock(block);
            propagated.addAll(optimizedBlock);
        }

        ControlFlowGraph propagatedGraph = new CfgBuilder(propagated).build();
        return new DeadCodeElimination().optimize(propagatedGraph);
    }
}
