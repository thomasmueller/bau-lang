package org.bau.parser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.bau.parser.expr.Expression;
import org.bau.parser.expr.Variable;
import org.bau.parser.stmt.Comment;
import org.bau.parser.stmt.Free;
import org.bau.parser.stmt.Statement;

public class FunctionDefinition implements Section {

    private boolean used;
    private String catchLabel;
    private HashSet<DataType> freedOwnedTypes = null;
    private HashSet<DataType> borrowedTypes = null;
    private FullName fullName;

    public ArrayList<Statement> list = new ArrayList<>();
    public List<Statement> autoClose;
    public ArrayList<Variable> parameters = new ArrayList<>();
    boolean builtIn;

    // functions with a type have a "this" parameter
    public DataType callType;
    public DataType returnType;
    public DataType exceptionType;

    // the type of the "it" variable
    public DataType itType;

    public ArrayList<String> includes;
    public String cCode;
    public boolean varArgs;
    public boolean constExpr;
    public boolean macro;
    public boolean forLoop;
    public String template;
    public String header;
    public String code;
    final int posOffset;

    public boolean isConstructor;
    public boolean isFunctionPointer;
    int traitFunctionId;
    private Comment comment;
    private String commentText;
    public boolean topLevel;

    public FunctionDefinition(FullName fullName, int posOffset) {
        this.fullName = fullName;
        this.posOffset = posOffset;
    }

    public void setLocation(SourceFile sourceFile, int location) {
        sourceFile.setLocation(location, this);
    }

    public String getFunctionId() {
        int parameterCount = varArgs ? Integer.MAX_VALUE : parameters.size();
        return getFunctionId(callType, fullName, parameterCount);
    }

    public static String getFunctionId(DataType type, FullName fullName, int parameterCount) {
        Utils.assertTrue(fullName.module != null);
        if (!fullName.module.isEmpty() && type != null && !type.module().isEmpty() && !type.module().equals(fullName.module)) {
            return null;
        }
        StringBuilder buff = new StringBuilder();
        if (type != null) {
            buff.append(type.getFullName().getFullName()).append(' ');
        } else if (!fullName.module.isEmpty()) {
            buff.append(fullName.module).append(' ');
        }
        buff.append(fullName.name).append(' ').append(parameterCount);
        return buff.toString();
    }

    public String functionNameC() {
        StringBuilder buff = new StringBuilder();
        if (!fullName.module.isEmpty()) {
            buff.append(fullName.getEscapedModuleId() + "_");
        }
        if (callType != null) {
            buff.append(callType.idC()).append('_');
        }
        buff.append(nameC() + "_");
        if (varArgs) {
            buff.append("var");
        } else {
            buff.append(parameters.size());
        }
        return buff.toString();
    }

    public String headerToC() {
        return headerToC("");
    }

    public String headerToC(String nameSuffix) {
        StringBuilder buff = new StringBuilder();
        if (builtIn) {
            return "";
        }
        if (exceptionType != null) {
            buff.append(getExceptionStruct());
        } else if (returnType == null) {
            buff.append("void");
        } else {
            buff.append(returnType.toC());
        }
        buff.append(' ');
        buff.append(functionNameC() + nameSuffix);
        buff.append('(');
        int i = 0;
        for (Variable v : parameters) {
            if (i++ > 0) {
                buff.append(", ");
            }
            if (varArgs && i == parameters.size()) {
                buff.append("int _vaCount,...");
                break;
            } else {
                buff.append(v.declarationToC());
            }
        }
        buff.append(")");
        return buff.toString();
    }

    public String declarationToC() {
        String header = headerToC();
        if (header.isEmpty()) {
            return header;
        }
        return header + ";\n";
    }

    public void optimize(ProgramContext context) {
        if (builtIn) {
            return;
        }
        for (Statement s : list) {
            s.optimize(context);
        }
        if (context.needToCatch != null) {
            if (exceptionType != context.needToCatch) {
                throw new IllegalStateException("Possible exception is not caught in " + toString());
            }
            catchLabel = "catch" + context.nextCatchLabel;
        }
        if (autoClose != null) {
            for (Statement s : autoClose) {
                s.optimize(context);
            }
        }
    }

