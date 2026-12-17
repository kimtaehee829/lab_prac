# HnV Original Logo 4× Upscale Report

Date: 2026-12-18  
Owner: Antigravity (image asset preparation)

## 1. Deliverables & Provenance

| Artifact | Relative Path | Dimensions | Mode | File Size | SHA-256 |
| --- | --- | --- | --- | --- | --- |
| Original source (unchanged copy) | `assets/brand/hnv-logo-original.png` | `366 × 205` | `RGBA` (opaque, alpha=255) | `20,838 bytes` | `016F808B140C7AE15FE528DC86CE912D3ACCAECFF834AF21052DF42BF0D2E0C3` |
| 4× upscaled logo | `assets/brand/hnv-logo@4x.png` | `1464 × 820` | `RGBA` (opaque, alpha=255) | `277,518 bytes` | `92F31871516B2097D78CDB1FEBDC2A30AC66BF2B81A70A853F4BBF553F66F4C0` |
| Report | `docs/reviews/LOGO_UPSCALE.md` | — | Markdown | — | — |

- `assets/brand/hnv-logo-original.png` is an exact byte-for-byte copy of user-supplied `C:/Users/kimha/AppData/Local/Temp/codex-clipboard-hBHjPk.png` (verified identical SHA-256).
- No files outside `assets/brand/hnv-logo-original.png`, `assets/brand/hnv-logo@4x.png`, and `docs/reviews/LOGO_UPSCALE.md` were modified.

---

## 2. Upscaling Method

A **100% deterministic, non-generative resampling pipeline** (Python `Pillow` + `NumPy`) was used rather than generative redrawing or auto-tracing, in order to strictly preserve the exact network topology, node positions, edge intersections, letterforms (`HnV` and `Human and Vision Lab.`), spacing, padding, charcoal ink tone, and opaque white background without hallucinating any detail.

### Deterministic Pipeline
1. **Exact 4× Lanczos-3 Resampling:** Resized `366 × 205` → `1464 × 820` using `PIL.Image.Resampling.LANCZOS`.
2. **Conservative Anti-Alias Edge Tightening:** Applied `PIL.ImageFilter.UnsharpMask(radius=1.3, percent=80, threshold=2)` to recover edge transition tightness on thin diagonal strokes and subtitle glyphs stretched by 4× resampling.
3. **Strict Local Source Min/Max Clamping (Anti-Ringing):** Computed a per-channel `3 × 3` neighborhood `MinFilter` and `MaxFilter` envelope from the original `366 × 205` image, upscaled the envelope with `BILINEAR` to `1464 × 820`, and clamped every output pixel strictly within `[min_env, max_env]`. This eliminates negative-lobe Lanczos/USM halos against the white background and prevents charcoal strokes from overshooting darker than the source ink floor (`RGB [33, 34, 36]`).
4. **Opaque RGBA & Lossless PNG Preservation:** Preserved the original `RGBA` mode with uniform `alpha = 255` across every pixel (no background removal or transparency alteration), pure white outer border (`[255, 255, 255, 255]`), and lossless PNG encoding (`optimize=True`, `dpi` scaled 4× from `~95.99` to `~383.95`).

---

## 3. Verification & Candidate Comparison

### 3.1 Dimensional & Color Integrity
- **Dimensions & Aspect Ratio:** `1464 × 820` — exact `4.0×` width (`366 × 4`) and exact `4.0×` height (`205 × 4`), preserving the exact `366:205` aspect ratio with zero cropping, stretching, or padding change.
- **Transparency & Background:** Alpha channel verified `min=255, max=255` on all pixels; all four outer image borders verified pure white `[255, 255, 255, 255]`; pure-white pixel coverage is `86.66%` (vs. `84.76%` for unclamped Lanczos, confirming elimination of ringing halos).
- **Ink Color Preservation:** Source ink range `min RGB [33, 34, 36]` (median dark pixels `[49, 50, 51]`) is preserved at `min RGB [33, 34, 36]` (median dark pixels `[46, 47, 49]`). Unclamped Lanczos overshot dark strokes down to `[8, 10, 11]`.

### 3.2 Downsampled Round-Trip Fidelity (`1464 × 820` → `366 × 205` vs. Original)

| Candidate Method (all deterministic 4×) | Downsample `LANCZOS` PSNR / MAE / Max | Downsample `BOX` PSNR / MAE / Max | Output Min RGB | Pure White BG % |
| --- | --- | --- | --- | --- |
| Pure `BICUBIC` | `40.15 dB` / `0.768` / `22` | `37.42 dB` / `1.066` / `28` | `[15, 17, 19]` | `87.54%` |
| Pure `LANCZOS` (unclamped) | `43.10 dB` / `0.568` / `19` | `39.19 dB` / `0.872` / `26` | `[8, 10, 11]` | `84.76%` |
| `LANCZOS` + local 3×3 clamp only | `42.74 dB` / `0.574` / `19` | `38.71 dB` / `0.906` / `26` | `[33, 34, 36]` | `85.70%` |
| **Selected: `LANCZOS` + clamped USM (`r=1.3, p=80, t=2`)** | **`44.68 dB` / `0.469` / `20`** | **`43.26 dB` / `0.473` / `20`** | **`[33, 34, 36]`** | **`86.66%`** |

Additional round-trip check on the selected output with `BICUBIC` downsampling: `PSNR 43.01 dB`, `MAE 0.498`, `RMSE 1.804`, `MaxAbsDiff 20`.

### 3.3 Visual Inspection
- Both `assets/brand/hnv-logo-original.png` and `assets/brand/hnv-logo@4x.png` (as well as 100% zoomed comparison crops of the brain network nodes/edges and `Vision Lab.` lettering) were visually inspected.
- All 10 circular nodes, all connecting edges and intersections, `HnV`, `Human and Vision Lab.` (including exact spelling and trailing period), margins, and white background match the original source with no visible halos, ringing, distortion, or added elements.

---

## 4. Fidelity Limitations

1. **Source Raster Resolution Ceiling:** Because the supplied source is a `366 × 205` anti-aliased raster PNG with very fine (~1.5–2 px) diagonal edges and light subtitle strokes, deterministic resampling cannot synthesize true vector-grade sub-pixel detail beyond what exists in the original pixels.
2. **100% Native Viewing Softness:** When rendered at typical web navbar/header sizes (e.g., 140–360 CSS px on 2×–4× HiDPI displays), `hnv-logo@4x.png` is clean and sharp; however, if blown up to full `1464 × 820` CSS pixels (large print or oversized banner), thin diagonal lines and small glyph curves remain slightly softer than a native vector master.
3. **Opaque White Background Only:** Per user constraint, the original opaque white background was strictly preserved. Placing this file directly on a dark or colored surface will show a white rectangle unless placed inside a white surface or later replaced by an official vector master.
4. **Recommendation for Future Brand Master:** If the lab locates or exports the original vector source (SVG/AI/PDF/EPS) in the future, substituting that official vector master would allow infinite crisp scaling and optional transparent placement without risking redesign.
