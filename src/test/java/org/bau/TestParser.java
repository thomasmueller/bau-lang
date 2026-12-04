package org.bau;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

import org.bau.parser.Parser;

public class TestParser {

    @Test
    public void tabs() {
        try {
            new Parser("\ta:1").parse();
            fail();
        } catch (Exception e) {
            // ok
        }
    }

    @Test
    public void longLines() {
        assertEquals("A : 2\n"
                + "println('Hello ', 'world')\n"
                + "",
                new Parser("""
                        A : 1 +
                            1
                        println('Hello ',
                            'world')
                        """).parse().format());
    }

    @Test
    public void testCurly() {
        assertEquals("""
                a := 1
                loop 1
                    break a > 10
                    println('hello ', a)
                println('end')
                """,
                new Parser("a:=1; loop 1 { break a>10; println('hello ', a); } println('end');").parse().format());
    }

    @Test
    public void testSpaces() {
        assertEquals("""
                a := 1
                loop 1
                    break a > 10
                    continue a < 10
                    println(a)
                    a = a + 1
                println('end')
                """,
                new Parser("a:=1\n" +
                        "loop 1\n" +
                        "    break a>10\n" +
                        "    continue a<10\n" +
                        "    println(a)\n" +
                        "    a+=1\n" +
                        "println('end')\n").parse().format());
    }

    @Test
    public void testElseIf() {
        assertEquals("""
                a := 1
                if a == 0
                    println('zero')
                else
                    if a == 1
                        println('one')
                    else
                        println('other')
                println('done')
                """,
                new Parser("a := 1\n" +
                        "if a == 0\n" +
                        "    println('zero')\n" +
                        "elif a == 1\n" +
                        "    println('one')\n" +
                        "else\n" +
                        "    println('other')\n" +
                        "println('done')").parse().format());
        assertEquals("A : 5\n",
                new Parser("A : 1 + 2 * 3 & 5").parse().format());
    }

    @Test
    public void function() {
        assertEquals("""
                a := 1
                loop 1
                    break a > 10
                    println(a)
                    a = a + 1
                println('end')
                """,
                new Parser("a:=1\n" +
                        "loop 1\n" +
                        "    break a>10\n" +
                        "    println(a)\n" +
                        "    a+=1\n" +
                        "println('end')\n").parse().format());
    }
}
