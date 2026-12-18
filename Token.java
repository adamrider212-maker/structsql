public class Token {
    public enum Type {
        KEYWORD,
        DATA_TYPE,
        IDENTIFIER,
        INT_LITERAL,
        REAL_LITERAL,
        STRING_LITERAL,
        OPERATOR,
        SEPARATOR,
        EOF,
        ERROR
    }

    public final Type type;
    public final String lexeme;
    public final int line;

    public Token(Type type, String lexeme, int line) {
        this.type = type;
        this.lexeme = lexeme;
        this.line = line;
    }

    public boolean isError() {
        return type == Type.ERROR;
    }

    @Override
    public String toString() {
        return String.format("Ligne %-2d | %-15s | %s", line, type, lexeme);
    }
}