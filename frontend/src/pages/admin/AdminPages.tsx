import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { Link, NavLink, Outlet, useBlocker, useLocation, useSearchParams } from 'react-router-dom'
import { Brand, LoadState, Modal, Pagination } from '../../components/ui'
import { useAuth } from '../../features/auth/Auth'
import { api, ApiError, json } from '../../lib/api'
import { errorText } from '../../lib/messages'
import { hasUnsaved } from '../../lib/unsaved'
import { pageNumber, useAll, usePageInRange, useResource } from '../../lib/useResource'
import { statusLabels, type Page } from '../../lib/types'
import { names, type Kind, type Row } from './content'
import { split } from './sections'

/** Guards in-app moves (router blocker) and reload, tab close or external links (beforeunload). */
function LeaveGuard() {
  const blocker = useBlocker(({ currentLocation: from, nextLocation: to }) => hasUnsaved() && from.pathname + from.search !== to.pathname + to.search)
  useEffect(() => {
    const warn = (event: BeforeUnloadEvent) => { if (hasUnsaved()) event.preventDefault() }
    window.addEventListener('beforeunload', warn); return () => window.removeEventListener('beforeunload', warn)
  }, [])
  if (blocker.state !== 'blocked') return null
  return <Modal title="저장하지 않은 변경이 있습니다" onClose={blocker.reset}><p>이동하면 입력한 내용이 사라집니다.</p><div className="form-actions"><button type="button" className="button" onClick={blocker.reset}>계속 편집</button><button type="button" className="button danger" onClick={blocker.proceed}>저장하지 않고 이동</button></div></Modal>
}
export function AdminLayout() {
  const auth = useAuth(); const location = useLocation(); const [error, setError] = useState('')
  useEffect(() => { document.documentElement.lang = 'ko'; document.title = '콘텐츠 관리 · HnV' }, [location.pathname])
  async function logout() {
    if (hasUnsaved() && !window.confirm('저장하지 않은 변경이 사라집니다. 로그아웃하시겠습니까?')) return
    setError('')
    // 401 means the session is already gone, which is the result the user asked for.
    try { await api('/auth/logout', json('POST')) } catch (e) { if (!(e instanceof ApiError && e.status === 401)) { setError(errorText(e)); return } }
    auth.signOut()
  }
  const mustChange = auth.user?.requiresPasswordChange
  return <><a className="skip-link" href="#admin-main">본문 바로가기</a>
    <header className="admin-header"><Brand korean /><span>콘텐츠 관리</span><a href="/" target="_blank" rel="noopener noreferrer">공개 사이트 ↗</a></header>
    <div className="admin-layout"><aside className="admin-sidebar"><nav aria-label="관리 메뉴">{!mustChange && <><NavLink to="/admin" end>관리자 홈</NavLink><NavLink to="/admin/news">뉴스 관리</NavLink><NavLink to="/admin/members">연구원 관리</NavLink><NavLink to="/admin/themes">연구 테마</NavLink><NavLink to="/admin/site">메인 편집</NavLink><NavLink to="/admin/media">이미지 관리</NavLink></>}<NavLink to="/admin/change-password">비밀번호 변경</NavLink><button type="button" className="logout" onClick={() => void logout()}>로그아웃</button></nav></aside>
      <main id="admin-main" className="admin-main">{error && <p className="error" role="alert">{error}</p>}<Outlet /></main></div><LeaveGuard /></>
}
export function AdminNotFound() { return <section className="admin-section"><h1>페이지를 찾을 수 없습니다</h1><p className="muted">주소를 확인하거나 관리 메뉴에서 이동해 주세요.</p><Link className="button" to="/admin">관리자 홈으로</Link></section> }

type DashboardData = { newsCount: number; memberCount: number; themeCount: number; draftNewsCount: number; recentChanges: { id: string; type: string; title: string; updatedAt: string }[] }
export function Dashboard() {
  const resource = useResource<DashboardData>('/admin/dashboard'); const data = resource.data
  const stats = data && [['뉴스', data.newsCount, 'news'], ['연구원', data.memberCount, 'members'], ['연구 테마', data.themeCount, 'themes'], ['임시 뉴스', data.draftNewsCount, 'news?status=DRAFT']] as const
  return <section className="admin-section"><p className="eyebrow">CONTENT OVERVIEW</p><h1>관리자 홈</h1><p className="muted">뉴스와 연구실 소개를 웹에서 관리합니다.</p><LoadState {...resource} retry={resource.reload} korean />
    {stats && <><div className="stats">{stats.map(([label, count, path]) => <Link key={label} to={'/admin/' + path}><span>{label}</span><strong>{count}</strong></Link>)}</div>
      <h2>최근 수정</h2><ul className="change-list">{data.recentChanges?.map(item => <li key={item.type + item.id}><span>{item.title || '(영문 이름·제목 없음)'}</span><time>{new Date(item.updatedAt).toLocaleString('ko-KR', { timeZone: 'Asia/Seoul' })}</time></li>)}</ul></>}</section>
}

