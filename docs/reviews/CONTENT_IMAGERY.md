# HnV Lab Content Refresh Imagery Report

- **Date:** 2026-12-18 (KST)
- **Source specification:** `docs/content-refresh-20261218.json`
- **Asset directory:** `assets/content-refresh/`
- **Manifest:** `assets/content-refresh/manifest.json`
- **Status:** **Complete — 41 / 41 verified WebP assets delivered**

---

## 1. Summary & Asset Counts

| Category | Requested | Delivered | Dimensions | File Size Range | Status |
| --- | ---: | ---: | --- | --- | --- |
| Homepage Hero (`home-hero.webp`) | 1 | 1 | `1600x1000` (16:10) | 98.7 KiB | Complete |
| Research Themes (`research-<theme-key>.webp`) | 5 | 5 | `1200x800` (3:2) | 50.5 – 116.6 KiB | Complete |
| News Covers (`news-01` .. `news-15.webp`) | 15 | 15 | `1600x1000` (16:10) | 38.0 – 166.4 KiB | Complete |
| People Portraits (`member-<person-key>.webp`) | 20 | 20 | `800x1000` (4:5) | 21.2 – 115.0 KiB | Complete |
| **Total** | **41** | **41** | Exact targets | **2.90 MiB combined** (max 166.4 KiB) | **Complete (100%)** |

### Breakdown by Acquisition / Generation Method

| Method | Count | Covered Keys |
| --- | ---: | --- |
| **Antigravity Nano Banana (AI editorial illustration)** | 14 | `home-hero`, all 5 `research-*` themes, `news-01`..`news-08` |
| **Bespoke anonymous illustrated avatar (4× supersampled Pillow)** | 1 | `member-taehee-kim` (existing name; strictly no invented realistic likeness) |
| **Web-sourced free-licensed stock photography (Pexels License)** | 18 | 18 distinct fictional member studio/academic portraits |
| **Web-sourced CC0 Public Domain photography (StockSnap CC0)** | 6 | `news-09`, `news-11`, `news-13`, `news-14`, `news-15`, `member-yujin-jung` |
| **Web-sourced CC0 Public Domain photography (PxHere CC0)** | 2 | `news-10`, `news-12` |
| **Total** | **41** | All keys in `docs/content-refresh-20261218.json` + homepage hero |

---

## 2. Generation & Sourcing Process

1. **Phase 1 — Antigravity Nano Banana AI Generation (14 assets):**
   - Generated `home-hero`, all 5 `research-*` theme illustrations, and `news-01`..`news-08` using restrained academic editorial art direction (`#243D78` deep academic navy, `#4A6FA5` slate-blue, white, cool gray; strictly zero text, letters, numbers, watermarks, badges, or fake results).
   - After 16 generation calls in the 5-hour rolling window (14 unique images + 2 internal refinements), Antigravity image generation hit a hard quota ceiling (`RESOURCE_EXHAUSTED`, HTTP 429: reset after `4h56m20s`, observed `2026-12-17T23:34:50Z`).
2. **Phase 2 — User-Authorized Web Sourcing + Anonymous Avatar (27 assets):**
   - Following the user's explicit follow-up instruction (`제한으로 막힌 나머지 이미지는 웹에서 적절하게 크롤링해와도 돼`), the remaining 7 news covers (`news-09`..`news-15`) and 19 fictional member portraits were sourced exclusively from unwatermarked, free-license public stock repositories (**Pexels License**, **StockSnap CC0**, **PxHere CC0**).
   - **No real Korean faculty/student directory photos were scraped or reused.** All 19 member photos are distinct free-licensed stock models visually vetted for neutral studio/clean indoor backgrounds, varied attire/hair/eyewear, balanced presentation, and realistic age roles (middle-aged professor `jiwon-han`, early-30s postdoc `seoyeon-park`, graduate & undergraduate tiers).
   - **`taehee-kim` (김태희, `preserveExisting: true`):** Rather than inventing or attaching a realistic likeness, rendered a crisp 4× supersampled (`3200x4000` → `800x1000` Lanczos) anonymous editorial geometric bust avatar in HnV Lab navy (`#243D78`) and slate-blue (`#4A6FA5`) with subtle concentric optical rings on `#EEF1F6` light neutral studio backdrop.
3. **Post-Processing & Quality Verification (Python 3.12.10 + Pillow 12.3.0):**
   - **Hero & News (`1600x1000`, `16:10` WebP, `quality=90, method=6`):** Cleanly cropped (or softly background-extended vertically for `news-03`/`news-04` to avoid side clipping) and resized with Lanczos.
   - **Research themes (`1200x800`, `3:2` WebP, `quality=90, method=6`):** Downscaled directly from native `1248x832` (`3:2`).
   - **Member portraits (`800x1000`, `4:5` WebP, `quality=88–92, method=6`):** Individually framed to centered head-and-shoulders eye-level alignment; all 20 portraits and all 15 news covers were visually inspected via full-resolution reads and QA contact sheets.
   - **Upload compatibility:** Every file is valid WebP (`image/webp`), well below both the 2 MiB target and the backend's 5 MiB / 8,000 px / 25 MP upload limits (`21.2 KiB` – `166.4 KiB`).

