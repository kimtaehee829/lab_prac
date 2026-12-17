import { useEffect, useId, useMemo, useRef, useState, type KeyboardEvent, type ReactNode } from 'react'
import { createDocument, EditorContent, useEditor, useEditorState, type Editor } from '@tiptap/react'
import StarterKit from '@tiptap/starter-kit'
import TextAlign from '@tiptap/extension-text-align'
import { NodeSelection } from '@tiptap/pm/state'
import { editorHtml, IMAGE_WIDTH, imageIdsIn, imageWidth, isSafeLink, losesFormatting, markdownToHtml, textOf, withAttachments } from '../../lib/richText'
import type { Media } from '../../lib/types'
import { insertManagedImage, keepPlaces, KnownMedia, managedImage, reservePlace, setImageWidth } from './managedImage'
import { FileInput, UploadList, useUploads } from './Uploader'

// Only formatting that the server stores, so nothing disappears after saving.
const baseExtensions = [
  StarterKit.configure({
    code: false, codeBlock: false, horizontalRule: false, heading: { levels: [2, 3] },
    link: { openOnClick: false, autolink: true, defaultProtocol: 'https', isAllowedUri: url => isSafeLink(url), HTMLAttributes: { target: null, rel: null, class: null } },
  }),
  TextAlign.configure({ types: ['heading', 'paragraph'], alignments: ['left', 'center', 'right'] }),
]
/** Accepts what people usually paste: full addresses, bare domains and email addresses. */
function linkFrom(text: string): string | undefined {
  const value = text.trim()
  const href = /^[^\s@/:]+@[^\s@/]+\.[^\s@/]+$/.test(value) ? 'mailto:' + value : /^[a-z][a-z\d+.-]*:/i.test(value) && !/^[^/]+\.[^/]+:\d/.test(value) ? value : 'https://' + value
  if (!isSafeLink(href) || !URL.canParse(href)) return
  return href.startsWith('mailto:') || new URL(href).hostname.includes('.') ? href : undefined
}
const sourceOf = (value: string | null, legacy: string, ids: string[], media: Media[]) => withAttachments(editorHtml(value ?? markdownToHtml(legacy), media), ids, media)
const noImages: { ids: string[]; media: Media[] } = { ids: [], media: [] }

