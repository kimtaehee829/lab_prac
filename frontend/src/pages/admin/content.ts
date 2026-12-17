import { categories, categoriesKo, currentMonth, isMonth, rolesKo, type Attachment, type Status } from '../../lib/types'
import type { FieldError } from '../../lib/api'
import { isBlankHtml, markdownToHtml, textOf } from '../../lib/richText'

export type Row = Record<string, unknown> & { id: string; version: number; status?: Status; isVisible?: boolean; title?: string; nameKo?: string; issueMonth?: string; updatedAt?: string }
/** Form state. Comma lists stay text while editing, so they can be cleared and retyped. */
export type Value = string | boolean | string[] | null
export type Values = Record<string, Value>
export type Kind = 'news' | 'members' | 'themes'
export type PickerType = 'members' | 'themes' | 'news'
export type Field = {
  key: string; label: string; required?: boolean; max?: number; maxItems?: number; options?: [string, string][]
  type?: 'text' | 'textarea' | 'rich' | 'hidden' | 'select' | 'checkbox' | 'month' | 'email' | 'url' | 'csv' | 'media' | 'files' | PickerType
  /** Only items that are currently public may be linked. */
  publicOnly?: boolean
  /** Rich text only: the `hidden` field holding Markdown written before rich text existed. A `null` value means it is still unedited. */
  legacyKey?: string
  /** Rich text only: the `hidden` list of managed images, kept in the order they appear in the text. */
  imagesKey?: string
  /** Rich text only: the `files` field its file button adds to. */
  filesKey?: string
  hint?: string
  /** A `hidden` field that holds a list of IDs. */
  list?: boolean
  /** Rich text only: longest HTML the server accepts; `max` counts visible characters. */
  maxHtml?: number
}
export type Errors = Record<string, string>

export const names: Record<Kind, string> = { news: '뉴스', members: '연구원', themes: '연구 테마' }
export const fields: Record<Kind, Field[]> = {
  news: [
    { key: 'title', label: '제목 (공개용 영어)', required: true, max: 150 },
    { key: 'summary', label: '요약 (공개용 영어) · 공개 시 필수', type: 'textarea', max: 300 },
    { key: 'issueMonth', label: '발행 월 (YYYY-MM)', type: 'month', required: true },
    { key: 'category', label: '분류', type: 'select', options: categories.map(value => [value, categoriesKo[value]]) },
    { key: 'bodyHtml', label: '본문 (공개용 영어) · 공개 시 필수', type: 'rich', max: 50000, maxHtml: 200000, legacyKey: 'bodyMarkdown', imagesKey: 'bodyImageIds', filesKey: 'attachmentIds' },
    { key: 'bodyMarkdown', label: '이전 본문', type: 'hidden' },
    { key: 'coverImageId', label: '대표 이미지', type: 'media' },
    { key: 'bodyImageIds', label: '본문 이미지', type: 'hidden', list: true, maxItems: 20 },
    { key: 'memberIds', label: '관련 연구원', type: 'members' },
    { key: 'themeIds', label: '관련 연구 테마', type: 'themes', maxItems: 20 },
    { key: 'attachmentIds', label: '첨부 파일', type: 'files' },
  ],
  members: [
    { key: 'nameKo', label: '한글 이름', required: true, max: 100 },
    { key: 'nameEn', label: '영문 이름 · 공개 시 필수', max: 100 },
    { key: 'role', label: '역할', type: 'select', options: Object.entries(rolesKo) },
    { key: 'membershipStatus', label: '구성 상태', type: 'select', options: [['CURRENT', '현재 구성원'], ['ALUMNI', '졸업생']] },
    { key: 'bio', label: '소개 (공개용 영어)', type: 'textarea', max: 5000 },
    { key: 'researchKeywords', label: '연구 키워드 · 쉼표로 구분, 최대 10개', type: 'csv' },
    { key: 'photoId', label: '프로필 사진', type: 'media' },
    { key: 'email', label: '이메일', type: 'email', max: 254 },
    { key: 'showEmail', label: '이메일 공개', type: 'checkbox' },
    { key: 'websiteUrl', label: '개인 홈페이지 URL (https)', type: 'url', max: 2048 },
    { key: 'linkedinUrl', label: 'LinkedIn 프로필 URL', type: 'url', max: 2048 },
    { key: 'googleScholarUrl', label: 'Google Scholar 프로필 URL', type: 'url', max: 2048 },
    { key: 'isVisible', label: 'People 목록과 프로필에 공개', type: 'checkbox', hint: '끄면 방문자에게 보이지 않고 관리자 화면에만 남습니다. 저장해야 반영됩니다.' },
  ],
  themes: [
    { key: 'title', label: '제목 (공개용 영어)', required: true, max: 100 },
    { key: 'summary', label: '한 줄 설명 (공개용 영어) · 공개 시 필수', type: 'textarea', max: 300 },
    { key: 'descriptionHtml', label: '상세 소개 (공개용 영어) · 공개 시 필수', type: 'rich', max: 20000, maxHtml: 80000, legacyKey: 'descriptionMarkdown', filesKey: 'attachmentIds' },
    { key: 'descriptionMarkdown', label: '이전 상세 소개', type: 'hidden' },
    { key: 'imageId', label: '대표 이미지', type: 'media' },
    { key: 'memberIds', label: '참여 연구원', type: 'members' },
    { key: 'isVisible', label: 'Research 목록과 상세 페이지에 공개', type: 'checkbox', hint: '끄면 방문자에게 보이지 않고 관리자 화면에만 남습니다. 저장해야 반영됩니다.' },
    { key: 'attachmentIds', label: '첨부 파일', type: 'files' },
  ],
}
export const siteFields: Field[] = [
  { key: 'labName', label: '연구실명', required: true, max: 100 },
  { key: 'affiliation', label: '대학·학부 소속 (공개용 영어)', required: true, max: 200 },
  { key: 'headline', label: '메인 제목 (공개용 영어)', required: true, max: 150 },
  { key: 'introduction', label: '소개 (공개용 영어)', type: 'textarea', required: true, max: 3000 },
  { key: 'heroImageId', label: '대표 이미지', type: 'media' },
  { key: 'heroImageAlt', label: '이전 대표 이미지 설명', type: 'hidden' },
  { key: 'featuredThemeIds', label: '추천 연구 테마', type: 'themes', maxItems: 3, publicOnly: true },
  { key: 'featuredNewsIds', label: '추천 뉴스', type: 'news', maxItems: 3, publicOnly: true },
]
const publicRequired: Record<Kind, Record<string, string>> = {
  news: { summary: '공개하려면 요약을 입력해 주세요.', bodyHtml: '공개하려면 본문을 입력해 주세요. 이미지만으로는 공개할 수 없습니다.' },
  members: { nameEn: '공개하려면 영문 이름을 입력해 주세요.' },
  themes: { summary: '공개하려면 한 줄 설명을 입력해 주세요.', descriptionHtml: '공개하려면 상세 소개를 입력해 주세요.' },
}
const isList = (field: Field) => !!field.list || ['members', 'themes', 'news'].includes(field.type || '')
const emptyValue = (field: Field): Value => isList(field) ? [] : field.type === 'checkbox' ? false : field.type === 'media' || field.type === 'files' ? null : ''

