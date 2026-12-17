import { useEffect, useRef, useState } from 'react'
import { api } from '../../lib/api'
import { errorText } from '../../lib/messages'
import type { Media } from '../../lib/types'
import { useUnsaved } from '../../lib/unsaved'

const TYPES = ['image/jpeg', 'image/png', 'image/webp']
export const UPLOAD_RULE = 'JPEG·PNG·WebP, 파일당 5 MiB 이하, 가로·세로 각 8,000px 이하, 전체 2,500만 화소 이하'
type Item = { key: number; file: File; state: 'waiting' | 'uploading' | 'failed'; error?: string; retry?: boolean }
type Props = {
  label: string; multiple?: boolean
  /** How many more images the field accepts. */
  room?: number
  onUploaded: (media: Media) => void
  /** Number of files still being sent, so the form can wait for them. */
  onPending?: (count: number) => void
}
/** Sends files one by one (the server processes a single image at a time). A failed file stays here until retried or dismissed. */
export function Uploader({ label, multiple = false, room = Infinity, onUploaded, onPending }: Props) {
  const [items, setItems] = useState<Item[]>([]); const [busy, setBusy] = useState(false); const nextKey = useRef(0)
  const alive = useRef(true); useEffect(() => { alive.current = true; return () => { alive.current = false } }, [])
  useUnsaved(busy)
  const change = (key: number, next?: Partial<Item>) => setItems(current => next ? current.map(item => item.key === key ? { ...item, ...next } : item) : current.filter(item => item.key !== key))
  async function send(queue: Item[]) {
    if (!queue.length) return
    setBusy(true)
    for (const [index, item] of queue.entries()) {
      onPending?.(queue.length - index); change(item.key, { state: 'uploading', error: undefined })
      const body = new FormData(); body.append('file', item.file)
      try {
        const media = await api<Media>('/admin/media', { method: 'POST', body })
        if (!alive.current) return
        change(item.key); onUploaded(media)
      } catch (error) {
        if (!alive.current) return
        change(item.key, { state: 'failed', error: errorText(error), retry: true })
      }
    }
    setBusy(false); onPending?.(0)
  }
  function choose(files: File[]) {
    let left = room
    const added = files.map<Item>(file => {
      const item = { key: nextKey.current++, file }
      if (!TYPES.includes(file.type) || file.size > 5 * 1024 * 1024) return { ...item, state: 'failed', error: 'JPEG·PNG·WebP 파일을 5 MiB 이하로 선택해 주세요.' }
      if (left <= 0) return { ...item, state: 'failed', error: '선택할 수 있는 개수를 넘어 올리지 않았습니다.', retry: true }
      left--; return { ...item, state: 'waiting' }
    })
    setItems(current => multiple ? [...current, ...added] : added)
    void send(added.filter(item => item.state === 'waiting'))
  }
  const blocked = busy || room <= 0
  return <div className="uploader">
    <label className="button secondary upload-button" data-blocked={blocked || undefined}>{busy ? '올리는 중…' : label}
      <input type="file" aria-label={label} accept={TYPES.join(',')} multiple={multiple} disabled={blocked} onChange={event => { const files = [...event.target.files || []]; event.target.value = ''; if (files.length) choose(files) }} /></label>
    {items.length > 0 && <ul className="upload-list">{items.map(item => <li key={item.key}><span>{item.file.name}</span>
      {item.state === 'failed' ? <><span className="field-error" role="alert">{item.error}</span>{item.retry && <button type="button" className="button secondary compact" disabled={blocked} aria-label={`${item.file.name} 다시 시도`} onClick={() => void send([item])}>다시 시도</button>}
        <button type="button" className="button secondary compact" aria-label={`${item.file.name} 오류 닫기`} onClick={() => change(item.key)}>닫기</button></>
        : <span className="upload-progress" role="status">{item.state === 'waiting' ? '대기 중' : '올리는 중'}<progress aria-label={`${item.file.name} 올리는 중`} /></span>}</li>)}</ul>}
  </div>
}
