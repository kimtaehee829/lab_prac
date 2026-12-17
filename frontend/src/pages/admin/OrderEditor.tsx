import { useEffect, useMemo, useRef, useState, type ComponentProps } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { Accessibility, KeyboardSensor, PointerActivationConstraints, PointerSensor } from '@dnd-kit/dom'
import { move } from '@dnd-kit/helpers'
import { DragDropProvider } from '@dnd-kit/react'
import { useSortable } from '@dnd-kit/react/sortable'
import { LoadState } from '../../components/ui'
import { api, ApiError, json } from '../../lib/api'
import { errorText } from '../../lib/messages'
import { rolesKo, type Role } from '../../lib/types'
import { useUnsaved } from '../../lib/unsaved'
import { loadAll, useAll } from '../../lib/useResource'
import { names, type Kind, type Row } from './content'

type OrderKind = Exclude<Kind, 'news'>
type Saved = { items: { id: string; version: number; sortOrder: number }[] }
const nameOf = (row: Row) => row.title || row.nameKo || '#' + row.id
const idsOf = (rows: Row[]) => rows.map(row => row.id)

/** Works on every item, including hidden ones and alumni. The list page stays in the URL for the way back. */
export function OrderEditor({ kind }: { kind: OrderKind }) {
  const { search } = useLocation(); const resource = useAll<Row>('/admin/' + kind)
  return <section className="admin-section"><Link className="back-link" to={`/admin/${kind}${search}`}>← {names[kind]} 목록</Link><h1>{names[kind]} 순서 변경</h1>
    <p className="muted">손잡이를 끌거나 화살표 버튼으로 옮긴 뒤 저장해 주세요. 숨김 항목{kind === 'members' && '과 졸업생'}도 모두 포함합니다.{kind === 'members' && ' 공개 화면에서는 역할별로 묶은 뒤 이 순서를 따릅니다.'}</p>
    <LoadState {...resource} retry={resource.reload} korean />
    {resource.data && !resource.error && <OrderForm kind={kind} rows={resource.data} />}</section>
}

type Plugins = ComponentProps<typeof DragDropProvider>['plugins']
type DragEvent = { operation: { source: { id: string | number } | null }; canceled?: boolean }
// Only the handle starts a drag, so a short movement is enough for mouse and touch alike; no long press.
const sensors = [PointerSensor.configure({ activationConstraints: () => [new PointerActivationConstraints.Distance({ value: 4 })] }), KeyboardSensor]
/** Screen reader text for picking up and dropping a row. */
const koreanPlugins = (label: (id: string) => string): Plugins => defaults => [...defaults, Accessibility.configure({
  screenReaderInstructions: { draggable: '스페이스 키로 잡고 위아래 화살표로 옮긴 뒤 스페이스 키로 놓습니다. Esc 키를 누르면 취소합니다.' },
  announcements: {
    dragstart: ({ operation: { source } }: DragEvent) => source ? `${label(String(source.id))} 이동 시작` : undefined,
    dragend: ({ operation: { source }, canceled }: DragEvent) => source ? `${label(String(source.id))} ${canceled ? '이동 취소' : '이동 완료'}` : undefined,
  },
})]
const labelIn = (rows: Row[]) => (id: string) => { const row = rows.find(item => item.id === id); return row ? nameOf(row) : '#' + id }

