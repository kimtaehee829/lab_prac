import type { Ref } from 'react'
import { fileDetail, fileLabel, FILE_TYPES, fileUrl } from '../../lib/attachments'
import type { Attachment } from '../../lib/types'
import type { Field } from './content'
import { FileInput, UploadList, type Uploads } from './Uploader'

const accept = FILE_TYPES.map(type => '.' + type).join(',')
type Props = { field: Field; ids: string[]; files: Attachment[]; uploads: Uploads; input: Ref<HTMLInputElement>; disabled: boolean; set: (ids: string[]) => void; error?: string; errorId: string }
/** Documents shown at the end of the public page. The file button of the text editor opens the same input. */
export function FilesField({ field, ids, files, uploads, input, disabled, set, error, errorId }: Props) {
  return <fieldset className="option-picker" tabIndex={-1} data-invalid={!!error || undefined} aria-describedby={error ? errorId : undefined}><legend>{field.label}{ids.length > 0 && ` · ${ids.length}개`}</legend>
    <p className="muted">공개 페이지 맨 아래에 내려받기 목록으로 표시됩니다. 문서 파일만, 파일당 20 MiB 이하로 올려 주세요.</p>
    {ids.length > 0 && <ul className="picked file-list" aria-label="첨부한 파일">{ids.map(id => {
      const file = files.find(item => item.id === id); const name = file ? fileLabel(file.fileName) : `파일 #${id}`; const url = file && fileUrl(file, 'admin')
      return <li key={id}><span>{url ? <a href={url} download>{name}</a> : name}{file && <small>{fileDetail(file)}</small>}</span><button type="button" className="button secondary compact" aria-label={`${name} 첨부 제거`} onClick={() => set(ids.filter(other => other !== id))}>제거</button></li>
    })}</ul>}
    <div className="uploader"><label className="button secondary upload-button" data-blocked={uploads.blocked || undefined}>{uploads.busy ? '올리는 중…' : '파일 추가'}<FileInput ref={input} label="첨부할 문서 파일" accept={accept} multiple disabled={disabled || uploads.blocked} choose={uploads.choose} /></label><UploadList uploads={uploads} /></div></fieldset>
}
