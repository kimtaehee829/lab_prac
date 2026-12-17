import { useState, type ReactNode } from 'react'
import { Markdown } from '../../components/ui'
import { useAll, type Resource } from '../../lib/useResource'
import { statusLabels, type Media, type Member, type News, type Theme } from '../../lib/types'
import type { Errors, Field, PickerType, Value, Values } from './content'

type Option = { id: string; name: string; isPublic: boolean; url?: string }
type Source = { options: Option[]; loading: boolean; failed: boolean; reload: () => void }
export type Catalog = { media: Resource<Media[]>; members: Resource<Member[]>; themes: Resource<Theme[]>; news: Resource<News[]> }

/** Loads every page of only those lists the form can link to. */
export function useCatalog(definitions: Field[]): Catalog {
  const needs = (...types: string[]) => definitions.some(field => types.includes(field.type || ''))
  return {
    media: useAll<Media>(needs('media', 'images') ? '/admin/media' : null), members: useAll<Member>(needs('members') ? '/admin/members' : null),
    themes: useAll<Theme>(needs('themes') ? '/admin/themes' : null), news: useAll<News>(needs('news') ? '/admin/news' : null),
  }
}
function build<T>(resource: Resource<T[]>, option: (item: T) => Option): Source {
  return { options: (resource.data || []).map(option), loading: resource.loading, failed: !!resource.error, reload: resource.reload }
}
function sourceOf(catalog: Catalog, type: PickerType | 'media'): Source {
  if (type === 'members') return build(catalog.members, item => ({ id: item.id, name: item.nameKo + (item.isVisible ? '' : ' · 숨김'), isPublic: !!item.isVisible }))
  if (type === 'themes') return build(catalog.themes, item => ({ id: item.id, name: item.title + (item.isVisible ? '' : ' · 숨김'), isPublic: !!item.isVisible }))
  if (type === 'news') return build(catalog.news, item => ({ id: item.id, name: item.title + (item.status === 'PUBLISHED' ? '' : ' · ' + statusLabels[item.status || 'DRAFT']), isPublic: item.status === 'PUBLISHED' }))
  return build(catalog.media, item => ({ id: item.id, name: `${item.altText || '설명 없는 이미지'} (#${item.id})`, isPublic: true, url: item.url }))
}
/** Selected entries that are known to be non-public where only public ones are accepted. */
export function nonPublicErrors(definitions: Field[], values: Values, catalog: Catalog): Errors {
  const errors: Errors = {}
  for (const field of definitions.filter(item => item.publicOnly)) {
    const selected = values[field.key]; const { options } = sourceOf(catalog, field.type as PickerType)
    if (Array.isArray(selected) && options.some(option => selected.includes(option.id) && !option.isPublic)) errors[field.key] = '공개 상태가 아닌 항목이 있습니다. 해당 항목을 제거해 주세요.'
  }
  return errors
}

function SourceStatus({ source, label }: { source: Source; label: string }) {
  return <span className="source-status">{source.failed && <span className="field-error" role="alert">목록을 불러오지 못했습니다.</span>}
    <button type="button" className="button secondary compact" disabled={source.loading} onClick={source.reload} aria-label={`${label} 목록 새로고침`}>{source.loading ? '불러오는 중…' : '목록 새로고침'}</button></span>
}

function Picker({ field, source, selected, set, error, errorId }: { field: Field; source: Source; selected: string[]; set: (value: string[]) => void; error?: string; errorId: string }) {
  const [query, setQuery] = useState(''); const full = !!field.maxItems && selected.length >= field.maxItems
  const available = source.options.filter(option => !field.publicOnly || option.isPublic)
  const shown = available.filter(option => option.name.toLowerCase().includes(query.trim().toLowerCase()))
  const remove = (id: string) => set(selected.filter(value => value !== id))
  return <fieldset className="option-picker" tabIndex={-1} data-invalid={!!error || undefined} aria-describedby={error ? errorId : undefined}>
    <legend>{field.label} · 선택 {selected.length}{field.maxItems ? `/${field.maxItems}` : ''}</legend>
    {selected.length > 0 && <ol className="picked">{selected.map((id, index) => {
      const option = source.options.find(item => item.id === id); const blocked = !!field.publicOnly && !!option && !option.isPublic
      const name = option?.name || (source.loading ? `#${id} 확인 중…` : `현재 선택 #${id} · 목록에서 찾을 수 없음`)
      return <li key={id}><b>{index + 1}</b>{option?.url && <img src={option.url} alt="" />}<span>{name}{blocked && <strong> — 저장하려면 제거해 주세요</strong>}</span><button type="button" className="button secondary compact" aria-label={`${name} 제거`} onClick={() => remove(id)}>제거</button></li>
    })}</ol>}
    <div className="picker-tools">{available.length > 10 && <input type="search" value={query} placeholder="이름으로 찾기" aria-label={`${field.label} 검색`} onChange={event => setQuery(event.target.value)} onKeyDown={event => { if (event.key === 'Enter') event.preventDefault() }} />}<SourceStatus source={source} label={field.label} /></div>
    <div className="options">{shown.map(option => <label key={option.id} className="check"><input type="checkbox" checked={selected.includes(option.id)} disabled={full && !selected.includes(option.id)} onChange={event => event.target.checked ? set([...selected, option.id]) : remove(option.id)} />{option.name}</label>)}
      {!shown.length && !source.loading && !source.failed && <p className="muted">{query ? '검색 결과가 없습니다.' : '선택 가능한 항목이 없습니다.'}</p>}</div>
    <small>선택한 순서대로 표시합니다.</small>
  </fieldset>
}

