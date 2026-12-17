export type FieldError = { field: string; message: string }
export class ApiError extends Error {
  status: number; code: string; fieldErrors: FieldError[]
  constructor(status: number, code: string, message: string, fieldErrors: FieldError[] = []) { super(message); this.status = status; this.code = code; this.fieldErrors = fieldErrors }
}
type Problem = { code?: string; detail?: string; title?: string; fieldErrors?: FieldError[] }

// `expired`/`password` are raised by protected calls; `restored` follows a successful login.
export type SessionEvent = 'expired' | 'password' | 'restored'
const sessionListeners = new Set<(event: SessionEvent) => void>()
let sessionEpoch = 0
export function onSession(listener: (event: SessionEvent) => void) { sessionListeners.add(listener); return () => { sessionListeners.delete(listener) } }
const emit = (event: SessionEvent) => [...sessionListeners].forEach(listener => listener(event))
/** Ignore late 401 responses that belong to a session we already replaced or left. */
export function sessionChanged(restored: boolean) { sessionEpoch++; if (restored) emit('restored') }

const root = '/api/v1'
async function read<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const problem = await response.json().catch(() => ({})) as Problem
    throw new ApiError(response.status, problem.code || 'REQUEST_FAILED', problem.detail || problem.title || '요청을 처리하지 못했습니다.', Array.isArray(problem.fieldErrors) ? problem.fieldErrors : [])
  }
  return response.status === 204 ? undefined as T : response.json() as Promise<T>
}
async function send<T>(path: string, options: RequestInit, retry: boolean): Promise<T> {
  const headers = new Headers(options.headers)
  const method = options.method || 'GET'
  if (!['GET', 'HEAD'].includes(method)) {
    const token = await read<{ token: string; headerName: string }>(await fetch(root + '/auth/csrf', { credentials: 'same-origin', cache: 'no-store' }))
    headers.set(token.headerName, token.token)
    if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  }
  try { return await read<T>(await fetch(root + path, { ...options, headers, credentials: 'same-origin', cache: 'no-store' })) }
  catch (error) {
    if (retry && error instanceof ApiError && error.code === 'CSRF_INVALID' && method !== 'GET') return send<T>(path, options, false)
    throw error
  }
}
const isProtected = (path: string) => path.startsWith('/admin/') || path === '/auth/password'
export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  const epoch = sessionEpoch
  try { return await send<T>(path, options, true) }
  catch (error) {
    if (error instanceof ApiError && isProtected(path) && epoch === sessionEpoch) {
      if (error.status === 401) emit('expired')
      else if (error.code === 'PASSWORD_CHANGE_REQUIRED') emit('password')
    }
    throw error
  }
}
export const json = (method: string, value?: unknown): RequestInit => ({ method, ...(value === undefined ? {} : { body: JSON.stringify(value) }) })
