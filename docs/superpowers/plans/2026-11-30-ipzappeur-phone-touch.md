# IPZappeur phone touch (0.2.0) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** make the five existing screens usable by touch on Android phones, landscape only, without changing anything on TV.

**Architecture:** every control already goes through `ui/common/Focus.kt` `FocusSurface`; it learns tap and long-press. A `LocalTouchUi` flag (touchscreen and not a TV) only adds things: buttons in the info bar, a close button on the list, no key hints, immersive bars. Video gestures live in `PlayerScreen`, their threshold in a pure function.

**Tech Stack:** unchanged (Kotlin, Compose for TV, Media3). No new dependency.

**Spec:** `docs/superpowers/specs/2026-11-30-ipzappeur-telephone-tactile-design.md`

## Global Constraints

- One APK, same `applicationId`; `minSdk 23` unchanged.
- On TV nothing changes: same screens, keys, focus behaviour. The TV checks of 0.1.0 are replayed.
- All UI text in French in `strings.xml`.
- Landscape only, both ways (`sensorLandscape`).
- Commits through the conventional-commit skill, scope `ipz`, no attribution.
- Emulators: phone AVD `pixel8`, TV AVD `ipz_tv`; fake server on port 18080 (8080 belongs to another project of the owner).

## Review Focus

1. A light brush on the video must not zap: only a vertical drag of at least a quarter of the screen height does.
2. A tap on an empty area of a panel must not reach the video underneath.
3. Scrolling a list must not trigger the row under the finger.
4. A mouse or air-mouse on a TV box may click controls; it must not break D-pad focus.
5. With the keyboard open on a phone, the focused login field stays visible and "Se connecter" stays reachable.

---

### Task 1: touch on every control

**Files:** modify `ui/common/Focus.kt`, `ui/common/Controls.kt`, `MainActivity.kt`, `ui/channels/ChannelListPanel.kt`; create `ui/common/TouchUi.kt`.

**Interfaces:** produces `val LocalTouchUi: ProvidableCompositionLocal<Boolean>`; `FocusSurface` unchanged in signature.

- [ ] `TouchUi.kt`: `LocalTouchUi = staticCompositionLocalOf { false }`; `MainActivity` provides `hasSystemFeature(FEATURE_TOUCHSCREEN) && !hasSystemFeature(FEATURE_LEANBACK)`.
- [ ] `FocusSurface`: add `pointerInput` with `detectTapGestures(onPress → PressInteraction on the surface's interaction source, onTap = onClick, onLongPress = onLongClick)`.
- [ ] `KeyHints` renders nothing when `LocalTouchUi.current`.
- [ ] `CategoryRow`: a click selects the category, then opens it.
- [ ] Build; unit suite green.

### Task 2: video gestures and info bar buttons

**Files:** create `player/Gestures.kt`, test `player/GesturesTest.kt`; modify `ui/player/PlayerScreen.kt`, `ui/player/InfoBar.kt`, `ui/player/PlayerViewModel.kt`, `strings.xml`.

**Interfaces:** `fun swipeToZap(dragPx: Float, heightPx: Int): Int` — `+1` next channel for an upward drag (negative `dragPx`) of at least `heightPx / 4`, `-1` for a downward one, `0` otherwise or when `heightPx <= 0`. `PlayerViewModel.onVideoTap()`, `onVideoSwipe(delta: Int)`: act only on the bare video.

- [ ] Failing test:

```kotlin
class GesturesTest {
    @Test fun aQuarterOfTheScreenUpwardsIsNext() = assertEquals(1, swipeToZap(-270f, 1080))
    @Test fun aQuarterOfTheScreenDownwardsIsPrevious() = assertEquals(-1, swipeToZap(270f, 1080))
    @Test fun aShortDragDoesNothing() { assertEquals(0, swipeToZap(-269f, 1080)); assertEquals(0, swipeToZap(40f, 1080)) }
    @Test fun unknownHeightDoesNothing() = assertEquals(0, swipeToZap(-900f, 0))
}
```

- [ ] Run, watch it fail; implement; run, green.
- [ ] `PlayerScreen`: tap toggles the info bar, vertical drag end calls `onVideoSwipe(swipeToZap(total, height))`.
- [ ] `InfoBar`: in touch mode, three buttons replace the hints: `bar_channels` « Chaînes », favorite (`fav_add` / `fav_remove`), `settings` « Paramètres ».

### Task 3: login, screen edges, immersive, orientation

**Files:** modify `ui/login/LoginScreen.kt`, `ui/channels/ChannelListPanel.kt`, `ui/settings/SettingsScreen.kt`, `ui/player/InfoBar.kt`, `MainActivity.kt`, `AndroidManifest.xml`, `strings.xml`; `ui/common/TouchUi.kt` gains `Modifier.safeArea()`.

- [ ] Login: the form scrolls, stays centred when it fits; no automatic focus on the first field in touch mode.
- [ ] `safeArea()` (system bars and display cutout) on login, settings, list panel content and info bar content.
- [ ] List panel: in touch mode a `close` « Fermer » button takes the place of the key hints row.
- [ ] `MainActivity`: in touch mode hide the system bars (transient on swipe), re-applied on window focus.
- [ ] Manifest: `android:screenOrientation="sensorLandscape"`.

### Task 4: verification, version, README

- [ ] Phone emulator, touch only: login (wrong then right password), list (scroll, tap category, tap channel, long-press favorite, search, close), video (tap, swipe up, swipe down, short drag), bar buttons, settings (refresh, toggles, logout), interruption card buttons, exit dialog.
- [ ] TV emulator: D-pad walk of 0.1.0 (list focus restore, zap, digits, long OK, Back dialog, settings), `gfxinfo` and `meminfo` still inside the targets.
- [ ] Version 0.2.0 with the `bump-version` skill; README: phones supported, gestures.
