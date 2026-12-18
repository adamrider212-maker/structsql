import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class Lexer {
    private static final Set<String> KEYWORDS = Set.of(
        "PROGRAMME", "FIN", "CREATE", "TABLE",
        "INSERT", "INTO", "VALUES", "SELECT", "FROM", "WHERE"
    );

    private static final Set<String> DATA_TYPES = Set.of(
        "INTEGER", "REAL", "STRING", "String", "string"
    );

    private static final Set<String> TWO_CHAR_OPS = Set.of(
        "!=", "<=", ">="
    );

    private static final Set<Character> ONE_CHAR_OPS = Set.of(
        '=', '<', '>'
    );

    private static final Set<Character> SEPARATORS = Set.of(
        ';', ',', '(', ')', '[', ']','*'
    );

    private final String source;
    private int pos = 0;
    private int line = 1;

    public Lexer(String source) {
        this.source = source != null ? source : "";
    }

    public List<Token> scanTokens() {
        List<Token> tokens = new ArrayList<>();
        int len = source.length();

        while (pos < len) {
            char current = source.charAt(pos);

            if (current == ' ' || current == '\t' || current == '\r') {
                pos++;
            } else if (current == '\n') {
                line++;
                pos++;
            } else if (Character.isLetter(current)) {
                tokens.add(scanWord(len));
            } else if (Character.isDigit(current)) {
                tokens.add(scanNumber(len));
            } else if (current == '\'') {
                tokens.add(scanString(len));
            } else if (pos + 1 < len && TWO_CHAR_OPS.contains(source.substring(pos, pos + 2))) {
                tokens.add(new Token(Token.Type.OPERATOR, source.substring(pos, pos + 2), line));
                pos += 2;
            } else if (ONE_CHAR_OPS.contains(current)) {
                tokens.add(new Token(Token.Type.OPERATOR, String.valueOf(current), line));
                pos++;
            } else if (SEPARATORS.contains(current)) {
                tokens.add(new Token(Token.Type.SEPARATOR, String.valueOf(current), line));
                pos++;
            } else {
                tokens.add(new Token(Token.Type.ERROR, "Caractere invalide '" + current + "'", line));
                pos++;
            }
        }

        tokens.add(new Token(Token.Type.EOF, "EOF", line));
        return tokens;
    }

   private Token scanWord(int len) {
    int start = pos;

    while (pos < len && (Character.isLetterOrDigit(source.charAt(pos))
            || source.charAt(pos) == '_')) {
        pos++;
    }

    String word = source.substring(start, pos);

    if (KEYWORDS.contains(word)) {
        return new Token(Token.Type.KEYWORD, word, line);
    }

    if (DATA_TYPES.contains(word.toUpperCase())) {
        return new Token(Token.Type.DATA_TYPE, word.toUpperCase(), line);
    }

    return new Token(Token.Type.IDENTIFIER, word, line);
}

    private Token scanNumber(int len) {
        int start = pos;
        boolean isReal = false;

        while (pos < len && Character.isDigit(source.charAt(pos))) {
            pos++;
        }

        if (pos < len && source.charAt(pos) == '.'
                && pos + 1 < len && Character.isDigit(source.charAt(pos + 1))) {
            isReal = true;
            pos++;
            while (pos < len && Character.isDigit(source.charAt(pos))) {
                pos++;
            }
        }

        String num = source.substring(start, pos);
        return new Token(
            isReal ? Token.Type.REAL_LITERAL : Token.Type.INT_LITERAL,
            num,
            line
        );
    }

    private Token scanString(int len) {
        int startLine = line;
        pos++; 
        StringBuilder sb = new StringBuilder();
        boolean closed = false;

        while (pos < len) {
            char ch = source.charAt(pos);
            if (ch == '\'') {
                closed = true;
                pos++; 
                break;
            }
            if (ch == '\n') {
                line++;
            }
            sb.append(ch);
            pos++;
        }

        if (closed) {
            return new Token(Token.Type.STRING_LITERAL, sb.toString(), startLine);
        }
        return new Token(Token.Type.ERROR, "Chaine non fermee: '" + sb, startLine);
    }

    public boolean hasError(List<Token> tokens) {
        for (Token t : tokens) {
            if (t.isError()) {
                return true;
            }
        }
        return false;
    }

    public List<String> getErrors(List<Token> tokens) {
        List<String> errors = new ArrayList<>();
        for (Token t : tokens) {
            if (t.isError()) {
                errors.add("Erreur lexicale [Ligne " + t.line + "]: " + t.lexeme);
            }
        }
        return errors;
    }

    public static void main(String[] args) {
        String sample =
            "PROGRAMME Universite;\n" +
            "CREATE TABLE Etudiant (id INTEGER, nom string [20], age INTEGER, moyenne REAL);\n" +
            "INSERT INTO Etudiant VALUES (1, 'benali', 21, 14.5);\n" +
            "SELECT  FROM Etudiant WHERE age > 20;\n" +
            "FIN\n";

        Lexer lexer = new Lexer(sample);
        List<Token> tokens = lexer.scanTokens();

        for (Token token : tokens) {
            System.out.println(token);
        }

        if (lexer.hasError(tokens)) {
            System.out.println("\n--- ERREURS ---");
            for (String err : lexer.getErrors(tokens)) {
                System.out.println(err);
            }
        }
    }
}