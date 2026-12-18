
import java.util.*;

public class LL1 {

    private static final String EPS = "eps";
    private static final String END = "$";

    static class Rule {
        String gauche;
        List<String> droite;

        Rule(String gauche, String... droite) {
            this.gauche = gauche;
            this.droite = Arrays.asList(droite);
        }

        public String toString() {
            return gauche + " -> " + String.join(" ", droite);
        }
    }

    private List<String> nonTerminaux = new ArrayList<>();
    private Set<String> terminaux = new LinkedHashSet<>();
    private List<Rule> rules = new ArrayList<>();

    private Map<String, Set<String>> debut = new LinkedHashMap<>();
    private Map<String, Set<String>> suivant = new LinkedHashMap<>();

    private Map<String, Map<String, Rule>> table = new LinkedHashMap<>();

    private boolean isLL1 = true;

    public LL1() {
        buildGrammar();
        computeDebut();
        computeSuivant();
        buildTable();
    }

    private void addRule(String gauche, String... droite) {
        if (!nonTerminaux.contains(gauche)) {
            nonTerminaux.add(gauche);
        }

        rules.add(new Rule(gauche, droite));
    }

    private void buildGrammar() {

        addRule("Prog", "PROGRAMME", "ID", ";", "Decls", "Stmts", "FIN");

        addRule("Decls", "Decl", "Decls");
        addRule("Decls", EPS);

        addRule("Decl", "CREATE", "TABLE", "ID", "(", "AttrList", ")", ";");

        addRule("AttrList", "Attr", "AttrList2");

        addRule("AttrList2", ",", "Attr", "AttrList2");
        addRule("AttrList2", EPS);

        addRule("Attr", "ID", "Type", "OptSize");

        addRule("Type", "INTEGER");
        addRule("Type", "REAL");
        addRule("Type", "STRING");

        addRule("OptSize", "[", "INT_LIT", "]");
        addRule("OptSize", EPS);

        addRule("Stmts", "Stmt", "Stmts");
        addRule("Stmts", EPS);

        addRule("Stmt", "InsertStmt");
        addRule("Stmt", "SelectStmt");

        addRule("InsertStmt", "INSERT", "INTO", "ID",
                "VALUES", "(", "ExprList", ")", ";");

        addRule("ExprList", "Lit", "ExprList2");

        addRule("ExprList2", ",", "Lit", "ExprList2");
        addRule("ExprList2", EPS);

        addRule("SelectStmt", "SELECT", "SelCols", "FROM",
                "ID", "OptWhere", ";");

        addRule("SelCols", "*");
        addRule("SelCols", "ColList");

        addRule("ColList", "ID", "ColList2");

        addRule("ColList2", ",", "ID", "ColList2");
        addRule("ColList2", EPS);

        addRule("OptWhere", "WHERE", "Cond");
        addRule("OptWhere", EPS);

        addRule("Cond", "ID", "OP", "Lit");

        addRule("Lit", "INT_LIT");
        addRule("Lit", "REAL_LIT");
        addRule("Lit", "STRING_LIT");

        for (Rule r : rules) {
            for (String s : r.droite) {
                if (!nonTerminaux.contains(s) && !s.equals(EPS)) {
                    terminaux.add(s);
                }
            }
        }

        terminaux.add(END);
    }

    private Set<String> firstSequence(List<String> sequence) {

        Set<String> result = new LinkedHashSet<>();

        if (sequence.isEmpty()) {
            result.add(EPS);
            return result;
        }

        for (String s : sequence) {

            if (s.equals(EPS)) {
                result.add(EPS);
                return result;
            }

            if (!nonTerminaux.contains(s)) {
                result.add(s);
                return result;
            }

            result.addAll(debut.get(s));
            result.remove(EPS);

            if (!debut.get(s).contains(EPS)) {
                return result;
            }
        }

        result.add(EPS);
        return result;
    }

    private void computeDebut() {

        for (String nt : nonTerminaux) {
            debut.put(nt, new LinkedHashSet<>());
        }

        boolean change = true;

        while (change) {
            change = false;

            for (Rule r : rules) {

                Set<String> first = firstSequence(r.droite);

                if (debut.get(r.gauche).addAll(first)) {
                    change = true;
                }
            }
        }
    }

