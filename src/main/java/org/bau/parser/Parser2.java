package org.bau.parser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

import org.bau.parser.expr.ArrayAccess;
import org.bau.parser.expr.Borrow;
import org.bau.parser.expr.Call;
import org.bau.parser.expr.Expression;
import org.bau.parser.expr.FieldAccess;
import org.bau.parser.expr.LeftValue;
import org.bau.parser.expr.NullValue;
import org.bau.parser.expr.NumberValue;
import org.bau.parser.expr.Operation;
import org.bau.parser.expr.Parentheses;
import org.bau.parser.expr.StringLiteral;
import org.bau.parser.expr.Variable;
import org.bau.parser.stmt.Assignment;
import org.bau.parser.stmt.Break;
import org.bau.parser.stmt.Catch;
import org.bau.parser.stmt.Comment;
import org.bau.parser.stmt.Continue;
import org.bau.parser.stmt.EmptyLine;
import org.bau.parser.stmt.For;
import org.bau.parser.stmt.If;
import org.bau.parser.stmt.Loop;
import org.bau.parser.stmt.NativeCode;
import org.bau.parser.stmt.PhiBlock;
import org.bau.parser.stmt.Return;
import org.bau.parser.stmt.Statement;
import org.bau.parser.stmt.Switch;
import org.bau.parser.stmt.Throw;
import org.bau.runtime.Value;
public class Parser2 {
    enum TokenType {
        END,
        IDENTIFIER,
        FLOAT,
        INTEGER,
        HEX_INTEGER,
        STRING,
        RAW_STRING,
        OPERATOR,
        COMMENT;
    }
    private Comment lastComment;
    private int lastPos;
    private int indent;
    private int lastIndent;
    private Program program;
    private boolean isGlobalScope;
    private SourceFile sourceFile;
    private String module;
    private FunctionDefinition currentFunctionDefinition;
    private final int posOffset;
    private String text;
    private TokenType type;
    private boolean startOfLine;
    private String token;
    private String numberToken;
    private int pos;
    private ArrayList<Statement> init = new ArrayList<>();
    private ArrayList<Statement> main = new ArrayList<>();
    private ArrayList<Statement> topLevel = new ArrayList<>();

    public Parser2(Program program, SourceFile sourceFile, String module, String text, int posOffset) {
        Utils.assertTrue(module != null);
        this.sourceFile = sourceFile;
        this.program = program;
        this.module = module;
        // add a newline to simplify end detection
        this.text = text + "\n";
        this.posOffset = posOffset;
    }

    private SourceFile getSourceFile() {
        return sourceFile;
    }

    public Program parse() {
        startOfLine = true;
        readSpaces();
        Program program = parseProgram();
        return program.checkErrors();
    }

    private void syntaxError(String message) {
        syntaxError(message, lastPos);
    }

    private void syntaxError(String message, int at) {
        getSourceFile().syntaxError(at + posOffset, message);
        pos = lastPos;
        while (pos < text.length() && text.charAt(pos) != '\n') {
            pos++;
        }
        read();
        throw new IllegalStateException();
    }

    private Program parseProgram() {
        Comment previousComment = null;
        while (true) {
            try {
                if (lastComment != null) {
                    Comment comment = readLastComment();
                    matchOp("\n");
                    if (comment != null && !comment.format(0).trim().isEmpty()) {
                        if (previousComment != null) {
                            getSourceFile().addSection(lastPos - 2, previousComment);
                            previousComment = null;
                        }
                        previousComment = comment;
                    }
                } else if (matchOp("\n")) {
                    if (previousComment != null) {
                        getSourceFile().addSection(lastPos - 2, previousComment);
                        previousComment = null;
                    }
                    getSourceFile().addSection(lastPos - 1, new EmptyLine());
//                }
//                while (matchOp("\n")) {
//                    Comment comment = readLastComment();
//                    } else {
//                        // newline (not a comment)
//                        if (previousComment != null) {
//                            getSourceFile().addSection(lastPos - 2, previousComment);
//                        }
//                        previousComment = null;
//                    }
//                }
                } else if (type == TokenType.END) {
                    break;
                } else if (!parseImport()) {
                    break;
                }
            } catch (IllegalStateException e) {
                if (e.getMessage() == null) {
                    // exception already processed - ignore and continue
                } else {
                    throw e;
                }
            }
        }
        int topLevelPos = -1;
        while (true) {
            try {
                while (true) {
                    if (lastComment != null) {
                        // comment
                        Comment comment = readLastComment();
                        matchOp("\n");
                        if (comment != null && !comment.format(0).trim().isEmpty()) {
                            if (isGlobalScope) {
                                if (previousComment != null) {
                                    topLevel.add(previousComment);
                                    previousComment = null;
                                }
                            } else {
                                if (previousComment != null) {
                                    getSourceFile().addSection(lastPos - 2, previousComment);
                                    previousComment = null;
                                }
                            }
                            previousComment = comment;
                        } else {
                            break;
                        }
                    } else if (matchOp("\n")) {
                        // empty line
                        if (isGlobalScope) {
                            if (previousComment != null) {
                                topLevel.add(previousComment);
                                previousComment = null;
                            }
                            EmptyLine empty = new EmptyLine();
                            topLevel.add(empty);
                        } else {
                            if (previousComment != null) {
                                getSourceFile().addSection(lastPos - 2, previousComment);
                                previousComment = null;
                            }
                            getSourceFile().addSection(lastPos - 1, new EmptyLine());

                        }
                    } else {
                        break;
                    }
                }
                if (type == TokenType.END) {
                    break;
                }
                lastComment = previousComment;
                previousComment = null;
                if (parseFunctionDefinition()) {
                    // ok
                } else if (parseTypeDefinition()) {
                    // ok
                } else if (parseTraitDefinition()) {
                    // ok
                } else if (parseEnumDefinition()) {
                    // ok
                } else {
                    isGlobalScope = true;
                    int start = lastPos;
                    ArrayList<Statement> list = new ArrayList<>();
                    parseStatement(list, -1);
                    topLevel.addAll(list);
                    if (topLevelPos == -1) {
                        topLevelPos = start;
                    }
                    if (hasAction(list)) {
                        main.addAll(list);
                    } else {
                        init.addAll(list);
                    }
                }
            } catch (IllegalStateException e) {
                if (e.getMessage() == null) {
                    // exception already processed - ignore and continue
                } else {
                    throw e;
                }
            }
        }
        if (previousComment != null) {
            if (isGlobalScope) {
                topLevel.add(previousComment);
                previousComment = null;
            } else {
                getSourceFile().addSection(lastPos - 2, previousComment);
                previousComment = null;
            }
        }
        FunctionDefinition def = new FunctionDefinition(new FullName(module, "_topLevel"), pos);
        def.topLevel = true;
        def.list = topLevel;
        getSourceFile().addSection(topLevelPos, def);
        Comment comment = readLastComment();
        if (comment != null && !comment.format(0).trim().isEmpty()) {
            getSourceFile().addSection(lastPos - 2, comment);
        }
        return program;
    }

    private boolean hasAction(ArrayList<Statement> list) {
        // possibly switch to action mode
        // (eg. "for" loops have assignment and a loop, so we need to check all statements)
        for (Statement s : list) {
            if (s instanceof Assignment) {
                Assignment a = (Assignment) s;
                if (!a.initial) {
                    return true;
                }
            } else {
                return true;
            }
        }
        return false;
    }