    private String getFunctionPointerDeclaration(String name) {
        StringBuilder buff2 = new StringBuilder();
        if (exceptionType != null) {
            buff2.append(getExceptionStruct());
        } else if (returnType == null) {
            buff2.append("void");
        } else {
            buff2.append(returnType.toC());
        }
        buff2.append(" (*");
        buff2.append(name);
        buff2.append(")(");
        int i = 0;
        for (Variable v : parameters) {
            if (i++ > 0) {
                buff2.append(", ");
            }
            if (varArgs && i == parameters.size()) {
                buff2.append("int,...");
                break;
            } else {
                buff2.append(v.type().toC());
            }
        }
        buff2.append(")");
        return buff2.toString();
    }

    public String toC(ProgramContext context) {
        Utils.assertTrue(fullName.module != null);
        if (builtIn) {
            return "";
        }
        StringBuilder buff = new StringBuilder();
        buff.append(headerToC());
        buff.append(" {\n");
        if (callType != null && callType.isTrait()) {
            StringBuilder buff2 = new StringBuilder();
            buff2.append(getFunctionPointerDeclaration("_"));
            buff2.append(" = (");
            buff2.append(getFunctionPointerDeclaration(""));
            buff2.append(") this->_type->vtable[" + traitFunctionId + "];\n");
            buff.append(Statement.indent(buff2.toString()));
            buff2 = new StringBuilder();
            if (exceptionType != null || returnType != null) {
                buff2.append("return ");
            }
            buff2.append("_(");
            int i = 0;
            for (Variable v : parameters) {
                if (i++ > 0) {
                    buff2.append(", ");
                }
                buff2.append(v.nameC());
            }
            buff2.append(");\n");
            buff.append(Statement.indent(buff2.toString()));


            buff.append("}\n");
            buff.append(headerToC("_default"));
            buff.append(" {\n");
            if (list.isEmpty()) {
                if (exceptionType != null || returnType != null) {
                    buff.append(Statement.indent("return 0;\n"));
                }
                buff.append("}\n");
                return buff.toString();
            }
        }
        if (cCode != null) {
            buff.append(Statement.indent(cCode));
        }
        if (varArgs) {
            buff.append(Statement.indent("va_list _vaList;\n"));
            Variable v = parameters.get(parameters.size() - 1);
            buff.append(Statement.indent(v.type().nameC() + "* " + v.nameC() + " = " + v.type().nameC() + "_new(_vaCount);\n"));
            buff.append(Statement.indent("va_start(_vaList, _vaCount);\n"));
            buff.append(Statement.indent("for (int _vaI = 0; _vaI < _vaCount; _vaI++) {\n"));
            if (v.type().baseType().isNumber() && v.type().baseType().sizeOf() <= 1) {
                buff.append("    " + Statement.indent(v.nameC() + "->data[_vaI] = (" + v.type().baseType().toC() + ") va_arg(_vaList, int);\n"));
            } else {
                DataType type = v.type().baseType();
                buff.append("    " + Statement.indent(v.nameC() + "->data[_vaI] = va_arg(_vaList, " + type.toC() + ");\n"));
                // copy of FieldAccess
                String s = v.nameC() + "->data[_vaI]";
                if (type.needIncDec()) {
                    if (type.memoryType() == MemoryType.REF_COUNT) {
                        buff.append("    " + Statement.indent(Free.INC_USE + "(" + s + ");\n"));
                    } else if (type.needFree()) {
                    }
                } else if (type.needFree()) {
                    buff.append("    " + Statement.indent(type.toC() + "_copy(&" + s + ");\n"));
                }
            }
            buff.append(Statement.indent("}\n"));
            buff.append(Statement.indent("va_end(_vaList);\n"));
        }
        if (!isConstructor) {
            for (int i = 0; i < parameters.size(); i++) {
                if (varArgs && i == parameters.size() - 1) {
                    // no need to increment varargs array
                    continue;
                }
                Variable v = parameters.get(i);
                buff.append(Statement.indent(v.incrementRefCountC()));
            }
        }
        StringBuilder buff2 = new StringBuilder();
        boolean hasReturn = Program.hasReturn(list);
        int catchCount = Program.catchCount(list);
        for (int i = 0; i < catchCount; i++) {
            buff2.append(Statement.indent("do { do {\n"));
        }
        for (Statement s : list) {
            buff2.append(Statement.indent(s.toC()));
        }
        if (!context.declareList.isEmpty()) {
            for (String s : context.declareList) {
                buff.append(Statement.indent(s + "\n"));
            }
        }
        if (context.needToCatch != null) {
            buff.append(Statement.indent("do {\n"));
            buff2.append(Statement.indent("} while(0);\n"));
            buff2.append(Statement.indent(catchLabel + ":\n"));
            buff2.append(Statement.indent("return exception" + context.function.getExceptionStruct() + "(_lastException);\n"));
        }
        buff.append(buff2.toString());
        if (!hasReturn && autoClose != null) {
            for(Statement s : autoClose) {
                buff.append(Statement.indent(s.toC()));
            }
        }
        buff.append("}\n");
        return buff.toString();
    }

