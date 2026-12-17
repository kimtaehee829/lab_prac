import type { Attachment } from './types'

/** Same list as the server, which also checks what is really inside each file. */
export const FILE_TYPES = ['pdf', 'doc', 'docx', 'hwp', 'hwpx', 'xls', 'xlsx', 'csv', 'ppt', 'pptx', 'txt', 'odt', 'ods', 'odp']
export const MAX_FILE_SIZE = 20 * 1024 * 1024
const extensionOf = (name: string) => /\.([^.]+)$/.exec(name.trim())?.[1].toLowerCase() || ''
export function fileProblem(file: File): string | undefined {
  if (!FILE_TYPES.includes(extensionOf(file.name))) return 'PDF·한글·Word·Excel·PowerPoint·ODF·CSV·TXT 문서만 첨부할 수 있습니다.'
  if (!file.size) return '내용이 없는 파일입니다.'
  if (file.size > MAX_FILE_SIZE) return '파일은 20 MiB 이하여야 합니다.'
}
/** Direction marks can make a name look as if it had another extension, so they are not shown. */
export const fileLabel = (name: string) => [...name].filter(char => !/[\p{Cc}\u061c\u200e\u200f\u202a-\u202e\u2066-\u2069]/u.test(char)).join('').trim() || 'file'
export function fileDetail({ fileName, sizeBytes }: Attachment) {
  const size = sizeBytes >= 1024 * 1024 ? (sizeBytes / 1024 / 1024).toFixed(1) + ' MB' : sizeBytes >= 1024 ? Math.round(sizeBytes / 1024) + ' KB' : sizeBytes + ' B'
  return [extensionOf(fileName).toUpperCase(), size].filter(Boolean).join(' · ')
}
/** Only the address this site itself serves the file from; anything else in the response is not turned into a link. */
export function fileUrl({ id, downloadUrl }: Attachment, scope: 'admin' | 'public') {
  return /^[1-9]\d{0,18}$/.test(id) && downloadUrl === `/api/v1/${scope}/attachments/${id}/download` ? downloadUrl : undefined
}
