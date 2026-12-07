// Mostra o trecho da busca: o backend marca os termos encontrados com [[[ e ]]].
// O texto é renderizado como texto (nunca como HTML), então não há risco de injeção.
export default function Destaque({ texto }: { texto: string }) {
  const partes = texto.split(/(\[\[\[.*?\]\]\])/g)
  return (
    <>
      {partes.map((p, i) =>
        p.startsWith('[[[') && p.endsWith(']]]') ? (
          <mark key={i} className="rounded bg-amber-100 px-0.5 text-slate-900">
            {p.slice(3, -3)}
          </mark>
        ) : (
          <span key={i}>{p}</span>
        ),
      )}
    </>
  )
}
