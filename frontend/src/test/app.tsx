// Test-only API stub. The application itself never falls back to mock data.
import { cleanup, configure, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode } from 'react'
import type { Editor } from '@tiptap/react'
import { vi } from 'vitest'
import App from '../app/App'
// Loaded up front so that the first test does not also wait for the lazy pages.
import '../pages/admin/ContentEditor'
import '../pages/admin/OrderEditor'
import '../pages/admin/SiteEditor'
import type { News } from '../lib/types'

// CI workers may take longer to resolve the real lazy route on first render.
configure({ asyncUtilTimeout: 5000 })

export type Call = { method: string; path: string; body?: Record<string, unknown>; form?: FormData }
export type Reply = { status?: number; body?: unknown; wait?: Promise<void> }
type Handler = (call: Call) => Reply | undefined
export const admin = { id: '1', loginId: 'admin', role: 'ADMIN', requiresPasswordChange: false }
export const page = (items: unknown[], totalPages = items.length ? 1 : 0) => ({ items, page: 0, size: 12, totalElements: items.length, totalPages })
export const news = (id: string, change: Partial<News> = {}) => ({ id, title: 'News ' + id, summary: 'Summary', issueMonth: '2026-01', category: 'RESEARCH', bodyMarkdown: 'Body', status: 'PUBLISHED', version: 1, coverImageId: null, bodyImageIds: [], memberIds: [], themeIds: [], ...change })
export const site = { labName: 'HnV Lab', affiliation: 'Sahmyook University', headline: 'Headline', introduction: 'Intro', heroImageId: null, heroImageAlt: '', featuredThemeIds: [], featuredNewsIds: [], version: 1 }
export const problem = (status: number, code: string, extra = {}): Reply => ({ status, body: { code, detail: code, ...extra } })
export function gate() { let open!: () => void; const wait = new Promise<void>(resolve => { open = resolve }); return { wait, open } }

/** Opens the real app at `path`. Unhandled requests return an empty page and a valid administrator. */
export function openApp(path: string, handler: Handler) {
  const calls: Call[] = []
  vi.stubGlobal('fetch', async (input: string, options: RequestInit = {}) => {
    const path = input.replace('/api/v1', '')
    if (path === '/auth/csrf') return Response.json({ token: 'token', headerName: 'X-CSRF-TOKEN' })
    const call: Call = { method: options.method || 'GET', path, body: typeof options.body === 'string' ? JSON.parse(options.body) : undefined, form: options.body instanceof FormData ? options.body : undefined }
    calls.push(call)
    const reply = handler(call) ?? (path === '/auth/me' ? { body: admin } : { body: page([]) })
    await reply.wait
    return reply.status === 204 ? new Response(null, { status: 204 }) : Response.json(reply.body ?? {}, { status: reply.status || 200 })
  })
  window.scrollTo = () => {}
  // jsdom has no layout; the text editor asks for the cursor position when it scrolls to it.
  Range.prototype.getClientRects = () => [] as unknown as DOMRectList; Range.prototype.getBoundingClientRect = () => new DOMRect()
  window.history.replaceState(null, '', path)
  render(<StrictMode><App /></StrictMode>)
  return { calls, user: userEvent.setup(), sent: (method: string) => calls.filter(call => call.method === method) }
}
export function closeApp() { cleanup(); vi.unstubAllGlobals(); vi.restoreAllMocks() }
export const field = (name: RegExp | string) => screen.findByLabelText<HTMLInputElement>(name)
export const button = (name: RegExp | string) => screen.getByRole<HTMLButtonElement>('button', { name })
/** Lets already resolved responses reach the page. */
export const settle = () => new Promise<void>(resolve => setTimeout(resolve, 30))
/** The editor behind a rich text field. jsdom has no layout, so tests change its text through the library. */
export const richText = (name: RegExp | string) => (screen.getByRole('textbox', { name }) as HTMLElement & { editor: Editor }).editor
