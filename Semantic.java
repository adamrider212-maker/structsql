import java.util.*;

public class Semantic {

    static class Colonne {
        String nom;
        String type; 
        Integer taille; 

        Colonne(String nom, String type, Integer taille) {
            this.nom = nom;
            this.type = type.toUpperCase();
            this.taille = taille;
        }
    }

    static class Table {
        String nom;
        List<Colonne> colonnes = new ArrayList<>();

        Table(String nom) {
            this.nom = nom;
        }

        Colonne getColonne(String nomCol) {
            for (Colonne c : colonnes) {
                if (c.nom.equals(nomCol)) return c;
            }
            return null;
        }
    }

    private Map<String, Table> tables = new LinkedHashMap<>();
    private List<String> erreurs = new ArrayList<>();

    public Map<String, Table> getTables() {
        return tables;
    }

    public List<String> getErreurs() {
        return erreurs;
    }

    public boolean aDesErreurs() {
        return !erreurs.isEmpty();
    }

    private void ajouterErreur(String msg, int ligne) {
        erreurs.add("Erreur semantique [Ligne " + ligne + "]: " + msg);
    }

    public void declarerTable(String nomTable, List<Colonne> cols, int ligne) {
        if (tables.containsKey(nomTable)) {
            ajouterErreur("Table '" + nomTable + "' deja declaree", ligne);
            return;
        }
        Table t = new Table(nomTable);
        for (Colonne c : cols) {
            if (t.getColonne(c.nom) != null) {
                ajouterErreur("Colonne '" + c.nom + "' dupliquee dans '" + nomTable + "'", ligne);
                continue;
            }
            if (c.taille != null && c.taille <= 0) {
                ajouterErreur("Taille invalide pour '" + c.nom + "'", ligne);
                continue;
            }
            t.colonnes.add(c);
        }
        tables.put(nomTable, t);
    }

    public void verifierInsert(String nomTable, List<Token.Type> typesVal, List<String> vals, int ligne) {
        Table t = tables.get(nomTable);
        if (t == null) {
            ajouterErreur("Table '" + nomTable + "' non declaree", ligne);
            return;
        }
        if (vals.size() != t.colonnes.size()) {
            ajouterErreur("Nombre de valeurs (" + vals.size() + ") != colonnes (" + t.colonnes.size() + ")", ligne);
            return;
        }
        for (int i = 0; i < t.colonnes.size(); i++) {
            Colonne c = t.colonnes.get(i);
            verifierType(c, typesVal.get(i), vals.get(i), ligne);
        }
    }

    public void verifierSelect(String nomTable, boolean etoile, List<String> cols, String colWhere, Token.Type typeValWhere, String valWhere, int ligne) {
        Table t = tables.get(nomTable);
        if (t == null) {
            ajouterErreur("Table '" + nomTable + "' non declaree", ligne);
            return;
        }
        if (!etoile) {
            for (String col : cols) {
                if (t.getColonne(col) == null) {
                    ajouterErreur("Colonne '" + col + "' inexistante dans '" + nomTable + "'", ligne);
                }
            }
        }
        if (colWhere != null) {
            Colonne cw = t.getColonne(colWhere);
            if (cw == null) {
                ajouterErreur("Colonne '" + colWhere + "' inexistante dans WHERE", ligne);
            } else {
                verifierType(cw, typeValWhere, valWhere, ligne);
            }
        }
    }

    private void verifierType(Colonne c, Token.Type typeLit, String val, int ligne) {
        switch (c.type) {
            case "INTEGER":
                if (typeLit != Token.Type.INT_LITERAL) {
                    ajouterErreur("Type INTEGER attendu pour '" + c.nom + "'", ligne);
                }
                break;
            case "REAL":
                if (typeLit != Token.Type.REAL_LITERAL && typeLit != Token.Type.INT_LITERAL) {
                    ajouterErreur("Type REAL attendu pour '" + c.nom + "'", ligne);
                }
                break;
            case "STRING":
                if (typeLit != Token.Type.STRING_LITERAL) {
                    ajouterErreur("Type STRING attendu pour '" + c.nom + "'", ligne);
                } else if (c.taille != null && val.length() > c.taille) {
                    ajouterErreur("Chaine trop longue pour '" + c.nom + "' (max " + c.taille + ")", ligne);
                }
                break;
        }
    }
}