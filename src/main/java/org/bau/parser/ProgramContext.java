package org.bau.parser;

import java.util.LinkedHashSet;

public class ProgramContext {
    public FunctionDefinition function;
    public int nextExceptionVariableId;
    public int nextSkipLabel;
    public int nextCatchLabel;
    public DataType needToCatch;
    public LinkedHashSet<String> declareList = new LinkedHashSet<>();

    void nextFunction() {
        nextExceptionVariableId = 0;
        nextSkipLabel = 0;
        nextCatchLabel = 0;
        needToCatch = null;
        declareList.clear();
    }

}