    public String getExceptionStruct() {
        if (exceptionType == null) {
            return null;
        }
        StringBuilder buff = new StringBuilder();
        if (returnType != null) {
            buff.append("_" + returnType.nameC());
        }
        buff.append("_or_");
        buff.append(exceptionType.format());
        return buff.toString();
    }

    public void autoClose(List<Statement> autoClose) {
        this.autoClose = autoClose;
    }

    public String getCommentText() {
        return commentText;
    }

    public String toHeaderNameParamsString() {
        StringBuilder buff = new StringBuilder();
        buff.append(fullName.name);
        buff.append('(');
        int first = callType == null ? 0 : 1;
        for (int i = first; i < parameters.size(); i++) {
            Variable v = parameters.get(i);
            if (i > first) {
                buff.append(", ");
            }
            buff.append(v.name());
            if (i == first && itType != null) {
                buff.append('(');
                buff.append(itType.name());
                buff.append(')');
            }
            buff.append(' ');
            if (varArgs && i == parameters.size() - 1) {
                buff.append(v.type().baseType().format());
                buff.append("..");
            } else {
                buff.append(v.type().format());
            }
        }
        buff.append(")");
        if (constExpr) {
            buff.append(" const");
        }
        if (returnType != null) {
            buff.append(' ');
            buff.append(returnType.format());
        }
        if (exceptionType != null) {
            buff.append(" throws ");
            buff.append(exceptionType.format());
        }
        return buff.toString();
    }

    public String toHeaderString() {
        if (header != null) {
            return header;
        }
        StringBuilder buff = new StringBuilder();
        if (commentText != null) {
            buff.append(Comment.formatSource(commentText));
        }
        if (comment != null) {
            buff.append(comment.format(0));
        }
        buff.append("fun ");
        if (macro) {
            buff.append("macro ");
        } else if (forLoop) {
            buff.append("for ");
        }
        if (callType != null) {
            buff.append(callType.format()).append('.');
        }
        buff.append(toHeaderNameParamsString());
        return buff.toString();
    }

    public String formatSource() {
        StringBuilder buff = new StringBuilder();
        if (!topLevel) {
            buff.append(toHeaderString().trim()).append("\n");
        } else {
            // global variables and statements
        }
        for (Statement s : list) {
            if (!topLevel) {
                buff.append(s.format(4));
            } else {
                buff.append(s.format(0));
            }
        }
        return buff.toString().trim() + "\n";
    }

    public String format() {
        StringBuilder buff = new StringBuilder();
        buff.append(toHeaderString().trim());
        if (code != null) {
            buff.append("\n");
            buff.append(code);
        }
        return buff.toString();
    }

