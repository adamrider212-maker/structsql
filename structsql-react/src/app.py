import json
import subprocess
import tempfile
from pathlib import Path
from flask import Flask, request, jsonify

app = Flask(__name__)
JAVA_DIR = Path(__file__).resolve().parents[2]

@app.after_request
def add_cors(response):
    response.headers["Access-Control-Allow-Origin"] = "*"
    response.headers["Access-Control-Allow-Methods"] = "GET, POST, OPTIONS"
    response.headers["Access-Control-Allow-Headers"] = "Content-Type"
    return response

@app.route("/api/compile", methods=["POST", "OPTIONS"])
def compile_api():
    if request.method == "OPTIONS":
        return "", 204

    data = request.get_json(silent=True) or {}
    source = data.get("source", "")

    java_files = [p.name for p in JAVA_DIR.glob("*.java")]
    if not java_files:
        return jsonify({"ok": False, "javaError": f"Aucun fichier .java dans {JAVA_DIR}"})

    with tempfile.NamedTemporaryFile("w", suffix=".sql", delete=False, encoding="utf-8") as tmp:
        tmp.write(source)
        sql_file = tmp.name

    try:
        comp = subprocess.run(
            ["javac", *java_files], cwd=JAVA_DIR, capture_output=True, text=True, encoding="utf-8", errors="replace"
        )
        if comp.returncode != 0:
            return jsonify({"ok": False, "javaError": comp.stderr})

        proc = subprocess.run(
            ["java", "-Dfile.encoding=UTF-8", "-cp", ".", "CompilerRunner", sql_file], 
            cwd=JAVA_DIR, capture_output=True, text=True, encoding="utf-8", errors="replace"
        )
        
        if proc.returncode != 0:
            return jsonify({"ok": False, "javaError": proc.stderr})

        out = proc.stdout or ""
        
        # --- كود جديد لالتقاط خطأ Java وطبعه في الواجهة ---
        for line in out.splitlines():
            if line.startswith("JAVA_ERROR:"):
                return jsonify({"ok": False, "javaError": line[11:]})
        # --------------------------------------------------

        result = {
            "ok": True, "javaOutput": "", "javaError": "", "lexicalErrors": [],
            "debutSuivant": "", "tableLL1": "", "pileTrace": [], "syntaxOk": False,
            "syntaxError": "", "semanticErrors": [], "cCode": "", "tables": {}
        }

        tokens_part = []
        in_tokens = True

        for line in out.splitlines():
            line = line.strip()
            if line == "===TOKENS_END===":
                in_tokens = False
                continue
            if in_tokens:
                tokens_part.append(line)
            elif line.startswith("LEX_ERRORS:"):
                if line[11:]: result["lexicalErrors"] = line[11:].split("|||")
            elif line.startswith("DEBUT_SUIVANT:"):
                result["debutSuivant"] = line[14:].replace("|||", "\n")
            elif line.startswith("TABLE_LL1:"):
                result["tableLL1"] = line[10:].replace("|||", "\n")
            elif line.startswith("SYNTAX_OK:"):
                result["syntaxOk"] = line[10:].strip() == "true"
            elif line.startswith("TRACE:"):
                result["pileTrace"] = line[6:].split("|||")
            elif line.startswith("SEM_ERRORS:"):
                if line[11:]: result["semanticErrors"] = line[11:].split("|||")
            elif line.startswith("TABLES:"):
                try: result["tables"] = json.loads(line[7:])
                except: pass
            elif line.startswith("C_CODE:"):
                result["cCode"] = line[7:].replace("|||", "\n")

        result["javaOutput"] = "\n".join(tokens_part)
        if not result["syntaxOk"] and result["pileTrace"]:
             result["syntaxError"] = result["pileTrace"][-1]

        return jsonify(result)
        
    except Exception as e:
        return jsonify({"ok": False, "javaError": str(e)})
    finally:
        Path(sql_file).unlink(missing_ok=True)

if __name__ == "__main__":
    app.run(host="127.0.0.1", port=5000, debug=True)