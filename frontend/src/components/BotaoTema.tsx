import { useState } from 'react'

/** Alterna entre tema claro e escuro e lembra a escolha neste navegador. */
export default function BotaoTema({ className = '' }: { className?: string }) {
  const [escuro, setEscuro] = useState(() => document.documentElement.classList.contains('dark'))

  function alternar() {
    const novo = !escuro
    document.documentElement.classList.toggle('dark', novo)
    try {
      localStorage.setItem('tema', novo ? 'escuro' : 'claro')
    } catch {
      // navegador sem localStorage: o tema vale só até recarregar
    }
    setEscuro(novo)
  }

  const rotulo = escuro ? 'Usar tema claro' : 'Usar tema escuro'
  return (
    <button
      type="button"
      onClick={alternar}
      title={rotulo}
      aria-label={rotulo}
      className={`rounded-md p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-800 ${className}`}
    >
      {escuro ? (
        <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
          <circle cx="12" cy="12" r="4" />
          <path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
        </svg>
      ) : (
        <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round">
          <path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z" />
        </svg>
      )}
    </button>
  )
}
