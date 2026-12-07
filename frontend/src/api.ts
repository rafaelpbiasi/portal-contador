// Cliente da API do backend. Toda chamada leva o cabeçalho X-Portal (proteção contra CSRF no backend).

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function request<T>(method: string, url: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { 'X-Portal': '1' }
  let payload: BodyInit | undefined
  if (body instanceof URLSearchParams) {
    payload = body
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  let res: Response
  try {
    res = await fetch(url, { method, headers, body: payload, credentials: 'same-origin' })
  } catch {
    throw new ApiError(0, 'Sem conexão com o servidor.')
  }

  if (res.status === 204) return undefined as T
  const text = await res.text()
  let data: unknown = undefined
  try {
    data = text ? JSON.parse(text) : undefined
  } catch {
    data = undefined
  }
  if (!res.ok) {
    const msg =
      (data as { erro?: string } | undefined)?.erro ??
      (res.status === 401 ? 'Faça login para continuar.' : `Erro ${res.status} no servidor.`)
    throw new ApiError(res.status, msg)
  }
  return data as T
}

export const api = {
  get: <T,>(url: string) => request<T>('GET', url),
  post: <T,>(url: string, body?: unknown) => request<T>('POST', url, body),
}

// ---- Tipos das respostas ----

export interface Me {
  usuario: string
  iaHabilitada: boolean
  modelo: string
}

export interface GerarResponse {
  sql: string
  explicacao: string
  suposicoes: string[]
  avisos: string[]
}

export interface ExplicarResponse {
  resumo: string
  tabelas: string[]
  passos: { trecho: string; explicacao: string }[]
  riscos: string[]
  melhorias: string[]
}

export interface Fonte {
  titulo: string
  url: string
}

export interface Marco {
  id: string
  data: string
  titulo: string
  descricao: string
  tributos: string[]
  tipo: 'norma' | 'transicao'
  fontes: Fonte[]
}

export interface LinhaQuadro {
  ano: string
  cbs: string
  ibs: string
  pisCofins: string
  ipi: string
  icmsIss: string
}

export interface LinhaDoTempo {
  atualizadoEm: string
  revisado: boolean
  aviso: string
  marcos: Marco[]
  quadroPorAno: LinhaQuadro[]
}
