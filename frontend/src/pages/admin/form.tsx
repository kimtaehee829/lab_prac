import { useEffect, useRef, useState } from 'react'
import { api, ApiError } from '../../lib/api'
import { errorText } from '../../lib/messages'
import { ArticleBody } from '../../components/ui'
import { fileLabel } from '../../lib/attachments'
import { statusLabels, type Attachment, type Media } from '../../lib/types'
import { useUnsaved } from '../../lib/unsaved'
import { richValue, sameValues, serverErrors, toValues, type Errors, type Field, type Row, type Value, type Values } from './content'

/** Shared editing state. Values come from the server once; later loads never replace what was typed. */
export function useEditor(definitions: Field[], initial: Values, messages: { success?: string; error?: string } = {}) {
  const [values, setValues] = useState(initial); const [baseline, setBaseline] = useState(initial)
  const [errors, setErrors] = useState<Errors>({}); const [busy, setBusy] = useState(false); const [conflict, setConflict] = useState(false)
  const [error, setError] = useState(messages.error || ''); const [success, setSuccess] = useState(messages.success || '')
  const [focusRequest, setFocusRequest] = useState(0)
  const [pending, setPending] = useState<Record<string, number>>({})
  const dirty = !sameValues(values, baseline); const release = useUnsaved(dirty)
  const showErrors = (found: Errors, message = '표시된 항목을 확인해 주세요. 아직 저장하지 않았습니다.') => { setErrors(found); setError(message); setSuccess(''); setFocusRequest(count => count + 1) }
  return {
    values, baseline, errors, busy, conflict, error, success, dirty, focusRequest, release, showErrors, setSuccess,
    /** True while chosen images are still being sent; saving then would leave them out. */
    uploading: Object.values(pending).some(count => count > 0),
    setPending: (key: string, count: number) => setPending(previous => ({ ...previous, [key]: count })),
    set: (key: string, value: Value | ((previous: Value) => Value)) => {
      setValues(previous => ({ ...previous, [key]: typeof value === 'function' ? value(previous[key]) : value }))
      setErrors(previous => Object.fromEntries(Object.entries(previous).filter(([name]) => name !== key)))
    },
    start: () => { setBusy(true); setErrors({}); setError(''); setSuccess(''); setConflict(false) },
    finish: () => setBusy(false),
    /** Adopts what the server stored. */
    accept: (row: Record<string, unknown>) => { const next = toValues(definitions, row, values); setValues(next); setBaseline(next) },
    replace: (row: Record<string, unknown>) => { const next = toValues(definitions, row, values); setValues(next); setBaseline(next); setConflict(false); setErrors({}); setError(''); setSuccess('최신 내용으로 교체했습니다.') },
    /** Keeps the typed values but measures unsaved changes against the latest stored ones. */
    rebase: (row: Record<string, unknown>) => { setBaseline(toValues(definitions, row, values)); setConflict(false); setError(''); setSuccess('입력을 유지했습니다. 저장하면 최신 내용 위에 덮어씁니다.') },
    fail: (reason: unknown, prefix = '') => {
      const failure = reason instanceof ApiError ? reason : undefined
      showErrors(failure ? serverErrors(definitions, failure.fieldErrors) : {}, prefix + errorText(reason) + (failure?.status === 401 ? ' 입력은 그대로 있습니다.' : ''))
      setConflict(failure?.code === 'VERSION_CONFLICT')
    },
  }
}
/** Moves focus to the first rejected field each time a save is refused. */
export function useInvalidFocus(focusRequest: number) {
  const form = useRef<HTMLFormElement>(null)
  useEffect(() => { if (focusRequest) form.current?.querySelector<HTMLElement>('[data-invalid]')?.focus() }, [focusRequest])
  return form
}

const display = (value: Value) => Array.isArray(value) ? value.map(id => '#' + id).join(', ') || '(없음)' : typeof value === 'boolean' ? value ? '예' : '아니요' : value || '(비어 있음)'
const hasImages = (field: Field, values: Values) => !!field.imagesKey && !!(values[field.imagesKey] as string[]).length
const sameImages = (field: Field, a: Values, b: Values) => !field.imagesKey || JSON.stringify(a[field.imagesKey]) === JSON.stringify(b[field.imagesKey])
/** Files the server did not mention count as none. */
const known = (field: Field, values: Values) => field.type === 'files' ? values[field.key] ?? [] : values[field.key]
/** After a 409 the typed input stays; replacing it or saving over the newer version is always a deliberate choice. */
export function ConflictPanel({ path, definitions, values, onReplace, onKeep }: { path: string; definitions: Field[]; values: Values; onReplace: (latest: Row) => void; onKeep: (latest: Row) => void }) {
  const [latest, setLatest] = useState<Row>(); const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  async function load() { setBusy(true); setError(''); try { setLatest(await api<Row>(path)) } catch (e) { setError(errorText(e)) } finally { setBusy(false) } }
  const stored = latest && toValues(definitions, latest, values)
  const changed = stored ? definitions.filter(field => field.type !== 'hidden' && (field.legacyKey ? richValue(field, stored) !== richValue(field, values) || !sameImages(field, stored, values) : JSON.stringify(known(field, stored)) !== JSON.stringify(known(field, values)))) : []
  return <section className="conflict" aria-label="변경 충돌"><h2>다른 곳에서 먼저 변경되었습니다</h2><p>입력한 내용은 그대로 있습니다. 최신 내용을 확인한 뒤 선택해 주세요.</p>
    {error && <p className="error" role="alert">{error}</p>}
    {latest && <p>{latest.status && `현재 상태: ${statusLabels[latest.status]}. `}{changed.length ? '내 입력과 다른 최신 내용입니다.' : '내 입력과 최신 내용이 같습니다.'}</p>}
    {stored && changed.length > 0 && <dl>{changed.map(field => <div key={field.key}><dt>{field.label}</dt><dd className={field.legacyKey ? 'conflict-rich' : undefined}>{field.legacyKey && (richValue(field, stored) || hasImages(field, stored)) ? <ArticleBody html={richValue(field, stored)} images={field.imagesKey ? latest?.bodyImages as Media[] | undefined : undefined} title="최신 본문" /> : field.type === 'files' && latest?.attachments ? (latest.attachments as Attachment[]).map(file => fileLabel(file.fileName)).join(', ') || '(없음)' : display(stored[field.key])}</dd></div>)}</dl>}
    <div className="form-actions"><button type="button" className="button secondary" disabled={busy} onClick={() => void load()}>{busy ? '불러오는 중…' : latest ? '최신 내용 다시 조회' : '최신 내용 조회'}</button>
      {latest && <><button type="button" className="button secondary" onClick={() => onReplace(latest)}>내 입력을 버리고 최신 내용으로 교체</button><button type="button" className="button secondary" onClick={() => onKeep(latest)}>내 입력 유지하고 이어서 편집</button></>}</div></section>
}
