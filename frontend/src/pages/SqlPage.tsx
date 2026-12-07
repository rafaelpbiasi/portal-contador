import { useState, type FormEvent, type ReactNode } from 'react'
import { api, type ExplicarResponse, type GerarResponse } from '../api'

const DIALETOS = ['PostgreSQL', 'MySQL', 'SQL Server', 'Oracle', 'SQLite', 'Firebird']

const EXEMPLO_ESQUEMA = `CREATE TABLE cliente (id INT PRIMARY KEY, nome VARCHAR(100), cnpj VARCHAR(14));
CREATE TABLE nota_fiscal (id INT PRIMARY KEY, cliente_id INT REFERENCES cliente(id),
  emissao DATE, valor_total NUMERIC(15,2), cancelada BOOLEAN);`

const campo =
  'mt-1 w-full rounded-md border border-slate-300 bg-superficie px-3 py-2 outline-none focus:border-emerald-600 focus:ring-2 focus:ring-emerald-100'

function CodigoSql({ sql }: { sql: string }) {
  const [copiado, setCopiado] = useState(false)
  async function copiar() {
    await navigator.clipboard.writeText(sql)
    setCopiado(true)
    setTimeout(() => setCopiado(false), 1500)
  }
  return (
    <div className="relative">
      <pre className="overflow-x-auto rounded-lg bg-grafite-900 p-4 font-mono text-sm leading-relaxed text-grafite-100">
        {sql}
      </pre>
      <button
        onClick={copiar}
        className="absolute top-2 right-2 rounded bg-grafite-700 px-2 py-1 text-xs text-white hover:bg-grafite-600"
      >
        {copiado ? 'Copiado!' : 'Copiar'}
      </button>
    </div>
  )
}

function Lista({ titulo, itens, cor }: { titulo: string; itens: string[]; cor: 'amber' | 'slate' | 'emerald' }) {
  if (itens.length === 0) return null
  const cores = {
    amber: 'border-amber-200 bg-amber-50 text-amber-900',
    slate: 'border-slate-200 bg-superficie text-slate-700',
    emerald: 'border-emerald-200 bg-emerald-50 text-emerald-900',
  }
  return (
    <div className={`rounded-lg border px-4 py-3 text-sm ${cores[cor]}`}>
      <h3 className="font-medium">{titulo}</h3>
      <ul className="mt-1 list-disc space-y-1 pl-5">
        {itens.map((i, n) => (
          <li key={n}>{i}</li>
        ))}
      </ul>
    </div>
  )
}

function Botao({ carregando, children }: { carregando: boolean; children: ReactNode }) {
  return (
    <button
      type="submit"
      disabled={carregando}
      className="rounded-md bg-emerald-700 px-4 py-2 font-medium text-white hover:bg-emerald-800 disabled:opacity-60"
    >
      {carregando ? 'Pensando… (pode levar alguns segundos)' : children}
    </button>
  )
}

function Gerar({ dialeto }: { dialeto: string }) {
  const [esquema, setEsquema] = useState('')
  const [pedido, setPedido] = useState('')
  const [res, setRes] = useState<GerarResponse | null>(null)
  const [erro, setErro] = useState<string | null>(null)
  const [carregando, setCarregando] = useState(false)

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setErro(null)
    setCarregando(true)
    try {
      setRes(await api.post<GerarResponse>('/api/sql/gerar', { esquema, pedido, dialeto }))
    } catch (err) {
      setErro((err as Error).message)
    } finally {
      setCarregando(false)
    }
  }

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <form onSubmit={enviar} className="space-y-4">
        <label className="block text-sm font-medium text-slate-700">
          Tabelas (cole os CREATE TABLE ou descreva as colunas)
          <textarea
            value={esquema}
            onChange={(e) => setEsquema(e.target.value)}
            rows={10}
            placeholder={EXEMPLO_ESQUEMA}
            className={`${campo} font-mono text-sm`}
          />
        </label>
        <label className="block text-sm font-medium text-slate-700">
          O que o script deve retornar?
          <textarea
            value={pedido}
            onChange={(e) => setPedido(e.target.value)}
            rows={4}
            required
            placeholder="Ex.: total faturado por cliente em 2026, sem notas canceladas, do maior para o menor"
            className={campo}
          />
        </label>
        <Botao carregando={carregando}>Gerar script</Botao>
      </form>

      <div className="space-y-4">
        {erro && <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{erro}</p>}
        {!res && !erro && (
          <p className="rounded-lg border border-dashed border-slate-300 p-6 text-sm text-slate-500">
            O script aparece aqui. Revise e teste antes de rodar em produção.
          </p>
        )}
        {res && (
          <>
            <CodigoSql sql={res.sql} />
            {res.explicacao && <p className="text-slate-700">{res.explicacao}</p>}
            <Lista titulo="Avisos" itens={res.avisos} cor="amber" />
            <Lista titulo="O que a IA assumiu" itens={res.suposicoes} cor="slate" />
          </>
        )}
      </div>
    </div>
  )
}

