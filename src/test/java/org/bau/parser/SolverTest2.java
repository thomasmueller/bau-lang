package org.bau.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.bau.parser.Solver.Rule;
import org.junit.Test;

public class SolverTest2 {

    @Test
    public void reverseOperator() {
        assertEquals("<", Solver.reverse(">"));
        assertEquals("<=", Solver.reverse(">="));
        assertEquals(">", Solver.reverse("<"));
        assertEquals(">=", Solver.reverse("<="));
        assertEquals("==", Solver.reverse("=="));
        assertEquals("<>", Solver.reverse("<>"));
        try {
            Solver.reverse("bogus");
            fail("expected IllegalArgumentException for unknown operator");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test
    public void ruleReverse() {
        Solver.Rule r = Solver.rule(Solver.variable("x"), "<", Solver.number(5));
        Solver.Rule rev = r.reverse();
        assertEquals(">=", rev.type);
        // left/right stay the same (only the comparison flips)
        assertEquals(r.left, rev.left);
        assertEquals(r.right, rev.right);

        Solver.Rule r2 = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        assertEquals("<>", r2.reverse().type);
    }

    @Test
    public void ruleToString() {
        Solver.Rule r = Solver.rule(Solver.variable("x"), ">=", Solver.number(0));
        assertEquals("x >= 0", r.toString());
    }

    @Test
    public void ruleIsComplete() {
        Solver.Rule r = new Solver.Rule();
        assertFalse(r.isComplete());  // all fields null
        r = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        assertTrue(r.isComplete());
    }

    @Test
    public void simplifyNumberArithmetic() {
        Solver.Expr e = Solver.operation(Solver.number(2), "+", Solver.number(3));
        assertEquals(Solver.number(5), e.simplify());
        Solver.Expr e2 = Solver.operation(Solver.number(10), "-", Solver.number(4));
        assertEquals(Solver.number(6), e2.simplify());
    }

    @Test
    public void simplifyConstantFolding() {
        // (x + 1) + 1 should fold to x + 2
        Solver.Expr e = Solver.operation(
                Solver.operation(Solver.variable("x"), "+", Solver.number(1)),
                "+", Solver.number(1));
        assertEquals(Solver.operation(Solver.variable("x"), "+", Solver.number(2)), e.simplify());
    }

    @Test
    public void simplifySubtractNumber() {
        // x - 1 should become x + (-1)
        Solver.Expr e = Solver.operation(Solver.variable("x"), "-", Solver.number(1));
        assertEquals(Solver.operation(Solver.variable("x"), "+", Solver.number(-1)), e.simplify());
    }

    @Test
    public void operationSwap() {
        // 5 - x => -x + 5 (left = 0 - x, right = 5)
        Solver.Operation op = (Solver.Operation) Solver.operation(Solver.number(5), "-", Solver.variable("x"));
        Solver.Operation swapped = op.swap();
        assertEquals("+", swapped.type);
        assertEquals(Solver.number(5), swapped.right);
        // left is (0 - x): operation(number 0, "-", variable x)
        assertEquals(Solver.operation(Solver.number(0), "-", Solver.variable("x")), swapped.left);
    }

    @Test
    public void operationEqualityAndToString() {
        Solver.Operation op = (Solver.Operation) Solver.operation(
                Solver.variable("x"), "+", Solver.number(1));
        assertEquals(op, (Solver.Operation) Solver.operation(Solver.variable("x"), "+", Solver.number(1)));
        assertNotEquals(op, (Solver.Operation) Solver.operation(Solver.variable("x"), "+", Solver.number(2)));
        assertEquals("(x + 1)", op.toString());
    }

    @Test
    public void numberAndVariableEquality() {
        assertEquals(Solver.number(5), Solver.number(5));
        assertNotEquals(Solver.number(5), Solver.number(6));
        assertEquals(Solver.variable("x"), Solver.variable("x"));
        assertNotEquals(Solver.variable("x"), Solver.variable("y"));
        assertEquals("5", Solver.number(5).toString());
        assertEquals("x", Solver.variable("x").toString());
    }

    @Test
    public void isTrueForConstantRule() {
        // 2 + 1 > 2 should be true (via isAlwaysTrue)
        Solver solver = new Solver();
        Solver.Rule r = Solver.rule(Solver.operation(Solver.number(2), "+", Solver.number(1)), ">", Solver.number(2));
        assertTrue(solver.isTrue(r));
    }

    @Test
    public void isFalseForWrongConstantRule() {
        // 2 + 1 > 5 should be false
        Solver solver = new Solver();
        Solver.Rule r = Solver.rule(Solver.operation(Solver.number(2), "+", Solver.number(1)), ">", Solver.number(5));
        assertFalse(solver.isTrue(r));
    }

    @Test
    public void isTrueForVariableRule() {
        // x + 1 > x should be true (via isAlwaysTrue)
        Solver solver = new Solver();
        Solver.Rule r = Solver.rule(Solver.operation(Solver.variable("x"), "+", Solver.number(1)), ">", Solver.variable("x"));
        assertTrue(solver.isTrue(r));
    }

    @Test
    public void addRuleAndIsTrue() {
        Solver solver = new Solver();
        Rule r = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        solver.addRule(r);
        assertTrue(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        assertFalse(solver.isTrue(Solver.variable("x"), "==", Solver.number(6)));
    }

    @Test
    public void clearRemovesNonGlobalRules() {
        Solver solver = new Solver();
        Rule r1 = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        solver.addRule(r1);
        assertTrue(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        solver.clear();
        assertFalse(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
    }

    @Test
    public void removeRulesFor() {
        Solver solver = new Solver();
        Rule r1 = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        solver.addRule(r1);
        assertTrue(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        solver.removeRulesFor(Solver.variable("x"));
        assertFalse(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
    }

    @Test
    public void removeDeeperRules() {
        Solver solver = new Solver();
        Rule r1 = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        r1.depth = 3;
        solver.addRule(r1);
        Rule r2 = Solver.rule(Solver.variable("y"), "==", Solver.number(6));
        r2.depth = 1;
        solver.addRule(r2);
        assertTrue(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        assertTrue(solver.isTrue(Solver.variable("y"), "==", Solver.number(6)));
        solver.removeDeeperRules(2);  // removes rules with depth > 2
        assertFalse(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        assertTrue(solver.isTrue(Solver.variable("y"), "==", Solver.number(6)));
    }

    @Test
    public void reversRulesOfDepth() {
        Solver solver = new Solver();
        Rule r1 = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        r1.depth = 2;
        solver.addRule(r1);
        assertTrue(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        solver.reversRulesOfDepth(2);  // reverses rules with depth >= 2
        assertTrue(solver.isTrue(Solver.variable("x"), "<>", Solver.number(5)));
    }

    @Test
    public void removeNotAlwaysRules() {
        Solver solver = new Solver();
        Rule r1 = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        r1.always = false;
        solver.addRule(r1);
        Rule r2 = Solver.rule(Solver.variable("y"), "==", Solver.number(6));
        r2.always = true;
        solver.addRule(r2);
        assertTrue(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        assertTrue(solver.isTrue(Solver.variable("y"), "==", Solver.number(6)));
        solver.removeNotAlwaysRules();
        assertFalse(solver.isTrue(Solver.variable("x"), "==", Solver.number(5)));
        assertTrue(solver.isTrue(Solver.variable("y"), "==", Solver.number(6)));
    }

    @Test
    public void globalRulesPropagateToParent() {
        Solver parent = new Solver();
        Solver child = new Solver(parent);
        Rule r = Solver.rule(Solver.variable("x"), "==", Solver.number(5));
        r.global = true;
        child.addRule(r);
        // global rule should be propagated to the parent solver as well
        assertTrue(parent.isTrue(Solver.variable("x"), "==", Solver.number(5)));
    }

    @Test
    public void trySolveFor() {
        // x + 1 == y  =>  x == (y - 1)
        Rule r = Solver.rule(Solver.operation(Solver.variable("x"), "+", Solver.number(1)), "==", Solver.variable("y"));
        Rule solved = Solver.trySolveFor(r, Solver.variable("x"));
        assertNotNull(solved);
        assertEquals("==", solved.type);
        assertTrue(solved.left.equals(Solver.variable("x")));
        assertEquals(Solver.operation(
                Solver.variable("y"), "+", Solver.number(-1)), solved.right);
    }

    @Test
    public void trySolveForSubtraction() {
        // x - 1 == y  =>  x == (y + 1)
        Rule r = Solver.rule(Solver.operation(Solver.variable("x"), "-", Solver.number(1)), "==", Solver.variable("y"));
        Rule solved = Solver.trySolveFor(r, Solver.variable("x"));
        assertNotNull(solved);
        assertEquals("==", solved.type);
        assertTrue(solved.left.equals(Solver.variable("x")));
        assertEquals(Solver.operation(Solver.variable("y"), "+", Solver.number(1)), solved.right);
    }

    @Test
    public void trySolveForNoSolution() {
        // y == z  =>  no solution for x (x not mentioned)
        Rule r = Solver.rule(Solver.variable("y"), "==", Solver.variable("z"));
        Rule solved = Solver.trySolveFor(r, Solver.variable("x"));
        assertNull(solved);
    }
}
