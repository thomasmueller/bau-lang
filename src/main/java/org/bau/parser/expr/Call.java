package org.bau.parser.expr;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map.Entry;

import org.bau.parser.BasicBlock;
import org.bau.parser.DataType;
import org.bau.parser.FullName;
import org.bau.parser.FunctionContext;
import org.bau.parser.FunctionDefinition;
import org.bau.parser.MemoryType;
import org.bau.parser.Parser;
import org.bau.parser.Program;
import org.bau.parser.ProgramContext;
import org.bau.parser.Solver;
import org.bau.parser.stmt.Statement;
import org.bau.runtime.Memory;
import org.bau.runtime.Value;
import org.bau.runtime.Value.ValueException;
import org.bau.runtime.Value.ValueFunctionPointer;
import org.bau.runtime.Value.ValuePanic;
import org.bau.std.Std;

public class Call implements Statement, Expression, LeftValue {

    private String exceptionVar;
    private String catchLabel;

    public boolean statement;

    // the object on which the method is called, eg. "16" in case of "16.sqrt()"
    public Expression on;

    public ArrayList<Expression> args = new ArrayList<>();
    public ArrayList<Boolean> commas = new ArrayList<>();
    public ArrayList<Boolean> newlines = new ArrayList<>();

    public FunctionDefinition def;
    public String module;
    public String name;
    public int location;

    public boolean newlineAfterDot;

    @Override
    public void setLocation(String module, int location) {
        this.module = module;
        this.location = location;
    }

    @Override
    public Value eval(Memory m) {
        if (def.isFunctionPointer) {
            String name = def.getFullName().name;
            if (m == null) {
                return null;
            }
            Value val = m.getLocal(name);
            if (val == null || !(val instanceof ValueFunctionPointer)) {
                return null;
            }
            ValueFunctionPointer fp = (ValueFunctionPointer) val;
            FunctionDefinition def = m.getFunction(fp.getId());
            Call c = new Call();
            c.args.addAll(args);
            c.def = def;
            return c.eval(m);
        }
        if (def.list == null) {
            // it was replaced, for example declared with just a name,
            // and then later a concrete implementation was set
            FunctionDefinition newDef = m.getFunction(def.getFunctionId());
            if (newDef == null) {
                m.addUncompiledFunction(def.getFunctionId(), def);
                return null;
            }
            def = newDef;
        }
        if (m == null || m.evaluateOnlyConstExpr() && (def == null || !def.constExpr)) {
            return null;
        }
        if (def.list.isEmpty() && def.code != null) {
            // const function that is not yet compiled
            m.addUncompiledFunction(def.getFunctionId(), def);
        }
        if (m.tick()) {
            return null;
        }
        HashMap<Variable, Value> params = new HashMap<>();
        ArrayList<Value> list = new ArrayList<>(args.size());
        Value varArgsValue = null;
        for (int i = 0; i < args.size(); i++) {
            Expression a = args.get(i);
            Value v = a.eval(m);
            if (v == null) {
                return null;
            }
            if (def.varArgs && i >= def.parameters.size() - 1) {
                if (i == def.parameters.size() - 1) {
                    int len = args.size() - i;
                    Variable var = def.parameters.get(i);
                    varArgsValue = new Value.ValueArray(len, new Value.ValueInt(0));
                    Value varArgsRef = new Value.ValueRef(m.putHeap(varArgsValue));
                    params.put(var, varArgsRef);
                    v = Operation.convertToType(v, var.type().baseType());
                    list.add(v);
                }
                varArgsValue.set(i - def.parameters.size() + 1, v);
            } else {
                Variable var = def.parameters.get(i);
                v = Operation.convertToType(v, var.type());
                params.put(var, v);
                list.add(v);
            }
        }
        m.saveLocal();
        for (Entry<Variable, Value> e : params.entrySet()) {
            if (!def.isConstructor) {
                e.getKey().setValue(m, e.getValue(), true, true);
            } else {
                m.setLocal(e.getKey().name(), e.getValue());
            }
        }
        StatementResult r;
        if (def.isFunctionPointer) {
            r = null;
        } else {
            r = Program.runSequence(m, def.list);
        }
        if (def.cCode != null) {
            Value result = Std.eval(def.getFullName().name, m);
            m.setGlobal(Memory.RESULT, result);
        }
        m.restoreLocal();
        if (r == StatementResult.THROW) {
            return new ValueException(m.getGlobal(Memory.EXCEPTION).toString());
        } else if (r == StatementResult.PANIC) {
            return new ValuePanic(m.getGlobal(Memory.PANIC).toString());
        } else if (r == StatementResult.TIMEOUT) {
            return new ValuePanic("Timeout");
        }
        Value val = m.getGlobal(Memory.RESULT);
        val = Operation.convertToType(val, def.returnType);
        m.setGlobal(Memory.RESULT, val);
        return val;
    }

