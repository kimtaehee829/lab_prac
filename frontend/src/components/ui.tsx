import { useCallback, useEffect, useState } from 'react'
import ReactMarkdown from 'react-markdown'
import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { categoryLabels, monthLabel, type Member, type News, type Theme } from '../lib/types'
export function useResource<T>(path: string) {
  const [data, setData] = useState<T>(); const [error, setError] = useState<Error>(); const [loading, setLoading] = useState(true)
  const [revision, setRevision] = useState(0)
  const reload = useCallback(() => setRevision(n => n + 1), [])
  useEffect(() => { let active = true; setLoading(true); setError(undefined); api<T>(path).then(value => { if (active) setData(value) }).catch((e: Error) => { if (active) setError(e) }).finally(() => { if (active) setLoading(false) }); return () => { active = false } }, [path, revision])
  return { data, error, loading, reload }
}
export function LoadState({ loading, error, retry, korean = false }: { loading: boolean; error?: Error; retry: () => void; korean?: boolean }) {
  if (loading) return <p className="load-state" role="status">{korean ? '불러오는 중…' : 'Loading…'}</p>
  if (error) return <div className="notice" role="alert"><p>{korean ? '서버에 연결하지 못했습니다. API 서버 실행 상태와 로그인 상태를 확인해 주세요.' : 'We couldn’t load this page. Please try again.'}</p><button className="button secondary" onClick={retry}>{korean ? '다시 시도' : 'Try again'}</button></div>
  return null
}
export function Markdown({ value }: { value: string }) {
  return <div className="prose"><ReactMarkdown skipHtml components={{ img: () => null, a: ({ href, children }) => href && /^https?:\/\//i.test(href) ? <a href={href} target="_blank" rel="noopener noreferrer">{children}</a> : <span>{children}</span> }}>{value}</ReactMarkdown></div>
}
export function NewsCard({ item }: { item: News }) {
  return <article className="news-card"><Link to={'/news/' + item.id} className="card-cover" tabIndex={-1} aria-hidden="true">{item.coverImage ? <img src={item.coverImage.url} alt="" loading="lazy" /> : <span className="image-placeholder">HnV / RESEARCH NOTES</span>}</Link><div className="meta">{monthLabel(item.issueMonth)} <span>·</span> {categoryLabels[item.category] || item.category}</div><h3><Link to={'/news/' + item.id}>{item.title}</Link></h3><p>{item.summary}</p></article>
}
export function ThemeCard({ item, index = 0 }: { item: Theme; index?: number }) {
  return <article className="theme-card"><span className="index">0{index + 1}</span><h3><Link to={'/research/' + item.id}>{item.title}<span aria-hidden="true"> ↗</span></Link></h3><p>{item.summary}</p></article>
}
function LinkIcon({ kind }: { kind: string }) {
  return <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.6" aria-hidden="true">{kind === 'email' ? <><rect x="3" y="5" width="18" height="14" rx="1" /><path d="m3 6 9 7 9-7" /></> : kind === 'website' ? <><circle cx="12" cy="12" r="9" /><ellipse cx="12" cy="12" rx="4" ry="9" /><path d="M3 12h18" /></> : kind === 'scholar' ? <><path d="m2 8 10-5 10 5-10 5L2 8Zm4 3v6q6 5 12 0v-6M22 8v9" /></> : <><rect x="3" y="3" width="18" height="18" rx="2" /><path d="M7 10v7M7 6v1M11 17v-7M11 13c0-4 6-4 6 0v4" /></>}</svg>
}
export function ProfileLinks({ member }: { member: Member }) {
  const links = [{ kind: 'website', title: 'Website', href: member.links?.websiteUrl }, { kind: 'linkedin', title: 'LinkedIn', href: member.links?.linkedinUrl }, { kind: 'scholar', title: 'Google Scholar', href: member.links?.googleScholarUrl }, { kind: 'email', title: 'Email', href: member.email ? 'mailto:' + member.email : undefined }]
  return <div className="profile-links">{links.filter(l => l.href).map(l => <a key={l.kind} href={l.href} aria-label={`${member.nameEn || member.nameKo}: ${l.title}`} title={l.title} {...(l.kind === 'email' ? {} : { target: '_blank', rel: 'noopener noreferrer' })}><LinkIcon kind={l.kind} /></a>)}</div>
}
export function MemberCard({ member }: { member: Member }) {
  return <article className="member-card"><Link to={'/people/' + member.id} tabIndex={-1} aria-hidden="true"><img className="portrait" src={member.photo?.url || '/images/member-placeholder.svg'} alt="" loading="lazy" /></Link><h3><Link to={'/people/' + member.id}>{member.nameEn || member.nameKo}</Link></h3><p className="muted">{member.researchKeywords.join(' · ')}</p><ProfileLinks member={member} /></article>
}
export function Pagination({ page, total, change, korean = false }: { page: number; total: number; change: (page: number) => void; korean?: boolean }) {
  if (total < 2) return null
  return <nav className="pagination" aria-label={korean ? '페이지 이동' : 'Pagination'}><button disabled={page === 0} onClick={() => change(page - 1)}>{korean ? '이전' : 'Previous'}</button><span>{page + 1} / {total}</span><button disabled={page + 1 >= total} onClick={() => change(page + 1)}>{korean ? '다음' : 'Next'}</button></nav>
}
