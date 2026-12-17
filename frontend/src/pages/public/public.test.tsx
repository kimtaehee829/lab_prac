// @vitest-environment jsdom
import { screen, waitFor } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { closeApp, gate, news, openApp, page, problem, site } from '../../test/app'
afterEach(closeApp)
const home = (change = {}) => ({ site: { ...site, ...change }, themes: [], news: [], latestNewsMonth: null })
const member = { id: '1', nameKo: '홍', nameEn: 'Hong', role: 'MS', membershipStatus: 'CURRENT', bio: '', version: 1 }

it('FR-09 shows the configured lab name and affiliation, without member or contact content', async () => {
  openApp('/', () => ({ body: { ...home({ labName: 'Renamed Lab', affiliation: 'New Division' }), members: [member], contactEmail: 'lab@example.com' } }))
  expect(await screen.findByText('Renamed Lab · New Division')).toBeTruthy()
  expect(screen.queryByText('Hong')).toBeNull(); expect(document.body.textContent).not.toContain('lab@example.com')
})

it('FR-20 never describes an uploaded hero image with the default illustration text', async () => {
  const alt = () => document.querySelector('.hero-visual img')?.getAttribute('alt')
  openApp('/', () => ({ body: home({ heroImage: { id: '1', url: '/photo.jpg', altText: '' } }) })); await screen.findByText('Headline'); expect(alt()).toBe('HnV Lab research'); closeApp()
  openApp('/', () => ({ body: home() })); await screen.findByText('Headline'); expect(alt()).toContain('Abstract illustration')
})

it('FR-21 waits for the archive and requests only the latest month', async () => {
  const slow = gate()
  const { calls } = openApp('/news', call => call.path.endsWith('/archive') ? { body: [{ month: '2026-01', count: 1 }], wait: slow.wait } : { body: page([news('1')]) })
  const lists = () => [...new Set(calls.map(call => call.path).filter(path => path.startsWith('/public/news?')))]
  await screen.findByText('Loading…'); expect(lists()).toEqual([])
  slow.open(); await screen.findByText('News 1'); expect(lists()).toEqual(['/public/news?month=2026-01'])
})

it('FR-24 normalizes page, month, category and search from the URL', async () => {
  const { calls } = openApp('/news?all=true&page=abc&month=bad&category=NOPE&q=%20cats%20', call => call.path.endsWith('/archive') ? { body: [] } : { body: page([news('1')], 2) })
  await screen.findByText('1 / 2'); expect(calls.some(call => call.path === '/public/news?q=cats')).toBe(true)
  expect(screen.getByRole<HTMLInputElement>('searchbox').value).toBe('cats')
})

it('filters a whole year, then a month, without combining the two API filters', async () => {
  const { user, calls } = openApp('/news?all=true', call => call.path.endsWith('/archive') ? { body: [{ month: '2026-01', count: 1 }, { month: '2025-12', count: 1 }] } : { body: page([news('1')]) })
  await screen.findByText('News 1')
  await user.selectOptions(screen.getByLabelText('Year'), '2025')
  await waitFor(() => expect(calls.some(call => call.path === '/public/news?year=2025')).toBe(true))
  await user.selectOptions(screen.getByLabelText('Month'), '2025-12')
  await waitFor(() => expect(calls.some(call => call.path === '/public/news?month=2025-12')).toBe(true))
  await user.selectOptions(screen.getByLabelText('Year'), '')
  await waitFor(() => expect(new URLSearchParams(window.location.search).has('year')).toBe(false))
  const lists = calls.filter(call => call.path.startsWith('/public/news?'))
  expect(lists.every(call => { const query = new URL(call.path, 'http://localhost').searchParams; return !(query.has('year') && query.has('month')) })).toBe(true)
})

it('opens a year archive from its URL without replacing it with the latest month', async () => {
  const { calls } = openApp('/news?year=2025', call => call.path.endsWith('/archive') ? { body: [{ month: '2026-01', count: 1 }, { month: '2025-12', count: 1 }] } : { body: page([news('1')]) })
  await screen.findByText('News 1')
  expect(calls.some(call => call.path === '/public/news?year=2025')).toBe(true)
  expect(screen.getByLabelText<HTMLSelectElement>('Year').value).toBe('2025')
  expect(screen.getByLabelText<HTMLSelectElement>('Month').value).toBe('')
})

it('FR-22 does not leave earlier results under a filter that failed to load', async () => {
  const { user } = openApp('/news?all=true', call => call.path.endsWith('/archive') ? { body: [] } : call.path.includes('AWARD') ? { status: 500 } : { body: page([news('1')]) })
  await screen.findByText('News 1'); await user.selectOptions(screen.getByLabelText('Category'), 'AWARD')
  await screen.findByText(/couldn’t load/); expect(screen.queryByText('News 1')).toBeNull()
})

it('FR-19 shows hidden or deleted public content as not found', async () => {
  openApp('/news/5', () => problem(404, 'NOT_FOUND'))
  expect(await screen.findByRole('heading', { name: 'Page not found' })).toBeTruthy(); expect(screen.queryByRole('button', { name: 'Try again' })).toBeNull()
})

it('FR-17 and FR-23 render summary members, safe Markdown and only HTTPS profile links', async () => {
  const links = { websiteUrl: 'javascript:alert(1)', linkedinUrl: 'http://linkedin.com/in/a', googleScholarUrl: 'https://scholar.google.com/citations?user=a' }
  openApp('/research/1', () => ({ body: { id: '1', title: 'Theme', summary: '', descriptionMarkdown: '<b>raw</b> ![x](https://e.com/x.png) [bad](javascript:alert(1))', version: 1, members: [{ ...member, links }] } }))
  await screen.findByRole('heading', { name: 'Hong' })
  expect([...document.querySelectorAll('.profile-links a')].map(link => link.getAttribute('aria-label'))).toEqual(['Hong: Google Scholar'])
  expect(document.querySelectorAll('.prose b, .prose img, .prose a')).toHaveLength(0)
})

it('FR-17 replaces a page that cannot render with a message and keeps the site navigation', async () => {
  vi.spyOn(console, 'error').mockImplementation(() => {}); vi.spyOn(console, 'warn').mockImplementation(() => {})
  openApp('/people', () => ({ body: { items: null } }))
  expect(await screen.findByRole('heading', { name: 'Something went wrong' })).toBeTruthy(); expect(screen.getByRole('link', { name: 'Research' })).toBeTruthy()
})

it('closes the mobile menu after navigation', async () => {
  const { user } = openApp('/', call => ({ body: call.path === '/public/home' ? home() : page([]) }))
  await user.click(screen.getByRole('button', { name: 'Menu' })); await user.click(screen.getByRole('link', { name: 'People' }))
  await waitFor(() => expect(screen.getByRole('button', { name: 'Menu' }).getAttribute('aria-expanded')).toBe('false'))
})
