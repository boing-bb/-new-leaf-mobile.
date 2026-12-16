# New Leaf Mobile — Mobile Identity and Controls Direction

Status: approved product direction
Date: 2026-12-16
Branch: `new-leaf-android-app`

## Visual direction

Use a hybrid visual language: the warmth and friendliness of Animal Crossing: New Leaf combined with the clarity and restraint of a modern mobile app. This is an original New Leaf Mobile identity, not an Azahar reskin and not a copy of Pocket Camp.

### Design tokens

- Primary: soft leaf green.
- Secondary: warm cream / parchment.
- Accent: muted wood and earthy brown.
- Supporting accents: sky blue and restrained golden yellow.
- Surfaces: rounded cards and compact floating controls, with subtle depth.
- Icons: simple, friendly, consistent line/filled icon family.
- Typography: readable mobile sans-serif; reserve playful display styling for headings and branding.
- Motion: short, purposeful transitions; never delay gameplay or block input.

Avoid excessive decoration, tiny text, heavy blur, large opaque panels, and visual elements that obscure the player or scene.

## App identity

The dedicated Android flavor should have its own:
- App label: New Leaf Mobile.
- Launcher icon and adaptive icon.
- Brand colors and theme.
- Launch/loading presentation.
- App-level settings and in-game menu styling.

Retain required Azahar/GPL notices and attribution. A distinct visual identity must not remove upstream legal notices or misrepresent the underlying emulator.

## Mobile control experience

The existing input overlay is the foundation. Prefer configuration and extension of the existing input system over a parallel control implementation.

### Requirements

- Reposition and resize touch controls for phone screens.
- Keep movement and primary action controls within comfortable thumb reach.
- Use touch targets large enough for reliable tapping while keeping visual weight low.
- Support portrait and landscape layouts with safe-area/inset awareness.
- Provide a compact one-hand/two-hand layout strategy where practical.
- Allow opacity and scale adjustment if the existing input-overlay architecture supports it safely.
- Preserve the existing controller and keyboard input paths.
- Do not change key mappings without an explicit mapping and regression test.
- Do not intercept Y, directions, or game touch for the custom inventory until input ownership and overlay visibility have been validated.

### Proposed gameplay arrangement

- Left/lower area: virtual movement control, with adjustable position and scale.
- Right/lower area: primary action and face buttons, spaced to avoid accidental presses.
- Secondary actions: compact and visually quieter; avoid crowding the gameplay area.
- Inventory/map quick access: separate New Leaf Mobile overlay controls, not falsely mapped to game actions until their behavior is implemented.
- Inventory: custom horizontal bottom sheet, with two rows of eight slots as a starting layout, adjusted after device testing.
- Minimap: discreet persistent corner element while inventory is closed, pending a validated source of real map/player state.

## Implementation order

1. Inspect the existing InputOverlay configuration, persistence, and edit-mode behavior.
2. Document current control mappings and identify safe extension points.
3. Prototype mobile positioning/sizing using existing supported mechanisms first.
4. Test portrait and landscape without changing native game input behavior.
5. Add New Leaf-specific visual styling and app identity in isolated resources/flavor overrides.
6. Validate touch, controller, rotation, and lifecycle behavior before connecting inventory shortcuts.
7. Integrate live minimap/inventory/dialogue state only after the game bridge is independently verified.

## Non-negotiable lessons from prior experiments

- Do not repeat framebuffer swapping or screen-layout changes as a substitute for a mobile UI.
- Do not assume a title ID reveals inventory or dialogue state.
- Do not guess memory offsets or write to emulated game memory.
- Do not copy non-commercial plugin code into a distributable app.
- Do not label mock controls, inventory, or minimap as live game functionality.
- Do not sacrifice frame pacing or touch responsiveness for animations.
- Do not publish or offer an APK until the exact build artifact is confirmed and its relevant behavior has been tested.

## Acceptance checks

- The installed app is recognizably New Leaf Mobile, not Azahar with only a renamed label.
- The game still receives all expected virtual and physical controller inputs.
- Touch controls are comfortable in portrait and landscape and do not cover important play areas.
- Control edits persist only through the existing supported settings path, unless a safe dedicated preference is implemented.
- Overlay controls receive touch only inside their visible bounds.
- No regression to renderer, save data, audio, or normal emulation lifecycle.
- Every feature is clearly identified as mock or live until real game-state integration is proven.
