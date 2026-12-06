package org.bau.parser.expr;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.bau.parser.BasicBlock;
import org.bau.parser.DataType;
import org.bau.parser.FullName;
import org.bau.parser.FunctionContext;
import org.bau.parser.Parser;
import org.bau.parser.Program;
import org.bau.parser.Solver;
import org.bau.parser.Solver.Rule;
import org.bau.parser.stmt.Assignment;
import org.bau.parser.stmt.If;
import org.bau.parser.stmt.PhiBlock;
import org.bau.parser.stmt.Statement;
import org.bau.runtime.Memory;
import org.bau.runtime.Value;
import org.bau.runtime.Value.ValueFloat;
import org.bau.runtime.Value.ValueI16;
import org.bau.runtime.Value.ValueI32;
import org.bau.runtime.Value.ValueI8;
import org.bau.runtime.Value.ValueInt;
import org.bau.runtime.Value.ValueNull;
import org.bau.runtime.Value.ValuePanic;
import org.bau.runtime.Value.ValueRef;
import org.bau.runtime.Value.ValueStruct;

public class Operation implements Expression {

    public Expression left;
    public String operator;
    public Expression right;
    public boolean newlineAfterOperator;

    public static Operation buildAndOptimize(Expression left, String operator, Expression right) {
        if (left != null) {
            Value l = left.eval(null);
            if (l != null) {
                if (l == ValueNull.INSTANCE) {
                    left = new NullValue(right.type());
                } else {
                    left = new NumberValue(l.toString(), l, left.type(), false);
                }
            }
        }
        Value r = right.eval(null);
        if (r != null) {
            if (r == ValueNull.INSTANCE) {
                right = new NullValue(right.type());
            } else {
                right = new NumberValue(r.toString(), r, right.type(), false);
            }
        }
        return new Operation(left, operator, right);
    }

    public Operation(Expression left, String operator, Expression right) {
        this.left = left;
        this.operator = operator;
        this.right = right;
    }

    @Override
    public Expression simplify() {
        return this;
    }

    public DataType canThrowException() {
        DataType fails = null;
        if (left != null && left.canThrowException() != null) {
            fails = left.canThrowException();
        }
        if (right != null && right.canThrowException() != null) {
            fails = right.canThrowException();
        }
        if (fails != null) {
            throw new IllegalStateException("Method calls that can throw an exception must be in a separate line");
        }
        return null;
    }

    @Override
    public Value eval(Memory memory) {
        Value r = right.eval(memory);
        if (left == null) {
            if (r == null) {
                return null;
            }
            if ("-".equals(operator)) {
                if (right.type().isFloatingPoint()) {
                    return new Value.ValueFloat(- r.doubleValue());
                }
                return new Value.ValueInt(- r.longValue());
            } else if ("not".equals(operator)){
                return new Value.ValueInt(r.longValue() == 0 ? 1 : 0);
            } else if ("~".equals(operator)) {
                return new Value.ValueInt(~r.longValue());
            } else {
                throw new IllegalStateException("operation " + operator);
            }
        }
        Value l = left.eval(memory);
        if (l == null || r == null) {
            return null;
        }
        if (l instanceof ValuePanic) {
            return l;
        } else if (r instanceof ValuePanic) {
            return r;
        }
        switch (operator) {
        case "<<":
        case ">>":
            // need to use the type of the left, so that right shift
            // is truncated correctly
            return eval(left.type(), l, operator, r);
        }
        // need to use the wider type, so that multiplication etc
        // by float work correctly
        return eval(widerType(), l, operator, r);
    }

    private DataType widerType() {
        switch (operator) {
        case "and":
        case "or":
        case "not":
            return DataType.INT_TYPE;
        case "==":
        case "<>":
            if (left instanceof NullValue || right instanceof NullValue) {
                return DataType.INT_TYPE;
            }
        }
        if (left == null) {
            return right.type().resolveEnumType();
        }
        DataType l = left.type().resolveEnumType();
        if (!l.isNumber()) {
            throw new IllegalStateException("Not a number type: " + l.format() + " for operation " + operator);
        }
        DataType r = right.type().resolveEnumType();
        if (!r.isNumber()) {
            throw new IllegalStateException("Not a number type: " + r.format() + " for operation " + operator);
        }
        if (l.equals(r)) {
            return l;
        }
        if (l.isNumber() && r.isNumber()) {
            DataType higher = null;
            if (l.isFloatingPoint() != r.isFloatingPoint()) {
                // only on is floating point: take that
                if (l.isFloatingPoint()) {
                    higher = l;
                } else {
                    higher = r;
                }
            }
            if (higher == null) {
                // take the one with more bits
                if (l.sizeOf() > r.sizeOf()) {
                    higher = l;
                } else {
                    higher = r;
                }
            }
            if (higher != null) {
                return higher;
            }
        }
        throw new IllegalStateException("Operands needs to be of the same type: " + l.format() + " <-> " + r.format());
    }

