package org.bau.parser.expr;

import java.util.ArrayList;

import org.bau.parser.BasicBlock;
import org.bau.parser.DataType;
import org.bau.parser.FunctionContext;
import org.bau.parser.Parser;
import org.bau.parser.Program;
import org.bau.parser.Solver;
import org.bau.parser.stmt.Statement;
import org.bau.runtime.Memory;
import org.bau.runtime.Value;
import org.bau.runtime.Value.ValueInt;

public class NumberValue implements Expression {

    public static final NumberValue ZERO = new NumberValue("0", ValueInt.ZERO, DataType.INT_TYPE, false);

    public boolean hex;
    private final String text;
    Value value;
    private DataType type;

    public NumberValue(String text, Value value, DataType type, boolean hex) {
        this.text = text;
        this.value = value;
        this.type = type;
        this.hex = hex;
    }

    public static NumberValue valueOf(long value) {
        return new NumberValue("" + value, new Value.ValueInt(value), DataType.INT_TYPE, false);
    }

    public static Expression valueOf(String token, long value) {
        return new NumberValue(token, new Value.ValueInt(value), DataType.INT_TYPE, false);
    }

    @Override
    public Value eval(Memory memory) {
        return value;
    }

    public DataType canThrowException() {
        return null;
    }

    public Expression replace(Variable old, Expression with) {
        return this;
    }

    @Override
    public DataType type() {
        return type;
    }

    public String toC() {
        if (type.isFloatingPoint()) {
            toC(value.doubleValue());
        } else {
            if (hex) {
                return "0x" + Long.toHexString(value.longValue());
            }
            return toC(value.longValue());
        }
        return format(0);
    }

    public static String toC(double x) {
        if (x == Double.POSITIVE_INFINITY) {
            return "(1.0 / 0.0)";
        } else if (x == Double.NEGATIVE_INFINITY) {
            return "(-1.0 / 0.0)";
        } else if (Double.isNaN(x)) {
            return "(0.0 / 0.0)";
        } else if (Double.compare(x, -0.0) == 0) {
            return "-0.0";
        }
        return Double.toString(x);
    }

    public static String toC(long x) {
        if (x == Long.MIN_VALUE) {
            return "(-9223372036854775807LL-1LL)";
        }
        return Long.toString(x);
    }

    public String format(int indent) {
        return text;
    }

    public String format() {
        return text;
    }

    @Override
    public boolean isEasyToRead() {
        return true;
    }

    @Override
    public Expression simplify() {
        return this;
    }

    @Override
    public boolean isSimple() {
        return true;
    }

    @Override
    public void setOwnedBoundsToNull(Solver solver, int level, boolean loop) {
    }

    @Override
    public Expression writeStatements(Parser parser, boolean assignment, ArrayList<Statement> target) {
        return this;
    }

    public static long parseUnsignedHexLong(String hex) {
        if (hex.length() < 16) {
            return Long.parseLong(hex, 16);
        } else if (hex.length() > 16) {
            throw new IllegalArgumentException(hex);
        }
        return Long.parseLong(hex.substring(0, 8), 16) << 32 |
                Long.parseLong(hex.substring(8), 16);
    }

    @Override
    public void used(Program program) {
        type.used(program);
    }

    @Override
    public boolean containsModifiableVariables() {
        return false;
    }

    @Override
    public void setVariableVersions(FunctionContext functionContext, BasicBlock basicBlock) {
    }

    @Override
    public void setVariableVersions(String name, int oldVersion, int newVersion) {
    }

    @Override
    public String toAST() {
        return "\"num\",\"" + value.toString() + "\"";
    }

    @Override
    public Expression resolveTypes(FunctionContext context) {
        type = type.resolve(context.getProgram());
        return this;
    }

    public String toString() {
        return format(0);
    }

}
