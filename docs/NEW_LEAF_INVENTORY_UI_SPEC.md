# New Leaf Mobile — Inventory Overlay UI Specification

## Goal

Build an Android-native inventory overlay for Animal Crossing: New Leaf — Welcome amiibo. The overlay must sit above the existing Azahar game surface. It must not replace, resize, swap, or rewrite the 3DS framebuffers as a substitute for UI integration.

## Phase 1: visual prototype

- Show the prototype only when the supported Welcome amiibo title is running.
- Keep the normal Azahar renderer and input overlay intact.
- Provide an explicit open/close control; do not intercept the 3DS Y button yet.
- Display a clearly labelled demonstration state with mock items only.
- Use a compact grid sized for portrait mobile screens, with a visible selected slot and a detail/description area.
- Make touch targets comfortably tappable and keep the panel inside safe display insets.
- Ensure closing the panel returns all touch input to the game.

## Inventory presentation

- Present the inventory as a grid of slots, not as a list of text labels.
- Each slot has a stable index and one of three visual states: empty, occupied, or selected.
- A selected occupied slot may show a short item name and mock quantity in a detail area.
- Empty slots remain visually distinct and selectable.
- Mock content must be visibly marked as demonstration data; never imply that it came from the running game.

## Interaction and input ownership

- Phase 1 uses Android touch controls only.
- Do not consume gamepad Y, directional input, or game touch events until an explicit ownership/visibility contract is implemented and tested.
- When the overlay is closed, it must not intercept touch events.
- When open, only the overlay's own bounds should receive overlay interaction.
- Back/close behavior must not unexpectedly pause or stop emulation.

## Data integration phases

1. Visual prototype with mock data.
2. Read-only, synchronized native bridge after a supported Welcome amiibo memory/state source is validated.
3. Bind slot selection and inventory-open state only after runtime behavior is confirmed on a supported game revision/region.
4. Add controlled gamepad Y integration only after touch behavior and input routing are stable.

## Safety and compatibility constraints

- Do not guess memory offsets or write to game memory.
- Do not copy code from projects whose license does not permit redistribution in this app.
- Do not change renderer/framebuffer behavior to simulate an inventory overlay.
- Keep title detection centralized on the existing running-title API.
- A build artifact is not considered an integrated New Leaf release until the overlay has been tested in-game and the mock-data label is removed only after real data is connected.

## Acceptance checks

- Other games do not show New Leaf controls.
- The New Leaf overlay opens and closes without changing the game image/layout.
- The inventory grid is legible in portrait orientation and within safe insets.
- Closing the overlay restores normal game touch interaction.
- No gamepad buttons are intercepted in the mock phase.
- The build completes and produces an APK before any APK is offered as a test artifact.
