import BotaoTema from '../components/BotaoTema'
import { useState, type FormEvent } from 'react'
import { api, ApiError } from '../api'

export default function Login({ onEntrar }: { onEntrar: () => Promise<void> }) {
  const [usuario, setUsuario] = useState('')
  const [senha, setSenha] = useState('')
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  async function entrar(e: FormEvent) {
    e.preventDefault()
    setErro(null)
    setEnviando(true)
    try {
      await api.post('/api/login', new URLSearchParams({ usuario, senha }))
      await onEntrar()
    } catch (err) {
      setErro(
        err instanceof ApiError && err.status === 429
          ? 'Muitas tentativas erradas. Aguarde 15 minutos.'
          : err instanceof Error
            ? err.message
            : 'Não foi possível entrar.',
      )
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="relative grid min-h-screen place-items-center px-4">
      <BotaoTema className="absolute top-4 right-4" />
      <form onSubmit={entrar} className="w-full max-w-sm rounded-xl border border-slate-200 bg-superficie p-6 shadow-sm">
        <h1 className="text-xl font-semibold text-slate-900">Portal do Contador</h1>
        <p className="mt-1 text-sm text-slate-500">Entre para continuar.</p>

        <label className="mt-6 block text-sm font-medium text-slate-700">
          Usuário
          <input
            value={usuario}
            onChange={(e) => setUsuario(e.target.value)}
            autoComplete="username"
            autoFocus
            required
            className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 outline-none focus:border-emerald-600 focus:ring-2 focus:ring-emerald-100"
          />
        </label>
        <label className="mt-4 block text-sm font-medium text-slate-700">
          Senha
          <input
            type="password"
            value={senha}
            onChange={(e) => setSenha(e.target.value)}
            autoComplete="current-password"
            required
            className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 outline-none focus:border-emerald-600 focus:ring-2 focus:ring-emerald-100"
          />
        </label>

        {erro && <p className="mt-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{erro}</p>}

        <button
          type="submit"
          disabled={enviando}
          className="mt-6 w-full rounded-md bg-emerald-700 px-4 py-2 font-medium text-white hover:bg-emerald-800 disabled:opacity-60"
        >
          {enviando ? 'Entrando…' : 'Entrar'}
        </button>
      </form>
    </div>
  )
}
