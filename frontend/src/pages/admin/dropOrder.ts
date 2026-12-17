/**
 * The order shown when a row is released. `move` from @dnd-kit/helpers ignores a release outside every row (below the
 * list or over another group) although the row has already moved on screen, so the position of the row itself is used.
 */
export function dropOrder(ids: string[], source: { id: unknown; index: number }): string[] {
  const from = ids.indexOf(String(source.id))
  if (from < 0 || source.index === from || source.index < 0 || source.index >= ids.length) return ids
  const next = [...ids]; next.splice(from, 1); next.splice(source.index, 0, ids[from]); return next
}
