# New Leaf Mobile — Unified Integration

Status: active integration branch
Base: feature/new-leaf-brand-polish
Purpose: combine the New Leaf identity work with the useful Android mobile-screen/input work without blindly merging divergent histories.

## Product boundary

Azahar remains the emulation core under its GPL notices and attribution. New Leaf Mobile is a distinct Android product experience: its own launcher identity, visual system, navigation, mobile controls, and Animal Crossing-aware screen workflow. It is not a standalone reimplementation of the 3DS emulator.

## Preserve

- New Leaf Mobile launcher identity, leaf artwork, cream/leaf/wood palette, and Portuguese navigation.
- Existing game compatibility and upstream legal notices.
- Native game input as authoritative: Y, directional, and touchscreen events must reach the game normally.

## Animal Crossing dual-screen behavior

- Recognize New Leaf and Welcome amiibo regional title IDs.
- Start with the real lower 3DS display rendered as a compact, touchable overlay over the main display.
- A dedicated Android `TELAS` button switches between the compact overlay and the expanded lower display.
- The virtual Y button is never repurposed; it remains a normal game input.
- Portrait and landscape layout preferences are configured together so rotation does not silently fall back to the old stacked layout.
- The user's previous portrait and landscape layout preferences are restored when the New Leaf session closes.
- The fake `MAPA PRÉVIA` and experimental mochila overlay have been removed from gameplay. The actual lower framebuffer remains the source for the map, inventory, menus, and touch interactions.

## Renderer and touch behavior

Source audit confirms the main display is drawn first, the lower display is drawn above it, and touch coordinates are normalized against the lower-display rectangle. The compact layout preserves the lower display's native aspect ratio. Device validation is still required to confirm sizing, hit-testing, and rotation on hardware.

## Implementation and validation sequence

1. Keep identity, renderer, and control changes isolated in reviewable branches.
2. Build the Android APK from the exact integration head.
3. Verify the generated artifact and package metadata.
4. Test installation, launch, Y input, the dedicated screen toggle, lower-screen touch, rotation, save/audio lifecycle, and performance on a real Android device.
5. Adjust control placement and scale based on device testing.

## Animal Crossing integration boundary

Target title IDs include the USA Welcome amiibo edition `0004000000198E00` and regional New Leaf/Welcome amiibo variants. A 3GX probe is a separate toolchain deliverable (devkitARM/libctru/current 3gxtool), not an Android NDK feature. Any future game-state integration must be version-checked and read-only until validated. Do not copy PolyForm Noncommercial plugin code into a distributable APK; use it as research only.

## Release gate

No claim of a working custom minimap, live inventory bridge, dialogue capture, 60 FPS, or successful on-device testing without direct evidence. A vanilla Azahar APK is not a New Leaf Mobile release candidate.
