import { afterEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError, json } from './api'
const response = (value: unknown, status = 200) => new Response(JSON.stringify(value), { status, headers: { 'Content-Type': 'application/json' } })
afterEach(() => vi.unstubAllGlobals())
describe('session API client', () => {
  it('refreshes a rejected CSRF token once and sends the new token with JSON login', async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(response({ token: 'first', headerName: 'X-CSRF-TOKEN' })).mockResolvedValueOnce(response({ code: 'CSRF_INVALID', detail: '만료' }, 403)).mockResolvedValueOnce(response({ token: 'fresh', headerName: 'X-CSRF-TOKEN' })).mockResolvedValueOnce(response({ id: '1', requiresPasswordChange: true }))
    vi.stubGlobal('fetch', fetchMock)
    expect(await api('/auth/login', json('POST', { loginId: 'admin', password: 'test-only' }))).toEqual({ id: '1', requiresPasswordChange: true })
    expect(fetchMock).toHaveBeenCalledTimes(4)
    const options = fetchMock.mock.calls[3][1] as RequestInit
    expect(new Headers(options.headers).get('X-CSRF-TOKEN')).toBe('fresh')
    expect(options.credentials).toBe('same-origin')
    expect(new Headers(options.headers).get('Content-Type')).toBe('application/json')
  })
  it('keeps authentication failures available to the form without retrying or redirecting', async () => {
    const fetchMock = vi.fn().mockResolvedValue(response({ code: 'UNAUTHENTICATED', detail: '로그인이 필요합니다.' }, 401))
    vi.stubGlobal('fetch', fetchMock)
    await expect(api('/admin/news')).rejects.toMatchObject({ status: 401, code: 'UNAUTHENTICATED' } satisfies Partial<ApiError>)
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })
  it('does not attach a JSON content type to multipart uploads', async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(response({ token: 'token', headerName: 'X-CSRF-TOKEN' })).mockResolvedValueOnce(response({ id: '5' }))
    vi.stubGlobal('fetch', fetchMock)
    const body = new FormData(); body.append('file', new Blob(['test'], { type: 'image/png' }), 'test.png')
    await api('/admin/media', { method: 'POST', body })
    const options = fetchMock.mock.calls[1][1] as RequestInit
    expect(options.body).toBe(body)
    expect(new Headers(options.headers).has('Content-Type')).toBe(false)
  })
})
