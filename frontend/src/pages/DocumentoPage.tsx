import { useEffect, useState } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { api, formatarData, NOMES_FONTES, type DocumentoDetalhe } from '../api'

export default function DocumentoPage() {
  const { id } = useParams()
  const location = useLocation()
  const voltar = (location.state as { voltar?: string } | null)?.voltar ?? '/legislacao'
  const [doc, setDoc] = useState<DocumentoDetalhe | null>(null)
  const [erro, setErro] = useState<string | null>(null)

  useEffect(() => {
    api.get<DocumentoDetalhe>(`/api/documentos/${id}`).then(setDoc, (e: Error) => setErro(e.message))
  }, [id])

  return (
    <div className="mx-auto max-w-3xl">
      <Link to={voltar} className="text-sm text-emerald-700 dark:text-emerald-300 hover:underline">
        ← Voltar à busca
      </Link>

      {erro && <p className="mt-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{erro}</p>}
      {!doc && !erro && <p className="mt-4 text-slate-500">Carregando…</p>}

      {doc && (
        <article className="mt-4 rounded-xl border border-slate-200 bg-superficie p-6 shadow-sm">
          <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500">
            <span>{formatarData(doc.dataPublicacao)}</span>
            <span className="rounded bg-slate-100 px-1.5 py-0.5 text-slate-600">{NOMES_FONTES[doc.fonte] ?? doc.fonte}</span>
            {doc.tipo && <span className="rounded border border-slate-200 px-1.5 py-0.5">{doc.tipo}</span>}
            {doc.secao && (
              <span>
                {doc.secao}
                {doc.edicao && `, edição ${doc.edicao}`}
                {doc.pagina && `, página ${doc.pagina}`}
              </span>
            )}
          </div>
          <h1 className="mt-2 text-xl font-semibold text-slate-900">{doc.titulo}</h1>
          {doc.orgao && <p className="mt-1 text-sm text-slate-500">{doc.orgao}</p>}
          {doc.ementa && (
            <p className="mt-4 border-l-4 border-emerald-600 bg-emerald-50/50 py-2 pl-4 text-slate-700 italic">
              {doc.ementa}
            </p>
          )}
          {doc.url && (
            <a
              href={doc.url}
              target="_blank"
              rel="noreferrer"
              className="mt-4 inline-block text-sm text-emerald-700 dark:text-emerald-300 hover:underline"
            >
              Ver na fonte oficial ↗
            </a>
          )}
          {doc.texto ? (
            <div className="mt-6 space-y-3 leading-relaxed whitespace-pre-line text-slate-800">{doc.texto}</div>
          ) : (
            <p className="mt-6 text-sm text-slate-500">Texto completo não disponível. Use o link da fonte oficial.</p>
          )}
          <p className="mt-8 border-t border-slate-100 pt-4 text-xs text-slate-500">
            Cópia para consulta. O texto que vale é o publicado na fonte oficial.
          </p>
        </article>
      )}
    </div>
  )
}
