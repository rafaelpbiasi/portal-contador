import { useCallback, useEffect, useState } from 'react'
import { Navigate, Route, Routes } from 'react-router'
import { api, ApiError, type Me } from './api'
import Layout from './components/Layout'
import DocumentoPage from './pages/DocumentoPage'
import Inicio from './pages/Inicio'
import LegislacaoPage from './pages/LegislacaoPage'
import LinhaDoTempoPage from './pages/LinhaDoTempoPage'
import Login from './pages/Login'
import SqlPage from './pages/SqlPage'

// Ao adicionar uma rota aqui, adicione também em SpaConfig.ROTAS (backend).
export default function App() {
  const [me, setMe] = useState<Me | null>(null)
  const [carregando, setCarregando] = useState(true)

  const carregarMe = useCallback(async () => {
    try {
      setMe(await api.get<Me>('/api/me'))
    } catch (e) {
      if (!(e instanceof ApiError && e.status === 401)) console.error(e)
      setMe(null)
    } finally {
      setCarregando(false)
    }
  }, [])

  useEffect(() => {
    void carregarMe()
  }, [carregarMe])

  async function sair() {
    await api.post('/api/logout').catch(() => undefined)
    setMe(null)
  }

  if (carregando) {
    return <div className="grid min-h-screen place-items-center text-slate-500">Carregando…</div>
  }

  if (!me) {
    return (
      <Routes>
        <Route path="*" element={<Login onEntrar={carregarMe} />} />
      </Routes>
    )
  }

  return (
    <Routes>
      <Route element={<Layout me={me} onSair={sair} />}>
        <Route index element={<Inicio />} />
        <Route path="legislacao" element={<LegislacaoPage />} />
        <Route path="legislacao/:id" element={<DocumentoPage />} />
        <Route path="linha-do-tempo" element={<LinhaDoTempoPage />} />
        <Route path="sql" element={<SqlPage iaHabilitada={me.iaHabilitada} />} />
        <Route path="login" element={<Navigate to="/" replace />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
