# New Leaf single-screen adaptation: technical research

## Decision

Keep the game running in Azahar and move game-aware UI adaptation into a per-title 3GX plugin, with an Android overlay in the emulator host. Do not treat framebuffer resizing or a permanent lower-screen thumbnail as the finished solution.

## Findings

- Azahar's PLG_LDR is already present in this fork. It loads a title-specific plugin from `sdmc/luma/plugins/<TITLE_ID>/*.3gx`, or `default.3gx`. The existing Android build therefore has a plausible plugin-loading path; we need to verify the setting is enabled and that a test plugin loads on Android.
- Public New Leaf projects already exist: Vapecord-ACNL-Plugin and Miku-ACNL3gx. Their source trees contain game-specific region/version address tables, inventory state access, menu identifiers, and layout-related code. This means we do not need to discover every New Leaf memory structure from zero.
- Vapecord's README says it supports multiple New Leaf regions and Welcome Luxury. Its license is PolyForm Noncommercial 1.0.0, so treat it as a research reference unless distribution rights are separately cleared.
- Miku-ACNL3gx is MIT-licensed. Its README describes a CTRPluginFramework-based New Leaf 3GX plugin; it is a more practical source to evaluate for reusable code, while respecting its license and checking which game versions it actually supports.
- Stars Deluxe documents a working architecture for another 3DS game: plugin detects game UI state and keeps the original lower-screen logic active, while the Android host draws a native-resolution overlay. Its game-specific hooks and offsets cannot be reused for New Leaf.

## What the current branch does not do

The current `AnimalCrossingOverlayFrameLayout` only composites the original lower framebuffer as a small panel. The Y handler toggles that layout. There is no game-state detection, no automatic dialogue/menu detection, and no replacement UI yet. This explains why the previous APK did not meet the requested experience.

## Proposed implementation sequence

1. Verify 3GX loading on the current Android fork with a minimal New Leaf test plugin (log/visible heartbeat only).
2. Identify the exact supported New Leaf title IDs and revisions from the public plugin projects; reject unknown builds safely.
3. Prototype one state detector: inventory open/closed and selected slot. Keep the game's original input and inventory logic authoritative.
4. Publish a small, versioned UI-state block from the plugin to the Android host; render a simple inventory overlay above the main display.
5. Add dialogue and choice capture only after inventory detection is stable. Keep a fallback to the original lower screen for unsupported menus.
6. Remove the old Y-to-thumbnail toggle once the game-aware overlay is functional.

## Build issue observed

The latest Android vanilla Actions job failed before compiling project C++/Kotlin: Gradle could not resolve the Android Gradle Plugin marker for `com.android.application:8.13.2` from the configured plugin repositories. The Google Play Android job in the same workflow completed successfully. Treat this as a dependency-resolution/build-environment issue until a clean rerun establishes otherwise; it is not evidence that the new layout code compiles.

## References

- Stars Deluxe architecture: https://github.com/bigslayerrr/stars-deluxe/blob/main/docs/ARCHITECTURE.md
- Stars Deluxe Android/3GX integration notes: https://github.com/bigslayerrr/stars-deluxe/blob/main/emulator/README.md
- Vapecord New Leaf plugin: https://github.com/RedShyGuy/Vapecord-ACNL-Plugin
- Miku New Leaf 3GX plugin (MIT): https://github.com/TaiyakiSontyo/Miku-ACNL3gx
- New Leaf Welcome Amiibo decompilation research: https://github.com/andrigamerita/ACNLWA-Decomp
- Azahar 3GX plugin support: https://github.com/azahar-emu/azahar/releases

## Additional compatibility and Android findings

- The Android Settings screen already exposes both `Plugin Loader` and `Allow Plugin Loader` under System settings. `Plugin Loader` defaults to **off**; `Allow Plugin Loader` defaults to **on**. The first test must explicitly enable Plugin Loader in the emulator settings (and restart the game/emulation if required).
- The PLG_LDR implementation in this fork scans the SDMC path `luma/plugins/<16-digit-title-id>/*.3gx`, then falls back to `luma/plugins/default.3gx`. A title-specific directory is safer than a default plugin because it prevents accidental loading into unrelated games.
- The public Miku-ACNL3gx README explicitly reports Japanese as fully compatible and English and Chinese as incompatible. Therefore it is **not** a suitable drop-in plugin for the user's English-language game. Its MIT license and build layout are useful references only; its game-specific code must not be assumed to work on English/Welcome amiibo.
- Next technical task is to select an English Welcome amiibo target revision and build a tiny 3GX probe for that exact title ID. Only after the emulator logs confirm that probe loaded should we attempt any inventory hooks. The probe must not patch gameplay memory or alter game behavior.

## Chosen first target: user's ROM

- The user's supplied game is the USA-region **Welcome amiibo** edition (`Animal Crossing - New Leaf.3ds`). The existing title ID table identifies it as `0004000000198E00` (USA Welcome amiibo).
- Vapecord's public README explicitly says its plugin supports every game region. Its source maps USA Welcome amiibo to a distinct `USAWA` address profile and exposes inventory state helpers such as `Inventory::Opened()`, `GetSelectedSlot()`, and a menu-type enum. This gives us a strong reverse-engineering reference for the exact edition in question.
- Vapecord is under PolyForm Noncommercial 1.0.0. We can study it for a personal noncommercial prototype, but we will not copy its code into a distributable APK without a clear license review. The plugin's documented all-region support is evidence of a compatible reference, not proof that it already works in Azahar Android.
- Miku-ACNL3gx is ruled out as a drop-in test plugin: its README says English is incompatible and its entry point explicitly exits unless the running title ID is the Japanese base New Leaf ID. Its MIT-licensed build setup may still inform a clean-room probe.

