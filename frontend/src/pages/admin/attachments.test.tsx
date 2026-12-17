// @vitest-environment jsdom
import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { fileDetail, fileLabel, fileProblem, fileUrl, MAX_FILE_SIZE } from '../../lib/attachments'
import type { Attachment } from '../../lib/types'
import { admin, button, closeApp, field, gate, news, openApp, problem, richText, settle, type Call, type Reply } from '../../test/app'
afterEach(closeApp)
const INPUT = '첨부할 문서 파일'
const is = (call: Call, method: string, path: string) => call.method === method && call.path === path
const stored = (id: string, fileName = `file-${id}.pdf`, scope = 'admin'): Attachment => ({ id, fileName, sizeBytes: 2048, contentType: 'application/pdf', downloadUrl: `/api/v1/${scope}/attachments/${id}/download`, version: 0 })
const doc = (name: string, size = 10) => { const file = new File(['x'], name); Object.defineProperty(file, 'size', { value: size }); return file }
const base = { news: news('12', { bodyHtml: '<p>One two</p>' }), themes: { id: '12', title: 'T', summary: 'S', descriptionMarkdown: '', descriptionHtml: '<p>One two</p>', imageId: null, memberIds: [], isVisible: true, version: 1 } }
const label = { news: /^본문 \(/, themes: /^상세 소개/ }
/** Like the server: details list `attachments`, and leaving the IDs out of a PUT keeps them. */
function server(kind: 'news' | 'themes', files: Attachment[], more?: (call: Call) => Reply | undefined) {
  let item: Record<string, unknown> = { ...base[kind], attachments: files }; let next = 50; const known = [...files]
  return (call: Call): Reply | undefined => {
    const reply = more?.(call); if (reply) return reply
    if (is(call, 'POST', '/admin/attachments')) { const file = stored(String(next++), (call.form!.get('file') as File).name); known.push(file); return { status: 201, body: file } }
    if (is(call, 'PUT', `/admin/${kind}/12`)) { const { attachmentIds, ...rest } = call.body!; item = { ...item, ...rest, version: Number(item.version) + 1, ...(attachmentIds ? { attachments: (attachmentIds as string[]).map(id => known.find(file => file.id === id)) } : {}) } }
    if (call.path === `/admin/${kind}/12`) return { body: item }
  }
}
const list = () => screen.getByRole('list', { name: '첨부한 파일' })
const dirty = () => !!screen.queryByText('저장하지 않은 변경이 있습니다.')

describe.each(['news', 'themes'] as const)('attaching documents to %s', kind => {
  it('opens the file picker from the toolbar, leaves the text alone and keeps the files after reopening', async () => {
    const { user, sent } = openApp(`/admin/${kind}/12`, server(kind, [])); await field(/^제목/); const editor = richText(label[kind]); act(() => { editor.commands.setTextSelection({ from: 1, to: 4 }) })
    expect(screen.queryByRole('button', { name: '링크' })).toBeNull(); const picker = screen.getByLabelText<HTMLInputElement>(INPUT); const open = vi.spyOn(picker, 'click').mockImplementation(() => {})
    await user.click(button('파일 첨부')); expect(open).toHaveBeenCalledTimes(1); expect(document.querySelector('.link-panel')).toBeNull(); expect(dirty()).toBe(false); open.mockRestore()
    await user.upload(picker, [doc('보고서.hwp'), doc('data.xlsx')]); await waitFor(() => expect(within(list()).getAllByRole('listitem')).toHaveLength(2))
    expect(sent('POST').map(call => [call.path, (call.form!.get('file') as File).name])).toEqual([['/admin/attachments', '보고서.hwp'], ['/admin/attachments', 'data.xlsx']])
    expect(editor.getHTML()).toBe('<p>One two</p>'); expect([editor.state.selection.from, editor.state.selection.to]).toEqual([1, 4]); expect(sent('PUT')).toHaveLength(0); expect(dirty()).toBe(true)
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body).toMatchObject({ attachmentIds: ['50', '51'], [kind === 'news' ? 'bodyHtml' : 'descriptionHtml']: '<p>One two</p>' })); await screen.findByText(/저장했습니다/); expect(dirty()).toBe(false); closeApp()
    openApp(`/admin/${kind}/12`, server(kind, [stored('50', '보고서.hwp')])); const link = await screen.findByRole('link', { name: '보고서.hwp' }); expect(link.getAttribute('href')).toBe('/api/v1/admin/attachments/50/download'); expect(dirty()).toBe(false)
  })
  it('removes only the link, only on saving, and clears the list explicitly', async () => {
    const { user, sent } = openApp(`/admin/${kind}/12`, server(kind, [stored('7'), stored('8')])); await user.click(await screen.findByRole('button', { name: 'file-7.pdf 첨부 제거' }))
    expect(sent('PUT')).toHaveLength(0); expect(sent('DELETE')).toHaveLength(0); await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[0]?.body?.attachmentIds).toEqual(['8']))
    await waitFor(() => expect(button('file-8.pdf 첨부 제거').closest('fieldset:disabled')).toBeNull()); await user.click(button('file-8.pdf 첨부 제거')); await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[1]?.body?.attachmentIds).toEqual([])); expect(sent('DELETE')).toHaveLength(0)
  })
})