    @Override
    public StatementResult run(Memory m) {
        if ("println".equals(def.getFullName().name)) {
            if (!m.evaluateOnlyConstExpr()) {
                for (Expression e : args) {
                    Value v = e.eval(m);
                    if (v instanceof Value.ValueRef) {
                        v = m.getHeap(v.longValue());
                    }
                    m.print(v);
                }
                m.println();
            }
        } else {
            try {
                Value v = eval(m);
                if (v instanceof ValueException) {
                    return StatementResult.THROW;
                }
                if (v instanceof ValuePanic) {
                    return StatementResult.PANIC;
                }
            } catch (StackOverflowError e) {
                String message = "Stack overflow";
                ValuePanic v = new ValuePanic(message);
                m.print(v);
                m.println();
                m.setGlobal(Memory.PANIC, v);
                return StatementResult.PANIC;
            }
        }
        return StatementResult.OK;
    }

    @Override
    public void collectTypes(HashSet<DataType> set, MemoryType memoryType) {
        def.collectTypes(set, memoryType);
    }

    public Call replace(Variable old, Expression with) {
        Call c = new Call();
        c.statement = statement;
        c.args = new ArrayList<Expression>();
        c.def = def;
        for (int i = 0; i < args.size(); i++) {
            c.args.add(args.get(i).replace(old, with));
        }
        return c;
    }

    @Override
    public DataType type() {
        return def.returnType;
    }

    public DataType exceptionType() {
        return def.exceptionType;
    }

    public DataType canThrowException() {
        return def.exceptionType;
    }

    public void optimize(ProgramContext context) {
        if (statement && def.exceptionType != null) {
            String s = def.getExceptionStruct();
            exceptionVar = "_x" + context.nextExceptionVariableId++;
            context.delareList.add(def.exceptionType.nameC() + " _lastException;");
            context.delareList.add(s + " " + exceptionVar + ";");
            catchLabel = "catch" + context.nextCatchLabel;
            context.needToCatch = def.exceptionType;
        }
    }

    @Override
    public String toC() {
        if (def.callType == null && "println".equals(def.getFullName().name)) {
            return printlnToC();
        }
        if (statement) {
            if (def.exceptionType != null && exceptionVar != null) {
                StringBuilder buff = new StringBuilder();
                buff.append(exceptionVar + " = ");
                buff.append(callToC());
                buff.append("if (" + exceptionVar + ".exception.exceptionType != -1) { _lastException = " + exceptionVar + ".exception; goto " + catchLabel + "; }\n");
                return buff.toString();
            } else {
                return callToC();
            }
        } else {
            return callToC();
        }
    }

