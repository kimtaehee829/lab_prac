import { expect, it } from 'vitest'
import { ApiError } from './api'
import { errorText } from './messages'

it.each([
  [413, 'IMAGE_PIXEL_LIMIT', '2,500만 화소'],
  [413, 'UPLOAD_TOO_LARGE', '5 MiB'],
  [503, 'IMAGE_PROCESSING_BUSY', '다른 이미지를 처리'],
  [503, 'WRITE_RETRY_REQUIRED', '다시 저장'],
])('explains %i %s to administrators in Korean', (status, code, text) => {
  expect(errorText(new ApiError(status, code, 'English server message'))).toContain(text)
})
