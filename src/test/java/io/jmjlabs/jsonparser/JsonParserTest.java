package io.jmjlabs.jsonparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jmjlabs.jsonparser.demo.DemoEngine;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JsonParserTest {

    @Test
    void parsesValidRFC8259TypesAndSurrogatePairs() {
        String raw = "{"
                + "\"str\": \"line\\n\\t\\uD83D\\uDE80\","
                + "\"int\": -42,"
                + "\"float\": 3.1415e+2,"
                + "\"bools\": [true, false, null],"
                + "\"emptyObj\": {},"
                + "\"emptyArr\": []"
                + "}";
        JsonNode root = JsonParser.parse(raw, new JsonParser.Options(32, true));
        assertTrue(root instanceof JsonNode.ObjectNode);

        Optional<JsonNode> rocket = JsonPointer.resolve(root, "/str");
        assertTrue(rocket.isPresent());
        assertEquals("line\n\t\uD83D\uDE80", ((JsonNode.StringNode) rocket.get()).value());

        Optional<JsonNode> elem = JsonPointer.resolve(root, "/bools/1");
        assertTrue(elem.isPresent());
        assertFalse(((JsonNode.BooleanNode) elem.get()).value());
    }

    @Test
    void rejectsTrailingCommasLeadingZerosUnescapedControlsAndBrokenSurrogates() {
        String[] malformed = {
                "",
                "{",
                "[1, 2,]",
                "{\"a\": 1,}",
                "01",
                "-01",
                "1.",
                "1e+",
                "\"raw\nnewline\"",
                "\"\\uD83D\"",
                "\"\\uDE80\"",
                "{\"a\": 1} trailing",
                "{unquoted: 1}",
                "True"
        };
        for (String input : malformed) {
            assertThrows(JsonSyntaxException.class, () -> JsonParser.parse(input), "Expected rejection for: " + input);
        }
    }

    @Test
    void enforcesMaxDepthAndStrictDuplicateKeyChecks() {
        String deep = "[[[[[[1]]]]]]";
        assertThrows(JsonSyntaxException.class, () -> JsonParser.parse(deep, new JsonParser.Options(3, false)));

        String dup = "{\"k\": 1, \"k\": 2}";
        JsonNode allowedByDefault = JsonParser.parse(dup, new JsonParser.Options(16, false));
        assertEquals("2", JsonNode.toCompactJson(JsonPointer.resolve(allowedByDefault, "/k").orElseThrow()));

        assertThrows(JsonSyntaxException.class, () -> JsonParser.parse(dup, new JsonParser.Options(16, true)));
    }

    @Test
    void resolvesEscapedJsonPointerTildeAndSlashTokens() {
        String doc = "{\"a/b\": {\"m~n\": [\"zero\", \"one\"]}}";
        JsonNode root = JsonParser.parse(doc);
        Optional<JsonNode> hit = JsonPointer.resolve(root, "/a~1b/m~0n/1");
        assertTrue(hit.isPresent());
        assertEquals("\"one\"", JsonNode.toCompactJson(hit.get()));
        assertTrue(JsonPointer.resolve(root, "/a~1b/m~0n/01").isEmpty());
    }

    @Test
    void demoEngineProducesValidJsonAndCliWalkthrough() {
        DemoEngine engine = new DemoEngine();
        String resp = engine.dispatchJson("{\"source\":\"{\\\"ok\\\":[1,2]}\",\"pointer\":\"/ok/1\",\"strict_keys\":\"true\"}");
        assertTrue(resp.contains("\"valid\":true"));
        assertTrue(resp.contains("\"pointer_result\":\"2\""));
        assertTrue(DemoEngine.runCliDemo().contains("Strict RFC 8259 Rejection"));
    }
}