---

## 3. Complete Asset Inventory (41 / 41)

| Category | Key | Relative Path | Dimensions | File Size | Method / Source |
| --- | --- | --- | --- | ---: | --- |
| hero | `home-hero` | `assets/content-refresh/home-hero.webp` | 1600x1000 | 101,082 B (98.7 KiB) | antigravity-nano-banana |
| theme | `visual-recognition` | `assets/content-refresh/research-visual-recognition.webp` | 1200x800 | 79,736 B (77.9 KiB) | antigravity-nano-banana |
| theme | `human-centered-vision` | `assets/content-refresh/research-human-centered-vision.webp` | 1200x800 | 69,292 B (67.7 KiB) | antigravity-nano-banana |
| theme | `multimodal-learning` | `assets/content-refresh/research-multimodal-learning.webp` | 1200x800 | 51,666 B (50.5 KiB) | antigravity-nano-banana |
| theme | `reliable-efficient-ai` | `assets/content-refresh/research-reliable-efficient-ai.webp` | 1200x800 | 119,376 B (116.6 KiB) | antigravity-nano-banana |
| theme | `data-centric-vision` | `assets/content-refresh/research-data-centric-vision.webp` | 1200x800 | 89,556 B (87.5 KiB) | antigravity-nano-banana |
| news | `news-01` | `assets/content-refresh/news-01.webp` | 1600x1000 | 105,378 B (102.9 KiB) | antigravity-nano-banana |
| news | `news-02` | `assets/content-refresh/news-02.webp` | 1600x1000 | 102,258 B (99.9 KiB) | antigravity-nano-banana |
| news | `news-03` | `assets/content-refresh/news-03.webp` | 1600x1000 | 66,762 B (65.2 KiB) | antigravity-nano-banana |
| news | `news-04` | `assets/content-refresh/news-04.webp` | 1600x1000 | 101,496 B (99.1 KiB) | antigravity-nano-banana |
| news | `news-05` | `assets/content-refresh/news-05.webp` | 1600x1000 | 75,078 B (73.3 KiB) | antigravity-nano-banana |
| news | `news-06` | `assets/content-refresh/news-06.webp` | 1600x1000 | 81,724 B (79.8 KiB) | antigravity-nano-banana |
| news | `news-07` | `assets/content-refresh/news-07.webp` | 1600x1000 | 91,398 B (89.3 KiB) | antigravity-nano-banana |
| news | `news-08` | `assets/content-refresh/news-08.webp` | 1600x1000 | 59,586 B (58.2 KiB) | antigravity-nano-banana |
| news | `news-09` | `assets/content-refresh/news-09.webp` | 1600x1000 | 50,858 B (49.7 KiB) | [web-sourced-stocksnap](https://stocksnap.io/photo/TOWQ4GNEM9) |
| news | `news-10` | `assets/content-refresh/news-10.webp` | 1600x1000 | 170,352 B (166.4 KiB) | [web-sourced-pxhere](https://pxhere.com/en/photo/99183) |
| news | `news-11` | `assets/content-refresh/news-11.webp` | 1600x1000 | 118,458 B (115.7 KiB) | [web-sourced-stocksnap](https://stocksnap.io/photo/9X4PTHJF8N) |
| news | `news-12` | `assets/content-refresh/news-12.webp` | 1600x1000 | 97,936 B (95.6 KiB) | [web-sourced-pxhere](https://pxhere.com/en/photo/637677) |
| news | `news-13` | `assets/content-refresh/news-13.webp` | 1600x1000 | 114,480 B (111.8 KiB) | [web-sourced-stocksnap](https://stocksnap.io/photo/7OPWOSQFXS) |
| news | `news-14` | `assets/content-refresh/news-14.webp` | 1600x1000 | 165,452 B (161.6 KiB) | [web-sourced-stocksnap](https://stocksnap.io/photo/FPJFIWNFDP) |
| news | `news-15` | `assets/content-refresh/news-15.webp` | 1600x1000 | 38,946 B (38.0 KiB) | [web-sourced-stocksnap](https://stocksnap.io/photo/RVSCT8QOS1) |
| member | `jiwon-han` | `assets/content-refresh/member-jiwon-han.webp` | 800x1000 | 91,638 B (89.5 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/professional-portrait-of-mature-man-in-glasses-30975999/) |
| member | `seoyeon-park` | `assets/content-refresh/member-seoyeon-park.webp` | 800x1000 | 49,308 B (48.2 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-woman-wearing-white-shirt-25950418/) |
| member | `minjun-lee` | `assets/content-refresh/member-minjun-lee.webp` | 800x1000 | 117,786 B (115.0 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/a-man-wearing-a-blazer-8250134/) |
| member | `harin-kim` | `assets/content-refresh/member-harin-kim.webp` | 800x1000 | 45,986 B (44.9 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-a-woman-in-a-black-suit-26728099/) |
| member | `yujin-jung` | `assets/content-refresh/member-yujin-jung.webp` | 800x1000 | 30,230 B (29.5 KiB) | [web-sourced-stocksnap](https://stocksnap.io/photo/MLEPUKHYUU) |
| member | `doyun-choi` | `assets/content-refresh/member-doyun-choi.webp` | 800x1000 | 40,650 B (39.7 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/smiling-man-in-formal-wear-posing-on-white-studio-background-17311576/) |
| member | `subin-kang` | `assets/content-refresh/member-subin-kang.webp` | 800x1000 | 68,472 B (66.9 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/smiling-woman-in-white-shirt-portrait-28845478/) |
| member | `jiho-yoon` | `assets/content-refresh/member-jiho-yoon.webp` | 800x1000 | 55,992 B (54.7 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/stylish-asian-man-in-elegant-studio-portrait-40268639/) |
| member | `seowoo-lim` | `assets/content-refresh/member-seowoo-lim.webp` | 800x1000 | 26,386 B (25.8 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-a-woman-26953100/) |
| member | `hyunwoo-oh` | `assets/content-refresh/member-hyunwoo-oh.webp` | 800x1000 | 33,842 B (33.0 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/professional-portrait-of-an-asian-man-in-studio-31268612/) |
| member | `seojun-lee` | `assets/content-refresh/member-seojun-lee.webp` | 800x1000 | 50,364 B (49.2 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/close-up-shot-of-a-man-wearing-black-blazer-7956489/) |
| member | `jian-park` | `assets/content-refresh/member-jian-park.webp` | 800x1000 | 37,446 B (36.6 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-a-smiling-asian-woman-standing-in-a-studio-wearing-a-white-shirt-and-black-skirt-against-a-white-background-19999456/) |
| member | `yerin-kim` | `assets/content-refresh/member-yerin-kim.webp` | 800x1000 | 82,048 B (80.1 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/a-portrait-of-a-woman-in-a-plaid-suit-4965004/) |
| member | `siwoo-jung` | `assets/content-refresh/member-siwoo-jung.webp` | 800x1000 | 103,516 B (101.1 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-a-man-in-a-blue-shirt-smiling-7705905/) |
| member | `chaewon-han` | `assets/content-refresh/member-chaewon-han.webp` | 800x1000 | 54,968 B (53.7 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/attractive-asian-woman-in-white-outfit-7626630/) |
| member | `taehee-kim` | `assets/content-refresh/member-taehee-kim.webp` | 800x1000 | 25,612 B (25.0 KiB) | bespoke-anonymous-illustrated-avatar |
| member | `minseo-shin` | `assets/content-refresh/member-minseo-shin.webp` | 800x1000 | 21,684 B (21.2 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/smiling-woman-in-white-shirt-24389353/) |
| member | `eunwoo-cho` | `assets/content-refresh/member-eunwoo-cho.webp` | 800x1000 | 34,360 B (33.6 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-man-in-white-t-shirt-on-grey-background-28446958/) |
| member | `sua-bae` | `assets/content-refresh/member-sua-bae.webp` | 800x1000 | 50,138 B (49.0 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-woman-in-suit-20603307/) |
| member | `dohyun-moon` | `assets/content-refresh/member-dohyun-moon.webp` | 800x1000 | 68,092 B (66.5 KiB) | [web-sourced-pexels](https://www.pexels.com/photo/portrait-of-man-in-shirt-and-eyeglasses-17503473/) |

---

## 4. Limitations & Provenance Notes

- **Fictional / illustrative lab content:** The 19 stock-model portraits represent fictional illustrative HnV Lab members only (never verified real faculty or real students). Before external production publication with real lab rosters, replace illustrative portraits with consented photographs of actual members.
- **Taehee Kim (`taehee-kim`):** Uses a bespoke anonymous geometric avatar (`member-taehee-kim.webp`) rather than an invented realistic likeness.
- **Web-sourced resolution notes:** All 18 Pexels portraits were downloaded at `1400px` width (native resolution >= `800x1000` after cropping). The 5 StockSnap news covers (`960x640`–`960x719`) and 2 PxHere news covers (`1200x674`–`1200x797`) were cleanly upscaled with Lanczos to `1600x1000` WebP (`quality=90`); visual inspection confirmed clean photographic sharpness and absence of watermarks or text.
- **Untouched boundaries:** Existing HnV logo assets (`assets/brand/*`), `C:/hnvWeb`, credentials, browser sessions, code, database, Git history, and deployment configs were not modified.
