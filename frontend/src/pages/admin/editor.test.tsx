// @vitest-environment jsdom
import { act, screen, waitFor, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { button, closeApp, field, gate, news, openApp, page, problem, settle, site, type Call } from '../../test/app'
afterEach(closeApp)
const TITLE = /^제목/
const is = (call: Call, method: string, path: string) => call.method === method && call.path === path

describe('creating content', () => {
  it('FR-01 never loads a content list into a new form or resets typed input', async () => {
    const slow = gate()
    const { calls, user } = openApp('/admin/news/new', call => call.path.startsWith('/admin/') ? { body: page([news('3')]), wait: slow.wait } : undefined)
    await user.type(await field(TITLE), 'Typed early')
    await act(async () => { slow.open(); await settle() })
    expect((await field(TITLE)).value).toBe('Typed early')
    expect(calls.some(call => call.path.startsWith('/admin/news'))).toBe(false)
  })

  it('FR-02 keeps the saved values and version after creation without another read', async () => {
    const { user, calls, sent } = openApp('/admin/news/new', call => {
      if (is(call, 'POST', '/admin/news')) return { status: 201, body: news('12', { ...call.body, status: 'DRAFT', version: 4 }) }
      if (is(call, 'PUT', '/admin/news/12')) return { body: news('12', { ...call.body, status: 'DRAFT', version: 5 }) }
      if (call.path === '/admin/news/12') return { status: 503 }
    })
    await user.type(await field(TITLE), 'Brand new'); await user.click(button('저장'))
    await waitFor(() => expect(location.pathname).toBe('/admin/news/12'))
    expect(await screen.findByText(/저장했습니다/)).toBeTruthy()
    expect((await field(TITLE)).value).toBe('Brand new')
    expect(calls.some(call => is(call, 'GET', '/admin/news/12'))).toBe(false)
    await user.type(await field(TITLE), ' 2'); await user.click(button('저장'))
    await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ title: 'Brand new 2', version: 4 }))
  })

  it('FR-02 reports a saved draft when only publishing fails', async () => {
    const { user } = openApp('/admin/news/new', call => call.method === 'POST' ? { status: 201, body: news('12', { ...call.body, status: 'DRAFT' }) } : call.method === 'PATCH' ? { status: 500 } : undefined)
    await user.type(await field(TITLE), 'Draft'); await user.type(await field(/^요약/), 'S')
    await user.type(screen.getByRole('textbox', { name: /^본문 · Markdown/ }), 'B')
    await user.click(button('저장하고 공개'))
    expect((await screen.findByText(/저장됐지만 공개하지 못했습니다/)).textContent).toContain('임시 저장')
    expect((await field(TITLE)).value).toBe('Draft'); expect(location.pathname).toBe('/admin/news/12')
  })
})