    private boolean parseImport() {
        int startParse = lastPos;
        if (!match("import")) {
            return false;
        }
        Comment comment = readLastComment();
        sourceFile.addHeaderComment(comment);
        String id = readIdentifier();
        int location = lastPos - id.length();
        String name = id;
        while (matchOp(".")) {
            id = readIdentifier();
            name += "." + id;
        }
        if (matchOp(":")) {
            id = readIdentifier();
        }
        Import importStmt = new Import(name, id);
        importStmt.setLocation(sourceFile, location);
        int oldIndent = indent;
        readEndOfStatement(null);
        ArrayList<String> symbolList = new ArrayList<>();
        while (indent > oldIndent) {
            if (!matchOp("\n")) {
                String entry = readIdentifier();
                int locationSymbol = lastPos - entry.length();
                importStmt.addSymbol(entry, locationSymbol);
                readEndOfStatement(null);
            }
        }
        getSourceFile().addImportStatement(importStmt, program);
        getSourceFile().addImport(name, id, symbolList);
        getSourceFile().addSection(startParse, importStmt);
        return true;
    }

    private Comment readLastComment() {
        Comment result = lastComment;
        lastComment = null;
        return result == null ? new Comment(null) : result;
    }

    private boolean parseTypeDefinition() {
        int startParse = lastPos;
        if (!match("type")) {
            return false;
        }
        int defIndent = lastIndent;
        Comment comment = readLastComment();
        String name = readIdentifier();
        if (name.length() < 2) {
            syntaxError("Type name '" + name + "' is too short, needs to be at least 2 characters");
        }
        int location = lastPos - name.length();
        ArrayList<String> parameters = new ArrayList<>();
        if (matchOp("(")) {
            matchOp("\n");
            while (true) {
                String t = readIdentifier();
                if (!DataType.isGenericTypeName(t)) {
                    syntaxError("Only generic type parameters are supported, got '" + t + "'");
                }
                parameters.add(t);
                if (matchOp(")")) {
                    break;
                }
                if (!matchOp(",")) {
                    break;
                }
            }
        }
        boolean owned = match("owned");
        ArrayList<FullName> traitNames = new ArrayList<>();
        if (matchOp(":")) {
            while (true) {
                FullName n = readIdentifierWithPossibleModule();
                traitNames.add(n);
                if (!matchOp(",")) {
                    break;
                }
            }
        }
        readEndOfStatement(null);
        MemoryType memoryType = DataType.getMemoryTypeFromName(name);
        if (owned) {
            if (memoryType == MemoryType.COPY) {
                syntaxError("Value types can not be owned");
            }
            memoryType = MemoryType.OWNER;
        }
        DataType type = DataType.newRegularType(new FullName(module, name), 0, memoryType);
        type.setLocation(sourceFile, location);
        ArrayList<Variable> fields = new ArrayList<>();
        while (indent > defIndent) {
            if (!matchOp("\n")) {
                String fieldName = readIdentifier();
                DataType fieldType = readType(false);
                readEndOfStatement(null);
                Variable var = new Variable(fieldName, fieldType);
                var.addComment(readLastComment().getText());
                fields.add(var);
            }
        }
        type.addFields(fields);
        if (!parameters.isEmpty()) {
            type.parameters.addAll(parameters);
        }
        type.traitNames.addAll(traitNames);
        if (getSourceFile().getType(type.getFullName())!= null) {
            syntaxError("Duplicate type '" + type.getFullName().getFullName() + "'");
        }
        getSourceFile().addType(type);
        getSourceFile().addSection(startParse, type);
        type.setComment(comment);
        return true;
    }

    private boolean parseTraitDefinition() {
        int startParse = lastPos;
        if (!match("trait")) {
            return false;
        }
        int defIndent = lastIndent;
        Comment comment = readLastComment();
        String name = readIdentifier();
        int location = lastPos - name.length();
        boolean owned = match("owned");
        MemoryType memoryType = owned ? MemoryType.OWNER : MemoryType.REF_COUNT;
        DataType type = DataType.newTraitType(new FullName(module, name), memoryType);
        type.setLocation(sourceFile, location);
        FullName traitName = new FullName(module, name);
        type.setTraitDefinition(new Trait(traitName));
        if (matchOp(":")) {
            while (true) {
                FullName n = readIdentifierWithPossibleModule();
                type.getTraitDefinition().requiredTraitNames.add(n);
                if (!matchOp(",")) {
                    break;
                }
            }
        }
        readEndOfStatement(null);
        while (indent > defIndent) {
            if (!matchOp("\n")) {
                FullName fn = new FullName(module, readIdentifier());
                FunctionDefinition def = new FunctionDefinition(fn, lastPos);
                def.addCommentText(readLastComment().getText());
                def.callType = type;
                matchOp("(");
                Variable var = new Variable("this", type);
                var.setConstantValue(null);
                def.parameters.add(var);
                boolean template = parseFunctionDeclarationArguments(false, def);
                if (template) {
                    syntaxError("Template are not supported in traits");
                }
                type.getTraitDefinition().functions.add(def);
                String id = def.getFunctionId();
                if (getSourceFile().getFunctionDefinition(id) != null) {
                    syntaxError("Duplicate function '" + def.toHeaderString() + "'");
                }
                getSourceFile().addFunctionDefinition(id, def);
            }
        }
        if (getSourceFile().getType(type.getFullName())!= null) {
            syntaxError("Duplicate type '" + type.getFullName().getFullName() + "'");
        }
        getSourceFile().addType(type);
        type.setComment(comment);
        getSourceFile().addSection(startParse, type);
        return true;
    }

    private boolean parseEnumDefinition() {
        int startParse = lastPos;
        if (!match("enum")) {
            return false;
        }
        Comment comment = readLastComment();
        int defIndent = lastIndent;
        String id = readIdentifier();
        if (id.length() < 2) {
            syntaxError("Enum name '" + id + "' is too short, needs to be at least 2 characters");
        }
        int location = lastPos - id.length();
        readEndOfStatement(null);
        LinkedHashMap<Variable, Expression> entries = new LinkedHashMap<>();
        HashMap<Long, String> map = new HashMap<>();
        long nextValue = 0;
        while (indent > defIndent) {
            if (!matchOp("\n")) {
                String name = readIdentifier();
                Expression expr = null;
                if (matchOp(":")) {
                    expr = parseExpression();
                }
                map.put(nextValue, name);
                Variable var = new Variable(name, DataType.INT_TYPE);
                var.addComment(readLastComment().getText());
                entries.put(var, expr);
                nextValue++;
                readEndOfStatement(null);
            }
        }
        DataType type = DataType.newEnumType(new FullName(module, id));
        type.setLocation(sourceFile, location);
        type.enumExpressions = entries;

        if (getSourceFile().getType(type.getFullName())!= null) {
            syntaxError("Duplicate type '" + type.getFullName().getFullName() + "'");
        }
        getSourceFile().addType(type);
        type.setComment(comment);
        getSourceFile().addSection(startParse, type);
        return true;
    }

