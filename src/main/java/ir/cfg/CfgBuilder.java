package ir.cfg;

import ir.instruction.Branch;
import ir.instruction.Instruction;
import ir.instruction.Jump;
import ir.instruction.Label;
import ir.instruction.Return;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CfgBuilder {
    private final List<Instruction> instructions;

    public CfgBuilder(List<Instruction> instructions) {
        this.instructions = List.copyOf(instructions);
    }

    public ControlFlowGraph build() {
        Map<Integer, Integer> blockIdsByLabel = new HashMap<>();
        List<BasicBlock> blocks = splitBlocks(blockIdsByLabel);

        Map<Integer, Set<Integer>> successors = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            BasicBlock block = blocks.get(i);
            Set<Integer> targets = switch (block.instructions().getLast()) {
                case Branch branch -> {
                    int trueBlock = resolveLabel(blockIdsByLabel, branch.id_true());
                    int falseBlock = resolveLabel(blockIdsByLabel, branch.id_false());
                    yield trueBlock == falseBlock ? Set.of(trueBlock) : Set.of(trueBlock, falseBlock);
                }
                case Jump jump -> Set.of(resolveLabel(blockIdsByLabel, jump.id()));
                case Return result -> Set.of();
                default -> i + 1 < blocks.size() ? Set.of(blocks.get(i + 1).id()) : Set.of();
            };
            successors.put(block.id(), targets);
        }

        return new ControlFlowGraph(blocks, successors);
    }

    private List<BasicBlock> splitBlocks(Map<Integer, Integer> blockIdsByLabel) {
        List<BasicBlock> blocks = new ArrayList<>();
        List<Instruction> current = new ArrayList<>();
        for (Instruction instruction : instructions) {
            if (instruction instanceof Label label) {
                if (!current.isEmpty()) {
                    blocks.add(new BasicBlock(blocks.size(), current));
                    current.clear();
                }
                int blockId = blocks.size();
                if (blockIdsByLabel.putIfAbsent(label.id(), blockId) != null) {
                    throw new IllegalArgumentException("Duplicate label L" + label.id());
                }
            }
            current.add(instruction);
            if (instruction instanceof Branch || instruction instanceof Jump || instruction instanceof Return) {
                blocks.add(new BasicBlock(blocks.size(), current));
                current.clear();
            }
        }
        if (!current.isEmpty()) {
            blocks.add(new BasicBlock(blocks.size(), current));
        }
        return blocks;
    }

    private int resolveLabel(Map<Integer, Integer> blockIdsByLabel, int labelId) {
        Integer blockId = blockIdsByLabel.get(labelId);
        if (blockId == null) {
            throw new IllegalArgumentException("Unknown label L" + labelId);
        }
        return blockId;
    }
}
