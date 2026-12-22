package io.jmjlabs.jsonparser.demo;

import io.jmjlabs.jsonparser.JsonLexer;
import io.jmjlabs.jsonparser.JsonNode;
import io.jmjlabs.jsonparser.JsonParser;
import io.jmjlabs.jsonparser.JsonPointer;
import io.jmjlabs.jsonparser.JsonSyntaxException;
import io.jmjlabs.jsonparser.Token;
import java.util.List;
import java.util.Optional;

public final class DemoEngine {

    public String dispatchJson(String requestJson) {
        String source = extractField(requestJson, "source", "{\"catalog\":\"jmjlabs\",\"count\":109}");
        String pointer = extractField(requestJson, "pointer", "");
        boolean strictKeys = "true".equalsIgnoreCase(extractField(requestJson, "strict_keys", "true"));
        int maxDepth = parseIntSafe(extractField(requestJson, "max_depth", "64"), 64);

        try {
            List<Token> tokens = new JsonLexer(source).tokenize();
            JsonNode ast = JsonParser.parse(source, new JsonParser.Options(maxDepth, strictKeys));
            String astTree = JsonPointer.renderAstTree(ast);
            String pointerResult = "";
            if (!pointer.isEmpty()) {
                Optional<JsonNode> hit = JsonPointer.resolve(ast, pointer);
                pointerResult = hit.map(JsonNode::toCompactJson).orElse("(not found)");
            }

            StringBuilder tokPreview = new StringBuilder();
            int cap = Math.min(tokens.size(), 40);
            for (int i = 0; i < cap; i++) {
                Token t = tokens.get(i);
                tokPreview.append("[").append(t.line()).append(":").append(t.column()).append("] ")
                        .append(t.type()).append(" ").append(t.lexeme()).append("\n");
            }

            int nodeCount = countNodes(ast);
            StringBuilder resp = new StringBuilder();
            resp.append("{\"valid\":true");
            resp.append(",\"token_count\":").append(tokens.size());
            resp.append(",\"node_count\":").append(nodeCount);
            resp.append(",\"root_type\":");
            appendJsonString(ast.typeName(), resp);
            resp.append(",\"pointer_result\":");
            appendJsonString(pointerResult, resp);
            resp.append(",\"ast_tree\":");
            appendJsonString(astTree, resp);
            resp.append(",\"tokens_trace\":");
            appendJsonString(tokPreview.toString().trim(), resp);
            resp.append("}");
            return resp.toString();
        } catch (JsonSyntaxException ex) {
            StringBuilder resp = new StringBuilder();
            resp.append("{\"valid\":false");
            resp.append(",\"error\":");
            appendJsonString(ex.getMessage(), resp);
            resp.append(",\"line\":").append(ex.line());
            resp.append(",\"column\":").append(ex.column());
            resp.append("}");
            return resp.toString();
        } catch (RuntimeException ex) {
            StringBuilder resp = new StringBuilder();
            resp.append("{\"valid\":false,\"error\":");
            appendJsonString(ex.getMessage() == null ? "error" : ex.getMessage(), resp);
            resp.append("}");
            return resp.toString();
        }
    }

    public static String runCliDemo() {
        StringBuilder out = new StringBuilder();
        out.append("=== ast-json-parser RFC 8259 Lexer, AST & JSON Pointer Demonstration ===\n\n");

        String sample = "{\"architect\":\"Jinto Josan\",\"java\":25,\"modules\":[\"lexer\",\"ast\",\"pointer\"],\"emoji\":\"\\uD83D\\uDE80\"}";
        JsonNode root = JsonParser.parse(sample, new JsonParser.Options(64, true));
        out.append("--- 1. Parsed AST Hierarchy ---\n").append(JsonPointer.renderAstTree(root)).append("\n\n");
        out.append("--- 2. RFC 6901 JSON Pointer (/modules/1) ---\n")
                .append(JsonPointer.resolve(root, "/modules/1").map(JsonNode::toCompactJson).orElse("none"))
                .append("\n\n");

        out.append("--- 3. Strict RFC 8259 Rejection Diagnostics ---\n");
        String[] invalid = {
                "{\"trailing\": 1,}",
                "{\"leadingZero\": 012}",
                "{\"dup\": 1, \"dup\": 2}"
        };
        for (String bad : invalid) {
            try {
                JsonParser.parse(bad, new JsonParser.Options(64, true));
            } catch (JsonSyntaxException ex) {
                out.append("  Input: ").append(bad).append("\n  Error: ").append(ex.getMessage()).append("\n");
            }
        }
        return out.toString();
    }

    private static int countNodes(JsonNode n) {
        if (n instanceof JsonNode.ObjectNode obj) {
            int sum = 1;
            for (JsonNode child : obj.members().values()) {
                sum += countNodes(child);
            }
            return sum;
        }
        if (n instanceof JsonNode.ArrayNode arr) {
            int sum = 1;
            for (JsonNode child : arr.elements()) {
                sum += countNodes(child);
            }
            return sum;
        }
        return 1;
    }

    public static String extractField(String json, String key, String fallback) {
        try {
            JsonNode root = JsonParser.parse(json);
            if (root instanceof JsonNode.ObjectNode obj) {
                JsonNode val = obj.members().get(key);
                if (val instanceof JsonNode.StringNode s) {
                    return s.value();
                }
                if (val instanceof JsonNode.NumberNode n) {
                    return n.rawText();
                }
                if (val instanceof JsonNode.BooleanNode b) {
                    return Boolean.toString(b.value());
                }
            }
        } catch (RuntimeException ignored) {
            // default fallback
        }
        return fallback;
    }

    private static int parseIntSafe(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static void appendJsonString(String s, StringBuilder sb) {
        sb.append('"');
        if (s != null) {
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            sb.append("\\u00");
                            sb.append(Character.forDigit((c >> 4) & 0xF, 16));
                            sb.append(Character.forDigit(c & 0xF, 16));
                        } else {
                            sb.append(c);
                        }
                    }
                }
            }
        }
        sb.append('"');
    }
}
