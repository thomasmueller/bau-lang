package org.bau;

/**

Name: Lei, Kuona, Mya, Pha, Tau (Anouk), Atlas, Soma (Anouk2), Twelve, Ro
https://github.com/NicoNex/tau

Dynamically Typed (Python, Javascript)
Gradually typed (Julia, Mojo, Dart, Haxe)
Statically Typed (C, Java)
Statically Typed with type inferrence (C, Java)

------------------

Path

- Path.ofAbsolute('/test/abc')
- Path.currentWorkingDir()
- Path.homeDir()
- Path.ofRelative('abc.txt')
- Path.ofRelative('../abc.txt')
- Path.of('foo', 'some/path', 'bar') => foo/some/path/bar

ignore additional slashes and '.'
retain leading double slashes
symlink support
tty support (stdin / stdout)

- create a "path" from the file system (concrete file or directory)
- create a "path" object using Path.of (abstract)


- isAbsolute
- isRelative
- isDir, isFile, exists, isMount, isSymLink, isBlockDevice, isSocket, isFifo, is..
- info (return all metadata)
- open
- readText, writeText
- readBytes, writeBytes
- size
- iterateDir
- touch
- setSize
- makeDir
- makeSymlink
- makeHardlink
- copy
- rename
- move
- remove
- owner, group, chmod

- join (string or path)
- matches => like regex, but only *
- asURI

- Uri: file:///etc/hosts



------------------

ULEB128
SLEB128
void encode(uint64_t n, uint8_t *out, size_t *len) {
    *len = 0;
    do {
        uint8_t b = n & 0x7f;
        n >>= 7;
        out[(*len)++] = b | (n ? 0x80 : 0);
    } while (n);
}

-------------------

Stdlib todo:
- filesystem and path (directory listing / walking, path join & normalization,
  metadata, create, remove, rename, copy, temp files, permissions, atomic things
- env-variable access, working dir, processes creation etc, redirect stdin / out,
  pipes, wait, exit status
- glob matching
- IO: reading, writing, streaming, memory mapped files, error handling,
  integer and float encoding / decoding from byte arrays, varint
- networking: sockets, addresses, DNS, TCP/UDP, HTTP, URL, URI, HTTPS
- concurrency: threads, atomics, mutex, blocking queues, channels
- authenticated encryption, HMAC, key derivation, OS-entropy
- deflate / gzip
- command line options parser, config reading
- logging
- PNG, WAV/PCM, JPEG
- graph: union-find, graph traversal, topological sorting, shortest paths,
  vectors/matrices, basic linear solving, FFT
- unicode normalization, case folding, char properties
- instant/duration arithmetic, explicit UTC offsets, ISO-8601/RFC-3339 parsing/formatting
- worldwide timezone database

----------

https://miniaud.io/


ideas for weak references:
https://langdev.stackexchange.com/questions/1351/approaches-for-implementing-weak-references/4091#4091

all values are 64 bit

4 bits tag are used for the tag.

- 0: null
- 1: boolean (value 0 = false, 1 = true)
- 2: 32-bit integer
- 3: 60-bit unsigned integer
- 4: 32-bit floating point
- 5: short string (4 bit length; up to 7 bytes)

for pointers, the remaining 60 bit contain the pointer
- 8: long string (array of bytes)
- 9: array of bytes
- 10: array of 32-bit ints
- 11: array of 64-bit ints
- 12: array of 32-bit floats
- 13: array of 64-bit floats
- 14: array of objects
- 15: object

https://sneklang.org/doc/snek.html

maybe support braces, and compact closing-brace (still no semicolons)

Partial Operator Precedence
https://news.ycombinator.com/item?id=50340195

chess simplifications: look at "nibble chess":
https://github.com/maksimKorzh/nibble-chess

ModuleTest.circularImport
disallow circular imports at compile time?

division by constant
A faster way to compute signed 64-bit floor division by constants
https://news.ycombinator.com/item?id=50256409
https://www.benjoffe.com/fast-floordiv

A faster way to convert a timestamp ➜ Hour, Min, Sec
https://www.benjoffe.com/fast-time-of-day

https://github.com/Wyzer-Lang/wyzer
easy memory safety without tracing GC
https://news.ycombinator.com/item?id=49209385#49211026

C++ float-to-int conversion can be undefined behavior
https://kttnr.net/blog/cpp-float-to-int-conversion-undefined-behavior/
https://news.ycombinator.com/item?id=49107888

std:hive / plf::colony
https://lemire.me/blog/2026/08/02/how-fast-is-c26s-stdhive/
https://github.com/mattreecebentley/plf_hive

compiler warning if not 4 spaces used for indentation

barrier mechanism: implement, check advantages & disadvantages, check if other languages support it

Parser2-based formatter

ray tracer: https://news.ycombinator.com/item?id=48538833

"nil" instead of "null" ? (shorter; Nim uses it)

branchless binary search, branchless binary trees / splay tree

benchmarks: JSON parsing (my impl but native string), Hash table, Regex, Sorting, String processing.

add linq.md to test cases

create a documentation page on "why not Hindley-Milner"?
see https://www.reddit.com/r/ProgrammingLanguages/comments/1tvgaz4/recent_improvements_to_the_type_checker_swift/
https://forums.swift.org/t/recent-improvements-to-the-type-checker/87048

In Java, all import statements must be at the header of the file -
what about other programming languages?

maybe support u8 (unsigned 8-bit int), and name it "byte"

document restricted truthiness (eg. only references and integers)

Behavior-Oriented Concurrency (BoC)
https://marioskogias.github.io/docs/boc.pdf

maybe support multi-line strings in the same way as in Ring:
https://ring-lang.github.io/doc1.27/getting_started.html
just a newline right after the opening ' means multi-line

variable integer length encoding (like LEB128): bijou64
https://news.ycombinator.com/item?id=48323992
https://www.inkandswitch.com/tangents/bijou64/

branchless quicksort
https://news.ycombinator.com/item?id=48375445

use _calloc here:
buff.append(Statement.indent("result->data = _malloc(sizeof(" + t.baseType().toC() + ") * len);\n"));
buff.append(Statement.indent("memset(result->data, 0, sizeof(" + t.baseType().toC() + ") * len);\n"));
malloc: (tm_)malloc(count * sizeof(...)) verify there is no overflow
(calloc uses two parameters, but sets the memory to zero, which we might not need)

Easy to resolve friction:
  - Bit operation precedence differs from all other languages.
    &, |, ^ have higher precedence than comparisons in Bau,
    opposite to C, Java, Go, Rust, and Swift.
    While arguably more mathematically correct,
    this is a source of subtle bugs
    when porting or mixing knowledge from other languages.

collection comments while parsing, to allow formatting the source code

Non-ignorable return values (e.g. "read(...)")

LINQ etc.
https://tobega.blogspot.com/2026/04/rising-above-mechanics-of-computation.html

Easy as Python:
  - No closures or higher-order functions (deliberate omission)
  - No string interpolation (deliberate omission)
  - The : vs := distinction, while logical, is a new mental model
  - Ownership/borrowing syntax adds complexity when needed for performance

Missing Features:
  - Multithreading
  - Weak / Unowned references (or automatic reference cycle detection)
  - Closures
  - Coroutines/async (for I/O-bound workloads; web servers, file processing)

Advantages
 1. Unique safety-at-compile-time trifecta: null, division-by-zero, and bounds are all prevented before running. No other compared language does all three by default.
 2. True "runs everywhere": Transpiling to C means embedded systems, servers, bare-metal, WebAssembly — wherever a C compiler exists. Java needs a JVM, Swift is Apple-centric, Go's runtime adds overhead.
 3. Predictable, deterministic performance: ARC + optional TmMalloc gives microsecond-level worst-case latency. Relevant for games, real-time systems, audio DSP — anywhere GC pauses (25ms for Go, 14ms for Java) are unacceptable.
 4. Macros that are actually usable: Unlike C macros (text substitution) or Rust macros (syntactically complex), Bau macros look like regular functions and have access to AST, source code, and variable values. The LINQ implementation is
  built entirely from macros — a compelling demonstration.
 5. Conciseness Python developers will find comfortable: The benchmark-backed syntactic metrics are a rare honest self-evaluation. The indentation model, optional commas, and and/or/not keywords are genuinely learner-friendly.
 6. No separate boolean type: reduces the type surface area without real loss; comparisons yield int (1/0), consistent with C tradition.

more benchmarks: https://zef-lang.dev/implementation (DeltaBlue, N-Body, Splay, OS scheduler (Richards)

public vs private
Declaration     "-" means
type            module-private
function        module-private
method          type-private
field           type-private

document what things are case sensitive

dependency management, specially: versioning

example code / prime numbers:
https://news.ycombinator.com/item?id=47690609
https://www.jeremykun.com/2026/04/07/deterministic-miller-rabin/
Deterministic Primality Testing for Limited Bit Width

1d chess
https://news.ycombinator.com/item?id=47719740

floyds sampling algorithm
https://news.ycombinator.com/item?id=47672710
https://buttondown.com/jaffray/archive/floyds-sampling-algorithm/

selection algorithm:
quickselect / https://en.wikipedia.org/wiki/Floyd%E2%80%93Rivest_algorithm

language server: collect line and column numbers for
    - done: type definitions
    - function definitions
    - function calls
    - variable definitions
    - variable usage
    public int fileId, location;
    public void setLocation(int fileId, int location) {
        this.fileId = fileId;
        this.location = location;
    }

continue compilation on error (collect errors and continue on next line)

add examples like here: https://xslang.org/examples
and https://lisette.run/

make 'ord' optional

move array copy methods:
    BigInt.copyOf, copyOfRange
move string types:
    BigInt str

String data type

instead of null = empty array, use static struct i8_array EMPTY = { .len = 0, ._refCount = INF, .data = NULL };

debug macro like in rust
https://stackoverflow.com/questions/38141056/does-rust-have-a-debug-macro

use the conversion functions in println

document operator-at-end or '(' for multi-line statements:
https://www.reddit.com/r/ProgrammingLanguages/comments/1rx9tcx/no_semicolons_needed_how_languages_get_away_with/

Support "until" inside macro functions ("For loops in macros are currently not supported")

Higher-order functions via templating + compile time evaluation

skip ref count updates (skipIncrementDecrementRefCount) on:

- assigned (moved) to another variable, and then not used laster:
  no decrement / increment is needed
  (would also work for method calls, but then the method needs to know this)

- not moved or transfered at all: can be freed at the end (known dec of 1 => 0)

- objects that don't escape: convert to ownership and call free

- detect that one variable (or version of a variable) is an alias of another

- "ownership forwarding":
  for x = y, and y is never used later, x doesn't need in and y doesn't need dec

- inc + dec and no escaping in-between (requires escape detection)

r/C_Programming, r/compsci, r/compilers, r/embedded/

limit exceptions: only one per function, can not catch locally,
   not in conditions, not in return,...

try to estimate "complexity to learn"

verify traits can be used in modules

ownership improvements & refcount reduction
MayRetain, MayRelease, MayEscape
currently we only trace "MayRelease"; also need "MayEscape" (may be stored somewhere)
https://en.wikipedia.org/wiki/Effect_system

support "nullable" / boxed value types? specially "string?", but then also "int?"

value equality and comparison operator overloading, specially for strings
reference equality via
- Rust: std::ptr::eq(a, b)
- Go, Java, Zig, C, C++ use ==
- Swift, JavaScript ===
- Python, Nim, V: "is"
- alternatives: addr(a) = addr(b), &a = &b

code coverage tool
assertions on the right?

improved stdlib and add to readme

A programming language where the GPU is just another thread:
https://www.cowleyforniastudios.com/2026/03/08/announcing-eyot/

In BigInt currently, move to Array:
fun copyOfRange(a T[], from int, to int) T[]

yn: input('Is the number larger than ' x ' ?')

tiny vector font renderer

https://news.ycombinator.com/item?id=46945235
https://wingolog.org/archives/2026/02/09/six-thoughts-on-generating-c

SectorC: A C Compiler in 512 bytes
https://news.ycombinator.com/item?id=46925741

* verify whitespace count (eg warn if whitespace doesn't match the expectation)

* test setjmp / longjmp

make 'ord' function go away

Maybe make parenthesis optional for statement-level function calls (eg. println),
if the function doesn't return a value
- Ruby, Tcl, old Python, Coffeescript, ML, Haskell, F#, OCAML, Visual Basic, scripting languages

is it allow to edit constants (string literals) in a C program?

div by zero: change implementation (simplify)

shorten stdlib method, eg.
numberOfLeadingZeros -> leadingZeros
isNotANumber -> isNaN

simple form of destructuring for:
* for k, v := map.entries()  # key-value pairs
* a, b = b, a # swap
* u1 : newUser(userName, age) # correct parameter list
* u2 : newUser(.name: userName, .age: age)
* u3 : newUser(.age: age, .name: userName)
* func(.debug = true, .x = x, .y = y)
* [a, b] = [b, a]
* for [k, v] in map
* Point p = [.x = 10, .y = 20]
* func(debug: true, x: 10)


Javascript backend, like Nim:
nim js -d:nodejs fannkuch.nim

stdlib: add "diff" utility?

csv vs tsv

shell
split, cat, tar

text-based browser
https://cssence.com/2026/text-based-web-browsers/

webserver

- SQLite database reader

array-backed Treap

hash function with seed parameter

- https://martin.ankerl.com/2022/08/27/hashmap-bench-01/
  Comprehensive C++ Hashmap Benchmarks 2022
  https://news.ycombinator.com/item?id=47518264
- hash table benchmark
  https://bluuewhale.github.io/posts/building-a-fast-and-memory-efficient-hash-table-in-java-by-borrowing-the-best-ideas/
  https://github.com/bluuewhale/hash-smith
- hash map with tombstones
- array-backed or doubly-linked hash map

Simplify AVL tree

all calculator functions

sound / mp3 (afplay, aplay, miniaud.io, minimp3)

matrix
- Addition and Subtraction: A + B and A - B. (Requires to have the same dimensions).
- Scalar Multiplication c . A
- Element-wise Multiplication (Hadamard Product) A o B
- Element-wise Division A (/) B
- Matrix Multiplication A x B Requires the number of columns in A to equal the number of rows in B
- Transpose: A^T (Flips rows and columns)
- Identity Matrix Creation: Creates an n * n matrix with ones on the main diagonal and zeros elsewhere
- Determinant det(A) (Calculated for square matrices; key for determining invertibility)
- Inverse A^-1 For solving systems of linear equations and other advanced tasks
- Eigenvalues and Eigenvectors Essential for principal component analysis (PCA) and dimensionality reduction
- Creation/Initialization - Zeros/Ones: Creating matrices filled entirely with 0 or 1
- Random: Creating matrices with elements drawn from a uniform or normal distribution.
- Reshaping/Flattening: Changing the dimensions of a matrix (e.g., turning a 2x3 into a 6x1).
- Slicing/Indexing: Efficiently accessing and modifying sub-matrices, rows, or columns.
- Concatenation: Combining two matrices horizontally or vertically.
(Apache Commons Math, EJML) C# System.Numerics; Math.NET Numerics; Python/NumPy

tinyStats (histogram,...)

logging

assertions

unit tests

processes

more graphics methods (color images; blur etc)

threads: thread creation, locking, mutex, semaphore,...

choices(seq, k, weights=None): Weighted sampling with replacement.

prob/
    distributions/  # Normal, Binomial, etc.
    secure/         # cryptographic RNG

- fractions
- probability functions

- Go math/big.Rat

- division by zero: 0 (or -1: Risc-V)
- modulo: return dividend

- JSON object

- html parser test

- tiny stats

- difflib (python)

- logging
- unit testing
- assertions

- cordic?

- url

SciPy
- numerical root-finding methods (Bisection, Secant)

NumPy

- Computer Algebra System (SymPy)
  - Combining Like Terms
  - Constant Folding
  - Applying Identities (+0, *1, x/x where x/0)
  - Expansion/Factoring

- minesweeper

--------------

I'm writing a new systems programming language.
I'm trying to write an article about "panic".
Could you review the article and provide feedback?

# Preventing and Handling Panic Situations

I want to build a memory-safe systems language
that reduces panic situations that stops program execution,
such as null pointer access, integer division by zero,
array-out-of-bounds, errors on unwrap, and similar.

For my language, I would like to prevent such cases where possible,
and provide a good framework to handle them when needed.
I'm writing a memory-safe language; I do not want to compromise of the memory safety.
My language does not have undefined behavior, and even in such cases,
I want behavior to be well defined.

In Java and similar languages,
these result in unchecked exceptions that can be caught.
My language does not support unchecked exceptions, so this is not an option.

In Rust, these usually result in panic which stops the process
or the thread, if unwinding is enabled.
I don't think unwinding is easy to implement in C
(my language is transpiled to C).
There is libunwind, but I would prefer to not depend on it,
as it is not available everywhere.

Why I'm trying to find a better solution:

(a) To prevent things like the Cloudflare outage on November 2025 (usage of Rust "unwrap");
    the Ariane 5 rocket explosion, where an overflow caused a hardware trap;
    divide by zero causing operating systems to crash (eg. find_busiest_group, get_dirty_limits).
(b) Be able to use the language for embedded systems,
    where there are are no panics.
(c) Simplify analysis of the program.

For Ariane, according to Wikipedia
https://en.wikipedia.org/wiki/Ariane_flight_V88
"in the event of any detected exception the processor was to be stopped".
I'm not trying to say that my proposal would have saved this flight,
but I think there is more and more agreement now that unexpected state / bugs
should not just stop the process, operating system, and
cause eg. a rocket to explode.

# Prevention

## Null Pointer Access

My language supports nullable, and non-nullable references.
Nullable references need to be checked using "if x == null",
So that null pointer access at runtime is not possible.

## Division by Zero

My language prevents prevented possible division by zero at compile
time, similar to how it prevents null pointer access.
That means, before dividing (or modulo) by a variable,
the variable needs to be checked for zero.
(Division by constants can be checked easily.)
As far as I'm aware, no popular language works like this.
I know some languages can prevent division by zero,
by using the type system, but this feels complicated to me.

Library functions (for example divUnsigned) could be guarded
with a special data type that does not allow zero:
Rust supports std::num::NonZeroI32 for a similar purpose.
However this would complicate usage quite a bit;
I find it simpler to change the contract: divUnsignedOrZero,
so that zero divisor returns zero in a well-documented way
(this is then purely op-in).

## Error on Unwrap

My language does not support unwrap.

## Illegal Cast

My language does not allow unchecked casts (similar to null pointer).

## Re-link in Destructor

My language support a callback method ('close') if an object is freed.
In Swift, if this callback re-links the object, the program panics.
In my language, right now, my language also panics for this case currently,
but I'm considering to change the semantics.
In other languages (eg. Java), the object will not be garbage collected in this case.
(in Java, "finalize" is kind of deprecated now AFAIK.)

## Array Index Out Of Bounds

My language support value-dependent types for array indexes.
By using a  as follows:

    for i := until(data.len)
        data[i]! = i    <<== i is guaranteed to be inside the bound

That means, similar to null checks, the array index is guaranteed
to be within the bound when using the "!" syntax like above.
I read that this is similar to what ATS, Agda, and SPARK Ada support.
So for these cases, array-index-out-of-bounds is impossible.

However, in practise, this syntax is not convenient to use:
unlike possible null pointers, array access is relatively common.
_requiring_ an explicit bound check for each array access would not be practical in my view.
Sure, the compiled code is faster if array-bound checks are not needed,
and there are no panics.
But it is inconvenient: not all code needs to be fast.

I'm considering a special syntax such that a zero value is returned for out-of-bounds.
Example:

    x = buffer[index]?   // zero or null on out-of-bounds

The "?" syntax is well known in other languages like Kotlin.
It is opt-in and visually marks lossy semantics.

    val length = user?.name?.length            // null if user or name is null
    val length: Int = user?.name?.length ?: 0  // zero if null

Similarly, when trying to update, this syntax would mean "ignore":

    index := -1
    valueOrNull = buffer[index]?  // zero or null on out-of-bounds
    buffer[index]? = 20           // ignored on out-of-bounds

## Out of Memory

Memory allocation for embedded systems and operating systems
is often implemented in a special way, for example,
using pre-defined buffers, allocate only at start.
So this leaves regular applications. For 64-bit operating systems,
if there is a memory leak, typically the process will just
use more and more memory, and there is often no panic;
it just gets slower.

## Stack Overflow

This is similar to out-of-memory.
Static analysis can help here a bit, but not completely.
GCC -fsplit-stack allows to increase the stack size automatically if needed,
which then means it "just" uses more memory.
This would be ideal for my language,
but it seems to be only available in GCC, and Go.

## Panic Callback

So many panic situations can be prevented, but not all.
For most use cases, "stop the process" might be the best option.
But maybe there _are_ cases where logging (similar to WARN_ONCE in Linux)
and continuing might be better,
if this is possible in a controlled way,
and memory safety can be preserved.
These cases would be op-in.
For these cases, a possible solution might be to have a (configurable) callback,
which can either: stop the process;
log an error (like printk_ratelimit in the Linux kernel) and continue;
or just continue.
Logging is useful, because just silently ignoring can hide bugs.
A user-defined callback could be used, but which decides
what to do, depending on problem.
There are some limitations on what the callback can do,
these would need to be defined.

----------------

## Division by Zero

Arguably, if integer division by zero (and remainder by zero) needs to be prevented,
then integer overflow (for addition, multiplication) also need to be prevented.
My language does not do that for performance reasons.
I know Rust does it in the debug builds,
but having different behavior in debug and release builds doesn't feel right to me.
For regular integers, currently in my language, integer overflow wraps
(in a well-defined way), just like in Java.
And integer division by zero works like floating point division by zero:
division by 0 returns max, min, or 0, for positive, negative,
and 0 divisors, respectively. Remainder by 0 returns 0.
If I implement the panic callback (above), then this can be used.

An option might be to support a new data type "safe integer" that does not allow
overflow, division by zero, and remainder by zero. This data type is then slower.

--------------

https://news.ycombinator.com/item?id=44672003   Go Segvault: There is no memory safety without thread safety

Sj.h: A tiny little JSON parsing library in ~150 lines of C99
https://news.ycombinator.com/item?id=45324349
https://github.com/rxi/sj.h

Rust: panic unwinding... consider making a "non-panic" mode? what about endless loops?

JSON Test Suite
https://github.com/nst/JSONTestSuite

Mini-Bau
x: [0] # array length 1, one integer 0? or empty array?
x[100]: 0 # array size 100 with value 0?
fun sum(x: [0])
fun factorial(x: 0)
    if x <= 1
        return 1
    return x * factorial(x - 1)

int value = 0
b = a.get("x")
if (b != null)
  c = b.get("y")
  if (c != null)
    d = c.get("z")
    if (d != null)
      value = d.get()

int value = 0
loop
  b = a.get("x")
  break not b
  c = b.get("y")
  break not c
  d = c.get("z")
  break not d
  value = d.get()
  break
value

Stack Traces
Rust: https://news.ycombinator.com/item?id=45032898

CBOR = Concise Binary Object Representation (binary json)

documentation on how to run the playground by downloading the files and run using a browser.

https://news.ycombinator.com/item?id=44767508
Efficiently Generating a Number in a Range
uint32_t bounded_rand(rng_t& rng, uint32_t range) {
    uint32_t t = (-range) % range;
    do {
        uint32_t x = rng();
        uint64_t m = uint64_t(x) * uint64_t(range);
        uint32_t l = uint32_t(m);
    } while (l < t);
    return m >> 32;
}
uint32_t bounded_rand(rng_t& rng, uint32_t range) {
    uint32_t r = rng();
    if (r < range) {
        uint32_t t = (-range) % range;
        while (r < t)
            r = rng();
    }
    return r % range;
}
uint32_t bounded_rand(rng_t& rng, uint32_t range) {
    uint32_t mask = ~uint32_t(0);
    --range;
    mask >>= __builtin_clz(range|1);
    uint32_t x;
    do {
        x = rng() & mask;
    } while (x > range);
    return x;
}




https://benbridle.com/projects/bedrock.html
Bedrock is a compact and portable 8-bit computer system that runs anywhere.

== Markdown: Pandoc

brew install pandoc
pandoc conciseSyntax.md -f gfm -t html -s -o conciseSyntax.html --css=github-styles.css

== XCC docs / Wasm docs
wasm
make wcc
./wcc -o hello.wasm hello.c
wasmtime hello.wasm
wasm2wat hello.wasm
wasm-objdump -d hello.wasm

# Go
Go allows variables with the same name as well;
they shadow the function
package main
import (
    "cmp"
    "fmt"
    "slices"
)
func customCompare(a, b int) int {
    return cmp.Compare(a, b)
}
func main() {
    ints := []int{7, 2, 4}
    slices.SortFunc(ints, customCompare)
    slices.SortFunc(ints, func(a, b int) int {
        return cmp.Compare(a, b)
    })
    fmt.Println("Ints: ", ints)
}
##

Performance:
https://github.com/smarr/are-we-fast-yet

Document
auto-conversion:
convert<type>To<type>
vs
toString

https://github.com/kostya/benchmarks

equals vs == what do other languages do?
is == supported, and what does it do exactly?
Javascript has ===

print and println without help of C
- each type has a "toStr()" method

short string optimization
- length categories: 35% 0-8, 30% 9-16, 35% 17+ bytes size
- median between 15and 25 bytes
Memory usage
- Swift: 16 <= 15; 32 + n + 32 for larger (ref-counts, obj header)
- Go:    16 + n + 8-16 (no short-string optimization)
- Rust:  24 + n + 8-16; capacity doubles?
- JS V8: 24 + n, + 16 + align8
- Java:  40 + n + 16 + align8, including hash code (UTF-16: 40 + 2n)

maybe support slices

arrays may not be null,
but can only be empty (meaning: have zero elements).
- empty array should map to null in C, so that no memory is used.
- and so, no inc/dec ref count
- now it is so for value types, e.g. string that has a pointer;
  this is needed to support string arrays (which do not have constructors)

re-arrange fields for arrays?
combine array length, refcount, array data

maybe support something line __LINE__ and __FILE__ -- see https://stackoverflow.com/questions/2849832/c-c-line-number

type.name, id, size,... (fields or functions)

faster itoa

maybe support LINQ via ast -> string, plus compile time evaluation
type Book
    id column(int)
    title column(str)
    published column(int)
b : Book
db.from(b).where(b.published > 2010).select(b.id, b.title)
fun macro database from(table T) query
    return query(#table)
fun macro query where(condition bool) query
    this.setCondition(#condition)
    return this
fun  macro query select(x column..) query
    for i := range(x.len)
        this.addColumns(#x[i])
    return this
this kind of works:
fun from(T type) i8[]
    println('from ' T.name)
    return T.name
fun where(condition int) macro
    if condition
        println('select * from where ' condition.source)
    else
        println('select * from where ' condition.source)
fun select(x T..) macro
    println('len ' x.len)
type address
    id int
    name i8[]
fun main()
    a : address('me')
    from(address)
    where(a.id > 10 and a.name.len < 2)


Text editor
https://news.ycombinator.com/item?id=44034459
https://github.com/antirez/kilo

'is' function instead of 'equals'?

support slices as an alternative / addition to range tracking?

in templates, allow iterating over fields of types?
compile-time reflection

Stdlib:
- unit testing
- accessing file systems (directories, file listing)
- networking
- array copy / move
- starting / managing processes
- threads
- file I/O
- speed up hash table and increase load factor
- memory management (retrieve free space)
- memory mapped files
- system calls
- logging
- set (hash set, sorted set)
- btree
- sqlite
- statistics (avg, median, approximate, hyperloglog, etc)
- radix sort

TODO integrate C compiler in the browser, once 'goto' is available:
     https://github.com/tyfkda/xcc
     cd ~/data/xcc
     npm up
     npm run build-assets && gulp
     open http://192.168.45.88:3000/

TODO reduce number of lines, maybe by supporting "a, b, c := 0"

TODO No panic mode: https://blog.reverberate.org/2025/02/03/no-panic-rust.html

TODO test fully qualified package access (types,...)

TODO converter from Java or C or Rust to Bau

TODO 100% code coverage, for parser at least

TODO mark loop functions as "loop macro" or so (make sure they can not be called)

TODO REPL, similar to Scala
REPL; local vs global variables: see Scala
https://github.com/thomasmueller/bau-lang/issues/3
https://onecompiler.com/scala/43n4ew98z
println("Hello, World!")
if (true) {
  var x = 10
  x = 20
  println("Hello, World! " + x)
  sayHi()
}
def sayHi(): Unit = {
   val name = "Scala"
   println(s"Hi, $name " + x)
}


org.bau.Memory
  copy
  offset (of field)
  location (pointer)

more string formatting (and move code there from Math)

datetime library (see Rust)

cache implementation

alias: for global variables only? to void inc/dec of reference counting gc

disallow widening conversation sometimes?
x := <some int>
x += i32 * i32 (if i32 * i32 results in a i32, then it's a problem)

ARM neon intrisics like c# ?

work on playground
https://go.dev/play/

https://news.ycombinator.com/item?id=40940225
WebVM is a server-less virtual Linux environment running client-side

https://thomasmueller.github.io/bau-lang/

https://rosettacode.org/wiki/Rosetta_Code

https://langdev.stackexchange.com/

https://github.com/google/j2cl
https://www.teavm.org/docs/intro/getting-started.html

Memory management
https://nullprogram.com/blog/2024/05/25/

Lobster
https://strlen.com/lobster/

https://github.com/bazelbuild/starlark/blob/master/design.md#booleans-are-not-integers

better document, test, implement constant expression functions
- warning if it takes long to compile

debugger:
line number mapping

input
keyboard character input
goto home or up

Multi-threading
https://www.geeksforgeeks.org/multithreading-in-c/
pthread.h

---------------------------------

https://github.com/bazelbuild/starlark
- randomize the iteration order of a dictionary: optional? to simplify unit tests
- No mutation during iteration
- x < y > z (no chained operators)

C++
https://en.cppreference.com/w/cpp/language/constant_expression%23Core_constant_expressions

const int cn = 2;
constexpr int n = std::numeric_limits<int>::max(); // OK: max() is constexpr
function needs to be defined, not just declared:
a function call to a constexpr function which is declared, but not defined

throwing exceptions or executing the assembly is
disallowed in a constant expression.

no observable side-effect is permitted.
recursion depth (the standard suggests a minimum of 512)

main function with array of strings

String data type

https://en.wikipedia.org/wiki/Language_Server_Protocol

https://langserver.org/

# Documentation

A Tour of Go
https://go.dev/tour/welcome/1
https://ryjo.codes/tour-of-clips.html

# IDE, Debugger

# Online tool

https://emscripten.org/
https://tryclojure.org/
WASM
https://stackoverflow.com/questions/61925125/is-there-a-way-to-run-c-program-locally-in-a-browser

https://docs.python.org/3/reference/index.html

Lua
Basic
Python
Java
Rust
Forth
C

https://github.com/google/wuffs

# Stack Size

how large is the stack size in C, C++, Rust, Swift, Go?
8 MB

# Heap vs Stack Allocated Arrays

Most languages seem to allocate array data on the heap, e.g. Swift
https://stackoverflow.com/questions/38298961/possible-to-create-statically-allocated-array-in-swift

# Delete

-> close (Java: resources), free (C, C++: memory), drop (only rust)
(deleteFile sounds like we want to delete the file itself...)

# Syntax from Scripting Languages

https://news.ycombinator.com/item?id=40316010
https://elv.sh/

# Memory Management

The C++ Iceberg
https://fouronnes.github.io/cppiceberg/

# RAII
https://doc.rust-lang.org/nomicon/obrm.html

make_unique
unique_prt
call constructor
call deconstructor

If a type has new/delete methods, then the object is automatically
deleted.
The new() method is called after initialization, and delete() when
it is no longer assigned (e.g. goes out of scope).
It can only be assigned to one variable.

# Non-Features

- operator overloading
- boolean data type (use 0 / 1 instead; or use const)
- else if ? no: https://www.php-fig.org/psr/psr-12/
- become a functional language
- allow unsafe code

# Built-in functions

range
conversion

# Documentation

Direct source code comparison between different languages

# Generics

types as function parameters?

Use templating (like in C++)
example: sort(list, compare)

# Private vs Public

(isn't the question actually: final or not final? why can't final properties be public?
C# supports readonly. could we make properties read-only public?)
Java: yes
C++: yes (friend)
C: no
Python: no
C#: yes
Ruby: yes but not fully (just more complicated)
Javascript: yes (public by default)
Rust: yes (private by default, public; within module)
Go: public if uppercase, private if lowercase
“Private” instance variables that cannot be accessed except from inside an object,
don’t exist in Python. However, there is a convention that is followed by most Python code:
a name prefixed with an underscore (e.g. _spam) should be treated
as a non-public part of the API (whether it is a function, a method or a data member).
It should be considered an implementation detail and subject to change without notice.

# Annotations

no need to support? or support via comments?

# Macros

https://www.quora.com/What-programming-languages-allow-you-to-reimplement-their-control-structures-in-the-language-itself

can we support macros in a generic but safe way?

Python:
https://www.w3schools.com/python/ref_func_range.asp
range(start, stop, step)
start   Optional. An integer number specifying at which position to start. Default is 0
stop    Required. An integer number specifying at which position to stop (not included).
step    Optional. An integer number specifying the incrementation. Default is 1

# Performance

https://github.com/jabbalaci/SpeedTests/tree/master/java

# List Syntax

Commas could be optional - see Lisp, Clojure
https://discourse.julialang.org/t/optional-use-of-commas/29757

# Arrays

- Option to use power of 2 sizes

a := i64[1024]
a := ring(i64[1024])

circular buffer / circular array / ring buffer
https://en.wikipedia.org/wiki/Circular_buffer

# Syntax

    while exp do block end
    repeat block until exp
    if exp then block {elseif exp then block} [else block] end

    goto Name
    break
    return [explist] [‘;’]

    for Name ‘=’ exp ‘,’ exp [‘,’ exp] do block end
    for namelist in explist do block end
    functioncall
    local attnamelist [‘=’ explist]
    To-be-closed Variables

C#
https://learn.microsoft.com/en-us/dotnet/csharp/language-reference/statements/iteration-statements
List<int> fibNumbers = [0, 1, 1, 2, 3, 5, 8, 13];
foreach (int element in fibNumbers) {
    Console.Write($"{element} ");
}
A type has the public parameterless GetEnumerator method.
  The GetEnumerator method can be a type's extension method.
The return type of the GetEnumerator method has the public
  Current property and the public parameterless
  MoveNext method whose return type is bool.


# Functions

annotations
- side effect free functions? (also for the reader)
- ensure that return value is consumed? seems we don't need, as we have exceptions.
  but e.g. read(file) returns an integer... we could use "tryRead" and "readFully"

# Null

https://news.ycombinator.com/item?id=40178325 -- What if null was an Object in Java?
https://openjdk.org/jeps/8316779 -- JEP draft: Null-Restricted Value Class Types (Preview)
 -> Zero instances

null vs default object vs optional vs exception

HashMap get() T?
- ? instead of "option<T>"
- there is no null, but it would be "absent / none"

a = map.get(abc)
- type of a is "string?"
- can cast to string as follows:
- do we allow a allow map of "i64?" or not? could be done via exception mechanism but only when returning

val l = b?.length ?: -1

struct ScientificName {
    var genus: String
    var species: String
    var subspecies: String?
    var description: String {
        var text = "\(genus) \(species)"
        if let subspecies {
            // subspecies guaranteed to be non-nil
            text += "subsp. \(subspecies)"
        }
        return text
    }
}

type ScientificName
    genus string
    species string
    subspecies string?
    description() string
        text: format(genus, ' ', species)
        if subspecies
            text: format(text, ' subsp. ', subspecies)
        return text

what if:
- obj can not be null
  -> how to distinguish from "not found"?
- support for zero object (hash map with default return value for "not found")
  -> risk of someone putting zero object in map... find(key) returns false
- if it can be null then it's an "exception" (hash map that returns an exception)
  -> weird

# Value Types

pass an out-of-range int
https://openjdk.org/jeps/8316779
  "It's easy to, say, interpret a double with the wrong units,
  pass an out-of-range int to a library method,
  or fail to keep two boolean flags together in the right order."

# Operators

`,` separates parameters

https://en.wikipedia.org/wiki/Operator-precedence_parser
https://journal.stuffwithstuff.com/2011/03/19/pratt-parsers-expression-parsing-made-easy/

## Operator Precedence

https://stackoverflow.com/questions/28256/equation-expression-parser-with-precedence

// For example, in Rust x <= y == z is illegal
// a or b and c => a or (b and c)

'=' (do we need ==? Python has ==)
is '=' for strings / references possible?

+, -, *
/ never throws or panics
% or "mod" ?

>> is unsigned shift; for signed shift, use "x / (1 << n)"

and, or, not (we do not use &&, ||, !, because they are not easy to understand for non-programmers, plus ! is sometimes hard to see)
"is"? we only have one reference?
"in"? python has

# Bit Operations

& and
| or
^ xor (same as python) -- or do we use "xor" ?
~ not (same as python) -- or do we use "bnot" ?
<< -- or do we use "shl"
>>, >>> (same as Java, C#), or "shr" / "shru"

# Operator Overloading

We could do operator overloading for the following?
=, !=, >=, >, <=

but not
+ - *

precedence

Operators
- operator overloading
- Lua: +, -, *, /, %, ^ (exponent), - (unary), // (floor div),
  &, |, ~ (xor, not), <<, >>, .. (concat), ==, <, <=, [key]
     +     -     *     /     %     ^     #
     &     ~     |     <<    >>    //
     ==    ~=    <=    >=    <     >     =
     (     )     {     }     [     ]     ::
     ;     :     ,     .     ..    ...

if !empty()
if not empty()

fun u1(x u8) u1
  return x

let eFloat: Float = 2.71828
eFloat: f8(2.71828)

let eFloat: Float
eFloat: f8            ??

# Type Cast

(automatic cast upwards)
10u1      -- not a solution, as operations still require cast
u1(10)    -- simple, short; clutters namespace?
(u1) 10   -- works as well

/: floating point? avoid division by zero
"div", "divUnsigned", "mod", "modUnsigned"
%: modulo (0: same as div)
div(a, b)?


# Exception / Error Handling


readFile(name string) string throws IOException
  fp = fopen(name, 'r')
  catch e IOException
    logger.log('Could not open file ', name)
    throw e
  while
    c : fgetc(fp)
    break feof(fp)
    print(c)
  fclose(fp)
  catch e IOException
    logger.log(e)
    throw e


fun openFile(fileName string) File or throw
  throw('File ', fileName, ' not found')

openFile(fileName)
catch e
  print(e)

https://www.amazingcto.com/best-way-to-handle-errors-for-a-programming-language/#:~:text=Java%20was%20one%20of%20the,its%20caller%20with%20the%20exception.
Zig has a short notion of Result<A,E> by annotating a type with !.

Python: raise / try: / except ValueError. no definition in method (it is not strictly needed)
Javascript: function func1() { throw new Error('oops'); }

exception class could be a map?

Swift: func processFile(filename: String) throws { ...

Go:

body, err := iotuil.ReadFile("file.txt")
if err != nil {
  log.Fatalf("unable to read file: %v", err)
}

body = iotuil.ReadFile("file.txt")
catch err
  log.Fatalf("unable to read file: %v", err)

func check(e error) {
    if e != nil {
        panic(e)
    }
}

dat, err := os.ReadFile("/tmp/dat")
check(err)

dat = os.readFile("/tmp/dat")
catch e panic(e)

read() : i32
  do
    fp = fopen('file.txt', 'r')
  catch e
    panic(e)
  else

read() : i32, throws
  fp = fopen('file.txt', 'r')
  while
    c : fgetc(fp)
    break feof(fp)
    print(c)
  fclose(fp)

  catch e
    log(e)
    throw e

read() i32?
  fp = fopen('file.txt', 'r')
  catch e
    throw e+1
  while
    c : fgetc(fp)?
    break feof(fp)?
    print(c)
  fclose(fp)?

// implicit exception variable name 'e'
fp = fopen('file.txt', 'r')
or throw e+1

fp = fopen('file.txt', 'r')
or panic(e)

fp = fopen('file.txt', 'r') or panic(e)
fp = fopen('file.txt', 'r') or throw


int main () {
   FILE *fp;
   int c;
   fp = fopen("file.txt","r");
   while(1) {
      c = fgetc(fp);
      if( feof(fp) ) {
         break ;
      }
      printf("%c", c);
   }
   fclose(fp);
   return(0);
}


- error handler
- stack traceback
- Int32.TryParse()
try catch finally
panic: how to write tests?

# Constants

- preprocessor?
Math.PI
true
false

compile-time evaluation of user-defined functions

# Enum
- just constants? define? data types?
- user defined ranges, or conditions?
Pascal:
  type
    cardsuit = (clubs, diamonds, hearts, spades);
    suit: cardsuit;
             value: 1 .. 13;
enum cardsuit { Clubs, Diamonds, Hearts, Spades };

# Python-like REPL (Read–eval–print loop)

# Memory Management

The parser needs to know what type of object it is

## Objects with one Reference

Unique pointer (like std::unique_ptr) to an object.
Use for temporary objects (eg. StringBuilder).
We could automatically call a function when it goes out of scope (RAII).
We can not share it or store more than one reference to it.
But we can pass it to a function, and the function can use it.
Or a function can return it.

a : new StringBuilder()
fun appendValue(a StringBuilder)

## Manually Managed Objects
Index & generation for global pool object (aka in-memory db).
Needs to be explicitly removed.
Unlike regular pointers, use-after-free is not possible,
because the runtime detects if the object was removed.
For debugging, we could enumerate all live objects.

root : new Node()
...
if root.key = key
  delete root
...
if not root
  print('Already deleted')
root.value # would results in "object deleted"
  -> can we use Node?

## Reference Counted Objects
Objects that are shared a lot.
Only possible for value objects, like string,
that do not have pointers to other objects.
Ref-countered pointer (like std::shared_ptr).
Constant (e.g. string constant) could be implemented
with a special counter value (integer.max, or 0).

## Value Type
For short strings.
b : StringShort

## String

- string constants (any constants) don't need ref counters
- string could be be ref counted
  because they don't have pointers
  *and* they are immutable
- we _could_ support interned strings (stored in hash table)
  but (unless if we always do that, and that would be slow),
  this would require a "s = s.intern()" call (like in Java)
  but this would still be ref counted

## GC

- we could allocate objects on the stack, but don't do that except for variables
- constants, where we just have pointers (never free up)
- objects where we have one pointer per object, and "move" logic
- ref counted objects (value objects) if they don't have out references
  .. make sure to increment / decrement only when _storing_ the reference,
  and not in function call parameters
- global array(s) of objects
- index into this array, plus generation
- bump the generation on each delete
- check the generation on each access
- may use ref counter
each object can only have one reference / pointer
... local variables count!
f() {
  a = <obj 1>
  g()
  a.x = 1
}
g() {
  delete a  // must not be allowed
}
... each access(!) must check the generation,
    _except_ if the generation may not have been was changed

preference of value-based datatypes allocated on the stack

https://news.ycombinator.com/item?id=40146615
Borrow Checking, RC, GC, and the Eleven () Other Memory Safety Approaches (verdagon.dev)

https://verdagon.dev/grimoire/grimoire

The Stack

special memory management code using arrays and generations and check if generation matches:
is it complicated? is it worth it?

- index into global array
- generation counter, incremented on delete
- pointer is index+generation
- delete is: call deconstructor, increment generation
- follow pointer is: global table, check if generation matches

ref (pointer)
https://v8.dev/blog/pointer-compression
https://en.wikipedia.org/wiki/Tagged_pointer
- locked
- purgeable
- strong / weak pointer
- smi (small integer)
malloc() provides 8-byte aligned memory addresses for 32-bit platforms, and 16-byte alignment for 64-bit platforms.

initializer, or memset

assert as a statement?
assert
assert(...)
if it's a function call, then the expression is always evaluated, but we do not want this
if assertTrue <statement>

must use return value
https://stackoverflow.com/questions/36938104/can-i-apply-must-use-to-a-function-result
Swift's behavior is reversed: we must explicitly annotate the function with @discardableResult

RAII ?
https://stackoverflow.com/questions/368385/implementing-raii-in-pure-c
void scoped(int * pvariable) {
int watched __attribute__((cleanup (scoped)));

https://borretti.me/article/introducing-austral
https://eev.ee/blog/2016/12/01/lets-stop-copying-c/

data compression / deflate:
https://news.ycombinator.com/item?id=47499262
puff.c (included in the zlib source)
https://github.com/madler/zlib/blob/develop/contrib/puff/puff.c

 */
public class Language {
}
