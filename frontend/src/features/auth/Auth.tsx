import { createContext, useCallback, useContext, useEffect, useMemo, useState, type FormEvent, type ReactNode } from 'react'
import { Link, Navigate, Outlet, useLocation } from 'react-router-dom'
import { Modal } from '../../components/ui'
import { api, ApiError, json, onSession, sessionChanged } from '../../lib/api'
import { errorText } from '../../lib/messages'
import type { Admin } from '../../lib/types'
import { hasUnsaved } from '../../lib/unsaved'

type Interruption = 'expired' | 'password'
type AuthState = {
  user?: Admin; loading: boolean; error?: Error
  /** The session can no longer be used, but the current screen and its input are kept. */
  interruption?: Interruption; passwordChanged: boolean
  refresh: () => void; signIn: (user: Admin) => void; signOut: (passwordChanged?: boolean) => void
  dismiss: () => void; forcePasswordChange: () => void
}
const AuthContext = createContext<AuthState | null>(null)
export function useAuth() { const value = useContext(AuthContext); if (!value) throw new Error('AuthProvider is missing'); return value }

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<Admin>(); const [loading, setLoading] = useState(true); const [error, setError] = useState<Error>()
  const [interruption, setInterruption] = useState<Interruption>(); const [passwordChanged, setPasswordChanged] = useState(false)
  const check = useCallback(() => api<Admin>('/auth/me').then(
    found => { setUser(found); setError(undefined) },
    (reason: Error) => { if (reason instanceof ApiError && reason.status === 401) { setUser(undefined); setError(undefined) } else setError(reason) },
  ).finally(() => setLoading(false)), [])
  useEffect(() => { void check() }, [check])
  const forcePasswordChange = useCallback(() => { setUser(current => current && { ...current, requiresPasswordChange: true }); setInterruption(undefined) }, [])
  useEffect(() => onSession(event => {
    if (event === 'expired') setInterruption('expired')
    else if (event === 'password') { if (hasUnsaved()) setInterruption('password'); else forcePasswordChange() }
  }), [forcePasswordChange])
  const value = useMemo<AuthState>(() => ({
    user, loading, error, interruption, passwordChanged, forcePasswordChange,
    refresh: () => { setLoading(true); setError(undefined); void check() },
    signIn: next => {
      setPasswordChanged(false)
      // Redirecting now would discard the open form, so explain the required change first.
      if (next.requiresPasswordChange && hasUnsaved()) { sessionChanged(false); setInterruption('password'); return }
      setUser(next); setInterruption(undefined); sessionChanged(!next.requiresPasswordChange)
    },
    signOut: (changed = false) => { sessionChanged(false); setUser(undefined); setInterruption(undefined); setPasswordChanged(changed) },
    dismiss: () => setInterruption(undefined),
  }), [user, loading, error, interruption, passwordChanged, forcePasswordChange, check])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function AdminGuard() {
  const auth = useAuth(); const location = useLocation()
  if (auth.loading) return <p className="load-state" role="status">로그인 상태 확인 중…</p>
  if (auth.error) return <div className="container page notice" role="alert">서버 연결을 확인해 주세요. <button type="button" className="button secondary" onClick={auth.refresh}>다시 시도</button></div>
  if (!auth.user) return <Navigate to="/admin/login" replace />
  if (auth.user.requiresPasswordChange && location.pathname !== '/admin/change-password') return <Navigate to="/admin/change-password" replace />
  return <><Outlet />{auth.interruption && <SessionDialog key={auth.interruption} reason={auth.interruption} />}</>
}

function SessionDialog({ reason }: { reason: Interruption }) {
  const auth = useAuth()
  if (reason === 'password') return <Modal title="비밀번호 변경이 필요합니다" onClose={auth.dismiss}>
    <p>변경을 마쳐야 저장할 수 있습니다. 이동하면 저장하지 않은 입력이 사라지므로 필요한 내용을 먼저 복사해 주세요.</p>
    <div className="form-actions"><button type="button" className="button secondary" onClick={auth.dismiss}>돌아가서 복사하기</button><button type="button" className="button" onClick={auth.forcePasswordChange}>비밀번호 변경으로 이동</button></div>
  </Modal>
  return <Modal title="로그인이 만료되었습니다" onClose={auth.dismiss}>
    <p>이 화면과 입력한 내용은 그대로 있습니다. 다시 로그인한 뒤 이어서 작업해 주세요.</p>
    <LoginForm />
    <div className="form-actions"><button type="button" className="button secondary" onClick={auth.dismiss}>닫고 내용 확인</button><button type="button" className="button secondary" onClick={() => auth.signOut()}>{hasUnsaved() ? '입력을 버리고 로그인 화면으로' : '로그인 화면으로'}</button></div>
  </Modal>
}

