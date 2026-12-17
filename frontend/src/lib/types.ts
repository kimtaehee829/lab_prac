export type Page<T> = { items: T[]; page: number; size: number; totalElements: number; totalPages: number }
export type Media = { id: string; url: string; altText: string; sourceCredit?: string; width: number; height: number; sizeBytes?: number; contentType?: string; version: number; inUse?: boolean }
/** A document offered for download. `downloadUrl` differs between the administrator and public responses. */
export type Attachment = { id: string; fileName: string; sizeBytes: number; contentType?: string; downloadUrl: string; version?: number }
export type Status = 'DRAFT' | 'PUBLISHED' | 'HIDDEN'
export type Role = 'PROFESSOR' | 'POSTDOC' | 'PHD' | 'MS' | 'INTEGRATED' | 'UNDERGRADUATE'
export type Member = { id: string; nameKo: string; nameEn: string; role: Role; membershipStatus: 'CURRENT' | 'ALUMNI'; bio: string; researchKeywords?: string[]; photo?: Media | null; email?: string; links?: { websiteUrl?: string; linkedinUrl?: string; googleScholarUrl?: string }; version: number; isVisible?: boolean; showEmail?: boolean; sortOrder?: number; photoId?: string | null; websiteUrl?: string; linkedinUrl?: string; googleScholarUrl?: string }
export type Theme = { attachments?: Attachment[]; id: string; title: string; summary: string; descriptionMarkdown: string; descriptionHtml?: string | null; image?: Media | null; members?: Member[]; news?: News[]; version: number; isVisible?: boolean; sortOrder?: number; imageId?: string | null; memberIds?: string[] }
export type News = { attachments?: Attachment[]; id: string; title: string; summary: string; issueMonth: string; category: string; bodyMarkdown: string; bodyHtml?: string | null; coverImage?: Media | null; bodyImages?: Media[]; members?: Member[]; themes?: Theme[]; status?: Status; publishedAt?: string | null; version: number; coverImageId?: string | null; bodyImageIds?: string[]; memberIds?: string[]; themeIds?: string[] }
export type Site = { labName: string; affiliation: string; headline: string; introduction: string; heroImage?: Media | null; heroImageId?: string | null; heroImageAlt: string; featuredThemeIds?: string[]; featuredNewsIds?: string[]; version: number }
export type HomeData = { site: Site; themes: Theme[]; latestNewsMonth: string | null; news: News[] }
export type Admin = { id: string; loginId: string; role: string; requiresPasswordChange: boolean }
export const roles: Record<Role, string> = { PROFESSOR: 'Faculty', POSTDOC: 'Postdoctoral researchers', PHD: 'PhD students', MS: 'Master’s students', INTEGRATED: 'Integrated MS/PhD students', UNDERGRADUATE: 'Undergraduate researchers' }
export const rolesKo: Record<Role, string> = { PROFESSOR: '교수', POSTDOC: '박사후연구원', PHD: '박사과정', MS: '석사과정', INTEGRATED: '석박사통합과정', UNDERGRADUATE: '학부연구생' }
export const categories = ['RESEARCH', 'PUBLICATION', 'AWARD', 'PEOPLE', 'EVENT', 'NOTICE']
export const categoryLabels: Record<string, string> = { RESEARCH: 'Research', PUBLICATION: 'Publication', AWARD: 'Award', PEOPLE: 'People', EVENT: 'Event', NOTICE: 'Notice' }
export const categoriesKo: Record<string, string> = { RESEARCH: '연구', PUBLICATION: '논문', AWARD: '수상', PEOPLE: '구성원', EVENT: '행사', NOTICE: '공지' }
export const statusLabels: Record<string, string> = { DRAFT: '임시 저장', PUBLISHED: '공개', HIDDEN: '숨김' }
export const isMonth = (value: unknown): value is string => typeof value === 'string' && /^\d{4}-(0[1-9]|1[0-2])$/.test(value)
export const monthLabel = (month: string) => isMonth(month) ? new Intl.DateTimeFormat('en', { year: 'numeric', month: 'long', timeZone: 'UTC' }).format(new Date(month + '-01T00:00:00Z')) : month
/** Current month in Seoul, as YYYY-MM. */
export const currentMonth = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit' }).format(new Date())
