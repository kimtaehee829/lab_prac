import { useEffect, useRef, useState, type Ref } from 'react'
import { api } from '../../lib/api'
import { errorText } from '../../lib/messages'
import type { Media } from '../../lib/types'
import { useUnsaved } from '../../lib/unsaved'

const TYPES = ['image/jpeg', 'image/png', 'image/webp']
export const UPLOAD_RULE = 'JPEG·PNG·WebP, 파일당 5 MiB 이하, 가로·세로 각 8,000px 이하, 전체 2,500만 화소 이하'
type Item = { key: number; file: File; state: 'waiting' | 'uploading' | 'failed'; error?: string; retry?: boolean; place?: number }
type Options<T> = {
  /** Where files are sent, why one is refused beforehand, and how a server error reads. Images unless given. */
  target?: { path: string; problem: (file: File) => string | undefined; explain: (error: unknown) => string }
  multiple?: boolean
  /** How many more images the field accepts. */
  room?: number
  /** Called when files are chosen; the returned place is handed back with each of them, also after a retry. */
  begin?: () => number
  /** Places that still have a file waiting, being sent or failed. */
  onPlaces?: (places: number[]) => void
  onUploaded: (item: T, place?: number) => void
  /** Number of files still being sent, so the form can wait for them. */
  onPending?: (count: number) => void
}
export type Uploads = ReturnType<typeof useUploads>
const imageTarget = { path: '/admin/media', explain: errorText, problem: (file: File) => !TYPES.includes(file.type) || file.size > 5 * 1024 * 1024 ? 'JPEG·PNG·WebP 파일을 5 MiB 이하로 선택해 주세요.' : undefined }
/** Sends files one by one (the server processes a single image at a time). A failed file stays until retried or dismissed. */
export function useUploads<T = Media>({ target = imageTarget, multiple = true, room = Infinity, begin, onPlaces, onUploaded, onPending }: Options<T>) {
  const [items, setItems] = useState<Item[]>([]); const [busy, setBusy] = useState(false); const nextKey = useRef(0)
  const alive = useRef(true); useEffect(() => { alive.current = true; return () => { alive.current = false } }, [])
  // An upload lasts longer than one render; its result must reach the callbacks of the current one.
  const latest = useRef({ onPlaces, onUploaded, onPending }); useEffect(() => { latest.current = { onPlaces, onUploaded, onPending } })
  useEffect(() => { latest.current.onPlaces?.(items.flatMap(item => item.place ?? [])) }, [items])
  useUnsaved(busy)
  const change = (key: number, next?: Partial<Item>) => setItems(current => next ? current.map(item => item.key === key ? { ...item, ...next } : item) : current.filter(item => item.key !== key))
  async function send(queue: Item[]) {
    if (!queue.length) return
    setBusy(true)
    for (const [index, item] of queue.entries()) {
      latest.current.onPending?.(queue.length - index); change(item.key, { state: 'uploading', error: undefined })
      const body = new FormData(); body.append('file', item.file)
      try {
        const media = await api<T>(target.path, { method: 'POST', body })
        if (!alive.current) return
        change(item.key); latest.current.onUploaded(media, item.place)
      } catch (error) {
        if (!alive.current) return
        change(item.key, { state: 'failed', error: target.explain(error), retry: true })
      }
    }
    setBusy(false); latest.current.onPending?.(0)
  }
  function choose(files: File[]) {
    if (!files.length) return
    let left = room; const place = begin?.()
    const added = files.map<Item>(file => {
      const item = { key: nextKey.current++, file, place }
      const problem = target.problem(file)
      if (problem) return { ...item, state: 'failed', error: problem }
      if (left <= 0) return { ...item, state: 'failed', error: '넣을 수 있는 개수를 넘어 올리지 않았습니다.', retry: true }
      left--; return { ...item, state: 'waiting' }
    })
    setItems(current => multiple ? [...current, ...added] : added)
    void send(added.filter(item => item.state === 'waiting'))
  }
  return { items, busy, blocked: busy || room <= 0, choose, retry: (item: Item) => void send([item]), dismiss: (item: Item) => change(item.key) }
}

export function FileInput({ ref, label, accept = TYPES.join(','), multiple, disabled, choose, hidden = false }: { ref?: Ref<HTMLInputElement>; label: string; accept?: string; multiple?: boolean; disabled: boolean; choose: (files: File[]) => void; hidden?: boolean }) {
  return <input ref={ref} type="file" aria-label={label} accept={accept} multiple={multiple} disabled={disabled} hidden={hidden} onChange={event => { const files = [...event.target.files || []]; event.target.value = ''; choose(files) }} />
}
export function UploadList({ uploads: { items, blocked, retry, dismiss } }: { uploads: Uploads }) {
  if (!items.length) return null
  return <ul className="upload-list">{items.map(item => <li key={item.key}><span>{item.file.name}</span>
    {item.state === 'failed' ? <><span className="field-error" role="alert">{item.error}</span>{item.retry && <button type="button" className="button secondary compact" disabled={blocked} aria-label={`${item.file.name} 다시 시도`} onClick={() => retry(item)}>다시 시도</button>}
      <button type="button" className="button secondary compact" aria-label={`${item.file.name} 오류 닫기`} onClick={() => dismiss(item)}>닫기</button></>
      : <span className="upload-progress" role="status">{item.state === 'waiting' ? '대기 중' : '올리는 중'}<progress aria-label={`${item.file.name} 올리는 중`} /></span>}</li>)}</ul>
}
export function Uploader({ label, multiple = false, onUploaded, onPending }: { label: string; multiple?: boolean; onUploaded: (media: Media) => void; onPending?: (count: number) => void }) {
  const uploads = useUploads({ multiple, onUploaded, onPending })
  return <div className="uploader"><label className="button secondary upload-button" data-blocked={uploads.blocked || undefined}>{uploads.busy ? '올리는 중…' : label}<FileInput label={label} multiple={multiple} disabled={uploads.blocked} choose={uploads.choose} /></label><UploadList uploads={uploads} /></div>
}
