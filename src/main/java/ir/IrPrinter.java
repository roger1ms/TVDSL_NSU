package ir;

import ir.cfg.BasicBlock;
import ir.cfg.ControlFlowGraph;
import ir.instruction.Instruction;
import ir.instruction.Label;
import ir.operand.Operand;
import ir.operand.Temp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

class IrPrinter {
    static void printAllocation(String functionName, Map<Temp, Set<Temp>> conflicts,
                                Map<Temp, Integer> colors) {
        System.out.println("Interference graph and coloring for " + functionName);
        for (Map.Entry<Temp, Set<Temp>> entry : conflicts.entrySet()) {
            Temp temp = entry.getKey();
            List<Temp> neighbors = new ArrayList<>(entry.getValue());
            neighbors.sort(Comparator.comparingInt(Temp::id));
            System.out.printf("    %s -> %s, slot %d%n", temp, neighbors, colors.get(temp));
        }
        Set<Integer> usedSlots = new HashSet<>(colors.values());
        System.out.println("Slots used: " + usedSlots.size());
        System.out.println();
    }

    static void printIr(String title, List<Instruction> instructions) {
        System.out.println(title);
        for (Instruction instruction : instructions) {
            String indent = instruction instanceof Label ? "" : "    ";
            System.out.println(indent + instruction);
        }
        System.out.println();
    }

    static void printCfg(String functionName, ControlFlowGraph cfg) {
        System.out.println("CFG for " + functionName);
        for (BasicBlock block : cfg.blocks()) {
            List<Integer> successors = new ArrayList<>(cfg.successors().get(block.id()));
            successors.sort(Integer::compare);
            StringJoiner targets = new StringJoiner(", ", "[", "]");
            for (int successor : successors) {
                targets.add("B" + successor);
            }
            System.out.println("B" + block.id() + " -> " + targets);
            for (Instruction instruction : block.instructions()) {
                System.out.println("    " + instruction);
            }
        }
        System.out.println();
    }

    static void printMetrics(String functionName, List<Instruction> before, List<Instruction> after) {
        System.out.println("Metrics for " + functionName);
        System.out.printf("    Instructions: %d -> %d%n", before.size(), after.size());
        System.out.printf("    Temporaries: %d -> %d%n", countTemps(before), countTemps(after));
        System.out.println();
    }

    private static int countTemps(List<Instruction> instructions) {
        Set<Temp> temps = new HashSet<>();
        for (Instruction instruction : instructions) {
            for (Operand operand : instruction.reads()) {
                if (operand instanceof Temp temp) {
                    temps.add(temp);
                }
            }
            for (Operand operand : instruction.writes()) {
                if (operand instanceof Temp temp) {
                    temps.add(temp);
                }
            }
        }
        return temps.size();
    }
}