function LoginForm() {
  const auth = useAuth(); const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const form = new FormData(event.currentTarget); setBusy(true); setError('')
    try { auth.signIn(await api<Admin>('/auth/login', json('POST', { loginId: form.get('loginId'), password: form.get('password') }))) }
    catch (e) { setError(errorText(e)) } finally { setBusy(false) }
  }
  return <form className="login-form" onSubmit={event => void submit(event)}>
    <label>아이디<input name="loginId" autoComplete="username" required minLength={4} maxLength={32} autoCapitalize="none" spellCheck={false} /></label>
    <label>비밀번호<input name="password" type="password" autoComplete="current-password" required maxLength={64} /></label>
    {error && <p className="error" role="alert">{error}</p>}
    <button className="button" disabled={busy}>{busy ? '로그인 중…' : '로그인'}</button>
  </form>
}

export function Login() {
  const auth = useAuth()
  useEffect(() => { document.documentElement.lang = 'ko'; document.title = '관리자 로그인 · HnV' }, [])
  if (auth.user && !auth.loading && !auth.interruption) return <Navigate to={auth.user.requiresPasswordChange ? '/admin/change-password' : '/admin'} replace />
  return <main className="auth-page"><Link className="brand" to="/">HnV<span>Lab</span></Link><div className="auth-card">
    <p className="eyebrow">ADMINISTRATION</p><h1>관리자 로그인</h1><p className="muted">발급받은 ID와 비밀번호로 로그인해 주세요.</p>
    {auth.passwordChanged && <p className="success" role="status">비밀번호를 변경했습니다. 새 비밀번호로 로그인해 주세요.</p>}
    <LoginForm /><Link className="muted" to="/">공개 사이트로 돌아가기 ↗</Link>
  </div></main>
}

export function PasswordChange() {
  const auth = useAuth(); const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const form = new FormData(event.currentTarget); const password = String(form.get('newPassword')); setError('')
    if (password !== form.get('confirmPassword')) { setError('새 비밀번호 확인이 일치하지 않습니다.'); return }
    if (password === form.get('currentPassword')) { setError('새 비밀번호는 현재 비밀번호와 달라야 합니다.'); return }
    if (new TextEncoder().encode(password).length > 72) { setError('새 비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.'); return }
    setBusy(true)
    // The guard moves to the login page; the notice lives in state, not in a URL that a redirect could drop.
    try { await api('/auth/password', json('PUT', { currentPassword: form.get('currentPassword'), newPassword: password })); auth.signOut(true) }
    catch (e) { setError(errorText(e)); setBusy(false) }
  }
  return <section className="admin-section narrow"><p className="eyebrow">ACCOUNT SECURITY</p><h1>비밀번호 변경</h1>
    <p>{auth.user?.requiresPasswordChange ? '최초 로그인 후 변경을 완료해야 관리 기능을 사용할 수 있습니다.' : '변경 후에는 모든 로그인 세션이 종료됩니다.'}</p>
    <form className="editor-form" onSubmit={event => void submit(event)}>
      <label>현재 비밀번호<input name="currentPassword" type="password" autoComplete="current-password" required /></label>
      <label>새 비밀번호<input name="newPassword" type="password" autoComplete="new-password" required minLength={8} maxLength={64} aria-describedby="password-rule" /></label>
      <small id="password-rule">8~64자, UTF-8 기준 72바이트 이하. 현재 비밀번호는 사용할 수 없습니다.</small>
      <label>새 비밀번호 확인<input name="confirmPassword" type="password" autoComplete="new-password" required minLength={8} maxLength={64} /></label>
      {error && <p className="error" role="alert">{error}</p>}
      <button className="button" disabled={busy}>{busy ? '변경 중…' : '변경하고 다시 로그인'}</button>
    </form></section>
}
