# Compact Card Reorder Design (Edit Mode)

Date: 2026-12-31
Size: Small change

## Intent & Why
Long-press drag & drop on full-height Monitor cards (240-320dp with charts) forces users to drag past tall neighbors and screen edges with auto-scroll. With only 6 fixed cards, dragging is slow, error-prone, and clips off-screen on phone viewports.

## Goals
- Show all 6 Monitor cards (minus login-gated cards in Guest Mode) as compact single-row items (~56dp tall) that fit on one screen without scrolling during Edit Mode.
- Replace long-press drag reordering with explicit Up (`▲`) and Down (`▼`) buttons (one tap = one guaranteed slot move).
- Preserve all existing Edit Mode controls: Monitor preset switcher, per-card style dropdown (`Line` / `Bars` / `Gauge` / `Numbers` for `Traffic`, `5G NR`, `4G LTE`), hide/show eye toggle, `Reset default`, `Done`, and hiding individual `Gateway` metrics.
- Remove fragile drag/auto-scroll gesture code (`CardReorderState.kt`) and its `InstrumentDragHandle` usage in Edit Mode.

## Non-Goals & Anti-Goals
- **Non-goal:** Live full-size chart preview while reordering (cards return to full view when tapping `Done`).
- **Non-goal:** Changing persistence keys (`ui_card_order`, `ui_hidden_cards`, `ui_hidden_gateway_metrics`, `MonitorLayoutSnapshot`) or `CUSTOM` preset transition behavior.
- **Anti-goal:** Keeping drag gestures running alongside `▲`/`▼` (adds dead complexity and touch conflicts).

## Constraints
- Must fit cleanly on a 360dp phone width with minimum 44-48dp touch targets on `▲`, `▼`, eye toggle, and style dropdown.
- Must work in Guest Mode (showing only allowed cards: `NR`, `LTE`, `CA`, with existing empty-state recovery).
- Must keep `antislop` copy hygiene (no em dashes, localized EN/ID strings).
- Structural edits (`▲`/`▼` reorder, hide/show, style change, Gateway item toggle) continue transitioning `activeMonitorPreset` to `CUSTOM` and keeping `customSnapshot` in sync.

## Approaches Considered
1. **A (Picked): Compact 1-screen list + `▲` / `▼` buttons** - All 6 cards fit in ~336dp total height with zero scroll. One tap moves exactly one slot deterministically, improves TalkBack/one-handed use, and lets us delete `CardReorderState.kt`. Trade-off: no live chart preview while reordering.
2. **B: Compact 1-screen list + short drag / tap-to-swap** - Solves off-screen clipping, but keeps gesture complexity and accidental-drop risk without matching the determinism of `▲`/`▼`.
3. **C: Keep full-size cards + replace drag with `▲` / `▼`** - Smallest code diff, but fails to solve the core problem (tall cards clipped at phone edges and back-and-forth scrolling).

## Design Details
- When `isEditing == true` in `MonitorContent`:
  - Render `MonitorEditToolbar` (hint, preset `FlowRow`, `Reset default`, `Done`).
  - Instead of rendering the full `RouterTrafficCard` / `SignalTechCard` / `PacketIntegrityCard` / `CarrierAggregationCard` / `GatewayDetailsCard` bodies, render a single compact `InstrumentPlate` containing the ordered cards separated by `InstrumentDivider`.
  - Each row (`minHeight = 56.dp`, animated placement via `animateItemPlacement()` or simple key-based ordering):
    - Leading rank + card title (1 line, ellipsis, dimmed when hidden).
    - Optional compact inline control (hidden when card is hidden):
      - `Traffic`, `5G NR`, `4G LTE`: existing style dropdown chip (`Garis ▾` / `Batang ▾` / `Meter ▾` / `Angka ▾`).
      - `Gateway`: expandable `Item ▾` toggle that reveals the 10 `GatewayMetricId` chips inline right beneath the Gateway row so users can still show/hide Gateway metrics without full card height.
    - Eye icon button (`44dp` target) for show/hide.
    - `▲` and `▼` icon buttons (`44dp` targets; `▲` disabled on index 0, `▼` disabled on last index; localized `contentDescription` for TalkBack).
- Extract `moveCardByOffset` or reuse existing `DashboardViewModel.reorderCard(fromId, toId)` directly with neighbor key lookup (`orderedCards[index - 1]` / `orderedCards[index + 1]`).
  - Note: in Guest Mode, moving across neighbor **visible** keys preserves hidden/login-gated cards' relative order naturally without mutating them unexpectedly.
- Delete `CardReorderState.kt` once unused; keep `InstrumentDragHandle` only if referenced elsewhere (otherwise leave untouched or remove if dead).

## Left to Builder
- Exact spacing between `▲`/`▼`/eye icons so 360dp width never crushes titles (can put `1. Traffic` label on top sub-row or use concise labels / `IconButton(size = 40..44.dp)` with horizontal padding adjusted cleanly).
- Optional unit test verifying neighbor swap helper behavior in Guest Mode and edge indices (0 and last).
- Whether to animate row swaps smoothly with `LazyColumn` `key` + `animateItemPlacement()`.