type Props = {
  label: string
  /** `null` means the stored Markdown has not been edited yet. */
  value: string | null; legacy: string; max?: number; disabled?: boolean
  invalid?: boolean; errorId?: string; onChange: (value: string | null) => void
  /** Present when uploaded images may be placed in the text. `ids` follows their order in the document. */
  images?: { ids: string[]; max: number; media: Media[]; add: (media: Media) => void; onChange: (ids: string[]) => void; onPending: (count: number) => void }
}
const signature = (value: string | null, ids: string[]) => JSON.stringify([value, ids])
export function RichText({ label, value, legacy, max, disabled = false, invalid = false, errorId, onChange, images }: Props) {
  const labelId = useId(); const { ids, media } = images ?? noImages; const idKey = ids.join()
  // `origin` pairs the stored value with how the editor writes it: undoing every change is not an edit.
  const origin = useRef<{ editor: Editor; value: string | null; ids: string[]; html: string }>(undefined); const emitted = useRef<string>(undefined)
  const [initial] = useState(() => sourceOf(value, legacy, ids, media)); const [known] = useState(() => new KnownMedia(media))
  const [extensions] = useState(() => images ? [...baseExtensions, managedImage(known)] : baseExtensions)
  const editor = useEditor({
    extensions, content: initial,
    editorProps: { attributes: {
      role: 'textbox', 'aria-multiline': 'true', 'aria-labelledby': labelId, class: 'prose rich-content', lang: 'en',
      ...(invalid ? { 'aria-invalid': 'true', 'data-invalid': 'true' } : {}), ...(errorId ? { 'aria-describedby': errorId } : {}),
    } },
    onUpdate: ({ editor }) => {
      const html = editor.getHTML()
      const unchanged = html === origin.current?.html ? origin.current : undefined
      const inside = unchanged?.ids ?? imageIdsIn(html); const next = unchanged ? unchanged.value : editor.getText().trim() || inside.length ? html : ''
      if (signature(next, inside) === emitted.current) return
      emitted.current = signature(next, inside); onChange(next); images?.onChange(inside)
    },
  })
  useEffect(() => {
    // StrictMode destroys the first editor and creates another, which then runs this effect itself.
    known.learn(media); const ids = idKey ? idKey.split(',') : []
    if (editor.isDestroyed || (emitted.current === signature(value, ids) && origin.current?.editor === editor)) return
    // Saved or replaced from outside. Equal content keeps the cursor and the undo history.
    const source = sourceOf(value, legacy, ids, media)
    if (!createDocument(source, editor.schema).eq(editor.state.doc)) editor.commands.setContent(source, { emitUpdate: false })
    origin.current = { editor, value, ids, html: editor.getHTML() }; emitted.current = signature(value, ids)
  }, [editor, value, legacy, idKey, media, known])
  // useEditor keeps the current editable state when its options change, so it is set separately.
  useEffect(() => { if (!editor.isDestroyed) editor.setEditable(!disabled, false) }, [editor, disabled])
  const length = useMemo(() => value === null ? textOf(markdownToHtml(legacy)).length : textOf(value).length, [value, legacy])
  const converts = useMemo(() => value === null && losesFormatting(legacy), [value, legacy])
  const attached = useMemo(() => { const inside = value === null ? [] : imageIdsIn(value); return (idKey ? idKey.split(',') : []).filter(id => !inside.includes(id)).length }, [value, idKey])
  const uploads = useUploads({
    room: images ? images.max - ids.length : 0, onPending: images?.onPending,
    // The caret is still where it was before the file dialog opened; the place then follows later typing.
    begin: () => { const place = reservePlace(editor); editor.commands.focus(); return place },
    onPlaces: places => { if (!editor.isDestroyed) keepPlaces(editor, places) },
    onUploaded: (item, place) => { known.learn([item]); images?.add(item); insertManagedImage(editor, item, place!) },
  })
  const file = useRef<HTMLInputElement>(null)
  return <div className="rich-editor">
    <span className="rich-label" id={labelId} onClick={() => editor.commands.focus()}>{label}</span>
    {converts && <p className="notice">이전 방식으로 작성한 글입니다. 여기서 수정하면 코드·구분선·이미지 주소·HTML 태그는 일반 글자나 링크로, 큰 제목은 가장 가까운 제목 크기로 바뀝니다. 수정하지 않으면 지금 모습 그대로 유지됩니다.</p>}
    {attached > 0 && <p className="notice">본문과 따로 첨부했던 이미지 {attached}개를 글 끝에 표시했습니다. 본문을 수정해 저장하면 이 위치에 들어가며, 잘라내기·붙여넣기나 끌기로 옮길 수 있습니다.</p>}
    <div className="rich-box" data-disabled={disabled || undefined}><Toolbar editor={editor} label={label} disabled={disabled} insertImage={images && { blocked: uploads.blocked, busy: uploads.busy, open: () => file.current?.click() }} />
      {images && <FileInput ref={file} label="본문에 넣을 이미지 파일" multiple disabled={disabled || uploads.blocked} choose={uploads.choose} hidden />}<UploadList uploads={uploads} /><EditorContent editor={editor} />{images && !disabled && <ImagePanel editor={editor} />}</div>
    <small className="rich-help"><span>Enter: 새 문단 · Shift+Enter: 줄바꿈{images && ` · 이미지 ${ids.length}/${images.max}개 (눌러서 크기 조절, Delete로 삭제)`}</span>{max && <span className={length > max ? 'field-error' : undefined}>{length.toLocaleString('ko-KR')} / {max.toLocaleString('ko-KR')}자</span>}</small>
  </div>
}

