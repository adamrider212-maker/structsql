
import { useState } from "react";
import { compileWithPythonApi } from "./api";
import "./App.css";

const EXAMPLES = {
  valide: `PROGRAMME Universite;
CREATE TABLE Etudiant (id INTEGER, nom STRING [20], age INTEGER, moyenne REAL);
INSERT INTO Etudiant VALUES (1, 'benali', 21, 14.5);
SELECT * FROM Etudiant WHERE age > 20;
FIN`,
  syntaxe: `PROGRAMME Universite;
CREATE TABLE Etudiant (id INTEGER, nom STRING [20]);
INSERT INTO Etudiant (1, 'benali');
FIN`,
  semantique: `PROGRAMME Universite;
CREATE TABLE Etudiant (id INTEGER, nom STRING [5], age INTEGER);
INSERT INTO Etudiant VALUES ('abc', 'benali_trop_long', 21);
SELECT adresse FROM Etudiant WHERE age > 20;
FIN`,
};

function parseSets(raw) {
  if (!raw) return [];
  const lines = raw.split('\n');
  const map = {};
  lines.forEach(line => {
    const debutMatch = line.match(/DEBUT\((.*?)\) = \[(.*?)\]/);
    if (debutMatch) {
      const nt = debutMatch[1];
      if (!map[nt]) map[nt] = { name: nt, debut: '-', suivant: '-' };
      map[nt].debut = debutMatch[2];
    }
    const suivantMatch = line.match(/SUIVANT\((.*?)\) = \[(.*?)\]/);
    if (suivantMatch) {
      const nt = suivantMatch[1];
      if (!map[nt]) map[nt] = { name: nt, debut: '-', suivant: '-' };
      map[nt].suivant = suivantMatch[2];
    }
  });
  return Object.values(map);
}

function parseLexerLines(rawOutput) {
  if (!rawOutput) return [];
  return rawOutput.split(/\r?\n/).map((line) => line.trim()).filter((line) => line.includes("|")).map((line, idx) => {
      const parts = line.split("|").map((p) => p.trim());
      return { id: idx + 1, lineInfo: parts[0] || "", type: parts[1] || "", lexeme: parts.slice(2).join(" | ") || "" };
  });
}

function parseTrace(rawTrace) {
  if (!rawTrace || !Array.isArray(rawTrace)) return [];
  const steps = [];
  let currentStep = { stack: [], input: '', action: '-' };

  rawTrace.forEach(rawLine => {
    if (!rawLine) return;
    const line = rawLine.trim();

    if (line.startsWith('Pile :')) {
      if (currentStep.stack.length > 0 || currentStep.input || currentStep.action !== '-') {
        steps.push({ ...currentStep });
      }
      const match = line.match(/Pile\s*:\s*\[(.*?)\](?:\s*\|\s*.*?:\s*(.*))?/);
      if (match) {
        const stackStr = match[1] || '';
        const inputStr = match[2] || '';
        const stackArr = stackStr.split(',').map(s => s.trim()).filter(s => s.length > 0);
        currentStep = { stack: stackArr, input: inputStr.trim(), action: '-' };
      }
    } else if (line.startsWith('Sortie :')) {
      currentStep.action = line.replace('Sortie :', '').trim();
    } else if (line.includes('reconnue')) {
      currentStep.action = 'Chaine reconnue';
    } else if (line.includes('Erreur')) {
      currentStep.action = line; // حفظ رسالة الخطأ في المكدس
    }
  });

  if (currentStep.stack.length > 0 || currentStep.input || currentStep.action !== '-') {
    steps.push(currentStep);
  }
  return steps;
}

function parseLL1Matrix(raw) {
  if (!raw) return { rows: [], cols: [], data: {} };
  const rowsSet = new Set();
  const colsSet = new Set(['$']);
  const data = {};
  raw.split('\n').forEach(line => {
    const match = line.match(/M\[(.*?),\s*(.*?)\]\s*=\s*(.*)/);
    if (match) {
      const nt = match[1].trim();
      const term = match[2].trim();
      const rule = match[3].trim();
      rowsSet.add(nt); colsSet.add(term);
      if (!data[nt]) data[nt] = {};
      data[nt][term] = rule;
    }
  });
  const cols = Array.from(colsSet).sort((a, b) => (a === '$' ? 1 : b === '$' ? -1 : a.localeCompare(b)));
  return { rows: Array.from(rowsSet), cols, data };
}

