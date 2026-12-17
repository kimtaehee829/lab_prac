export class ApiError extends Error {
  status: number; code: string
  constructor(status: number, code: string, message: string) { super(message); this.status = status; this.code = code }
}
type Problem = { code?: string; detail?: string; title?: string }
const root = '/api/v1'
async function read<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const problem = await response.json().catch(() => ({})) as Problem
    throw new ApiError(response.status, problem.code || 'REQUEST_FAILED', problem.detail || problem.title || '요청을 처리하지 못했습니다.')
  }
  return response.status === 204 ? undefined as T : response.json() as Promise<T>
}
export async function api<T>(path: string, options: RequestInit = {}, retry = true): Promise<T> {
  const headers = new Headers(options.headers)
  const method = options.method || 'GET'
  if (!['GET', 'HEAD'].includes(method)) {
    const token = await read<{ token: string; headerName: string }>(await fetch(root + '/auth/csrf', { credentials: 'same-origin', cache: 'no-store' }))
    headers.set(token.headerName, token.token)
    if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  }
  try { return await read<T>(await fetch(root + path, { ...options, headers, credentials: 'same-origin', cache: 'no-store' })) }
  catch (error) {
    if (retry && error instanceof ApiError && error.code === 'CSRF_INVALID' && method !== 'GET') return api<T>(path, options, false)
    throw error
  }
}
export const json = (method: string, value?: unknown): RequestInit => ({ method, ...(value === undefined ? {} : { body: JSON.stringify(value) }) })
