import type { Editor } from '@tiptap/react'
import Image from '@tiptap/extension-image'
import { NodeSelection, Plugin, PluginKey, TextSelection } from '@tiptap/pm/state'
import type { Node } from '@tiptap/pm/model'
import { Decoration, DecorationSet, type NodeView } from '@tiptap/pm/view'
import { IMAGE_WIDTH, imageWidth } from '../../lib/richText'
import type { Media } from '../../lib/types'

/** Uploaded images that may appear in one editor. */
export class KnownMedia {
  private items = new Map<string, Media>()
  constructor(media: Media[]) { this.learn(media) }
  learn(media: Media[]) { for (const item of media) this.items.set(item.id, item) }
  find(id: string | null) { return id ? this.items.get(id) : undefined }
}

/** Positions reserved for images that are still being sent, keyed by upload batch. */
type Places = ReadonlyMap<number, number>
type Change = { add?: [number, number]; inserted?: number; keep?: number[] }
const placesKey = new PluginKey<Places>('imagePlaces')
const placesPlugin = () => new Plugin<Places>({
  key: placesKey,
  state: {
    init: () => new Map(),
    apply(tr, places) {
      const change = tr.getMeta(placesKey) as Change | undefined
      if (!change && !tr.docChanged) return places
      const next = new Map<number, number>()
      for (const [id, position] of places) {
        if (change?.keep && !change.keep.includes(id)) continue
        // Text typed at the reserved spot goes after the image; further images of the same batch go after the first.
        next.set(id, tr.mapping.map(position, change?.inserted === id ? 1 : -1))
      }
      if (change?.add) next.set(...change.add)
      return next
    },
  },
  props: {
    decorations: state => DecorationSet.create(state.doc, [...placesKey.getState(state)!].map(([id, position]) => Decoration.widget(position, () => {
      const marker = document.createElement('span'); marker.className = 'image-place'; marker.textContent = '이미지 자리'; marker.contentEditable = 'false'; return marker
    }, { key: 'place-' + id }))),
  },
})

/** Gives the image at `position` a width, or its own size with `null`. One call is one step to undo; the image stays selected. */
export function setImageWidth(editor: Editor, position: number, width: number | null) {
  const { doc, tr } = editor.state; const node = position <= doc.content.size ? doc.nodeAt(position) : null
  if (node?.type.name !== 'image' || node.attrs.width === width) return
  tr.setNodeAttribute(position, 'width', width)
  editor.view.dispatch(tr.setSelection(NodeSelection.create(tr.doc, position)))
}
/** The image with a handle in each corner, so one is in view even when the image is taller than the editor. Dragging only previews; the width is stored once, on release. */
function resizableImage(node: Node, editor: Editor, getPos: () => number | undefined): NodeView {
  const dom = document.createElement('span'); dom.className = 'image-box'; const image = document.createElement('img'); dom.append(image)
  const show = ({ attrs }: Node) => { for (const [name, value] of [['data-media-id', attrs.mediaId], ['src', attrs.src], ['alt', attrs.alt], ['width', attrs.width]]) if (value === null) image.removeAttribute(name); else if (image.getAttribute(name) !== String(value)) image.setAttribute(name, value) }
  show(node); let dragging = false
  for (const corner of ['top left', 'top right', 'bottom left', 'bottom right']) {
    const side = corner.endsWith('left') ? -1 : 1
    const handle = document.createElement('span'); handle.className = 'image-handle ' + corner; handle.setAttribute('aria-hidden', 'true'); dom.append(handle)
    let from = 0; let start = 0; let width = 0; let reach = 1; let room = 0
    handle.addEventListener('mousedown', event => event.preventDefault())
    handle.addEventListener('pointerdown', event => {
      if (!editor.isEditable || event.button) return
      const line = dom.parentElement!
      // A centred image grows on both sides, so the edge keeps up with the pointer only at twice the distance.
      dragging = true; from = event.clientX; start = width = Math.round(image.getBoundingClientRect().width); reach = getComputedStyle(line).textAlign === 'center' ? 2 : 1
      room = Math.max(IMAGE_WIDTH.min, Math.min(IMAGE_WIDTH.max, line.clientWidth || IMAGE_WIDTH.max)); handle.setPointerCapture?.(event.pointerId)
    })
    handle.addEventListener('pointermove', event => {
      if (!dragging) return
      width = Math.round(Math.max(IMAGE_WIDTH.min, Math.min(room, start + (event.clientX - from) * side * reach))); image.style.width = width + 'px'
    })
    const end = (store: boolean) => { if (!dragging) return; dragging = false; image.style.width = ''; const position = getPos(); if (store && width !== start && position !== undefined) setImageWidth(editor, position, width) }
    handle.addEventListener('pointerup', () => end(true)); handle.addEventListener('pointercancel', () => end(false))
  }
  dom.addEventListener('dragstart', event => { if (dragging) { event.preventDefault(); event.stopPropagation() } })
  return { dom, update: next => { if (next.type !== node.type) return false; show(next); return true }, stopEvent: event => dragging || (event.target as Element).classList?.contains('image-handle') }
}

