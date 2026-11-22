package ir.cfg;

import ir.instruction.Instruction;

import java.util.List;

public record BasicBlock(int id, List<Instruction> instructions) {
    public BasicBlock {
        instructions = List.copyOf(instructions);
    }
}
