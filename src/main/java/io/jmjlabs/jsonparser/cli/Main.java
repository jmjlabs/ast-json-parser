package io.jmjlabs.jsonparser.cli;

import io.jmjlabs.jsonparser.JsonLexer;
import io.jmjlabs.jsonparser.JsonNode;
import io.jmjlabs.jsonparser.JsonParser;
import io.jmjlabs.jsonparser.JsonPointer;
import io.jmjlabs.jsonparser.JsonSyntaxException;
import io.jmjlabs.jsonparser.Token;
import io.jmjlabs.jsonparser.demo.DemoEngine;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        boolean strictKeys = false;
        boolean showTokens = false;
        boolean showTree = false;
        int maxDepth = 512;
        String pointer = null;
        String filePath = null;

        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--demo", "-demo" -> {
                    System.out.print(DemoEngine.runCliDemo());
                    return;
                }
                case "--strict-keys" -> strictKeys = true;
                case "--tokens" -> showTokens = true;
                case "--tree" -> showTree = true;
                case "--max-depth" -> {
                    if (i + 1 >= args.length) {
                        System.err.println("ast-json-parser: missing integer for --max-depth");
                        System.exit(2);
                    }
                    maxDepth = Integer.parseInt(args[++i]);
                }
                case "--pointer", "-p" -> {
                    if (i + 1 >= args.length) {
                        System.err.println("ast-json-parser: missing path for --pointer");
                        System.exit(2);
                    }
                    pointer = args[++i];
                }
                default -> {
                    if (a.startsWith("-")) {
                        System.err.println("ast-json-parser: unknown option " + a);
                        System.exit(2);
                    }
                    filePath = a;
                }
            }
        }

        try {
            String source = filePath != null
                    ? Files.readString(Path.of(filePath), StandardCharsets.UTF_8)
                    : new String(System.in.readAllBytes(), StandardCharsets.UTF_8);

            if (showTokens) {
                List<Token> tokens = new JsonLexer(source).tokenize();
                for (Token t : tokens) {
                    System.out.println(t.line() + ":" + t.column() + "\t" + t.type() + "\t" + t.lexeme());
                }
            }

            JsonNode ast = JsonParser.parse(source, new JsonParser.Options(maxDepth, strictKeys));
            if (pointer != null) {
                Optional<JsonNode> hit = JsonPointer.resolve(ast, pointer);
                if (hit.isEmpty()) {
                    System.err.println("ast-json-parser: pointer not found: " + pointer);
                    System.exit(1);
                }
                System.out.println(JsonNode.toCompactJson(hit.get()));
                return;
            }
            if (showTree) {
                System.out.println(JsonPointer.renderAstTree(ast));
            } else if (!showTokens) {
                System.out.println(JsonNode.toCompactJson(ast));
            }
        } catch (JsonSyntaxException ex) {
            System.err.println("Invalid JSON: " + ex.getMessage());
            System.exit(1);
        } catch (IOException ex) {
            System.err.println("I/O error: " + ex.getMessage());
            System.exit(2);
        }
    }
}
