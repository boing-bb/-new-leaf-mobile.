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

## Mobile-first quick-access layout (approved direction)

The preferred presentation is a custom, horizontal bottom sheet that slides upward, rather than reproducing the original dual-screen inventory or copying Pocket Camp's interface.

- The inventory panel opens from the bottom and uses a compact horizontal layout. A starting concept is two rows of eight slots, subject to screen-size and touch-target testing.
- Keep the panel animation short and responsive. It must not cause avoidable pauses or make ordinary movement feel sluggish.
- Keep a small minimap persistently visible in a screen corner while the inventory is closed. When the inventory opens, the minimap may shrink, move, or temporarily hide only if needed to avoid overlap.
- Provide compact, persistent quick-access controls for high-frequency functions (for example, map and other essential menus), rather than forcing the player through nested menus.
- Dialog choices should be easy to reach and should not unnecessarily cover the playable area.
- Place controls so they do not obscure the player, important scene content, or movement/touch areas.
- Use responsive positioning and safe insets across portrait and landscape layouts; do not hard-code a single device size.
- The bottom-sheet inventory remains a custom app UI. It must eventually be connected to validated game state/actions; mock slots must never be presented as real inventory data.

### Performance and usability acceptance checks

- Opening/closing the panel is responsive and does not stall emulation.
- The minimap and quick-access controls remain unobtrusive during normal play.
- The player can move and interact without repeatedly opening large menus.
- Overlay animations and controls do not steal game input outside their visible/interactive bounds.
- Test on actual Android hardware for frame pacing, touch latency, and layout before calling the experience smooth.

