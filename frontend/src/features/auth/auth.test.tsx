// @vitest-environment jsdom
import { screen, waitFor } from '@testing-library/react'
import type { UserEvent } from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { admin, button, closeApp, field, news, openApp, page, problem } from '../../test/app'
afterEach(closeApp)
const expired = problem(401, 'UNAUTHENTICATED')
async function logIn(user: UserEvent) { await user.type(await field('아이디'), 'admin'); await user.type(await field('비밀번호'), 'test-only-pass'); await user.click(button('로그인')) }

it('FR-04 recovers an expired list in the same tab and loads it automatically', async () => {
  let active = true
  const { user } = openApp('/admin', call => {
    if (call.path === '/auth/login') { active = true; return { body: admin } }
    if (!active) return expired
    if (call.path === '/admin/dashboard') return { body: { newsCount: 0, memberCount: 0, themeCount: 0, draftNewsCount: 0, recentChanges: [] } }
    if (call.path.startsWith('/admin/news')) return { body: page([news('7')]) }
  })
  await screen.findByText('최근 수정'); active = false; await user.click(screen.getByRole('link', { name: '뉴스 관리' }))
  await screen.findByRole('dialog', { name: '로그인이 만료되었습니다' }); await logIn(user)
  expect(await screen.findByText('News 7')).toBeTruthy(); expect(screen.queryByRole('dialog')).toBeNull()
})

it('FR-04 can also leave an expired list for the login page', async () => {
  const { user } = openApp('/admin/news', call => call.path.startsWith('/admin/') ? expired : undefined)
  await user.click(await screen.findByRole('button', { name: '로그인 화면으로' }))
  expect(await screen.findByRole('heading', { name: '관리자 로그인' })).toBeTruthy(); expect(location.pathname).toBe('/admin/login')
})

it('FR-04 keeps editor input through expiry, login and the repeated save', async () => {
  let active = true
  const { user, sent } = openApp('/admin/news/12', call => {
    if (call.path === '/auth/login') { active = true; return { body: admin } }
    if (!active) return expired
    if (call.method === 'PUT') return { body: news('12', { ...call.body, version: 2 }) }
    if (call.path === '/admin/news/12') return { body: news('12') }
  })
  await user.type(await field(/^제목/), ' edited'); active = false; await user.click(button('저장')); await screen.findByRole('dialog'); await logIn(user)
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull()); expect((await field(/^제목/)).value).toBe('News 12 edited')
  await user.click(button('저장')); await screen.findByText(/^저장했습니다/)
  expect(sent('PUT').at(-1)?.body).toMatchObject({ title: 'News 12 edited', version: 1 })
})

it('FR-04 treats a 401 during logout as logged out', async () => {
  const { user } = openApp('/admin/news', call => call.path === '/auth/logout' ? expired : undefined)
  await user.click(await screen.findByRole('button', { name: '로그아웃' }))
  expect(await screen.findByRole('heading', { name: '관리자 로그인' })).toBeTruthy(); expect(screen.queryByRole('dialog')).toBeNull()
})

it('FR-12 asks before logging out with unsaved input', async () => {
  const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false); const { user, sent } = openApp('/admin/news/new', () => undefined)
  await user.type(await field(/^제목/), 'x'); await user.click(button('로그아웃')); expect(confirm).toHaveBeenCalled(); expect(sent('POST')).toHaveLength(0)
})

it('FR-04 moves to the password page when the server requires a change', async () => {
  openApp('/admin/news', call => call.path.startsWith('/admin/') ? problem(403, 'PASSWORD_CHANGE_REQUIRED') : undefined)
  expect(await screen.findByRole('heading', { name: '비밀번호 변경' })).toBeTruthy(); expect(screen.queryByRole('link', { name: '뉴스 관리' })).toBeNull()
})

it('FR-04 warns before a required password change would discard an open editor', async () => {
  const { user } = openApp('/admin/news/12', call => call.method === 'PUT' ? problem(403, 'PASSWORD_CHANGE_REQUIRED') : call.path === '/admin/news/12' ? { body: news('12') } : undefined)
  await user.type(await field(/^제목/), '!'); await user.click(button('저장')); await user.click(await screen.findByRole('button', { name: '돌아가서 복사하기' }))
  expect((await field(/^제목/)).value).toBe('News 12!')
})

it('FR-14 forces the first password change, then shows the result on the login page', async () => {
  let changed = false
  const { user, calls } = openApp('/admin/news', call => {
    if (call.path === '/auth/me') return expired
    if (call.path === '/auth/login') return { body: { ...admin, requiresPasswordChange: !changed } }
    if (call.path === '/auth/password') { changed = true; return { status: 204 } }
    if (call.path === '/admin/dashboard') return { body: { newsCount: 0, memberCount: 0, themeCount: 0, draftNewsCount: 0, recentChanges: [] } }
  })
  await logIn(user); await screen.findByRole('heading', { name: '비밀번호 변경' }); expect(calls.some(call => call.path.startsWith('/admin/'))).toBe(false)
  await user.type(await field('현재 비밀번호'), '0000'); await user.type(await field('새 비밀번호'), 'new-pass-1'); await user.type(await field('새 비밀번호 확인'), 'new-pass-1')
  await user.click(button('변경하고 다시 로그인'))
  expect(await screen.findByText(/비밀번호를 변경했습니다/)).toBeTruthy(); expect(location.pathname).toBe('/admin/login')
  await logIn(user); expect(await screen.findByRole('heading', { name: '관리자 홈' })).toBeTruthy()
})

it('shows a Korean login error for a code-only server message', async () => {
  const { user } = openApp('/admin/login', call => call.path === '/auth/me' ? expired : call.path === '/auth/login' ? problem(401, 'LOGIN_FAILED') : undefined)
  await logIn(user); expect((await screen.findByRole('alert')).textContent).toBe('아이디 또는 비밀번호가 올바르지 않습니다.')
})
