// @vitest-environment jsdom
import { act, screen, waitFor, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { button, closeApp, field, gate, news, openApp, page, problem, richText, settle, type Call, type Reply } from '../../test/app'
import type { Media } from '../../lib/types'
import { dropOrder } from './dropOrder'
afterEach(closeApp)
const BODY = /^본문 \(/; const FILES = '본문에 넣을 이미지 파일'
const is = (call: Call, method: string, path: string) => call.method === method && call.path === path
const png = (name = 'a.png') => new File(['x'], name, { type: 'image/png' })
const media = (id: string): Media => ({ id, url: `/media/${id}.png`, altText: '', width: 10, height: 10, version: 0 })
const img = (id: string) => `<img data-media-id="${id}" src="/media/${id}.png" alt="">`
const idsOf = (html: string) => [...html.matchAll(/data-media-id="(\d+)"/g)].map(match => match[1])
/** Stores news like the server: image objects always accompany the IDs. */
function newsServer(change: Parameters<typeof news>[1], more?: (call: Call) => Reply | undefined) {
  let stored = news('12', change); const full = () => ({ ...stored, bodyImages: (stored.bodyImageIds || []).map(media), coverImage: media(stored.coverImageId || '0') })
  return (call: Call) => more?.(call) ?? (is(call, 'PUT', '/admin/news/12') ? (stored = { ...stored, ...call.body, version: stored.version + 1 }, { body: full() }) : call.path === '/admin/news/12' ? { body: full() } : undefined)
}
const uploads = (first = 50, wait?: () => Promise<void> | undefined) => { let next = first; return (call: Call): Reply | undefined => is(call, 'POST', '/admin/media') ? { status: 201, body: media(String(next++)), wait: wait?.() } : undefined }

describe('editors without an image library', () => {
  it.each(['/admin/news/new', '/admin/members/new', '/admin/themes/new'])('%s offers uploads only and never reads the library', async path => {
    const { calls } = openApp(path, () => undefined); await screen.findByRole('button', { name: '저장' })
    expect(document.body.textContent).not.toContain('올려 둔 이미지'); expect(document.querySelectorAll('input[type=file]').length).toBeGreaterThan(0)
    expect(calls.some(call => call.path.startsWith('/admin/media'))).toBe(false)
  })
  it('says what the visibility checkboxes do', async () => {
    openApp('/admin/members/new', () => undefined); const box = await field('People 목록과 프로필에 공개')
    expect(document.getElementById(box.getAttribute('aria-describedby')!)?.textContent).toContain('방문자에게 보이지 않고'); closeApp()
    openApp('/admin/themes/new', () => undefined); expect(await field('Research 목록과 상세 페이지에 공개')).toBeTruthy()
  })
})

describe('images inside news text', () => {
  it('inserts at the saved caret while later typing goes on, and locks saving meanwhile', async () => {
    const slow = gate(); const { user, sent } = openApp('/admin/news/12', newsServer({ bodyMarkdown: 'One two' }, uploads(50, () => slow.wait)))
    await field(/^제목/); const editor = richText(BODY); act(() => { editor.commands.setTextSelection(4) })
    await user.upload(screen.getByLabelText(FILES), [png('a.png'), png('b.png')])
    expect(button('이미지 올리는 중…').disabled).toBe(true); expect(document.querySelector('.image-place')).toBeTruthy()
    act(() => { editor.commands.insertContentAt(1, 'Start '); editor.commands.insertContentAt(editor.state.doc.content.size - 1, ' end') })
    await act(async () => { slow.open(); await settle(); await settle() })
    expect(editor.getHTML()).toBe(`<p>Start One${img('50')}${img('51')} two end</p>`); expect(document.querySelector('.image-place')).toBeNull()
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ bodyHtml: `<p>Start One${img('50')}${img('51')} two end</p>`, bodyImageIds: ['50', '51'], coverImageId: null }))
    expect(screen.getByAltText('자동 대표 이미지 미리보기').getAttribute('src')).toBe('/media/50.png')
  })

  it('does not replace selected text and retries a failed file at its own place', async () => {
    let fail = true; const ok = uploads()
    const { user } = openApp('/admin/news/12', newsServer({ bodyMarkdown: 'One two' }, call => fail && is(call, 'POST', '/admin/media') ? problem(503, 'IMAGE_PROCESSING_BUSY') : ok(call)))
    await user.type(await field(/^제목/), '!'); const editor = richText(BODY); act(() => { editor.commands.setTextSelection({ from: 1, to: 4 }) })
    await user.upload(screen.getByLabelText(FILES), png('lab.png')); expect((await screen.findByRole('alert')).textContent).toContain('다른 이미지를 처리')
    act(() => { editor.commands.insertContentAt(8, '!') }); fail = false
    await user.click(button('lab.png 다시 시도')); await waitFor(() => expect(editor.getHTML()).toBe(`<p>One${img('50')} two!</p>`))
    expect(screen.queryByRole('alert')).toBeNull(); expect((await field(/^제목/)).value).toBe('News 12!')
  })

  it('follows the document order, forgets deleted images and stops at 20', async () => {
    const ids = Array.from({ length: 19 }, (_, index) => String(index + 1))
    const { user, sent } = openApp('/admin/news/12', newsServer({ bodyHtml: `<p>Text${ids.map(img).join('')}</p>`, bodyImageIds: ids }, uploads()))
    await field(/^제목/); const editor = richText(BODY); act(() => { editor.commands.setTextSelection(1) })
    await user.upload(screen.getByLabelText(FILES), [png('a.png'), png('b.png')])
    expect((await screen.findByRole('alert')).textContent).toContain('개수를 넘어'); expect(sent('POST')).toHaveLength(1); expect(button('이미지 넣기').getAttribute('aria-disabled')).toBe('true')
    act(() => { editor.commands.setNodeSelection(6); editor.commands.deleteSelection() })
    expect(button('이미지 넣기').getAttribute('aria-disabled')).toBeNull()
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body?.bodyImageIds).toEqual(['50', ...ids.slice(1)]))
  })

  it('drops remote, base64 and unknown images from pasted HTML and takes addresses only from uploads', async () => {
    openApp('/admin/news/12', newsServer({ bodyHtml: `<p>A${img('3')}</p>`, bodyImageIds: ['3'] })); await field(/^제목/); const editor = richText(BODY)
    act(() => { editor.view.pasteHTML('<p>x<img src="https://evil.test/a.png"><img src="data:image/png;base64,AA"><img data-media-id="99" src="/media/99.png"><img data-media-id="3" src="https://evil.test/b.png"></p>', new Event('paste') as ClipboardEvent); editor.commands.insertContent('![a](https://evil.test/c.png) ') })
    expect(editor.getHTML()).not.toContain('src="https://evil'); expect(editor.getHTML()).not.toContain('base64'); expect(new Set(idsOf(editor.getHTML()))).toEqual(new Set(['3']))
  })

  it('shows older attachments in the text without changing anything until it is edited', async () => {
    const { user, sent } = openApp('/admin/news/12', newsServer({ bodyMarkdown: '**Old**', bodyImageIds: ['7', '8'] }))
    await user.type(await field(/^제목/), '!'); const editor = richText(BODY)
    expect(editor.getHTML()).toBe(`<p><strong>Old</strong></p><p>${img('7')}</p><p>${img('8')}</p>`); expect(screen.getByText(/따로 첨부했던 이미지 2개/)).toBeTruthy()
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ bodyHtml: null, bodyMarkdown: '**Old**', bodyImageIds: ['7', '8'] })); await act(settle)
    act(() => { editor.commands.insertContentAt(1, 'New ') }); await user.click(button('저장'))
    await waitFor(() => expect(sent('PUT')[1]?.body).toMatchObject({ bodyMarkdown: '**Old**', bodyImageIds: ['7', '8'] })); expect(idsOf(String(sent('PUT')[1].body!.bodyHtml))).toEqual(['7', '8'])
    await act(settle); expect(screen.queryByText(/따로 첨부했던/)).toBeNull(); expect(idsOf(editor.getHTML())).toEqual(['7', '8'])
  })

  it('is not marked as changed by opening older attachments or by undoing every edit', async () => {
    openApp('/admin/news/12', newsServer({ bodyHtml: '<p>Text</p>', bodyImageIds: ['7'] })); await field(/^제목/); await act(settle)
    expect(screen.queryByText('저장하지 않은 변경이 있습니다.')).toBeNull(); act(() => { richText(BODY).commands.insertContentAt(1, 'x') }); expect(screen.getByText('저장하지 않은 변경이 있습니다.')).toBeTruthy()
    act(() => { richText(BODY).commands.undo() }); expect(screen.queryByText('저장하지 않은 변경이 있습니다.')).toBeNull()
  })

  it('needs text, not only images, to publish and keeps theme text free of images', async () => {
    const { user, sent } = openApp('/admin/news/12', newsServer({ bodyMarkdown: '', bodyHtml: `<p>${img('3')}</p>`, bodyImageIds: ['3'], status: 'DRAFT' }))
    await field(/^제목/); await user.click(button('저장하고 공개')); expect(await screen.findByText(/이미지만으로는 공개할 수 없습니다/)).toBeTruthy(); expect(sent('PUT')).toHaveLength(0); closeApp()
    openApp('/admin/themes/new', () => undefined); await field(/^제목/); expect(screen.queryByRole('button', { name: '이미지 넣기' })).toBeNull()
  })
})