describe('updating content', () => {
  it('FR-06 locks fields while saving and continues from the returned version', async () => {
    const slow = gate(); let version = 1
    const { user, calls, sent } = openApp('/admin/news/12', call => {
      if (is(call, 'PUT', '/admin/news/12')) return { body: news('12', { ...call.body, version: ++version }), wait: version === 2 ? slow.wait : undefined }
      if (call.path === '/admin/news/12') return { body: news('12') }
    })
    const title = await field(TITLE); await user.clear(title); await user.type(title, 'First'); await user.click(button('저장'))
    expect((await field(TITLE)).matches(':disabled')).toBe(true)
    await user.type(await field(TITLE), 'ignored')
    await act(async () => { slow.open(); await settle() })
    await user.type(await field(TITLE), ' then more'); await act(settle)
    expect((await field(TITLE)).value).toBe('First then more')
    const reads = calls.filter(call => is(call, 'GET', '/admin/news/12')).length
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')).toHaveLength(2))
    expect(sent('PUT')[1].body).toMatchObject({ title: 'First then more', version: 2 })
    expect(calls.filter(call => is(call, 'GET', '/admin/news/12'))).toHaveLength(reads)
  })

  it('FR-15 hides before storing new text and states what was saved when the second step fails', async () => {
    const { user, calls } = openApp('/admin/news/12', call => call.method === 'PATCH' ? { body: news('12', { status: 'HIDDEN', version: 2 }) } : call.method === 'PUT' ? { status: 500 } : call.path === '/admin/news/12' ? { body: news('12') } : undefined)
    await user.type(await field(TITLE), ' private'); await user.click(button('숨기고 저장'))
    expect(await screen.findByText(/글은 숨겼지만 입력한 내용은 저장하지 못했습니다/)).toBeTruthy()
    expect(calls.filter(call => call.method !== 'GET').map(call => [call.method, call.body?.version])).toEqual([['PATCH', 1], ['PUT', 2]])
    expect((await field(TITLE)).value).toBe('News 12 private'); expect(button('저장하고 공개')).toBeTruthy()
  })

  it('FR-16 keeps input on conflict and saves over the newer version only after a choice', async () => {
    let latest = news('12')
    const { user, sent } = openApp('/admin/news/12', call => {
      if (call.method === 'PUT') return call.body?.version === latest.version ? { body: { ...latest, ...call.body, version: 8 } } : problem(409, 'VERSION_CONFLICT')
      if (call.path === '/admin/news/12') return { body: latest }
    })
    const title = await field(TITLE); await user.clear(title); await user.type(title, 'Mine')
    latest = news('12', { title: 'Theirs', version: 7 })
    await user.click(button('저장')); await user.click(await screen.findByRole('button', { name: '최신 내용 조회' }))
    expect(await screen.findByText('Theirs')).toBeTruthy(); expect((await field(TITLE)).value).toBe('Mine')
    await user.click(button('내 입력 유지하고 이어서 편집')); await user.click(button('저장'))
    await waitFor(() => expect(sent('PUT').at(-1)?.body).toMatchObject({ title: 'Mine', version: 7 }))
  })

  it('FR-16 can replace the input with the latest content', async () => {
    let latest = news('12')
    const { user } = openApp('/admin/news/12', call => call.method === 'PUT' ? problem(409, 'VERSION_CONFLICT') : call.path === '/admin/news/12' ? { body: latest } : undefined)
    await user.type(await field(TITLE), '!'); latest = news('12', { title: 'Theirs', version: 7 }); await user.click(button('저장'))
    await user.click(await screen.findByRole('button', { name: '최신 내용 조회' })); await user.click(await screen.findByRole('button', { name: /최신 내용으로 교체/ }))
    expect((await field(TITLE)).value).toBe('Theirs')
  })

  it('FR-10 reaches items after the first 50 and shows a selected item missing from the list', async () => {
    const media = Array.from({ length: 51 }, (_, index) => ({ id: String(index + 1), altText: 'Image ' + (index + 1), url: '/i.png', version: 1 }))
    const { user, sent } = openApp('/admin/news/12', call => {
      const url = new URL(call.path, 'http://x'); const number = Number(url.searchParams.get('page'))
      if (url.pathname === '/admin/media') return { body: page(media.slice(number * 50, number * 50 + 50), 2) }
      if (call.method === 'PUT') return { body: news('12', { ...call.body, version: 2 }) }
      if (call.path === '/admin/news/12') return { body: news('12', { coverImageId: '99', memberIds: ['77'] }) }
    })
    const cover = await screen.findByLabelText<HTMLSelectElement>('대표 이미지')
    await waitFor(() => expect(within(cover).getByText(/Image 51/)).toBeTruthy())
    expect(cover.selectedOptions[0].textContent).toContain('현재 선택 #99')
    await user.selectOptions(cover, '51'); await user.click(button(/현재 선택 #77.*제거/)); await user.click(button('저장'))
    await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ coverImageId: '51', memberIds: [] }))
  })

  it('FR-13 validates before saving and attaches server field errors to their inputs', async () => {
    const member = { id: '4', nameKo: '홍길동', nameEn: '', role: 'MS', membershipStatus: 'CURRENT', bio: '', researchKeywords: [], photoId: null, showEmail: false, sortOrder: 0, isVisible: true, version: 1 }
    const { user, sent } = openApp('/admin/members/4', call => call.method === 'PUT' ? problem(400, 'VALIDATION_FAILED', { fieldErrors: [{ field: 'email', message: 'rejected' }] }) : call.path === '/admin/members/4' ? { body: member } : undefined)
    const others = [/^연구 키워드/, /^개인 홈페이지/, /^Google Scholar/]
    await user.type(await field(others[0]), Array.from({ length: 11 }, (_, index) => 'k' + index).join(', '))
    await user.type(await field(others[1]), 'http://example.com'); await user.type(await field(others[2]), 'https://scholar.google.com/')
    await user.click(button('저장'))
    const name = await field(/^영문 이름/)
    expect(sent('PUT')).toHaveLength(0); expect(document.activeElement).toBe(name); expect(name.getAttribute('aria-invalid')).toBe('true')
    expect(document.getElementById(name.getAttribute('aria-describedby')!)?.textContent).toContain('영문 이름')
    for (const label of others) expect((await field(label)).getAttribute('aria-invalid')).toBe('true')
    await user.type(name, 'Hong'); for (const label of others) await user.clear(await field(label))
    await user.click(button('저장')); await waitFor(async () => expect((await field('이메일')).getAttribute('aria-invalid')).toBe('true'))
    expect(screen.getByText(/rejected/)).toBeTruthy()
  })
})