    private DataType readTypeInThisModule() {
        String name = readIdentifier();
        DataType type = DataType.newUndefined(new FullName(module, name));
        if (matchOp("[")) {
            if (!matchOp("]")) {
                syntaxError("Expected ']', got '" + token + "' when reading type");
            }
            type = type.arrayType();
        }
        if (matchOp("(")) {
            while(true) {
                String p = readIdentifier();
                type.parameters.add(p);
                if (matchOp(")")) {
                    break;
                }
                matchOp(",");
            }
        }
        return type;
    }

    private boolean parseFunctionDefinition() {
        if (!match("fun")) {
            return false;
        }
        boolean macro = false, forLoop = false;
        if (match("macro")) {
            macro = true;
        } else if (match("for")) {
            forLoop = true;
        }
        int startParse = lastPos;

        // fun [macro|for] name(<params>)
        // fun [macro|for] [type.]name(<params>)
        // fun [macro|for] [type(t).]name(<params>)

        Comment comment = readLastComment();
        int defIndent = lastIndent;

        isGlobalScope = false;
        int open = 0;
        boolean functionOnType = false;
        String methodName = "";
        String lastIdentifier = null;
        while(true) {
            if (matchOp("(")) {
                if (open == 0) {
                    methodName = lastIdentifier;
                }
                open++;
            } else if (matchOp(",")) {
            } else if (matchOp(")")) {
                open--;
            } else if (matchOp("[")) {
                if (!matchOp("]")) {
                    syntaxError("Expected ']', got '" + token + "' when reading type");
                }
            } else if (matchOp(".")) {
                if (open == 0) {
                    functionOnType = true;
                    // TODO in theory, it could be a module name,
                    // but this is not currently supported
                    break;
                }
            } else if (matchOp("\n") && open == 0) {
                break;
            } else if (this.type == TokenType.IDENTIFIER) {
                lastIdentifier = readIdentifier();
            } else {
                break;
            }
        }
        DataType callType = null;
        int location = -1;
        pos = startParse;
        // clear comment after setting pos
        readLastComment();
        read();
        if (functionOnType) {
            callType = readTypeInThisModule();
            if (!matchOp(".")) {
                syntaxError("Expected '.', got '" + token + "' ");
            }
        }
        methodName = readIdentifier();
        location = lastPos - methodName.length();
        boolean template = DataType.isGenericTypeName(token);
        String name;
        if (matchOp("(")) {
            matchOp("\n");
            name = methodName;
        } else {
            syntaxError("Expected '(', got '" + token + "' when reading a function definition");
            name = "";
        }
        FunctionDefinition def = new FunctionDefinition(new FullName(module, name), startParse);
        def.macro = macro;
        def.forLoop = forLoop;
        def.callType = callType;
        def.setLocation(sourceFile, location);
        currentFunctionDefinition = def;
        if (callType != null) {
            Variable thisVar = new Variable("this", callType);
            // "this" can not be re-assigned
            thisVar.setConstantValue(null);
            def.parameters.add(thisVar);
        }
        template = parseFunctionDeclarationArguments(template, def);

        while (true) {
            if (indent <= defIndent || type == TokenType.END) {
                break;
            }
            parseStatement(def.list, defIndent);
        }
        currentFunctionDefinition = null;
        String id = def.getFunctionId();
        if (getSourceFile().getFunctionDefinition(id) != null) {
            syntaxError("Duplicate function '" + def.toHeaderString() + "'");
        }
        getSourceFile().addFunctionDefinition(id, def);
        def.setComment(comment);
        getSourceFile().addSection(startParse, def);
        return true;
    }

    private boolean parseFunctionDeclarationArguments(boolean template, FunctionDefinition def) {
        boolean varArgs = false;
        DataType itType = null;
        if (!matchOp(")")) {
            HashSet<String> templateTypes = new HashSet<>();
            while (true) {
                String name = readIdentifier();
                if (matchOp("(")) {
                    itType = readType(true);
                    def.itType = itType;
                    if (!matchOp(")")) {
                        syntaxError("Expected ')'");
                    }
                }
                DataType type;
                if (DataType.isGenericTypeName(token) && !templateTypes.contains(token)) {
                    templateTypes.add(token);
                    template = true;
                    type = DataType.newUndefined(new FullName("", token));
                    type = readType(template);
                    if (matchOp("..")) {
                        varArgs = true;
                        type = type.arrayType();
                    }
                    Variable var = new Variable(name, type);
                    def.parameters.add(var);
                } else if (match("type")) {
                    template = true;
                    type = DataType.TYPE_TYPE;
                    templateTypes.add(name);
                    // in the older parser, changed the variable name, because the name is already a type
                    // Variable var = new Variable("_" + name, type);
                    Variable var = new Variable(name, type);
                    def.parameters.add(var);
                } else {
                    type = readType(template);
                    if (matchOp("..")) {
                        varArgs = true;
                        type = type.arrayType();
                    }
                    Variable var = new Variable(name, type);
                    def.parameters.add(var);
                }
                if (varArgs) {
                    if (!matchOp(")")) {
                        syntaxError("Expected ')', got " + token);
                    }
                    break;
                } else {
                }
                if (matchOp(")")) {
                    break;
                }
                if (!matchOp(",")) {
                    break;
                }
                // new line after operation
                matchOp("\n");
            }
        }
        def.varArgs = varArgs;
        if (match("const")) {
            def.constExpr = true;
        }
        if (itType != null && !def.macro) {
            syntaxError("Types on 'it' parameters are only allowed in macros");
        }
        if (matchOp("\n")) {
            // void
        } else {
            if (match("throws")) {
                def.exceptionType = readType(false);
            } else {
                def.returnType = readType(template);
                if (match("throws")) {
                    def.exceptionType = readType(false);
                }
            }
            readEndOfStatement(null);
        }
        return template;
    }

    /**
     * Read a type definition. Either a template type can be returned (eg. List(T)),
     * or a concrete type is needed (eg. List(int)).
     *
     * @param templatesOk whether type templates are OK (e.g. List(T))
     * @return the type
     */
    private DataType readType(boolean templatesOk) {
        return readType(templatesOk, true);
    }

    private DataType readType(boolean templatesOk, boolean arraysOk) {
        if (DataType.TYPE.equals(token)) {
            syntaxError("Type '" + token + "' may not be used here");
        }
        if ("fun".equals(token)) {
            read();
            if (!matchOp("(")) {
                syntaxError("Expected '('");
            }
            ArrayList<DataType> params = new ArrayList<>();
            if (!matchOp(")")) {
                while (true) {
                    DataType t = readType(false, true);
                    params.add(t);
                    if (matchOp(",")) {
                        // next
                    } else if (matchOp(")")) {
                        break;
                    } else {
                        syntaxError("Expected ')'");
                    }
                }
            }
            DataType returnType = null;
            if (type == TokenType.IDENTIFIER) {
                returnType = readType(false, true);
            }
            DataType fp = DataType.newFunctionPointer(module, params, returnType);
            return fp;
        }
        if ("0".equals(token)) {
            read();
            if (matchOp("..")) {
                Expression upperBound = parseExpression();
                String rangeTypeName = "0 .. " + upperBound.format(0);
                DataType newType = DataType.newNumberType(rangeTypeName, 8);
                newType.maxValue = upperBound;
                return newType;
            }
        }
        if (matchOp("&")) {
        }
        String name = readIdentifier();
        String moduleName = module;
        if (matchOp(".")) {
            moduleName = name;
            name += readIdentifier();
        }
        DataType t = DataType.newUndefined(new FullName(moduleName, name));
        if (matchOp("(")) {
            while(true) {
                DataType t2 = readType(true, true);
                t.parameterTypes.add(t2);
                if (matchOp(")")) {
                    break;
                } else if (matchOp(",")) {
                }
            }
        }
        if (arraysOk && matchOp("[")) {
            if (!matchOp("]")) {
                syntaxError("Expected ']', got '" + token + "' when reading a type");
            }
            t = t.arrayType();
        }
        if (matchOp("?")) {
            if (t.isArray()) {
                syntaxError("Arrays can't be null (but they can be empty)");
            } else if (t.isCopyType()) {
                // ignore, to support templates
            } else {
                t = t.orNull();
            }
        }
        return t;
    }

