import { useRef, useState, type ReactNode } from 'react'
import { fileProblem } from '../../lib/attachments'
import { ApiError } from '../../lib/api'
import { errorText } from '../../lib/messages'
import { useAll, type Resource } from '../../lib/useResource'
import { statusLabels, type Attachment, type Media, type Member, type News, type Theme } from '../../lib/types'
import type { Errors, Field, PickerType, Row, Value, Values } from './content'
import { FilesField } from './FilesField'
import { MediaField } from './MediaFields'
import { RichText } from './RichText'
import { useUploads } from './Uploader'

type Option = { id: string; name: string; isPublic: boolean }
type Source = { options: Option[]; loading: boolean; failed: boolean; reload: () => void }
/** `images` holds the pictures this form uses: those the server sent with the content and those uploaded here. */
export type Catalog = { images: Media[]; addImage: (media: Media) => void; files: Attachment[]; addFile: (file: Attachment) => void; learn: (row: Row) => void; members: Resource<Member[]>; themes: Resource<Theme[]>; news: Resource<News[]> }
const imagesOf = (row?: Row) => [row?.photo, row?.image, row?.heroImage, row?.coverImage, ...(row?.bodyImages as Media[] | undefined || [])].filter((item): item is Media => !!item)
const filesOf = (row?: Row) => (row?.attachments as Attachment[] | undefined) || []
const merge = <T extends { id: string }>(next: T[], known: T[]) => [...next, ...known.filter(item => !next.some(other => other.id === item.id))]

/** Loads every page of only those lists the form can link to. */
export function useCatalog(definitions: Field[], row?: Row): Catalog {
  const needs = (type: string) => definitions.some(field => field.type === type)
  const [images, setImages] = useState(() => imagesOf(row)); const [files, setFiles] = useState(() => filesOf(row))
  return {
    images, addImage: item => setImages(known => merge([item], known)), learn: next => { setImages(known => merge(imagesOf(next), known)); setFiles(known => merge(filesOf(next), known)) },
    files, addFile: item => setFiles(known => merge([item], known)),
    members: useAll<Member>(needs('members') ? '/admin/members' : null), themes: useAll<Theme>(needs('themes') ? '/admin/themes' : null), news: useAll<News>(needs('news') ? '/admin/news' : null),
  }
}
function build<T>(resource: Resource<T[]>, option: (item: T) => Option): Source {
  return { options: (resource.data || []).map(option), loading: resource.loading, failed: !!resource.error, reload: resource.reload }
}
function sourceOf(catalog: Catalog, type: PickerType): Source {
  if (type === 'members') return build(catalog.members, item => ({ id: item.id, name: item.nameKo + (item.isVisible ? '' : ' · 숨김'), isPublic: !!item.isVisible }))
  if (type === 'themes') return build(catalog.themes, item => ({ id: item.id, name: item.title + (item.isVisible ? '' : ' · 숨김'), isPublic: !!item.isVisible }))
  return build(catalog.news, item => ({ id: item.id, name: item.title + (item.status === 'PUBLISHED' ? '' : ' · ' + statusLabels[item.status || 'DRAFT']), isPublic: item.status === 'PUBLISHED' }))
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

function SourceStatus({ source, label }: { source: Omit<Source, 'options'>; label: string }) {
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
      return <li key={id}><b>{index + 1}</b><span>{name}{blocked && <strong> — 저장하려면 제거해 주세요</strong>}</span><button type="button" className="button secondary compact" aria-label={`${name} 제거`} onClick={() => remove(id)}>제거</button></li>
    })}</ol>}
    <div className="picker-tools">{available.length > 10 && <input type="search" value={query} placeholder="이름으로 찾기" aria-label={`${field.label} 검색`} onChange={event => setQuery(event.target.value)} onKeyDown={event => { if (event.key === 'Enter') event.preventDefault() }} />}<SourceStatus source={source} label={field.label} /></div>
    <div className="options">{shown.map(option => <label key={option.id} className="check"><input type="checkbox" checked={selected.includes(option.id)} disabled={full && !selected.includes(option.id)} onChange={event => event.target.checked ? set([...selected, option.id]) : remove(option.id)} />{option.name}</label>)}
      {!shown.length && !source.loading && !source.failed && <p className="muted">{query ? '검색 결과가 없습니다.' : '선택 가능한 항목이 없습니다.'}</p>}</div>
    <small>선택한 순서대로 표시합니다.</small>
  </fieldset>
}