    public static Value eval(DataType type, Value l, String operator, Value r) {
        if (type.isFloatingPoint()) {
            return evalFloat(type, l, operator, r);
        }
        long result;
        switch (operator) {
        case "+":
            result = l.longValue() + r.longValue();
            break;
        case "*":
            result = l.longValue() * r.longValue();
            break;
        case "/": {
            if (r.longValue() == 0) {
                if (l.longValue() == 0) {
                    result = 0;
                } else if (l.longValue() > 0) {
                    result = Long.MAX_VALUE;
                } else {
                    result = Long.MIN_VALUE;
                }
            } else {
                result = l.longValue() / r.longValue();
            }
            break;
        }
        case "%":
            if (r.longValue() == 0) {
                result = 0;
            } else {
                result = l.longValue() % r.longValue();
            }
            break;
        case "-":
            result = l.longValue() - r.longValue();
            break;
        case ">":
            result = l.longValue() > r.longValue() ? 1 : 0;
            break;
        case ">=":
            result = l.longValue() >= r.longValue() ? 1 : 0;
            break;
        case "<":
            result = l.longValue() < r.longValue() ? 1 : 0;
            break;
        case "<=":
            result = l.longValue() <= r.longValue() ? 1 : 0;
            break;
        case "==":
            if (l == ValueNull.INSTANCE || r == ValueNull.INSTANCE) {
                if (l instanceof Value.ValueRef && l.get().longValue() == 0) {
                    l = ValueNull.INSTANCE;
                }
                if (r instanceof Value.ValueRef && r.get().longValue() == 0) {
                    r = ValueNull.INSTANCE;
                }
                result = l == r ? 1 : 0;
            } else {
                result = l.longValue() == r.longValue() ? 1 : 0;
            }
            break;
        case "<>":
            if (l == ValueNull.INSTANCE || r == ValueNull.INSTANCE) {
                if (l instanceof Value.ValueRef && l.get().longValue() == 0) {
                    l = ValueNull.INSTANCE;
                }
                if (r instanceof Value.ValueRef && r.get().longValue() == 0) {
                    r = ValueNull.INSTANCE;
                }
                result = l != r ? 1 : 0;
            } else {
                result = l.longValue() != r.longValue() ? 1 : 0;
            }
            break;
        case "&":
            result = l.longValue() & r.longValue();
            break;
        case "|":
            result = l.longValue() | r.longValue();
            break;
        case "^":
            result = l.longValue() ^ r.longValue();
            break;
        case ">>":
            // need to truncate negative number before shifting
            if (type.name().equals(DataType.I32)) {
                result = ((int) l.longValue()) >>> r.intValue();
            } else if (type.name().equals(DataType.I16)) {
                result = ((short) l.longValue()) >>> r.intValue();
            } else if (type.name().equals(DataType.I8)) {
                result = ((byte) l.longValue()) >>> r.intValue();
            } else {
                result = l.longValue() >>> r.intValue();
            }
            break;
        case "<<":
            result = l.longValue() << r.longValue();
            break;
        case "and":
            result = (l.longValue() != 0 && r.longValue() != 0) ? 1 : 0;
            break;
        case "or":
            result = (l.longValue() != 0 || r.longValue() != 0) ? 1 : 0;
            break;
        default:
            throw new IllegalStateException("operation " + operator);
        }
        return new ValueInt(result);
    }

