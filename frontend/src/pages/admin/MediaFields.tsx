import type { Media } from '../../lib/types'
import type { Field } from './content'
import { Uploader } from './Uploader'

/** The picture itself identifies an image; text is only a short name for assistive technology. */
export const mediaName = (item: Media) => `${item.altText || '이미지'} #${item.id}${item.width ? ` (${item.width}×${item.height})` : ''}`
const fallbackImages: Record<string, { src: string; text: string }> = {
  photoId: { src: '/images/member-placeholder.svg', text: '등록한 사진이 없어 기본 이미지가 표시됩니다.' },
  heroImageId: { src: '/images/lab-hero.svg', text: '등록한 이미지가 없어 기본 이미지가 표시됩니다.' },
}
type Props = {
  field: Field; value: string; images: Media[]; add: (media: Media) => void; set: (value: string | null) => void
  onPending: (count: number) => void; error?: string; errorId: string
  /** The first image in the news text, which the public site uses when no cover is uploaded. */
  automatic?: string
}
export function MediaField({ field, value, images, add, set, onPending, error, errorId, automatic }: Props) {
  const current = images.find(item => item.id === value); const auto = value ? undefined : images.find(item => item.id === automatic); const fallback = fallbackImages[field.key]
  const shown = current?.url || auto?.url || (value ? undefined : fallback?.src)
  const text = value ? current ? '현재 이미지입니다. 새로 올리면 바뀝니다.' : `현재 이미지 #${value}을(를) 표시할 수 없습니다.` : automatic ? '본문의 첫 번째 이미지가 목록의 대표 이미지로 자동 사용됩니다. 다른 이미지를 올리면 그 이미지가 우선합니다.' : fallback?.text || '등록한 이미지가 없습니다.'
  return <fieldset className="option-picker" tabIndex={-1} data-invalid={!!error || undefined} aria-describedby={error ? errorId : undefined}><legend>{field.label}</legend>
    <div className="media-current">{shown && <img className="field-image" src={shown} alt={value ? '선택한 이미지 미리보기' : auto ? '자동 대표 이미지 미리보기' : '기본 이미지 미리보기'} />}
      <div><p className="muted">{text}</p><div className="row-actions"><Uploader label={`${field.label} 올리기`} onPending={onPending} onUploaded={media => { add(media); set(media.id) }} />
        {value && <button type="button" className="button secondary" aria-label={`${field.label} 선택 해제`} onClick={() => set(null)}>선택 해제</button>}</div></div></div></fieldset>
}