describe('member order by role', () => {
  it('takes the shown position of a dropped row, also when it was released outside the list', () => {
    const ids = ['a', 'b', 'c']
    expect(dropOrder(ids, { id: 'a', index: 2 })).toEqual(['b', 'c', 'a']); expect(dropOrder(ids, { id: 'c', index: 0 })).toEqual(['c', 'a', 'b'])
    expect(dropOrder(ids, { id: 'b', index: 1 })).toBe(ids); expect(dropOrder(ids, { id: 'x', index: 0 })).toBe(ids)
  })
  const member = (id: string, role: string, change = {}) => ({ id, nameKo: '회원' + id, role, membershipStatus: 'CURRENT', isVisible: true, version: 1, ...change })
  // Stored positions mix the roles on purpose.
  const mixed = [member('1', 'MS'), member('2', 'PROFESSOR'), member('3', 'PHD', { membershipStatus: 'ALUMNI' }), member('4', 'MS', { isVisible: false }), member('5', 'PHD'), member('6', 'MS', { membershipStatus: 'ALUMNI' }), member('7', 'UNDERGRADUATE'), member('8', 'INTEGRATED'), member('9', 'POSTDOC')]
  it('groups roles in their usual order, moves only inside a group and saves everyone at once', async () => {
    const { user, sent } = openApp('/admin/members/order', call => call.method === 'PUT' ? { body: { items: (call.body!.items as { id: string }[]).map((item, index) => ({ id: item.id, version: 2, sortOrder: index })) } } : call.path.startsWith('/admin/members') ? { body: page(mixed) } : undefined)
    const masters = await screen.findByRole('list', { name: '석사과정 · 현재 구성원 순서' })
    expect(screen.getAllByRole('heading', { level: 2 }).map(item => item.textContent)).toEqual(['교수 · 현재 구성원', '박사후연구원 · 현재 구성원', '박사과정 · 현재 구성원', '박사과정 · 졸업생', '석사과정 · 현재 구성원', '석사과정 · 졸업생', '석박사통합과정 · 현재 구성원', '학부연구생 · 현재 구성원'])
    expect(button('순서 저장').disabled).toBe(true)
    for (const name of ['회원1 위로 이동', '회원4 아래로 이동', '회원5 아래로 이동']) { expect(button(name).getAttribute('aria-disabled')).toBe('true'); await user.click(button(name)) }
    expect(button('순서 저장').disabled).toBe(true)
    await user.click(button('회원4 위로 이동')); expect(within(masters).getAllByRole('listitem').map(item => item.textContent)).toEqual([expect.stringContaining('회원4'), expect.stringContaining('회원1')])
    await user.click(button('순서 저장')); await screen.findByText(/순서를 저장했습니다/)
    expect((sent('PUT')[0].body!.items as { id: string }[]).map(item => item.id)).toEqual(['2', '9', '5', '3', '4', '1', '6', '8', '7'])
  })
  it('moves a person whose role changed elsewhere to the new group and keeps the chosen order', async () => {
    let latest = mixed
    const { user } = openApp('/admin/members/order', call => call.method === 'PUT' ? problem(409, 'VERSION_CONFLICT') : call.path.startsWith('/admin/members') ? { body: page(latest) } : undefined)
    await user.click(await screen.findByRole('button', { name: '회원4 위로 이동' })); latest = [...mixed.map(item => item.id === '5' ? member('5', 'MS', { version: 2 }) : item), member('10', 'MS')]
    await user.click(button('순서 저장')); await user.click(await screen.findByRole('button', { name: '최신 목록에 내 순서 적용' })); await screen.findByText(/새 항목 1개/)
    expect(within(screen.getByRole('list', { name: '석사과정 · 현재 구성원 순서' })).getAllByRole('listitem').map(item => /회원\d+/.exec(item.textContent!)![0])).toEqual(['회원5', '회원4', '회원1', '회원10'])
  })
})
