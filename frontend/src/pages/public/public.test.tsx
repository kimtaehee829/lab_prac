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
  await screen.findByRole('link', { name: 'Hong' }); expect(document.querySelectorAll('.prose b, .prose img, .prose a')).toHaveLength(0); closeApp()
  openApp('/people', () => ({ body: page([{ ...member, links }]) })); await screen.findByRole('heading', { name: 'Hong' })
  expect([...document.querySelectorAll('.profile-links a')].map(link => link.getAttribute('aria-label'))).toEqual(['Hong: Google Scholar'])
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

const photo = (id: string) => ({ id, url: `/media/${id}.png`, altText: '', width: 1, height: 1, version: 0 })
it('places managed images in the text once and lists older attachments after it', async () => {
  const bodyHtml = '<p>One<img data-media-id="5" src="https://evil.test/x.png" onerror="x()">Two</p><p><img data-media-id="99" src="/media/99.png"><img src="https://evil.test/y.png"></p>'
  openApp('/news/1', () => ({ body: news('1', { bodyHtml, bodyImages: [{ ...photo('5'), sourceCredit: 'Photo by A' }, photo('6')], coverImage: photo('5') } as never) }))
  await screen.findByText('Photo by A'); const images = [...document.querySelectorAll('.article img')]
  expect(images.map(image => [image.getAttribute('src'), image.getAttribute('alt')])).toEqual([['/media/5.png', 'News 1, image 1'], ['/media/6.png', 'News 1, image 2']])
  expect(images[0].closest('.rich-content')).toBeTruthy(); expect(images[0].hasAttribute('onerror')).toBe(false); expect(images[1].closest('figure')).toBeTruthy()
})

it('shows news contributors as named faces that lead to the People list', async () => {
  openApp('/news/1', () => ({ body: news('1', { members: [{ ...member, photo: photo('3') }, { ...member, id: '2', nameEn: 'Kim' }] } as never) }))
  const links = [await screen.findByRole('link', { name: 'Hong' }), screen.getByRole('link', { name: 'Kim' })]
  expect(links.map(link => [link.getAttribute('href'), link.querySelector('img')!.getAttribute('src')])).toEqual([['/people?member=1', '/media/3.png'], ['/people?member=2', '/images/member-placeholder.svg']])
})

const alumni = Array.from({ length: 60 }, (_, index) => ({ ...member, id: String(index + 1), nameEn: 'Alum ' + (index + 1), role: index === 55 ? 'PHD' : 'MS', membershipStatus: 'ALUMNI' }))
const people = (call: { path: string }) => {
  const url = new URL(call.path, 'http://x'); const number = Number(url.searchParams.get('page')); const id = /^\/public\/members\/(\d+)$/.exec(url.pathname)?.[1]
  if (id) { const found = alumni.find(item => item.id === id); return found ? { body: found } : problem(404, 'NOT_FOUND') }
  return url.searchParams.get('membershipStatus') === 'ALUMNI' ? { body: { ...page(alumni.slice(number * 50, number * 50 + 50), 2), page: number } } : { body: page([{ ...member, id: '900', nameEn: 'Current person' }]) }
}
it('opens the tab and page that hold the requested person, then scrolls to and focuses the card', async () => {
  const scroll = vi.fn(); Element.prototype.scrollIntoView = scroll
  const { user, calls } = openApp('/people?member=56', people); const card = await screen.findByRole('article', { name: 'Alum 56' })
  await waitFor(() => expect(document.activeElement).toBe(card)); expect(scroll).toHaveBeenCalledWith({ block: 'center' }); expect(location.pathname).toBe('/people')
  expect(screen.getByRole('button', { name: 'Alumni' }).getAttribute('aria-pressed')).toBe('true'); expect(screen.getByText('2 / 2')).toBeTruthy(); expect(document.querySelectorAll('[data-target]')).toHaveLength(1)
  await user.click(screen.getByRole('button', { name: 'Previous' })); await screen.findByText('Alum 1'); expect(location.search).toBe('?status=ALUMNI'); expect(document.querySelector('[data-target]')).toBeNull()
  await user.click(screen.getByRole('button', { name: 'Current members' })); await screen.findByText('Current person'); expect(location.search).toBe(''); expect(calls.every(call => call.method === 'GET')).toBe(true)
})

it.each(['777', 'abc'])('says that person %s is not listed and still shows the list', async id => {
  openApp('/people?member=' + id, people); expect((await screen.findByRole('alert')).textContent).toContain('isn’t listed'); expect(await screen.findByText('Current person')).toBeTruthy()
})

it('offers a retry when looking up a person fails', async () => {
  let fail = true; const { user } = openApp('/people?member=2', call => fail ? { status: 500 } : people(call))
  const again = await screen.findByRole('button', { name: 'Try again' }); expect(screen.queryByText(/isn’t listed/)).toBeNull(); fail = false; await user.click(again); expect(await screen.findByRole('article', { name: 'Alum 2' })).toBeTruthy()
})

it('shows research participants with the same faces and links as news, not with large cards', async () => {
  openApp('/research/1', () => ({ body: { id: '1', title: 'Theme', summary: 'S', descriptionMarkdown: 'D', version: 0, members: [{ ...member, photo: photo('3') }, { ...member, id: '2', nameEn: 'Kim' }] } }))
  const links = [await screen.findByRole('link', { name: 'Hong' }), screen.getByRole('link', { name: 'Kim' })]
  expect(links.map(link => link.getAttribute('href'))).toEqual(['/people?member=1', '/people?member=2']); expect(links.every(link => link.closest('.contributors'))).toBe(true); expect(document.querySelector('.member-card')).toBeNull()
})

it('honours a stored image width in the public article', async () => {
  openApp('/news/1', () => ({ body: news('1', { bodyHtml: '<p>One<img data-media-id="5" src="x" width="320" height="9"></p>', bodyImages: [photo('5')] } as never) }))
  await screen.findByText('One'); const image = document.querySelector('.rich-content img')!; expect(image.getAttribute('width')).toBe('320'); expect(image.hasAttribute('height')).toBe(false)
})
