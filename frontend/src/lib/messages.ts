import { ApiError } from './api'
const byCode: Record<string, string> = {
  UNAUTHENTICATED: '로그인이 만료되었습니다. 다시 로그인해 주세요.',
  LOGIN_FAILED: '아이디 또는 비밀번호가 올바르지 않습니다.',
  RATE_LIMITED: '로그인 시도가 너무 많습니다. 15분 후 다시 시도해 주세요.',
  CSRF_INVALID: '보안 확인이 만료되었습니다. 다시 시도해 주세요.',
  FORBIDDEN: '이 작업을 할 권한이 없습니다.',
  PASSWORD_CHANGE_REQUIRED: '비밀번호를 변경해야 관리 기능을 사용할 수 있습니다.',
  CURRENT_PASSWORD_INVALID: '현재 비밀번호가 올바르지 않습니다.',
  PASSWORD_POLICY_VIOLATION: '새 비밀번호가 규칙에 맞지 않습니다. 8~64자이며 현재·초기 비밀번호와 달라야 합니다.',
  VERSION_CONFLICT: '다른 곳에서 먼저 변경된 항목입니다.',
  MEDIA_IN_USE: '사용 중인 이미지는 삭제할 수 없습니다. 연결을 먼저 해제해 주세요.',
  INVALID_STATUS_TRANSITION: '현재 상태에서는 요청한 공개 상태로 바꿀 수 없습니다.',
  VALIDATION_FAILED: '입력값을 확인해 주세요.',
  UNKNOWN_FIELD: '서버가 지원하지 않는 입력 항목이 있습니다.',
  UPLOAD_TOO_LARGE: '이미지는 5 MiB 이하여야 합니다.',
  IMAGE_PIXEL_LIMIT: '이미지가 너무 큽니다. 전체 2,500만 화소 이하로 줄여 다시 업로드해 주세요.',
  IMAGE_PROCESSING_BUSY: '다른 이미지를 처리하고 있습니다. 잠시 후 다시 업로드해 주세요.',
  WRITE_RETRY_REQUIRED: '다른 저장 작업과 겹쳐 저장되지 않았습니다. 입력 내용은 그대로 있으니 잠시 후 다시 저장해 주세요.',
  NOT_FOUND: '삭제되었거나 존재하지 않는 항목입니다.',
}
const byStatus: Record<number, string> = { 401: byCode.UNAUTHENTICATED, 403: byCode.FORBIDDEN, 404: byCode.NOT_FOUND, 409: '다른 변경과 충돌했습니다.', 413: byCode.UPLOAD_TOO_LARGE, 415: '지원하지 않는 파일 형식입니다.', 429: byCode.RATE_LIMITED }
/** Administrator-facing Korean text. Public pages never print server messages. */
export function errorText(error: unknown): string {
  if (!(error instanceof ApiError)) return '서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.'
  if (/[가-힣]/.test(error.message)) return error.message
  const text = byCode[error.code] || byStatus[error.status] || '서버가 요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.'
  return error.code === 'VALIDATION_FAILED' && error.message && error.message !== error.code ? `${text} (서버 안내: ${error.message})` : text
}