    public static Value evalFloat(DataType type, Value l, String operator, Value r) {
        long longResult;
        switch (operator) {
        case ">":
            longResult = l.doubleValue() > r.doubleValue() ? 1 : 0;
            break;
        case ">=":
            longResult = l.doubleValue() >= r.doubleValue() ? 1 : 0;
            break;
        case "<":
            longResult = l.doubleValue() < r.doubleValue() ? 1 : 0;
            break;
        case "<=":
            longResult = l.doubleValue() <= r.doubleValue() ? 1 : 0;
            break;
        case "==":
            if (l == ValueNull.INSTANCE || r == ValueNull.INSTANCE) {
                if (l instanceof Value.ValueRef && l.get().longValue() == 0) {
                    l = ValueNull.INSTANCE;
                }
                if (r instanceof Value.ValueRef && r.get().longValue() == 0) {
                    r = ValueNull.INSTANCE;
                }
                longResult = l == r ? 1 : 0;
            } else {
                longResult = l.doubleValue() == r.doubleValue() ? 1 : 0;
            }
            break;
        case "<>":
            if (l == ValueNull.INSTANCE || r == ValueNull.INSTANCE) {
                if (l instanceof Value.ValueRef && l.get().longValue() == 0) {
                    l = ValueNull.INSTANCE;
                }
                if (r instanceof Value.ValueRef && r.get().longValue() == 0) {
                    r = ValueNull.INSTANCE;
                }
                longResult = l != r ? 1 : 0;
            } else {
                longResult = l.doubleValue() != r.doubleValue() ? 1 : 0;
            }
            break;
        case "&":
            longResult = l.longValue() & r.longValue();
            break;
        case "|":
            longResult = l.longValue() | r.longValue();
            break;
        case "^":
            longResult = l.longValue() ^ r.longValue();
            break;
        case ">>":
            longResult = l.longValue() >>> r.longValue();
            break;
        case "<<":
            longResult = l.longValue() << r.longValue();
            break;
        case "and":
            longResult = (l.longValue() != 0 && r.longValue() != 0) ? 1 : 0;
            break;
        case "or":
            longResult = (l.longValue() != 0 || r.longValue() != 0) ? 1 : 0;
            break;
        default:
            double result;
            switch (operator) {
            case "+":
                result = l.doubleValue() + r.doubleValue();
                break;
            case "*":
                result = l.doubleValue() * r.doubleValue();
                break;
            case "/":
                result = l.doubleValue() / r.doubleValue();
                break;
            case "%":
                result = l.doubleValue() % r.doubleValue();
                break;
            case "-":
                result = l.doubleValue() - r.doubleValue();
                break;
            default:
                throw new IllegalStateException("operation " + operator);
            }
            return new ValueFloat(result);
        }
        return new ValueInt(longResult);
    }

    @Override
    public DataType type() {
        if (isComparison()) {
            return DataType.INT_TYPE;
        }
        DataType result = widerType();
        if (result.isRange()) {
            // range + range still results in int
            return DataType.INT_TYPE;
        }
        return result;
    }

    public Expression replace(Variable old, Expression with) {
        Operation c = new Operation(left == null ? null : left.replace(old, with), operator, right.replace(old, with));
        return c;
    }

    public String toC() {
        String op = operator;
        if (left == null) {
            if ("not".equals(op)) {
                return "!(" + addBracketsIfNeededToC(right) + ")";
            }
            return op + " " + addBracketsIfNeededToC(right);
        }
        if (">>".equals(op)) {
            DataType t = left.type();
            if (t.isRange()) {
                t = DataType.INT_TYPE;
            }
            return FullName.esc("shiftRight") + "_" + t.name() + "_2(" +
                    left.toC() + ", " + right.toC() + ")";
        } else if ("<<".equals(op)) {
            return FullName.esc("shiftLeft") + "_2(" +
                    left.toC() + ", " + right.toC() + ")";
        } else if ("/".equals(op)) {
            if (widerType().isFloatingPoint()) {
                return left.toC() + " / " + right.toC();
            } else {
                return FullName.esc("idiv") + "_2(" +
                        left.toC() + ", " + right.toC() + ")";
            }
        } else if ("%".equals(op)) {
            return FullName.esc("imod") + "_2(" +
                    left.toC() + ", " + right.toC() + ")";
        } else if ("and".equals(op)) {
            return "(" + left.toC() + ") && (" + right.toC() + ")";
        } else if ("or".equals(op)) {
            return "(" + left.toC() + ") || (" + right.toC() + ")";
        }
        if ("==".equals(op)) {
            op = "==";
        } else if ("<>".equals(op)) {
            op = "!=";
        }
        return addBracketsIfNeededToC(left) + " " + op + " " + addBracketsIfNeededToC(right);
    }

    public String format(int indent) {
        return format(0, false, indent);
    }

    public String format() {
        return format(0, false, 0);
    }

