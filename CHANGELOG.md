# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.1.0] - 2026-12-29

### Added

- Read XWD version 7 files in all pixel layouts, byte orders and visual classes, and write 24-bit
  true colour. `XwdDump` exposes the header, window name and colour map.
- Read all PNG colour types, bit depths and interlacing. Write PNG in a compact lossless colour type
  that is chosen automatically.
- Convert images to and from PNG in Base64 text with `PngBase64`, and to data URIs for HTML
  and CSS.
- Convert screenshots in one step with `XwdToPng`.
- Chainable transformations on `Image`: crop, resize to pixels or by percentage, fit within bounds,
  greyscale, fewer colours, black and white, and flattening of transparency.

The API is not yet stable and may change in any 0.x release.

[Unreleased]: https://github.com/pertyjons/xwd4j/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/pertyjons/xwd4j/releases/tag/v0.1.0
