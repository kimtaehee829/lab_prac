import { useCallback, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { LoadState, Pagination } from '../../components/ui'
import { api, ApiError, json } from '../../lib/api'
import { errorText } from '../../lib/messages'
import { pageNumber, usePageInRange, useResource } from '../../lib/useResource'
import type { Media, Page } from '../../lib/types'
import { mediaName } from './MediaFields'
import { Uploader, UPLOAD_RULE } from './Uploader'

/** Reuse and clean-up only: images are normally uploaded inside the editor that uses them. */
export function MediaManager() {
  const [params, setParams] = useSearchParams(); const page = pageNumber(params.get('page'))
  const resource = useResource<Page<Media>>('/admin/media?size=12&page=' + page)
  const [error, setError] = useState(''); const [message, setMessage] = useState(''); const [busy, setBusy] = useState(false)
  const changePage = useCallback((next: number) => setParams(next ? { page: String(next) } : {}), [setParams])
  usePageInRange(page, resource.data?.totalPages, changePage)
  async function remove(item: Media) {
    if (!window.confirm(`이미지 #${item.id}을(를) 삭제하시겠습니까? 사용 중인 이미지는 삭제할 수 없습니다.`)) return
    setBusy(true); setMessage(''); setError('')
    try { await api(`/admin/media/${item.id}?version=${item.version}`, json('DELETE')); setMessage('이미지를 삭제했습니다.'); resource.reload() }
    catch (e) { setError(errorText(e)); if (e instanceof ApiError && (e.status === 409 || e.status === 404)) resource.reload() }
    finally { setBusy(false) }
  }
  return <section className="admin-section">
    <div className="section-heading"><h1>이미지 관리</h1><button type="button" className="button secondary" disabled={resource.loading} onClick={resource.reload}>{resource.loading ? '불러오는 중…' : '목록 새로고침'}</button></div>
    <p className="muted">이미지는 뉴스·연구원·테마·메인 편집 화면에서 바로 올릴 수 있습니다. 여기서는 올려 둔 이미지를 확인하고 쓰지 않는 이미지를 삭제합니다. 업로드한 이미지는 공개 가능한 자료로 취급됩니다.</p>
    <Uploader label="이미지 올리기" multiple onUploaded={() => { setError(''); setMessage('이미지를 업로드했습니다.'); resource.reload() }} /><small>{UPLOAD_RULE}</small>
    {error && <p className="error" role="alert">{error}</p>}{message && <p className="success" role="status">{message}</p>}
    <LoadState {...resource} retry={resource.reload} korean />
    {resource.data && <><div className="media-grid">{resource.data.items.map(item => <article key={item.id}><img src={item.url} alt={mediaName(item)} loading="lazy" />
      <div className="media-info"><small>{item.width} × {item.height} · {item.inUse ? '사용 중' : '미사용'}</small><button type="button" disabled={busy || item.inUse} className="button danger compact" aria-label={`${mediaName(item)} 삭제`} onClick={() => void remove(item)}>삭제</button></div></article>)}</div>
      {!resource.data.totalElements && <p className="empty">등록된 이미지가 없습니다.</p>}<Pagination page={page} total={resource.data.totalPages} change={changePage} korean /></>}
  </section>
}
