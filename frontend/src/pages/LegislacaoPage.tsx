import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import {
  api,
  formatarData,
  NOMES_FONTES,
  type DocumentoResumo,
  type Pagina,
  type ResumoColeta,
  type StatusColeta,
} from '../api'
import Destaque from '../components/Destaque'

const campo =
  'rounded-md border border-slate-300 bg-superficie px-3 py-2 text-sm outline-none focus:border-emerald-600 focus:ring-2 focus:ring-emerald-100'

const STATUS_ROTULO: Record<string, { texto: string; cor: string }> = {
  OK: { texto: 'OK', cor: 'bg-emerald-100 text-emerald-800 dark:text-emerald-300' },
  SEM_EDICAO: { texto: 'Sem edição', cor: 'bg-slate-100 text-slate-600' },
  ERRO: { texto: 'Erro', cor: 'bg-red-100 text-red-800' },
  DESLIGADO: { texto: 'Desligado', cor: 'bg-amber-100 text-amber-800' },
}

function StatusBadge({ status }: { status: string }) {
  const s = STATUS_ROTULO[status] ?? { texto: status, cor: 'bg-slate-100 text-slate-600' }
  return <span className={`rounded px-1.5 py-0.5 text-xs font-medium ${s.cor}`}>{s.texto}</span>
}

