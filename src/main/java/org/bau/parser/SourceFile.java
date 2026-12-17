package org.bau.parser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map.Entry;
import java.util.TreeMap;
import java.util.TreeSet;

import org.bau.parser.expr.Variable;
import org.bau.parser.stmt.Comment;
import org.bau.parser.stmt.EmptyLine;

// context for formatting and for line numbers
public class SourceFile {

    private static final int MAX_ERRORS = 50;
    private final int fileId;
    private final String module;
    private String sourceCode;

    // map from module identifier to full module name
    private HashMap<String, String> imports = new HashMap<>();
    // map from type / method / constant identifier to module identifier
    private HashMap<String, String> importedSymbols = new HashMap<>();
    private TreeMap<Integer, Section> sections = new TreeMap<>();
    private TreeMap<Integer, Object> elements = new TreeMap<>();
    private TreeMap<Integer, String> errors = new TreeMap<>();
    private TreeMap<String, FunctionDefinition> functions = new TreeMap<>();
    private TreeMap<String, DataType> dataTypes = new TreeMap<>();
    // includes from C "native" calls
    private TreeSet<String> includes = new TreeSet<>();
    private boolean imported;
    private int errorCount;
    private Comment headerComment;
    private ArrayList<String> importedModules = new ArrayList<>();
    private ArrayList<Import> importStatements = new ArrayList<>();
    // global variables (or constants) in modules
    private LinkedHashMap<String, Variable> globalVariables = new LinkedHashMap<>();

    SourceFile(int fileId, String module, String sourceCode) {
        Utils.assertTrue(module != null);
        this.fileId = fileId;
        this.module = module;
        this.sourceCode = sourceCode;
    }

    public String formatDataType(FullName fullName) {
        if (fullName.module == null || fullName.module.isEmpty()) {
            return fullName.name;
        }
        return fullName.module + "." + fullName.name;
    }