const idOf = (element: HTMLElement) => element.getAttribute('data-media-id')
/**
 * An image node that can only show a known upload. HTML from storage, paste or drop is matched by ID and takes the
 * address from the upload itself, so remote, base64 and unknown images never enter the document.
 */
export const managedImage = (known: KnownMedia) => Image.extend({
  // Attributes read from the element win over a rule's own, so each one is looked up here and never copied from `src`.
  addAttributes: () => ({
    mediaId: { default: null, parseHTML: element => idOf(element), renderHTML: attributes => ({ 'data-media-id': attributes.mediaId }) },
    src: { default: null, parseHTML: element => known.find(idOf(element))?.url ?? null },
    alt: { default: '', parseHTML: element => (element.getAttribute('alt') || known.find(idOf(element))?.altText || '').slice(0, 300) },
    width: { default: null, parseHTML: element => imageWidth(element.getAttribute('width')) },
  }),
  parseHTML: () => [{ tag: 'img[data-media-id]', getAttrs: element => known.find(idOf(element)) ? null : false }],
  // The library would otherwise turn typed ![text](address) into an image and offer a command for any address.
  addInputRules: () => [], addCommands: () => ({}),
  addProseMirrorPlugins: () => [placesPlugin()],
  addNodeView: () => ({ node, editor, getPos }) => resizableImage(node, editor, getPos),
}).configure({ inline: true, allowBase64: false })

let lastPlace = 0
/** Remembers the caret, or the end of the selection so that no selected text is replaced. */
export function reservePlace(editor: Editor): number {
  const { selection, doc, tr } = editor.state; const { $to } = selection
  const position = $to.parent.inlineContent ? selection.to : TextSelection.near(doc.resolve(selection.to), -1).to
  editor.view.dispatch(tr.setMeta(placesKey, { add: [++lastPlace, position] } satisfies Change)); return lastPlace
}
export function keepPlaces(editor: Editor, keep: number[]) {
  // Editors without images (themes) have no places at all.
  if ([...placesKey.getState(editor.state)?.keys() ?? []].some(id => !keep.includes(id))) editor.view.dispatch(editor.state.tr.setMeta(placesKey, { keep } satisfies Change))
}
export function insertManagedImage(editor: Editor, item: Media, place: number) {
  if (editor.isDestroyed) return
  const { state } = editor; const position = placesKey.getState(state)!.get(place) ?? state.selection.to
  const image = state.schema.nodes.image.create({ mediaId: item.id, src: item.url, alt: item.altText || '' })
  editor.view.dispatch(state.tr.insert(position, image).setMeta(placesKey, { inserted: place } satisfies Change))
}
