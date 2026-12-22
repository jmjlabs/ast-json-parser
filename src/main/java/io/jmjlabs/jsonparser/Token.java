package io.jmjlabs.jsonparser;

public record Token(
        TokenType type,
        String lexeme,
        int line,
        int column,
        int offset
) {}
