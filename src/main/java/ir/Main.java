package ir;

import ir.cfg.CfgBuilder;
import ir.cfg.ControlFlowGraph;
import ir.instruction.Instruction;
import ir.operand.Temp;
import ir.optimization.GraphColoring;
import ir.optimization.GraphOfConflicts;
import ir.optimization.IrOptimizer;
import lexer.DFALoader;
import lexer.Lexer;
import lexer.Token;
import parser.AST.AST;
import parser.AST.Function;
import parser.AST.Program;
import parser.Parser;
import semantic.SemanticAnalyzer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Main {
    private static final String EXAMPLE = """
            optExample(x: int) returns r: int {
                r = 2;
                r = (r + 3) * x;
            }
            conflictExample(x: int, y: int) returns r: int, m: int, c: int {
                r = (x + 1) * (y + 2);
                m = x * y + 2;
                c = r * m;
            }
            example(x: int) returns r: int uses a: int, b: int, c: int {
                r = - 1;
                while (r>0) {
                    r = r + 1;
                    if (r > 10) {
                        r = r * 2;
                    }
                }
                b = r;
                a, b, c = conflictExample(x, r);
            }
            """;

    public static void main(String[] args) throws IOException {
        String sourcePath = null;
        boolean optimizationEnabled = true;
        boolean printCfg = false;
        for (String arg : args) {
            if (arg.equals("--no-opt") && optimizationEnabled) {
                optimizationEnabled = false;
            } else if (arg.equals("--cfg") && !printCfg) {
                printCfg = true;
            } else if (sourcePath == null && !arg.startsWith("--")) {
                sourcePath = arg;
            } else {
                System.err.println("Usage: java -cp target/classes ir.Main [source.funny] [--no-opt] [--cfg]");
                return;
            }
        }

        String source = EXAMPLE;
        if (sourcePath == null) {
            System.out.println("Funny source");
            System.out.println(source);
        } else {
            try {
                source = Files.readString(Path.of(sourcePath));
            } catch (IOException | InvalidPathException e) {
                System.err.println("Cannot read source file: " + e.getMessage());
                return;
            }
        }

        Program program = analyzeSource(source);
        if (program != null) {
            printFunctions(program, optimizationEnabled, printCfg);
        }
    }

    private static Program analyzeSource(String source) throws IOException {
        List<Token> tokens = new Lexer(DFALoader.load("export/"), source).tokenize();
        for (Token token : tokens) {
            if (token.name.equals("ERROR")) {
                return null;
            }
        }

        Parser parser = new Parser(tokens);
        Program program = (Program) parser.parseProgram();
        if (!parser.getErrors().isEmpty()) {
            return null;
        }

        SemanticAnalyzer analyzer = new SemanticAnalyzer();
        analyzer.analyze(program);
        if (!analyzer.getErrors().isEmpty()) {
            for (String error : analyzer.getErrors()) {
                System.err.println(error);
            }
            return null;
        }
        return program;
    }

    private static void printFunctions(Program program, boolean optimizationEnabled, boolean printCfg) {
        IrGenerator generator = new IrGenerator();
        IrOptimizer optimizer = new IrOptimizer();
        GraphOfConflicts conflictBuilder = new GraphOfConflicts();
        GraphColoring coloring = new GraphColoring();
        for (AST item : program.items) {
            if (!(item instanceof Function function)) {
                continue;
            }
            List<Instruction> instructions = generator.generate(function);
            IrPrinter.printIr("IR for " + function.name, instructions);

            List<Instruction> finalInstructions = instructions;
            if (optimizationEnabled) {
                finalInstructions = optimizer.optimize(instructions);
                IrPrinter.printIr("Optimized IR for " + function.name, finalInstructions);
            }

            ControlFlowGraph cfg = new CfgBuilder(finalInstructions).build();
            if (printCfg) {
                IrPrinter.printCfg(function.name, cfg);
            }
            Map<Temp, Set<Temp>> conflicts = conflictBuilder.build(cfg);
            Map<Temp, Integer> slots = coloring.build(conflicts);
            IrPrinter.printAllocation(function.name, conflicts, slots);
            IrPrinter.printMetrics(function.name, instructions, finalInstructions);
        }
    }
}
