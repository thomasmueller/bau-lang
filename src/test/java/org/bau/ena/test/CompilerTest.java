package org.bau.ena.test;

import static org.junit.Assert.assertEquals;

import org.bau.ena.EnaParser;
import org.bau.ena.ast.Stmt;
import org.bau.ena.vm.reg.RegBytecode;
import org.bau.ena.vm.reg.RegCompiler;
import org.bau.ena.vm.reg.RegVM;
import org.bau.ena.vm.stack.StackBytecode;
import org.bau.ena.vm.stack.StackCompiler;
import org.bau.ena.vm.stack.StackVM;
import org.junit.Test;

public class CompilerTest {
    private Stmt.EnaProgram programWithEqualNodes() {
        Stmt.EnaProgram ints = EnaParser.parse("""
            fun ints() int
                x: 2
                ret x + x
            """);
        Stmt.EnaProgram reals = EnaParser.parse("""
            fun reals() real
                x: 2.5
                ret x + x
            """);
        return new Stmt.EnaProgram(new Stmt[] { ints.items()[0], reals.items()[0] });
    }

    @Test
    public void testRegCompilerKeepsEqualNodesIndependent() {
        RegBytecode bc = new RegCompiler().compile(programWithEqualNodes());
        assertEquals(4L, new RegVM().run(bc, "ints"));
        assertEquals(5.0, new RegVM().run(bc, "reals"));
    }

    @Test
    public void testStackCompilerKeepsEqualNodesIndependent() {
        StackBytecode bc = new StackCompiler().compile(programWithEqualNodes());
        assertEquals(4L, new StackVM().run(bc, "ints"));
        assertEquals(5.0, new StackVM().run(bc, "reals"));
    }
}
