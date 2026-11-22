package ir;

import ir.instruction.*;
import ir.operand.*;
import parser.AST.*;
import semantic.PrimitiveType;

import java.util.ArrayList;
import java.util.List;

public class IrGenerator {
    List<Instruction> instructions = new ArrayList<>();
    int nextTemp;
    int nextLabel;

    public List<Instruction> generate(Function function) {
        instructions.clear();
        nextTemp = 0;
        nextLabel = 0;

        emitStatement(function.body);
        List<Operand> returns = new ArrayList<>();
        for (Param param : function.returns) {
            returns.add(new Variable(param.name));
        }
        instructions.add(new Return(returns));
        return List.copyOf(instructions);
    }

    private void emitStatement(AST statement) {
        if (statement instanceof Assert || statement instanceof Assume) {
            return;
        }
        if (statement instanceof Block block) {
            for (AST child : block.stmts) {
                emitStatement(child);
            }
        }
        else if (statement instanceof Assign assign) {
            if (assign.target instanceof Ident target) {
                emitCopy(target, emitExpr(assign.value));
            } else if (assign.target instanceof Index access && access.array instanceof Ident array) {
                Operand index = emitExpr(access.index);
                Operand value = emitExpr(assign.value);
                instructions.add(new ArrayUpdate(new Variable(array.name), index, value));
            } else {
                throw new UnsupportedOperationException(
                        "Unsupported assignment target: " + assign.target.getClass().getSimpleName());
            }
        }
        else if (statement instanceof TupleAssign tuple) {
            emitTupleAssignment(tuple);
        }
        else if (statement instanceof If ifStmt) {
            Operand condition = emitExpr(ifStmt.cond);
            int thenLabel = ++nextLabel;
            int falseLabel = ++nextLabel;
            int endLabel = ifStmt.else_ == null ? falseLabel : ++nextLabel;

            instructions.add(new Branch(condition, thenLabel, falseLabel));
            instructions.add(new Label(thenLabel));
            emitStatement(ifStmt.then);
            if (ifStmt.else_ != null) {
                instructions.add(new Jump(endLabel));
                instructions.add(new Label(falseLabel));
                emitStatement(ifStmt.else_);
            }
            instructions.add(new Label(endLabel));
        }
        else if (statement instanceof While whileStmt) {
            int checkLabel = ++nextLabel;
            int bodyLabel = ++nextLabel;
            int endLabel = ++nextLabel;

            instructions.add(new Label(checkLabel));
            Operand condition = emitExpr(whileStmt.cond);
            instructions.add(new Branch(condition, bodyLabel, endLabel));
            instructions.add(new Label(bodyLabel));
            emitStatement(whileStmt.body);
            instructions.add(new Jump(checkLabel));
            instructions.add(new Label(endLabel));
        }
        else {
            throw new UnsupportedOperationException(
                    "Unsupported statement: " + statement.getClass().getSimpleName());
        }
    }

    private void emitTupleAssignment(TupleAssign tuple) {
        List<Operand> arguments = emitArguments(tuple.call);
        List<Temp> results = new ArrayList<>();
        for (int i = 0; i < tuple.targets.size(); i++) {
            results.add(new Temp(++nextTemp));
        }
        instructions.add(new InvokeTuple(results, tuple.call.name, arguments));
        for (int i = 0; i < tuple.targets.size(); i++) {
            emitCopy(tuple.targets.get(i), results.get(i));
        }
    }

    private void emitCopy(Ident target, Operand value) {
        Variable variable = new Variable(target.name);
        if (target.type == PrimitiveType.INT_ARRAY) {
            instructions.add(new CopyArray(variable, value));
        } else {
            instructions.add(new Copy(variable, value));
        }
    }

    private Operand emitExpr(AST expr) {
        if (expr instanceof IntLit literal) return new Constant(literal.value);
        else if (expr instanceof BoolLit literal) return new Constant(literal.value ? 1 : 0);
        else if (expr instanceof Ident ident) return new Variable(ident.name);

        else if (expr instanceof UnOp unOp) {
            Operand operand = emitExpr(unOp.operand);
            Temp temp = new Temp(++nextTemp);
            instructions.add(new Unary(temp, unOp.op, operand));
            return temp;
        }

        else if (expr instanceof BinOp binOp) {
            return emitBinary(binOp.op, binOp.left, binOp.right);
        }
        else if (expr instanceof Compare compare) {
            return emitBinary(compare.op, compare.left, compare.right);
        }
        else if (expr instanceof Call call) {
            List<Operand> arguments = emitArguments(call);
            Temp result = new Temp(++nextTemp);
            instructions.add(new Invoke(result, call.name, arguments));
            return result;
        }
        else if (expr instanceof Index access) {
            Operand array = emitExpr(access.array);
            Operand index = emitExpr(access.index);
            Temp result = new Temp(++nextTemp);
            instructions.add(new ArrayRead(result, array, index));
            return result;
        }

        throw new UnsupportedOperationException("Unsupported expression: " + expr.getClass().getSimpleName());
    }

    private List<Operand> emitArguments(Call call) {
        List<Operand> arguments = new ArrayList<>();
        for (AST argument : call.args) {
            arguments.add(emitExpr(argument));
        }
        return arguments;
    }

    private Operand emitBinary(String op, AST leftExpr, AST rightExpr) {
        Operand left = emitExpr(leftExpr);
        Operand right = emitExpr(rightExpr);
        Temp result = new Temp(++nextTemp);
        instructions.add(new Binary(result, op, left, right));
        return result;
    }
}