## Probe acceptance criteria

- Build a minimal 3GX for title ID `0004000000198E00` that performs no gameplay writes and no fixed-address hooks.
- Place it under `sdmc/luma/plugins/0004000000198E00/` and enable the existing Android System > Plugin Loader setting.
- Confirm a plugin-loaded marker in emulator logs or a harmless on-screen notification. If it does not load, investigate Android SDMC path and loader compatibility before implementing any game-state code.
- Only after the probe succeeds, add a read-only inventory-open/selected-slot detector using a version-checked USA Welcome amiibo profile.


## Source-code inspection: Vapecord and ACNLWA-Decomp

A closer read of the public source confirms several useful New Leaf-specific interfaces:

- `include/core/game_api/Inventory.hpp` defines a `MenuType` enumeration covering the base inventory, designs, encyclopedia, TPC, best friends, and many context-specific item-selection menus (for example, giving/selling/donating items to named NPCs). The source itself warns that some menu IDs are still unknown or incompletely named.
- `src/core/game_api/Inventory.cpp` implements read-oriented helpers including `Inventory::Opened()`, `GetCurrent()`, `GetSelectedSlot()`, and `GetHoveredSlot()`. The selected/hovered slot helpers validate that the inventory is open and that the slot is in the 16-slot range. These are promising inputs for a game-state bridge to Android.
- `src/core/infrastructure/Address.cpp` resolves title IDs into distinct region profiles, including `USAWA`, and maps symbolic base addresses through the regional address table. This confirms that the reference project explicitly distinguishes USA Welcome amiibo from the original USA release.
- The source uses direct process-memory reads and fixed game addresses. Those exact offsets must not be copied blindly: we need to verify the target executable revision and guard every read before using any equivalent logic in our own plugin.
- Vapecord's README says building requires DevkitPro and a custom-built CTRPluginFramework library. This is a real build dependency; a generic Android NDK build alone is not sufficient to produce a 3GX.

The separate `ACNLWA-Decomp` repository is much smaller in scope than its name might suggest. Its README identifies its current reverse-engineering baseline as **European Welcome amiibo 5.0.0**, title ID `0004000000198F00`. Its current tree contains a README, reversing notes, an item-data spreadsheet, and MD5 data; it does not currently expose a broad decompiled game source tree. Its notes about `Item.bin` may help with item metadata, but it is not a source-code base for the USA build.

### Practical consequence

Prioritize Vapecord as a map of New Leaf runtime state and UI identifiers, while treating ACNLWA-Decomp as a limited source of data-format/reversing notes. For the user's USA Welcome amiibo build (`0004000000198E00`), first verify the exact game revision and the corresponding USAWA profile before attempting a read-only inventory detector. Do not reuse Vapecord's implementation wholesale: its PolyForm Noncommercial 1.0.0 license and custom framework dependency need to be respected.


## 3GX build pipeline investigation (2026-12-16)

- The current Azahar loader supports the 3GX v2 and v3 containers. The loader rejects console-only compatibility flags and checks the plugin target Title ID before mapping code. The first probe must therefore declare the USA Welcome amiibo Title ID and Azahar/Citra compatibility explicitly.
- Android loading is not merely theoretical: current community instructions document installing title-specific 3GX plugins in Azahar Android's SDMC directory and enabling the system plugin-loader setting. This validates the host-side route in principle, but does not prove our future New Leaf plugin will load until we test it.
- Building a 3GX is a separate ARM11/devkitARM toolchain task, not an Android NDK task. The known build chain is devkitARM + libctru + a compatible linker script + the current 3gxtool container packer.
- Important packer constraint: use the current ThePixellizerOSS 3gxtool build that emits the `3GX$0002` container. Older 3gxtool forks can emit `3GX$0001`, which builds successfully but is rejected by modern loaders.
- A public MIT-licensed raw-plugin template (CTRComposer) demonstrates a buildable route without depending on CTRPluginFramework. It includes a minimal ARM plugin bootstrap and a Linux CI recipe that builds the current 3gxtool from source. We can use its documented build architecture as a reference, while writing a small New Leaf-specific probe rather than importing its unrelated UI/game features.
- CTRPluginFramework remains an alternative, but it adds a custom framework library dependency. For the first no-gameplay-write probe, the raw libctru route is smaller and easier to audit. Do not bring Vapecord code or its PolyForm Noncommercial dependency into the probe.
- The first plugin will do only three things: identify itself in loader metadata, verify it is running under Title ID `0004000000198E00`, and emit a harmless visible/log marker. It will not patch game code, write gameplay memory, or read inventory addresses.
- Build acceptance checks: verify the output starts with `3GX$0002`, inspect its metadata/target list, and upload the `.3gx` as a CI artifact. Only after Android confirms the marker should we add a read-only inventory detector.

### Android validation references

- Azahar release notes: https://github.com/azahar-emu/azahar/releases (3GX v3 support).
- Android installation path and loader setting documented by the community: https://github.com/samaBR85/Gen6CTRPluginFrameworkOverhauled
- MIT raw 3GX template and reproducible Linux build recipe: https://github.com/samaBR85/CTRComposer
- Current 3gxtool build source: https://gitlab.com/thepixellizeross/3gxtool
