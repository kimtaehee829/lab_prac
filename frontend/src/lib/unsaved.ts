import { useCallback, useEffect, useId } from 'react'
// One registry because a router supports a single active blocker while a page may hold several forms.
const unsaved = new Set<string>()
export const hasUnsaved = () => unsaved.size > 0
/** Registers a form while it has unsaved input. The returned function releases it before an intentional move. */
export function useUnsaved(dirty: boolean) {
  const id = useId()
  useEffect(() => { if (!dirty) return; unsaved.add(id); return () => { unsaved.delete(id) } }, [dirty, id])
  return useCallback(() => { unsaved.delete(id) }, [id])
}