export function defaults(kind: Kind): Values {
  const initial: Values = { issueMonth: currentMonth(), category: 'RESEARCH', role: 'MS', membershipStatus: 'CURRENT' }
  return Object.fromEntries(fields[kind].map(field => [field.key, initial[field.key] ?? emptyValue(field)]))
}
const idsOf = (value: unknown) => Array.isArray(value) ? value.map(item => typeof item === 'string' ? item : (item as Attachment).id) : undefined
/** Maps a server object to form values. A field missing from the response keeps its `fallback`. */
export function toValues(definitions: Field[], row: Record<string, unknown>, fallback: Values): Values {
  return Object.fromEntries(definitions.map(field => {
    if (field.type === 'files') return [field.key, idsOf(row[field.key]) ?? idsOf(row.attachments) ?? fallback[field.key] ?? null]
    const value = row[field.key]
    if (field.legacyKey) {
      const html = value === undefined ? fallback[field.key] : value; const legacy = row[field.legacyKey] ?? fallback[field.legacyKey]
      return [field.key, !isBlankHtml(html) ? html as string : String(legacy || '').trim() ? null : '']
    }
    if (value === undefined) return [field.key, fallback[field.key] ?? emptyValue(field)]
    if (value === null) return [field.key, emptyValue(field)]
    if (field.type === 'csv' && Array.isArray(value)) return [field.key, value.join(', ')]
    return [field.key, value as Value]
  }))
}
const keywords = (value: Value) => String(value || '').split(',').map(item => item.trim()).filter(Boolean)
export function toPayload(definitions: Field[], values: Values): Record<string, unknown> {
  // `null` files: the server did not list any and none were chosen. Leaving them out keeps whatever is stored.
  return Object.fromEntries(definitions.filter(field => field.type !== 'files' || values[field.key] !== null).map(field => {
    const value = values[field.key]
    if (field.type === 'csv') return [field.key, keywords(value)]
    if (field.legacyKey) return [field.key, value || null]
    // Cleared rich text must not let the older Markdown reappear on the public site.
    if (field.type === 'hidden' && definitions.some(item => item.legacyKey === field.key && values[item.key] === '')) return [field.key, '']
    if (field.type === 'url' || field.type === 'email') return [field.key, String(value || '').trim() || null]
    return [field.key, value]
  }))
}
/** What a rich field currently shows, whichever format it is stored in. */
export const richValue = (field: Field, values: Values) => String(values[field.key] ?? markdownToHtml(String(values[field.legacyKey!] || '')))
export const sameValues = (a: Values, b: Values) => JSON.stringify(a) === JSON.stringify(b)

