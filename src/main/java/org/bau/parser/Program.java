package org.bau.parser;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;
import java.util.TreeSet;

import org.bau.parser.expr.Call;
import org.bau.parser.expr.Cast;
import org.bau.parser.expr.Expression;
import org.bau.parser.expr.LeftValue;
import org.bau.parser.expr.NullValue;
import org.bau.parser.expr.NumberValue;
import org.bau.parser.expr.StringLiteral;
import org.bau.parser.expr.Variable;
import org.bau.parser.stmt.Assignment;
import org.bau.parser.stmt.Catch;
import org.bau.parser.stmt.Comment;
import org.bau.parser.stmt.Free;
import org.bau.parser.stmt.If;
import org.bau.parser.stmt.Loop;
import org.bau.parser.stmt.Return;
import org.bau.parser.stmt.Statement;
import org.bau.parser.stmt.Throw;
import org.bau.parser.stmt.Statement.StatementResult;
import org.bau.runtime.Memory;
import org.bau.runtime.Value;
import org.bau.runtime.Value.ValueRef;
import org.bau.std.Std;

public class Program {

    private boolean useTmMalloc = false;
    private boolean traceRefCounts = false;

    // full name -> data type
    private LinkedHashMap<String, DataType> dataTypeMap = new LinkedHashMap<String, DataType>();

    // string value -> reference
    private HashMap<String, Long> stringConstants = new HashMap<>();

    // reference -> string literal with the value
    private TreeMap<Long, StringLiteral> stringConstantsMap = new TreeMap<>();

    // reference -> variable (that contains the value)
    private TreeMap<Long, Variable> arrayConstantsMap = new TreeMap<>();

    // global variables (or constants) in modules
    private LinkedHashMap<String, Variable> globalVariables = new LinkedHashMap<>();

    private int[] traitFunctionOffsets = new int[0];

    private TreeSet<String> includes = new TreeSet<>();
    private HashMap<String, FunctionDefinition> functionTemplates = new HashMap<>();
    private ArrayList<String> comments = new ArrayList<>();

    private File moduleRootPath;

    private int nextTempVariableIdGlobalScopeId;

    private Solver solver = new Solver();

    // key: module (empty string for unnamed); value: source file
    private HashMap<String, SourceFile> modules = new HashMap<>();

    private long ticksExecuted;

    // initialization statements from various modules
    // (eg. initialize a global seed for PRNG in a module)
    ArrayList<Statement> initList = new ArrayList<>();

    ArrayList<Statement> mainList = new ArrayList<>();

    HashSet<DataType> usedTypes = new HashSet<>();

    TreeMap<String, FunctionDefinition> functions = new TreeMap<String, FunctionDefinition>();

    List<Statement> autoClose;

    HashMap<String, FunctionDefinition> uncompiledFunctions = new HashMap<>();

    Map<String, String> originalModules;

    {
        // TODO move println to std
        FunctionDefinition f = new FunctionDefinition(new FullName("", "println"), 0);
        f.builtIn = true;
        f.varArgs = true;
        addFunction(f);
        Std.register(this);
    }

    public Program(Map<String, String> modules) {
        this.originalModules = modules;
        for (Entry<String, String> m : modules.entrySet()) {
            this.addSourceFile(m.getKey(), m.getValue());
        }
    }

    public Program(String moduleRootPath) {
        this.moduleRootPath = new File(moduleRootPath);
    }

    public FunctionDefinition getFunctionTemplate(DataType type, String module, String name) {
        String id = FunctionDefinition.getFunctionId(type, new FullName(module, name), 0);
        FunctionDefinition def = functionTemplates.get(id);
        if (def != null || type == null) {
            return def;
        }
        // generic T function
        DataType t2 = DataType.newUndefined(new FullName("", "T"));
        if (type.isArray()) {
            t2 = t2.arrayType();
        }
        id = FunctionDefinition.getFunctionId(t2, new FullName(module, name), 0);
        return functionTemplates.get(id);
    }

    public void addFunctionTemplate(DataType type, String module, String name, FunctionDefinition def) {
        String id = FunctionDefinition.getFunctionId(type, new FullName(module, name), 0);
        functionTemplates.put(id, def);
    }

    public int nextTempVariableIdGlobalScope() {
        return nextTempVariableIdGlobalScopeId++;
    }

    Solver getSolver() {
        return solver;
    }

    /**
     * Add a global variable or constant.
     *
     * @param var the variable
     */
    public void addGlobalVariable(Variable var) {
        String id = Variable.getGlobalVariableId(var.module(), var.name());
        globalVariables.put(id, var);
    }

    public Variable getGlobalVariable(String module, String name) {
        String id = Variable.getGlobalVariableId(module, name);
        return globalVariables.get(id);
    }

    public long addArrayConstant(Variable var) {
        long reference = 1000L + arrayConstantsMap.size();
        arrayConstantsMap.put(reference, var);
        return reference;
    }

    public StringLiteral getStringLiteral(String n) {
        Long reference = stringConstants.get(n);
        if (reference == null) {
            return null;
        }
        return stringConstantsMap.get(reference);
    }

    public long addStringConstant(String n, StringLiteral literal) {
        Long reference = stringConstants.get(n);
        if (reference == null) {
            reference = 1000L + stringConstants.size();
            stringConstants.put(n, reference);
            stringConstantsMap.put(reference, literal);
        }
        return reference;
    }

    public void removeFunction(FunctionDefinition old) {
        String id = old.getFunctionId();
        functions.remove(id);
    }

    public void addFunction(FunctionDefinition def) {
        if (def.macro) {
            // TODO now we add both a function and a template -
            // this is not needed
            addFunctionTemplate(def.callType, def.getFullName().module, def.getFullName().name, def);
        }
        String id = def.getFunctionId();
        if (functions.containsKey(id)) {
            throw new IllegalStateException("Function already exists: " + id);
        }
        functions.put(id, def);
        if (def.getFullName().name.equals("close") && def.callType != null && def.callType.isPointer()) {
            def.callType.autoClose = def;
        }
    }

    public FunctionDefinition getFunction(DataType type, String module, String name, int parameterCount) {
        FunctionDefinition def = getFunctionIfExists(type, module, name, parameterCount);
        if (def == null) {
            throw new IllegalArgumentException(name);
        }
        return def;
    }

    public void traceRefCounts() {
        this.traceRefCounts = true;
    }

    public void useTmMalloc() {
        this.useTmMalloc = true;
    }