function OrderForm({ kind, rows }: { kind: OrderKind; rows: Row[] }) {
  // `stored` is the last order the server confirmed; `ids` is the order on screen.
  const [stored, setStored] = useState(rows); const [ids, setIds] = useState(() => idsOf(rows))
  const [busy, setBusy] = useState(false); const [conflict, setConflict] = useState(false)
  const [error, setError] = useState(''); const [message, setMessage] = useState(''); const [moved, setMoved] = useState('')
  const dirty = ids.join() !== idsOf(stored).join(); useUnsaved(dirty)
  const byId = new Map(stored.map(row => [row.id, row]))
  const label = labelIn(stored); const plugins = useMemo(() => koreanPlugins(labelIn(stored)), [stored])
  const change = (next: string[]) => { setIds(next); setMessage('') }
  function step(id: string, by: number) {
    const from = ids.indexOf(id); const to = from + by
    if (busy || to < 0 || to >= ids.length) return
    const next = [...ids]; next.splice(from, 1); next.splice(to, 0, id); change(next); setMoved(`${label(id)}: ${ids.length}개 중 ${to + 1}번째`)
  }
  async function run(work: () => Promise<void>, failed: string) {
    setBusy(true); setError(''); setMessage('')
    try { await work() }
    catch (e) {
      if (e instanceof ApiError && e.code === 'VERSION_CONFLICT') setConflict(true)
      setError(`${errorText(e)} ${failed} 화면의 순서는 그대로 있습니다.`)
    } finally { setBusy(false) }
  }
  const save = () => run(async () => {
    const { items } = await api<Saved>(`/admin/${kind}/order`, json('PUT', { items: ids.map(id => ({ id, version: byId.get(id)!.version })) }))
    const saved = new Map(items.map(item => [item.id, item]))
    const confirmed = [...items].sort((a, b) => a.sortOrder - b.sortOrder).map(item => item.id)
    // Success is shown only for the order that the server says it stored.
    if (confirmed.join() !== ids.join()) throw new Error('The stored order differs from the requested one')
    setStored(ids.map(id => ({ ...byId.get(id)!, ...saved.get(id) }))); setConflict(false); setMessage('순서를 저장했습니다. 공개 화면은 다음 조회부터 반영됩니다.')
  }, '순서가 저장됐는지 확인하지 못했습니다.')
  const refresh = (keep: boolean) => run(async () => {
    const latest = await loadAll<Row>('/admin/' + kind); const current = idsOf(latest)
    const kept = ids.filter(id => current.includes(id)); const added = current.filter(id => !ids.includes(id)); const removed = ids.length - kept.length
    setStored(latest); setConflict(false); setIds(keep ? [...kept, ...added] : current)
    setMessage(keep ? `최신 목록에 내 순서를 적용했습니다.${added.length ? ` 새 항목 ${added.length}개는 맨 아래에 있습니다.` : ''}${removed ? ` 삭제된 항목 ${removed}개는 제외했습니다.` : ''} 확인한 뒤 저장해 주세요.` : '최신 순서로 바꿨습니다.')
  }, '최신 목록을 불러오지 못했습니다.')
  if (!ids.length) return <p className="empty">등록된 항목이 없습니다.</p>
  return <><DragDropProvider onDragEnd={event => { if (!event.canceled && !busy) change(move(ids, event)) }} sensors={sensors} plugins={plugins}>
      <ol className="order-list" aria-label={`${names[kind]} 순서`}>{ids.map((id, index) => <OrderItem key={id} row={byId.get(id)!} index={index} last={ids.length - 1} disabled={busy} step={step} />)}</ol></DragDropProvider>
    <p className="visually-hidden" role="status">{moved}</p>
    {error && <p className="error" role="alert">{error}</p>}{message && <p className="success" role="status">{message}</p>}
    {conflict && <section className="conflict" aria-label="변경 충돌"><h2>다른 곳에서 먼저 변경되었습니다</h2><p>항목이 추가·수정·삭제되어 저장하지 않았습니다. 최신 목록을 불러온 뒤 다시 저장해 주세요.</p><div className="form-actions"><button type="button" className="button secondary" disabled={busy} onClick={() => void refresh(true)}>최신 목록에 내 순서 적용</button><button type="button" className="button secondary" disabled={busy} onClick={() => void refresh(false)}>내 순서를 버리고 최신 순서 보기</button></div></section>}
    <div className="form-actions order-actions"><button type="button" className="button" disabled={busy || !dirty || conflict} onClick={() => void save()}>{busy ? '처리 중…' : '순서 저장'}</button><button type="button" className="button secondary" disabled={busy || !dirty} onClick={() => { change(idsOf(stored)); setError('') }}>변경 취소</button>{dirty && <small>저장하지 않은 변경이 있습니다.</small>}</div></>
}

function OrderItem({ row, index, last, disabled, step }: { row: Row; index: number; last: number; disabled: boolean; step: (id: string, by: number) => void }) {
  const { ref, handleRef, isDragging } = useSortable({ id: row.id, index, disabled }); const name = nameOf(row)
  // Moving a row in the document can drop focus from the pressed button, so it is given back after the move.
  const pressed = useRef<HTMLButtonElement>(null); useEffect(() => { pressed.current?.focus(); pressed.current = null }, [index])
  const arrow = (by: number, text: string, edge: boolean) => <button type="button" aria-label={`${name} ${text}`} aria-disabled={edge || disabled || undefined} onClick={event => { if (edge || disabled) return; pressed.current = event.currentTarget; step(row.id, by) }}>{by < 0 ? '↑' : '↓'}</button>
  return <li ref={ref} data-dragging={isDragging || undefined}><button ref={handleRef} type="button" className="drag-handle" disabled={disabled} aria-label={`${name} 끌어서 이동`}><svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor" aria-hidden="true"><path d="M8 5h2v2H8zM14 5h2v2h-2zM8 11h2v2H8zM14 11h2v2h-2zM8 17h2v2H8zM14 17h2v2h-2z" /></svg></button>
    <b>{index + 1}</b><span className="order-name">{name}{!!row.role && <small>{rolesKo[row.role as Role]}</small>}</span>
    {row.membershipStatus === 'ALUMNI' && <span className="badge">졸업생</span>}{!row.isVisible && <span className="badge HIDDEN">숨김</span>}
    <span className="order-buttons">{arrow(-1, '위로 이동', index === 0)}{arrow(1, '아래로 이동', index === last)}</span></li>
}
