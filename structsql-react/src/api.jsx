const API_URL = "http://127.0.0.1:5000/api/compile";

export async function compileWithPythonApi(source) {
  const res = await fetch(API_URL, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ source }),
  });

  if (!res.ok) {
    throw new Error(`Erreur HTTP ${res.status}`);
  }

  return await res.json();
}