    private void computeSuivant() {

        for (String nt : nonTerminaux) {
            suivant.put(nt, new LinkedHashSet<>());
        }

        suivant.get("Prog").add(END);

        boolean change = true;

        while (change) {
            change = false;

            for (Rule r : rules) {

                for (int i = 0; i < r.droite.size(); i++) {

                    String B = r.droite.get(i);

                    if (!nonTerminaux.contains(B)) {
                        continue;
                    }

                    List<String> beta =
                            r.droite.subList(i + 1, r.droite.size());

                    Set<String> firstBeta = firstSequence(beta);

                    Set<String> temp = new LinkedHashSet<>(firstBeta);
                    temp.remove(EPS);

                    if (suivant.get(B).addAll(temp)) {
                        change = true;
                    }

                    if (firstBeta.contains(EPS)) {

                        if (suivant.get(B).addAll(suivant.get(r.gauche))) {
                            change = true;
                        }
                    }
                }
            }
        }
    }

    //  table prédictive
    private void buildTable() {

        for (String nt : nonTerminaux) {
            table.put(nt, new LinkedHashMap<>());
        }

        for (Rule r : rules) {

            Set<String> first = firstSequence(r.droite);

            for (String a : first) {

                if (!a.equals(EPS)) {
                    putCell(r.gauche, a, r);
                }
            }

            if (first.contains(EPS)) {

                for (String b : suivant.get(r.gauche)) {
                    putCell(r.gauche, b, r);
                }
            }
        }
    }

    private void putCell(String nt, String terminal, Rule r) {

        Rule old = table.get(nt).get(terminal);

        if (old != null && !old.toString().equals(r.toString())) {
            isLL1 = false;
            System.out.println("Conflit : " + nt + " , " + terminal);
        } else {
            table.get(nt).put(terminal, r);
        }
    }

    public void printDebutSuivant() {

        System.out.println("\n--- DEBUT / SUIVANT ---");

        for (String nt : nonTerminaux) {
            System.out.println("DEBUT(" + nt + ") = " + debut.get(nt));
            System.out.println("SUIVANT(" + nt + ") = " + suivant.get(nt));
        }
    }

    public void printTable() {

        System.out.println("\n--- TABLE LL(1) ---");

        for (String nt : nonTerminaux) {

            for (String t : table.get(nt).keySet()) {

                System.out.println("M[" + nt + ", " + t + "] = "
                        + table.get(nt).get(t));
            }
        }

        if (isLL1) {
            System.out.println("\nGrammaire LL(1)");
        } else {
            System.out.println("\nGrammaire NON LL(1)");
        }
    }

    private List<String> tokensToInput(List<Token> tokens) {

        List<String> input = new ArrayList<>();

        for (Token t : tokens) {

            switch (t.type) {

                case EOF:
                    input.add(END);
                    break;

                case KEYWORD:
                case SEPARATOR:
                    input.add(t.lexeme);
                    break;

                case IDENTIFIER:
                    input.add("ID");
                    break;

                case DATA_TYPE:
                    input.add(t.lexeme.toUpperCase());
                    break;

                case OPERATOR:
                    if (t.lexeme.equals("*")) {
                        input.add("*");
                    } else {
                        input.add("OP");
                    }
                    break;

                case INT_LITERAL:
                    input.add("INT_LIT");
                    break;

                case REAL_LITERAL:
                    input.add("REAL_LIT");
                    break;

                case STRING_LITERAL:
                    input.add("STRING_LIT");
                    break;

                default:
                    input.add("ERR");
                    break;
            }
        }

        return input;
    }

    // Analyse de chain
    public boolean parseWithStack(List<Token> tokens, boolean trace) {

        List<String> input = tokensToInput(tokens);

        Stack<String> pile = new Stack<>();

        pile.push(END);
        pile.push("Prog");

        int i = 0;

        while (!pile.isEmpty()) {

            String sommet = pile.peek();
            String courant = (i < input.size()) ? input.get(i) : END;

            if (trace) {
                System.out.println("Pile : " + pile
                        + " | Entrée : " + courant);
            }

            if (sommet.equals(END) && courant.equals(END)) {
                System.out.println("Chaine reconnue");
                return true;
            }

            if (!nonTerminaux.contains(sommet)) {

                if (sommet.equals(courant)) {
                    pile.pop();
                    i++;
                } else {
                    System.out.println("Erreur : " + sommet + " attendu");
                    return false;
                }
            }

            else {

                Rule r = table.get(sommet).get(courant);

                if (r == null) {
                    System.out.println("Erreur syntaxique : " + courant);
                    return false;
                }

                pile.pop();

                if (!r.droite.get(0).equals(EPS)) {

                    for (int j = r.droite.size() - 1; j >= 0; j--) {
                        pile.push(r.droite.get(j));
                    }
                }

                if (trace) {
                    System.out.println("Sortie : " + r);
                }
            }
        }

        return false;
    }
}
