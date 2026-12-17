import { useId, useState, type ReactNode } from 'react'
import type { Media } from '../../lib/types'
import type { Field, Value } from './content'
import { Uploader } from './Uploader'

export type MediaSource = { items: Media[]; loading: boolean; failed: boolean; reload: () => void; add: (media: Media) => void }
type Common = { field: Field; source: MediaSource; error?: string; errorId: string; status: ReactNode; onPending: (count: number) => void }
/** The picture itself identifies an image; text is only a short name for assistive technology and tooltips. */
export const mediaName = (item: Media) => `${item.altText || '이미지'} #${item.id}${item.width ? ` (${item.width}×${item.height})` : ''}`
const fallbackImages: Record<string, { src: string; text: string }> = {
  photoId: { src: '/images/member-placeholder.svg', text: '등록한 사진이 없어 기본 이미지가 표시됩니다.' },
  heroImageId: { src: '/images/lab-hero.svg', text: '등록한 이미지가 없어 기본 이미지가 표시됩니다.' },
}
const missing = (source: MediaSource, id: string) => source.loading ? `현재 선택 #${id} 확인 중…` : `현재 선택 #${id} · 목록에서 찾을 수 없음`

function Library({ source, type, selected, full, toggle, status }: { source: MediaSource; type: 'radio' | 'checkbox'; selected: string[]; full?: boolean; toggle: (id: string, on: boolean) => void; status: ReactNode }) {
  const [open, setOpen] = useState(false); const name = useId()
  return <details className="media-library" onToggle={event => setOpen(event.currentTarget.open)}><summary>올려 둔 이미지에서 선택 ({source.items.length})</summary>{status}
    {open && <div className="thumb-options">{source.items.map(item => { const on = selected.includes(item.id)
      return <label key={item.id} title={mediaName(item)}><input type={type} name={type === 'radio' ? name : undefined} aria-label={mediaName(item)} checked={on} disabled={full && !on} onChange={event => toggle(item.id, event.target.checked)} /><img src={item.url} alt="" loading="lazy" /></label> })}
      {!source.items.length && !source.loading && !source.failed && <p className="muted">올려 둔 이미지가 없습니다.</p>}</div>}</details>
}

/** `automatic` is the first body image, which the public site uses when no cover is chosen. */
export function MediaField({ field, value, set, source, error, errorId, status, onPending, automatic }: Common & { value: string; set: (value: string | null) => void; automatic?: string }) {
  const current = source.items.find(item => item.id === value); const auto = value ? undefined : source.items.find(item => item.id === automatic); const fallback = fallbackImages[field.key]
  const shown = current?.url || auto?.url || (value ? undefined : fallback?.src)
  const text = value ? current ? '선택한 이미지입니다.' : missing(source, value) : automatic ? '본문 첫 번째 이미지가 목록의 대표 이미지로 자동 사용됩니다. 다른 이미지를 올리거나 선택하면 그 이미지가 우선합니다.' : fallback?.text || '선택한 이미지가 없습니다.'
  return <fieldset className="option-picker" tabIndex={-1} data-invalid={!!error || undefined} aria-describedby={error ? errorId : undefined}><legend>{field.label}</legend>
    <div className="media-current">{shown && <img className="field-image" src={shown} alt={value ? '선택한 이미지 미리보기' : auto ? '자동 대표 이미지 미리보기' : '기본 이미지 미리보기'} />}
      <div><p className="muted">{text}</p><div className="row-actions"><Uploader label={`${field.label} 올리기`} onPending={onPending} onUploaded={media => { source.add(media); set(media.id) }} />
        {value && <button type="button" className="button secondary" aria-label={`${field.label} 선택 해제`} onClick={() => set(null)}>선택 해제</button>}</div></div></div>
    <Library source={source} type="radio" selected={value ? [value] : []} toggle={id => set(id)} status={status} /></fieldset>
}

export function ImagesField({ field, selected, set, source, error, errorId, status, onPending, hasCover }: Common & { selected: string[]; set: (value: (previous: Value) => Value) => void; hasCover: boolean }) {
  const [pending, setPending] = useState(0); const max = field.maxItems || Infinity; const room = max - selected.length - pending
  const list = (value: Value) => Array.isArray(value) ? value : []
  const add = (id: string) => set(value => list(value).includes(id) || list(value).length >= max ? value : [...list(value), id])
  const remove = (id: string) => set(value => list(value).filter(item => item !== id))
  const move = (index: number, step: number) => set(value => { const next = [...list(value)]; [next[index], next[index + step]] = [next[index + step], next[index]]; return next })
  return <fieldset className="option-picker" tabIndex={-1} data-invalid={!!error || undefined} aria-describedby={error ? errorId : undefined}>
    <legend>{field.label} · 선택 {selected.length}/{field.maxItems}</legend>
    <p className="muted">본문 아래에 이 순서대로 표시합니다.{!hasCover && ' 첫 번째 이미지는 뉴스 목록의 대표 이미지가 됩니다.'}</p>
    {selected.length > 0 && <ol className="thumbs">{selected.map((id, index) => {
      const item = source.items.find(media => media.id === id); const name = `${index + 1}번째 본문 이미지`
      return <li key={id}>{item ? <img src={item.url} alt={name} title={mediaName(item)} /> : <span className="thumb-missing">{missing(source, id)}</span>}<b>{index + 1}{index === 0 && !hasCover ? ' · 대표' : ''}</b>
        <div><button type="button" aria-label={`${name} 앞으로`} disabled={index === 0} onClick={() => move(index, -1)}>←</button><button type="button" aria-label={`${name} 뒤로`} disabled={index === selected.length - 1} onClick={() => move(index, 1)}>→</button><button type="button" aria-label={`${name} 제거`} onClick={() => remove(id)}>제거</button></div></li>
    })}</ol>}
    <Uploader label={`${field.label} 올리기`} multiple room={room} onPending={count => { setPending(count); onPending(count) }} onUploaded={media => { source.add(media); add(media.id) }} />
    <Library source={source} type="checkbox" selected={selected} full={room <= 0} toggle={(id, on) => on ? add(id) : remove(id)} status={status} /></fieldset>
}