    public Expression cast(Expression expr, boolean isNotNull, DataType target) {
        DataType source = expr.type();
        if (source != null && source.isNullable() && isNotNull) {
            source = source.notNullType();
        }
        if (target.isNullable()) {
            if (source == null || source.orNull() == null) {
                if (expr instanceof NullValue) {
                    return new NullValue(target);
                }
            } else if (source.orNull().equals(target)) {
                return expr;
            }
        }
        if (target.isTrait()) {
            for (FullName n : source.traitNames) {
                if (n.equals(target.getFullName())) {
                    // type has this trait
                    return new Cast(expr, target);
                }
            }
            if (source.isTrait()) {
                // trait may have other traits
                for (FullName n : source.getTraitDefinition().requiredTraitNames) {
                    if (n.equals(target.getFullName())) {
                        // type has this trait
                        return new Cast(expr, target);
                    }
                }
            }
        }
        if (source == null) {
            return expr;
        } else if (source.equals(target)) {
            return expr;
        } else if (source.isRange()) {
            if (!target.isArray()) {
                return expr;
            } else {
                source = DataType.INT_TYPE;
            }
        }
        // 'convertIntToString(int x) org.bau.String'
        String module = source.module();
        if (source.isNumber()) {
            // for numbers (int, float, etc) use org.bau.Std,
            Std.registerStd(module, this);
            module = "org.bau.Std";
            // for non-array number types assume int or float
            if (!source.isArray()) {
                if (source.isFloatingPoint()) {
                    if (source.sizeOf() != 8) {
                        source = DataType.FLOAT_TYPE;
                    }
                } else {
                    if (source.sizeOf() != 8) {
                        source = DataType.INT_TYPE;
                    }
                }
            }
        }
        String convertFunctionName = "convert" + source.getCamelCaseName() + "To" + target.getCamelCaseName();
        FunctionDefinition fromFunction = getFunctionIfExists(null, module, convertFunctionName, 1);
        if (fromFunction != null) {
            Call call = new Call();
            call.args.add(expr);
            call.def = fromFunction;
            return call;
        }
        fromFunction = getFunctionIfExists(null, target.module(), convertFunctionName, 1);
        if (fromFunction != null) {
            Call call = new Call();
            call.args.add(expr);
            call.def = fromFunction;
            return call;
        }
        // 'int toString() org.bau.String'
        String toFunctionName = "to" + target.getCamelCaseName();
        FunctionDefinition toFunction = getFunctionIfExists(source, target.module(), toFunctionName, 1);
        if (toFunction != null) {
            Call call = new Call();
            call.args.add(expr);
            call.def = toFunction;
            return call;
        }

        if (source.isFloatingPoint()) {
            if (!target.isFloatingPoint()) {
                return null;
            }
            if (target.sizeOf() >= source.sizeOf()) {
                return expr;
            }
            return null;
        } else if (source.isNumber()) {
            if (!target.isNumber()) {
                return null;
            }
            if (target.sizeOf() >= source.sizeOf() || target.isFloatingPoint()) {
                return expr;
            } else if (expr instanceof NumberValue) {
                NumberValue nv = (NumberValue) expr;
                Value v = expr.eval(null);
                if (v != null) {
                    long x = v.longValue();
                    long minValue = -(1L << (target.sizeOf() * 8 - 1));
                    long maxValue = (1L << (target.sizeOf() * 8 - 1)) - 1;
                    if (x >= minValue && x <= maxValue) {
                        // small value
                        return new NumberValue(v.toString(), v, target, nv.hex);
                    }
                }
            }
            return null;
        } else if (source.format().equals(target.format())) {
            // memory type is different
            return expr;
        } else if (source.isNullable() && target.orNull() == source) {
            return expr;
        }
        return null;
    }