/** Page and filter live in the URL, and the route uses key={kind}, so lists never share state. */
export function ContentList({ kind }: { kind: Kind }) {
  const location = useLocation(); const [params, setParams] = useSearchParams(); const page = pageNumber(params.get('page')); const status = params.get('status') || ''
  const filter = kind === 'news' && Object.hasOwn(statusLabels, status) ? status : ''
  const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  // Members are read completely: a page cut across roles would scatter each group over several pages.
  const listed = useResource<Page<Row>>(kind === 'members' ? null : `/admin/${kind}?page=${page}${filter && '&status=' + filter}`); const everyone = useAll<Row>(kind === 'members' ? '/admin/members' : null)
  const resource = kind === 'members' ? everyone : listed
  const changePage = useCallback((next: number) => setParams(previous => { const params = new URLSearchParams(previous); if (next) params.set('page', String(next)); else params.delete('page'); return params }), [setParams])
  usePageInRange(page, listed.data?.totalPages, changePage)
  async function run(path: string, options: RequestInit) {
    setBusy(true); setError('')
    try { await api(path, options); resource.reload() }
    catch (e) {
      const outdated = e instanceof ApiError && (e.status === 409 || e.status === 404)
      setError(errorText(e) + (outdated ? ' 최신 목록을 다시 불러옵니다.' : '')); if (outdated) resource.reload()
    } finally { setBusy(false) }
  }
  const nameOf = (row: Row) => row.title || row.nameKo || '#' + row.id
  const remove = (row: Row) => { if (window.confirm(`${names[kind]} ‘${nameOf(row)}’ 항목을 삭제하시겠습니까? 삭제하면 관리자 목록과 상세에서도 볼 수 없습니다.`)) void run(`/admin/${kind}/${row.id}?version=${row.version}`, json('DELETE')) }
  const toggle = (row: Row) => void run(`/admin/news/${row.id}/status`, json('PATCH', { status: row.status === 'PUBLISHED' ? 'HIDDEN' : 'PUBLISHED', version: row.version }))
  const locked = busy || resource.loading; const data = listed.data; const Name = kind === 'members' ? 'h3' : 'h2'
  const item = (row: Row) => <article key={row.id}><div><span className={'badge ' + (row.status || (row.isVisible ? 'PUBLISHED' : 'HIDDEN'))}>{row.status ? statusLabels[row.status] : row.isVisible ? '공개' : '숨김'}</span><Name><Link to={`/admin/${kind}/${row.id}`}>{nameOf(row)}</Link></Name>{row.issueMonth && <p className="muted">{row.issueMonth}</p>}</div>
    <div className="row-actions"><Link className="button secondary" to={`/admin/${kind}/${row.id}`}>편집</Link>{kind === 'news' && <button type="button" disabled={locked} className="button secondary" onClick={() => toggle(row)}>{row.status === 'PUBLISHED' ? '숨김' : '공개'}</button>}<button type="button" disabled={locked} className="button danger" onClick={() => remove(row)}>삭제</button></div></article>
  return <section className="admin-section"><div className="section-heading"><div><p className="eyebrow">CONTENT MANAGEMENT</p><h1>{names[kind]} 관리</h1></div><div className="row-actions">{kind !== 'news' && <Link className="button secondary" to={`/admin/${kind}/order${location.search}`}>순서 변경</Link>}<Link className="button" to={`/admin/${kind}/new`}>{names[kind]} 추가 ＋</Link></div></div>
    {kind === 'news' && <label className="inline-filter">공개 상태<select value={filter} onChange={event => setParams(event.target.value ? { status: event.target.value } : {})}><option value="">전체 · 숨김 포함</option>{Object.entries(statusLabels).map(([key, value]) => <option key={key} value={key}>{value}</option>)}</select></label>}
    {error && <p className="error" role="alert">{error}</p>}<LoadState {...resource} retry={resource.reload} korean />
    {everyone.data && split('members', everyone.data).map(section => <MemberGroup key={section.key} title={section.title} rows={everyone.data!.filter(row => section.ids.includes(row.id))} item={item} />)}
    {data && <><div className="admin-list">{data.items.map(item)}</div><Pagination page={page} total={data.totalPages} change={changePage} korean /></>}
    {(everyone.data?.length === 0 || data?.totalElements === 0) && <p className="empty">등록된 항목이 없습니다.</p>}</section>
}

const GROUP_SIZE = 20
function MemberGroup({ title, rows, item }: { title: string; rows: Row[]; item: (row: Row) => ReactNode }) {
  const [wanted, setPage] = useState(0); const total = Math.ceil(rows.length / GROUP_SIZE); const page = Math.min(wanted, total - 1)
  return <section className="member-group" aria-label={title}><h2>{title} <small>{rows.length}명</small></h2><div className="admin-list">{rows.slice(page * GROUP_SIZE, (page + 1) * GROUP_SIZE).map(item)}</div><Pagination page={page} total={total} change={setPage} korean /></section>
}
