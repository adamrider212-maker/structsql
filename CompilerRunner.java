
import java.nio.file.*;
import java.util.*;
import java.io.PrintStream;
import java.io.ByteArrayOutputStream;

public class CompilerRunner {

    public static void main(String[] args) {
        try {

            if (args.length < 1) {
                System.out.println("JAVA_ERROR:Fichier source manquant.");
                return;
            }

            String source = new String(
                Files.readAllBytes(Paths.get(args[0])), "UTF-8"
            );

            Lexer lexer = new Lexer(source);
            List<Token> tokens = lexer.scanTokens();

            for (Token t : tokens) {
                System.out.println(t.toString());
            }

            System.out.println("===TOKENS_END===");

            if (lexer.hasError(tokens)) {
                System.out.println(
                    "LEX_ERRORS:" + String.join("|||", lexer.getErrors(tokens))
                );
                return;
            }

            LL1 parser = new LL1();
            PrintStream oldOut = System.out;

            // Affichage DEBUT et SUIVANT
            ByteArrayOutputStream baosDebut = new ByteArrayOutputStream();
            PrintStream psDebut = new PrintStream(baosDebut, true, "UTF-8");

            System.setOut(psDebut);
            parser.printDebutSuivant();
            psDebut.flush();
            System.setOut(oldOut);

            System.out.println(
                "DEBUT_SUIVANT:" +
                baosDebut.toString("UTF-8").replace("\r\n", "|||")
                .replace("\n", "|||").trim()
            );

            // Affichage table LL1
            ByteArrayOutputStream baosTable = new ByteArrayOutputStream();
            PrintStream psTable = new PrintStream(baosTable, true, "UTF-8");

            System.setOut(psTable);
            parser.printTable();
            psTable.flush();
            System.setOut(oldOut);

            System.out.println(
                "TABLE_LL1:" +
                baosTable.toString("UTF-8").replace("\r\n", "|||")
                .replace("\n", "|||").trim()
            );

            // Analyse syntaxique
            ByteArrayOutputStream baosTrace = new ByteArrayOutputStream();
            PrintStream psTrace = new PrintStream(baosTrace, true, "UTF-8");

            System.setOut(psTrace);
            boolean syntaxOk = parser.parseWithStack(tokens, true);
            psTrace.flush();
            System.setOut(oldOut);

            System.out.println("SYNTAX_OK:" + syntaxOk);

            System.out.println(
                "TRACE:" +
                baosTrace.toString("UTF-8").replace("\r\n", "|||")
                .replace("\n", "|||").trim()
            );

            if (!syntaxOk) {
                return;
            }

            // Analyse semantique
            Semantic semantic = new Semantic();
            CodeGenC codegen = new CodeGenC();

            int i = 0;
            String progName = "Programme";

            if (tokens.size() > 1 &&
                tokens.get(0).lexeme.equals("PROGRAMME")) {

                progName = tokens.get(1).lexeme;
                i = 3;
            }

            while (i < tokens.size() &&
                   !tokens.get(i).lexeme.equals("FIN") &&
                   tokens.get(i).type != Token.Type.EOF) {

                Token t = tokens.get(i);

                // CREATE TABLE
                if (t.lexeme.equals("CREATE")) {

                    String tableName = tokens.get(i + 2).lexeme;
                    i += 4;

                    List<Semantic.Colonne> cols = new ArrayList<>();

                    while (i < tokens.size() &&
                           !tokens.get(i).lexeme.equals(")")) {

                        String colName = tokens.get(i).lexeme;
                        String colType = tokens.get(i + 1).lexeme.toUpperCase();

                        Integer size = null;
                        i += 2;

                        if (i < tokens.size() &&
                            tokens.get(i).lexeme.equals("[")) {

                            try {
                                size = Integer.parseInt(tokens.get(i + 1).lexeme);
                            } catch (Exception ex) {
                            }

                            i += 3;
                        }

                        cols.add(new Semantic.Colonne(colName, colType, size));

                        if (i < tokens.size() &&
                            tokens.get(i).lexeme.equals(",")) {
                            i++;
                        }
                    }

                    if (i < tokens.size() &&
                        tokens.get(i).lexeme.equals(")")) {
                        i++;
                    }

                    if (i < tokens.size() &&
                        tokens.get(i).lexeme.equals(";")) {
                        i++;
                    }

                    semantic.declarerTable(tableName, cols, t.line);
                }

                // INSERT INTO
                else if (t.lexeme.equals("INSERT")) {

                    String tableName = tokens.get(i + 2).lexeme;
                    i += 5;

                    List<Token.Type> types = new ArrayList<>();
                    List<String> vals = new ArrayList<>();

                    while (i < tokens.size() &&
                           !tokens.get(i).lexeme.equals(")")) {

                        types.add(tokens.get(i).type);
                        vals.add(tokens.get(i).lexeme);
                        i++;

                        if (i < tokens.size() &&
                            tokens.get(i).lexeme.equals(",")) {
                            i++;
                        }
                    }

                    if (i < tokens.size() &&
                        tokens.get(i).lexeme.equals(")")) {
                        i++;
                    }

                    if (i < tokens.size() &&
                        tokens.get(i).lexeme.equals(";")) {
                        i++;
                    }

                    semantic.verifierInsert(
                        tableName, types, vals, t.line
                    );
                }

                // SELECT
                else if (t.lexeme.equals("SELECT")) {

                    i++;

                    boolean etoile = i < tokens.size() &&
                                     tokens.get(i).lexeme.equals("*");

                    List<String> selCols = new ArrayList<>();

                    if (etoile) {
                        i++;
                    } else {

                        while (i < tokens.size() &&
                               !tokens.get(i).lexeme.equals("FROM")) {

                            selCols.add(tokens.get(i).lexeme);
                            i++;

                            if (i < tokens.size() &&
                                tokens.get(i).lexeme.equals(",")) {
                                i++;
                            }
                        }
                    }

                    String tableName = (i + 1 < tokens.size())
                                     ? tokens.get(i + 1).lexeme : "";

                    i += 2;

                    String colWhere = null;
                    String valWhere = null;
                    Token.Type typeWhere = null;

                    if (i < tokens.size() &&
                        tokens.get(i).lexeme.equals("WHERE")) {

                        colWhere = (i + 1 < tokens.size())
                                 ? tokens.get(i + 1).lexeme : "";

                        typeWhere = (i + 3 < tokens.size())
                                  ? tokens.get(i + 3).type : null;

                        valWhere = (i + 3 < tokens.size())
                                 ? tokens.get(i + 3).lexeme : "";

                        i += 4;
                    }

                    if (i < tokens.size() &&
                        tokens.get(i).lexeme.equals(";")) {
                        i++;
                    }

                    semantic.verifierSelect(
                        tableName,
                        etoile,
                        selCols,
                        colWhere,
                        typeWhere,
                        valWhere,
                        t.line
                    );
                }

                else {
                    i++;
                }
            }

            codegen.debutProgramme(progName, semantic.getTables());
            codegen.finProgramme();

            System.out.println(
                "SEM_ERRORS:" + String.join("|||", semantic.getErreurs())
            );

            // Sauvegarde du fichier C
            Path dossierSource = Paths.get(args[0])
                                      .toAbsolutePath()
                                      .getParent();

            Path fichierC = dossierSource.resolve(progName + ".c");

            codegen.sauvegarderFichier(fichierC.toString());

            System.out.println(
                "FICHIER_C:" + fichierC.toString()
            );

            // Preparation des tables pour l'interface
            StringBuilder json = new StringBuilder("{");

            for (Map.Entry<String, Semantic.Table> entry :
                 semantic.getTables().entrySet()) {

                json.append("\"").append(entry.getKey()).append("\":[");

                for (Semantic.Colonne c : entry.getValue().colonnes) {

                    json.append("{\"nom\":\"")
                        .append(c.nom)
                        .append("\",\"type\":\"")
                        .append(c.type)
                        .append("\",\"taille\":")
                        .append(c.taille == null ? "null" : c.taille)
                        .append("},");
                }

                if (json.charAt(json.length() - 1) == ',') {
                    json.deleteCharAt(json.length() - 1);
                }

                json.append("],");
            }

            if (json.length() > 1 &&
                json.charAt(json.length() - 1) == ',') {
                json.deleteCharAt(json.length() - 1);
            }

            json.append("}");

            System.out.println("TABLES:" + json.toString());

            System.out.println(
                "C_CODE:" +
                codegen.getCodeC().replace("\r\n", "|||")
                .replace("\n", "|||")
            );

        } catch (Exception e) {

            System.out.println("JAVA_ERROR:" + e.toString());
            e.printStackTrace();
        }
    }
}
