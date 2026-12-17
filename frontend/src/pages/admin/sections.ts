import { rolesKo, type Role } from '../../lib/types'
import { names, type Kind, type Row } from './content'

export type OrderKind = Exclude<Kind, 'news'>
export const idsOf = (rows: Row[]) => rows.map(row => row.id)

type Section = { key: string; title: string; holds: (row: Row) => boolean }
const statuses = { CURRENT: '현재 구성원', ALUMNI: '졸업생' }
/** Members are ordered only inside their own role and membership, in the order the People page shows roles. The member list uses the same groups. */
const sectionsOf: Record<OrderKind, Section[]> = {
  members: (Object.keys(rolesKo) as Role[]).flatMap(role => Object.entries(statuses).map(([status, text]) => ({ key: `${role}-${status}`, title: `${rolesKo[role]} · ${text}`, holds: (row: Row) => row.role === role && row.membershipStatus === status }))),
  themes: [{ key: 'all', title: names.themes, holds: () => true }],
}
/** Splits without losing anything: an item that fits no section stays in a last one, because the server needs every item. */
export function split(kind: OrderKind, rows: Row[]) {
  const sections = sectionsOf[kind].map(section => ({ ...section, ids: idsOf(rows.filter(section.holds)) }))
  const rest = idsOf(rows.filter(row => !sectionsOf[kind].some(section => section.holds(row))))
  return [...sections, { key: 'rest', title: '기타', ids: rest }].filter(section => section.ids.length)
}