function urlError(key: string, value: string) {
  const url = URL.canParse(value) ? new URL(value) : undefined
  if (!url || url.protocol !== 'https:' || url.username || url.password) return 'https://로 시작하는 올바른 주소를 입력해 주세요.'
  if (key === 'linkedinUrl' && !/(^|\.)linkedin\.com$/.test(url.hostname)) return 'linkedin.com 주소를 입력해 주세요.'
  if (key === 'googleScholarUrl' && (!['scholar.google.com', 'scholar.google.co.kr'].includes(url.hostname) || url.pathname !== '/citations' || !url.searchParams.get('user'))) return 'Google Scholar 프로필 주소(…/citations?user=…)를 입력해 주세요.'
}
function fieldError(field: Field, value: Value): string | undefined {
  if (Array.isArray(value)) return field.maxItems && value.length > field.maxItems ? field.list ? `본문 이미지는 최대 ${field.maxItems}개입니다. 일부를 지워 주세요.` : `최대 ${field.maxItems}개까지 선택할 수 있습니다.` : undefined
  if (typeof value !== 'string' || field.type === 'hidden') return
  if (field.type === 'rich') return field.max && textOf(value).length > field.max ? `${field.max.toLocaleString('ko-KR')}자 이하로 입력해 주세요.` : field.maxHtml && value.length > field.maxHtml ? '서식이 너무 많아 저장할 수 없습니다. 서식이나 글을 줄여 주세요.' : undefined
  const text = value.trim()
  if (field.required && !text) return '필수 입력 항목입니다.'
  if (field.max && value.length > field.max) return `${field.max}자 이하로 입력해 주세요.`
  if (field.type === 'csv') {
    const list = keywords(value)
    return list.length > 10 ? '연구 키워드는 최대 10개입니다.' : list.some(item => item.length > 50) ? '연구 키워드는 각각 50자 이하여야 합니다.' : undefined
  }
  if (!text) return
  if (field.type === 'month') return !isMonth(text) ? 'YYYY-MM 형식으로 입력해 주세요.' : text > currentMonth() ? '미래의 월은 사용할 수 없습니다.' : undefined
  if (field.type === 'email') return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(text) ? undefined : '올바른 이메일 주소를 입력해 주세요.'
  if (field.type === 'url') return urlError(field.key, text)
}
const ownerOf = (definitions: Field[], key: string) => definitions.find(field => field.legacyKey === key || field.imagesKey === key)?.key ?? key
/** `publicKind` adds the requirements for content that will be public after this save. */
export function validate(definitions: Field[], values: Values, publicKind?: Kind): Errors {
  const errors: Errors = {}
  for (const field of definitions) {
    const content = !field.legacyKey ? values[field.key] : values[field.key] === null ? values[field.legacyKey] : textOf(String(values[field.key]))
    const missing = publicKind && !String(content || '').trim() ? publicRequired[publicKind][field.key] : undefined
    const message = fieldError(field, values[field.key]) || missing
    // A hidden field cannot show a message, so the text that owns it does.
    if (message) errors[ownerOf(definitions, field.key)] ??= message
  }
  return errors
}
/** Server errors such as `featuredNewsIds[0]` are attached to the field that owns them. */
export function serverErrors(definitions: Field[], list: FieldError[]): Errors {
  const errors: Errors = {}
  for (const { field: path, message } of list) {
    const [, name, index] = /^([^.[]+)(?:\[(\d+)\])?/.exec(path) || []
    const key = name && ownerOf(definitions, name)
    if (!key || errors[key] || !definitions.some(field => field.key === key && field.type !== 'hidden')) continue
    errors[key] = `${index === undefined ? '' : `${Number(index) + 1}번째 항목: `}서버가 이 값을 받지 않았습니다. (${message})`
  }
  return errors
}
