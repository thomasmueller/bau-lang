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
import org.bau.runtime.Value.ValueArray;

public class ArrayConstant implements Expression {

    private ValueArray data;
    private DataType type;
    private long reference;

    public ArrayConstant(ValueArray data, DataType type, long reference) {
        this.data = data;
        this.type = type;
        this.reference = reference;
    }

    @Override
    public Value eval(Memory memory) {
        return data;
    }

    @Override
    public DataType type() {
        return type;
    }

    public DataType canThrowException() {
        return null;
    }

    public Value len() {
        return data.len();
    }

    public String toC() {
        return "array_" + reference;
    }

    @Override
    public void setOwnedBoundsToNull(Solver solver, int depth, boolean loop) {
    }

    public Expression replace(Variable old, Expression with) {
        return this;
    }

    public String format(int indent) {
        StringBuilder buff = new StringBuilder();
        buff.append("arrayOf(");
        buff.append(type.toString());
        for (int i = 0; i < data.len().intValue(); i++) {
            buff.append(", ");
            Value v = data.get(i);
            NumberValue nv = new NumberValue(v.toString(), v, type, false);
            buff.append(nv.format(indent));
        }
        buff.append(")");
        return buff.toString();
    }

    public String format() {
        StringBuilder buff = new StringBuilder();
        buff.append("arrayOf(");
        buff.append(type.toString());
        for (int i = 0; i < data.len().intValue(); i++) {
            buff.append(", ");
            Value v = data.get(i);
            NumberValue nv = new NumberValue(v.toString(), v, type, false);
            buff.append(nv.format());
        }
        buff.append(")");
        return buff.toString();
    }

    @Override
    public boolean isEasyToRead() {
        return false;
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
    public Expression writeStatements(Parser parser, boolean assignment, ArrayList<Statement> target) {
        return this;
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
        throw new IllegalStateException();
    }

    @Override
    public Expression resolveTypes(FunctionContext context) {
        type = type.resolve(context.getProgram());
        return this;
    }

    public String toString() {
        return format();
    }

}