const Icon = ({ path }: { path: string }) => <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={path} /></svg>
type Tool = { name: string; icon: ReactNode; run: () => void; pressed?: boolean; unavailable?: boolean; expanded?: boolean; startsGroup?: boolean }
type InsertImage = { blocked: boolean; busy: boolean; open: () => void }
function Toolbar({ editor, label, disabled, insertImage }: { editor: Editor; label: string; disabled: boolean; insertImage?: InsertImage }) {
  const [focusable, setFocusable] = useState(0); const [linking, setLinking] = useState(false); const buttons = useRef<(HTMLButtonElement | null)[]>([])
  const state = useEditorState({ editor, selector: ({ editor }) => ({
    undo: editor.can().undo(), redo: editor.can().redo(), h2: editor.isActive('heading', { level: 2 }), h3: editor.isActive('heading', { level: 3 }),
    bold: editor.isActive('bold'), italic: editor.isActive('italic'), underline: editor.isActive('underline'), strike: editor.isActive('strike'),
    center: editor.isActive({ textAlign: 'center' }), right: editor.isActive({ textAlign: 'right' }),
    bullet: editor.isActive('bulletList'), ordered: editor.isActive('orderedList'), quote: editor.isActive('blockquote'),
    link: editor.isActive('link'), href: String(editor.getAttributes('link').href || ''),
  }) })
  const chain = () => editor.chain().focus()
  const align = (value: string) => () => { chain().setTextAlign(value).run() }
  const tools: Tool[] = [
    { name: '실행 취소', icon: <Icon path="M9 7 4 12l5 5M4 12h10a5 5 0 0 1 0 10h-2" />, unavailable: !state.undo, run: () => { chain().undo().run() } },
    { name: '다시 실행', icon: <Icon path="m15 7 5 5-5 5M20 12H10a5 5 0 0 0 0 10h2" />, unavailable: !state.redo, run: () => { chain().redo().run() } },
    { name: '큰 제목', icon: <span>제목</span>, pressed: state.h2, startsGroup: true, run: () => { chain().toggleHeading({ level: 2 }).run() } },
    { name: '작은 제목', icon: <span>소제목</span>, pressed: state.h3, run: () => { chain().toggleHeading({ level: 3 }).run() } },
    { name: '굵게', icon: <b>B</b>, pressed: state.bold, startsGroup: true, run: () => { chain().toggleBold().run() } },
    { name: '기울임', icon: <i>I</i>, pressed: state.italic, run: () => { chain().toggleItalic().run() } },
    { name: '밑줄', icon: <u>U</u>, pressed: state.underline, run: () => { chain().toggleUnderline().run() } },
    { name: '취소선', icon: <s>S</s>, pressed: state.strike, run: () => { chain().toggleStrike().run() } },
    { name: '왼쪽 정렬', icon: <Icon path="M4 6h16M4 12h10M4 18h13" />, pressed: !state.center && !state.right, startsGroup: true, run: align('left') },
    { name: '가운데 정렬', icon: <Icon path="M4 6h16M7 12h10M6 18h12" />, pressed: state.center, run: align('center') },
    { name: '오른쪽 정렬', icon: <Icon path="M4 6h16M10 12h10M7 18h13" />, pressed: state.right, run: align('right') },
    { name: '글머리 기호 목록', icon: <Icon path="M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01" />, pressed: state.bullet, startsGroup: true, run: () => { chain().toggleBulletList().run() } },
    { name: '번호 목록', icon: <Icon path="M10 6h10M10 12h10M10 18h10M4 4h1v4M4 14h2l-2 4h2" />, pressed: state.ordered, run: () => { chain().toggleOrderedList().run() } },
    { name: '인용', icon: <Icon path="M5 5v14M10 8h10M10 12h10M10 16h6" />, pressed: state.quote, run: () => { chain().toggleBlockquote().run() } },
    { name: '링크', icon: <Icon path="M10 14a4 4 0 0 0 6 0l3-3a4 4 0 0 0-6-6l-1 1M14 10a4 4 0 0 0-6 0l-3 3a4 4 0 0 0 6 6l1-1" />, pressed: state.link, expanded: linking, startsGroup: true, run: () => setLinking(!linking) },
    ...(insertImage ? [{ name: '이미지 넣기', icon: <Icon path="M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15.5 9h.01" />, unavailable: insertImage.blocked, run: insertImage.open }] : []),
  ]
  function move(event: KeyboardEvent) {
    const next = { ArrowRight: focusable + 1, ArrowLeft: focusable - 1, Home: 0, End: tools.length - 1 }[event.key]
    if (next === undefined) return
    event.preventDefault(); buttons.current[(next + tools.length) % tools.length]?.focus()
  }
  // Pressing a button with a mouse or finger must not take the selection away from the text.
  return <><div className="rich-toolbar" role="toolbar" aria-label={`${label} 서식`} onKeyDown={move} onMouseDown={event => event.preventDefault()}>{tools.map((tool, index) =>
    <button key={tool.name} ref={element => { buttons.current[index] = element }} type="button" className={tool.startsGroup ? 'group-start' : undefined} title={tool.name} aria-label={tool.name} aria-pressed={tool.pressed} aria-expanded={tool.expanded}
      disabled={disabled} aria-disabled={tool.unavailable || undefined} tabIndex={index === focusable ? 0 : -1} onFocus={() => setFocusable(index)} onClick={() => { if (!tool.unavailable) tool.run() }}>{tool.icon}</button>)}</div>
    {linking && !disabled && <LinkPanel editor={editor} current={state.href} close={() => setLinking(false)} />}</>
}