describe('unsaved input', () => {
  it('FR-12 asks before in-app navigation and before unloading the page', async () => {
    const { user } = openApp('/admin/news/12', call => call.path === '/admin/news/12' ? { body: news('12') } : undefined)
    const unload = () => { const event = new Event('beforeunload', { cancelable: true }); window.dispatchEvent(event); return event.defaultPrevented }
    const title = await field(TITLE); expect(unload()).toBe(false)
    await user.type(title, '!'); expect(unload()).toBe(true)
    await user.click(screen.getByText('연구원 관리')); await user.click(await screen.findByText('계속 편집'))
    expect(location.pathname).toBe('/admin/news/12'); expect((await field(TITLE)).value).toBe('News 12!')
    await user.click(screen.getByText('연구원 관리')); await user.click(await screen.findByText('저장하지 않고 이동'))
    expect(await screen.findByRole('heading', { name: '연구원 관리' })).toBeTruthy(); expect(unload()).toBe(false)
  })
})

describe('main page settings', () => {
  it('FR-05 shows a hidden featured item, refuses to save it and lets it be removed', async () => {
    const { user, sent } = openApp('/admin/site', call => {
      if (call.method === 'PUT') return { body: { ...site, ...call.body, version: 2 } }
      if (call.path === '/admin/site-settings') return { body: { ...site, featuredNewsIds: ['9', '404'] } }
      if (call.path.startsWith('/admin/news')) return { body: page([news('1'), news('9', { status: 'HIDDEN' })]) }
    })
    const hidden = await screen.findByRole('button', { name: 'News 9 · 숨김 제거' })
    await user.click(button('저장하고 반영')); expect(await screen.findByText(/공개 상태가 아닌 항목/)).toBeTruthy(); expect(sent('PUT')).toHaveLength(0)
    await user.click(hidden); await user.click(button(/현재 선택 #404.*제거/)); await user.click(button('저장하고 반영'))
    await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ featuredNewsIds: [] }))
  })

  it('FR-13 limits featured items to three', async () => {
    const { user } = openApp('/admin/site', call => call.path === '/admin/site-settings' ? { body: site } : call.path.startsWith('/admin/news') ? { body: page(['1', '2', '3', '4'].map(id => news(id))) } : undefined)
    for (const id of ['1', '2', '3']) await user.click(await screen.findByRole('checkbox', { name: 'News ' + id }))
    expect(screen.getByRole<HTMLInputElement>('checkbox', { name: 'News 4' }).disabled).toBe(true)
  })

  it('FR-07 uses the returned version for the next save, and FR-12 keeps the preview inert', async () => {
    let version = 1
    const { user, sent } = openApp('/admin/site', call => {
      if (call.method === 'PUT') return { body: { ...site, ...call.body, version: ++version } }
      if (call.path === '/admin/site-settings') return version === 1 ? { body: site } : { status: 503 }
    })
    await user.type(await field('연구실명'), ' 2'); await user.click(button('저장하고 반영')); await screen.findByText('메인 내용을 저장했습니다.')
    await user.type(await field('연구실명'), '3'); await user.click(button('저장하고 반영')); await waitFor(() => expect(sent('PUT')).toHaveLength(2))
    expect(sent('PUT').map(call => [call.body?.labName, call.body?.version])).toEqual([['HnV Lab 2', 1], ['HnV Lab 23', 2]])
    await user.click(button('입력 내용 미리보기'))
    expect(screen.getByText(/HnV Lab 23 · Sahmyook University/).closest('[inert]')).toBeTruthy()
  })
})

describe('image descriptions', () => {
  it('FR-16 keeps typed text when a newer version appears and offers both choices', async () => {
    let item = { id: '1', url: '/i.png', altText: 'Old', sourceCredit: '', width: 1, height: 1, version: 1, inUse: false }
    const { user, sent } = openApp('/admin/media', call => {
      if (call.method === 'PUT') return call.body?.version === item.version ? { body: { ...item, ...call.body, version: 3 } } : problem(409, 'VERSION_CONFLICT')
      if (call.path.startsWith('/admin/media')) return { body: page([item]) }
    })
    const card = within((await screen.findByRole('button', { name: '설명 저장' })).closest('article')!); const alt = card.getByLabelText<HTMLInputElement>(/대체 텍스트/)
    await user.clear(alt); await user.type(alt, 'Mine'); item = { ...item, altText: 'Theirs', version: 2 }
    await user.click(button('설명 저장')); expect(await screen.findByText(/최신 내용: Theirs/)).toBeTruthy(); expect(alt.value).toBe('Mine')
    await user.click(button('내 입력 유지')); await user.click(button('설명 저장'))
    await waitFor(() => expect(sent('PUT').at(-1)?.body).toMatchObject({ altText: 'Mine', version: 2 }))
  })
})
