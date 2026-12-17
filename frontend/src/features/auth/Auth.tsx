import { createContext, useContext, useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { Link, Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { api, ApiError, json } from '../../lib/api'
import type { Admin } from '../../lib/types'
type AuthState = { user?: Admin; loading: boolean; error?: Error; refresh: () => Promise<void>; setUser: (user?: Admin) => void }
const AuthContext = createContext<AuthState | null>(null)
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<Admin>(); const [loading, setLoading] = useState(true); const [error, setError] = useState<Error>()
  async function refresh() { setLoading(true); setError(undefined); try { setUser(await api<Admin>('/auth/me')) } catch (e) { if (e instanceof ApiError && e.status === 401) setUser(undefined); else setError(e as Error) } finally { setLoading(false) } }
  useEffect(() => { void refresh() }, [])
  return <AuthContext.Provider value={{ user, loading, error, refresh, setUser }}>{children}</AuthContext.Provider>
}
export function useAuth() { const value = useContext(AuthContext); if (!value) throw new Error('AuthProvider is missing'); return value }
export function AdminGuard() {
  const auth = useAuth(); const location = useLocation()
  if (auth.loading) return <p className="load-state" role="status">로그인 상태 확인 중…</p>
  if (auth.error) return <div className="container page notice" role="alert">서버 연결을 확인해 주세요. <button onClick={() => void auth.refresh()}>다시 시도</button></div>
  if (!auth.user) return <Navigate to="/admin/login" replace />
  if (auth.user.requiresPasswordChange && location.pathname !== '/admin/change-password') return <Navigate to="/admin/change-password" replace />
  return <Outlet />
}
export function Login() {
  const auth = useAuth(); const navigate = useNavigate(); const location = useLocation(); const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  useEffect(() => { document.documentElement.lang = 'ko'; document.title = '관리자 로그인 · HnV' }, [])
  async function submit(event: FormEvent<HTMLFormElement>) { event.preventDefault(); setBusy(true); setError(''); const form = new FormData(event.currentTarget); try { const user = await api<Admin>('/auth/login', json('POST', { loginId: form.get('loginId'), password: form.get('password') })); auth.setUser(user); navigate(user.requiresPasswordChange ? '/admin/change-password' : '/admin', { replace: true }) } catch (e) { setError(e instanceof ApiError ? e.message : '서버에 연결하지 못했습니다.') } finally { setBusy(false) } }
  if (auth.user && !auth.loading) return <Navigate to={auth.user.requiresPasswordChange ? '/admin/change-password' : '/admin'} replace />
  return <main className="auth-page"><Link className="brand" to="/">HnV<span>Lab</span></Link><form className="auth-card" onSubmit={submit}><p className="eyebrow">ADMINISTRATION</p><h1>관리자 로그인</h1><p className="muted">발급받은 ID와 비밀번호로 로그인해 주세요.</p>{location.search.includes('changed=1') && <p className="success" role="status">비밀번호를 변경했습니다. 새 비밀번호로 로그인해 주세요.</p>}<label>아이디<input name="loginId" autoComplete="username" required minLength={4} maxLength={32} autoCapitalize="none" spellCheck={false} /></label><label>비밀번호<input name="password" type="password" autoComplete="current-password" required maxLength={64} /></label>{error && <p className="error" role="alert">{error}</p>}<button className="button" disabled={busy}>{busy ? '로그인 중…' : '로그인'}</button><Link className="muted" to="/">공개 사이트로 돌아가기 ↗</Link></form></main>
}
export function PasswordChange() {
  const auth = useAuth(); const navigate = useNavigate(); const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  async function submit(event: FormEvent<HTMLFormElement>) { event.preventDefault(); const form = new FormData(event.currentTarget); const password = String(form.get('newPassword')); setError(''); if (password !== form.get('confirmPassword')) { setError('새 비밀번호 확인이 일치하지 않습니다.'); return } if (new TextEncoder().encode(password).length > 72) { setError('새 비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.'); return } setBusy(true); try { await api('/auth/password', json('PUT', { currentPassword: form.get('currentPassword'), newPassword: password })); auth.setUser(undefined); navigate('/admin/login?changed=1', { replace: true }) } catch (e) { setError(e instanceof ApiError ? e.message : '변경하지 못했습니다. 입력을 확인하고 다시 시도해 주세요.') } finally { setBusy(false) } }
  return <section className="admin-section narrow"><p className="eyebrow">ACCOUNT SECURITY</p><h1>비밀번호 변경</h1><p>{auth.user?.requiresPasswordChange ? '최초 로그인 후 변경을 완료해야 관리 기능을 사용할 수 있습니다.' : '변경 후에는 모든 로그인 세션이 종료됩니다.'}</p><form className="editor-form" onSubmit={submit}><label>현재 비밀번호<input name="currentPassword" type="password" autoComplete="current-password" required /></label><label>새 비밀번호<input name="newPassword" type="password" autoComplete="new-password" required minLength={8} maxLength={64} /><small>8~64자, UTF-8 기준 72바이트 이하. 현재 비밀번호는 사용할 수 없습니다.</small></label><label>새 비밀번호 확인<input name="confirmPassword" type="password" autoComplete="new-password" required minLength={8} maxLength={64} /></label>{error && <p className="error" role="alert">{error}</p>}<button className="button" disabled={busy}>{busy ? '변경 중…' : '변경하고 다시 로그인'}</button></form></section>
}
