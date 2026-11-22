package ir;

import ir.instruction.*;
import ir.operand.Constant;
import ir.operand.Destination;
import ir.operand.Operand;
import ir.operand.Variable;
import ir.optimization.IrOptimizer;
import lexer.DFALoader;
import lexer.Lexer;
import org.junit.jupiter.api.Test;
import parser.AST.AST;
import parser.AST.Function;
import parser.AST.Param;
import parser.AST.Program;
import parser.Parser;
import semantic.SemanticAnalyzer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class IrExecutionTest {
    @Test
    void executesArithmeticBranchesLoopsAndCallsBeforeAndAfterOptimization() throws IOException {
        Versions versions = compile("""
                bump(x: int) returns r: int { r = (2 + 3) + x; }
                walk(n: int) returns r: int uses i: int {
                    r = 0;
                    i = 0;
                    while (i < n) {
                        if (i < 2) r = r + bump(i);
                        else r = r + (i + 0);
                        i = i + 1;
                    }
                }
                """);

        assertResult(versions, "walk", List.of(0), 0);
        assertResult(versions, "walk", List.of(1), 5);
        assertResult(versions, "walk", List.of(2), 11);
        assertResult(versions, "walk", List.of(5), 20);
        assertResult(versions, "bump", List.of(Integer.MAX_VALUE), Integer.MIN_VALUE + 4);
    }

    @Test
    void returnsTupleResultsAndUpdatesACopyOfTheArray() throws IOException {
        Versions versions = compile("""
                edited(a: int[], i: int) returns b: int[], old: int {
                    b = a;
                    old = b[i];
                    b[i] = old + (2 + 3);
                }
                useEdited(a: int[], i: int) returns r: int uses b, old {
                    b, old = edited(a, i);
                    r = length(b) * 100 + old * 10 + b[i];
                }
                copy(a: int[]) returns b: int[] { b = a; }
                """);

        int[] input = {7, 4, 9};
        assertResult(versions, "useEdited", List.of(input, 1), 349);
        assertResult(versions, "useEdited", List.of(input, 0), 382);
        for (Executor executor : List.of(versions.original(), versions.optimized())) {
            List<Object> result = executor.execute("edited", List.of(input, 1));
            assertArrayEquals(new int[]{7, 9, 9}, (int[]) result.getFirst());
            assertEquals(4, result.get(1));
            int[] copy = (int[]) executor.execute("copy", List.of(input)).getFirst();
            assertArrayEquals(input, copy);
            assertNotSame(input, copy);
            assertArrayEquals(new int[]{7, 4, 9}, input);
        }
    }

    @Test
    void preservesDivisionAndIndexErrorsWhenTheResultIsUnused() throws IOException {
        Versions versions = compile("""
                divide(x: int) returns r: int uses unused { unused = 4 / x; r = 7; }
                read(a: int[], i: int) returns r: int uses unused { unused = a[i]; r = 7; }
                update(a: int[], i: int) returns r: int uses unused {
                    unused = a;
                    unused[i] = 1;
                    r = 7;
                }
                """);

        assertResult(versions, "divide", List.of(1), 7);
        assertResult(versions, "read", List.of(new int[]{1}, 0), 7);
        assertResult(versions, "update", List.of(new int[]{1}, 0), 7);
        for (Executor executor : List.of(versions.original(), versions.optimized())) {
            assertThrows(ArithmeticException.class, () -> executor.execute("divide", List.of(0)));
            assertThrows(IndexOutOfBoundsException.class, () -> executor.execute("read", List.of(new int[]{1}, 1)));
            assertThrows(IndexOutOfBoundsException.class, () -> executor.execute("update", List.of(new int[]{1}, -1)));
        }
    }

    @Test
    void generatesExecutableIrForVerificationStatements() throws IOException {
        Versions versions = compile("""
                checked(x: int) returns r: int {
                    assume x >= 0;
                    assert x + 1 > x;
                    r = x + 1;
                }
                """);

        assertResult(versions, "checked", List.of(2), 3);
    }

    private static void assertResult(Versions versions, String name, List<Object> arguments, int expected) {
        List<Object> original = versions.original().execute(name, arguments);
        assertEquals(List.of(expected), original);
        assertEquals(original, versions.optimized().execute(name, arguments));
    }

    private static Versions compile(String source) throws IOException {
        Parser parser = new Parser(new Lexer(DFALoader.load("export/"), source).tokenize());
        Program program = (Program) parser.parseProgram();
        assertTrue(parser.getErrors().isEmpty(), parser.getErrors().toString());

        SemanticAnalyzer analyzer = new SemanticAnalyzer();
        analyzer.analyze(program);
        assertTrue(analyzer.getErrors().isEmpty(), analyzer.getErrors().toString());

        IrGenerator generator = new IrGenerator();
        IrOptimizer optimizer = new IrOptimizer();
        Map<String, FunctionIr> original = new HashMap<>();
        Map<String, FunctionIr> optimized = new HashMap<>();
        for (AST item : program.items) {
            if (item instanceof Function function) {
                List<Instruction> instructions = generator.generate(function);
                original.put(function.name, new FunctionIr(function.params, instructions));
                optimized.put(function.name, new FunctionIr(function.params, optimizer.optimize(instructions)));
            }
        }
        return new Versions(new Executor(original), new Executor(optimized));
    }

    private record Versions(Executor original, Executor optimized) {}

    private record FunctionIr(List<Param> params, List<Instruction> instructions) {}

    private record Executor(Map<String, FunctionIr> functions) {
        List<Object> execute(String name, List<Object> arguments) {
            if (name.equals("length")) {
                return List.of(((int[]) arguments.getFirst()).length);
            }

            FunctionIr function = Objects.requireNonNull(functions.get(name), name);
            Map<Destination, Object> values = new HashMap<>();
            for (int i = 0; i < function.params().size(); i++) {
                values.put(new Variable(function.params().get(i).name), arguments.get(i));
            }

            List<Instruction> instructions = function.instructions();
            Map<Integer, Integer> labels = new HashMap<>();
            for (int i = 0; i < instructions.size(); i++) {
                if (instructions.get(i) instanceof Label label) {
                    labels.put(label.id(), i);
                }
            }

            int pc = 0;
            for (int step = 0; step < 10_000; step++) {
                Instruction instruction = instructions.get(pc++);
                switch (instruction) {
                    case Label label -> {}
                    case Jump jump -> pc = labels.get(jump.id());
                    case Branch branch -> {
                        int target = readInt(values, branch.cond()) != 0 ? branch.id_true() : branch.id_false();
                        pc = labels.get(target);
                    }
                    case Return ret -> {
                        return readAll(values, ret.values());
                    }
                    case Copy copy -> values.put(copy.target(), read(values, copy.value()));
                    case CopyArray copy -> {
                        int[] array = (int[]) read(values, copy.value());
                        values.put(copy.target(), array.clone());
                    }
                    case ArrayRead access -> {
                        int[] array = (int[]) read(values, access.array());
                        values.put(access.target(), array[readInt(values, access.index())]);
                    }
                    case ArrayUpdate update -> {
                        int[] array = ((int[]) read(values, update.target())).clone();
                        array[readInt(values, update.index())] = readInt(values, update.value());
                        values.put(update.target(), array);
                    }
                    case Unary unary -> {
                        int operand = readInt(values, unary.operand());
                        int value = switch (unary.op()) {
                            case "-" -> -operand;
                            case "not" -> truth(operand == 0);
                            default -> throw new AssertionError(unary);
                        };
                        values.put(unary.target(), value);
                    }
                    case Binary binary -> {
                        int left = readInt(values, binary.left());
                        int right = readInt(values, binary.right());
                        values.put(binary.target(), evaluateBinary(binary.op(), left, right));
                    }
                    case Invoke invoke -> {
                        List<Object> result = execute(invoke.function(), readAll(values, invoke.arguments()));
                        values.put(invoke.target(), result.getFirst());
                    }
                    case InvokeTuple invoke -> {
                        List<Object> result = execute(invoke.function(), readAll(values, invoke.arguments()));
                        assertEquals(invoke.targets().size(), result.size());
                        for (int i = 0; i < result.size(); i++) {
                            values.put(invoke.targets().get(i), result.get(i));
                        }
                    }
                    default -> throw new AssertionError(instruction);
                }
            }
            throw new AssertionError("Too many steps in " + name);
        }

        private static int evaluateBinary(String op, int left, int right) {
            return switch (op) {
                case "+" -> left + right;
                case "-" -> left - right;
                case "*" -> left * right;
                case "/" -> left / right;
                case "%" -> left % right;
                case "==" -> truth(left == right);
                case "!=" -> truth(left != right);
                case "<" -> truth(left < right);
                case "<=" -> truth(left <= right);
                case ">" -> truth(left > right);
                case ">=" -> truth(left >= right);
                case "and" -> truth(left != 0 && right != 0);
                case "or" -> truth(left != 0 || right != 0);
                case "->" -> truth(left == 0 || right != 0);
                default -> throw new AssertionError(op);
            };
        }

        private static int truth(boolean value) {
            return value ? 1 : 0;
        }

        private static List<Object> readAll(Map<Destination, Object> values, List<Operand> operands) {
            List<Object> result = new ArrayList<>();
            for (Operand operand : operands) {
                result.add(read(values, operand));
            }
            return result;
        }

        private static int readInt(Map<Destination, Object> values, Operand operand) {
            return (Integer) read(values, operand);
        }

        private static Object read(Map<Destination, Object> values, Operand operand) {
            if (operand instanceof Constant constant) {
                return constant.value();
            }
            return Objects.requireNonNull(values.get(operand), operand.toString());
        }
    }
}
