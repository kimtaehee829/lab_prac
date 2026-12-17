import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { LoadState } from '../../components/ui'
import { api, ApiError, json } from '../../lib/api'
import { errorText } from '../../lib/messages'
import { useResource } from '../../lib/useResource'
import { statusLabels, type Status } from '../../lib/types'
import { defaults, fields, names, toPayload, toValues, validate, type Kind, type Row } from './content'
import { Fields, useCatalog } from './Fields'
import { ConflictPanel, useEditor, useInvalidFocus } from './form'

type Messages = { success?: string; error?: string }
const SAVED = '저장했습니다. 공개된 콘텐츠는 다음 조회부터 반영됩니다.'
function BackLink({ kind }: { kind: Kind }) { return <Link className="back-link" to={'/admin/' + kind}>← {names[kind]} 목록</Link> }

/** Rendered with key={kind}; the form below is keyed by ID, so one item never inherits another's input. */
export function ContentEditor({ kind }: { kind: Kind }) {
  const { id = 'new' } = useParams(); const navigate = useNavigate(); const creating = id === 'new'
  // A just-created item continues from the POST response instead of depending on another request.
  const [created, setCreated] = useState<{ row: Row; messages: Messages }>()
  if (created && !creating && created.row.id !== id) setCreated(undefined)
  const fresh = created?.row.id === id ? created : undefined
  const resource = useResource<Row>(creating || fresh ? null : `/admin/${kind}/${encodeURIComponent(id)}`)
  const row = fresh?.row ?? resource.data
  if (!creating && !row) return <section className="admin-section"><BackLink kind={kind} /><h1>{names[kind]} 편집</h1><LoadState {...resource} retry={resource.reload} korean /></section>
  return <EditorForm key={id} kind={kind} row={creating ? undefined : row} messages={fresh?.messages} onCreated={(saved, messages) => { setCreated({ row: saved, messages }); void navigate(`/admin/${kind}/${saved.id}`, { replace: true }) }} />
}

function EditorForm({ kind, row, messages, onCreated }: { kind: Kind; row?: Row; messages?: Messages; onCreated: (row: Row, messages: Messages) => void }) {
  const definitions = fields[kind]; const catalog = useCatalog(definitions, row)
  const [initial] = useState(() => row ? toValues(definitions, row, defaults(kind)) : defaults(kind))
  const editor = useEditor(definitions, initial, messages); const form = useInvalidFocus(editor.focusRequest)
  const [version, setVersion] = useState(row?.version); const [status, setStatus] = useState<Status>(row?.status || 'DRAFT')
  const alive = useRef(true); useEffect(() => { alive.current = true; return () => { alive.current = false } }, [])
  const path = `/admin/${kind}/${row?.id}`
  const adopt = (saved: Row) => { catalog.learn(saved); setVersion(saved.version); if (saved.status) setStatus(saved.status) }
  const patch = (id: string, next: Status, current?: number) => api<Row>(`/admin/news/${id}/status`, json('PATCH', { status: next, version: current }))

  async function create(target?: Status) {
    let saved = await api<Row>('/admin/' + kind, json('POST', toPayload(definitions, editor.values)))
    let outcome: Messages = { success: SAVED }
    if (target && target !== saved.status) {
      try { saved = { ...saved, ...await patch(saved.id, target, saved.version) } }
      catch (e) {
        const state = e instanceof ApiError ? `현재 상태는 ‘${statusLabels[saved.status || 'DRAFT']}’입니다.` : '현재 상태는 목록에서 확인해 주세요.'
        outcome = { error: `글은 저장됐지만 공개하지 못했습니다. ${state} ${errorText(e)}` }
      }
    }
    // The administrator may have chosen to leave while the request was running.
    if (alive.current) { editor.release(); onCreated(saved, outcome) }
  }
  async function update(target?: Status) {
    let current = version; let done = ''
    try {
      // Hide first: otherwise the new text would be public between the two requests.
      if (target === 'HIDDEN' && status === 'PUBLISHED') {
        done = '숨기지 못했고 입력도 저장하지 않았습니다. '
        const hidden = await patch(row!.id, 'HIDDEN', current); current = hidden.version; adopt(hidden)
        done = '글은 숨겼지만 입력한 내용은 저장하지 못했습니다. '
      }
      const saved = await api<Row>(path, json('PUT', { ...toPayload(definitions, editor.values), version: current }))
      current = saved.version; adopt(saved); editor.accept(saved)
      if (target === 'PUBLISHED' && (saved.status || status) !== 'PUBLISHED') {
        done = `내용은 저장됐지만 공개하지 못했습니다. 저장 시점의 상태는 ‘${statusLabels[saved.status || status]}’입니다. `
        adopt(await patch(row!.id, 'PUBLISHED', current))
      }
      editor.setSuccess(SAVED)
    } catch (e) { editor.fail(e, done) }
  }
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (editor.busy || editor.uploading) return
    const submitter = (event.nativeEvent as SubmitEvent).submitter as HTMLButtonElement | null
    const target = (submitter?.value || undefined) as Status | undefined
    const isPublic = kind === 'news' ? (target ?? status) === 'PUBLISHED' : !!editor.values.isVisible
    const found = validate(definitions, editor.values, isPublic ? kind : undefined)
    if (Object.keys(found).length) { editor.showErrors(found); return }
    editor.start()
    if (row) await update(target)
    else try { await create(target) } catch (e) { editor.fail(e, e instanceof ApiError ? '' : '저장 결과를 확인하지 못했습니다. 다시 저장하기 전에 새 탭에서 목록을 확인해 주세요. ') }
    editor.finish()
  }
  const { busy, values } = editor; const locked = busy || editor.uploading
  return <section className="admin-section"><BackLink kind={kind} />
    <div className="section-heading"><h1>{names[kind]} {row ? '편집' : '추가'}</h1>{kind === 'news' && <span className={'badge ' + status}>{statusLabels[status]}</span>}</div>
    {kind === 'members' && <p className="notice">소속: HnV Lab. 공개 화면에서 사용할 소개는 영어로 입력해 주세요.</p>}
    <form ref={form} className="editor-form" noValidate onSubmit={event => void save(event)}>
      <fieldset className="form-lock" disabled={busy} aria-busy={busy}><Fields definitions={definitions} values={values} set={editor.set} errors={editor.errors} catalog={catalog} disabled={busy} setPending={editor.setPending} /></fieldset>
      {editor.error && <p className="error" role="alert">{editor.error}</p>}{editor.success && <p className="success" role="status">{editor.success}</p>}
      {editor.conflict && row && <ConflictPanel path={path} definitions={definitions} values={values} onReplace={latest => { adopt(latest); editor.replace(latest) }} onKeep={latest => { adopt(latest); editor.rebase(latest) }} />}
      <div className="form-actions"><button className="button" disabled={locked}>{busy ? '저장 중…' : editor.uploading ? '이미지 올리는 중…' : '저장'}</button>
        {kind === 'news' && (status === 'PUBLISHED' ? <button className="button secondary" value="HIDDEN" disabled={locked}>숨기고 저장</button> : <button className="button secondary" value="PUBLISHED" disabled={locked}>저장하고 공개</button>)}
        <Link className="button secondary" to={'/admin/' + kind}>목록</Link>{editor.dirty && <small>저장하지 않은 변경이 있습니다.</small>}</div>
    </form></section>
}
