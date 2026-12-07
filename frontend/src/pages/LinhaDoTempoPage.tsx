import { useEffect, useMemo, useState } from 'react'
import { api, type LinhaDoTempo, type Marco } from '../api'

function formatarData(iso: string) {
  const [ano, mes, dia] = iso.split('-')
  return `${dia}/${mes}/${ano}`
}

function situacao(m: Marco, hoje: string): 'passado' | 'futuro' {
  return m.data <= hoje ? 'passado' : 'futuro'
}

export default function LinhaDoTempoPage() {
  const [dados, setDados] = useState<LinhaDoTempo | null>(null)
  const [erro, setErro] = useState<string | null>(null)
  const [filtro, setFiltro] = useState<string>('Todos')

  useEffect(() => {
    api
      .get<LinhaDoTempo>('/api/reforma/linha-do-tempo')
      .then(setDados)
      .catch((e: Error) => setErro(e.message))
  }, [])

  const [hoje] = useState(() => new Date().toISOString().slice(0, 10))

  const tributos = useMemo(() => {
    const todos = new Set<string>()
    dados?.marcos.forEach((m) => m.tributos.forEach((t) => todos.add(t)))
    return ['Todos', ...[...todos].sort()]
  }, [dados])

  // O marco "atual" é o último que já começou.
  const idAtual = useMemo(() => {
    const passados = dados?.marcos.filter((m) => m.data <= hoje) ?? []
    return passados.at(-1)?.id
  }, [dados, hoje])

  if (erro) return <p className="rounded-md bg-red-50 px-3 py-2 text-red-700">{erro}</p>
  if (!dados) return <p className="text-slate-500">Carregando…</p>

  const marcos = dados.marcos.filter((m) => filtro === 'Todos' || m.tributos.includes(filtro))

  return (
    <div>
      <h1 className="text-2xl font-semibold text-slate-900">Linha do tempo da reforma tributária</h1>
      <p className="mt-1 text-slate-600">Do texto aprovado em 2023 até o fim da transição.</p>

      {!dados.revisado && (
        <p className="mt-4 rounded-md border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          {dados.aviso} <span className="text-amber-700">(Atualizado em {formatarData(dados.atualizadoEm)}.)</span>
        </p>
      )}

      <section className="mt-8">
        <h2 className="text-lg font-semibold text-slate-900">Situação de cada tributo por ano</h2>
        <div className="mt-3 overflow-x-auto rounded-xl border border-slate-200 bg-superficie shadow-sm">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-slate-600">
              <tr>
                {['Ano', 'CBS', 'IBS', 'PIS/Cofins', 'IPI', 'ICMS e ISS'].map((h) => (
                  <th key={h} className="px-4 py-2 font-medium whitespace-nowrap">
                    {h}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {dados.quadroPorAno.map((l) => (
                <tr key={l.ano} className="border-t border-slate-100">
                  <td className="px-4 py-2 font-medium whitespace-nowrap text-slate-900">{l.ano}</td>
                  <td className="px-4 py-2">{l.cbs}</td>
                  <td className="px-4 py-2">{l.ibs}</td>
                  <td className="px-4 py-2">{l.pisCofins}</td>
                  <td className="px-4 py-2">{l.ipi}</td>
                  <td className="px-4 py-2">{l.icmsIss}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="mt-10">
        <div className="flex flex-wrap items-center gap-2">
          <h2 className="mr-2 text-lg font-semibold text-slate-900">Marcos</h2>
          {tributos.map((t) => (
            <button
              key={t}
              onClick={() => setFiltro(t)}
              className={`rounded-full border px-3 py-1 text-xs ${
                filtro === t
                  ? 'border-emerald-700 bg-emerald-700 text-white'
                  : 'border-slate-300 bg-superficie text-slate-600 hover:border-slate-400'
              }`}
            >
              {t}
            </button>
          ))}
        </div>

        <ol className="relative mt-6 border-l-2 border-slate-200 pl-6">
          {marcos.map((m) => {
            const s = m.id === idAtual ? 'atual' : situacao(m, hoje)
            return (
              <li key={m.id} className="relative mb-8 last:mb-0">
                <span
                  className={`absolute top-1.5 -left-[33px] h-4 w-4 rounded-full border-2 border-white ring-2 ${
                    s === 'atual'
                      ? 'bg-emerald-600 ring-emerald-300'
                      : s === 'passado'
                        ? 'bg-slate-400 ring-slate-200'
                        : 'bg-superficie ring-slate-300'
                  }`}
                />
                <div className="flex flex-wrap items-center gap-2 text-sm">
                  <time className="font-medium text-slate-500">{formatarData(m.data)}</time>
                  {s === 'atual' && (
                    <span className="rounded bg-emerald-100 px-2 py-0.5 text-xs font-medium text-emerald-800 dark:text-emerald-300">
                      Fase atual
                    </span>
                  )}
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-600">
                    {m.tipo === 'norma' ? 'Norma' : 'Transição'}
                  </span>
                </div>
                <h3 className="mt-1 font-semibold text-slate-900">{m.titulo}</h3>
                <p className="mt-1 text-slate-700">{m.descricao}</p>
                <div className="mt-2 flex flex-wrap gap-1">
                  {m.tributos.map((t) => (
                    <span key={t} className="rounded border border-slate-200 px-1.5 py-0.5 text-xs text-slate-600">
                      {t}
                    </span>
                  ))}
                </div>
                <ul className="mt-2 space-y-0.5 text-sm">
                  {m.fontes.map((f) => (
                    <li key={f.url}>
                      <a href={f.url} target="_blank" rel="noreferrer" className="text-emerald-700 dark:text-emerald-300 hover:underline">
                        {f.titulo} ↗
                      </a>
                    </li>
                  ))}
                </ul>
              </li>
            )
          })}
        </ol>
      </section>
    </div>
  )
}