    public FunctionDefinition getFunctionFuzzyMatch(DataType type, String module, String name,
            int expectedParameterCount) {
        for (int offset = 0; offset < 20; offset++) {
            // start with the expected count (eg. 5), and then:
            // 4, 6, 3, 7, 2, 8, 1, 9, 0, 10, 11, 12,...
            int parameterCount;
            if (offset == 0) {
                parameterCount = expectedParameterCount;
            } else {
                int o = (offset + 1) / 2;
                if (offset % 2 == 1) {
                    parameterCount = expectedParameterCount - o;
                } else {
                    parameterCount = expectedParameterCount + o;
                }
            }
            if (parameterCount < 0) {
                continue;
            }
            String id = FunctionDefinition.getFunctionId(type, new FullName(module, name), parameterCount);
            FunctionDefinition fd = functions.get(id);
            if (fd != null) {
                return fd;
            }
            id = FunctionDefinition.getFunctionId(type, new FullName(module, name), Integer.MAX_VALUE);
            FunctionDefinition result = functions.get(id);
            if (result == null && module != null && !module.isEmpty()) {
                // no method in this module - but the might be a global function
                result = getFunctionIfExists(type, "", name, parameterCount);
            }
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    public FunctionDefinition getFunctionIfExists(DataType type, FunctionDefinition calledFrom, String module, String name, int parameterCount) {
        FunctionDefinition def = getFunctionIfExists(type, module, name, parameterCount);
        if (def != null) {
            return def;
        }

        // try to call a "this." function (e.g. from within a function BigInt.add(), call BigInt.negate())
        if (type == null && calledFrom != null && calledFrom.callType != null) {
            // add the "this." parameter
            def = getFunctionIfExists(calledFrom.callType, module, name, 1 + parameterCount);
        }
        return def;
    }

    public FunctionDefinition getFunctionIfExists(DataType type, String module, String name, int parameterCount) {
        if ("println".equals(name)) {
            // TODO support varargs
            parameterCount = 0;
        }
        String id = FunctionDefinition.getFunctionId(type, new FullName(module, name), parameterCount);
        if (id == null) {
            return null;
        }
        FunctionDefinition fd = functions.get(id);
        if (fd != null) {
            return fd;
        }
        id = FunctionDefinition.getFunctionId(type, new FullName(module, name), Integer.MAX_VALUE);
        FunctionDefinition result = functions.get(id);
        if (result == null && (module != null && !module.isEmpty())) {
            // no method in this module - but the might be a global function
            result = getFunctionIfExists(type, "", name, parameterCount);
        }
        return result;
    }

    public DataType addType(DataType type) {
        if (dataTypeMap.containsKey(type.getFullName().getFullName())) {
            throw new IllegalStateException("Type already exists: " + type.getFullName().getFullName());
        }
        dataTypeMap.put(type.getFullName().getFullName(), type);
        if (!type.isArray()) {
        	dataTypeMap.put(type.arrayType().getFullName().getFullName(), type.arrayType());
        }
        return type;
    }

    public DataType getType(String module, String name) {
        Utils.assertTrue(module != null);
        String fullName = new FullName(module, name).getFullName();
        DataType t = dataTypeMap.get(fullName);
        if (t == null && module != null && !module.isEmpty()) {
            t = dataTypeMap.get(name);
        }
        return t;
    }

    private void resolveTypes() {
        ArrayList<DataType> list = new ArrayList<>(dataTypeMap.values());
        for (DataType t : list) {
            FunctionContext fc = new FunctionContext(this, new FullName(t.module(), ""));
            t.resolveTypes(fc);
        }
        for (FunctionDefinition def : functions.values()) {
            def.resolveTypes(this);
        }
        FunctionContext fc = new FunctionContext(this, new FullName("", "main"));
        fc.resolveTypes(initList);
        fc.resolveTypes(mainList);
    }

    public String toC() {
        resolveTypes();
        for (Statement s : initList) {
            s.used(this);
        }
        for (Statement s : mainList) {
            s.used(this);
        }
        ProgramContext context = new ProgramContext();
        StringBuilder buff = new StringBuilder();
        buff.append("#include <stdio.h>\n");
        buff.append("#include <stdlib.h>\n");
        buff.append("#include <stdarg.h>\n");
        buff.append("#include <stdint.h>\n");
        buff.append("#include <string.h>\n");
        for (FunctionDefinition def : functions.values()) {
            if (def.isUsed() && def.includes != null) {
                includes.addAll(def.includes);
            }
        }
        if (useTmMalloc) {
            includes.addAll(List.of(StandardLib.TM_MALLOC_INCLUDE.split("\n")));
        }
        for(String i : includes) {
            buff.append("#include " + i + "\n");
        }
        buff.append("/* builtin */\n");
        buff.append("static inline int _ctzll(uint64_t x) {\n");
        buff.append("#if defined(__GNUC__) || defined(__clang__)\n");
        buff.append("    return __builtin_ctzll(x);\n");
        buff.append("#else\n");
        buff.append("    if (!x) return 64; int c = 0; while (!(x & 1)) { x >>= 1; c++; } return c;\n");
        buff.append("#endif\n");
        buff.append("}\n");
        buff.append("static inline int _clzll(uint64_t x) {\n");
        buff.append("#if defined(__GNUC__) || defined(__clang__)\n");
        buff.append("    return __builtin_clzll(x);\n");
        buff.append("#else\n");
        buff.append("    if (!x) return 64; int c = 0; uint64_t m = (uint64_t)1 << 63; while (!(x & m)) { m >>= 1; c++; } return c;\n");
        buff.append("#endif\n");
        buff.append("}\n");
        if (useTmMalloc) {
            buff.append(StandardLib.TM_MALLOC);
            buff.append("#define _malloc(a)      tmmalloc(a)\n");
            buff.append("#define _free(a)        tmfree(a)\n");
        } else {
            buff.append("#define _malloc(a)      malloc(a)\n");
            buff.append("#define _free(a)        free(a)\n");
        }
        if (traceRefCounts) {
            buff.append("int __globalObjects = 0;\n");
            buff.append("int __refCountUpdates = 0;\n");
            buff.append("int __refCountStackUpdates = 0;\n");
            buff.append("#define REF_COUNT_INC       __refCountUpdates++\n");
            buff.append("#define REF_COUNT_STACK_INC __refCountStackUpdates++\n");
            buff.append("#define PRINT(...)          printf(__VA_ARGS__);\n");
            buff.append("#define _end()              {PRINT(\"refCountUpdates: %d, stack: %d\\n\", __refCountUpdates, __refCountStackUpdates); if(__globalObjects!=0)PRINT(\"################ MEMORY LEAK: %d ################\\n\", __globalObjects);}\n");
            buff.append("#define _traceMalloc(a)     PRINT(\"new %p line %d (%d)\\n\", a, __LINE__, ++__globalObjects);\n");
            buff.append("#define _traceFree(a)       PRINT(\"del %p line %d (%d)\\n\", a, __LINE__, --__globalObjects);\n");
        } else {
            buff.append("#define REF_COUNT_INC\n");
            buff.append("#define REF_COUNT_STACK_INC\n");
            buff.append("#define PRINT(...)\n");
            buff.append("#define _end()\n");
            buff.append("#define _traceMalloc(a)\n");
            buff.append("#define _traceFree(a)\n");
        }
        // note: __builtin_assume((a)->_refCount > 0) doesn't seem to have an effect
        buff.append("#define _incUse(a)            {REF_COUNT_INC; if(a && (a)->_refCount < INT32_MAX){PRINT(\"++  %p line %d, from %d\\n\", a, __LINE__, (a)?(a)->_refCount:0);if(a)(a)->_refCount++;}}\n");
        buff.append("#define _decUse(a, type)      {REF_COUNT_INC; if(a && (a)->_refCount < INT32_MAX){PRINT(\"--  %p line %d, from %d\\n\", a, __LINE__, (a)->_refCount);if((a)&&--((a)->_refCount) == 0)type##_free(a);}}\n");
        // buff.append("#define _decUse(a, type)      {REF_COUNT_INC; if(a && (a)->_refCount < INT32_MAX){PRINT(\"--  %p line %d, from %d\\n\", a, __LINE__, (a)->_refCount);if((a)&&(a)->_refCount < 0) PRINT(\"################ DOUBLE FREE ################\\n\"); if(--((a)->_refCount) == 0)type##_free(a);}}\n");
        buff.append("#define _incUseStack(a)       _incUse(a)\n");
        buff.append("#define _decUseStack(a, type) _decUse(a, type)\n");
        buff.append("#define _arrayLen(a) (a==0?0:*((int32_t*)a))\n");
        buff.append("int64_t arrayOutOfBounds(int64_t x, int64_t len) {\n"
                + "    fprintf(stdout, \"Array index %lld is out of bounds for the array length %lld\\n\", x, len);\n"
                + "    exit(1);\n"
                + "}\n");
        buff.append("typedef struct _ToBeFreed _ToBeFreed;\n"
                + "struct _ToBeFreed { void* obj; void (*free)(void*); };\n"
                + "#define FREE_STACK_MAX_RECURSION 2048\n"
                + "#define FREE_STACK_ARRAY_SIZE 1024\n"
                + "_ToBeFreed _toBeFreedStack[FREE_STACK_ARRAY_SIZE];\n"
                + "int _freeStackDraining = 0, _freeStackArrayPos = 0;\n"
                + "void _registerAndMaybeDrain(void* x, void (*free)(void*)) {\n"
                + "    if (_freeStackDraining < FREE_STACK_MAX_RECURSION || _freeStackArrayPos >= FREE_STACK_ARRAY_SIZE) {\n"
                + "        _freeStackDraining++; free(x); _freeStackDraining--; return; }\n"
                + "    _toBeFreedStack[_freeStackArrayPos].obj = x;\n"
                + "    _toBeFreedStack[_freeStackArrayPos].free = free;\n"
                + "    if (_freeStackDraining == FREE_STACK_MAX_RECURSION) {\n"
                + "        _freeStackDraining = FREE_STACK_MAX_RECURSION + 1;\n"
                + "        while(_freeStackArrayPos > 0) {\n"
                + "            _freeStackArrayPos--; void* n = _toBeFreedStack[_freeStackArrayPos].obj;\n"
                + "            void (*free)(void*) = _toBeFreedStack[_freeStackArrayPos].free;\n"
                + "            free(n);\n"
                + "        } _freeStackDraining = FREE_STACK_MAX_RECURSION; } }\n");
        boolean hasTraits = false;
        for (DataType t : dataTypeMap.values()) {
            if (isTypeUsed(t) && (!t.traitNames.isEmpty() || t.isTrait())) {
                hasTraits = true;
            }
        }
        if (hasTraits) {
            assignTraitSlots();
            buff.append("/* traits */\n");
            buff.append("int _traitFunctionOffsets[" + traitFunctionOffsets.length + "];\n");
            buff.append("typedef struct _typeMetaData _typeMetaData;\n");
            buff.append("typedef void (*_func)(void);\n");
            buff.append("struct _typeMetaData {\n");
            buff.append(Statement.indent("const char* typeName;\n"));
            buff.append(Statement.indent("void (*vtable[])();\n"));
            buff.append("};\n");
            for (DataType t : dataTypeMap.values()) {
                if (isTypeUsed(t) && !t.traitNames.isEmpty()) {
                    buff.append("static _typeMetaData *_typeMeta" + t.nameC() + ";\n");
                }
            }
        }
        StringBuilder traitsBuff = new StringBuilder();
        initTraits(traitsBuff);
        buff.append("/* types */\n");
        for (DataType t : dataTypeMap.values()) {
            if (t.enumValues != null) {
                continue;
            }
            if (isTypeUsed(t) && !t.isNumber()) {
                buff.append("typedef struct " + t.nameC() + " " + t.nameC() + ";\n");
                buff.append("struct ").append(t.nameC()).append(";\n");
            }
        }
        for (DataType t : dataTypeMap.values()) {
            if (t.enumValues != null) {
                continue;
            }
            if (!t.isNumber() && isTypeUsed(t)) {
                buff.append("struct ").append(t.nameC()).append(" {\n");
                if (t.isArray()) {
                    buff.append(Statement.indent("int32_t len;\n"));
                    buff.append(Statement.indent("int32_t _refCount;\n"));
                    buff.append(Statement.indent(t.baseType().toC() + "* data;\n"));
                } else {
                    if (!t.traitNames.isEmpty() || t.getTraitDefinition() != null) {
                        buff.append(Statement.indent("_typeMetaData* _type;\n"));
                    }
                    if (t.memoryType() == MemoryType.REF_COUNT) {
                        buff.append(Statement.indent("int32_t _refCount;\n"));
                    }
                    for (Variable f : t.fields) {
                        buff.append(Statement.indent(f.type().toC() + " " + f.nameC() + ";\n"));
                    }
                }
                buff.append("};\n");
                if (t.isArray()) {
                    buff.append(t.nameC() + "* " + t.nameC() + "_new(uint64_t len) {\n");
                    buff.append(Statement.indent("if (len < 0 || len >= (1L << 31)) arrayOutOfBounds(len, 1L << 31);\n"));
                    buff.append(Statement.indent(t.nameC() + "* result = _malloc(sizeof(" + t.nameC() + "));\n"));
                    buff.append(Statement.indent("_traceMalloc(result);\n"));
                    buff.append(Statement.indent("result->len = len;\n"));
                    buff.append(Statement.indent("result->data = _malloc(sizeof(" + t.baseType().toC() + ") * len);\n"));
                    buff.append(Statement.indent("memset(result->data, 0, sizeof(" + t.baseType().toC() + ") * len);\n"));
                    buff.append(Statement.indent("_traceMalloc(result->data);\n"));
                    buff.append(Statement.indent("result->_refCount = 1;\n"));
                    buff.append(Statement.indent("return result;\n"));
                    buff.append("}\n");
                } else if (t.isPointer()) {
                    buff.append(t.nameC() + "* " + t.nameC() + "_new() {\n");
                    buff.append(Statement.indent(t.nameC() + "* result = _malloc(sizeof(" + t.nameC() + "));\n"));
                    buff.append(Statement.indent("_traceMalloc(result);\n"));
                    if (t.memoryType() == MemoryType.OWNER || t.memoryType() == MemoryType.REF_COUNT) {
                        if (!t.traitNames.isEmpty()) {
                            buff.append(Statement.indent("result->_type = _typeMeta" + t.nameC() + ";\n"));
                        }
                    }
                    if (t.memoryType() == MemoryType.REF_COUNT) {
                        buff.append(Statement.indent("result->_refCount = 1;\n"));
                    }
                    buff.append(Statement.indent("return result;\n"));
                    buff.append("}\n");
                } else if (!t.isArray()) {
                    buff.append(t.nameC() + " " + t.nameC() + "_new() {\n");
                    buff.append(Statement.indent(t.nameC() + " result;\n"));
                    for (Variable f : t.fields) {
                        buff.append(Statement.indent("result." + f.assignmentC() + " = 0;\n"));
                    }
                    buff.append(Statement.indent("return result;\n"));
                    buff.append("}\n");
                }
            }
        }
        buff.append("/* exception types */\n");
        HashSet<String> exceptionStructs = new HashSet<>();
        for (FunctionDefinition def : functions.values()) {
            String s = def.getExceptionStruct();
            if (def.isUsed() && s != null && !exceptionStructs.contains(s)) {
                exceptionStructs.add(s);
                buff.append("typedef struct " + s + " " + s + ";\n");
                buff.append("struct ").append(s).append(" {\n");
                buff.append(Statement.indent(def.exceptionType.toC() + " exception;\n"));
                if (def.returnType != null) {
                    buff.append(Statement.indent(def.returnType.toC() + " result;\n"));
                }
                buff.append("};\n");
                buff.append(s + " ok" + s + "(");
                if (def.returnType != null) {
                    buff.append(def.returnType.toC() + " result");
                }
                buff.append(") {\n");
                buff.append(Statement.indent(s + " x;\n"));
                buff.append(Statement.indent("x.exception.exceptionType = -1;\n"));
                if (def.returnType != null) {
                    buff.append(Statement.indent("x.result = result;\n"));
                }
                buff.append(Statement.indent("return x;\n"));
                buff.append("}\n");
                buff.append(s + " exception" + s + "(");
                buff.append(def.exceptionType.toC() + " exception");
                buff.append(") {\n");
                buff.append(Statement.indent(s + " x;\n"));
                buff.append(Statement.indent("x.exception = exception;\n"));
                if (def.returnType != null) {
                    // no need
                    // buff.append(Statement.indent("x.result = 0;\n"));
                }
                buff.append(Statement.indent("return x;\n"));
                buff.append("}\n");
            }
        }
        buff.append("/* global */\n");
        buff.append("int __argc;\n");
        buff.append("char **__argv;\n");
        buff.append("/* functions */\n");
        for (FunctionDefinition def : functions.values()) {
            if (def.isUsed()) {
                def.borrowCheck();
                context.function = def;
                if (def.getCommentText() != null) {
                    buff.append(Comment.toC(def.getCommentText()));
                    buff.append("\n");
                }
                buff.append(def.declarationToC());
            }
        }
        // _free needs be after close
        for (DataType t : dataTypeMap.values()) {
            if (isTypeUsed(t)) {
                if (t.isArray() || t.needFree()) {
                    buff.append("void " + t.nameC() + "_free(" + t.nameC() + "* x);\n");
                    if (t.isCopyType() && !t.isArray()) {
                        buff.append("void " + t.nameC() + "_copy(" + t.nameC() + "* x);\n");
                    }
                }
            }
        }
        for (DataType t : dataTypeMap.values()) {
            if (isTypeUsed(t)) {
                if (t.isArray() || t.needFree()) {
                    buff.append("void " + t.nameC() + "_free_0(" + t.nameC() + "* x) {\n");
                    if (t.isArray()) {
                        if (t.baseType().needIncDec()) {
                            if (t.baseType().memoryType() == MemoryType.REF_COUNT) {
                                buff.append(Statement.indent("for (int i = 0; i < _arrayLen(x); i++) " + Free.DEC_USE + "(x->data[i], " + t.baseType().nameC() + ");\n"));
                            } else {
                                buff.append(Statement.indent("for (int i = 0; i < _arrayLen(x); i++) " + t.baseType().nameC() + "_free(x->data[i]);\n"));
                            }
                        } else if (t.baseType().needFree()) {
                            buff.append(Statement.indent("for (int i = 0; i < _arrayLen(x); i++) " + t.baseType().nameC() + "_free(&(x->data[i]));\n"));
                        }
                        buff.append(Statement.indent("_free(x->data); _traceFree(x->data);\n"));
                        buff.append(Statement.indent("_free(x); _traceFree(x);\n"));
                        buff.append("}\n");
                    } else {
                        for (Variable f : t.fields) {
                            if (f.type().needIncDec()) {
                                if (f.type().memoryType() == MemoryType.REF_COUNT) {
                                    buff.append(Statement.indent(Free.DEC_USE + "(x->" + f.nameC() + ", " + f.type().nameC() + ");\n"));
                                } else {
                                    buff.append(Statement.indent("if (x->" + f.nameC() + ") " + f.type().nameC() + "_free(x->" + f.nameC() + ");\n"));
                                }
                            } else if (f.type().needFree()) {
                                if (f.type().isCopyType()) {
                                    buff.append(Statement.indent(f.type().nameC() + "_free(&x->" + f.nameC() + ");\n"));
                                } else {
                                    buff.append(Statement.indent("if (x->" + f.nameC() + ") " + f.type().nameC() + "_free(x->" + f.nameC() + ");\n"));
                                }
                            }
                        }
                        if (t.autoClose != null) {
                            buff.append(Statement.indent(t.nameC() + "_" + FullName.esc("close") + "_1(x);\n"));
                            buff.append(Statement.indent("if (x->_refCount) { fprintf(stdout, \"Object re-referenced in the close method\"); exit(1); }\n"));
                        }
                        if (t.needIncDec()) {
                            // structs don't need free
                            buff.append(Statement.indent("_free(x); _traceFree(x);\n"));
                        }
                        buff.append("}\n");
                    }
                    buff.append("void " + t.nameC() + "_free(" + t.nameC() + "* x) {\n");
                    if (t.memoryType() == MemoryType.OWNER) {
                        buff.append(Statement.indent("if (x == NULL) return;\n"));
                    }
                    buff.append(Statement.indent("_registerAndMaybeDrain(x, (void(*)(void*))" + t.nameC() + "_free_0);\n"));
                    buff.append("}\n");
                    if (t.isCopyType() && !t.isArray()) {
                        buff.append("void " + t.nameC() + "_copy(" + t.nameC() + "* x) {\n");
                        for (Variable f : t.fields) {
                            if (f.type().needIncDec()) {
                                if (f.type().memoryType() == MemoryType.REF_COUNT) {
                                    buff.append(Statement.indent(Free.INC_USE + "(x->" + f.nameC() + ");\n"));
                                } else {
                                    buff.append(Statement.indent("if (x->" + f.nameC() + ") " + f.type().nameC() + "_copy(x->" + f.nameC() + ");\n"));
                                }
                            } else if (f.type().needFree()) {
                                buff.append(Statement.indent("if (x->" + f.nameC() + ") " + f.type().nameC() + "_copy(x->" + f.nameC() + ");\n"));
                            }
                        }
                        buff.append("}\n");
                    }
                }
            }
        }
        boolean hasStringConstants = false;
        for (long id: stringConstantsMap.keySet()) {
            if (stringConstantsMap.get(id).isUsed()) {
                hasStringConstants = true;
                break;
            }
        }
        if (hasStringConstants) {
            buff.append(FullName.esc("i8") + "_array* str_const(char* data, uint32_t len) {\n");
            buff.append(Statement.indent(FullName.esc("i8") + "_array* result = _malloc(sizeof(" + FullName.esc("i8") + "_array));\n"));
            buff.append(Statement.indent("result->len = len;\n"));
            // 0 means do not free the memory (it looks like it's already free)
            buff.append(Statement.indent("result->_refCount = INT32_MAX;\n"));
            // copy the string, so that the content can be changed
            // (there is no way to prevent that currently)
            buff.append(Statement.indent("result->data = _malloc(sizeof(char) * len);\n"));
            buff.append(Statement.indent("memcpy(result->data, data, sizeof(char) * len);\n"));
            buff.append(Statement.indent("return result;\n"));
            buff.append("}\n");
            for (long id: stringConstantsMap.keySet()) {
                if (stringConstantsMap.get(id).isUsed()) {
                    buff.append(FullName.esc("i8") + "_array* string_" + id + ";\n");
                }
            }
        }
        if (!arrayConstantsMap.isEmpty()) {
            buff.append(FullName.esc("int") + "_array* int_array_const(int64_t* data, uint32_t len) {\n");
            buff.append(Statement.indent(FullName.esc("int") + "_array* result = _malloc(sizeof(" + FullName.esc("int") + "_array));\n"));
            buff.append(Statement.indent("result->len = len;\n"));
            // 0 means do not free the memory (it looks like it's already free)
            buff.append(Statement.indent("result->_refCount = INT32_MAX;\n"));
            buff.append(Statement.indent("result->data = (int64_t*) data;\n"));
            buff.append(Statement.indent("return result;\n"));
            buff.append("}\n");
            for (long id: arrayConstantsMap.keySet()) {
                buff.append(FullName.esc("int") + "_array* array_" + id + ";\n");
            }
        }
        for (Variable var : globalVariables.values()) {
            if (var.isUsed()) {
                buff.append(var.declarationToC() + ";\n");
            }
        }
        for (FunctionDefinition def : functions.values()) {
            if (def.isUsed()) {
                context.nextFunction();
                context.function = def;
                def.optimize(context);
                buff.append(def.toC(context));
            }
        }
        if (hasTraits) {
            buff.append(traitsBuff);
        }
        buff.append("void _main();\n");
        buff.append("int main(int _argc, char *_argv[]) {\n");
        if (useTmMalloc) {
            buff.append(Statement.indent("tmmalloc_init();\n"));
        }
        if (hasTraits) {
            buff.append(Statement.indent("_traitInit();\n"));
        }
        buff.append(Statement.indent("__argc = _argc;\n"));
        buff.append(Statement.indent("__argv = _argv;\n"));
        for (long id: stringConstantsMap.keySet()) {
            StringLiteral literal = stringConstantsMap.get(id);
            if (literal.isUsed()) {
                String s = literal.value;
                byte[] data = s.getBytes(StandardCharsets.UTF_8);
                buff.append(Statement.indent("string_" + id + " = str_const(\"" + StringLiteral.escape(s, true) + "\", " + data.length + ");\n"));
            }
        }
        for (long id : arrayConstantsMap.keySet()) {
            Variable var = arrayConstantsMap.get(id);
            if (var.type().baseType() != DataType.INT_TYPE) {
                throw new IllegalStateException("Only integer array constants are supported currently");
            }
            Value data = var.constantValue();
            StringBuilder buff2 = new StringBuilder();
            for (int i = 0; i < data.len().intValue(); i++) {
                if (i > 0) {
                    buff2.append(", ");
                }
                buff2.append(data.get(i).toString());
            }
            buff.append(Statement.indent("int64_t array_const_" + id + "[] = {" + buff2.toString() + "};\n"));
            buff.append(Statement.indent(
                    "array_" + id + " = int_array_const(array_const_" + id + ", " + data.len().intValue() + ");\n"));
        }
        buff.append(Statement.indent("_main();\n"));
        buff.append(Statement.indent("return 0;\n"));
        buff.append("}\n");
        buff.append("void _main() {\n");
        context.nextFunction();
        FunctionDefinition main = new FunctionDefinition(new FullName("", "main"), 0);
        main.list = mainList;
        main.borrowCheck();
        StringBuilder buff2 = new StringBuilder();
        for (Statement s : initList) {
            s.optimize(context);
        }
        for (Statement s : mainList) {
            s.optimize(context);
        }
        if (!initList.isEmpty()) {
            StringBuilder buff3 = new StringBuilder();
            for (Statement s : initList) {
                buff3.append(s.toC());
            }
            buff2.append(Statement.indent(buff3.toString()));
        }
        int catchCount = Program.catchCount(mainList);
        for (int i = 0; i < catchCount; i++) {
            buff2.append(Statement.indent("do { do {\n"));
        }
        for (Statement s : mainList) {
            buff2.append(Statement.indent(s.toC()));
        }
        if (!context.declareList.isEmpty()) {
            for (String s : context.declareList) {
                buff.append(Statement.indent(s + "\n"));
            }
        }
        buff.append(buff2.toString());
        if (autoClose != null) {
            for (Statement s : autoClose) {
                s.optimize(context);
            }
            for (Statement s : autoClose) {
                buff.append(Statement.indent(s.toC()));
            }
        }
        // free contants (to avoid memory leaks)
        for (Statement s : initList) {
            if (s instanceof Assignment) {
                LeftValue lv = ((Assignment) s).leftValue;
                if (lv instanceof Variable) {
                    if (lv.type().needIncDec() || lv.type().needFree()) {
                        Free free = new Free((Variable) lv);
                        buff.append(Statement.indent(free.toC()));
                    }
                }
            }
        }
        buff.append(Statement.indent("_end();\n"));
        if (context.needToCatch != null) {
            throw new IllegalStateException("Possible exception is not caught at " + buff.toString());
        }
        buff.append("}\n");
        if (!comments.isEmpty()) {
            buff.append("/*\n");
            StringBuffer commentBuff = new StringBuffer();
            for (int i = 0; i < comments.size(); i += 2) {
                String object = comments.get(i);
                String comment = comments.get(i + 1);
                commentBuff.append("\n");
                commentBuff.append(object);
                commentBuff.append("\n");
                commentBuff.append(comment);
                commentBuff.append("\n");
            }
            buff.append(commentBuff.toString().replace("*/", "* /"));
            buff.append("\n*/\n");
        }
        return buff.toString();
    }

    private void initTraits(StringBuilder buff) {
        buff.append("/* traits */\n");
        buff.append("void _traitInit() {\n");
        for (int i = 0; i < traitFunctionOffsets.length; i++) {
            buff.append(Statement.indent("_traitFunctionOffsets[" + i + "] = " + traitFunctionOffsets[i] + ";\n"));
        }
        for (DataType t : dataTypeMap.values()) {
            if (isTypeUsed(t) && !t.traitNames.isEmpty()) {
                ArrayList<FunctionDefinition> traitFunctions = new ArrayList<>();
                for (FullName tr : t.traitNames) {
                    Trait trait = dataTypeMap.get(tr.getFullName()).getTraitDefinition();
                    for (FunctionDefinition def : trait.functions) {
                        traitFunctions.add(def);
                    }
                }
                for (FunctionDefinition tf : traitFunctions) {
                    FunctionDefinition f2 = getFunctionIfExists(t, t.module(), tf.getFullName().name, tf.parameters.size());
                    if (f2 != null) {
                        f2.traitFunctionId = tf.traitFunctionId;
                    } else {
                        f2 = getFunctionIfExists(tf.callType, t.module(), tf.getFullName().name, tf.parameters.size());
                        if (f2 == null) {
                            throw new IllegalStateException("Missing function: " + t.name() + "." + tf.getFullName().name +
                                    " or alternatively " + tf.callType.name() + "." + t.name());
                        }
                    }
                }
                Collections.sort(traitFunctions, new Comparator<FunctionDefinition>() {

                    @Override
                    public int compare(FunctionDefinition o1, FunctionDefinition o2) {
                        if (o1 == o2) {
                            return 0;
                        }
                        DataType t1 = o1.callType;
                        DataType t2 = o2.callType;
                        int result = Integer.compare(t1.getTraitSlot(), t2.getTraitSlot());
                        if (result != 0) {
                            return result;
                        }
                        result = Integer.compare(o1.traitFunctionId, o2.traitFunctionId);
                        if (result != 0) {
                            return result;
                        }
                        if (o1.toString().equals(o2.toString())) {
                            return 0;
                        }
                        throw new IllegalStateException("Same function id for different functions:\n" +
                                o1.format() + "\n" +
                                o2.format());
                    }

                });
                String name = "_typeMeta" + t.nameC();
                int maxFunctionId = 0;
                for (FunctionDefinition tf : traitFunctions) {
                    maxFunctionId = Math.max(maxFunctionId, tf.callType.getTraitDefinition().getFunctionOffset());
                    maxFunctionId++;
                }
                buff.append(Statement.indent(name + " = malloc(sizeof(_typeMetaData) + " + maxFunctionId + " * sizeof(void(*)(void)));\n"));
                buff.append(Statement.indent(name + "->typeName = \"" + t.name() + "\";\n"));
                int i = 0;
                for (FunctionDefinition tf : traitFunctions) {
                    FunctionDefinition f2 = getFunctionIfExists(t, t.module(), tf.getFullName().name, tf.parameters.size());
                    String n;
                    if (f2 == null) {
                        f2 = getFunctionIfExists(tf.callType, t.module(), tf.getFullName().name, tf.parameters.size());
                        if (f2 == null || (f2.list.isEmpty() && f2.returnType != null)) {
                            throw new IllegalStateException("Function not found: " + t.name() + " or " + tf.callType + " " + tf.getFullName().name);
                        }
                        n = "(void (*)())" + f2.functionNameC() + "_default";
                        // n = "NULL";
                    } else {
                        n = "(void (*)())" + f2.functionNameC();
                    }
                    f2.used(this);
                    i = Math.max(i, tf.callType.getTraitDefinition().getFunctionOffset());
                    buff.append(Statement.indent(name + "->vtable[" + i + "] = " + n + ";\n"));
                    tf.traitFunctionId = i;
                    if (f2 != null) {
                        f2.traitFunctionId = i;
                    }
                    i++;
                }
            }
        }
        buff.append("}\n");
    }

    private boolean isTypeUsed(DataType type) {
        return usedTypes.contains(type);
    }

    private void assignTraitSlots() {
        HashSet<DataType> traitsWithFunctions = new HashSet<>();
        HashSet<DataType> typesWithTraitFunctions = new HashSet<>();
        for (DataType t : dataTypeMap.values()) {
            if (t.isTrait()) {
                t.used(this);
            }
            if (isTypeUsed(t) && !t.traitNames.isEmpty()) {
                for (DataType trait : t.traitTypes) {
                    if (isTypeUsed(trait) && !trait.getTraitDefinition().functions.isEmpty()) {
                        typesWithTraitFunctions.add(t);
                        traitsWithFunctions.add(trait);
                    }
                }
            }
        }
        ArrayList<DataType> traitList = new ArrayList<>(traitsWithFunctions);
        Collections.sort(traitList, new Comparator<DataType>() {
            @Override
            public int compare(DataType o1, DataType o2) {
                int result = Integer.compare(
                        o1.implementingTypes.size(),
                        o2.implementingTypes.size());
                if (result != 0) {
                    return result;
                }
                return o1.format().compareTo(o2.format());
            }
        });
        // this takes O(n^3) time,
        // which might be too slow if there are many traits and types
        ArrayList<Integer> maxFunctionCountForSlot = new ArrayList<>();
        for (DataType trait : traitList) {
            BitSet usedSlots = new BitSet();
            for (DataType t : trait.implementingTypes) {
                for (DataType t2 : t.traitTypes) {
                    if (t2.getTraitSlot() < 0) {
                        continue;
                    }
                    if (t2 == trait) {
                        continue;
                    }
                    usedSlots.set(t2.getTraitSlot());
                }
            }
            int i = 0;
            while (usedSlots.get(i)) {
                i++;
            }
            trait.getTraitDefinition().setSlot(i);
            while (i >= maxFunctionCountForSlot.size()) {
                maxFunctionCountForSlot.add(0);
            }
            int max = maxFunctionCountForSlot.get(i);
            max = Math.max(max, trait.getTraitDefinition().functions.size());
            maxFunctionCountForSlot.set(i, max);
            trait.getTraitDefinition().setSlot(i);
        }
        traitFunctionOffsets = new int[maxFunctionCountForSlot.size()];
        int next = 0;
        for (int i = 1; i < traitFunctionOffsets.length; i++) {
            next += maxFunctionCountForSlot.get(i);
            traitFunctionOffsets[i] = next;
        }
        for (DataType trait : traitList) {
            int offset = traitFunctionOffsets[trait.getTraitSlot()];
            trait.getTraitDefinition().setFunctionOffset(offset);
        }
    }

    public String toMarkdown() {
        // TODO json output, and then convert that to markdown
        if (comments.isEmpty()) {
            return null;
        }
        /*

        ### Type `List(T)`
        A list of entries.

        #### `List(T) add(x T)`
        Add an entry to the list.

        #### `test()`
        Testing.

         */

        StringBuffer buff = new StringBuffer();
        for (int i = 0; i < comments.size(); i += 2) {
            String object = comments.get(i);
            String comment = comments.get(i + 1);
            buff.append("\n");
            if (object.startsWith("type")) {
                buff.append("### " + object);
            } else {
                buff.append("#### " + object);
            }
            buff.append("\n");
            buff.append(comment);
            buff.append("\n");
        }
        return buff.toString();
    }

    public String run() {
        return run(Long.MAX_VALUE);
    }

    public String run(long maxTicks) {
        Memory m = new Memory();
        if (maxTicks != Long.MAX_VALUE) {
            m.evaluateOnlyConstExpr(false, maxTicks);
        }
        for (Entry<String, FunctionDefinition> e : functions.entrySet()) {
            m.addFunction(e.getKey(), e.getValue());
        }
        for (Entry<Long, StringLiteral> e : stringConstantsMap.entrySet()) {
            byte[] bytes = e.getValue().value.getBytes(StandardCharsets.UTF_8);
            Value v = new Value.ValueI8Array(bytes);
            m.setConstant(e.getKey(), v);
        }
        for (Entry<String, Variable> e : globalVariables.entrySet()) {
            m.setGlobal(e.getValue().name(), e.getValue().type().getZeroValue());
        }
        ArrayList<Statement> l2 = new ArrayList<>();
        l2.addAll(initList);
        l2.addAll(mainList);
        l2.addAll(autoClose);
        try {
            runSequence(m, l2);
        } catch (Exception e) {
            e.printStackTrace(System.out);
        }
        this.ticksExecuted = m.getTicksExecuted();
        String output = m.getOutput();
        if (ticksExecuted >= maxTicks) {
            output += "\n(Program stopped after " + ticksExecuted + " ticks)";
        }
        return output;
    }

    public long getTicksExecuted() {
        return ticksExecuted;
    }

    public void addImport(String targetModule, String modulePath, String moduleAlias, ArrayList<String> symbolList) {
        getSourceFile(targetModule).addImport(modulePath, moduleAlias, symbolList);
    }

    public String getModulePathForSymbol(String targetModule, String symbol) {
        return getSourceFile(targetModule).getModulePathForSymbol(symbol);
    }

    public String getModulePath(String module, String moduleAlias) {
        return getSourceFile(module).getModulePath(moduleAlias);
    }

    public void addIncludeC(String file) {
        includes.add(file);
    }

    public void addComment(String object, String comment) {
        if (comment != null) {
            comments.add(object);
            comments.add(comment);
        }
    }

    public String readModule(String name) {
        SourceFile m = modules.get(name);
        if (m != null) {
            return m.getSourceCode();
        }
        String fileName = name.replace('.', '/') + ".bau";
        InputStream in = getClass().getResourceAsStream("/" + fileName);
        if (in != null) {
            return readFromInputStream(in);
        }
        if (moduleRootPath != null) {
            File file = new File(moduleRootPath, fileName);
            if (file.exists()) {
                try (FileInputStream f = new FileInputStream(file)) {
                    return readFromInputStream(f);
                } catch (IOException e) {
                    throw new RuntimeException("Failed reading from input stream: " + e);
                }
            }
        }
        File file = new File(fileName);
        if (file.exists()) {
            try (FileInputStream f = new FileInputStream(file)) {
                return readFromInputStream(f);
            } catch (IOException e) {
                throw new RuntimeException("Failed reading from input stream: " + e);
            }
        }
        return null;
    }

    public static String readFromInputStream(InputStream in) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[1024];
        try {
            while (true) {
                int n = in.read(data);
                if (n < 0) {
                    break;
                }
                buffer.write(data, 0, n);
            }
            in.close();
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed reading from input stream: " + e);
        }
    }

    public static int catchCount(List<Statement> list) {
        int count = 0;
        for (Statement s : list) {
            if (s instanceof Catch) {
                count++;
            }
        }
        return count;
    }

    public static boolean hasReturn(List<Statement> list) {
        for (Statement s : list) {
            if (s instanceof Return) {
                return true;
            }
        }
        return false;
    }

    public static StatementResult runSequence(Memory m, List<Statement> list) {
        return runSequence(m, list, -1);
    }

    public static boolean doesReturn(List<Statement> list) {
        boolean doesReturn = false;
        for (Statement s : list) {
            if (s instanceof Return) {
                doesReturn = true;
                break;
            } else if (s instanceof Throw) {
                doesReturn = true;
                break;
            } else if (s instanceof If) {
                If ifStatement = (If) s;
                if (doesReturn(ifStatement.thenList)) {
                    doesReturn = true;
                    break;
                }
                if (ifStatement.elseList != null) {
                    if (doesReturn(ifStatement.elseList)) {
                        doesReturn = true;
                        break;
                    }
                }
            } else if (s instanceof Loop) {
                Loop whileStatement = (Loop) s;
                if (doesReturn(whileStatement.list)) {
                    doesReturn = true;
                    break;
                }
            }
        }
        return doesReturn;
    }

    public static StatementResult runSequence(Memory m, List<Statement> list, int continuePoint) {
        for (int i = 0; i < list.size(); i++) {
            Statement s = list.get(i);
            StatementResult n = s.run(m);
            if (m.tick()) {
                return StatementResult.TIMEOUT;
            }
            if (n == StatementResult.OK) {
                // ok
            } else if (n == StatementResult.TIMEOUT) {
                return n;
            } else if (n == StatementResult.BREAK) {
                return n;
            } else if (n == StatementResult.CONTINUE) {
                if (continuePoint == -1) {
                    return n;
                } else {
                    i = continuePoint - 1;
                }
            } else if (n == StatementResult.RETURN) {
                return n;
            } else if (n == StatementResult.THROW) {
                i++;
                for (; i < list.size(); i++) {
                    s = list.get(i);
                    if (s instanceof Catch) {
                        i--;
                        break;
                    }
                }
                if (i == list.size()) {
                    return StatementResult.THROW;
                }
            } else if (n == StatementResult.PANIC) {
                return n;
            } else if (n == null) {
                return null;
            }
        }
        return StatementResult.OK;
    }

    /**
     * Collect the set of types where owned variables or fields are freed. This is
     * to ensure borrowing is only allowed if a function doesn't free fields of this
     * type.
     *
     * @param list
     * @param set
     */
    public static void collectTypes(List<Statement> list, HashSet<DataType> set, MemoryType memoryType) {
        for (int i = 0; list != null && i < list.size(); i++) {
            Statement s = list.get(i);
            s.collectTypes(set, memoryType);
        }
    }

    Value evalConstants(Expression expr) {
        Memory memory = new Memory();
        memory.addFunction(null, null);
        memory.evaluateOnlyConstExpr(true, 1_000_000);
        Value result = expr.eval(memory);
        uncompiledFunctions.putAll(memory.getUncompiledFunctions());
        if (result instanceof ValueRef) {
            // e.g. arrays
            result = memory.getHeap(result.get().longValue());
        }
        return result;
    }

    public List<FunctionDefinition> getFunctions() {
        return new ArrayList<>(functions.values());
    }

    public FunctionDefinition getFunctionById(String functionId) {
        return functions.get(functionId);
    }

    public SourceFile addSourceFile(String module, String sourceCode) {
        SourceFile f = modules.get(module);
        if (f == null) {
            int id = modules.size();
            f = new SourceFile(id, module, sourceCode);
            modules.put(module, f);
        }
        return f;
    }

    public String formatModule(String module) {
        SourceFile f = modules.get(module);
        return f.formatSource();
    }

    public SourceFile getSourceFile(String module) {
        return modules.get(module);
    }

    public String format() {
        StringBuilder buff = new StringBuilder();
        for (Statement s : initList) {
            buff.append(s.format(0));
        }
        for (Statement s : mainList) {
            buff.append(s.format(0));
        }
        return buff.toString();
    }

    public String getHover(String module, int line, int character, boolean html) {
        String result;
        // module = "module: " + module + " line: " + line + " character: " + character + "\n";
        SourceFile f = getSourceFile(module);
        if (f == null) {
            return "(module " + module + " not found)";
        }
        int location = f.getLocation(line, character);
        Object obj = f.getLocation(location);
        if (obj == null) {
            return null;
        }
        if (obj instanceof DataType) {
            DataType type = (DataType) obj;
            result = "Type **" + type.format() + "**\n";
            // result = "<div style=\"font-family:Sans-Serif\"> Type is **" + type.format() + "** </div>\n";
        } else if (obj instanceof FunctionDefinition) {
            FunctionDefinition def = (FunctionDefinition) obj;
            result = "Function **" + def.toHeaderString().trim() + "**\n";
        } else if (obj instanceof Import) {
            Import def = (Import) obj;
            result = "Import **" + def.formatSource() + "**\n";

        } else {
            result = null;
        }
        // result += " location " + location + " line " + line + " char " + character + " locations " + f.getLocations();
        return result;
    }

    public void setLocation(String module, int location, Object obj) {
        getSourceFile(module).setLocation(location, obj);
    }

    public void syntaxError(String module, int location, String message) {
        getSourceFile(module).syntaxError(location, message);
    }

    public Program checkErrors() {
        for (SourceFile f : modules.values()) {
            String errors = f.getErrors();
            if (errors != null) {
                throw new IllegalStateException(errors);
            }
        }
        return this;
    }

    Map<String, String> getOriginalModules() {
        return originalModules;
    }

}
