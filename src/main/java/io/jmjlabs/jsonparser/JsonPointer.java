package io.jmjlabs.jsonparser;

import java.util.Optional;

public final class JsonPointer {
    private JsonPointer() {}

    public static Optional<JsonNode> resolve(JsonNode root, String pointer) {
        if (pointer == null || pointer.isEmpty()) {
            return Optional.of(root);
        }
        if (!pointer.startsWith("/")) {
            throw new IllegalArgumentException("RFC 6901 JSON Pointer must be empty or begin with '/'");
        }
        String[] rawTokens = pointer.substring(1).split("/", -1);
        JsonNode cur = root;
        for (String raw : rawTokens) {
            String key = raw.replace("~1", "/").replace("~0", "~");
            if (cur instanceof JsonNode.ObjectNode obj) {
                cur = obj.members().get(key);
                if (cur == null) {
                    return Optional.empty();
                }
            } else if (cur instanceof JsonNode.ArrayNode arr) {
                if (key.length() > 1 && key.charAt(0) == '0') {
                    return Optional.empty();
                }
                int idx;
                try {
                    idx = Integer.parseInt(key);
                } catch (NumberFormatException ex) {
                    return Optional.empty();
                }
                if (idx < 0 || idx >= arr.elements().size()) {
                    return Optional.empty();
                }
                cur = arr.elements().get(idx);
            } else {
                return Optional.empty();
            }
        }
        return Optional.of(cur);
    }

    public static String renderAstTree(JsonNode root) {
        StringBuilder sb = new StringBuilder();
        renderNode(root, "", true, "$", sb);
        return sb.toString().trim();
    }

    private static void renderNode(JsonNode node, String prefix, boolean isLast, String label, StringBuilder sb) {
        String connector = prefix.isEmpty() ? "" : (isLast ? "└── " : "├── ");
        sb.append(prefix).append(connector).append(label).append(" : ");

        if (node instanceof JsonNode.ObjectNode obj) {
            sb.append("ObjectNode(").append(obj.members().size()).append(" keys)\n");
            String nextPrefix = prefix + (prefix.isEmpty() ? "" : (isLast ? "    " : "│   "));
            int idx = 0;
            int total = obj.members().size();
            for (var entry : obj.members().entrySet()) {
                idx++;
                renderNode(entry.getValue(), nextPrefix, idx == total, "\"" + entry.getKey() + "\"", sb);
            }
        } else if (node instanceof JsonNode.ArrayNode arr) {
            sb.append("ArrayNode(").append(arr.elements().size()).append(" items)\n");
            String nextPrefix = prefix + (prefix.isEmpty() ? "" : (isLast ? "    " : "│   "));
            for (int i = 0; i < arr.elements().size(); i++) {
                renderNode(arr.elements().get(i), nextPrefix, i == arr.elements().size() - 1, "[" + i + "]", sb);
            }
        } else if (node instanceof JsonNode.StringNode s) {
            sb.append("StringNode(");
            JsonNode.writeEscapedString(s.value(), sb);
            sb.append(")\n");
        } else if (node instanceof JsonNode.NumberNode n) {
            sb.append("NumberNode(").append(n.rawText()).append(")\n");
        } else if (node instanceof JsonNode.BooleanNode b) {
            sb.append("BooleanNode(").append(b.value()).append(")\n");
        } else {
            sb.append("NullNode\n");
        }
    }
}
