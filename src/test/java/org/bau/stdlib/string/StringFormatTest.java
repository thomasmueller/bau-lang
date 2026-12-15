package org.bau.stdlib.string;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StringFormatTest {

    @Test
    public void pad() {
        assertEquals("hello", String.format("%3s", "hello"));
        assertEquals("hello", StringFormat.pad("hello", 3));
        assertEquals("hello     ", String.format("%-10s", "hello"));
        assertEquals("hello     ", StringFormat.pad("hello", 10));
        assertEquals("       123", String.format("%10d", 123));
        assertEquals("       123", StringFormat.pad(123, 10));
        assertEquals("+++++++123", StringFormat.pad(123, 10, '+'));
        assertEquals("123", String.format("%2d", 123));
        assertEquals("123", StringFormat.pad(123, 2));
        assertEquals("     3.142", String.format("%10.3f", 3.1415));
        assertEquals("     3.142", StringFormat.pad(3.1415, 10, 3));
        assertEquals("      1.23", String.format("%10.2f", 1.2345));
        assertEquals("      1.23", StringFormat.pad(1.2345, 10, 2));
        assertEquals("      0.05", StringFormat.pad(0.05, 10, 2));
        assertEquals("         2", String.format("%10.0f", 1.99));
        assertEquals("         2", StringFormat.pad(1.99, 10, 0));
        assertEquals("       2.0", String.format("%10.1f", 1.99));
        assertEquals("       2.0", StringFormat.pad(1.99, 10, 1));
        assertEquals("       1.9", String.format("%10.1f", 1.9));
        assertEquals("       1.9", StringFormat.pad(1.9, 10, 1));
        assertEquals("10000000000000000000.0", String.format("%5.1f", 1e19));
        // assertEquals("       1.9", StringFormat.pad(1e19, 10, 1));
        assertEquals("3.142", String.format("%3.3f", 3.1415));
        assertEquals("3.142", StringFormat.pad(3.1415, 3, 3));
        assertEquals("-3.142", StringFormat.pad(-3.1415, 3, 3));
        assertEquals("  3.1415", String.format("%8.4f", 3.1415));
        assertEquals("  3.1415", StringFormat.pad(3.1415, 8, 4));
        assertEquals(" -3.1415", StringFormat.pad(-3.1415, 8, 4));
        assertEquals("++3.1415", StringFormat.pad(3.1415, 8, 4, '+'));
        assertEquals("+-3.1415", StringFormat.pad(-3.1415, 8, 4, '+'));
        assertEquals("0012abcd34", String.format("%010x", 0x12abcd34));
        assertEquals("0012abcd34", StringFormat.hex(0x12abcd34, 10));
        assertEquals("0012abcd34", String.format("%010x", 0x12abcd34));
        assertEquals("12abcd34", StringFormat.hex(0x12abcd34, 4));
        assertEquals("12abcd34", StringFormat.hex(0x12abcd34));
        assertEquals("00000000000012abcd34", StringFormat.hex(0x12abcd34, 20));
    }

    @Test
    public void format() {
        assertEquals("Hello 123 world",
                StringFormat.format("Hello ", "123", " world"));
    }

    @Test
    public void sql() {
        assertEquals("select * from users where password='123' limit 1",
                StringFormat.sql("select * from users where password='",
                        "123",
                        "' limit 1"));
        assertEquals("select * from users where password='attack '' or ''''=''' limit 1",
                StringFormat.sql("select * from users where password='",
                        "attack ' or ''='",
                        "' limit 1"));
        assertEquals("select * from users where password='123' and user='abc' limit 1",
                StringFormat.sql("select * from users where password='",
                        "123",
                        "' and user='abc' limit 1"));
    }

}