    public String format(int parentPrecedence, boolean isRightChild, int indent) {
        int prec = getPrecedence(operator);
        boolean needsParens = false;
        if (prec < parentPrecedence && left != null) {
            needsParens = true;
        } else if (prec == parentPrecedence  && isRightChild) {
            needsParens = true;
        }
        String result;
        if (left == null) {
            result = right.format(prec, false, indent);
            if (result.startsWith(operator)) {
                // "- -x" instead of "--x"
                result = " " + result;
            } else if ("not".equals(operator)) {
                // "not x" instead of "notx"
                result = " " + result;
            }
            result = operator + result;
        } else {
            result = left.format(prec, false, indent);
            result += " " + operator;
            if (newlineAfterOperator) {
                result += "\n";
                StringBuilder buff = new StringBuilder();
                Statement.indent(buff, indent + Statement.INDENT_CONT);
                result += buff.toString();
            } else {
                result += " ";
            }
            result += right.format(prec, true, indent);
        }
        if (needsParens) {
            result = "(" + result + ")";
        }
        return result;
    }

    private static String addBracketsIfNeededToC(Expression expr) {
        String s = expr.toC();
        // TODO this is a hack
        if (expr instanceof Operation) {
            if (!s.startsWith("(")) {
                return "( " + s + " )";
            }
        }
        return s;
    }

