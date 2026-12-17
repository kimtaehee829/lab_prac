import { lazy, Suspense, useState } from 'react'
import { createBrowserRouter, createRoutesFromElements, Outlet, Route, RouterProvider, useLocation } from 'react-router-dom'
import { AdminGuard, AuthProvider, Login, PasswordChange } from '../features/auth/Auth'
import { AdminLayout, AdminNotFound, ContentList, Dashboard } from '../pages/admin/AdminPages'
import { MediaManager } from '../pages/admin/MediaManager'
import { Home, MemberDetail, NewsDetail, NewsList, NotFound, People, PublicLayout, Research, ResearchDetail } from '../pages/public/PublicPages'

// The text editor and drag-and-drop libraries are loaded only by administrators.
const ContentEditor = lazy(() => import('../pages/admin/ContentEditor').then(module => ({ default: module.ContentEditor })))
const SiteEditor = lazy(() => import('../pages/admin/SiteEditor').then(module => ({ default: module.SiteEditor })))
const OrderEditor = lazy(() => import('../pages/admin/OrderEditor').then(module => ({ default: module.OrderEditor })))

/** Shown instead of a blank document when a page fails to render. */
function RenderError() {
  const korean = useLocation().pathname.startsWith('/admin')
  return <div className="container page" role="alert"><h1>{korean ? '화면을 표시하지 못했습니다' : 'Something went wrong'}</h1><p>{korean ? '새로고침해도 계속되면 개발 담당자에게 알려 주세요.' : 'Please reload the page or try again later.'}</p>
    <div className="form-actions"><button type="button" className="button" onClick={() => window.location.reload()}>{korean ? '새로고침' : 'Reload'}</button><a className="button secondary" href={korean ? '/admin' : '/'}>{korean ? '관리자 홈으로' : 'Back to home'}</a></div></div>
}
// A data router is required for useBlocker, which protects unsaved administrator input.
const routes = createRoutesFromElements(<Route errorElement={<RenderError />}>
  <Route element={<PublicLayout />}><Route errorElement={<RenderError />}>
    <Route index element={<Home />} />
    <Route path="news" element={<NewsList />} /><Route path="news/:id" element={<NewsDetail />} />
    <Route path="people" element={<People />} /><Route path="people/:id" element={<MemberDetail />} />
    <Route path="research" element={<Research />} /><Route path="research/:id" element={<ResearchDetail />} />
    <Route path="*" element={<NotFound />} />
  </Route></Route>
  <Route path="admin" element={<AuthProvider><Outlet /></AuthProvider>}>
    <Route path="login" element={<Login />} />
    <Route element={<AdminGuard />}><Route element={<AdminLayout />}><Route element={<Suspense fallback={<p className="load-state" role="status">불러오는 중…</p>}><Outlet /></Suspense>} errorElement={<RenderError />}>
      <Route index element={<Dashboard />} />
      <Route path="change-password" element={<PasswordChange />} />
      {(['news', 'members', 'themes'] as const).map(kind => <Route key={kind} path={kind}><Route index element={<ContentList key={kind} kind={kind} />} />{kind !== 'news' && <Route path="order" element={<OrderEditor key={kind} kind={kind} />} />}<Route path=":id" element={<ContentEditor key={kind} kind={kind} />} /></Route>)}
      <Route path="site" element={<SiteEditor />} /><Route path="media" element={<MediaManager />} />
      <Route path="*" element={<AdminNotFound />} />
    </Route></Route></Route>
  </Route>
</Route>)
export default function App() {
  const [router] = useState(() => createBrowserRouter(routes))
  return <RouterProvider router={router} />
}
