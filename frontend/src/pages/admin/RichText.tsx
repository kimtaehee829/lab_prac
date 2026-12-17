import { useEffect, useId, useMemo, useRef, useState, type KeyboardEvent, type ReactNode } from 'react'
import { createDocument, EditorContent, useEditor, useEditorState, type Editor } from '@tiptap/react'
import StarterKit from '@tiptap/starter-kit'
import TextAlign from '@tiptap/extension-text-align'
import { editorHtml, isSafeLink, losesFormatting, markdownToHtml, textOf } from '../../lib/richText'

// Only formatting that the server stores, so nothing disappears after saving.
const extensions = [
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
const sourceOf = (value: string | null, legacy: string) => editorHtml(value ?? markdownToHtml(legacy))

type Props = {
  label: string
  /** `null` means the stored Markdown has not been edited yet. */
  value: string | null; legacy: string; max?: number; disabled?: boolean
  invalid?: boolean; errorId?: string; onChange: (value: string | null) => void
}
export function RichText({ label, value, legacy, max, disabled = false, invalid = false, errorId, onChange }: Props) {
  const labelId = useId()
  // `origin` pairs the stored value with how the editor writes it: undoing every change is not an edit.
  const origin = useRef<{ editor: Editor; value: string | null; html: string }>(undefined); const emitted = useRef<string | null>(undefined)
  const [initial] = useState(() => sourceOf(value, legacy))
  const editor = useEditor({
    extensions, content: initial,
    editorProps: { attributes: {
      role: 'textbox', 'aria-multiline': 'true', 'aria-labelledby': labelId, class: 'prose rich-content', lang: 'en',
      ...(invalid ? { 'aria-invalid': 'true', 'data-invalid': 'true' } : {}), ...(errorId ? { 'aria-describedby': errorId } : {}),
    } },
    onUpdate: ({ editor }) => {
      const html = editor.getHTML()
      const next = html === origin.current?.html ? origin.current.value : editor.getText().trim() ? html : ''
      if (next === emitted.current) return
      emitted.current = next; onChange(next)
    },
  })
  useEffect(() => {
    // StrictMode destroys the first editor and creates another, which then runs this effect itself.
    if (editor.isDestroyed || (emitted.current === value && origin.current?.editor === editor)) return
    // Saved or replaced from outside. Equal content keeps the cursor and the undo history.
    const source = sourceOf(value, legacy)
    if (!createDocument(source, editor.schema).eq(editor.state.doc)) editor.commands.setContent(source, { emitUpdate: false })
    origin.current = { editor, value, html: editor.getHTML() }; emitted.current = value
  }, [editor, value, legacy])
  // useEditor keeps the current editable state when its options change, so it is set separately.
  useEffect(() => { if (!editor.isDestroyed) editor.setEditable(!disabled, false) }, [editor, disabled])
  const length = useMemo(() => value === null ? textOf(markdownToHtml(legacy)).length : textOf(value).length, [value, legacy])
  const converts = useMemo(() => value === null && losesFormatting(legacy), [value, legacy])
  return <div className="rich-editor">
    <span className="rich-label" id={labelId} onClick={() => editor.commands.focus()}>{label}</span>
    {converts && <p className="notice">이전 방식으로 작성한 글입니다. 여기서 수정하면 코드·구분선·이미지 주소·HTML 태그는 일반 글자나 링크로, 큰 제목은 가장 가까운 제목 크기로 바뀝니다. 수정하지 않으면 지금 모습 그대로 유지됩니다.</p>}
    <div className="rich-box" data-disabled={disabled || undefined}><Toolbar editor={editor} label={label} disabled={disabled} /><EditorContent editor={editor} /></div>
    <small className="rich-help"><span>Enter: 새 문단 · Shift+Enter: 줄바꿈</span>{max && <span className={length > max ? 'field-error' : undefined}>{length.toLocaleString('ko-KR')} / {max.toLocaleString('ko-KR')}자</span>}</small>
  </div>
}

const Icon = ({ path }: { path: string }) => <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={path} /></svg>
type Tool = { name: string; icon: ReactNode; run: () => void; pressed?: boolean; unavailable?: boolean; expanded?: boolean; startsGroup?: boolean }
function Toolbar({ editor, label, disabled }: { editor: Editor; label: string; disabled: boolean }) {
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