    @Override
    public boolean isEasyToRead() {
        return false;
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    public Expression writeStatements(Parser parser, boolean assignment, ArrayList<Statement> target) {
        if (left != null) {
            left = left.writeStatements(parser, false, target);
        }
        if ("or".equals(operator) || "and".equals(operator)) {
            Variable var = parser.assignTempVariable(target, left);
            If ifStatement = new If();
            if ("or".equals(operator)) {
                Expression not = new Operation(null, "not", var);
                ifStatement.condition = not;
            } else {
                ifStatement.condition = var;
            }
            ArrayList<Statement> list = new ArrayList<Statement>();
            ifStatement.thenList = list;
            ifStatement.thenAutoClose = Collections.emptyList();
            Variable v2 = parser.assignTempVariable(list, right);
            Assignment assign = new Assignment();
            assign.initial = false;
            assign.isConstant = false;
            assign.leftValue = var;
            assign.type = v2.type();
            assign.value = v2;
            list.add(assign);
            target.add(ifStatement);
            target.add(new PhiBlock());
            return var;
        } else {
            right = right.writeStatements(parser, false, target);
        }
        if (canThrowException() == null) {
            return this;
        }
        if (left != null) {
            Variable varLeft = parser.assignTempVariable(target, left);
            Variable varRight = parser.assignTempVariable(target, right);
            return new Operation(varLeft, operator, varRight);
        }
        Variable varRight = parser.assignTempVariable(target, right);
        return new Operation(null, operator, varRight);
    }

    @Override
    public boolean isComparison() {
        return isComparison(operator);
    }

    public static boolean isComparison(String operator) {
        switch(operator) {
        case "==":
        case "<>":
        case "<=":
        case ">=":
        case "<":
        case ">":
            return true;
        }
        return false;
    }

    public static int getPrecedence(String operator) {
        if (operator == null) {
            return 0;
        }
        switch(operator) {
        case "*":
        case "/":
        case "%":
            return 70;
        case "+":
        case "-":
            return 60;
        case "<<":
        case ">>":
            return 50;
        case "^":
        case "&":
        case "|":
            return 40;
        case "==":
        case "<>":
        case "<=":
        case ">=":
        case "<":
        case ">":
            return 30;
        case "and":
            return 20;
        case "or":
            return 10;
        }
        return 0;
    }

    @Override
    public void setOwnedBoundsToNull(Solver solver, int level, boolean loop) {
        if (left != null) {
            left.setOwnedBoundsToNull(solver, level, loop);
        }
        right.setOwnedBoundsToNull(solver, level, loop);
    }

    public static Value convertToType(Value val, DataType targetType) {
        if (targetType == null || val == null) {
            return val;
        }
        if (val instanceof ValueStruct || val instanceof ValueRef) {
            return val;
        }
        switch (targetType.name()) {
        case DataType.F32:
            return new ValueFloat((float) val.doubleValue());
        case DataType.FLOAT:
            return new ValueFloat(val.doubleValue());
        case DataType.I8:
            return new ValueI8((byte) val.intValue());
        case DataType.I16:
            return new ValueI16((short) val.intValue());
        case DataType.I32:
            return new ValueI32(val.intValue());
        case DataType.INT:
            return new ValueInt(val.longValue());
        }
        if (targetType.isRange()) {
            return new ValueInt(val.longValue());
        }
        if (targetType.isArray() || targetType.isPointer()) {
            if (val instanceof ValueNull) {
                return val;
            } else if (val.isArray()) {
                return val;
            }
        }
        if (targetType.isFunctionPointer && val instanceof Value.ValueFunctionPointer) {
            return val;
        }
        throw new IllegalStateException("Unsupported target type " + targetType.format() + " for " + val);
    }

    @Override
    public void used(Program program) {
        if (left != null) {
            left.used(program);
        }
        switch (operator) {
        case ">>":
            DataType t = left.type();
            if (t.isRange()) {
                t = DataType.INT_TYPE;
            }
            program.getFunction(null, "", "shiftRight_" + t.name(), 2).used(program);
            break;
        case "<<":
            program.getFunction(null, "", "shiftLeft", 2).used(program);
            break;
        case "/":
            if (widerType().isFloatingPoint()) {
                // floating point
            } else {
                program.getFunction(null, "", "idiv", 2).used(program);
            }
            break;
        case "%":
            program.getFunction(null, "", "imod", 2).used(program);
            break;
        }
        right.used(program);
    }

    @Override
    public List<Rule> getRules() {
        ArrayList<Rule> list = new ArrayList<>();
        switch (operator) {
        case "not":
            for (Solver.Rule r : right.getRules()) {
                list.add(r.reverse());
            }
            break;
        case "and":
            list.addAll(left.getRules());
            list.addAll(right.getRules());
            break;
        case "==":
        case "<=":
        case ">=":
        case "<":
        case ">":
        case "<>":
            Rule r = toRule(left, operator, right);
            if (r != null) {
                list.add(r);
            }
        }
        return list;
    }

    public static Rule toRule(Expression left, String operator, Expression right) {
        Rule r = new Rule();
        r.left = toSolverExpr(left);
        r.right = toSolverExpr(right);
        r.type = operator;
        if (r.isComplete()) {
            return r;
        }
        return null;
    }

    public static Solver.Expr toSolverExpr(Expression expr) {
        if (expr instanceof Variable) {
            return Solver.variable(((Variable) expr).name());
        } else if(expr instanceof FieldAccess) {
            FieldAccess f = (FieldAccess) expr;
            if (f.base.type().isArray() && f.fieldName.equals("len")) {
                if (f.base instanceof Variable) {
                    return Solver.variable(((Variable) f.base).name() + ".len");
                } else if (f.base instanceof FieldAccess) {
                    return Solver.variable(f.format(0));
                }
            } else {
                return Solver.variable(f.format(0));
            }
        } else if (expr instanceof NullValue) {
            return Solver.number(0);
        } else if (expr instanceof NumberValue) {
            NumberValue n = (NumberValue) expr;
            if (expr.type().isNumber() && !expr.type().isFloatingPoint()) {
                return Solver.number(n.value.longValue());
            }
        } else if (expr instanceof Operation) {
            Operation op = (Operation) expr;
            switch (op.operator) {
            case "+":
            case "-":
                return Solver.operation(toSolverExpr(op.left), op.operator, toSolverExpr(op.right));
            }
        }
        return null;
    }

    @Override
    public boolean containsModifiableVariables() {
        if (left != null) {
            return left.containsModifiableVariables() || right.containsModifiableVariables();
        }
        return right.containsModifiableVariables();
    }

    @Override
    public void setVariableVersions(FunctionContext functionContext, BasicBlock basicBlock) {
        if (left != null) {
            left.setVariableVersions(functionContext, basicBlock);
        }
        right.setVariableVersions(functionContext, basicBlock);
    }

    @Override
    public void setVariableVersions(String name, int oldVersion, int newVersion) {
        if (left != null) {
            left.setVariableVersions(name, oldVersion, newVersion);
        }
        right.setVariableVersions(name, oldVersion, newVersion);
    }

    @Override
    public List<Variable> getVariables() {
        ArrayList<Variable> list = new ArrayList<>();
        if (left != null) {
            list.addAll(left.getVariables());
        }
        list.addAll(right.getVariables());
        return list;
    }

    @Override
    public String toAST() {
        StringBuilder buff = new StringBuilder();
        buff.append("\"" + operator + "\",");
        if (left != null) {
            buff.append(left.toAST());
            buff.append(",");
        } else {
            buff.append("\"\",");
        }
        buff.append(right.toAST());
        return buff.toString();
    }

    @Override
    public Expression resolveTypes(FunctionContext context) {
        if (left != null) {
            left = left.resolveTypes(context);
        }
        right = right.resolveTypes(context);
        return this;
    }

    public String toString() {
        return format(0);
    }

}
