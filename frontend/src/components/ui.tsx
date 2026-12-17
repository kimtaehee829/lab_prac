import { useEffect, useRef, type ReactNode, type Ref } from 'react'
import ReactMarkdown from 'react-markdown'
import { Link } from 'react-router-dom'
import { ApiError } from '../lib/api'
import { articleHtml, imageIdsIn, isBlankHtml, sanitizeHtml } from '../lib/richText'
import { fileDetail, fileLabel, fileUrl } from '../lib/attachments'
import { errorText } from '../lib/messages'
import { categoryLabels, monthLabel, type Attachment, type Media, type Member, type News, type Theme } from '../lib/types'
export function LoadState({ data, loading, error, retry, korean = false }: { data?: unknown; loading: boolean; error?: Error; retry: () => void; korean?: boolean }) {
  if (loading) return data === undefined ? <p className="load-state" role="status">{korean ? '불러오는 중…' : 'Loading…'}</p> : null
  if (!error) return null
  const missing = error instanceof ApiError && error.status === 404
  if (missing && !korean) return <div className="load-state" role="alert"><h1>Page not found</h1><p>This content may have been moved or is no longer available.</p><Link className="button" to="/">Back to home</Link></div>
  return <div className="notice" role="alert"><p>{korean ? errorText(error) : 'We couldn’t load this page. Please try again.'}</p>{!missing && <button type="button" className="button secondary" onClick={retry}>{korean ? '다시 시도' : 'Try again'}</button>}</div>
}
/** The supplied logo, always shown whole and on white; its file is replaced, never redrawn here. */
export function Brand({ korean = false }: { korean?: boolean }) {
  const name = 'HnV Human and Vision Lab'
  return <Link className="brand" to="/" aria-label={`${name} ${korean ? '홈' : 'home'}`}><img src="/images/hnv-logo@4x.png" alt={name} width={366} height={205} /></Link>
}
/** Native modal dialog: the page behind keeps its state but cannot be focused or clicked. */
export function Modal({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => { const dialog = ref.current!; if (dialog.open) return; if (typeof dialog.showModal === 'function') dialog.showModal(); else dialog.setAttribute('open', '') }, [])
  return <dialog ref={ref} className="modal" aria-label={title} onCancel={event => { event.preventDefault(); onClose() }}><h2>{title}</h2>{children}</dialog>
}
export function Markdown({ value }: { value: string }) {
  return <div className="prose"><ReactMarkdown skipHtml components={{ img: () => null, a: ({ href, children }) => href && /^https?:\/\//i.test(href) ? <a href={href} target="_blank" rel="noopener noreferrer">{children}</a> : <span>{children}</span> }}>{value}</ReactMarkdown></div>
}
/** Rich text when there is any, otherwise the Markdown written before it existed. Sanitized here as well as on the server. */
export function RichContent({ html, markdown = '' }: { html?: string | null; markdown?: string | null }) {
  if (isBlankHtml(html)) return <Markdown value={markdown || ''} />
  return <div className="prose rich-content" dangerouslySetInnerHTML={{ __html: sanitizeHtml(html!) }} />
}
/** News text with its managed images. Images attached before they could be placed in the text follow it. */
export function ArticleBody({ html, markdown, images = [], title }: { html?: string | null; markdown?: string | null; images?: Media[]; title: string }) {
  const rich = isBlankHtml(html) ? undefined : html!; const inside = rich ? imageIdsIn(rich).filter(id => images.some(image => image.id === id)) : []
  return <>{rich ? <div className="prose rich-content" dangerouslySetInnerHTML={{ __html: articleHtml(rich, images, title) }} /> : <Markdown value={markdown || ''} />}
    {images.filter(image => !inside.includes(image.id)).map((image, index) => <figure key={image.id}><img className="article-image" src={image.url} alt={image.altText || `${title}, image ${inside.length + index + 1}`} loading="lazy" />{image.sourceCredit && <figcaption>{image.sourceCredit}</figcaption>}</figure>)}</>
}
export function NewsCard({ item }: { item: News }) {
  return <article className="news-card"><Link to={'/news/' + item.id} className="card-cover" tabIndex={-1} aria-hidden="true">{item.coverImage ? <img src={item.coverImage.url} alt="" loading="lazy" /> : <span className="image-placeholder">HnV / RESEARCH NOTES</span>}</Link><div className="meta">{monthLabel(item.issueMonth)} <span>·</span> {categoryLabels[item.category] || item.category}</div><h3><Link to={'/news/' + item.id}>{item.title}</Link></h3><p>{item.summary}</p></article>
}
export function ThemeCard({ item, index = 0 }: { item: Theme; index?: number }) {
  return <article className="theme-card"><span className="index">{String(index + 1).padStart(2, '0')}</span><h3><Link to={'/research/' + item.id}>{item.title}<span aria-hidden="true"> ↗</span></Link></h3><p>{item.summary}</p></article>
}
function LinkIcon({ kind }: { kind: string }) {
  return <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.6" aria-hidden="true">{kind === 'email' ? <><rect x="3" y="5" width="18" height="14" rx="1" /><path d="m3 6 9 7 9-7" /></> : kind === 'website' ? <><circle cx="12" cy="12" r="9" /><ellipse cx="12" cy="12" rx="4" ry="9" /><path d="M3 12h18" /></> : kind === 'scholar' ? <><path d="m2 8 10-5 10 5-10 5L2 8Zm4 3v6q6 5 12 0v-6M22 8v9" /></> : <><rect x="3" y="3" width="18" height="18" rx="2" /><path d="M7 10v7M7 6v1M11 17v-7M11 13c0-4 6-4 6 0v4" /></>}</svg>
}
const httpsOnly = (value?: string) => value && URL.canParse(value) && new URL(value).protocol === 'https:' ? value : undefined
export function ProfileLinks({ member }: { member: Member }) {
  const links = [{ kind: 'website', title: 'Website', href: httpsOnly(member.links?.websiteUrl) }, { kind: 'linkedin', title: 'LinkedIn', href: httpsOnly(member.links?.linkedinUrl) }, { kind: 'scholar', title: 'Google Scholar', href: httpsOnly(member.links?.googleScholarUrl) }, { kind: 'email', title: 'Email', href: member.email ? 'mailto:' + member.email : undefined }]
  return <div className="profile-links">{links.filter(l => l.href).map(l => <a key={l.kind} href={l.href} aria-label={`${member.nameEn || member.nameKo}: ${l.title}`} title={l.title} {...(l.kind === 'email' ? {} : { target: '_blank', rel: 'noopener noreferrer' })}><LinkIcon kind={l.kind} /></a>)}</div>
}
export function MemberCard({ member, target }: { member: Member; target?: Ref<HTMLElement> }) {
  return <article className="member-card" {...(target ? { ref: target, tabIndex: -1, 'aria-label': member.nameEn || member.nameKo, 'data-target': true } : {})}><Link to={'/people/' + member.id} tabIndex={-1} aria-hidden="true"><img className="portrait" src={member.photo?.url || '/images/member-placeholder.svg'} alt="" loading="lazy" /></Link><h3><Link to={'/people/' + member.id}>{member.nameEn || member.nameKo}</Link></h3><p className="muted">{(member.researchKeywords ?? []).join(' · ')}</p><ProfileLinks member={member} /></article>
}
/** Faces only, for news and research alike; each links to that person's card in the People list. */
export function Contributors({ members }: { members: Member[] }) {
  return <ul className="contributors">{members.map(member => { const name = member.nameEn || member.nameKo
    return <li key={member.id}><Link to={'/people?member=' + member.id} aria-label={name}><img src={member.photo?.url || '/images/member-placeholder.svg'} alt="" loading="lazy" /><span aria-hidden="true">{name}</span></Link></li> })}</ul>
}
/** Documents to download, always the last part of a page. The server decides how the browser treats them. */
export function Attachments({ files = [] }: { files?: Attachment[] }) {
  const items = files.flatMap(file => { const url = fileUrl(file, 'public'); return url ? [{ file, url }] : [] })
  if (!items.length) return null
  return <section className="related attachments"><h2>Attachments</h2><ul>{items.map(({ file, url }) => <li key={file.id}><a href={url} download><bdi>{fileLabel(file.fileName)}</bdi> <small>{fileDetail(file)}</small></a></li>)}</ul></section>
}
export function Pagination({ page, total, change, korean = false }: { page: number; total: number; change: (page: number) => void; korean?: boolean }) {
  if (total < 2) return null
  return <nav className="pagination" aria-label={korean ? '페이지 이동' : 'Pagination'}><button disabled={page === 0} onClick={() => change(page - 1)}>{korean ? '이전' : 'Previous'}</button><span>{page + 1} / {total}</span><button disabled={page + 1 >= total} onClick={() => change(page + 1)}>{korean ? '다음' : 'Next'}</button></nav>
}
