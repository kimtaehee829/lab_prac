import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useParams, useSearchParams } from 'react-router-dom'
import { categories, categoryLabels, isMonth, monthLabel, roles, type HomeData, type Member, type News, type Page, type Role, type Theme } from '../../lib/types'
import { ArticleBody, Contributors, LoadState, MemberCard, NewsCard, Pagination, ProfileLinks, RichContent, ThemeCard } from '../../components/ui'
import { api, ApiError } from '../../lib/api'
import { pageNumber, useLoaded, usePageInRange, useResource } from '../../lib/useResource'
export function PublicLayout() {
  const location = useLocation(); const [openAt, setOpenAt] = useState<string>(); const open = openAt === location.key
  useEffect(() => { document.documentElement.lang = 'en'; document.title = 'HnV Lab · Sahmyook University'; window.scrollTo(0, 0) }, [location.pathname])
  return <><a className="skip-link" href="#main">Skip to content</a><header className="site-header"><div className="container nav-row"><Link className="brand" to="/">HnV<span>Lab</span><i aria-hidden="true" /></Link><button className="menu-toggle" onClick={() => setOpenAt(open ? undefined : location.key)} aria-expanded={open} aria-controls="public-nav">{open ? 'Close' : 'Menu'}</button><nav id="public-nav" className={open ? 'nav-links open' : 'nav-links'} aria-label="Main navigation"><NavLink to="/research">Research</NavLink><NavLink to="/people">People</NavLink><NavLink to="/news">News</NavLink></nav></div></header><main id="main"><Outlet /></main><footer className="site-footer"><div className="container footer-row"><Link className="brand small" to="/">HnV<span>Lab</span></Link><span>Sahmyook University · AI Convergence</span><span className="practice-label">Practice website</span></div></footer></>
}
export function HomeContent({ data }: { data: HomeData }) {
  return <><section className="hero container"><div className="hero-copy"><p className="eyebrow">{data.site.labName} · {data.site.affiliation}</p><h1>{data.site.headline}</h1><p className="hero-intro">{data.site.introduction}</p><Link className="text-link" to="/research">Explore our research <span aria-hidden="true">↗</span></Link></div><div className="hero-visual"><img src={data.site.heroImage?.url || '/images/lab-hero.svg'} alt={data.site.heroImage ? data.site.heroImageAlt || data.site.heroImage.altText || `${data.site.labName} research` : 'Abstract illustration of computer vision and neural networks'} /><div className="visual-caption"><span>VISION × LEARNING</span><span>HnV / 01</span></div></div></section><section className="section container"><div className="section-heading"><div><p className="eyebrow">OUR FOCUS</p><h2>Research themes</h2></div><Link className="text-link" to="/research">All research ↗</Link></div><div className="theme-grid">{data.themes.map((item, index) => <ThemeCard key={item.id} item={item} index={index} />)}</div>{!data.themes.length && <p className="empty">Our research themes will be shared here.</p>}</section><section className="news-section"><div className="container section"><div className="section-heading"><div><p className="eyebrow">FROM THE LAB</p><h2>News of the month</h2>{data.latestNewsMonth && <p className="muted">{monthLabel(data.latestNewsMonth)}</p>}</div><Link className="text-link" to="/news">News archive ↗</Link></div><div className="news-grid">{data.news.map(item => <NewsCard key={item.id} item={item} />)}</div>{!data.news.length && <p className="empty">No news yet. Check back for updates.</p>}</div></section></>
}
export function Home() { const resource = useResource<HomeData>('/public/home'); return <><LoadState {...resource} retry={resource.reload} />{resource.data && <HomeContent data={resource.data} />}</> }
export function PageHeading({ eyebrow, title, description }: { eyebrow: string; title: string; description?: string }) { return <div className="page-heading"><p className="eyebrow">{eyebrow}</p><h1>{title}</h1>{description && <p>{description}</p>}</div> }
export function NewsList() {
  const [params, setParams] = useSearchParams(); const archive = useResource<{ month: string; count: number }[]>('/public/news/archive')
  const page = pageNumber(params.get('page')); const q = (params.get('q') || '').trim().slice(0, 100)
  const category = categories.find(value => value === params.get('category')) || ''
  const chosen = isMonth(params.get('month')) ? params.get('month')! : ''
  const requestedYear = params.get('year') || ''
  const chosenYear = /^[1-9]\d{3}$/.test(requestedYear) ? requestedYear : ''
  // The default month comes from the archive, so wait for it instead of listing every month first.
  const undecided = !chosen && !chosenYear && !params.has('all'); const month = chosen || (undecided ? archive.data?.[0]?.month || '' : '')
  const year = month ? month.slice(0, 4) : chosenYear
  const years = [...new Set(archive.data?.map(item => item.month.slice(0, 4)) || [])].sort().reverse()
  const query = new URLSearchParams(Object.entries({ month, year: month ? '' : year, category, q, page: page ? String(page) : '' }).filter(([, value]) => value))
  const resource = useResource<Page<News>>(undecided && archive.loading ? null : '/public/news?' + query)
  const changePage = useCallback((next: number) => setParams(previous => { const params = new URLSearchParams(previous); if (next) params.set('page', String(next)); else params.delete('page'); return params }), [setParams])
  usePageInRange(page, resource.data?.totalPages, changePage)
  function set(key: string, value: string) {
    const next = new URLSearchParams(params); next.delete('page')
    if (key === 'year') { next.delete('month'); next.set('all', 'true') }
    if (key === 'month') { next.set('all', 'true'); if (!value && year) next.set('year', year); else next.delete('year') }
    if (value) next.set(key, value); else next.delete(key)
    setParams(next)
  }
  return <div className="container page"><PageHeading eyebrow="LAB JOURNAL" title="News & updates" description="Research, publications, and moments from our lab." /><form className="filters" onSubmit={event => { event.preventDefault(); const form = new FormData(event.currentTarget); set('q', String(form.get('q') || '').trim()) }}><label>Year<select value={year} onChange={e => set('year', e.target.value)}><option value="">All years</option>{year && !years.includes(year) && <option value={year}>{year}</option>}{years.map(value => <option key={value} value={value}>{value}</option>)}</select></label><label>Month<select value={month} onChange={e => set('month', e.target.value)}><option value="">All months</option>{month && !archive.data?.some(item => item.month === month) && <option value={month}>{monthLabel(month)}</option>}{archive.data?.filter(item => !year || item.month.startsWith(year + '-')).map(item => <option key={item.month} value={item.month}>{monthLabel(item.month)} ({item.count})</option>)}</select></label><label>Category<select value={category} onChange={e => set('category', e.target.value)}><option value="">All categories</option>{categories.map(c => <option key={c} value={c}>{categoryLabels[c]}</option>)}</select></label><label className="search-field">Search<input key={q} name="q" type="search" placeholder="Search news" defaultValue={q} maxLength={100} /></label><button className="button secondary">Search</button></form><LoadState {...resource} loading={resource.loading || (undecided && archive.loading)} retry={resource.reload} />{resource.data && <><div className="news-grid">{resource.data.items.map(item => <NewsCard key={item.id} item={item} />)}</div>{!resource.data.items.length && <p className="empty">No news matches your selection.</p>}<Pagination page={page} total={resource.data.totalPages} change={changePage} /></>}</div>
}
export function NewsDetail() {
  const { id } = useParams(); const resource = useResource<News>('/public/news/' + encodeURIComponent(id || ''))
  const item = resource.data
  return <article className="container article page"><Link className="back-link" to="/news">← All news</Link><LoadState {...resource} retry={resource.reload} />{item && <><p className="eyebrow">{monthLabel(item.issueMonth)} · {categoryLabels[item.category]}</p><h1>{item.title}</h1><p className="article-lead">{item.summary}</p>{item.coverImage && !item.bodyImages?.some(image => image.id === item.coverImage!.id) && <img className="article-image" src={item.coverImage.url} alt={item.coverImage.altText || item.title} />}<ArticleBody html={item.bodyHtml} markdown={item.bodyMarkdown} images={item.bodyImages} title={item.title} />{!!item.themes?.length && <div className="related"><h2>Related research</h2>{item.themes.map(theme => <Link className="tag" key={theme.id} to={'/research/' + theme.id}>{theme.title}</Link>)}</div>}{!!item.members?.length && <div className="related"><h2>People</h2><Contributors members={item.members} /></div>}</>}</article>
}
const peoplePath = (status: string, page: number) => `/public/members?membershipStatus=${status}&size=50&page=${page}`
type Located = { status: string; page: number; result: Page<Member> }
const unlisted = () => new ApiError(404, 'NOT_FOUND', 'Not listed')
/** Finds the list page that shows a member. Only the public API is asked, so hidden and deleted people look the same: not found. */
async function locate(id: string): Promise<Located> {
  if (!/^[1-9]\d{0,18}$/.test(id)) throw unlisted()
  const { membershipStatus: status } = await api<Member>('/public/members/' + id)
  for (let page = 0, total = 1; page < total; page++) {
    const result = await api<Page<Member>>(peoplePath(status, page)); total = result.totalPages
    if (result.items.some(member => member.id === id)) return { status, page, result }
  }
  throw unlisted()
}
/** `?member=` opens the list at that person; choosing a tab or page afterwards returns to ordinary browsing. */
export function People() {
  const [params, setParams] = useSearchParams(); const wanted = params.get('member')
  const located = useLoaded<Located>(wanted, locate); const found = located.data
  const missing = !!wanted && located.error instanceof ApiError && [400, 404].includes(located.error.status)
  const status = found?.status ?? (params.get('status') === 'ALUMNI' ? 'ALUMNI' : 'CURRENT'); const page = found?.page ?? pageNumber(params.get('page'))
  const list = useResource<Page<Member>>(wanted && !missing ? null : peoplePath(status, page)); const data = found?.result ?? list.data
  const show = useCallback((status: string, page: number) => setParams({ ...(status === 'ALUMNI' ? { status } : {}), ...(page ? { page: String(page) } : {}) }), [setParams])
  usePageInRange(page, data?.totalPages, useCallback((next: number) => show(status, next), [show, status]))
  const card = useRef<HTMLElement>(null)
  useEffect(() => {
    if (!found || !card.current) return
    // A jump, not an animation: it cannot be cut short while the page loads and suits reduced motion.
    card.current.focus({ preventScroll: true }); card.current.scrollIntoView?.({ block: 'center' })
  }, [found])
  return <div className="container page"><PageHeading eyebrow="HNV LAB" title="People" description="One lab. Shared curiosity. Meet our research community." />
    {missing && <p className="notice" role="alert">This profile isn’t listed on our People page. It may have been removed or is not public.</p>}
    <div className="tabs" aria-label="Membership"><button aria-pressed={status === 'CURRENT'} onClick={() => show('CURRENT', 0)}>Current members</button><button aria-pressed={status === 'ALUMNI'} onClick={() => show('ALUMNI', 0)}>Alumni</button></div>
    {wanted && !missing ? <LoadState {...located} retry={located.reload} /> : <LoadState {...list} retry={list.reload} />}
    {data && <>{(Object.keys(roles) as Role[]).map(role => { const members = data.items.filter(member => member.role === role); return members.length ? <section className="people-group" key={role}><h2>{roles[role]}</h2><div className="member-grid">{members.map(member => <MemberCard key={member.id} member={member} target={found && member.id === wanted ? card : undefined} />)}</div></section> : null })}{!data.items.length && <p className="empty">Member profiles will be shared here.</p>}<Pagination page={page} total={data.totalPages} change={next => show(status, next)} /></>}</div>
}
export function MemberDetail() {
  const { id } = useParams(); const resource = useResource<Member & { themes?: Theme[]; news?: News[] }>('/public/members/' + encodeURIComponent(id || '')); const member = resource.data
  return <div className="container page"><Link className="back-link" to="/people">← All people</Link><LoadState {...resource} retry={resource.reload} />{member && <><section className="profile-detail"><img className="portrait" src={member.photo?.url || '/images/member-placeholder.svg'} alt={member.photo ? member.nameEn || member.nameKo : ''} /><div><p className="eyebrow">HNV LAB · {roles[member.role]}</p><h1>{member.nameEn || member.nameKo}</h1><p className="muted">{member.nameKo}</p><ProfileLinks member={member} /><p className="profile-bio">{member.bio}</p><div>{(member.researchKeywords ?? []).map(keyword => <span className="tag" key={keyword}>{keyword}</span>)}</div></div></section>{!!member.themes?.length && <section className="section"><h2>Research</h2><div className="theme-grid">{member.themes.map((theme, index) => <ThemeCard item={theme} key={theme.id} index={index} />)}</div></section>}{!!member.news?.length && <section className="section"><h2>Related news</h2><div className="news-grid">{member.news.map(news => <NewsCard item={news} key={news.id} />)}</div></section>}</>}</div>
}
export function Research() { const [page, setPage] = useState(0); const resource = useResource<Page<Theme>>('/public/themes?page=' + page); usePageInRange(page, resource.data?.totalPages, setPage); return <div className="container page"><PageHeading eyebrow="RESEARCH AT HNV" title="Exploring how machines see and learn." description="Our work brings computer vision and deep learning together." /><LoadState {...resource} retry={resource.reload} />{resource.data && <><div className="theme-grid">{resource.data.items.map((theme, index) => <ThemeCard key={theme.id} item={theme} index={index} />)}</div>{!resource.data.items.length && <p className="empty">Research themes will be shared here.</p>}<Pagination page={page} total={resource.data.totalPages} change={setPage} /></>}</div> }
export function ResearchDetail() { const { id } = useParams(); const resource = useResource<Theme>('/public/themes/' + encodeURIComponent(id || '')); const theme = resource.data; return <div className="container page"><Link className="back-link" to="/research">← All research</Link><LoadState {...resource} retry={resource.reload} />{theme && <><PageHeading eyebrow="RESEARCH THEME" title={theme.title} description={theme.summary} />{theme.image && <img className="article-image" src={theme.image.url} alt={theme.image.altText || theme.title} />}<RichContent html={theme.descriptionHtml} markdown={theme.descriptionMarkdown} />{!!theme.members?.length && <section className="section"><h2>People</h2><div className="member-grid">{theme.members.map(member => <MemberCard key={member.id} member={member} />)}</div></section>}{!!theme.news?.length && <section className="section"><h2>Related news</h2><div className="news-grid">{theme.news.map(news => <NewsCard key={news.id} item={news} />)}</div></section>}</>}</div> }
export function NotFound() { return <div className="container page"><PageHeading eyebrow="404" title="Page not found" /><Link className="button" to="/">Back to home</Link></div> }