    boolean isOwnedTypeFreed(DataType type) {
        if (freedOwnedTypes == null) {
            collectTypes(new HashSet<>(), MemoryType.OWNER);
        }
        return freedOwnedTypes.contains(type);
    }

    public void collectTypes(HashSet<DataType> set, MemoryType memoryType) {
        if (memoryType == MemoryType.OWNER) {
            if (freedOwnedTypes == null) {
                freedOwnedTypes = new HashSet<>();
                Program.collectTypes(list, freedOwnedTypes, memoryType);
                Program.collectTypes(autoClose, freedOwnedTypes, memoryType);
            }
            set.addAll(freedOwnedTypes);
        } else if (memoryType == MemoryType.BORROW) {
            if (borrowedTypes == null) {
                borrowedTypes = new HashSet<>();
                Program.collectTypes(list, borrowedTypes, memoryType);
                Program.collectTypes(autoClose, borrowedTypes, memoryType);
            }
            set.addAll(borrowedTypes);
        }
    }

    void borrowCheck() {
        collectTypes(new HashSet<>(), MemoryType.OWNER);
        collectTypes(new HashSet<>(), MemoryType.BORROW);
        for (DataType type : borrowedTypes) {
            DataType ownerType = type.ownerType();
            if (freedOwnedTypes.contains(ownerType)) {
                throw new IllegalStateException(
                        "Function " + getFunctionId() + ": borrowing " + type.format() + " which is freed");
            }
        }
    }

    boolean isUsed() {
        return used;
    }

    public void used(Program program) {
        if (used) {
            return;
        }
        used = true;
        if (callType != null) {
            for (DataType t : callType.implementingTypes) {
                FunctionDefinition fd = program.getFunctionIfExists(t, t.module(), fullName.name, parameters.size());
                if (fd != null) {
                    fd.used(program);
                }
            }
        }
        if (macro) {
            throw new IllegalStateException();
        }
        if (template != null) {
            throw new IllegalStateException();
        }
        this.used = true;
        if (list != null) {
            for (Statement s : list) {
                s.used(program);
            }
        }
        if (autoClose != null) {
            for (Statement s : autoClose) {
                s.used(program);
            }
        }
        for (Variable var : parameters) {
            var.type().used(program);
        }
        if (callType != null) {
            callType.used(program);
        }
        if (returnType != null) {
            returnType.used(program);
        }
        if (exceptionType != null) {
            exceptionType.used(program);
        }
    }

    public String nameC() {
        return fullName.name;
    }

    public String getCode() {
        if (code != null) {
            return code;
        }
        if (template != null) {
            return template;
        }
        throw new IllegalStateException();
    }

    public List<Variable> getDeclaredVariables() {
        ArrayList<Variable> result = new ArrayList<>();
        for (Statement s : list) {
            result.addAll(s.getDeclaredVariables());
        }
        return result;
    }

    public FullName getFullName() {
        return fullName;
    }

    public void resolveTypes(Program program) {
        if (callType != null) {
            callType = callType.resolve(program);
        }
        if (returnType != null) {
            returnType = returnType.resolve(program);
        }
        if (exceptionType != null) {
            exceptionType = exceptionType.resolve(program);
        }
        if (itType != null) {
            itType = itType.resolve(program);
        }
        FunctionContext fc = new FunctionContext(program, fullName);
        fc.resolveTypes(list);
        fc.resolveTypes(autoClose);
        for (int i = 0; i < parameters.size(); i++) {
            Variable var = parameters.get(i);
            Expression e = var.resolveTypes(fc);
            if (e instanceof Variable) {
                Variable v = (Variable) e;
                parameters.set(i, v);
            } else {
                program.syntaxError(fullName.module, var.location, "Expected a variable, got " + e.format(0));
            }
        }
    }

    public void addCommentText(String comment) {
        if (comment == null || comment.isEmpty()) {
            return;
        }
        if (this.commentText != null) {
            commentText = commentText + "\n" + comment;
        } else {
            commentText = comment;
        }
    }

    public void setComment(Comment comment) {
        this.comment = comment;
    }

}
