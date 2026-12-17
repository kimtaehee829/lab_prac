// @vitest-environment jsdom
import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { button, closeApp, field, gate, news, openApp, page, problem, richText, settle, site, type Call, type Reply } from '../../test/app'
afterEach(closeApp)
const BODY = /^본문 \(/
const is = (call: Call, method: string, path: string) => call.method === method && call.path === path
const png = (name = 'a.png') => new File(['x'], name, { type: 'image/png' })
const media = (id: string) => ({ id, url: `/media/${id}.png`, altText: '', width: 10, height: 10, version: 0, inUse: false })
const member = (id: string, change = {}) => ({ id, nameKo: '회원' + id, nameEn: 'Member ' + id, role: 'MS', membershipStatus: 'CURRENT', bio: '', researchKeywords: [], photoId: null, showEmail: false, sortOrder: Number(id), isVisible: true, version: 1, ...change })
/** Serves one news item that stores what it is sent, the way the server does. */
function newsServer(change: Parameters<typeof news>[1], more?: (call: Call) => Reply | undefined) {
  let stored = news('12', change)
  return (call: Call) => more?.(call) ?? (is(call, 'PUT', '/admin/news/12') ? { body: stored = { ...stored, ...call.body, version: stored.version + 1 } } : call.path === '/admin/news/12' ? { body: stored } : undefined)
}

describe('uploading inside editors', () => {
  it('selects the uploaded profile photo, keeps typed input and asks for no description', async () => {
    const slow = gate()
    const { user, sent } = openApp('/admin/members/4', call => is(call, 'POST', '/admin/media') ? { status: 201, body: media('50'), wait: slow.wait } : is(call, 'PUT', '/admin/members/4') ? { body: member('4', { ...call.body, version: 2 }) } : call.path === '/admin/members/4' ? { body: member('4') } : undefined)
    await user.type(await field('한글 이름'), '!')
    expect(screen.getByAltText('기본 이미지 미리보기').getAttribute('src')).toBe('/images/member-placeholder.svg')
    expect(document.body.textContent).not.toMatch(/고정|대체 텍스트|출처|표시 순서|새 탭/)
    await user.upload(await field('프로필 사진 올리기'), png())
    expect(await screen.findByRole('progressbar')).toBeTruthy(); expect(button('이미지 올리는 중…').disabled).toBe(true)
    await act(async () => { slow.open(); await settle() })
    expect(screen.getByAltText('선택한 이미지 미리보기').getAttribute('src')).toBe('/media/50.png')
    expect((await field('한글 이름')).value).toBe('회원4!')
    const form = sent('POST')[0].form!; expect([...form.keys()]).toEqual(['file'])
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ photoId: '50', nameKo: '회원4!' }))
    expect(sent('PUT')[0].body).not.toHaveProperty('sortOrder')
  })

  it('keeps a failed file for retry without losing the form', async () => {
    let fail = true
    const { user, sent } = openApp('/admin/news/12', newsServer({}, call => is(call, 'POST', '/admin/media') ? fail ? problem(503, 'IMAGE_PROCESSING_BUSY') : { status: 201, body: media('8') } : undefined))
    await user.type(await field(/^제목/), '!'); await user.upload(await field('본문 이미지 올리기'), png('lab.png'))
    expect((await screen.findByRole('alert')).textContent).toContain('다른 이미지를 처리'); expect(button('저장').disabled).toBe(false)
    fail = false; await user.click(button('lab.png 다시 시도'))
    expect(await screen.findByAltText('1번째 본문 이미지')).toBeTruthy(); expect((await field(/^제목/)).value).toBe('News 12!'); expect(sent('POST')).toHaveLength(2)
  })

  it('uploads several body images in order, stops at 20 and shows the automatic cover until one is chosen', async () => {
    const ids = Array.from({ length: 18 }, (_, index) => String(index + 1)); let next = 100
    const { user, sent } = openApp('/admin/news/12', newsServer({ bodyImageIds: ids }, call => is(call, 'POST', '/admin/media') ? { status: 201, body: media(String(next++)) } : call.path.startsWith('/admin/media') ? { body: page(ids.map(media)) } : undefined))
    await waitFor(() => expect(screen.getByAltText('자동 대표 이미지 미리보기').getAttribute('src')).toBe('/media/1.png'))
    await user.upload(await field('본문 이미지 올리기'), [png('a.png'), png('b.png'), png('c.png')])
    expect(await screen.findByAltText('20번째 본문 이미지')).toBeTruthy(); expect(sent('POST')).toHaveLength(2)
    expect(screen.getByRole('alert').textContent).toContain('개수를 넘어'); expect((await field('본문 이미지 올리기')).disabled).toBe(true)
    await user.click(button('2번째 본문 이미지 앞으로')); expect(screen.getByAltText('자동 대표 이미지 미리보기').getAttribute('src')).toBe('/media/2.png')
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')).toHaveLength(1))
    expect(sent('PUT')[0].body).toMatchObject({ coverImageId: null, bodyImageIds: ['2', '1', ...ids.slice(2), '100', '101'] })
    await act(settle); await user.upload(await field('대표 이미지 올리기'), png())
    expect((await screen.findByAltText('선택한 이미지 미리보기')).getAttribute('src')).toBe('/media/102.png')
  })

  it('drops the old hero description only when the picture changes', async () => {
    const { user, sent } = openApp('/admin/site', call => is(call, 'POST', '/admin/media') ? { status: 201, body: media('9') } : call.method === 'PUT' ? { body: { ...site, ...call.body, version: 2 } } : call.path === '/admin/site-settings' ? { body: { ...site, heroImageId: '3', heroImageAlt: 'Old photo' } } : undefined)
    await user.type(await field('연구실명'), '!'); await user.click(button('저장하고 반영'))
    await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ heroImageAlt: 'Old photo' })); await act(settle)
    await user.upload(await field('대표 이미지 올리기'), png()); await screen.findByAltText('선택한 이미지 미리보기'); await user.click(button('저장하고 반영'))
    await waitFor(() => expect(sent('PUT')[1]?.body).toMatchObject({ heroImageId: '9', heroImageAlt: '' }))
  })

  it('manages images without any description form', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    const { user, sent } = openApp('/admin/media', call => call.method === 'DELETE' ? { status: 204 } : call.path.startsWith('/admin/media') ? { body: page([media('1'), { ...media('2'), inUse: true }]) } : undefined)
    await user.click(await screen.findByRole('button', { name: /#1 .*삭제/ })); await waitFor(() => expect(sent('DELETE')[0]?.path).toBe('/admin/media/1?version=0'))
    expect(button(/#2 .*삭제/).disabled).toBe(true); expect(screen.queryByRole('textbox')).toBeNull(); expect(document.body.textContent).not.toContain('설명 없는')
  })
})

describe('rich text', () => {
  it('formats the selection from the toolbar and saves HTML with the older Markdown kept', async () => {
    const { user, sent } = openApp('/admin/news/12', newsServer({ bodyMarkdown: '**Old** text' }))
    await field(/^제목/); const editor = richText(BODY); expect(editor.getHTML()).toBe('<p><strong>Old</strong> text</p>'); expect(document.body.textContent).not.toContain('Markdown')
    act(() => { editor.commands.setTextSelection({ from: 5, to: 9 }) })
    await user.click(button('밑줄')); await user.click(button('가운데 정렬'))
    expect(button('밑줄').getAttribute('aria-pressed')).toBe('true'); expect(button('가운데 정렬').getAttribute('aria-pressed')).toBe('true'); expect(button('왼쪽 정렬').getAttribute('aria-pressed')).toBe('false')
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')).toHaveLength(1))
    expect(sent('PUT')[0].body).toMatchObject({ bodyHtml: '<p style="text-align: center;"><strong>Old</strong> <u>text</u></p>', bodyMarkdown: '**Old** text' })
  })

  it('leaves unedited older content alone and treats undo as no change', async () => {
    const { user, sent } = openApp('/admin/news/12', newsServer({ bodyMarkdown: '# Big\n\n`code`' }))
    await user.type(await field(/^제목/), '!'); expect(screen.getByText(/이전 방식으로 작성한 글/)).toBeTruthy()
    act(() => { richText(BODY).commands.insertContent('x') }); await user.click(button('실행 취소'))
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ bodyHtml: null, bodyMarkdown: '# Big\n\n`code`' }))
  })

  it('does not bring old Markdown back after the text is cleared', async () => {
    const { user, sent } = openApp('/admin/news/12', newsServer({ bodyMarkdown: 'Old', status: 'DRAFT' }))
    await field(/^제목/); act(() => { richText(BODY).commands.clearContent(true) })
    await user.click(button('저장하고 공개')); expect(await screen.findByText(/본문을 입력해 주세요/)).toBeTruthy(); expect(sent('PUT')).toHaveLength(0)
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ bodyHtml: null, bodyMarkdown: '' }))
  })

  it('makes a paragraph with Enter and a line break with Shift+Enter', async () => {
    openApp('/admin/news/12', newsServer({ bodyMarkdown: 'One' })); await field(/^제목/); const editor = richText(BODY)
    act(() => { editor.commands.setTextSelection(4); fireEvent.keyDown(editor.view.dom, { key: 'Enter', keyCode: 13 }); editor.commands.insertContent('Two'); fireEvent.keyDown(editor.view.dom, { key: 'Enter', keyCode: 13, shiftKey: true }); editor.commands.insertContent('Three') })
    expect(editor.getHTML()).toBe('<p>One</p><p>Two<br>Three</p>'); expect(location.pathname).toBe('/admin/news/12')
  })

  it('adds only safe links and keeps the selection while the address is typed', async () => {
    const { user } = openApp('/admin/news/12', newsServer({ bodyMarkdown: 'Our lab' })); await field(/^제목/); const editor = richText(BODY)
    act(() => { editor.commands.setTextSelection({ from: 5, to: 8 }) }); await user.click(button('링크'))
    const address = await field('링크 주소'); await user.type(address, 'javascript:alert(1){Enter}'); expect((await screen.findByRole('alert')).textContent).toContain('https://'); expect(editor.getHTML()).not.toContain('<a')
    await user.clear(address); await user.type(address, 'example.com{Enter}')
    expect(editor.getHTML()).toBe('<p>Our <a href="https://example.com">lab</a></p>'); expect(screen.queryByLabelText('링크 주소')).toBeNull()
  })

  it('moves through the toolbar with arrow keys and stops editing while saving', async () => {
    const slow = gate(); const { user } = openApp('/admin/news/12', newsServer({}, call => call.method === 'PUT' ? { body: news('12', { version: 2 }), wait: slow.wait } : undefined))
    await field(/^제목/); act(() => button('실행 취소').focus()); await user.keyboard('{ArrowRight}'); expect(document.activeElement).toBe(button('다시 실행')); await user.keyboard('{End}'); expect(document.activeElement).toBe(button('링크'))
    await user.type(await field(/^제목/), '!'); await user.click(button('저장')); expect(richText(BODY).isEditable).toBe(false)
    await act(async () => { slow.open(); await settle() }); expect(richText(BODY).isEditable).toBe(true)
  })

  it('keeps the typed text on conflict and shows the newer text as formatted content', async () => {
    let latest = news('12', { bodyMarkdown: 'Start' })
    const { user } = openApp('/admin/news/12', call => call.method === 'PUT' ? problem(409, 'VERSION_CONFLICT') : call.path === '/admin/news/12' ? { body: latest } : undefined)
    await field(/^제목/); act(() => { richText(BODY).commands.setContent('<p>Mine</p>', { emitUpdate: true }) }); latest = news('12', { bodyHtml: '<p><strong>Theirs</strong><script>x</script></p>', version: 5 })
    await user.click(button('저장')); await user.click(await screen.findByRole('button', { name: '최신 내용 조회' }))
    expect((await screen.findByText('Theirs')).tagName).toBe('STRONG'); expect(richText(BODY).getText()).toBe('Mine')
    await user.click(button(/최신 내용으로 교체/)); expect(richText(BODY).getText()).toBe('Theirs')
  })
})

