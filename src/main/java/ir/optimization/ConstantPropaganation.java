package ir.optimization;

import ir.cfg.BasicBlock;
import ir.instruction.Binary;
import ir.instruction.Copy;
import ir.instruction.Instruction;
import ir.instruction.Unary;
import ir.operand.Constant;
import ir.operand.Destination;
import ir.operand.Operand;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConstantPropaganation {
    public List<Instruction> optimizeBlock(BasicBlock block) {
        Map<Destination, Constant> constants = new HashMap<>();
        List<Instruction> optimized = new ArrayList<>();
        for (Instruction instruction : block.instructions()) {
            Instruction replacement = switch (instruction) {
                case Binary binary -> optimizeBinary(binary, constants);
                case Unary unary -> optimizeUnary(unary, constants);
                case Copy copy -> copyAndTrack(copy.target(), substitute(copy.value(), constants), constants);
                default -> {
                    for (Destination target : instruction.writes()) {
                        constants.remove(target);
                    }
                    yield instruction;
                }
            };
            optimized.add(replacement);
        }
        return optimized;
    }

    private Instruction optimizeBinary(Binary binary, Map<Destination, Constant> constants) {
        Operand left = substitute(binary.left(), constants);
        Operand right = substitute(binary.right(), constants);
        if (left instanceof Constant leftConstant && right instanceof Constant rightConstant) {
            Integer value = foldBinary(binary.op(), leftConstant.value(), rightConstant.value());
            if (value != null) {
                return copyAndTrack(binary.target(), new Constant(value), constants);
            }
        }
        Operand simplified = simplifyBinary(binary.op(), left, right);
        if (simplified != null) {
            return copyAndTrack(binary.target(), simplified, constants);
        }
        constants.remove(binary.target());
        if (binary.op().equals("-") && isConstant(left, 0)) {
            return new Unary(binary.target(), "-", right);
        }
        return new Binary(binary.target(), binary.op(), left, right);
    }

    private Operand simplifyBinary(String op, Operand left, Operand right) {
        return switch (op) {
            case "+" -> withoutIdentity(left, right, 0);
            case "-" -> isConstant(right, 0) ? left : null;
            case "*" -> {
                if (isConstant(left, 0) || isConstant(right, 0)) {
                    yield new Constant(0);
                }
                yield withoutIdentity(left, right, 1);
            }
            case "/" -> isConstant(right, 1) ? left : null;
            default -> null;
        };
    }

    private Operand withoutIdentity(Operand left, Operand right, int identity) {
        if (isConstant(left, identity)) {
            return right;
        }
        if (isConstant(right, identity)) {
            return left;
        }
        return null;
    }

    private boolean isConstant(Operand operand, int value) {
        return operand instanceof Constant constant && constant.value() == value;
    }

    private Instruction optimizeUnary(Unary unary, Map<Destination, Constant> constants) {
        Operand operand = substitute(unary.operand(), constants);
        if (operand instanceof Constant constant) {
            Integer value = switch (unary.op()) {
                case "-" -> -constant.value();
                case "not" -> constant.value() == 0 ? 1 : 0;
                default -> null;
            };
            if (value != null) {
                return copyAndTrack(unary.target(), new Constant(value), constants);
            }
        }
        constants.remove(unary.target());
        return new Unary(unary.target(), unary.op(), operand);
    }

    private Copy copyAndTrack(Destination target, Operand value, Map<Destination, Constant> constants) {
        if (value instanceof Constant constant) {
            constants.put(target, constant);
        } else {
            constants.remove(target);
        }
        return new Copy(target, value);
    }

    private Operand substitute(Operand operand, Map<Destination, Constant> constants) {
        Constant constant = constants.get(operand);
        return constant == null ? operand : constant;
    }

    private Integer foldBinary(String op, int left, int right) {
        return switch (op) {
            case "+" -> left + right;
            case "-" -> left - right;
            case "*" -> left * right;
            case "/" -> right == 0 ? null : left / right;
            case "%" -> right == 0 ? null : left % right;
            case "==" -> left == right ? 1 : 0;
            case "!=" -> left != right ? 1 : 0;
            case "<" -> left < right ? 1 : 0;
            case "<=" -> left <= right ? 1 : 0;
            case ">" -> left > right ? 1 : 0;
            case ">=" -> left >= right ? 1 : 0;
            case "and" -> left != 0 && right != 0 ? 1 : 0;
            case "or" -> left != 0 || right != 0 ? 1 : 0;
            case "->" -> left == 0 || right != 0 ? 1 : 0;
            default -> null;
        };
    }
}