describe('uploading documents', () => {
  it('locks saving while sending, keeps typing, refuses wrong files and retries a failed one', async () => {
    const slow = gate(); let fail = true
    const { user, sent } = openApp('/admin/news/12', server('news', [], call => is(call, 'POST', '/admin/attachments') && fail ? { ...problem(413, 'UPLOAD_TOO_LARGE'), wait: slow.wait } : undefined)); await field(/^제목/)
    fireEvent.change(screen.getByLabelText(INPUT), { target: { files: [doc('a.pdf'), doc('tool.exe'), doc('big.docx', MAX_FILE_SIZE + 1), doc('empty.txt', 0)] } })
    expect(button('파일 올리는 중…').disabled).toBe(true); expect(button('파일 첨부').getAttribute('aria-disabled')).toBe('true'); fireEvent.submit(document.querySelector('form')!); expect(sent('PUT')).toHaveLength(0)
    await user.type(await field(/^제목/), '!'); await act(async () => { slow.open(); await settle() })
    expect(sent('POST')).toHaveLength(1); expect(screen.getAllByRole('alert').map(item => item.textContent)).toEqual(['파일은 20 MiB 이하여야 합니다.', expect.stringContaining('문서만'), '파일은 20 MiB 이하여야 합니다.', '내용이 없는 파일입니다.'])
    expect(screen.getByText(/올리지 못한 첨부 파일 4개/)).toBeTruthy(); expect(screen.queryByRole('button', { name: 'tool.exe 다시 시도' })).toBeNull()
    fail = false; await user.click(button('a.pdf 다시 시도')); await screen.findByRole('link', { name: 'a.pdf' }); expect((await field(/^제목/)).value).toBe('News 12!'); expect(sent('PUT')).toHaveLength(0)
  })
  it('keeps the form and the file when the session ends during an upload', async () => {
    let active = true
    const { user } = openApp('/admin/news/12', server('news', [stored('7')], call => { if (call.path === '/auth/login') { active = true; return { body: admin } } return is(call, 'POST', '/admin/attachments') && !active ? problem(401, 'UNAUTHENTICATED') : undefined }))
    await user.type(await field(/^제목/), '!'); active = false; await user.upload(screen.getByLabelText(INPUT), doc('a.pdf'))
    await user.type(await field('아이디'), 'admin'); await user.type(await field('비밀번호'), 'password{Enter}'); await waitFor(() => expect(screen.queryByLabelText('비밀번호')).toBeNull())
    expect((await field(/^제목/)).value).toBe('News 12!'); expect(list().textContent).toContain('file-7.pdf'); await user.click(button('a.pdf 다시 시도')); await screen.findByRole('link', { name: 'a.pdf' })
  })
  it('sends files with a new article', async () => {
    const { user, sent } = openApp('/admin/news/new', call => is(call, 'POST', '/admin/attachments') ? { status: 201, body: stored('50') } : is(call, 'POST', '/admin/news') ? { status: 201, body: news('13', { ...call.body, attachments: [stored('50')] }) } : undefined)
    await user.type(await field(/^제목/), 'New'); await user.upload(screen.getByLabelText(INPUT), doc('a.pdf')); await screen.findByRole('link', { name: 'file-50.pdf' })
    await user.click(button('저장')); await waitFor(() => { expect(location.pathname).toBe('/admin/news/13'); expect(dirty()).toBe(false) }); expect(sent('POST').at(-1)?.body?.attachmentIds).toEqual(['50']); expect(list().textContent).toContain('file-50.pdf')
  })
})

