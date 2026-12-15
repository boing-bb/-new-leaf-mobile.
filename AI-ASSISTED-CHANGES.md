# AI-assisted change disclosure

This branch contains a small AI-assisted, title-specific behavior change for
Animal Crossing: New Leaf (USA, title ID 0004000000086300):

- The emulator selects the existing hybrid two-screen layout when the game starts.
- Pressing the Nintendo 3DS Y button toggles between the hybrid layout and the
  existing single-screen layout, so the lower screen is hidden while pockets
  are open and restored when they close.
- The toggle is connected to both on-screen controls and mapped gamepad input.
- The lower screen is also hidden while the emulator's in-game drawer is open,
  then restored to its previous visibility when the drawer closes.
- On first launch, virtual buttons are moved above the lower-screen area so
  touchscreen map and dialogue controls remain accessible.

The implementation is limited to small snippets. No upstream issue or pull
request was created by an AI agent.
