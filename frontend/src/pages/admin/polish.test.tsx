// @vitest-environment jsdom
import { act, screen, waitFor, within } from '@testing-library/react'
import { NodeSelection } from '@tiptap/pm/state'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { button, closeApp, field, news, openApp, page, problem, richText, settle, type Call, type Reply } from '../../test/app'
import { sanitizeHtml } from '../../lib/richText'
import type { Media } from '../../lib/types'
afterEach(closeApp)
const BODY = /^본문 \(/
const is = (call: Call, method: string, path: string) => call.method === method && call.path === path
const media = (id: string): Media => ({ id, url: `/media/${id}.png`, altText: '', width: 10, height: 10, version: 0 })
const img = (id: string, width?: number) => `<img data-media-id="${id}" src="/media/${id}.png" alt=""${width ? ` width="${width}"` : ''}>`
const member = (id: string, change = {}) => ({ id, nameKo: '회원' + id, nameEn: 'Person ' + id, role: 'MS', membershipStatus: 'CURRENT', isVisible: true, version: 1, ...change })
const paged = (items: unknown[], call: Call) => { const number = Number(new URL(call.path, 'http://x').searchParams.get('page')); return { body: { ...page(items.slice(number * 50, number * 50 + 50), Math.ceil(items.length / 50)), page: number, totalElements: items.length } } }
function newsServer(bodyHtml: string | null, change = {}) {
  let stored = news('12', { bodyHtml, bodyImageIds: ['3'], ...change })
  return (call: Call): Reply | undefined => {
    if (is(call, 'PUT', '/admin/news/12')) stored = { ...stored, ...call.body, version: stored.version + 1 }
    if (call.path === '/admin/news/12') return { body: { ...stored, bodyImages: stored.bodyImageIds!.map(media), coverImage: media('3') } }
  }
}
const pick = (position: number) => act(() => { const { view, state } = richText(BODY); view.dispatch(state.tr.setSelection(NodeSelection.create(state.doc, position))) })

describe('choosing members', () => {
  it.each([['news', '관련 연구원'], ['themes', '참여 연구원']])('%s takes every member, in the order chosen, without a maximum', async (kind, label) => {
    const everyone = Array.from({ length: 130 }, (_, index) => member(String(index + 1), { isVisible: index !== 129 })); const chosen = everyone.slice(0, 128).map(item => item.id)
    const stored = kind === 'news' ? news('12', { memberIds: chosen }) : { id: '12', title: 'T', summary: 'S', descriptionMarkdown: 'D', descriptionHtml: null, imageId: null, memberIds: chosen, isVisible: true, version: 1 }
    const { user, sent } = openApp(`/admin/${kind}/12`, call => call.path.startsWith('/admin/members') ? paged(everyone, call) : call.path === `/admin/${kind}/12` ? { body: { ...stored, ...call.body } } : undefined)
    const last = await screen.findByRole('checkbox', { name: '회원130 · 숨김' }); const group = last.closest('fieldset')!
    expect(group.querySelector('legend')!.textContent).toBe(`${label} · 선택 128`)
    await user.click(last); await user.type(screen.getByLabelText(`${label} 검색`), '129'); await user.click(within(group).getByRole('checkbox', { name: '회원129' }))
    await user.click(within(group).getByRole('button', { name: '회원1 제거' })); expect(group.querySelector('legend')!.textContent).toBe(`${label} · 선택 129`)
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body?.memberIds).toEqual([...chosen.slice(1), '130', '129']))
  }, 20000)
})