const documents = {
  path: '/admin/attachments', problem: fileProblem,
  explain: (error: unknown) => error instanceof ApiError && error.status === 413 ? '파일은 20 MiB 이하여야 합니다.' : error instanceof ApiError && error.status === 415 ? '지원하지 않거나 확장자와 내용이 다른 파일입니다.' : errorText(error),
}
export function Fields({ definitions, values, set, errors, catalog, disabled, setPending }: { definitions: Field[]; values: Values; set: (key: string, value: Value | ((previous: Value) => Value)) => void; errors: Errors; catalog: Catalog; disabled: boolean; setPending: (key: string, count: number) => void }) {
  const bodyImages = values.bodyImageIds
  // Shared by the file button of the text editor and the list at the end of the form; unused by forms without files.
  const filesKey = definitions.find(field => field.type === 'files')?.key; const picker = useRef<HTMLInputElement>(null); const attached = filesKey && values[filesKey] as string[] | null || []
  const uploads = useUploads<Attachment>({
    target: documents, onPending: count => { if (filesKey) setPending(filesKey, count) },
    onUploaded: item => { catalog.addFile(item); if (filesKey) set(filesKey, previous => [...(previous as string[] | null || []).filter(id => id !== item.id), item.id]) },
  })
  const failed = uploads.items.filter(item => item.state === 'failed').length
  const note = uploads.busy ? '첨부 파일을 올리는 중입니다.' : failed ? `올리지 못한 첨부 파일 ${failed}개를 맨 아래에서 확인해 주세요.` : attached.length ? `첨부 파일 ${attached.length}개는 맨 아래 목록에 있습니다.` : undefined
  return <>{definitions.filter(field => field.type !== 'hidden').map(field => {
    const { key, label, max } = field; const type = field.type || 'text'; const value = values[key]; const error = errors[key]; const errorId = `error-${key}`
    const invalid = { 'data-invalid': !!error || undefined, 'aria-invalid': !!error || undefined, 'aria-describedby': error ? errorId : undefined }
    const text = typeof value === 'string' ? value : ''
    let control: ReactNode
    const hintId = `hint-${key}`
    if (type === 'checkbox') control = <><label className="check"><input type="checkbox" checked={!!value} {...invalid} aria-describedby={[error && errorId, field.hint && hintId].filter(Boolean).join(' ') || undefined} onChange={event => set(key, event.target.checked)} />{label}</label>{field.hint && <small className="field-hint" id={hintId}>{field.hint}</small>}</>
    else if (type === 'members' || type === 'themes' || type === 'news') control = <Picker field={field} source={sourceOf(catalog, type)} selected={Array.isArray(value) ? value : []} set={next => set(key, next)} error={error} errorId={errorId} />
    else if (type === 'media') control = <MediaField field={field} value={text} images={catalog.images} add={catalog.addImage} set={next => set(key, next)} onPending={count => setPending(key, count)} error={error} errorId={errorId} automatic={key === 'coverImageId' && Array.isArray(bodyImages) ? bodyImages[0] : undefined} />
    else if (type === 'files') control = <FilesField field={field} ids={attached} files={catalog.files} uploads={uploads} input={picker} disabled={disabled} set={next => set(key, next)} error={error} errorId={errorId} />
    else if (type === 'select') control = <label>{label}<select value={text} {...invalid} onChange={event => set(key, event.target.value)}>{field.options?.map(([id, name]) => <option key={id} value={id}>{name}</option>)}</select></label>
    else if (type === 'rich') control = <RichText label={label} value={typeof value === 'string' ? value : null} legacy={String(values[field.legacyKey!] || '')} max={max} disabled={disabled} invalid={!!error} errorId={error ? errorId : undefined} onChange={next => set(key, next)} attach={field.filesKey ? { blocked: uploads.blocked, note, open: () => picker.current?.click() } : undefined}
      images={field.imagesKey ? { ids: values[field.imagesKey] as string[], max: definitions.find(item => item.key === field.imagesKey)!.maxItems!, media: catalog.images, add: catalog.addImage, onChange: ids => set(field.imagesKey!, ids), onPending: count => setPending(key, count) } : undefined} />
    else if (type === 'textarea') control = <label>{label}<textarea value={text} rows={3} maxLength={max} aria-required={field.required} {...invalid} onChange={event => set(key, event.target.value)} /></label>
    else control = <label>{label}<input value={text} type={type === 'csv' ? 'text' : type} maxLength={max} aria-required={field.required} {...invalid} onChange={event => set(key, event.target.value)} /></label>
    return <div className="field" key={key}>{control}{error && <p className="field-error" id={errorId}>{error}</p>}</div>
  })}</>
}
