# ast-json-parser

Strict RFC 8259 recursive-descent JSON lexer, sealed AST parser, and RFC 6901 JSON Pointer query utility in Java 25 LTS with UTF-16 surrogate-pair verification, line/column diagnostic pointers, duplicate-key and nesting-depth guards, and a TeaVM AOT browser playground.

## System Intention & Functional Specification

`ast-json-parser` validates and parses raw UTF-8 JSON texts into an immutable Java 25 sealed AST hierarchy without external parsing dependencies:

- **Strict RFC 8259 Lexical Grammar:** Validates string escapes (`\"`, `\\`, `\/`, `\b`, `\f`, `\n`, `\r`, `\t`, `\uXXXX`), enforces paired UTF-16 high/low surrogates (`U+D800..U+DBFF` followed by `U+DC00..U+DFFF`), rejects unescaped control bytes (`< 0x20`), and rejects leading zeros (`01`), bare decimal points (`1.`), and incomplete exponents (`1e+`).
- **Sealed Immutable AST & Hardened Recursion:** Models parsed documents via a `sealed interface JsonNode` (`ObjectNode`, `ArrayNode`, `StringNode`, `NumberNode`, `BooleanNode`, `NullNode`), enforcing configurable `--max-depth` nesting caps and optional `--strict-keys` duplicate property rejection.
- **RFC 6901 JSON Pointer Resolution:** Evaluates `/path/to/0` pointers across nested objects and arrays with `~1` (`/`) and `~0` (`~`) unescaping and leading-zero array index rejection.
- **Dual JVM & Browser Execution:** Compiles natively on Java 25 LTS for CLI pipelines and AOT-compiles the Java lexer/parser classes to JavaScript via TeaVM (`mvn -Ppages process-classes`) for the static GitHub Pages playground.

## Architecture & Data Flow

```text
  UTF-8 JSON Input
         |
         v
 +----------------------------------------------------------+
 |                     ast-json-parser                      |
 |                                                          |
 |  +----------------------+    +------------------------+  |
 |  | JsonLexer            |--->| Token Stream           |  |
 |  | - Line/Col Tracking  |    | (Position-Stamped)     |  |
 |  | - UTF-16 Surrogates  |    +-----------+------------+  |
 |  +----------------------+                |               |
 |                                          v               |
 |  +----------------------+    +------------------------+  |
 |  | JsonPointer & Tree   |<---| JsonParser (LL(1))     |  |
 |  | - RFC 6901 /a~1b/0   |    | - MaxDepth Guard       |  |
 |  | - Compact Serializer |    | - --strict-keys Check  |  |
 |  +----------------------+    +------------------------+  |
 +----------------------------------------------------------+
```

## Module Responsibilities

| Module / File | Responsibility |
| :--- | :--- |
| `JsonLexer.java` | Character-by-character RFC 8259 scanner tracking `(line, column, offset)` and decoding UTF-16 surrogate escape pairs. |
| `JsonNode.java` | Sealed AST hierarchy (`ObjectNode`, `ArrayNode`, `StringNode`, `NumberNode`, `BooleanNode`, `NullNode`) and compact serializer. |
| `JsonParser.java` | Recursive-descent LL(1) parser enforcing trailing-comma bans, trailing-token rejection, nesting caps, and duplicate-key policy. |
| `JsonPointer.java` | RFC 6901 pointer resolver (`~0`/`~1` unescaping) and ASCII box-drawing AST visualizer. |
| `demo/DemoEngine.java` | Pure-Java evaluation harness shared between `--demo` CLI execution and TeaVM browser dispatch. |
| `src/teavm/java/.../WebBridge.java` | TeaVM `@JSFunctor` bridge binding `DemoEngine::dispatchJson` to `window.jmjDemoDispatch` during `-Ppages` builds. |
| `cli/Main.java` | Command-line entrypoint supporting `--strict-keys`, `--max-depth`, `--pointer`, `--tokens`, `--tree`, and `--demo`. |

## Design Decisions & Trade-offs

- **Preserving Raw Numeric Lexemes Alongside `double`:** `NumberNode(String rawText, double doubleValue)` validates IEEE-754 finite range while preserving the original source lexeme (`rawText`) so 64-bit integer IDs and high-precision decimals re-serialize without floating-point drift.
- **Explicit Depth Parameter vs. Unbounded JVM Stack Recursion:** Deeply nested attacker payloads (`[[[[...]]]]`) can trigger `StackOverflowError` crashes before normal exception handlers fire; bounding `depth <= maxDepth` (`512` default) converts stack-exhaustion inputs into deterministic `JsonSyntaxException` diagnostics.
- **Isolated `src/teavm/java` Source Root:** Keeping `org.teavm.jso.*` annotations inside the `pages` Maven profile keeps the primary Java 25 CLI artifact dependency-free.

## Time & Space Complexity

*Note: Complexity reflects an input document of $N$ characters, $T$ tokens, AST depth $D$, and pointer path depth $P$.*

| Operation | Time Complexity | Space Complexity |
| :--- | :--- | :--- |
| Lexical Scanning (`tokenize`) | $O(N)$ single pass | $O(T + N)$ token list |
| Recursive-Descent Parse | $O(T)$ | $O(N + D)$ AST nodes + bounded call stack |
| RFC 6901 JSON Pointer Lookup | $O(P)$ hash/index lookups | $O(P)$ path segments |

## Edge Cases Handled

- **Unpaired UTF-16 Surrogates:** Rejects lone high surrogates (`\uD83D` not followed by `\uDC00..\uDFFF`) and lone low surrogates (`\uDE80`) with exact escape coordinates.
- **Trailing Commas & Trailing Garbage:** Rejects `[1,]`, `{"a":1,}`, and `{"a":1} extra` per RFC 8259.
- **Duplicate Object Keys (`--strict-keys`):** Flags privilege-escalation duplicate key payloads (`{"role":"user","role":"admin"}`) when strict key enforcement is enabled.
- **RFC 6901 Leading-Zero Array Indices:** Rejects `/arr/01` per RFC 6901 Section 4 while allowing `/arr/0`.

## Usage & Verification Commands

```bash
# Compile with strict warnings, run JUnit 5 suite, and package executable JAR
make lint
make test
make build

# Run self-contained CLI AST & error-diagnostics walkthrough
make demo

# Build static GitHub Pages TeaVM bundle (./dist)
make build-pages

# Query a JSON file with strict duplicate-key checking and JSON Pointer
java -jar target/ast-json-parser.jar --strict-keys --pointer /features/1 sample.json
```

## Key Engineering Learnings

- **Order of `~1` Before `~0` Unescaping in RFC 6901:** Unescaping `~0` (`~`) prior to `~1` (`/`) corrupts `~01` into `/` instead of `~1`; replacing `~1` first and `~0` second preserves literal `~1` property names.
- **Two-Character Lookahead on High Surrogates:** Validating surrogate pairs directly inside the lexer prevents malformed UTF-16 code units from reaching downstream AST consumers.