describe('member list', () => {
  it('shows everyone under role and membership, keeps hidden people and pages inside a group', async () => {
    const everyone = [member('100', { role: 'UNDERGRADUATE' }), ...Array.from({ length: 60 }, (_, index) => member(String(index + 1), { isVisible: index !== 0 })), member('101', { role: 'PROFESSOR' }), member('102', { membershipStatus: 'ALUMNI' })]
    const { user } = openApp('/admin/members', call => call.path.startsWith('/admin/members') ? paged(everyone, call) : undefined)
    const masters = await screen.findByRole('region', { name: '석사과정 · 현재 구성원' })
    expect(screen.getAllByRole('heading', { level: 2 }).map(item => item.textContent)).toEqual(['교수 · 현재 구성원 1명', '석사과정 · 현재 구성원 60명', '석사과정 · 졸업생 1명', '학부연구생 · 현재 구성원 1명'])
    expect(within(masters).getAllByRole('article')).toHaveLength(20); expect(within(masters).getAllByText('숨김')).toHaveLength(1)
    await user.click(within(masters).getByRole('button', { name: '다음' })); await user.click(within(masters).getByRole('button', { name: '다음' })); expect(within(masters).getByText('회원60')).toBeTruthy()
    expect(screen.getByRole('link', { name: '순서 변경' }).getAttribute('href')).toBe('/admin/members/order'); expect(screen.getByRole('link', { name: /연구원 추가/ }).getAttribute('href')).toBe('/admin/members/new')
    expect(within(masters).getAllByRole('link', { name: '편집' })[0].getAttribute('href')).toBe('/admin/members/41')
  })
  it('deletes the named member and leaves a group when its last page or member is gone', async () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true); let everyone = [member('1', { role: 'PHD', version: 4 }), member('2')]
    const { user, sent } = openApp('/admin/members', call => { if (call.method === 'DELETE') { everyone = everyone.slice(1); return { status: 204 } } return call.path.startsWith('/admin/members') ? paged(everyone, call) : undefined })
    await user.click(within(await screen.findByRole('region', { name: /박사과정/ })).getByRole('button', { name: '삭제' })); expect(confirm.mock.calls[0][0]).toContain('회원1')
    await waitFor(() => expect(screen.queryByRole('region', { name: /박사과정/ })).toBeNull()); expect(sent('DELETE')[0].path).toBe('/admin/members/1?version=4'); expect(screen.getByText('회원2')).toBeTruthy()
  })
})

