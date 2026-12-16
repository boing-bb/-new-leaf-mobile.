# New Leaf Mobile — Unified Integration

Status: active integration branch
Base: feature/new-leaf-brand-polish
Purpose: combine the verified New Leaf identity work with the useful mobile-screen/input work without blindly merging divergent histories.

## Product boundary

Azahar remains the emulation core under its GPL notices and attribution. New Leaf Mobile is a distinct Android product experience: its own launcher identity, visual system, navigation, mobile controls, and Animal Crossing-aware companion UI. It must not be presented as a standalone reimplementation of the 3DS emulator.

## Preserve from the identity/brand line

- New Leaf Mobile launcher identity, leaf artwork, cream/leaf/wood palette, and Portuguese strings.
- Existing game compatibility and upstream legal notices.
- Existing title-ID recognition and read-only inventory prototype only where clearly marked as prototype.

## Evaluate and selectively port from mobile-single-screen

- Existing screen layout/orientation helpers and input-overlay improvements, selectively ported after checking enum parity.
- Animal Crossing lower-screen composition and Y-toggle work only after reviewing touch dispatch, focus, input ownership, lifecycle, and renderer ordering.
- Do not port experimental framebuffer changes or build workflow edits without independent validation.
- Keep native game input authoritative; New Leaf Mobile quick actions must not steal Y/directional/touch input until a tested ownership model exists.

## Implementation sequence

1. Create this isolated integration line from the latest brand-polish branch.
2. Compare and selectively port mobile layout/input commits; do not merge the divergent branch wholesale.
3. Verify renderer ordering and touch hit-testing for the lower-screen overlay. Source audit confirms the main screen is drawn first, the lower screen is drawn above it, and touch coordinates are normalized against the lower-screen rectangle.
4. Implement a compact lower-screen corner overlay for exploration; Y switches to the lower screen at full size and is still forwarded to the game. Existing custom control placements are preserved.
5. Build the Android APK from this exact integration head and inspect the artifact/package metadata.
6. Test installation, launch, game input, rotation, save/audio lifecycle, and performance on a real Android device before calling it test-ready.

## Animal Crossing integration

Target title ID for the supplied USA Welcome amiibo edition: `0004000000198E00`. A 3GX probe is a separate toolchain deliverable (devkitARM/libctru/current 3gxtool), not an Android NDK feature. First prove harmless plugin loading on Android. Only then consider version-checked, read-only state detection. Do not copy PolyForm Noncommercial plugin code into a distributable APK; use it as research only.

## Release gate

No claim of working minimap, live inventory, dialogue capture, 60 FPS, or successful build without direct evidence. A vanilla Azahar APK is not a New Leaf Mobile release candidate.
