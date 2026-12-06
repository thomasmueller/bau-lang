package org.bau.parser.expr;

import java.nio.charset.StandardCharsets;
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
import org.bau.runtime.Value.ValueI8Array;

public class StringLiteral implements Expression {

    public String value;
    public ValueI8Array array;
    public boolean raw;
    private DataType type;
    private long reference;
    private boolean used;

    public static StringLiteral buildStringLiteral(String value, DataType type, Program program, boolean raw) {
        StringLiteral n = program.getStringLiteral(value);
        if (n != null && n.raw == raw) {
            return n;
        }
        return new StringLiteral(value, type, program, raw);
    }

    public static StringLiteral newStringLiteral(String value, boolean raw) {
        return new StringLiteral(value, null, null, raw);
    }

    private StringLiteral(String value, DataType type, Program program, boolean raw) {
        this.value = value;
        this.type = type;
        this.raw = raw;
        if (program != null) {
            this.reference = program.addStringConstant(value, this);
            byte[] data = value.getBytes(StandardCharsets.UTF_8);
            this.array = new ValueI8Array(data);
        }
    }

    @Override
    public Value eval(Memory memory) {
        if (memory == null) {
            return null;
        }
        long heapId = memory.putHeap(array, true);
        return new Value.ValueRef(heapId);
    }

    @Override
    public DataType type() {
        return type;
    }

    public DataType canThrowException() {
        return null;
    }

    public String toC() {
        return "string_" + reference;
    }

    @Override
    public void setOwnedBoundsToNull(Solver solver, int level, boolean loop) {
    }

    public Expression replace(Variable old, Expression with) {
        return this;
    }

    public static String escape(String s) {
        byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
        StringBuilder buff = new StringBuilder();
        for (byte b : utf8) {
            int c = b & 0xff;
            if (c < ' ' || c >= 127) {
                if (c == '\n') {
                    buff.append("\\n");
                } else if (c == '\r') {
                    buff.append("\\r");
                } else if (c == '\t') {
                    buff.append("\\t");
                } else {
                    buff.append(String.format("\\x%02x", (int) c));
                }
            } else if (c == '\"') {
                buff.append("\\\"");
            } else if (c == '\'') {
                buff.append("\\'");
            } else if (c == '\\') {
                buff.append("\\\\");
            } else {
                buff.append((char) c);
            }
        }
        return buff.toString();
    }

    public static String quote(String s) {
        StringBuilder buff = new StringBuilder();
        buff.append('\'');
        buff.append(escape(s));
        buff.append('\'');
        return buff.toString();
    }

    public static String quoteRaw(String value, int indent) {
        StringBuilder buff = new StringBuilder();
        boolean multiline = value.startsWith("`") || value.endsWith("`");
        int tickCount = 1;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\n') {
                multiline = true;
            }
            if (c == '`') {
                int j = i + 1;
                for (; j < value.length(); j++) {
                    if (value.charAt(j) != '`') {
                        break;
                    }
                }
                tickCount = Math.max(tickCount, j - i + 1);
                i = j;
            }
        }
        for (int i = 0; i < tickCount; i++) {
            buff.append('`');
        }
        if (multiline) {
            buff.append('\n');
            Statement.indent(buff, indent + Statement.INDENT_CONT);
        }
        for (int i = 0; i < value.length(); i++) {
            int c = value.charAt(i);
            buff.append((char) c);
            if (c == '\n') {
                Statement.indent(buff, indent + Statement.INDENT_CONT);
            }
        }
        if (multiline) {
            buff.append('\n');
            Statement.indent(buff, indent + Statement.INDENT_CONT);
        }
        for (int i = 0; i < tickCount; i++) {
            buff.append('`');
        }
        String s = buff.toString();
        return s;
    }

    public String format(int indent) {
        if (raw) {
            return quoteRaw(value, indent);
        }
        return quote(value);
    }

    public String format() {
        if (raw) {
            return quoteRaw(value, 0);
        }
        return quote(value);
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
    public Expression writeStatements(Parser parser, boolean assignment, ArrayList<Statement> target) {
        return this;
    }

    public static String unindentRawMultiLineString(String text) {
        if (text.isEmpty() || text.charAt(0) != '\n') {
            return text;
        }
        int indent = Integer.MAX_VALUE;
        for (int i = 0; i < text.length();) {
            if (text.charAt(i++) == '\n') {
                int start = i;
                while (i < text.length() && text.charAt(i) == ' ') {
                    i++;
                }
                indent = Math.min(indent, i - start);
            }
        }
        //        int indent = 0;
        //        while (text.charAt(text.length() - indent - 1) != '\n') {
        //            indent++;
        //        }
        StringBuilder buff = new StringBuilder();
        int begin = 1;
        int start = 1;
        for (int i = 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                if (buff.length() > 0) {
                    buff.append('\n');
                }
                buff.append(text.substring(start, i));
                begin = i + 1;
                start = begin;
            } else if (c == ' ' && i - begin < indent) {
                start++;
            }
        }
        return buff.toString();
    }

    @Override
    public void used(Program program) {
        used = true;
        type.used(program);
    }

    public boolean isUsed() {
        return used;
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
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        StringBuilder buff = new StringBuilder();
        buff.append("\"str\",\"");
        for(byte b : data) {
            buff.append(b);
            if (b == '\"') {
                buff.append(b);
            }
        }
        buff.append("\"");
        return buff.toString();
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
