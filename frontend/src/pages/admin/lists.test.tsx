// @vitest-environment jsdom
import { act, screen, waitFor } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { button, closeApp, gate, news, openApp, page, problem, settle } from '../../test/app'
afterEach(closeApp)

it('FR-03 never shows or deletes another kind of content while a list is changing', async () => {
  vi.spyOn(window, 'confirm').mockReturnValue(true); const slow = gate()
  const { user, calls, sent } = openApp('/admin/news', call => call.path.startsWith('/admin/news') ? { body: page([news('7')], 3) } : call.path.startsWith('/admin/members') ? { status: 503, wait: slow.wait } : undefined)
  await user.click(await screen.findByRole('button', { name: '다음' })); await waitFor(() => expect(button('삭제').disabled).toBe(false))
  await user.click(screen.getByRole('link', { name: '연구원 관리' })); await screen.findByRole('heading', { name: '연구원 관리' })
  expect(screen.queryByText('News 7')).toBeNull(); expect(screen.queryByRole('button', { name: '삭제' })).toBeNull()
  await act(async () => { slow.open(); await settle() })
  expect(screen.queryByText('News 7')).toBeNull(); expect(sent('DELETE')).toHaveLength(0)
  const reads = calls.filter(call => call.path.startsWith('/admin/members'))
  expect(reads.length).toBeGreaterThan(0); expect(reads.every(call => call.path.endsWith('?size=50&page=0'))).toBe(true)
})

it('FR-03 names the item in the confirmation and deletes exactly that item', async () => {
  const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true)
  const { user, sent } = openApp('/admin/news', call => call.method === 'DELETE' ? { status: 204 } : call.path.startsWith('/admin/news') ? { body: page([news('7', { version: 5 })]) } : undefined)
  await user.click(await screen.findByRole('button', { name: '삭제' })); expect(confirm.mock.calls[0][0]).toContain('News 7')
  await waitFor(() => expect(sent('DELETE').map(call => call.path)).toEqual(['/admin/news/7?version=5']))
})

it('FR-11 moves to the last existing page after the final item of a page is deleted', async () => {
  vi.spyOn(window, 'confirm').mockReturnValue(true); let deleted = false
  const { user } = openApp('/admin/news?page=1', call => {
    if (call.method === 'DELETE') { deleted = true; return { status: 204 } }
    if (call.path === '/admin/news?page=1') return { body: { ...page(deleted ? [] : [news('13')]), totalElements: deleted ? 12 : 13, totalPages: deleted ? 1 : 2 } }
    if (call.path === '/admin/news?page=0') return { body: page([news('1')]) }
  })
  await screen.findByText('News 13'); await user.click(button('삭제'))
  expect(await screen.findByText('News 1')).toBeTruthy(); expect(screen.queryByText('등록된 항목이 없습니다.')).toBeNull(); expect(location.search).toBe('')
})

it('FR-18 applies the draft filter used by the dashboard link', async () => {
  const { calls, user } = openApp('/admin', call => call.path === '/admin/dashboard' ? { body: { newsCount: 2, memberCount: 0, themeCount: 0, draftNewsCount: 1, recentChanges: [] } } : undefined)
  await user.click(await screen.findByRole('link', { name: /임시 뉴스/ }))
  await waitFor(() => expect(calls.some(call => call.path === '/admin/news?page=0&status=DRAFT')).toBe(true))
  expect(screen.getByLabelText<HTMLSelectElement>('공개 상태').value).toBe('DRAFT')
})

it('reloads the list and explains an outdated action', async () => {
  let version = 1
  const { user, sent } = openApp('/admin/news', call => {
    if (call.method === 'PATCH') { version = 2; return problem(409, 'VERSION_CONFLICT') }
    if (call.path.startsWith('/admin/news')) return { body: page([news('7', { version })]) }
  })
  await user.click(await screen.findByRole('button', { name: '숨김' })); expect((await screen.findByRole('alert')).textContent).toContain('먼저 변경된')
  await waitFor(() => expect(button('숨김').disabled).toBe(false)); await user.click(button('숨김'))
  await waitFor(() => expect(sent('PATCH').at(-1)?.body?.version).toBe(2))
})

it('FR-19 shows Korean text for unknown administrator pages and deleted items', async () => {
  openApp('/admin/unknown', () => undefined); expect(await screen.findByRole('heading', { name: '페이지를 찾을 수 없습니다' })).toBeTruthy(); closeApp()
  openApp('/admin/news/5', call => call.path === '/admin/news/5' ? problem(404, 'NOT_FOUND') : undefined)
  expect(await screen.findByText(/삭제되었거나 존재하지 않는/)).toBeTruthy(); expect(screen.queryByRole('button', { name: '다시 시도' })).toBeNull()
})
