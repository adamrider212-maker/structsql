import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

public class CodeGenC {

    private StringBuilder sb = new StringBuilder();

    public void debutProgramme(String nomProg, Map<String, Semantic.Table> tables) {
        sb.append("// Genere automatiquement depuis StructSQL: ").append(nomProg).append("\n");
        sb.append("#include <stdio.h>\n");
        sb.append("#include <string.h>\n\n");

        for (Semantic.Table t : tables.values()) {
            sb.append("typedef struct {\n");
            for (Semantic.Colonne c : t.colonnes) {
                if (c.type.equals("INTEGER")) {
                    sb.append("    int ").append(c.nom).append(";\n");
                } else if (c.type.equals("REAL")) {
                    sb.append("    double ").append(c.nom).append(";\n");
                } else {
                    int len = (c.taille != null) ? c.taille + 1 : 101;
                    sb.append("    char ").append(c.nom).append("[").append(len).append("];\n");
                }
            }
            sb.append("} ").append(t.nom).append(";\n\n");
        }

        sb.append("int main() {\n");
    }

    public void ajouterInsert(String nomTable, Semantic.Table table, List<Token.Type> types, List<String> vals) {
        sb.append("    // INSERT INTO ").append(nomTable).append("\n");
        sb.append("    ").append(nomTable).append(" row_").append(nomTable).append(" = {");

        for (int i = 0; i < vals.size(); i++) {
            if (i > 0) sb.append(", ");
            if (types.get(i) == Token.Type.STRING_LITERAL) {
                sb.append("\"").append(vals.get(i)).append("\"");
            } else {
                sb.append(vals.get(i));
            }
        }
        sb.append("};\n");
        sb.append("    printf(\"Ligne inseree dans ").append(nomTable).append("\\n\");\n\n");
    }

    public void ajouterSelect(String nomTable, Semantic.Table table, boolean etoile, List<String> cols,
                              String colWhere, String opWhere, Token.Type typeValWhere, String valWhere) {
        sb.append("    // SELECT ");
        sb.append(etoile ? "*" : String.join(", ", cols));
        sb.append(" FROM ").append(nomTable).append("\n");

        if (colWhere != null) {
            String rhs = (typeValWhere == Token.Type.STRING_LITERAL) ? "\"" + valWhere + "\"" : valWhere;
            String cOp = opWhere.equals("=") ? "==" : opWhere;
            sb.append("    if (row_").append(nomTable).append(".").append(colWhere)
              .append(" ").append(cOp).append(" ").append(rhs).append(") {\n");
            sb.append("        printf(\"Match condition sur ").append(nomTable).append("\\n\");\n");
            sb.append("    }\n\n");
        }
    }

    public void finProgramme() {
        sb.append("    return 0;\n");
        sb.append("}\n");
    }

    public String getCodeC() {
        return sb.toString();
    }

    public void sauvegarderFichier(String chemin) throws IOException {
        try (FileWriter fw = new FileWriter(chemin)) {
            fw.write(sb.toString());
        }
    }
}