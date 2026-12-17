import { useCallback, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { LoadState, Pagination } from '../../components/ui'
import { api, ApiError, json } from '../../lib/api'
import { errorText } from '../../lib/messages'
import { pageNumber, usePageInRange, useResource } from '../../lib/useResource'
import type { Media, Page } from '../../lib/types'
import { useUnsaved } from '../../lib/unsaved'

const TYPES = ['image/jpeg', 'image/png', 'image/webp']
type Report = (message: string, error?: string) => void
export function MediaManager() {
  const [params, setParams] = useSearchParams(); const page = pageNumber(params.get('page'))
  const resource = useResource<Page<Media>>('/admin/media?size=12&page=' + page)
  const [error, setError] = useState(''); const [message, setMessage] = useState('')
  const changePage = useCallback((next: number) => setParams(next ? { page: String(next) } : {}), [setParams])
  usePageInRange(page, resource.data?.totalPages, changePage)
  const report: Report = (text, problem = '') => { setMessage(text); setError(problem) }
  return <section className="admin-section">
    <div className="section-heading"><h1>이미지 관리</h1><button type="button" className="button secondary" disabled={resource.loading} onClick={resource.reload}>{resource.loading ? '불러오는 중…' : '목록 새로고침'}</button></div>
    <p className="muted">JPEG·PNG·WebP, 파일당 5 MiB 이하, 가로·세로 각 8,000px 이하, 전체 2,500만 화소 이하. 업로드한 이미지는 공개 가능한 자료로 취급됩니다.</p>
    <UploadForm report={report} done={resource.reload} />
    {error && <p className="error" role="alert">{error}</p>}{message && <p className="success" role="status">{message}</p>}
    <LoadState {...resource} retry={resource.reload} korean />
    {resource.data && <><div className="media-grid">{resource.data.items.map(item => <MediaCard key={item.id} item={item} report={report} reload={resource.reload} />)}</div>
      {!resource.data.totalElements && <p className="empty">등록된 이미지가 없습니다.</p>}<Pagination page={page} total={resource.data.totalPages} change={changePage} korean /></>}
  </section>
}

function UploadForm({ report, done }: { report: Report; done: () => void }) {
  const [busy, setBusy] = useState(false); const [dirty, setDirty] = useState(false); useUnsaved(dirty)
  async function upload(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const form = event.currentTarget; const body = new FormData(form); const file = body.get('file')
    if (!(file instanceof File) || !TYPES.includes(file.type) || file.size > 5 * 1024 * 1024) { report('', 'JPEG·PNG·WebP 파일을 5 MiB 이하로 선택해 주세요.'); return }
    setBusy(true); report('')
    try { await api('/admin/media', { method: 'POST', body }); form.reset(); setDirty(false); report('이미지를 업로드했습니다.'); done() }
    catch (e) { report('', errorText(e)) } finally { setBusy(false) }
  }
  return <form className="upload-form" onSubmit={event => void upload(event)} onChange={() => setDirty(true)}>
    <label>이미지 파일<input name="file" type="file" accept={TYPES.join(',')} required disabled={busy} /></label>
    <label>대체 텍스트 (영어)<input name="altText" maxLength={300} disabled={busy} /></label><label>출처<input name="sourceCredit" maxLength={500} disabled={busy} /></label>
    <button className="button" disabled={busy}>{busy ? '처리 중…' : '업로드'}</button></form>
}

const textOf = (item: Media) => ({ altText: item.altText || '', sourceCredit: item.sourceCredit || '' })
function MediaCard({ item, report, reload }: { item: Media; report: Report; reload: () => void }) {
  // The edit starts from one version; a newer one is offered instead of silently replacing the typed text.
  const [base, setBase] = useState(item); const [text, setText] = useState(() => textOf(item)); const [busy, setBusy] = useState(false)
  const stored = textOf(base); const dirty = text.altText !== stored.altText || text.sourceCredit !== stored.sourceCredit; useUnsaved(dirty)
  const newer = item.version > base.version ? item : undefined
  const adopt = (next: Media) => { setBase(next); setText(textOf(next)) }
  if (newer && !dirty && !busy) adopt(newer)
  async function run(work: () => Promise<void>) {
    setBusy(true); report('')
    try { await work() } catch (e) { report('', errorText(e)); if (e instanceof ApiError && e.status === 409) reload() } finally { setBusy(false) }
  }
  const save = () => run(async () => { adopt({ ...base, ...await api<Media>('/admin/media/' + item.id, json('PUT', { ...text, version: base.version })) }); report('이미지 설명을 저장했습니다.') })
  const remove = () => {
    if (!window.confirm(`‘${stored.altText || '설명 없는 이미지'}’ (#${item.id})을 삭제하시겠습니까? 사용 중인 이미지는 삭제할 수 없습니다.`)) return
    void run(async () => { await api(`/admin/media/${item.id}?version=${base.version}`, json('DELETE')); report('이미지를 삭제했습니다.'); reload() })
  }
  return <article><img src={item.url} alt={stored.altText} loading="lazy" /><form onSubmit={event => { event.preventDefault(); void save() }}>
    <label>대체 텍스트 (영어)<input value={text.altText} maxLength={300} disabled={busy} onChange={event => setText({ ...text, altText: event.target.value })} /></label>
    <label>출처<input value={text.sourceCredit} maxLength={500} disabled={busy} onChange={event => setText({ ...text, sourceCredit: event.target.value })} /></label>
    {newer && dirty && <div className="conflict"><p>다른 곳에서 변경된 최신 내용: {newer.altText || '(비어 있음)'} / {newer.sourceCredit || '(비어 있음)'}</p><div className="row-actions"><button type="button" className="button secondary" onClick={() => adopt(newer)}>최신 내용으로 교체</button><button type="button" className="button secondary" onClick={() => setBase(newer)}>내 입력 유지</button></div></div>}
    <small>{item.width} × {item.height} · {item.inUse ? '사용 중' : '미사용'}</small>
    <div className="row-actions"><button className="button secondary" disabled={busy}>설명 저장</button><button type="button" disabled={busy || item.inUse} className="button danger" onClick={remove}>삭제</button></div></form></article>
}