function PainelColeta({ onColetou }: { onColetou: () => void }) {
  const [status, setStatus] = useState<StatusColeta | null>(null)
  const [aberto, setAberto] = useState(false)
  const [coletando, setColetando] = useState(false)
  const [resultado, setResultado] = useState<string | null>(null)
  const [erro, setErro] = useState<string | null>(null)

  const carregar = useCallback(() => {
    api.get<StatusColeta>('/api/coleta/status').then(setStatus, (e: Error) => setErro(e.message))
  }, [])

  useEffect(carregar, [carregar])

  async function coletar() {
    setColetando(true)
    setErro(null)
    setResultado(null)
    try {
      const r = await api.post<ResumoColeta>('/api/coleta/executar')
      setResultado(r.mensagem)
      carregar()
      onColetou()
    } catch (e) {
      setErro((e as Error).message)
    } finally {
      setColetando(false)
    }
  }

  const total = status ? Object.values(status.totais).reduce((a, b) => a + b, 0) : 0
  const ultima = status?.ultimas[0]

  return (
    <section className="rounded-xl border border-slate-200 bg-superficie p-4 shadow-sm">
      <div className="flex flex-wrap items-center gap-3">
        <div className="text-sm text-slate-600">
          <span className="font-medium text-slate-900">{total.toLocaleString('pt-BR')}</span> documentos na base
          {ultima && <> · última coleta em {new Date(ultima.iniciadaEm).toLocaleString('pt-BR')}</>}
        </div>
        <div className="ml-auto flex gap-2">
          <button
            onClick={() => setAberto(!aberto)}
            className="rounded-md px-3 py-1.5 text-sm text-slate-600 hover:bg-slate-100"
          >
            {aberto ? 'Ocultar detalhes' : 'Detalhes da coleta'}
          </button>
          <button
            onClick={coletar}
            disabled={coletando}
            className="rounded-md bg-emerald-700 px-3 py-1.5 text-sm font-medium text-white hover:bg-emerald-800 disabled:opacity-60"
          >
            {coletando ? 'Coletando… (pode levar 1 a 2 minutos)' : 'Coletar agora'}
          </button>
        </div>
      </div>

      {status && !status.douConfigurado && (
        <p className="mt-3 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900">
          A coleta do DOU está desligada. Crie uma conta gratuita no INLABS (inlabs.in.gov.br) e configure
          INLABS_EMAIL e INLABS_SENHA no servidor. As notícias da Receita já são coletadas.
        </p>
      )}
      {resultado && <p className="mt-3 rounded-md bg-emerald-50 px-3 py-2 text-sm text-emerald-800 dark:text-emerald-300">{resultado}</p>}
      {erro && <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{erro}</p>}

      {aberto && status && (
        <div className="mt-4 grid gap-4 text-sm lg:grid-cols-3">
          <div>
            <h3 className="font-medium text-slate-900">Fontes</h3>
            <ul className="mt-1 space-y-1 text-slate-600">
              <li>
                {NOMES_FONTES.DOU}: {(status.totais.DOU ?? 0).toLocaleString('pt-BR')} atos
                <div className="text-xs text-slate-500">Órgãos: {status.orgaosDou.join('; ')}</div>
              </li>
              {status.feeds.map((f) => (
                <li key={f.url}>
                  {f.nome}: {(status.totais[f.fonte] ?? 0).toLocaleString('pt-BR')}
                </li>
              ))}
            </ul>
          </div>
          <div className="lg:col-span-2">
            <h3 className="font-medium text-slate-900">Últimas execuções</h3>
            <div className="mt-1 max-h-64 overflow-auto rounded border border-slate-200">
              <table className="w-full text-left text-xs">
                <thead className="sticky top-0 bg-slate-50 text-slate-600">
                  <tr>
                    <th className="px-2 py-1">Quando</th>
                    <th className="px-2 py-1">Fonte</th>
                    <th className="px-2 py-1">Referência</th>
                    <th className="px-2 py-1">Status</th>
                    <th className="px-2 py-1">Novos</th>
                    <th className="px-2 py-1">Obs.</th>
                  </tr>
                </thead>
                <tbody>
                  {status.ultimas.map((e) => (
                    <tr key={e.id} className="border-t border-slate-100 align-top">
                      <td className="px-2 py-1 whitespace-nowrap">{new Date(e.iniciadaEm).toLocaleString('pt-BR')}</td>
                      <td className="px-2 py-1">{e.fonte}</td>
                      <td className="max-w-48 truncate px-2 py-1" title={e.referencia}>
                        {e.referencia}
                      </td>
                      <td className="px-2 py-1">
                        <StatusBadge status={e.status} />
                      </td>
                      <td className="px-2 py-1">{e.novos}</td>
                      <td className="px-2 py-1 text-slate-500">{e.mensagem}</td>
                    </tr>
                  ))}
                  {status.ultimas.length === 0 && (
                    <tr>
                      <td colSpan={6} className="px-2 py-3 text-center text-slate-500">
                        Nenhuma coleta ainda.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </section>
  )
}

export default function LegislacaoPage() {
  const [params, setParams] = useSearchParams()
  const [termo, setTermo] = useState(params.get('q') ?? '')
  const [resultado, setResultado] = useState<Pagina<DocumentoResumo> | null>(null)
  const [tipos, setTipos] = useState<string[]>([])
  const [erro, setErro] = useState<string | null>(null)
  const [carregando, setCarregando] = useState(false)
  const [versao, setVersao] = useState(0)

  const consulta = params.toString()

  useEffect(() => {
    let ativo = true
    setCarregando(true)
    api
      .get<Pagina<DocumentoResumo>>(`/api/documentos?${consulta}`)
      .then((r) => ativo && (setResultado(r), setErro(null)))
      .catch((e: Error) => ativo && setErro(e.message))
      .finally(() => ativo && setCarregando(false))
    return () => {
      ativo = false
    }
  }, [consulta, versao])

  useEffect(() => {
    api.get<string[]>('/api/documentos/tipos').then(setTipos, () => setTipos([]))
  }, [versao])

  function alterar(chave: string, valor: string) {
    const novo = new URLSearchParams(params)
    if (valor) novo.set(chave, valor)
    else novo.delete(chave)
    novo.delete('pagina')
    setParams(novo)
  }

  function buscar(e: FormEvent) {
    e.preventDefault()
    alterar('q', termo.trim())
  }

  function irParaPagina(p: number) {
    const novo = new URLSearchParams(params)
    novo.set('pagina', String(p))
    setParams(novo)
    window.scrollTo({ top: 0 })
  }

  const pagina = resultado?.pagina ?? 0
  const totalPaginas = resultado ? Math.ceil(resultado.total / resultado.tamanho) : 0

  return (
    <div>
      <h1 className="text-2xl font-semibold text-slate-900">Legislação e notícias</h1>
      <p className="mt-1 text-slate-600">
        Atos do Diário Oficial da União (Fazenda, Receita, leis e decretos) e notícias da Receita Federal,
        coletados todos os dias.
      </p>

      <div className="mt-6">
        <PainelColeta onColetou={() => setVersao((v) => v + 1)} />
      </div>

      <form onSubmit={buscar} className="mt-6 flex flex-wrap gap-2">
        <input
          value={termo}
          onChange={(e) => setTermo(e.target.value)}
          placeholder='Buscar. Ex.: split payment   "simples nacional"   CBS -portaria'
          className={`${campo} min-w-64 flex-1`}
        />
        <button className="rounded-md bg-grafite-800 px-4 py-2 text-sm font-medium text-white hover:bg-grafite-900">
          Buscar
        </button>
      </form>

      <div className="mt-3 flex flex-wrap items-center gap-2 text-sm">
        <select value={params.get('fonte') ?? ''} onChange={(e) => alterar('fonte', e.target.value)} className={campo}>
          <option value="">Todas as fontes</option>
          {Object.entries(NOMES_FONTES).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
        <select value={params.get('tipo') ?? ''} onChange={(e) => alterar('tipo', e.target.value)} className={campo}>
          <option value="">Todos os tipos</option>
          {tipos.map((t) => (
            <option key={t}>{t}</option>
          ))}
        </select>
        <label className="flex items-center gap-1 text-slate-600">
          de
          <input
            type="date"
            value={params.get('de') ?? ''}
            onChange={(e) => alterar('de', e.target.value)}
            className={campo}
          />
        </label>
        <label className="flex items-center gap-1 text-slate-600">
          até
          <input
            type="date"
            value={params.get('ate') ?? ''}
            onChange={(e) => alterar('ate', e.target.value)}
            className={campo}
          />
        </label>
        {consulta && (
          <button
            onClick={() => {
              setTermo('')
              setParams(new URLSearchParams())
            }}
            className="rounded-md px-2 py-1 text-slate-500 hover:bg-slate-100"
          >
            Limpar filtros
          </button>
        )}
      </div>

      {erro && <p className="mt-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{erro}</p>}

      {resultado && (
        <p className="mt-6 text-sm text-slate-500">
          {carregando
            ? 'Buscando…'
            : `${resultado.total.toLocaleString('pt-BR')} ${resultado.total === 1 ? 'resultado' : 'resultados'}`}
        </p>
      )}

      <ul className="mt-2 space-y-3">
        {resultado?.itens.map((d) => (
          <li key={d.id} className="rounded-xl border border-slate-200 bg-superficie p-4 shadow-sm">
            <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500">
              <span>{formatarData(d.dataPublicacao)}</span>
              <span className="rounded bg-slate-100 px-1.5 py-0.5 text-slate-600">{NOMES_FONTES[d.fonte] ?? d.fonte}</span>
              {d.tipo && <span className="rounded border border-slate-200 px-1.5 py-0.5">{d.tipo}</span>}
            </div>
            <Link
              to={`/legislacao/${d.id}`}
              state={{ voltar: `/legislacao?${consulta}` }}
              className="mt-1 block font-semibold text-slate-900 hover:text-emerald-800 dark:hover:text-emerald-300 hover:underline"
            >
              {d.titulo}
            </Link>
            {d.orgao && <p className="mt-0.5 text-xs text-slate-500">{d.orgao}</p>}
            {d.trecho && (
              <p className="mt-2 text-sm text-slate-700">
                <Destaque texto={d.trecho} />
              </p>
            )}
          </li>
        ))}
      </ul>

      {resultado && resultado.total === 0 && !carregando && (
        <p className="mt-4 rounded-lg border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
          Nada encontrado. Tente outras palavras, mude os filtros ou rode uma coleta.
        </p>
      )}

      {totalPaginas > 1 && (
        <div className="mt-6 flex items-center justify-center gap-3 text-sm">
          <button
            disabled={pagina === 0}
            onClick={() => irParaPagina(pagina - 1)}
            className="rounded-md border border-slate-300 bg-superficie px-3 py-1.5 disabled:opacity-40"
          >
            Anterior
          </button>
          <span className="text-slate-600">
            Página {pagina + 1} de {totalPaginas}
          </span>
          <button
            disabled={pagina + 1 >= totalPaginas}
            onClick={() => irParaPagina(pagina + 1)}
            className="rounded-md border border-slate-300 bg-superficie px-3 py-1.5 disabled:opacity-40"
          >
            Próxima
          </button>
        </div>
      )}
    </div>
  )
}
