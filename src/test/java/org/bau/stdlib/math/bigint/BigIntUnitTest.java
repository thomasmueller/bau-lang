package org.bau.stdlib.math.bigint;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

public class BigIntUnitTest {

    @Test
    public void valueOfRejectsNonDigitCharacters() {
        try {
            BigInt.valueOf("12a3");
            fail("expected IllegalArgumentException for non-digit character 'a'");
        } catch (IllegalArgumentException expected) {
            // ok: non-digit characters are rejected
        }
    }

    @Test
    public void valueOfRejectsEmptyString() {
        try {
            BigInt.valueOf("");
            fail("expected IllegalArgumentException for empty string");
        } catch (IllegalArgumentException expected) {
            // ok: empty string is rejected
        }
    }

    @Test
    public void valueOfHandlesLeadingPlusSign() {
        assertEquals("5", BigInt.valueOf("+5").toString());
    }

    @Test
    public void valueOfParsesPlainDigitString() {
        assertEquals("12345", BigInt.valueOf("12345").toString());
        assertEquals("-12345", BigInt.valueOf("-12345").toString());
    }
}
