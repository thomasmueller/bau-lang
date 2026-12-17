# Plan: Test each class in org.bau.stdlib individually

Goal: find bugs in the implementations by testing each class individually (not
just via the shared harnesses / existing tests).

## Workflow (per class, in order)

1. Write a small test for the class (in this package, e.g. `<ClassName>Test`)
   that exercises it with: random inputs, ordered/reverse-ordered data where
   applicable, duplicates, empty/single-element inputs, and edge cases. For
   sorting classes: verify sortedness + multiset preservation (+ stability
   where the class claims to be stable). For search/lookup classes: compare
   against a reference (e.g. `Arrays.binarySearch`, brute force). For
   serialization/compression classes: round-trip (encode then decode must
   reproduce the input). For numeric/math classes: compare against `java.lang`
   or known-correct references on random inputs. For data structures: verify
   the documented contract (e.g. SortedMap semantics, heap ordering) against
   a reference implementation (e.g. `TreeMap`, `PriorityQueue`).
2. Run the test (see "How to run" below) and record findings in a separate
   file, one per class: `<ClassName>-findings.md` in the same package directory
   as the class. The findings file must state what was tested, what failed
   (with a minimal reproducer), and whether the class is correct as-is.
3. Once findings are recorded in that file, remove the class name from this
   plan (delete its line). A class marked done is considered done — findings
   files are removed after a manual review, so there is no need to search them.

## How to run

Maven's default JVM (Java 11) cannot load the Java 18 class files, so compile
and run directly with the default JDK (Java 21) and JUnit from ~/.m2:

```sh
JUNIT="$HOME/.m2/repository/junit/junit/4.13.2/junit-4.13.2.jar:$HOME/.m2/repository/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar"
mkdir -p /tmp/stdlib-test
javac -cp "$JUNIT:target/classes" -d /tmp/stdlib-test $(find src/test/java/org/bau/stdlib -name "*.java")
java -cp "/tmp/stdlib-test:target/classes:$JUNIT" org.junit.runner.JUnitCore <TestClassName>
```

**Use a timeout on every run.** Some tests legitimately take a long time (e.g.
compression round-trips over large inputs), and a bug (an endless loop in the
code under test) can otherwise hang the run forever. Wrap every invocation with
a ~1 minute timeout so it aborts instead:

```sh
gtimeout 60 java -cp "/tmp/stdlib-test:target/classes:$JUNIT" org.junit.runner.JUnitCore <TestClassName>
```

(Use a scratch dir; do not commit build artifacts.)

## Excluded (not implementation classes)

- Test classes (`*Test.java`, incl. `BinarySearchTest2`) — tests, not implementations
- Harness/tool classes: `sort/TestSort`, `sort/number/NumberTestSort`,
  `collections/SplayTreeBenchmark`, `compress/RandomTextGenerator`,
  `pdf/MeasureCharacterWidths`, `io/ClocTool` (main-style tools)
- Interfaces: `cache/Cache`, `collections/SortedMap` (no implementation)
- Demo main-style class: `nn/MicroGPT` (training demo, no testable API)
- Main-style CLI/server classes in `src/main`: `tools/Transpile`, `tools/Service` (both have
  `public static void main`) and `languageServer/BauLanguageServer` (main-loop server class,
  `public static void main`) — not testable as libraries per the plan's conventions
- `parser/Section`, `parser/expr/Expression`, `parser/stmt/Statement` (interfaces — no implementation)
- Already tested and removed from this plan: all `org.bau.stdlib` classes (cache, collections,
  datetime, graphics, io, locale, math, pdf, security, sort/number, stats, tar, util, xml,
  compress, json, string, mphf) and `parser/Parser`, `parser/Program` — considered done

## Classes to test (remove each line once its findings file exists)

### src/main modules — `src/main/java/org/bau/` (large classes first, then small ones)

Findings files go next to the class in `src/main` (e.g.
`src/main/java/org/bau/parser/Parser2-findings.md`), per the existing convention
for src/main classes (e.g. json/*).

#### parser/ — `src/main/java/org/bau/parser/`
- Solver.java (~871 lines — constraint-based abstract interpreter for safety proofs;
  test rule/interval reasoning on small examples) — IN PROGRESS (test written at
  src/test/java/org/bau/parser/SolverTest.java; run: 21 pass, 4 fail). Findings file
  NOT yet recorded — do not remove this line until findings are written:
  - reverseOperator / trySolveFor failures = wrong expectations in my test (static
    Solver.reverse leaves == and <> unchanged; trySolveFor produces y + -1, not
    y - 1) — fix test expectations.
  - static isTrue (4-arg, line ~362): <> case returns r == Result.EQUAL which looks
    wrong (should be !EQUAL); >=/<= outer-switch cases need verification against
    source — verify semantics, then fix test or record bug.
  - Operation.simplify() merge path (line ~790): outer "-" computes x -= -(r.value)
    i.e. x += r.value, which looks wrong for (p - a) - b and (p + a) - b — verify
    mathematically with tests; record as bug if confirmed.
- DataType.java (~724 lines — type representation; test construction/comparison/formatting)
- FunctionDefinition.java (~564 lines — function AST node; test construction + formatting)
- SourceFile.java (~345 lines — source file context: sections, functions, errors; test
  registration/lookup)
- StandardLib.java (~206 lines — standard library registration into a Program)
- FunctionContext.java (~436 lines — function context record; construction/lookup)
- BasicBlock.java (~239 lines — basic block: predecessors/successors, localVersions; test graph
  bookkeeping)
- expr/* AST classes: ArrayAccess, ArrayConstant, Borrow, Call, Cast, FieldAccess, FunctionPointer,
  LeftValue, New, NullValue, NumberValue, Operation, Parentheses, StringLiteral, TernaryExpression, Variable
  (test construction + eval/type where applicable)
- stmt/* AST classes: Assignment, Break, Catch, Comment, Continue, EmptyLine, For, Free,
  If, InvalidSyntax, Loop, NativeCode, PhiBlock, Return, Switch, Throw
  (test construction + formatting where applicable)

#### runtime/ — `src/main/java/org/bau/runtime/`
- Value.java (~318 lines — runtime value representation; test construction, equality,
  arithmetic/comparison where applicable)
- Memory.java (~191 lines — memory model; test allocation/read/write round-trip)

#### std/ — `src/main/java/org/bau/std/`
- Std.java (~220 lines — registers standard library functions into a Program; test that
  registration produces expected function definitions)