function MediaSelect({ field, value, source, set, invalid }: { field: Field; value: string; source: Source; set: (value: string | null) => void; invalid: object }) {
  const current = source.options.find(option => option.id === value)
  return <><label>{field.label}<select value={value} {...invalid} onChange={event => set(event.target.value || null)}>
    <option value="">이미지 없음</option>
    {value && !current && <option value={value}>{source.loading ? `현재 선택 #${value} 확인 중…` : `현재 선택 #${value} · 목록에서 찾을 수 없음`}</option>}
    {source.options.map(option => <option key={option.id} value={option.id}>{option.name}</option>)}
  </select></label>{current?.url && <img className="field-image" src={current.url} alt="선택한 이미지 미리보기" />}
    <div className="picker-tools"><a href="/admin/media" target="_blank" rel="noopener noreferrer">새 탭에서 이미지 올리기 ↗</a><SourceStatus source={source} label={field.label} /></div></>
}

export function Fields({ definitions, values, set, errors, catalog }: { definitions: Field[]; values: Values; set: (key: string, value: Value) => void; errors: Errors; catalog: Catalog }) {
  return <>{definitions.map(field => {
    const { key, label, max } = field; const type = field.type || 'text'; const value = values[key]; const error = errors[key]; const errorId = `error-${key}`
    const invalid = { 'data-invalid': !!error || undefined, 'aria-invalid': !!error || undefined, 'aria-describedby': error ? errorId : undefined }
    const text = typeof value === 'string' ? value : ''
    let control: ReactNode
    if (type === 'checkbox') control = <label className="check"><input type="checkbox" checked={!!value} {...invalid} onChange={event => set(key, event.target.checked)} />{label}</label>
    else if (type === 'members' || type === 'themes' || type === 'news' || type === 'images') control = <Picker field={field} source={sourceOf(catalog, type)} selected={Array.isArray(value) ? value : []} set={next => set(key, next)} error={error} errorId={errorId} />
    else if (type === 'media') control = <MediaSelect field={field} value={text} source={sourceOf(catalog, 'media')} set={next => set(key, next)} invalid={invalid} />
    else if (type === 'select') control = <label>{label}<select value={text} {...invalid} onChange={event => set(key, event.target.value)}>{field.options?.map(([id, name]) => <option key={id} value={id}>{name}</option>)}</select></label>
    else if (type === 'markdown') control = <div className="markdown-editor"><label>{label}<textarea value={text} rows={12} maxLength={max} {...invalid} onChange={event => set(key, event.target.value)} /></label><section aria-label={`${label} 미리보기`}><h3>미리보기</h3><Markdown value={text} /></section></div>
    else if (type === 'textarea') control = <label>{label}<textarea value={text} rows={3} maxLength={max} aria-required={field.required} {...invalid} onChange={event => set(key, event.target.value)} /></label>
    // A number input reports invalid text as empty; plain text keeps what was typed for the error message.
    else control = <label>{label}<input value={text} type={type === 'csv' || type === 'number' ? 'text' : type} inputMode={type === 'number' ? 'numeric' : undefined} maxLength={max} aria-required={field.required} {...invalid} onChange={event => set(key, event.target.value)} /></label>
    return <div className="field" key={key}>{control}{error && <p className="field-error" id={errorId}>{error}</p>}</div>
  })}</>
}