function openLL1TableWindow(rawTable) {
  if (!rawTable) return;
  const { rows, cols, data } = parseLL1Matrix(rawTable);
  const win = window.open("", "_blank", "width=1200,height=800");
  
  const theadCols = cols.map(c => `<th style="padding: 12px; border: 1px solid #3b0764; background: #2e1065; color: #a855f7; font-weight: 800; font-family: 'Fira Code', monospace;">${c}</th>`).join('');
  
  const tbodyRows = rows.map(r => {
    const cells = cols.map(c => {
      const rule = data[r]?.[c];
      return `<td style="padding: 12px; border: 1px solid #3b0764; text-align: center; font-size: 13px; color: #38bdf8; font-family: 'Fira Code', monospace; background: ${rule ? 'rgba(56, 189, 248, 0.08)' : 'transparent'};">
        ${rule ? rule.replace('->', '→') : ''}
      </td>`;
    }).join('');
    return `<tr><td style="padding: 12px; border: 1px solid #3b0764; background: #1e1035; color: #f8fafc; font-weight: 800;">${r}</td>${cells}</tr>`;
  }).join('');

  win.document.write(`
    <html><head><title>Table LL(1)</title>
    <style>
      body { font-family: 'Inter', sans-serif; background: #09050f; color: #e2e8f0; padding: 40px; margin: 0; }
      h1 { text-align: center; color: #a855f7; border-bottom: 2px solid #3b0764; padding-bottom: 15px; }
      .table-container { overflow-x: auto; background: #130a22; border-radius: 12px; padding: 20px; box-shadow: 0 10px 30px rgba(0,0,0,0.5); }
      table { width: 100%; border-collapse: collapse; }
      tr:hover td { background: #2e1065; transition: background 0.2s; }
    </style></head>
    <body><h1>Table d'Analyse Prédictive LL(1)</h1>
    <div class="table-container"><table>
      <thead><tr><th style="padding: 12px; border: 1px solid #3b0764; background: #2e1065; color: #a855f7;">Non-Terminal</th>${theadCols}</tr></thead>
      <tbody>${tbodyRows}</tbody>
    </table></div></body></html>
  `);
  win.document.close();
}

const PileCylinder = ({ stack }) => {
  return (
    <div className="cylinder-wrapper">
      <div className="cylinder-top-cap">Entrée / Sortie</div>
      <div className="cylinder-body">
        {stack.slice().reverse().map((item, idx) => (
          <div key={idx} className={`stack-item ${idx === 0 ? 'top-item' : ''}`}>
            {item}
          </div>
        ))}
      </div>
      <div className="cylinder-bottom-cap">Fond</div>
    </div>
  );
};

