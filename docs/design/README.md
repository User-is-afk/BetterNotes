# Design

The designs are made on a design canvas (Claude Design) owned by the project owner. Artboards are 1280 × 800
(tablet landscape) unless noted. Export a PNG of each artboard into this folder as `<artboard>.png` so agents
without access to the canvas can compare against them. Screenshot tests must match these.

The artboard sources are in `artboards/` (`*.dc.html`, open them in a browser; the logic at the bottom of each file
shows the derived colors). Approved screenshots of the built screens are in `app/src/test/screenshots/`.

## Artboards

| Artboard | File to export | What it shows |
| --- | --- | --- |
| Library | `library.png` | Tab strip, sidebar, documents grid, "+ New" menu |
| New notebook | `new-notebook.png` | Create dialog |
| Editor | `editor.png` | Toolbar, pen options row, page, undo box, page count |
| Selection menu | `selection-menu.png` | Lasso selection with context menu and More list |
| Context menus | `context-menus.png` | Menu pill for every object type |
| Integrated browser | `browser.png` | Split-view browser with clipping |
| ChatGPT panel | `chatgpt.png` | Panel with tracked edits and review bar |
| Start animation | `start-animation.png` | Black screen, BETTERNOTES, "Better than good", glint, loading bar |
| Import PDF | `import-pdf.png` | Import dialog with page picker |
| Export PDF | `export-pdf.png` | Export dialog with live preview |
| Settings · Appearance | `settings-appearance.png` (1280 × 1020) | Theme, colors, layout |
| Settings · Backup | `settings-backup.png` (1280 × 1000) | Status, cloud, local, schedule |
| Settings · Writing & Pages | `settings-writing.png` (1280 × 900) | Pens, stylus, eraser, pages |
| Settings · ChatGPT & Browser | `settings-integrations.png` (1280 × 920) | Account, permissions, browser, privacy |
| Settings · Keyboard & Gestures | `settings-shortcuts.png` | Shortcut list |

Library search follows the library header in `Main.dc.html`. Opening it replaces the header actions and grid with
a search field and grouped rows. The tablet keeps its sidebar. Both sizes use the existing group colors, with
matched words in the link color. See `app/src/test/screenshots/library-search.png` and `phone-library-search.png`.

Notebook search opens beside the page on tablets and above it on phones. A thin link-color outline marks the
selected result, and a translucent tint marks matching words on the page. See `notebook-search.png` and
`phone-notebook-search.png` in the same screenshot folder.

## Tokens

These go into the `design` module. Screens never hard-code values.

### Colors (dark theme, default)

| Token | Value | Use |
| --- | --- | --- |
| `bgLibrary` | #141414 | Library and settings background |
| `bgSidebar` | #1B1B1B | Sidebars |
| `bgCanvas` | #1E1E1E | Editor area around the page |
| `bgGroup` | #232323 | Grouped lists, panels |
| `bgMenu` | #2A2A2A | Context menus, floating option rows |
| `divider` | #2E2E2E | Row dividers |
| `controlOff` | #3A3A3A | Switch off, selected segment |
| `text` | #F2F2F2 | Main text |
| `textMuted` | #9A9A9A | Secondary text |
| `textQuiet` | #8A8A8A | Hints |
| `primary` | #2E7D4F | Dark green; user-changeable |
| `accent` | #D9A93A | Rare: not-backed-up dots, one backup warning; user-changeable |
| `paper` | #F8F7EE | Default paper |
| `paperRule` | #DEDCCD | Ruled lines |

Derived from primary (`mix(a, b, t)` = linear blend from a to b by t):

| Token | Formula | Use |
| --- | --- | --- |
| `tabBar` | mix(primary, #000, 0.5) | Editor tab bar |
| `toolbar` | mix(primary, #000, 0.3) | Editor toolbar, active tab |
| `navActive` | mix(primary, #1B1B1B, 0.3) | Selected sidebar item |
| `toolSelected` | mix(primary, #FFF, 0.78) | Selected tool background |
| `toolSelectedFg` | mix(primary, #000, 0.6) | Selected tool icon |
| `subSelected` | mix(primary, #2A2A2A, 0.35) | Selected item in option rows |
| `link` | mix(primary, #FFF, 0.4) | Links, selection outline |

Primary choices: #2E7D4F, #3B6E3A, #1F6E5C, #5B7A2E, #2A5D8F, #4A4FA3, #7A3E7A, #A2482E, #4A4A4A.
Accent choices: #D9A93A, #E06C5A, #7FB3E8, #A6C94A, #B9B9B9.

### Sizes

| Token | Value |
| --- | --- |
| Tab bar height | 40 |
| Toolbar height | 46 |
| Tool button | 38 × 34, radius 9, icon 20, stroke 1.6 |
| Option-row button | 32 × 30, radius 8 |
| Pill button | height 30–34, radius = height / 2 |
| Settings row | min height 46 |
| Switch | 40 × 24, knob 20, white |
| Segmented control | 26–28 high, radius 6 inside 8 |
| Group radius | 12 |
| Dialog radius | 14 |
| Context menu pill | height 36, radius 10, items 28 high |
| Notebook cover | 124 × 156, radius 3 9 9 3 |

### Type

Inter. Sizes: 34 (library title), 30 (settings title), 28 (sidebar title), 17 (group title), 15 (rows), 14, 13, 12, 11.5.
Weights 400, 500, 600, 700. Start animation: BETTERNOTES 104 px weight 900, letter-spacing 1, scaleY 1.18; tagline 30 px weight 700.

## App icon

- Artwork from the owner (2026-11-27): `docs/design/app-icon.webp` — three text lines and a pen writing a stroke,
  bright green `#3BF57E` on black.
- In the app it is an adaptive vector icon: `app/src/main/res/drawable/ic_launcher_foreground.xml` (shapes, also
  the monochrome and splash icon) on `ic_launcher_background.xml` (black). The paths use the artwork's 1254 px
  coordinates, mapped onto the visible 72 dp of the 108 dp grid. Screenshot: `app/src/test/screenshots/app-icon.png`.
- The green is the icon's own color; inside the app the design tokens still apply (primary `#2E7D4F`).
