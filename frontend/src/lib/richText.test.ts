// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { isBlankHtml, losesFormatting, markdownToHtml, sanitizeHtml } from './richText'

describe('rendering stored HTML', () => {
  it('removes scripts, handlers, images and unsafe links but keeps their text', () => {
    const clean = sanitizeHtml('<p onclick="x()">Hi<script>alert(1)</script><img src=x onerror=alert(1)></p><a href="javascript:alert(1)">bad</a><a href=" data:text/html,x">data</a><a href="/admin">rel</a><svg onload=x()></svg><iframe src="https://e.com"></iframe><p id="root" class="admin" data-x="1">end</p>')
    expect(clean).toBe('<p>Hi</p><a>bad</a><a>data</a><a>rel</a><p>end</p>')
  })
  it('keeps only left, center and right alignment from styles', () => {
    expect(sanitizeHtml('<p style="text-align:center;position:fixed;background:url(https://e.com)">a</p><p style="text-align:justify">b</p><h2 style="color:red">c</h2>')).toBe('<p style="text-align: center">a</p><p>b</p><h2>c</h2>')
  })
  it('opens web links safely and keeps email links', () => {
    expect(sanitizeHtml('<a href="https://e.com" target="_self" rel="opener">w</a><a href="mailto:a@b.co">m</a>')).toBe('<a href="https://e.com" target="_blank" rel="noopener noreferrer">w</a><a href="mailto:a@b.co">m</a>')
  })
  it('treats markup without text as blank', () => {
    for (const html of [null, undefined, '', '<p></p>', '<p>&nbsp;<br></p>']) expect(isBlankHtml(html)).toBe(true)
    expect(isBlankHtml('<p>a</p>')).toBe(false)
  })
})

describe('managed images', () => {
  const known = { id: '5', url: 'https://cdn.test/5.png', altText: 'Lab', width: 1, height: 1, version: 0 }
  it('allows no image unless the API listed it, and always uses the listed address', () => {
    const html = '<p data-media-id="5" src="x">A<img data-media-id="5" src="https://evil.test/a.png" style="position:fixed" onload="x()"><img data-media-id="6" src="https://cdn.test/6.png"><img src="https://cdn.test/5.png"></p>'
    expect(sanitizeHtml(html)).toBe('<p>A</p>')
    expect(sanitizeHtml(html, [known])).toBe('<p>A<img data-media-id="5" src="https://cdn.test/5.png" alt="Lab"></p>')
  })
  it('counts an image as content', () => { expect(isBlankHtml('<p><img data-media-id="5"></p>')).toBe(false); expect(isBlankHtml('<p><img src="x"></p>')).toBe(true) })
})

describe('converting older Markdown', () => {
  it('keeps headings, emphasis, lists, quotes and links', () => {
    const markdown = '## Title\n\n**bold** and *it*  \nnext [site](https://e.com)\n\n- one\n- two\n\n1. first\n\n> quote'
    const html = markdownToHtml(markdown)
    for (const part of ['<h2>Title</h2>', '<strong>bold</strong>', '<em>it</em><br>', 'href="https://e.com"', '<li>one</li>', '<ol>', '<blockquote>']) expect(html).toContain(part)
    expect(losesFormatting(markdown)).toBe(false)
  })
  it('turns formatting that cannot be kept into visible text and reports it', () => {
    const html = markdownToHtml('# Big\n\n#### Small\n\n```\na\n  b\n```\n\n---\n\n`x` ![Photo](https://e.com/p.png) ![No](javascript:x) <b>raw</b>')
    expect(html).toContain('<h2>Big</h2>'); expect(html).toContain('<h3>Small</h3>'); expect(html).toContain('a<br>&nbsp;&nbsp;b'); expect(html).toContain('———')
    expect(html).toMatch(/<a href="https:\/\/e.com\/p.png"[^>]*>Photo<\/a> No &lt;b&gt;raw&lt;\/b&gt;/)
    for (const markdown of ['# Big', '`x`', '---', '![a](https://e.com/a.png)', '<b>raw</b>']) expect(losesFormatting(markdown)).toBe(true)
  })
})