export default function App() {
  const [selectedExample, setSelectedExample] = useState("valide");
  const [source, setSource] = useState(EXAMPLES.valide);
  const [tab, setTab] = useState("tokens");
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState(null);
  const [apiError, setApiError] = useState("");
  const [copied, setCopied] = useState(false);
  const [traceStep, setTraceStep] = useState(0);

  async function onCompile() {
    setLoading(true); setApiError("");
    try {
      const data = await compileWithPythonApi(source);
      setResult(data);
      setTraceStep(0);
    } catch {
      setApiError("Erreur de connexion API.");
    } finally { setLoading(false); }
  }

  function handleCopyC() {
    if (!result?.cCode) return;
    navigator.clipboard.writeText(result.cCode);
    setCopied(true); setTimeout(() => setCopied(false), 1600);
  }

  function handleDownloadC() {
    if (!result?.cCode) return;
    const blob = new Blob([result.cCode], { type: "text/plain;charset=utf-8" });
    const link = document.createElement("a");
    link.href = URL.createObjectURL(blob);
    link.download = "output.c";
    link.click();
  }

  function openSetsWindow() {
    if (!result?.debutSuivant) return;
    const win = window.open("", "_blank", "width=850,height=700");
    const setsData = parseSets(result.debutSuivant);
    const rows = setsData.map(s => `<tr><td style="color: #a855f7; font-weight: bold;">${s.name}</td><td style="color: #34d399;">{ ${s.debut} }</td><td style="color: #f472b6;">{ ${s.suivant} }</td></tr>`).join('');
    win.document.write(`<html><head><title>DEBUT/SUIVANT</title><style>body{font-family:'Inter',sans-serif;background:#0f0a1f;color:#e2e8f0;padding:40px;}h1{text-align:center;color:#a855f7;}table{width:100%;border-collapse:collapse;background:#1e1035;border-radius:12px;overflow:hidden;}th,td{padding:16px;border-bottom:1px solid #3b0764;font-family:'Fira Code',monospace;}th{background:#2e1065;color:#cbd5e1;font-size:12px;}tr:hover td{background:#2e1065;}</style></head><body><h1>DEBUT / SUIVANT</h1><table><thead><tr><th>Non-Terminal</th><th>DEBUT</th><th>SUIVANT</th></tr></thead><tbody>${rows}</tbody></table></body></html>`);
    win.document.close();
  }

  const parsedTokens = parseLexerLines(result?.javaOutput || "");
  const setsData = parseSets(result?.debutSuivant);
  const traceData = parseTrace(result?.pileTrace);
  const lexErrs = result?.lexicalErrors || [];
  const semErrs = result?.semanticErrors || [];
  const syntaxOk = Boolean(result?.syntaxOk);

  return (
    <div className="studio-shell">
      <header className="studio-header">
        <div>
          <span className="studio-tag">STRUCTSQL STUDIO</span>
          <h1 className="studio-title">Compilateur StructSQL</h1>
        </div>
        <div className="toolbar">
          <select className="combo-select" value={selectedExample} onChange={(e) => { setSelectedExample(e.target.value); setSource(EXAMPLES[e.target.value]); }}>
            <option value="valide">Programme Valide</option>
            <option value="syntaxe">Erreur Syntaxe</option>
            <option value="semantique">Erreur Sémantique</option>
          </select>
          <button className="btn-compile" onClick={onCompile} disabled={loading}>
            {loading ? "Compilation..." : "▶ Compiler"}
          </button>
        </div>
      </header>

      {apiError && <div className="banner-err">{apiError}</div>}
      {result && result.javaError && <div className="banner-err">Erreur Backend : {result.javaError}</div>}

      <main className="workspace">
        <section className="box">
          <div className="box-head"><span>Éditeur Source</span></div>
          <textarea className="code-editor" value={source} onChange={(e) => setSource(e.target.value)} spellCheck={false} />
        </section>

        <section className="box">
          <div className="tabs-bar">
            <button className={tab === "tokens" ? "active" : ""} onClick={() => setTab("tokens")}>Tokens</button>
            <button className={tab === "sets" ? "active" : ""} onClick={() => setTab("sets")}>DEBUT/SUIVANT</button>
            <button className={tab === "table" ? "active" : ""} onClick={() => setTab("table")}>Table LL(1)</button>
            <button className={tab === "chaîne" ? "active" : ""} onClick={() => setTab("chaîne")}>Analyse de Chaîne</button>
            <button className={tab === "pile" ? "active" : ""} onClick={() => setTab("pile")}>Pile (Visuel)</button>
            <button className={tab === "c" ? "active" : ""} onClick={() => setTab("c")}>Sémantique & C</button>
          </div>

          <div className="box-body">
            {!result ? (
              <div className="placeholder">Compilez pour voir les résultats.</div>
            ) : tab === "tokens" ? (
              <table className="data-table">
                <thead><tr><th>#</th><th>Ligne</th><th>Type</th><th>Lexème</th></tr></thead>
                <tbody>{parsedTokens.map(t => <tr key={t.id}><td>{t.id}</td><td>{t.lineInfo}</td><td><span className="tok-chip">{t.type}</span></td><td className="font-mono">{t.lexeme}</td></tr>)}</tbody>
              </table>
            ) : tab === "sets" ? (
              <div>
                <div className="action-header"><button className="btn-primary" onClick={openSetsWindow}>✨ Ouvrir DEBUT/SUIVANT</button></div>
                <div className="sets-grid">{setsData.map((item, idx) => <div key={idx} className="set-card"><div className="set-name">{item.name}</div><div className="set-row"><span className="label text-blue">D</span> <span className="value">{`{${item.debut}}`}</span></div><div className="set-row"><span className="label text-pink">S</span> <span className="value">{`{${item.suivant}}`}</span></div></div>)}</div>
              </div>
            ) : tab === "table" ? (
              <div>
                <div className="action-header">
                  <span className="text-muted text-sm">Matrice LL(1) avec $</span>
                  <button className="btn-primary" onClick={() => openLL1TableWindow(result.tableLL1)}>📊 Ouvrir Table LL(1)</button>
                </div>
                <pre className="mono-pre">{result.tableLL1}</pre>
              </div>
            ) : tab === "chaîne" ? (
              <div>
                <h4 className="section-label">Analyse de la chaîne (Trace)</h4>
                {traceData.length > 0 ? (
                  <table className="data-table trace-table">
                    <thead>
                      <tr><th>Étape</th><th>Pile (Stack)</th><th>Entrée (Chaîne)</th><th>Action (Sortie)</th></tr>
                    </thead>
                    <tbody>
                      {traceData.map((step, idx) => {
                        const isError = step.action.includes('Erreur');
                        return (
                          <tr key={idx} style={{ backgroundColor: isError ? 'rgba(244, 63, 94, 0.1)' : 'transparent' }}>
                            <td className="dim">{idx + 1}</td>
                            <td className="font-mono">{step.stack.join(' ')}</td>
                            <td className="font-mono text-blue">{step.input}</td>
                            <td className={`font-mono ${isError ? 'text-pink' : 'text-blue'}`}>
                              {isError ? <strong>{step.action}</strong> : step.action}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                ) : <p className="text-muted" style={{ textAlign: 'center', marginTop: 20 }}>Aucune trace disponible.</p>}
              </div>
            ) : tab === "pile" ? (
              <div>
                <div className="action-header">
                  <span className="text-muted text-sm">Visualisation de la Pile</span>
                  <div>
                    <button className="btn-secondary" onClick={() => setTraceStep(Math.max(0, traceStep - 1))} disabled={traceStep === 0}>◀ Précédent</button>
                    <button className="btn-secondary" style={{ marginLeft: 8 }} onClick={() => setTraceStep(Math.min(traceData.length - 1, traceStep + 1))} disabled={traceStep >= traceData.length - 1}>Suivant ▶</button>
                  </div>
                </div>
                <div style={{ display: 'flex', gap: 40, justifyContent: 'center', alignItems: 'center', padding: 20 }}>
                  {traceData.length > 0 ? (
                    <>
                      <PileCylinder stack={traceData[traceStep].stack} />
                      <div className="trace-info-panel">
                        <div className="info-box">
                          <span className="label">Entrée Actuelle</span>
                          <span className="value font-mono text-blue">{traceData[traceStep].input}</span>
                        </div>
                        <div className="info-box">
                          <span className="label">Action</span>
                          <span className={`value font-mono ${traceData[traceStep].action.includes('Erreur') ? 'text-pink' : 'text-blue'}`}>
                            {traceData[traceStep].action}
                          </span>
                        </div>
                      </div>
                    </>
                  ) : <p className="text-muted">Aucune trace de pile.</p>}
                </div>
              </div>
            ) : (
              <div>
                {/* ✅ إصلاح عرض الأخطاء هنا */}
                {!syntaxOk && (
                  <div className="sem-err">
                    <strong>Erreur Syntaxique :</strong> {result.syntaxError || "La chaîne ne respecte pas la grammaire."}
                  </div>
                )}
                
                {syntaxOk && semErrs.length > 0 && (
                  semErrs.map((err, i) => <div key={i} className="sem-err">{err}</div>)
                )}
                
                {syntaxOk && semErrs.length === 0 && (
                  <div className="sem-ok">Succès. Aucune erreur sémantique.</div>
                )}

                <pre
                  className="c-output"
                  dir="ltr"
                  style={{
                    marginTop: 16,
                    textAlign: "left",
                    whiteSpace: "pre",
                    direction: "ltr"
                  }}
                >{result.cCode || "// Aucun code C généré en raison d'erreurs."}</pre>
              </div>
            )}
          </div>
        </section>
      </main>
    </div>
  );
}