    public String formatFunctionName(FullName fullName) {
        if (fullName.module == null || fullName.module.isEmpty()) {
            return fullName.name;
        }
        return fullName.module + "." + fullName.name;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public int getFileId() {
        return fileId;
    }

    public List<String> getImportedModules() {
        return importedModules;
    }

    public void addImportStatement(Import importStmt, Program program) {
        String module = importStmt.getModuleName();
        if (canReachImport(program, module, this.module, new HashSet<>())) {
            syntaxError(0, "Import cycle detected when importing " + module + " in " + this.module);
        }
        if (!importedModules.contains(importStmt.getModuleName())) {
            importedModules.add(importStmt.getModuleName());
        }
        importStatements.add(importStmt);
    }

    private boolean canReachImport(Program program, String currentModule, String goal, Set<String> visited) {
        if (currentModule.equals(goal)) {
            return true;
        }
        if (visited.contains(currentModule)) {
            return false;
        }
        visited.add(currentModule);
        SourceFile sf = program.getSourceFile(currentModule);
        if (sf == null) {
            return false;
        }
        List<String> imports = sf.getImportedModules();
        for (String neighbor : imports) {
            if (canReachImport(program, neighbor, goal, visited)) {
                return true;
            }
        }
        return false;
    }

    // eg. import com.acme.collections: acmeCollections { List; sort }
    // modulePath: com.acme.collection
    // moduleAlias: acmeCollections (or collections if not set)
    // importedSymbolList: List, sort
    public void addImport(String modulePath, String moduleAlias, ArrayList<String> symbolList) {
        imports.put(moduleAlias, modulePath);
        for (String e : symbolList) {
            importedSymbols.put(e, modulePath);
        }
    }

    public String getModulePathForSymbol(String identifier) {
        String m = importedSymbols.get(identifier);
        if (m == null) {
            m = module;
        }
        return m;
    }

    public String getModulePath(String moduleAlias) {
        return imports.get(moduleAlias);
    }

    public boolean isImported() {
        return imported;
    }

    public void setImported(boolean imported) {
        this.imported = imported;
    }

    public String toString() {
        return module;
    }

    public void setLocation(int location, Object obj) {
        elements.put(location, obj);
    }

    public Object getLocation(int location) {
        Entry<Integer, Object> e = elements.floorEntry(location);
        return e == null ? null : e.getValue();
    }

    public int getLocation(int line, int character) {
        int pos = 0;
        int l = 0;
        int c = 0;
        while (l < line || (l == line && c < character)) {
            if (pos >= sourceCode.length()) {
                return -1;
            }
            int ch = sourceCode.charAt(pos);
            if (ch == '\n') {
                l++;
                c = 0;
            } else {
                c++;
            }
            pos++;
        }
        return pos;
    }

    public String getLocations() {
        return elements.toString();
    }

    public static int getLine(String source, int pos) {
        int line = 1;
        for (int i = 0; i < pos; i++) {
            if (source.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }

    public void syntaxError(int location, String message) {
        location = Math.min(location, sourceCode.length() - 1);
        if (location < 0) {
            location = 0;
        }
        int lineStart = location;
        while (lineStart > 0 && sourceCode.charAt(lineStart - 1) != '\n') {
            lineStart--;
        }
        int line = getLine(sourceCode, location);
        message += " at line " + line + ":\n";
        int lineEnd = sourceCode.indexOf('\n', location);
        if (lineEnd < 0) {
            lineEnd = sourceCode.length();
        }
        message += sourceCode.substring(lineStart, lineEnd) + "\n";
        message += " ".repeat(location - lineStart);
        message += "^";
        errors.put(location, message);
        errorCount++;
        if (errorCount > MAX_ERRORS) {
            // too many errors: throw the first
            throw new IllegalStateException(getErrors());
        }
    }

    public String getErrors() {
        if (errors.isEmpty()) {
            return null;
        }
        StringBuilder buff = new StringBuilder();
        for (String s : errors.values()) {
            buff.append(s);
            buff.append("\n");
        }
        return buff.toString();
    }

    public void copyElements(SourceFile source) {
        for (Entry<Integer, Object> e : source.elements.entrySet()) {
            if (elements.get(e.getKey()) == null) {
                elements.put(e.getKey(), e.getValue());
            }
        }
    }

    public FunctionDefinition getFunctionDefinition(String id) {
        return functions.get(id);
    }

    public void addFunctionDefinition(String id, FunctionDefinition def) {
        functions.put(id, def);
    }

    public DataType getType(FullName fullName) {
        return dataTypes.get(fullName.getFullName());
    }

    public void addType(DataType type) {
        String key = type.getFullName().getFullName();
        dataTypes.put(key, type);
    }

    public void addIncludeC(String file) {
        includes.add(file);
    }

    public void addGlobalVariable(Variable var) {
        String module = var.module();
        if (!this.module.equals(module)) {
            throw new IllegalArgumentException();
        }
        String id = Variable.getGlobalVariableId(module, var.name());
        globalVariables.put(id, var);
    }

    public String getModule() {
        return module;
    }

    public void addHeaderComment(Comment comment) {
        if (headerComment == null) {
            headerComment = comment;
        } else {
            headerComment.add(comment);
        }
    }

    public void addSection(int pos, Section section) {
        System.out.println("#### addSection " + module + " pos=" + pos + " type=" + section.getClass().getSimpleName() + "\n" + section.formatSource());
        sections.put(pos, section);
    }

    public String format() {
        StringBuilder buff = new StringBuilder();
        if (headerComment != null) {
            buff.append(headerComment.format(0));
        }
        HashMap<String, String> moduleNameToId = new HashMap<>();
        ArrayList<String> importModules = new ArrayList<>();
        for (Entry<String, String> e : imports.entrySet()) {
            moduleNameToId.put(e.getValue(), e.getKey());
            importModules.add(e.getValue());
        }
        Collections.sort(importModules);
        for (String m : importModules) {
            buff.append("import " + m);
            String last = m.substring(m.lastIndexOf('.') + 1);
            String alias = moduleNameToId.get(m);
            if (!last.equals(alias)) {
                buff.append(": " + alias);
            }
            buff.append("\n");
            ArrayList<String> symbols = new ArrayList<>();
            for (Entry<String, String> e : importedSymbols.entrySet()) {
                if (e.getValue().equals(alias)) {
                    symbols.add(e.getKey());
                }
            }
            Collections.sort(symbols);
            for (String s : symbols) {
                buff.append("    " + s + "\n");
            }
        }
        return buff.toString();
    }

    public String formatSource() {
        StringBuilder buff = new StringBuilder();
        Section last = null;
        for (Entry<Integer, Section> e : sections.entrySet()) {
            Section section = e.getValue();
            if (section instanceof EmptyLine) {
                if (last != null && last instanceof EmptyLine) {
                    // keeping one
                    continue;
                }
            }
            if (last != null) {
                if (last instanceof Import && section instanceof Import) {
                    // no empty line between imports
                } else if (last instanceof Comment && section instanceof Comment) {
                    // no empty lines between comments
                } else if (!(last instanceof EmptyLine) && !(section instanceof EmptyLine)) {
                    buff.append("\n");
                }
            }
            buff.append(section.formatSource());
            last = section;
        }
        return buff.toString();
    }

    public SourceFile copy() {
        return new SourceFile(this.fileId, this.module, this.sourceCode);
    }

}
