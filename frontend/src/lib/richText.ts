import createDOMPurify from 'dompurify'
import { micromark } from 'micromark'
import type { Media } from './types'

/** The same formatting the server accepts. Anything else is removed, keeping its text where that is safe. */
const TAGS = ['p', 'br', 'strong', 'b', 'em', 'i', 's', 'strike', 'u', 'h2', 'h3', 'ul', 'ol', 'li', 'blockquote', 'a']
/** Marks an image inside rich text with the ID of the managed upload it shows. */
const IMAGE_ID = 'data-media-id'
/** Widths an image may be given, in pixels. The page still limits it to the space there is. */
export const IMAGE_WIDTH = { min: 80, max: 1600 }
export const imageWidth = (value: string | null) => { const width = /^\d{2,4}$/.test(value || '') ? Number(value) : 0; return width >= IMAGE_WIDTH.min && width <= IMAGE_WIDTH.max ? width : null }
const ALIGNMENTS = ['left', 'center', 'right']
export const isSafeLink = (href: string) => /^(https?:\/\/|mailto:)[^\s]+$/i.test(href)

// A private instance, so the hook below never affects another user of the library.
const purifier = createDOMPurify(window)
purifier.addHook('afterSanitizeAttributes', node => {
  if (node.hasAttribute('style')) {
    const align = (node as HTMLElement).style.textAlign
    if (ALIGNMENTS.includes(align)) node.setAttribute('style', `text-align: ${align}`); else node.removeAttribute('style')
  }
  if (node.tagName !== 'A') return
  const href = node.getAttribute('href') || ''
  if (!isSafeLink(href)) node.removeAttribute('href')
  else if (/^http/i.test(href)) { node.setAttribute('target', '_blank'); node.setAttribute('rel', 'noopener noreferrer') }
})
const limits = { ALLOW_DATA_ATTR: false, ALLOW_ARIA_ATTR: false }
/**
 * `media` lists the managed images that came with this content from the API. An image is kept only when its ID is in
 * that list, and its address always comes from the list, never from the HTML. Without a list no image is allowed.
 */
export function sanitizeHtml(html: string, media: Media[] = []): string {
  if (!media.length) return purifier.sanitize(html, { ...limits, ALLOWED_TAGS: TAGS, ALLOWED_ATTR: ['href', 'style'] })
  const { body } = parse(purifier.sanitize(html, { ...limits, ALLOWED_TAGS: [...TAGS, 'img'], ALLOWED_ATTR: ['href', 'style', 'src', 'alt', 'width', IMAGE_ID] }))
  body.querySelectorAll(`[src], [alt], [width], [${IMAGE_ID}]`).forEach(item => { if (item.tagName !== 'IMG') for (const name of ['src', 'alt', 'width', IMAGE_ID]) item.removeAttribute(name) })
  body.querySelectorAll('img').forEach(item => {
    const known = media.find(other => other.id === item.getAttribute(IMAGE_ID))
    if (!known) { item.remove(); return }
    const alt = item.getAttribute('alt') || known.altText || ''; const width = imageWidth(item.getAttribute('width'))
    for (const { name } of [...item.attributes]) item.removeAttribute(name)
    item.setAttribute(IMAGE_ID, known.id); item.setAttribute('src', known.url); item.setAttribute('alt', alt)
    if (width) item.setAttribute('width', String(width))
  })
  return body.innerHTML
}

// DOMParser documents are inert: scripts do not run and images are not requested.
const parse = (html: string) => new DOMParser().parseFromString(html, 'text/html')
export const textOf = (html: string) => parse(html).body.textContent || ''
/** The editor stores only the address of a link, so attributes added for visitors must not look like a change. */
export function editorHtml(html: string, media: Media[] = []) {
  const { body } = parse(sanitizeHtml(html, media))
  body.querySelectorAll('a').forEach(link => { link.removeAttribute('target'); link.removeAttribute('rel') })
  return body.innerHTML
}
/** Managed images in document order, each once. */
export const imageIdsIn = (html: string) => [...new Set([...parse(html).querySelectorAll(`img[${IMAGE_ID}]`)].map(item => item.getAttribute(IMAGE_ID)!).filter(Boolean))]
export const isBlankHtml = (html: unknown) => typeof html !== 'string' || (!textOf(html).trim() && !imageIdsIn(html).length)
/** Adds images that were attached before images could be placed inside the text, so they can be edited in place. */
export function withAttachments(html: string, ids: string[], media: Media[]) {
  const inside = imageIdsIn(html); const { body } = parse(html)
  for (const id of ids) {
    const item = media.find(other => other.id === id)
    if (!item || inside.includes(id)) continue
    const image = body.ownerDocument.createElement('img'); image.setAttribute(IMAGE_ID, id); image.setAttribute('src', item.url); image.setAttribute('alt', item.altText || '')
    const line = body.ownerDocument.createElement('p'); line.append(image); body.append(line)
  }
  return body.innerHTML
}
/** Public article HTML: every image gets a description from its context, and a stored credit stays visible. */
export function articleHtml(html: string, media: Media[], title: string) {
  const { body } = parse(sanitizeHtml(html, media))
  body.querySelectorAll('img').forEach((item, index) => {
    if (!item.getAttribute('alt')) item.setAttribute('alt', `${title}, image ${index + 1}`)
    const credit = media.find(other => other.id === item.getAttribute(IMAGE_ID))?.sourceCredit
    if (credit) { const note = body.ownerDocument.createElement('small'); note.className = 'image-credit'; note.textContent = credit; item.after(note) }
  })
  return body.innerHTML
}

/** Markdown that rich text cannot hold exactly: code, rules, images, raw HTML and deep or top-level headings. */
export function losesFormatting(markdown: string) {
  return !!parse(micromark(markdown)).querySelector('code, hr, img, h1, h4, h5, h6') || /<\/?[a-z!]/i.test(markdown)
}
/** Converts stored Markdown for the editor. Unsupported formatting becomes visible text or a link, never nothing. */
export function markdownToHtml(markdown: string): string {
  const document = parse(micromark(markdown)); const { body } = document
  const rename = (element: Element, name: string) => { const next = document.createElement(name); next.append(...element.childNodes); element.replaceWith(next) }
  body.querySelectorAll('h1').forEach(item => rename(item, 'h2'))
  body.querySelectorAll('h4, h5, h6').forEach(item => rename(item, 'h3'))
  body.querySelectorAll('hr').forEach(item => { const line = document.createElement('p'); line.textContent = '———'; item.replaceWith(line) })
  body.querySelectorAll('pre').forEach(item => {
    const block = document.createElement('p')
    // Spaces would collapse in a paragraph, so indentation is kept with no-break spaces.
    const lines = (item.textContent || '').replace(/\n$/, '').split('\n').map(line => line.replace(/^[ \t]+/, space => '\u00a0'.repeat(space.replaceAll('\t', '    ').length)))
    lines.forEach((line, index) => { if (index) block.append(document.createElement('br')); block.append(line) })
    item.replaceWith(block)
  })
  body.querySelectorAll('img').forEach(item => {
    const url = item.getAttribute('src') || ''; const text = item.getAttribute('alt') || url
    if (!isSafeLink(url) || item.closest('a')) { item.replaceWith(text); return }
    const link = document.createElement('a'); link.setAttribute('href', url); link.textContent = text; item.replaceWith(link)
  })
  return sanitizeHtml(body.innerHTML).trim()
}
