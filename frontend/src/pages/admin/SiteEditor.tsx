import { useState, type FormEvent } from 'react'
import { LoadState } from '../../components/ui'
import { api, json } from '../../lib/api'
import { useResource } from '../../lib/useResource'
import type { HomeData, Site } from '../../lib/types'
import { HomeContent } from '../public/PublicPages'
import { siteFields, toPayload, toValues, validate, type Row } from './content'
import { Fields, nonPublicErrors, useCatalog } from './Fields'
import { ConflictPanel, useEditor, useInvalidFocus } from './form'

const PATH = '/admin/site-settings'
function pick<T extends { id: string }>(ids: unknown, items: T[] = []): T[] {
  return (Array.isArray(ids) ? ids : []).map(id => items.find(item => item.id === id)).filter((item): item is T => !!item)
}
export function SiteEditor() {
  const resource = useResource<Row>(PATH)
  return <section className="admin-section"><h1>메인 콘텐츠 편집</h1><p className="muted">소개·대표 이미지·추천 항목을 편집합니다. 공개용 문구는 영어로 입력해 주세요.</p><LoadState {...resource} retry={resource.reload} korean />{resource.data && <SiteForm row={resource.data} />}</section>
}
function SiteForm({ row }: { row: Row }) {
  const catalog = useCatalog(siteFields, row); const [initial] = useState(() => toValues(siteFields, row, {}))
  const editor = useEditor(siteFields, initial); const form = useInvalidFocus(editor.focusRequest)
  const [version, setVersion] = useState(row.version); const [preview, setPreview] = useState(false)
  const { busy, values } = editor
  // A description written for the previous picture must not be read out for a new one.
  const heroImageAlt = values.heroImageId === editor.baseline.heroImageId ? values.heroImageAlt : ''
  async function save(event: FormEvent) {
    event.preventDefault()
    if (busy || editor.uploading) return
    const found = { ...nonPublicErrors(siteFields, values, catalog), ...validate(siteFields, values) }
    if (Object.keys(found).length) { editor.showErrors(found); return }
    editor.start()
    try {
      const saved = await api<Row>(PATH, json('PUT', { ...toPayload(siteFields, { ...values, heroImageAlt }), version }))
      catalog.learn(saved); setVersion(saved.version); editor.accept(saved); editor.setSuccess('메인 내용을 저장했습니다.')
    } catch (e) { editor.fail(e) }
    editor.finish()
  }
  const published = (catalog.news.data || []).filter(item => item.status === 'PUBLISHED')
  const home: HomeData = {
    site: { ...values, heroImageAlt, version, heroImage: catalog.images.find(item => item.id === values.heroImageId) } as unknown as Site,
    themes: pick(values.featuredThemeIds, catalog.themes.data).filter(item => item.isVisible), news: pick(values.featuredNewsIds, published),
    latestNewsMonth: published.map(item => item.issueMonth).sort().at(-1) || null,
  }
  return <><form ref={form} className="editor-form" noValidate onSubmit={event => void save(event)}>
    <fieldset className="form-lock" disabled={busy} aria-busy={busy}><Fields definitions={siteFields} values={values} set={editor.set} errors={editor.errors} catalog={catalog} disabled={busy} setPending={editor.setPending} /></fieldset>
    {editor.error && <p className="error" role="alert">{editor.error}</p>}{editor.success && <p className="success" role="status">{editor.success}</p>}
    {editor.conflict && <ConflictPanel path={PATH} definitions={siteFields} values={values} onReplace={latest => { catalog.learn(latest); setVersion(latest.version); editor.replace(latest) }} onKeep={latest => { catalog.learn(latest); setVersion(latest.version); editor.rebase(latest) }} />}
    <div className="form-actions"><button className="button" disabled={busy || editor.uploading}>{busy ? '저장 중…' : editor.uploading ? '이미지 올리는 중…' : '저장하고 반영'}</button><button className="button secondary" type="button" aria-expanded={preview} onClick={() => setPreview(!preview)}>{preview ? '미리보기 닫기' : '입력 내용 미리보기'}</button>{editor.dirty && <small>저장하지 않은 변경이 있습니다.</small>}</div>
  </form>{preview && <section className="site-preview" aria-label="메인 입력 내용 미리보기"><p className="notice">저장 전 입력 내용입니다. 링크는 동작하지 않습니다. 추천한 공개 항목만 표시하며, 서버의 최근 월·자동 채움 규칙은 저장 후 공개 사이트에서 확인해 주세요.</p><div inert lang="en"><HomeContent data={home} /></div></section>}</>
}
