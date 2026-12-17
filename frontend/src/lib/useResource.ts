import { useCallback, useEffect, useState } from 'react'
import { api, ApiError, onSession } from './api'
import type { Page } from './types'

export type Resource<T> = { data?: T; error?: Error; loading: boolean; reload: () => void }
type Result<T> = { path: string; revision: number; data?: T; error?: Error }

/** Data always belongs to the current path: another path's result is never returned. `null` loads nothing. */
export function useLoaded<T>(path: string | null, load: (path: string) => Promise<T>): Resource<T> {
  const [result, setResult] = useState<Result<T>>(); const [revision, setRevision] = useState(0)
  const reload = useCallback(() => setRevision(n => n + 1), [])
  useEffect(() => {
    if (path === null) return
    let active = true
    load(path).then(
      data => { if (active) setResult({ path, revision, data }) },
      (error: Error) => { if (active) setResult(previous => ({ path, revision, error, data: previous?.path === path ? previous.data : undefined })) },
    )
    return () => { active = false }
  }, [path, revision, load])
  const current = result?.path === path ? result : undefined
  const settled = current?.revision === revision
  const error = settled ? current?.error : undefined
  const unauthorized = error instanceof ApiError && error.status === 401
  useEffect(() => unauthorized ? onSession(event => { if (event === 'restored') reload() }) : undefined, [unauthorized, reload])
  return { data: current?.data, error, loading: path !== null && !settled, reload }
}
const loadOne = <T,>(path: string) => api<T>(path)
export async function loadAll<T extends { id: string }>(path: string): Promise<T[]> {
  const found = new Map<string, T>()
  for (let page = 0, total = 1; page < total; page++) {
    const result = await api<Page<T>>(`${path}${path.includes('?') ? '&' : '?'}size=50&page=${page}`)
    result.items.forEach(item => found.set(item.id, item)); total = result.totalPages
  }
  return [...found.values()]
}
export const useResource = <T,>(path: string | null) => useLoaded<T>(path, loadOne)
/** Every page of an admin list, for pickers that must be able to reach any item. */
export const useAll = <T extends { id: string }>(path: string | null) => useLoaded<T[]>(path, loadAll)

/** After deletions the requested page may no longer exist: move to the last one that does. */
export function usePageInRange(page: number, totalPages: number | undefined, change: (page: number) => void) {
  const last = totalPages === undefined ? page : Math.max(0, totalPages - 1)
  useEffect(() => { if (page > last) change(last) }, [page, last, change])
}
export const pageNumber = (value: string | null) => value && /^\d{1,6}$/.test(value) ? Number(value) : 0