    public String callToC() {
        StringBuilder buff = new StringBuilder();
        if (!def.getFullName().module.isEmpty()) {
            buff.append(FullName.esc(def.getFullName().module).replace('.', '_') + "_");
        }
        if (def.callType != null) {
            buff.append(def.callType.idC()).append('_');
        }
        buff.append(def.nameC() + "_");
        if (def.varArgs) {
            buff.append("var");
        } else {
            buff.append(args.size());
        }
        buff.append('(');
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) {
                buff.append(", ");
            }
            if (def.varArgs && i == def.parameters.size() - 1) {
                buff.append("/* argCount */ ");
                buff.append(args.size() - i);
                buff.append(", ");
            }
            Expression e = args.get(i);
            buff.append(e.toC());
        }
        buff.append(")");
        if (statement) {
            buff.append(";\n");
            buff.append(Borrow.resetUsedOwned(getUsedOwned()));
        }
        return buff.toString();
    }

    @Override
    public List<Expression> getUsedOwned() {
        ArrayList<Expression> usedOwned = new ArrayList<Expression>();
        for (int i = 0; i < args.size(); i++) {
            if (i == 0 && def.callType != null) {
                // the "this" pointer is not used up
                continue;
            }
            Expression e = args.get(i);
            DataType type = e.type();
            if (type != null && type.memoryType() == MemoryType.OWNER) {
                usedOwned.add(e);
            }
        }
        return usedOwned;
    }

    public String printlnToC() {
        StringBuilder buff = new StringBuilder();
        buff.append("printf(");
        StringBuilder b2 = new StringBuilder();
        b2.append("\"");
        boolean[] isLong = new boolean[args.size()];
        for (int i = 0; i < args.size(); i++) {
            Expression a = args.get(i);
            if (a instanceof StringLiteral) {
                String s = ((StringLiteral) a).value;
                s = s.replace("%", "%%");
                b2.append(StringLiteral.escape(s));
            } else {
                switch (a.type().name()) {
                case "i8":
                case "i16":
                case "i32":
                    b2.append("%d");
                    break;
                case "int":
                    isLong[i] = true;
                    b2.append("%lld");
                    break;
                case "f32":
                    b2.append("%f");
                    break;
                case "float":
                    b2.append("%.9f");
                    break;
                case "i8[]":
                    b2.append("%.*s");
                    break;
                default:
                    if (a.type().enumValues != null) {
                        isLong[i] = true;
                        b2.append("%lld");
                        break;
                    } else if (a.type().name().startsWith("0..")) {
                        isLong[i] = true;
                        b2.append("%lld");
                        break;
                    } else {
                        throw new IllegalArgumentException(a.type().name());
                    }
                }

            }
        }
        b2.append("\\n\"");
        buff.append(b2.toString());
        for (int i = 0; i < args.size(); i++) {
            Expression a = args.get(i);
            if (a instanceof StringLiteral) {
                continue;
            }
            if (a.type().isArray()) {
                buff.append(", ");
                buff.append("_arrayLen(" + a.toC() + ")");
                buff.append(", ");
                buff.append(a.toC()).append("->data");
            } else  {
                buff.append(", ");
                if (isLong[i]) {
                    buff.append("(long long)");
                }
                buff.append(a.toC());
            }
        }
        buff.append(")");
        if (statement) {
            buff.append(";\n");
        }
        return buff.toString();
    }

    public String format(int indent) {
        StringBuilder buff = new StringBuilder();
        if (statement) {
            Statement.indent(buff, indent);
        }
        if (on != null) {
            buff.append(on.format(indent)).append(".");
        }
        if (newlineAfterDot) {
            buff.append("\n");
            Statement.indent(buff, indent + 4);
        }
        if (def != null) {
            buff.append(def.getFullName().name);
        } else {
            buff.append(name);
        }
        buff.append('(');
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) {
                if (commas.isEmpty()) {
                    buff.append(", ");
                } else {
                    if (commas.get(i)) {
                        buff.append(",");
                    }
                    if (newlines.get(i)) {
                        buff.append("\n");
                        Statement.indent(buff, indent + 4);
                    } else {
                        buff.append(" ");
                    }
                }
            }
            buff.append(args.get(i).format(indent));
        }
        buff.append(")");
        if (statement) {
            buff.append('\n');
        }
        return buff.toString();
    }

    public String format() {
        StringBuilder buff = new StringBuilder();
        if (on != null) {
            buff.append(on.format()).append(".");
        }
        if (newlineAfterDot) {
            buff.append("\n    ");
        }
        if (def != null) {
            buff.append(def.getFullName().name);
        } else {
            buff.append(name);
        }
        buff.append('(');
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) {
                if (commas.isEmpty()) {
                    buff.append(", ");
                } else {
                    if (commas.get(i)) {
                        buff.append(",");
                    }
                    if (newlines.get(i)) {
                        buff.append("\n    ");
                    } else {
                        buff.append(" ");
                    }
                }
            }
            buff.append(args.get(i).format());
        }
        buff.append(")");
        if (statement) {
            buff.append('\n');
        }
        return buff.toString();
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
        return false;
    }

    @Override
    public void setBounds(Solver solver, int depth, boolean loop) {
        List<Expression> list = getUsedOwned();
        for (Expression e : list) {
            e.setOwnedBoundsToNull(solver, depth, loop);

        }
    }

    @Override
    public void setOwnedBoundsToNull(Solver solver, int depth, boolean loop) {
        for (Expression a : args) {
            a.setOwnedBoundsToNull(solver, depth, loop);
        }
    }

    @Override
    public Expression writeStatements(Parser parser, boolean assignment, ArrayList<Statement> target) {
        for (int i = 0; i < args.size(); i++) {
            Expression a = args.get(i);
            a = a.writeStatements(parser, false, target);
            args.set(i, a);
        }
        if (def.returnType == null) {
            return this;
        }
        if (assignment) {
            return this;
        }
        Variable var = parser.assignTempVariable(target, this);
        return var;
    }

    @Override
    public void used(Program program) {
        if (def.isFunctionPointer) {
            // ignore
        } else {
            program.getFunctionById(def.getFunctionId()).used(program);
        }
        for (Expression e : args) {
            e.used(program);
        }
    }

    @Override
    public String assignmentC() {
        // can not assign
        throw new IllegalStateException();
    }

    @Override
    public String decrementRefCountC() {
        // can not assign
        throw new IllegalStateException();
    }

    @Override
    public String incrementRefCountC() {
        // can not assign
        throw new IllegalStateException();
    }

    @Override
    public Value setValue(Memory memory, Value val, boolean incRefCount, boolean initial) {
        // can not assign
        throw new IllegalStateException();
    }

    @Override
    public boolean isConstant() {
        // can not assign
        throw new IllegalStateException();
    }

    @Override
    public boolean containsModifiableVariables() {
        return false;
    }

    @Override
    public void setVariableVersions(FunctionContext functionContext, BasicBlock basicBlock) {
        for (Expression a : args) {
            a.setVariableVersions(functionContext, basicBlock);
        }
    }

    @Override
    public void setVariableVersions(String name, int oldVersion, int newVersion) {
        for (Expression a : args) {
            a.setVariableVersions(name, oldVersion, newVersion);
        }
    }

    @Override
    public List<Variable> getVariables() {
        ArrayList<Variable> list = new ArrayList<>();
        for (Expression a : args) {
            list.addAll(a.getVariables());
        }
        return list;
    }

    @Override
    public String toAST() {
        StringBuilder buff = new StringBuilder();
        buff.append("\"call\",");
        buff.append("\"" + def.getFullName().name + "\",");
        buff.append("\"" + args.size() + "\"");
        for (Expression a : args) {
            buff.append(",");
            buff.append(a.toAST());
        }
        return buff.toString();
    }

    @Override
    public LeftValue resolveTypes(FunctionContext context, Expression from) {
        return resolveTypes(context);
    }

    @Override
    public LeftValue resolveTypes(FunctionContext context) {
        for (int i = 0; i < args.size(); i++) {
            args.set(i, args.get(i).resolveTypes(context));
        }
        return this;
    }

    @Override
    public void resolveTypesForStatement(FunctionContext context) {
        resolveTypes(context);
    }

    public String toString() {
        return format();
    }

}