    private void parseStatement(ArrayList<Statement> target, int minIndent) {
        if (lastComment != null) {
            target.add(readLastComment());
            if (matchOp("\n") && indent > minIndent) {
                return;
            }
        }
        if (matchOp("\n") && indent > minIndent) {
            EmptyLine empty = new EmptyLine();
            target.add(empty);
            return;
        } else {
            // empty line with comment
            if (lastComment != null) {
                target.add(readLastComment());
            }
        }
        if (indent <= minIndent) {
            return;
        }
        if (lastComment != null) {
            target.add(readLastComment());
        }
        if (type == TokenType.IDENTIFIER) {
            // if we parse inside an 'if' statement etc,
            // then we are no longer on the global scope
            // (variables are no longer global)
            boolean previousGlobal = isGlobalScope;
            isGlobalScope = false;
            try {
                if (match("if")) {
                    parseIf(target);
                    return;
                } else if (match("loop")) {
                    parseLoop(target);
                    return;
                } else if (match("while")) {
                    parseLoop(target);
                    return;
                } else if (match("for")) {
                    parseFor(target);
                    return;
                } else if (match("switch")) {
                    parseSwitch(target);
                    return;
                } else if (match("break")) {
                    parseBreak(target);
                    return;
                } else if (match("continue")) {
                    parseContinue(target);
                    return;
                } else if (match("return")) {
                    parseReturn(target);
                    return;
                } else if (match("throw")) {
                    parseThrow(target);
                    return;
                } else if (match("catch")) {
                    parseCatch(target);
                    return;
                }
            } finally {
                isGlobalScope = previousGlobal;
            }
            String m = module;
            ArrayList<String> identifierList = new ArrayList<>();
            String identifier1 = readIdentifier();
            if (identifier1.equals("fun")) {
                if ("main".equals(currentFunctionDefinition.getFullName().name)) {
                    syntaxError("Trying to define a function inside the main function. Note that any statement starts the main function implicitly.");
                }
                syntaxError("Trying to define a function inside a function");
            }
            identifierList.add(identifier1);
            DataType targetType = null;
            if (type == TokenType.IDENTIFIER) {
                targetType = readType(true);
            }
            if (matchOp(":=")) {
                if (!m.equals(module)) {
                    syntaxError("Can not create a new variable in a different module");
                }
                Expression expr = parseExpression();
                if (expr instanceof NullValue) {
                    if (targetType == null) {
                        syntaxError("Can only assign null if the type is known");
                    }
                    expr = new NullValue(targetType);
                }
                boolean global = isGlobalScope;
                Expression upperBound = null;
                if (matchOp("..")) {
                    if (global) {
                        syntaxError("Global ranges are not allowed; they need to be in a function");
                    }
                    if (!"0".equals(expr.format(0))) {
                        syntaxError("Range needs to start from 0: '" + expr.format(0) + "'");
                    }
                    upperBound = parseExpression();
                    if (upperBound.canThrowException() != null) {
                        syntaxError("May not throw an exception here");
                    }
                }
                Assignment s = new Assignment();
                for (String identifier : identifierList) {
                    s.explicitType = targetType;
                    s.initial = true;
                    s.isGlobalScope = global;
                    s.value = expr;
                    s.upperBound = upperBound;
                    Variable v = new Variable(module, identifier, global, s.type);
                    s.leftValue = v;
                    target.add(s);
                }
                readEndOfStatement(s);
                return;
            }
            if (matchOp(":")) {
                if (!m.equals(module)) {
                    syntaxError("Can not define a constant in a different module");
                }
                Expression expr = parseExpression();
                if (expr instanceof NullValue) {
                    if (targetType == null) {
                        syntaxError("Can only assign null if the type is known");
                    }
                    expr = new NullValue(targetType);
                }
                if (identifierList.size() != 1) {
                    syntaxError("Constant lists are not supported");
                }
                String identifier = identifierList.get(0);
                Assignment s = new Assignment();
                s.explicitType = targetType;
                s.isConstant = true;
                s.isGlobalScope = isGlobalScope;
                s.initial = true;
                s.value = expr;
                boolean global = isGlobalScope;
                Variable v = new Variable(module, identifier, global, DataType.UNKNOWN);
                s.leftValue = v;
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("(")) {
                matchOp("\n");
                if (identifierList.size() != 1) {
                    syntaxError("Function lists are not supported");
                }
                String identifier = identifierList.get(0);
                if ("native".equals(identifier)) {
                    String source = token.trim();
                    boolean raw = false;
                    if (type == TokenType.RAW_STRING) {
                        raw = true;
                    } else if (type == TokenType.STRING) {
                        // not raw
                    } else {
                        syntaxError("Native function call requires a string literal");
                    }
                    read();
                    if (!matchOp(")")) {
                        syntaxError("Expected ')'");
                    }
                    String s = source;
                    while (s.startsWith("#include ")) {
                        int index = s.indexOf('\n');
                        if (index < 0) {
                            break;
                        }
                        String include = s.substring(0, index);
                        include = include.substring("#include ".length());
                        getSourceFile().addIncludeC(include);
                        s = s.substring(index + 1).trim();
                    }
                    NativeCode n = new NativeCode(StringLiteral.newStringLiteral(source, raw));
                    readEndOfStatement(n);
                    target.add(n);
                    return;
                }
                Call call = new Call();
                call.statement = true;
                Expression expr;
                DataType t = null;
                while (true) {
                    expr = parseCall(t, m, identifier, call, true);
                    if (expr == null) {
                        // eg. ternary expression
                        break;
                    }
                    t = DataType.UNKNOWN;
                    if (!matchOp(".")) {
                        break;
                    }
                    // chained call
                    call = new Call();
                    if (matchOp("\n")) {
                        call.newlineAfterDot = true;
                    }
                    call.statement = true;
                    call.args.add(expr);
                    identifier = readIdentifier();
                    if (!matchOp("(")) {
                        syntaxError("Only method calls are supported here");
                    }
                }
                readEndOfStatement(call);
                if (expr instanceof Call) {
                    target.add((Call) expr);
                }
                return;
            } else if (matchOp("\n") && targetType != null) {
                if (identifierList.size() != 1) {
                    syntaxError("Declaration lists are not supported");
                }
                String identifier = identifierList.get(0);
                Assignment s = new Assignment();
                s.initial = true;
                s.explicitType = targetType;
                boolean global = isGlobalScope;
                Variable v = new Variable(module, identifier, global, targetType);
                s.leftValue = v;
                if (global) {
                    sourceFile.addGlobalVariable(v);
                }
                target.add(s);
                return;
            }
            if (identifierList.size() != 1) {
                syntaxError("Lists are currently not supported");
            }
            String identifier = identifierList.get(0);
            LeftValue left = new Variable(identifier, DataType.UNKNOWN);
            while (true) {
                if (matchOp(".")) {
                    // TODO duplicate code, in parsePossibleDot
                    String f;
                    if (left instanceof Variable && type == TokenType.INTEGER) {
                        int index = Integer.parseInt(token);
                        read();
                        f = "" + index;
                    } else {
                        f = readIdentifier();
                    }
                    if (matchOp("(")) {
                        matchOp("\n");
                        Call call = new Call();
                        call.on = left;
                        Expression expr = parseCall(left.type(), m, f, call, true);
                        if (expr instanceof Call) {
                            call = (Call) expr;
                            if (".".equals(token)) {
                                // chained call
                                left = call;
                            } else {
                                readEndOfStatement(call);
                                call.statement = true;
                                target.add(call);
                                return;
                            }
                        } else {
                            // eg calling a macro that doesn't return anything
                            readEndOfStatement(call);
                            return;
                        }
                    } else {
                        DataType type;
                        if ("len".equals(f) && left.type().isArray()) {
                            type = DataType.I32_TYPE;
                        } else {
                            // type = left.type().getFieldDataType(f);
                            type = DataType.I32_TYPE;
                        }
                        if (type == null) {
                            type = DataType.UNKNOWN;
                        }
                        left = new FieldAccess(left, f, false, type);
                    }
                } else if (matchOp("[")) {
                    Expression arrayIndex = parseExpression();
                    boolean checkBounds = true; //  = needBoundsCheck(left, arrayIndex);
                    if (matchOp("]!")) {
                        checkBounds = false;
                    } else if (!matchOp("]")) {
                        checkBounds = true;
                    }
                    left = new ArrayAccess(left, arrayIndex, checkBounds);
                } else {
                    break;
                }
            }
            Assignment s = new Assignment();
            s.leftValue = left;
            if (left.isConstant()) {
                syntaxError("Can not modify constant '" + left.format(0) + "'");
            }
            if (matchOp("=")) {
                Expression expr = parseExpression();
                s.value = expr;
                // this possibly updates the reference,
                // and so it's important we have a temp variable
                if (s.leftValue instanceof Variable && s.type != null && s.type.isArray()) {
                    syntaxError("Arrays can not be re-assigned to simplify array-bound verification");
                }
                if (s.value instanceof NullValue) {
                    // for templates, we want to support assignment to null
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            }
            if (matchOp("*=")) {
                s.modify = "*";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("/=")) {
                s.modify = "/";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null) {
                    if (!targetType.equals(s.value.type())) {
                        syntaxError("The type of the variable is different than the type of the expression");
                    }
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("%=")) {
                s.modify = "%";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null) {
                    if (!targetType.equals(s.value.type())) {
                        syntaxError("The type of the variable is different than the type of the expression");
                    }
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("+=")) {
                s.modify = "+";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("-=")) {
                s.modify = "-";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("&=")) {
                s.modify = "&";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("|=")) {
                s.modify = "|";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("^=")) {
                s.modify = "^";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp(">>=")) {
                s.modify = ">>";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            } else if (matchOp("<<=")) {
                s.modify = "<<";
                Expression expr = parseExpression();
                s.value = expr;
                if (targetType != null && !targetType.equals(s.value.type())) {
                    syntaxError("The type of the variable is different than the type of the expression");
                }
                readEndOfStatement(s);
                target.add(s);
                return;
            }
        }
        syntaxError("Expected a statement, got '" + token + "'");
    }

    // stat: the statement (to attach comments to it if needed)
    private void readEndOfStatement(Statement stat) {
        if (token != null && !matchOp(";") && !matchOp("\n")) {
            syntaxError("Expected end of statement, got '" + token + "'");
        }
    }

    private Expression parseCall(DataType type, String module, String identifier, Call call, boolean nonMacroCall) {
        // int callStart = lastPos - identifier.length();
        // int posOffset = lastPos;
        if (type != null && (type.module() != null && !type.module().isEmpty())) {
            module = type.module();
        }
        call.name = identifier;
        module = "";
        boolean lastWasComma = false;
        boolean lastWasNewline = false;
        int paramIndex = 0; // excluding 'this'
        while (true) {
            if (matchOp(")")) {
                break;
            }
            boolean checkComma = !lastWasComma && paramIndex > 0;
            if (checkComma) {
                Expression last = call.args.get(call.args.size() - 1);
                if (!last.isEasyToRead()) {
                    syntaxError("Expected ',' after '" + last.format(0) + "' or parentheses around the expression, to make it easier to read");
                }
            }
            Expression p = parseExpression();
            if (checkComma) {
                if (!p.isEasyToRead()) {
                    syntaxError("Expected ',' before '" + p.format(0) + "' or parentheses around the expression, to make it easier to read");
                }
            }
            call.commas.add(lastWasComma);
            call.newlines.add(lastWasNewline);
            call.args.add(p);
            // dangling ',' is supported
            lastWasComma = matchOp(",");
            // newline after operation
            lastWasNewline = matchOp("\n");
            paramIndex++;
        }
        return call;
    }

    private void parseReturn(ArrayList<Statement> target) {
        if (currentFunctionDefinition == null) {
            syntaxError("Return is outside of a function; it needs to be inside of a function");
        }
        Return b = new Return(null);
        if (matchOp("\n") || matchOp(";")) {
            if (currentFunctionDefinition.returnType != null) {
                syntaxError("The function does not return an expression of type " + currentFunctionDefinition.returnType.format());
            }
            target.add(b);
            return;
        }
        // if it is not a simple value  (e.g. string1 + string2)
        // assign it first to a variable so that the components can be freed up
        b.expr = parseExpression(target);
        if (currentFunctionDefinition.returnType == null) {
            syntaxError("The function declared to not return a value");
        }
        if (matchOp("\n") || matchOp(";")) {
            target.add(b);
            return;
        }
        syntaxError("Expected end of statement, got '" + token + "' in 'return' statement");
    }

    private void parseCatch(ArrayList<Statement> target) {
        int catchIndent = lastIndent;
        Catch catchStat = new Catch();
        String id = readIdentifier();
        Variable var = new Variable(id, DataType.UNKNOWN);
        catchStat.var = var;
        boolean sameLine;
        if (matchOp("\n")) {
            sameLine = false;
        } else if (matchOp("{")) {
            sameLine = true;
        } else {
            syntaxError("Expected end of statement, got '" + token + "' in 'catch' statement");
            sameLine = false;
        }
        while (true) {
            if (sameLine) {
                if (matchOp("}")) {
                    break;
                }
            } else {
                if (indent <= catchIndent) {
                    break;
                }
            }
            parseStatement(catchStat.list, catchIndent);
        }
        target.add(catchStat);
    }

    private void parseThrow(ArrayList<Statement> target) {
        if (currentFunctionDefinition == null) {
            syntaxError("Throw outside of a function");
        }
        if (currentFunctionDefinition.exceptionType == null) {
            syntaxError("This method does not throw an exception (local exceptions are not supported)");
        }
        Throw t = new Throw();
        if (matchOp("\n") || matchOp(";")) {
            target.add(t);
            return;
        }
        t.expr = parseExpression(target);
        if (matchOp("\n") || matchOp(";")) {
            target.add(t);
            return;
        }
        syntaxError("Expected end of statement, got '" + token + "' in 'throw' statement");
    }

    private void parseBreak(ArrayList<Statement> target) {
        Break b = new Break();
        if (matchOp("\n") || matchOp(";")) {
            target.add(b);
            return;
        }
        b.condition = parseCondition();
        if (matchOp("\n") || matchOp(";")) {
            target.add(b);
            return;
        }
        syntaxError("Expected end of statement, got '" + token + "' in 'break' statement");
    }

    private void parseContinue(ArrayList<Statement> target) {
        Continue c = new Continue();
        if (matchOp("\n") || matchOp(";")) {
            target.add(c);
            return;
        }
        c.condition = parseCondition();
        if (matchOp("\n") || matchOp(";")) {
            target.add(c);
            return;
        }
        syntaxError("Expected end of statement, got '" + token + "' in 'continue' statement");
    }

    private boolean match(String s) {
        if (type == TokenType.IDENTIFIER && s.equals(token)) {
            read();
            return true;
        }
        return false;
    }

    private boolean matchOp(String s) {
        if (type == TokenType.OPERATOR && s.equals(token)) {
            if ("\n".equals(token)) {
                readSpaces();
            } else {
                read();
            }
            return true;
        }
        return false;
    }

    private void parseSwitch(ArrayList<Statement> target) {
        int switchIndent = lastIndent;
        Switch s = new Switch();
        s.expression = parseExpression();
        if (!matchOp("\n")) {
            syntaxError("Expected end of statement, got '" + token + "' in 'switch' statement");
        }
        ArrayList<Statement> statementList;
        while (true) {
            if (match("case")) {
                ArrayList<Expression> list = new ArrayList<>();
                while (true) {
                    Expression caseExpr = parseExpression();
                    list.add(caseExpr);
                    if (!matchOp(",")) {
                        break;
                    }
                    // optional new line
                    matchOp("\n");
                }
                if (!matchOp("\n")) {
                    syntaxError("Expected end of statement, got '" + token + "' in 'switch' statement");
                }
                s.cases.add(list);
                statementList = new ArrayList<Statement>();
                s.lists.add(statementList);
            } else if (match("else")) {
                if (!matchOp("\n")) {
                    syntaxError("Expected end of statement, got '" + token + "' in 'switch' statement");
                }
                statementList = new ArrayList<Statement>();
                s.elseList = statementList;
            } else {
                break;
            }
            while (true) {
                if (indent <= switchIndent) {
                    break;
                }
                parseStatement(statementList, switchIndent);
            }
            switchIndent = indent;
        }
        target.add(s);
    }

    private void parseIf(ArrayList<Statement> target) {
        int ifIndent = lastIndent;
        boolean sameLine;
        If ifStatement = new If();
        If topIfStatement = ifStatement;
        Expression condition = parseCondition();
        ifStatement.condition = condition;
        boolean elsePart = false;
        while (true) {
            if (matchOp("\n")) {
                sameLine = false;
            } else if (matchOp("{")) {
                sameLine = true;
            } else {
                syntaxError("Expected end of statement, got '" + token + "' in 'if' statement");
                sameLine = false;
            }
            ArrayList<Statement> list = new ArrayList<>();
            if (elsePart) {
                ifStatement.elseList = list;
            } else {
                ifStatement.thenList = list;
            }
            while (true) {
                if (sameLine) {
                    if (matchOp("}")) {
                        break;
                    }
                } else {
                    if (indent <= ifIndent) {
                        break;
                    }
                }
                parseStatement(list, ifIndent);
            }
            if (elsePart) {
                break;
            }
            if (indent < ifIndent) {
                break;
            }
            ifIndent = indent;
            if (match("elif")) {
                ifStatement.elif = true;
                If elseIf = new If();
                condition = parseCondition();
                elseIf.condition = condition;
                ifStatement.elseList = List.of(elseIf);
                ifStatement = elseIf;
            } else if (match("else")) {
                elsePart = true;
            } else {
                break;
            }
        }
        target.add(topIfStatement);
    }

    private void parseFor(ArrayList<Statement> target) {
        if (currentFunctionDefinition != null && currentFunctionDefinition.macro) {
            syntaxError("For loops in macros are currently not supported");
        }
        For forStatement = new For();
        int loopIndent = lastIndent;
        String variableName = readIdentifier();
        forStatement.variable = new Variable(variableName, DataType.UNKNOWN);
        if (!matchOp(":=")) {
            syntaxError("Expected ':=', got '" + token + "' in 'for' statement");
        }
        // Call call = new Call();
        Expression expr = parseExpressionPrimary();
        forStatement.generator = expr;
        boolean sameLine;
        if (matchOp("\n")) {
            sameLine = false;
        } else if (matchOp("{")) {
            sameLine = true;
        } else {
            syntaxError("Expected end of statement, got '"+token+"' in 'for' statement");
            sameLine = false;
        }
        while (true) {
            if (sameLine) {
                if (matchOp("}")) {
                    break;
                }
            } else {
                if (indent <= loopIndent) {
                    break;
                }
            }
            parseStatement(forStatement.list, loopIndent);
        }
        target.add(forStatement);
    }

    private void parseLoop(ArrayList<Statement> target) {
        int loopIndent = lastIndent;
        Loop loop = new Loop();
        if (type == TokenType.OPERATOR && ("\n".equals(token) || "{".equals(token))) {
            loop.condition = NumberValue.valueOf(1);
            loop.endless = true;
        } else {
            loop.condition = parseCondition();
        }
        boolean sameLine;
        if (matchOp("\n")) {
            sameLine = false;
        } else if (matchOp("{")) {
            loopIndent = -1;
            sameLine = true;
        } else {
            syntaxError("Expected end of statement, got '"+token+"' in 'while' statement");
            sameLine = false;
        }
        while (true) {
            if (sameLine) {
                if (matchOp("}")) {
                    break;
                }
            } else {
                if (indent <= loopIndent) {
                    break;
                }
            }
            parseStatement(loop.list, loopIndent);
        }
        // before the loop (we jump here from the end of the loop)
        target.add(new PhiBlock());
        target.add(loop);
        // loop condition doesn't match, and break statements
        target.add(new PhiBlock());
    }

    private Expression parseExpression(ArrayList<Statement> target) {
        try {
            return parseExpression();
        } catch (IllegalStateException e) {
            syntaxError(e.getMessage());
            return NumberValue.ZERO;
        }
    }

    private Expression parseCondition() {
        return parseExpression();
    }

    private Expression parseExpression() {
        return parseExpression(parseExpressionPrimary(), 1);
    }

    private Expression parseFunctionOnLiteral(Expression expr) {
        String f = readIdentifier();
        matchOp("(");
        matchOp("\n");
        Call call = new Call();
        call.on = expr;
        String m = "";
        return parseCall(expr.type(), m, f, call, true);
    }

    private Expression parseExpressionPrimary() {
        if (matchOp("-")) {
            Operation op = new Operation(null, "-", parseExpressionPrimary());
            return op;
        } else if (matchOp("+")) {
            return parseExpressionPrimary();
        } else if (matchOp("~")) {
            Operation op = new Operation(null, "~", parseExpressionPrimary());
            return op;
        } else if (match("not")) {
            Operation op = new Operation(null, "not", parseExpressionPrimary());
            return op;
        } else if (type == TokenType.INTEGER) {
            String t = token;
            String n = numberToken;
            read();
            long v = Long.parseLong(n);
            Expression expr = NumberValue.valueOf(t, v);
            if (matchOp(".")) {
                expr = parseFunctionOnLiteral(expr);
            }
            return expr;
        } else if (type == TokenType.HEX_INTEGER) {
            String t = token;
            String n = numberToken;
            read();
            long v = NumberValue.parseUnsignedHexLong(n.substring(2));
            Expression expr = new NumberValue(t, new Value.ValueInt(v), DataType.INT_TYPE, true);
            if (matchOp(".")) {
                expr = parseFunctionOnLiteral(expr);
            }
            return expr;
        } else if (type == TokenType.FLOAT) {
            String t = token;
            String n = numberToken;
            read();
            double v = Double.parseDouble(n);
            Expression expr = new NumberValue(t, new Value.ValueFloat(v), DataType.FLOAT_TYPE, false);
            if (matchOp(".")) {
                expr = parseFunctionOnLiteral(expr);
            }
            return expr;
        } else if (type == TokenType.RAW_STRING) {
            String n = token;
            read();
            Expression expr = StringLiteral.newStringLiteral(n, true);
            if (matchOp(".")) {
                expr = parseFunctionOnLiteral(expr);
            }
            return expr;
        } else if (type == TokenType.STRING) {
            String n = token;
            read();
            Expression expr = StringLiteral.newStringLiteral(n, false);
            if (matchOp(".")) {
                expr = parseFunctionOnLiteral(expr);
            }
            return expr;
        } else if (matchOp("&")) {
            Expression target = parseExpressionPrimary();
            target = new Borrow(target);
            return target;
        } else if (type == TokenType.IDENTIFIER) {
            String n = token;
            if ("null".equals(n)) {
                read();
                return new NullValue(null);
            }
            read();
            if (matchOp("(")) {
                matchOp("\n");
                Call call = new Call();
                Expression expr = parseCall(null, module, n, call, true);
                return parsePossibleDot(expr);
            }
            Variable var = new Variable(n, DataType.UNKNOWN);
            return parsePossibleDot(var);
        } else if (matchOp("(")) {
            matchOp("\n");
            Expression expr = parseExpression();
            if (!matchOp(")")) {
                syntaxError("Expected ')', got '" + token + "' in nested expression");
            }
            return parsePossibleDot(new Parentheses(expr));
        } else {
            syntaxError("Expected an expression, got '" + token + "'");
            return NumberValue.ZERO;
        }
    }

    private Expression parsePossibleDot(Expression v) {
        DataType vt = null;
        while (true) {
            boolean newlineAfterDot = false;
            if (matchOp(".")) {
                if (matchOp("\n")) {
                    newlineAfterDot = true;
                }
                String f;
                if (v instanceof Variable && type == TokenType.INTEGER) {
                    int index = Integer.parseInt(token);
                    read();
                    f = "" + index;
                } else {
                    f = readIdentifier();
                }
                if (matchOp("(")) {
                    matchOp("\n");
                    Call call = new Call();
                    call.on = v;
                    call.newlineAfterDot = newlineAfterDot;
                    v = parseCall(vt, module, f, call, true);
                } else {
                    DataType type = DataType.UNKNOWN;
                    v = new FieldAccess(v, f, false, type);
                    vt = v.type();
                }
            } else if (matchOp("[")) {
                Expression arrayIndex = parseExpression();
                if (matchOp("]")) {
                    v = new ArrayAccess(v, arrayIndex, true);
                } else if (matchOp("]!")) {
                    v = new ArrayAccess(v, arrayIndex, false);
                } else {
                    syntaxError("Expected ']', got '" + token + "' in array access");
                }
            } else {
                break;
            }
        }
        return v;
    }

    private String operatorToken() {
        if (type == TokenType.OPERATOR) {
            return token;
        } else if ("and".equals(token)) {
            return token;
        } else if ("or".equals(token)) {
            return token;
        } else if ("not".equals(token)) {
            return token;
        }
        return null;
    }

    private Expression parseExpression(Expression expr, int minPrecedence) {
        while (true) {
            String op = operatorToken();
            int prec = Operation.getPrecedence(op);
            if (token == null || prec < minPrecedence) {
                break;
            }
            read();
            boolean newlineAfterOperator = matchOp("\n");
            Expression right = parseExpressionPrimary();
            while (true) {
                String o2 = operatorToken();
                int p2 = Operation.getPrecedence(o2);
                if (o2 == null || p2 <= prec) {
                    break;
                }
                right = parseExpression(right, prec + (p2 > prec ? 1 : 0));
            }
            if (Operation.isComparison(op) && (expr.isComparison() || right.isComparison())) {
                syntaxError("Comparing a result of a comparison requires parenthesis");
            }
            Operation opExpr = new Operation(expr, op, right);
            opExpr.newlineAfterOperator = newlineAfterOperator;
            expr = opExpr;
        }
        return expr;
    }

    private FullName readIdentifierWithPossibleModule() {
        String name = readIdentifier();
        String module = "";
        if (matchOp(".")) {
            module = name;
            name = readIdentifier();
        }
        return new FullName(module, name);
    }

    private String readIdentifier() {
        if (type != TokenType.IDENTIFIER) {
            syntaxError("Expected an identifier, got '" + token + "'");
        }
        String name = token;
        read();
        return name;
    }

    private void readSpaces() {
        token = null;
        lastPos = pos;
        lastIndent = indent;
        indent = 0;
        while (true) {
            if (pos >= text.length()) {
                type = TokenType.END;
                return;
            }
            char c = text.charAt(pos);
            if (c == ' ') {
                pos++;
                indent++;
            } else {
                break;
            }
        }
        read();
        if ("\n".equals(token)/* && lastComment == null*/) {
            // empty line: pretend its the indentation of the previous line
            if (lastComment != null && lastComment.indent == -1) {
                lastComment.indent = indent;
            }
            if (indent > 0) {
                // if indent is 0, then it's top level (ends a function)
                indent = Integer.MAX_VALUE & ~3;
            }
        }
        if ((indent & 3) != 0) {
            syntaxError("Unexpected indentation: " + indent + " is not a factor of 4");
        }
    }

    private void read() {
        token = null;
        lastIndent = indent;
        lastPos = pos;
        while (true) {
            if (pos >= text.length()) {
                type = TokenType.END;
                return;
            }
            char c = text.charAt(pos);
            if (c == ' ') {
                if (startOfLine) {
                    indent++;
                }
                pos++;
            } else if (c == '\n') {
                lastIndent = indent;
                indent = 0;
                startOfLine = true;
                pos++;
                type = TokenType.OPERATOR;
                token = "\n";
                return;
            } else if (c == '#') {
                // comment
                pos++;
                startOfLine = false;
                c = text.charAt(pos);
                if (c == '#') {
                    // block comment
                    pos++;
                    int len = 2;
                    while (pos < text.length() && text.charAt(pos) == '#') {
                        pos++;
                        len++;
                    }
                    while (pos < text.length()) {
                        while (pos < text.length() && text.charAt(pos) != '#') {
                            pos++;
                        }
                        int l2 = 0;
                        while (pos < text.length() && text.charAt(pos) == '#') {
                            pos++;
                            l2++;
                        }
                        if (l2 == len) {
                            break;
                        }
                    }
                    // read until end of line
                    while (pos < text.length()) {
                        c = text.charAt(pos);
                        pos++;
                        if (c == '\n') {
                            break;
                        }
                    }
                    String comment = text.substring(lastPos, pos);
                    if (lastComment != null) {
                        lastComment.add(comment);
                    } else {
                        lastComment = new Comment(comment);
                    }
                } else {
                    // line comment
                    while (true) {
                        c = text.charAt(pos);
                        pos++;
                        if (c == '\n') {
                            break;
                        }
                    }
                    String comment = text.substring(lastPos, pos);
                    if (lastComment != null) {
                        lastComment.add(comment);
                    } else {
                        lastComment = new Comment(comment);
                    }
                }
                // if the comment is on a separate line
                type = TokenType.OPERATOR;
                token = "\n";
                return;
            } else {
                startOfLine = false;
                break;
            }
        }
        int start = pos;
        char c = text.charAt(pos);
        if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_') {
            pos++;
            c = text.charAt(pos);
            while ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_') {
                pos++;
                c = text.charAt(pos);
            }
            type = TokenType.IDENTIFIER;
            token = text.substring(start, pos);
            return;
        } else if (c >= '0' && c <= '9') {
            boolean floatingPoint = false;
            StringBuilder buff = new StringBuilder();
            buff.append((char) c);
            pos++;
            if (pos < text.length()) {
                c = text.charAt(pos);
                if (c == 'x') {
                    buff.append(c);
                    pos++;
                    c = text.charAt(pos);
                    while (true) {
                        if (c >= '0' && c <= '9' || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F') {
                            buff.append((char) c);
                        } else {
                            break;
                        }
                        pos++;
                        c = text.charAt(pos);
                    }
                    type = TokenType.HEX_INTEGER;
                    token = text.substring(start, pos);
                    numberToken = buff.toString();
                } else {
                    while (true) {
                        if (c >= '0' && c <= '9') {
                            buff.append((char) c);
                        } else if (c == '.' && text.charAt(pos + 1) >= '0' && text.charAt(pos + 1) <= '9') {
                            floatingPoint = true;
                            buff.append(c);
                        } else if (c == 'e') {
                            floatingPoint = true;
                            buff.append(c);
                            if (text.charAt(pos + 1) == '-') {
                                buff.append('-');
                                pos++;
                            }
                        } else if (c == '_') {
                            // ignore
                        } else {
                            break;
                        }
                        pos++;
                        c = text.charAt(pos);
                    }
                    type = floatingPoint ? TokenType.FLOAT : TokenType.INTEGER;
                    token = text.substring(start, pos);
                    numberToken = buff.toString();
                }
            } else {
                type = floatingPoint ? TokenType.FLOAT : TokenType.INTEGER;
                numberToken = buff.toString();
                token = text.substring(start, pos);
            }
        } else if (c == '\'') {
            pos++;
            boolean isAscii = true;
            StringBuilder buff = new StringBuilder();
            c = text.charAt(pos);
            while (true) {
                if (c == '\'') {
                    pos++;
                    break;
                } else if (c == '\\') {
                    pos++;
                    c = text.charAt(pos);
                    switch (c) {
                    case '\\':
                        buff.append(c);
                        break;
                    case 'n':
                        buff.append('\n');
                        break;
                    case 'r':
                        buff.append('\r');
                        break;
                    case 't':
                        buff.append('\t');
                        break;
                    case '\'':
                        buff.append('\'');
                        break;
                    case 'x': {
                        pos++;
                        if (pos + 2 >= text.length()) {
                            syntaxError("Expected '\\x00'");
                        }
                        String u = text.substring(pos, pos + 2);
                        pos += 1;
                        int x = Integer.parseInt(u, 16);
                        if (x > 127) {
                            isAscii = false;
                        }
                        buff.append((char) x);
                        break;
                    }
                    default:
                        syntaxError("Expected '\\n', '\\r', '\\t', '\\'', '\\\\', or '\\x'; got '" + c + "'");
                    }
                } else {
                    if (c > 127) {
                        isAscii = false;
                    }
                    buff.append((char) c);
                }
                pos++;
                if (pos >= text.length()) {
                    syntaxError("Unclosed string");
                }
                c = text.charAt(pos);
            }
            type = TokenType.STRING;
            if (isAscii) {
                token = buff.toString();
            } else {
                byte[] utf8 = new byte[buff.length()];
                for (int i = 0; i < buff.length(); i++) {
                    utf8[i] = (byte) (buff.charAt(i) & 0xff);
                }
                token = new String(utf8, StandardCharsets.UTF_8);
                byte[] u8b = token.getBytes(StandardCharsets.UTF_8);
                if (u8b.length != utf8.length) {
                    syntaxError("String literal is not normalized UTF-8");
                }
                for (int i = 0; i < buff.length(); i++) {
                    if (u8b[i] != utf8[i]) {
                        // the language doesn't need string literals to be valid UTF-8 sequences -
                        // this is a limitation of the current parser
                        syntaxError("String literal is not normalized UTF-8");
                    }
                }
            }
        } else if (c == '`') {
            pos++;
            int len = 1;
            while (text.charAt(pos) == '`') {
                pos++;
                len++;
            }
            int begin = pos;
            while (pos < text.length()) {
                while (pos < text.length() && text.charAt(pos) != '`') {
                    pos++;
                }
                int l2 = 0;
                while (pos < text.length() && text.charAt(pos) == '`') {
                    pos++;
                    l2++;
                }
                if (l2 == len) {
                    break;
                }
            }
            token = text.substring(begin, pos - len);
            type = TokenType.RAW_STRING;
            token = StringLiteral.unindentRawMultiLineString(token);
        } else if (c == '\t') {
            syntaxError("Tab characters are not supported sorry");
        } else if (c > ' ') {
            char first = c;
            pos++;
            type = TokenType.OPERATOR;
            c = text.charAt(pos);
            if (c == '=') {
                pos++;
            } else if (first == ']' && c == '!') {
                pos++;
            } else if (first == ':' && c == ':') {
                pos++;
            } else if (first == '.' && c == '.') {
                pos++;
            } else if (first == '<' && c == '>') {
                pos++;
            } else if (first == '>' && c == '>') {
                pos++;
                c = text.charAt(pos);
                if (c == '=') {
                    pos++;
                }
            } else if (first == '<' && c == '<') {
                pos++;
                c = text.charAt(pos);
                if (c == '=') {
                    pos++;
                }
            }
            token = text.substring(start, pos);
        } else {
            pos++;
            type = TokenType.OPERATOR;
            token = text.substring(start, pos);
        }
    }

    public String toString() {
        return text.substring(0, pos) + "[*]" + text.substring(pos);
    }

}