describe('image size in news text', () => {
  it('stores a chosen width, undoes it in one step and shows it again after saving', async () => {
    const { user, sent } = openApp('/admin/news/12', newsServer(`<p>One${img('3')} two</p>`)); await field(/^제목/); const editor = richText(BODY)
    expect(screen.queryByRole('group', { name: '이미지 크기' })).toBeNull(); pick(4); expect(button('원본').getAttribute('aria-pressed')).toBe('true')
    await user.click(button('보통')); expect(editor.getHTML()).toBe(`<p>One${img('3', 480)} two</p>`); expect(button('보통').getAttribute('aria-pressed')).toBe('true'); expect(editor.state.selection).toBeInstanceOf(NodeSelection)
    expect(screen.getByText('저장하지 않은 변경이 있습니다.')).toBeTruthy(); await user.click(button('작게'))
    await user.click(button('실행 취소')); expect(editor.getHTML()).toContain('width="480"'); await user.click(button('실행 취소')); expect(editor.getHTML()).not.toContain('width'); expect(screen.queryByText('저장하지 않은 변경이 있습니다.')).toBeNull()
    await user.click(button('다시 실행')); await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ bodyHtml: `<p>One${img('3', 480)} two</p>`, bodyImageIds: ['3'] })); closeApp()
    openApp('/admin/news/12', newsServer(String(sent('PUT')[0].body!.bodyHtml))); await field(/^제목/); await act(settle); expect(document.querySelector('.ProseMirror img[data-media-id]')!.getAttribute('width')).toBe('480'); expect(screen.queryByText('저장하지 않은 변경이 있습니다.')).toBeNull()
  })
  it('accepts a typed width from 80 to 1600 and explains anything else', async () => {
    const { user } = openApp('/admin/news/12', newsServer(`<p>One${img('3')}</p>`)); await field(/^제목/); const editor = richText(BODY); pick(4); const box = screen.getByLabelText('이미지 너비(px)')
    for (const wrong of ['79', '1601', '12.5', 'abc']) { await user.clear(box); await user.type(box, wrong + '{Enter}'); expect(screen.getByRole('alert').textContent).toContain('80~1600') }
    expect(editor.getHTML()).not.toContain('width'); await user.clear(box); await user.type(box, '1600{Enter}'); expect(editor.getHTML()).toContain('width="1600"')
    await user.clear(box); await user.tab(); expect(editor.getHTML()).not.toContain('width')
  })
  it('resizes by dragging a corner, stores once on release and ignores a cancelled drag', async () => {
    openApp('/admin/news/12', newsServer(`<p>One${img('3')}</p>`)); await field(/^제목/); const editor = richText(BODY); const image = document.querySelector<HTMLImageElement>('.image-box img')!
    Element.prototype.setPointerCapture = () => {}; image.getBoundingClientRect = () => new DOMRect(0, 0, 300, 200); const send = (type: string, clientX: number, side = 'right') => act(() => { document.querySelector(`.image-handle.bottom.${side}`)!.dispatchEvent(new MouseEvent(type, { bubbles: true, cancelable: true, clientX })) })
    send('pointerdown', 300); send('pointermove', 420); expect(image.style.width).toBe('420px'); expect(editor.getHTML()).not.toContain('width'); send('pointerup', 420); expect(editor.getHTML()).toContain('width="420"'); expect(image.style.width).toBe('')
    expect(document.querySelector('.image-box img')).toBe(image); expect(screen.getByLabelText<HTMLInputElement>('이미지 너비(px)').value).toBe('420')
    send('pointerdown', 0, 'left'); send('pointermove', 900, 'left'); send('pointercancel', 900, 'left'); expect(editor.getHTML()).toContain('width="420"')
    send('pointerdown', 0, 'left'); send('pointermove', 900, 'left'); send('pointerup', 900, 'left'); expect(editor.getHTML()).toContain('width="80"')
    act(() => { editor.commands.undo() }); expect(editor.getHTML()).toContain('width="420"')
  })
  it('keeps a width through pasting and while older attachments move into the text', async () => {
    openApp('/admin/news/12', newsServer(`<p>One${img('3', 200)}</p>`, { bodyImageIds: ['3', '4'] })); await field(/^제목/); const editor = richText(BODY)
    act(() => { editor.commands.setTextSelection(1); editor.view.pasteHTML(`<p>${img('3', 333)}</p>`, new Event('paste') as ClipboardEvent) })
    expect(editor.getHTML()).toContain('width="333"'); expect(editor.getHTML()).toContain('width="200"'); expect(editor.getHTML()).toContain(img('4'))
    act(() => { editor.commands.insertContent('<img data-media-id="3" width="9999">') }); expect(editor.getHTML()).not.toContain('9999')
  })
  it('keeps the size when a save is refused', async () => {
    const server = newsServer(`<p>One${img('3')}</p>`); const { user } = openApp('/admin/news/12', call => call.method === 'PUT' ? problem(409, 'VERSION_CONFLICT') : server(call)); await field(/^제목/); pick(4)
    await user.click(button('크게')); await user.click(button('저장')); await screen.findByText('다른 곳에서 먼저 변경되었습니다'); expect(richText(BODY).getHTML()).toContain('width="800"')
  })
  it('allows a width only on managed images and only within the range', () => {
    const html = (width: string) => sanitizeHtml(`<p width="300">A<img data-media-id="3" src="x" width="${width}" height="50" style="width:9px"></p>`, [media('3')])
    expect(html('300')).toBe(`<p>A${img('3', 300)}</p>`); for (const wrong of ['79', '1601', '50%', '300px', '1e3', '-100', '']) expect(html(wrong)).toBe(`<p>A${img('3')}</p>`)
    expect(sanitizeHtml('<p width="300">A<img data-media-id="3" width="300"></p>')).toBe('<p>A</p>')
  })
})

describe('logo', () => {
  it.each(['/news/1', '/admin', '/admin/login'])('%s shows the supplied image with a name and no replacement text', async path => {
    openApp(path, call => path === '/admin/login' && call.path === '/auth/me' ? { status: 401 } : undefined); const links = await screen.findAllByRole('link', { name: /^HnV Human and Vision Lab/ })
    expect(links).toHaveLength(path === '/news/1' ? 2 : 1); for (const link of links) { expect(link.getAttribute('href')).toBe('/'); expect(link.textContent).toBe(''); const logo = link.querySelector('img')!; expect([logo.getAttribute('src'), logo.alt, logo.width, logo.height]).toEqual(['/images/hnv-logo@4x.png', 'HnV Human and Vision Lab', 366, 205]) }
  })
})