describe('ordering', () => {
  const order = () => within(screen.getByRole('list', { name: /순서$/ })).getAllByRole('listitem').map(item => /회원\d+/.exec(item.textContent!)![0])
  it('loads every member, keeps the list page and saves only after the server confirms', async () => {
    const everyone = Array.from({ length: 51 }, (_, index) => member(String(index + 1), index === 1 ? { isVisible: false } : index === 2 ? { membershipStatus: 'ALUMNI' } : {})); const slow = gate()
    const { user, sent } = openApp('/admin/members?page=1', call => {
      const url = new URL(call.path, 'http://x'); const number = Number(url.searchParams.get('page'))
      if (call.method === 'PUT') return { body: { items: (call.body!.items as { id: string }[]).map((item, index) => ({ id: item.id, version: 2, sortOrder: index })) }, wait: slow.wait }
      if (url.pathname === '/admin/members') return { body: url.searchParams.get('size') === '50' ? page(everyone.slice(number * 50, number * 50 + 50), 2) : page(everyone.slice(12, 24), 5) }
    })
    await user.click(await screen.findByRole('link', { name: '순서 변경' })); await screen.findByRole('list', { name: /순서$/ })
    expect(order()).toHaveLength(51); expect(screen.getByText('졸업생')).toBeTruthy(); expect(screen.getByText('숨김')).toBeTruthy(); expect(button('순서 저장').disabled).toBe(true)
    await user.click(button('회원51 위로 이동')); await user.click(button('회원1 아래로 이동')); expect(document.activeElement).toBe(button('회원1 아래로 이동'))
    await user.click(button('순서 저장')); expect(screen.queryByText(/순서를 저장했습니다/)).toBeNull()
    await act(async () => { slow.open(); await settle() }); expect(screen.getByText(/순서를 저장했습니다/)).toBeTruthy()
    const items = sent('PUT')[0].body!.items as { id: string; version: number }[]
    expect(sent('PUT')[0].path).toBe('/admin/members/order'); expect(items).toHaveLength(51); expect(items.slice(0, 2)).toEqual([{ id: '2', version: 1 }, { id: '1', version: 1 }]); expect(items[49].id).toBe('51')
    expect(screen.getByRole('link', { name: /연구원 목록/ }).getAttribute('href')).toBe('/admin/members?page=1')
  })

  it('keeps the order after a failure and lets it be cancelled', async () => {
    const { user } = openApp('/admin/members/order', call => call.method === 'PUT' ? { status: 500 } : call.path.startsWith('/admin/members') ? { body: page([member('1'), member('2')]) } : undefined)
    await user.click(await screen.findByRole('button', { name: '회원2 위로 이동' })); await user.click(button('순서 저장'))
    expect((await screen.findByRole('alert')).textContent).toContain('화면의 순서는 그대로'); expect(order()).toEqual(['회원2', '회원1']); expect(screen.queryByText(/순서를 저장했습니다/)).toBeNull()
    await user.click(button('변경 취소')); expect(order()).toEqual(['회원1', '회원2']); expect(button('순서 저장').disabled).toBe(true)
  })

  it('does not report success when the server stored another order', async () => {
    const { user } = openApp('/admin/members/order', call => call.method === 'PUT' ? { body: { items: [{ id: '1', version: 2, sortOrder: 0 }, { id: '2', version: 2, sortOrder: 1 }] } } : call.path.startsWith('/admin/members') ? { body: page([member('1'), member('2')]) } : undefined)
    await user.click(await screen.findByRole('button', { name: '회원2 위로 이동' })); await user.click(button('순서 저장'))
    expect(await screen.findByRole('alert')).toBeTruthy(); expect(screen.queryByText(/순서를 저장했습니다/)).toBeNull(); expect(order()).toEqual(['회원2', '회원1'])
  })

  it('applies the chosen order to the latest list after a conflict', async () => {
    let latest = [member('1'), member('2'), member('3')]
    const { user, sent } = openApp('/admin/members/order', call => call.method === 'PUT' ? problem(409, 'VERSION_CONFLICT') : call.path.startsWith('/admin/members') ? { body: page(latest) } : undefined)
    await user.click(await screen.findByRole('button', { name: '회원3 위로 이동' })); latest = [member('1', { version: 9 }), member('3'), member('4')]
    await user.click(button('순서 저장')); await user.click(await screen.findByRole('button', { name: '최신 목록에 내 순서 적용' }))
    await waitFor(() => expect(order()).toEqual(['회원1', '회원3', '회원4'])); expect(screen.getByText(/새 항목 1개.*삭제된 항목 1개/)).toBeTruthy()
    await user.click(button('회원4 위로 이동')); await user.click(button('순서 저장'))
    await waitFor(() => expect(sent('PUT').at(-1)?.body).toEqual({ items: [{ id: '1', version: 9 }, { id: '4', version: 1 }, { id: '3', version: 1 }] }))
  })
})

describe('public pages', () => {
  it('prefers rich text, keeps line breaks and describes images from their context', async () => {
    openApp('/news/1', () => ({ body: news('1', { bodyMarkdown: 'Stale', bodyHtml: '<p>One</p><p></p><p>Two<br>Three</p><img src=x onerror=alert(1)>', coverImage: media('5'), bodyImages: [media('5'), media('6')] } as never) }))
    expect(await screen.findByText('One')).toBeTruthy(); expect(screen.queryByText('Stale')).toBeNull()
    expect(document.querySelectorAll('.rich-content p')).toHaveLength(3); expect(document.querySelectorAll('.rich-content br')).toHaveLength(1); expect(document.querySelector('.rich-content img')).toBeNull()
    expect([...document.querySelectorAll('.article img')].map(image => image.getAttribute('alt'))).toEqual(['News 1, image 1', 'News 1, image 2'])
  })
  it('falls back to older Markdown when the rich text is blank', async () => {
    openApp('/news/1', () => ({ body: news('1', { bodyMarkdown: '**Older**', bodyHtml: '<p></p>' }) })); expect((await screen.findByText('Older')).tagName).toBe('STRONG')
  })
})
