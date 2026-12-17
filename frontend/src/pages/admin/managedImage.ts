import type { Editor } from '@tiptap/react'
import Image from '@tiptap/extension-image'
import { Plugin, PluginKey, TextSelection } from '@tiptap/pm/state'
import { Decoration, DecorationSet } from '@tiptap/pm/view'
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
  }),
  parseHTML: () => [{ tag: 'img[data-media-id]', getAttrs: element => known.find(idOf(element)) ? null : false }],
  // The library would otherwise turn typed ![text](address) into an image and offer a command for any address.
  addInputRules: () => [], addCommands: () => ({}),
  addProseMirrorPlugins: () => [placesPlugin()],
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