const sizes = [['작게', 240], ['보통', 480], ['크게', 800], ['원본', null]] as const
/** Size of the selected image. It follows the text in the page, so Tab reaches it from the image. */
function ImagePanel({ editor }: { editor: Editor }) {
  const image = useEditorState({ editor, selector: ({ editor }) => {
    const { selection } = editor.state; const node = selection instanceof NodeSelection ? selection.node : undefined
    return node?.type.name === 'image' ? { position: selection.from, id: String(node.attrs.mediaId), width: node.attrs.width as number | null } : null
  } })
  return image && <ImageSize key={`${image.position}-${image.id}`} width={image.width} change={width => setImageWidth(editor, image.position, width)} />
}
function ImageSize({ width, change }: { width: number | null; change: (width: number | null) => void }) {
  const [typed, setTyped] = useState<string>(); const errorId = useId(); const text = typed ?? String(width ?? '')
  const next = text.trim() ? imageWidth(text.trim()) : null; const wrong = !!text.trim() && next === null
  const apply = () => { if (typed !== undefined && !wrong) { change(next); setTyped(undefined) } }
  return <div className="image-panel" role="group" aria-label="이미지 크기" onMouseDown={event => { if (!(event.target instanceof HTMLInputElement)) event.preventDefault() }}>
    {sizes.map(([name, size]) => <button key={name} type="button" className="button secondary compact" aria-pressed={width === size} onClick={() => { setTyped(undefined); change(size) }}>{name}</button>)}
    <label>너비<input type="text" inputMode="numeric" value={text} placeholder="원본" aria-label="이미지 너비(px)" aria-invalid={wrong || undefined} aria-describedby={wrong ? errorId : undefined} onChange={event => setTyped(event.target.value)} onBlur={apply} onKeyDown={event => { if (event.key === 'Enter') { event.preventDefault(); apply() } }} />px</label>
    {wrong && <p className="field-error" id={errorId} role="alert">{IMAGE_WIDTH.min}~{IMAGE_WIDTH.max} 사이의 숫자를 입력해 주세요.</p>}</div>
}

function LinkPanel({ editor, current, close }: { editor: Editor; current: string; close: () => void }) {
  const [text, setText] = useState(current); const [error, setError] = useState(''); const errorId = useId()
  const input = useRef<HTMLInputElement>(null); useEffect(() => { input.current?.focus() }, [])
  const leave = () => { close(); editor.commands.focus() }
  function apply() {
    const href = linkFrom(text)
    if (!href) { setError('https:// 주소 또는 이메일 주소를 입력해 주세요.'); return }
    const chain = editor.chain().focus()
    if (editor.state.selection.empty && !editor.isActive('link')) chain.insertContent({ type: 'text', text: text.trim(), marks: [{ type: 'link', attrs: { href } }] }).run()
    else chain.extendMarkRange('link').setLink({ href }).run()
    close()
  }
  // Not a <form>: it would be nested in the editor form.
  return <div className="link-panel" role="group" aria-label="링크 편집" onKeyDown={event => { if (event.key === 'Escape') { event.preventDefault(); leave() } }}>
    <input ref={input} type="text" inputMode="url" value={text} placeholder="https://" aria-label="링크 주소" aria-invalid={!!error || undefined} aria-describedby={error ? errorId : undefined}
      onChange={event => { setText(event.target.value); setError('') }} onKeyDown={event => { if (event.key === 'Enter') { event.preventDefault(); apply() } }} />
    <button type="button" className="button compact" onClick={apply}>적용</button>
    {current && <button type="button" className="button secondary compact" onClick={() => { editor.chain().focus().extendMarkRange('link').unsetLink().run(); close() }}>링크 제거</button>}
    <button type="button" className="button secondary compact" onClick={leave}>닫기</button>
    {error && <p className="field-error" id={errorId} role="alert">{error}</p>}</div>
}
