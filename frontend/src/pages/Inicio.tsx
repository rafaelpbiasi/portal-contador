import { Link } from 'react-router'

const prontos = [
  {
    to: '/legislacao',
    titulo: 'Legislação e notícias',
    texto: 'Atos do DOU (Fazenda, Receita, leis e decretos) e notícias da Receita, coletados todo dia, com busca.',
  },
  {
    to: '/linha-do-tempo',
    titulo: 'Linha do tempo da reforma',
    texto: 'O que muda em cada ano, de 2026 a 2033: CBS, IBS, Imposto Seletivo e o fim de PIS, Cofins, IPI, ICMS e ISS.',
  },
  {
    to: '/sql',
    titulo: 'Assistente de SQL',
    texto: 'Descreva as tabelas e o que quer obter e receba o script pronto, ou cole um script e entenda o que ele faz.',
  },
]

const emBreve = [
  { titulo: 'Pergunte à legislação', texto: 'Respostas com citação da lei, decreto, IN ou nota técnica de onde vieram.' },
  { titulo: 'Comparador de versões', texto: 'O que mudou em um artigo entre duas datas, lado a lado.' },
  { titulo: 'Simuladores', texto: 'Carga atual × CBS e IBS por setor, com os créditos.' },
]

export default function Inicio() {
  return (
    <div>
      <h1 className="text-2xl font-semibold text-slate-900">Início</h1>
      <p className="mt-1 text-slate-600">Informação tributária em um só lugar. A interpretação é sua.</p>

      <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {prontos.map((c) => (
          <Link
            key={c.to}
            to={c.to}
            className="rounded-xl border border-slate-200 bg-superficie p-5 shadow-sm transition hover:border-emerald-400 hover:shadow"
          >
            <h2 className="font-semibold text-slate-900">{c.titulo}</h2>
            <p className="mt-1 text-sm text-slate-600">{c.texto}</p>
          </Link>
        ))}
      </div>

      <h2 className="mt-10 text-sm font-semibold tracking-wide text-slate-500 uppercase">Em construção</h2>
      <div className="mt-3 grid gap-4 sm:grid-cols-3">
        {emBreve.map((c) => (
          <div key={c.titulo} className="rounded-xl border border-dashed border-slate-300 p-4">
            <h3 className="font-medium text-slate-700">{c.titulo}</h3>
            <p className="mt-1 text-sm text-slate-500">{c.texto}</p>
          </div>
        ))}
      </div>
    </div>
  )
}
