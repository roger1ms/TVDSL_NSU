package semantic;

import lexer.DFA;
import lexer.DFALoader;
import lexer.Lexer;
import lexer.Token;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import parser.Parser;
import parser.AST.Program;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SemanticAnalyzerTest {
    private static DFA dfa;

    @BeforeAll
    static void setup() throws Exception {
        dfa = DFALoader.load("export/");
    }

    private List<String> analyze(String code) {
        Lexer lexer = new Lexer(dfa, code);
        List<Token> tokens = lexer.tokenize();
        Program program = (Program) new Parser(tokens).parseProgram();

        SemanticAnalyzer analyzer = new SemanticAnalyzer();
        analyzer.analyze(program);
        return analyzer.getErrors();
    }

    private void assertErrorWithPos(List<String> errors, String expectedMsg) {
        assertFalse(errors.isEmpty(), "Ожидалась ошибка: " + expectedMsg);
        boolean found = errors.stream().anyMatch(e ->
                e.matches("^\\[\\d+:\\d+\\] .*" ) && e.contains(expectedMsg)
        );
        assertTrue(found, "Не найдена ошибка с позицией и текстом: " + expectedMsg + " в " + errors);
    }

    @Nested
    class PositiveTests {
        @Test
        void testValidFunction() {
            assertTrue(analyze("f(a: int, b: int) returns r: int { r = a + b; }").isEmpty());
        }

        @Test
        void testValidArray() {
            assertTrue(analyze("""
                    f(a: int[], n: int) returns r: int uses copy: int[] {
                        copy = a;
                        copy[0] = n;
                        r = copy[n - 1];
                    }
                    """).isEmpty());
        }

        @Test
        void testIndexedAssignmentInfersArrayType() {
            List<String> errors = analyze("f() returns r: int uses a { a[0] = 42; r = a[0]; }");
            assertTrue(errors.isEmpty(), () -> errors.toString());
        }

        @Test
        void testFunctionCall() {
            assertTrue(analyze("g(x: int) returns y: int { y = x * 2; } f() returns r: int { r = g(5); }").isEmpty());
        }

        @Test
        void testValidControlFlow() {
            String code = """
                    f(x: int) returns r: int uses i: int {
                        if (x > 0) { r = 1; } else { r = 2; }
                        i = x;
                        while (i > 0) invariant i >= 0 { i = i - 1; }
                    }
                    """;
            assertTrue(analyze(code).isEmpty());
        }

        @Test
        void testValidRequiresEnsures() {
            String code = "f(x: int) requires x > 0 returns r: int ensures r >= x { r = x; }";
            assertTrue(analyze(code).isEmpty());
        }

        @Test
        void testValidTupleAssignInfersLocalType() {
            String code = """
                    pair(buf: int[]) returns a: int[], b: int { a = buf; b = 0; }
                    f(buf: int[]) returns r: int uses x { x, r = pair(buf); r = x[0]; }
                    """;
            List<String> errors = analyze(code);
            assertTrue(errors.isEmpty(), () -> errors.toString());
        }
    }

    @Nested
    class NegativeTests {

        @Test
        void testParametersAreReadOnlyForEveryKindOfAssignment() {
            String code = """
                    pair() returns a: int, b: int { a = 1; b = 2; }
                    f(x: int, a: int[], b: int[], y: int) returns r: int uses copy {
                        x = 1;
                        a = b;
                        b[0] = 2;
                        y, r = pair();
                        copy = b;
                        copy[0] = x;
                        r = copy[0];
                    }
                    """;

            List<String> errors = analyze(code);
            assertEquals(4, errors.size());
            for (String name : List.of("x", "a", "b", "y")) {
                assertErrorWithPos(errors, "Cannot assign to read-only parameter '" + name + "'");
            }
        }

        @Test
        void testContractVisibility() {
            String code = """
                    f(x: int) requires r > 0 returns r: int ensures t > 0
                    uses t: int { t = x; r = t; }
                    """;
            List<String> errors = analyze(code);
            assertEquals(2, errors.size());
            assertErrorWithPos(errors, "Undeclared variable: r");
            assertErrorWithPos(errors, "Undeclared variable: t");
        }

        @Test
        void testWrongTupleArityDoesNotInferLocalType() {
            String code = """
                    triple() returns a: int, b: int, c: int { a = 1; b = 2; c = 3; }
                    f(buf: int[]) returns r: int uses x { x, r = triple(); x = buf; r = x[0]; }
                    """;
            List<String> errors = analyze(code);
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "Assignment expects 3 targets, got 2");
        }

        @Test
        void testIncompatibleTupleTargetDoesNotInferOtherTarget() {
            String code = """
                    pair(buf: int[]) returns a: int, b: int[] { a = 1; b = buf; }
                    f(buf: int[]) returns r: int uses x { x, r = pair(buf); x = buf; r = x[0]; }
                    """;
            List<String> errors = analyze(code);
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "cannot assign int[] to int");
        }

        @Test
        void testInvalidIndexedAssignmentDoesNotInferArrayType() {
            String code = """
                    f(buf: int[]) returns r: int uses a {
                        a[buf] = 42;
                        a[0] = buf;
                        a = 1;
                        r = a;
                    }
                    """;
            List<String> errors = analyze(code);
            assertEquals(2, errors.size());
            assertErrorWithPos(errors, "Array index must be int, got int[]");
            assertErrorWithPos(errors, "cannot assign int[] to int");
        }

        @Test
        void testPreviouslySilentErrors() {
            assertErrorWithPos(analyze("f() returns r: int { r = -missing; }"), "Undeclared variable: missing");
            assertErrorWithPos(analyze("f() returns r: int { assert not 1; }"), "Unary 'not' requires bool");
            assertErrorWithPos(analyze("f() returns r: int { assert missing(1); }"), "Undeclared formula: missing");
            assertErrorWithPos(analyze("f() returns r: int uses x { r = x; }"), "has not been inferred");
            assertErrorWithPos(analyze("f() returns r: int uses x { r = 0; }"), "Cannot infer type");
        }

        @Test
        void testFormulaAndTupleReturn() {
            String code = "positive(x: int) => x > 0 "
                    + "pair(x: int) returns a: int, b: int { a = x; b = x + 1; } "
                    + "f(x: int) requires (positive(x)) returns r: int uses y: int { r, y = pair(x); assert positive(y); }";
            assertTrue(analyze(code).isEmpty());
        }

        @Test
        void testUnknownTypeOnlyOnceWithPosition() {
            List<String> errors = analyze("f() returns r: mystery { r = 0; }");
            assertEquals(1, errors.size());
            assertTrue(errors.getFirst().startsWith("[1:13] "));
        }

        @Test
        void testInferenceAndLength() {
            assertTrue(analyze("f(a: int[]) returns r: int uses x { x = length(a); r = -x; assert not false; }").isEmpty());
            assertErrorWithPos(analyze("f() returns r: int { r = length(1); }"), "expects int[]");
            assertErrorWithPos(analyze("f() returns r: int uses x { x = 1; x = length(1); }"), "expects int[]");
        }

        @Test
        void testBoolAssignmentDoesNotInferLocalType() {
            List<String> errors = analyze("f() returns r: int uses b { b = (true); b = 1; r = b; }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "Cannot assign bool to variable 'b'");
        }

        @Test
        void testErrorsInsideInvalidCallAreNotLost() {
            List<String> errors = analyze("f() returns r: int { r = missing(unknown); }");
            assertErrorWithPos(errors, "Undeclared variable: unknown");
            assertErrorWithPos(errors, "Undeclared function: missing");
        }

        @Test
        void testFormulaAndTupleErrors() {
            assertErrorWithPos(analyze("p(x: int) => x > 0 f(a: int[]) requires p(a) returns r: int { r = 0; }"), "expects int");
            assertErrorWithPos(analyze("g() returns a: int, b: int { a = 1; b = 2; } f() returns r: int { r = g(); }"), "exactly one return");
            assertErrorWithPos(analyze("g() returns a: int { a = 1; } f() returns r: int uses x: int { r, x = g(); }"), "targets");
        }

        @Test
        void testExpressionTypesIncludeErrors() {
            Program program = (Program) new Parser(new Lexer(dfa,
                    "f() returns r: int { r = -missing; assert not true; }").tokenize()).parseProgram();
            SemanticAnalyzer analyzer = new SemanticAnalyzer();
            analyzer.analyze(program);
            var body = (parser.AST.Block) ((parser.AST.Function) program.items.getFirst()).body;
            var unary = (parser.AST.UnOp) ((parser.AST.Assign) body.stmts.getFirst()).value;
            assertEquals(PrimitiveType.ERROR, unary.type);
            assertEquals(PrimitiveType.ERROR, unary.operand.type);
            var not = (parser.AST.UnOp) ((parser.AST.Assert) body.stmts.get(1)).pred;
            assertEquals(PrimitiveType.BOOL, not.type);
            assertEquals(PrimitiveType.BOOL, not.operand.type);
        }
        @Test
        void testUndeclaredVariable() {
            List<String> errors = analyze("f() returns r: int { r = x; }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "Undeclared variable: x");
        }

        @Test
        void testTypeMismatch() {
            List<String> errors = analyze("f(a: int[]) returns r: int { r = a; }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "Type mismatch in assignment");
        }

        @Test
        void testArrayIndexNotInt() {
            List<String> errors = analyze("f(a: int[], b: int[]) returns r: int { r = a[b]; }");
            assertErrorWithPos(errors, "Array index must be int");
        }

        @Test
        void testIndexNonArray() {
            List<String> errors = analyze("f(a: int) returns r: int { r = a[0]; }");
            assertErrorWithPos(errors, "Cannot index non-array type");
        }

        @Test
        void testCallWrongArgCount() {
            List<String> errors = analyze("g(x: int) returns y: int { y = x; } f() returns r: int { r = g(1, 2); }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "expects 1 arguments, but got 2");
        }

        @Test
        void testCallWrongArgType() {
            List<String> errors = analyze("g(x: int[]) returns y: int { y = 0; } f() returns r: int { r = g(5); }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "expects int[]");
        }

        @Test
        void testUndeclaredFunction() {
            List<String> errors = analyze("f() returns r: int { r = missing_func(); }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "Undeclared function: missing_func");
        }

        @Test
        void testDuplicateParameter() {
            List<String> errors = analyze("f(x: int, x: int) returns r: int { r = x; }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "Parameter 'x' is already defined");
        }

        @Test
        void testDuplicateLocalVar() {
            List<String> errors = analyze("f() returns r: int uses x, x: int { r = 0; }");
            assertEquals(2, errors.size());
            assertErrorWithPos(errors, "Local variable 'x' is already defined");
            assertErrorWithPos(errors, "Cannot infer type of local variable 'x'");
        }

        @Test
        void testConditionMustBeBool() {
            List<String> errors = analyze("f() returns r: int { if (1) r = 0; }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "If condition must be boolean");
        }

        @Test
        void testWhileConditionMustBeBool() {
            List<String> errors = analyze("f() returns r: int { while (1) { r = 0; } }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "While condition must be boolean");
        }

        @Test
        void testRequiresMustBeBool() {
            List<String> errors = analyze("f() requires 1 returns r: int { r = 0; }");
            assertEquals(1, errors.size());
            assertErrorWithPos(errors, "Requires condition must be boolean");
        }

        @Test
        void testArithmeticOnArray() {
            List<String> errors = analyze("f(a: int[]) returns r: int { r = a + 1; }");
            assertErrorWithPos(errors, "Arithmetic operation '+' requires int");
        }
    }
}