function Explicar({ dialeto }: { dialeto: string }) {
  const [script, setScript] = useState('')
  const [res, setRes] = useState<ExplicarResponse | null>(null)
  const [erro, setErro] = useState<string | null>(null)
  const [carregando, setCarregando] = useState(false)

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setErro(null)
    setCarregando(true)
    try {
      setRes(await api.post<ExplicarResponse>('/api/sql/explicar', { script, dialeto }))
    } catch (err) {
      setErro((err as Error).message)
    } finally {
      setCarregando(false)
    }
  }

  return (
    <div className="space-y-6">
      <form onSubmit={enviar} className="space-y-4">
        <label className="block text-sm font-medium text-slate-700">
          Script SQL
          <textarea
            value={script}
            onChange={(e) => setScript(e.target.value)}
            rows={10}
            required
            placeholder="Cole aqui o script que você quer entender"
            className={`${campo} font-mono text-sm`}
          />
        </label>
        <Botao carregando={carregando}>Explicar script</Botao>
      </form>

      {erro && <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{erro}</p>}
      {res && (
        <div className="space-y-4">
          <div className="rounded-lg border border-slate-200 bg-superficie p-4">
            <h3 className="font-medium text-slate-900">Resumo</h3>
            <p className="mt-1 text-slate-700">{res.resumo}</p>
            {res.tabelas.length > 0 && (
              <p className="mt-2 text-sm text-slate-500">Tabelas: {res.tabelas.join(', ')}</p>
            )}
          </div>
          <ol className="space-y-3">
            {res.passos.map((p, i) => (
              <li key={i} className="grid gap-3 rounded-lg border border-slate-200 bg-superficie p-4 md:grid-cols-2">
                <pre className="overflow-x-auto rounded bg-grafite-900 p-3 font-mono text-xs text-grafite-100">
                  {p.trecho}
                </pre>
                <p className="text-sm text-slate-700">
                  <span className="mr-1 font-semibold text-slate-900">{i + 1}.</span>
                  {p.explicacao}
                </p>
              </li>
            ))}
          </ol>
          <Lista titulo="Riscos" itens={res.riscos} cor="amber" />
          <Lista titulo="Sugestões de melhoria" itens={res.melhorias} cor="emerald" />
        </div>
      )}
    </div>
  )
}

export default function SqlPage({ iaHabilitada }: { iaHabilitada: boolean }) {
  const [aba, setAba] = useState<'gerar' | 'explicar'>('gerar')
  const [dialeto, setDialeto] = useState('PostgreSQL')

  return (
    <div>
      <h1 className="text-2xl font-semibold text-slate-900">Assistente de SQL</h1>
      <p className="mt-1 text-slate-600">Gere scripts a partir das suas tabelas ou entenda um script pronto.</p>

      {!iaHabilitada && (
        <p className="mt-4 rounded-md border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          A IA está desligada: configure a variável ANTHROPIC_API_KEY no servidor para usar esta aba.
        </p>
      )}

      <div className="mt-6 flex flex-wrap items-end justify-between gap-4 border-b border-slate-200">
        <div className="flex gap-1">
          {(
            [
              ['gerar', 'Gerar script'],
              ['explicar', 'Explicar script'],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              onClick={() => setAba(id)}
              className={`-mb-px border-b-2 px-4 py-2 text-sm font-medium ${
                aba === id ? 'border-emerald-700 text-emerald-800 dark:text-emerald-300' : 'border-transparent text-slate-500 hover:text-slate-800'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
        <label className="mb-2 flex items-center gap-2 text-sm text-slate-600">
          Banco
          <select
            value={dialeto}
            onChange={(e) => setDialeto(e.target.value)}
            className="rounded-md border border-slate-300 bg-superficie px-2 py-1"
          >
            {DIALETOS.map((d) => (
              <option key={d}>{d}</option>
            ))}
          </select>
        </label>
      </div>

      <div className="mt-6">{aba === 'gerar' ? <Gerar dialeto={dialeto} /> : <Explicar dialeto={dialeto} />}</div>
    </div>
  )
}
