import { NavLink, Outlet } from 'react-router'
import type { Me } from '../api'
import BotaoTema from './BotaoTema'

const links = [
  { to: '/', label: 'Início', end: true },
  { to: '/legislacao', label: 'Legislação e notícias' },
  { to: '/linha-do-tempo', label: 'Linha do tempo da reforma' },
  { to: '/sql', label: 'Assistente de SQL' },
]

export default function Layout({ me, onSair }: { me: Me; onSair: () => void }) {
  return (
    <div className="min-h-screen">
      <header className="border-b border-slate-200 bg-superficie">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
          <NavLink to="/" className="text-lg font-semibold text-slate-900">
            Portal do Contador
          </NavLink>
          <nav className="flex flex-wrap gap-1">
            {links.map((l) => (
              <NavLink
                key={l.to}
                to={l.to}
                end={l.end}
                className={({ isActive }) =>
                  `rounded-md px-3 py-1.5 text-sm ${
                    isActive ? 'bg-emerald-50 font-medium text-emerald-800 dark:text-emerald-300' : 'text-slate-600 hover:bg-slate-100'
                  }`
                }
              >
                {l.label}
              </NavLink>
            ))}
          </nav>
          <div className="ml-auto flex items-center gap-3 text-sm text-slate-500">
            <BotaoTema />
            <span>{me.usuario}</span>
            <button onClick={onSair} className="rounded-md px-2 py-1 hover:bg-slate-100 hover:text-slate-800">
              Sair
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  )
}