describe('files the server did not mention', () => {
  it('opens older content unchanged and leaves the stored files out of the request', async () => {
    const { user, sent } = openApp('/admin/news/12', call => call.path === '/admin/news/12' ? { body: news('12', { ...call.body }) } : undefined); await user.type(await field(/^제목/), '!'); expect(screen.queryByRole('list', { name: '첨부한 파일' })).toBeNull()
    await user.click(button('저장')); await waitFor(() => expect(sent('PUT')).toHaveLength(1)); expect(sent('PUT')[0].body).not.toHaveProperty('attachmentIds')
  })
})

describe('a conflict about files', () => {
  it('names the newer files and keeps the chosen ones on request', async () => {
    let refuse = false; const handler = server('news', [stored('7')]); let latest = false
    const { user, sent } = openApp('/admin/news/12', call => { if (call.method === 'PUT' && refuse) { refuse = false; latest = true; return problem(409, 'VERSION_CONFLICT') } return latest && is(call, 'GET', '/admin/news/12') ? { body: { ...base.news, version: 5, attachments: [stored('9', '새 문서.docx')] } } : handler(call) })
    await field(/^제목/); await user.upload(screen.getByLabelText(INPUT), doc('a.pdf')); await screen.findByRole('link', { name: 'a.pdf' }); refuse = true; await user.click(button('저장'))
    const panel = await screen.findByRole('region', { name: '변경 충돌' }); await user.click(within(panel).getAllByRole('button')[0]); await within(panel).findByText('새 문서.docx')
    await user.click(within(panel).getByRole('button', { name: /내 입력 유지/ })); expect(list().textContent).toContain('a.pdf'); await user.click(button('저장')); await waitFor(() => expect(sent('PUT')[1]?.body).toMatchObject({ attachmentIds: ['7', '50'], version: 5 }))
  })
})

describe('public attachments', () => {
  const pages = [['/news/1', news('1', { members: [{ id: '3', nameEn: 'Kim', role: 'MS' }], themes: [{ id: '4', title: 'Theme' }] } as never)], ['/research/1', { id: '1', title: 'Theme', summary: 'S', descriptionMarkdown: 'D', version: 0, members: [{ id: '3', nameEn: 'Kim', role: 'MS' }], news: [news('5')] }]] as const
  it.each(pages)('%s lists downloads after everything else and links only to its own files', async (path, item) => {
    openApp(path, () => ({ body: { ...item, attachments: [stored('7', '연구 보고서.hwp', 'public'), stored('8', 'x.pdf', 'admin'), { ...stored('9'), downloadUrl: 'javascript:alert(1)' }, { ...stored('10'), downloadUrl: 'https://evil.test/api/v1/public/attachments/10/download' }, stored('11', 'photo\u202efdp.exe', 'public')] } }))
    const section = (await screen.findByRole('heading', { name: 'Attachments' })).closest('section')!; expect(section.nextElementSibling).toBeNull(); expect(section.closest('main')).toBeTruthy()
    const links = within(section).getAllByRole('link'); expect(links.map(link => [link.getAttribute('href'), link.textContent])).toEqual([['/api/v1/public/attachments/7/download', '연구 보고서.hwp HWP · 2 KB'], ['/api/v1/public/attachments/11/download', 'photofdp.exe EXE · 2 KB']]); expect(links.every(link => link.hasAttribute('download'))).toBe(true)
  })
  it.each(pages)('%s shows no heading without files', async (path, item) => {
    openApp(path, () => ({ body: { ...item, attachments: path === '/news/1' ? [] : undefined } })); await screen.findByRole('link', { name: 'Kim' }); expect(screen.queryByText('Attachments')).toBeNull()
  })
})

it('checks names, sizes and addresses of files', () => {
  for (const name of ['a.PDF', 'b.hwpx', '가 나.docx', 'a.b.odt']) expect(fileProblem(doc(name))).toBeUndefined()
  for (const name of ['a.html', 'a.pdf.exe', 'pdf', 'a.svg']) expect(fileProblem(doc(name))).toContain('문서만')
  expect(fileProblem(doc('a.pdf', MAX_FILE_SIZE))).toBeUndefined(); expect(fileLabel('\u202e')).toBe('file'); expect(fileDetail({ ...stored('1'), sizeBytes: 1572864 })).toBe('PDF · 1.5 MB')
  expect(fileUrl(stored('1'), 'public')).toBeUndefined(); expect(fileUrl({ ...stored('1'), downloadUrl: '/api/v1/admin/attachments/2/download' }, 'admin')).toBeUndefined(); expect(fileUrl({ ...stored('../1') }, 'admin')).toBeUndefined()
})
