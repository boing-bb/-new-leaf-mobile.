# New Leaf Integration Audit

Date: 2026-12-16
Branch: `feature/new-leaf-mobile-identity-controls`

## Purpose

Record code-backed findings before changing emulator behavior. This audit intentionally makes no renderer, framebuffer, input, or game-memory changes.

## Verified integration points

### 1. Running-title detection already exists

- `NativeLibrary.kt` declares `getRunningTitleId(): Long`.
- `native.cpp` implements it by checking `Core::System::IsPoweredOn()` and reading the program ID from the active app loader.
- `EmulationFragment.kt` already calls this API for game-specific emulator UI/settings.

Decision: reuse this API to gate New Leaf-specific behavior. Do not create a second title-detection mechanism.

### 2. Android already has a layered presentation surface

- `fragment_emulation.xml` places the game `SurfaceView` and `InputOverlay` inside a `CoordinatorLayout`.
- The same layout hosts other Android views above the renderer, such as the performance overlay.
- This gives us a natural place to add a New Leaf-only Android view later, without changing which 3DS framebuffer is rendered.

Decision: build any first UI experiment as a normal Android overlay above the existing surface. Do not change the renderer's screen layout to imitate an inventory.

### 3. Input is already routed through the Android activity

- `EmulationActivity.dispatchKeyEvent()` forwards controller key presses/releases to the existing gamepad event handler while emulation is running.
- The activity currently yields key events to the in-game drawer when that drawer is open.

Decision: preserve the normal game input path. Do not swallow Y or other controls until an actual overlay has a validated open/close state and input ownership rules.

### 4. The core exposes process memory APIs, but this is not yet a safe game bridge

- `Core::System` exposes `Kernel()` and `Memory()`.
- `KernelSystem` exposes the process list and current process.
- `MemorySystem` has process-specific `ReadBlock(process, address, buffer, size)` and address validation helpers.
- These declarations prove that the emulator has primitives for reading emulated process memory. They do not prove that an arbitrary Android/UI thread may safely call them while emulation is running.

Decision: do not add a JNI memory-read method that polls memory from the Android UI thread. First establish a synchronized, lifecycle-safe point on the emulation side and verify which process/address space is the New Leaf application.

## What is not solved

- The title ID only identifies the running title; it does not tell Azahar whether the New Leaf inventory is open.
- No verified New Leaf Welcome amiibo inventory-open address, slot structure, or dialogue state has yet been integrated into this branch.
- Vapecord research is a technical reference only. Its PolyForm Noncommercial license must be respected; do not copy its implementation into a distributable build without permission.
- The previous 3GX build probe did not produce a validated plugin.
- The previous single-screen experiments only changed screen presentation and are not a foundation for inventory integration.

## Recommended implementation order

1. Keep the existing renderer and input pipeline unchanged.
2. Add a small New Leaf-only Android overlay using mock state, gated by the existing running-title API.
3. Verify that the overlay appears above the game surface, can be dismissed, and does not break touch/controller input.
4. Separately design a native read-only state bridge. It must read the correct process from a synchronized core-side location, validate address ranges, and expose a small structured snapshot to Android.
5. Only after the bridge has been validated against the supported Welcome amiibo game revision, connect the real inventory-open state and selected slot.
6. Add dialogue choices and other contextual UI only after each state has its own verification.

## Validation and release rules

- No guessed offsets and no unverified writes to game memory.
- No changing framebuffer layout as a substitute for game-aware UI.
- No APK described as an integrated New Leaf build unless it contains and passes the relevant integration tests.
- Keep the earlier experimental branch and probe intact for reference.
- The dedicated Android workflow's prior run was cancelled before producing an APK; establish a successful baseline build before relying on it for feature validation.

## Source files inspected

- `src/android/app/src/main/java/org/citra/citra_emu/NativeLibrary.kt`
- `src/android/app/src/main/java/org/citra/citra_emu/activities/EmulationActivity.kt`
- `src/android/app/src/main/java/org/citra/citra_emu/fragments/EmulationFragment.kt`
- `src/android/app/src/main/res/layout/fragment_emulation.xml`
- `src/android/app/src/main/jni/native.cpp`
- `src/core/core.h`
- `src/core/hle/kernel/kernel.h`
- `src/core/hle/kernel/process.h`
- `src/core/memory.h`


## Follow-up audit: safe core-side sampling point (2026-12-16)

A second source inspection found a better synchronization primitive than a JNI call into emulated memory:

- `Core::System` exposes `RegisterWork(WorkPoint, callback)`, `UnregisterWork(id)`, and `NotifyPendingWork()`.
- The API contract says registered callbacks execute on the emulation thread outside guest execution. Registration/unregistration must happen on that thread or while emulation is stopped, and never from inside a callback.
- `WorkPoint::FrameEnd` is explicitly defined as the end of a frame before the frame limiter.
- Android's `RunCitra()` calls `system.RegisterCoreLoopThreadId()` immediately before entering the `system.RunLoop()` loop. This is a plausible place to register a New Leaf sampler, provided registration and unregistration remain on that same lifecycle thread.
- `KernelSystem::GetProcessList()` exposes shared process references; `Process::codeset->program_id` identifies the process title. This is safer for selecting the New Leaf application process than assuming `GetCurrentProcess()` always refers to the game at an arbitrary callback.
- `MemorySystem::IsValidVirtualAddress(process, address)` and process-specific `ReadBlock(process, address, buffer, size)` provide validation and read primitives. They are not, by themselves, proof that any candidate New Leaf address or structure is correct.

### Proposed read-only bridge (not implemented yet)

1. Register a lightweight `FrameEnd` work callback from the emulation thread after the core loop thread ID is registered.
2. In that callback, locate the process whose `codeset->program_id` equals the active New Leaf title ID. Do not retain a raw process pointer across shutdown or savestate transitions.
3. Read only a bounded, explicitly verified structure after the Welcome amiibo revision and addresses have been independently validated. Validate the complete requested range before copying.
4. Publish a small immutable snapshot to the Android layer through synchronized/atomic storage. The Android UI must consume only that snapshot; it must never call `Memory()`, `Kernel()`, or `ReadBlock()` directly.
5. Unregister the work callback on the emulation thread before core shutdown. Reset the snapshot whenever the title changes, emulation stops, or the core is reinitialized.
6. Keep the first bridge read-only. No writes, input interception, or guessed offsets.

### Important remaining blocker

This establishes a candidate safe execution point and process-selection strategy, not the New Leaf data layout. No inventory address, open-state flag, slot structure, or supported revision mapping has been verified. The bridge must remain dormant until those facts are sourced and cross-checked. A callback every frame should also be profiled; sampling can be throttled after correctness is established.


## External research note: inventory concepts (2026-12-16)

A read-only review of the public Vapecord ACNL plugin surfaced useful *conceptual* signals for what a future bridge must distinguish:

- The plugin models a 16-slot player inventory and exposes separate concepts for current menu, inventory-open state, selected slot, and hovered slot.
- Its menu enumeration includes many NPC item-selection contexts, which confirms that a single boolean "inventory open" is not enough to safely replace every item-selection screen.
- The repository declares the PolyForm Noncommercial 1.0.0 license. Its implementation, offsets, structures, and code must not be copied into this distributable app without appropriate permission or a separate licensing basis.

These are research leads only, not validated New Leaf Mobile data. No offsets or code from that plugin were added to this repository. Our implementation must independently verify the Welcome amiibo revision and derive a clean-room data model before enabling real inventory display.

## Follow-up verification: bridge lifecycle constraints (2026-12-16)

The source was re-checked before implementing any native bridge. The following details are confirmed from the current branch:

- `Core::WorkPoint` includes `CpuSlice`, `FrameLimiterWait`, `FrameEnd`, and `PicaBreakpoint`. The API documentation says registered callbacks execute on the emulation thread outside guest execution.
- `RunCitra()` calls `system.RegisterCoreLoopThreadId()` immediately before its emulation loop. This is the earliest clearly identified Android lifecycle point at which a core-side callback could be registered without crossing threads.
- The same `RunCitra()` function owns the loop and has a `SCOPE_EXIT` shutdown guard. A future registration must be paired with unregistration on this same thread before core teardown; it must also be safe on every early-return path.
- `KernelSystem::GetProcessList()` returns a span of shared process references. `Kernel::Process` exposes its title ID as `program_id`. A future sampler should match this field to the New Leaf title ID and must not cache a process reference beyond the callback/lifecycle that validated it.
- `MemorySystem::ReadBlock(const Kernel::Process&, VAddr, void*, size_t)` reads a process-specific range. `IsValidVirtualAddress(const Kernel::Process&, VAddr)` validates a start address; before any future read, the implementation must also prove the entire requested range is valid, not just its first byte.

### Implementation decision

No native callback or memory read is added in this change. The source confirms a possible synchronized execution point, but it does not identify a valid Welcome amiibo inventory address or data layout. Implementing a sampler before those are independently verified would only create a safe way to read the wrong bytes.

The next implementation gate is therefore evidence for the exact USA Welcome amiibo revision and a clean-room, independently verified inventory structure. Until then, the Android overlay remains explicitly illustrative, and all original game input remains untouched.

## External source verification: Welcome amiibo USA 1.5 inventory layout (2026-12-16)

A public CC0-1.0 clean-room decompilation project was inspected: `RedShyGuy/acnl-decomp`, explicitly targeting Animal Crossing: New Leaf — Welcome amiibo, USA version 1.5. Its README says the project reconstructs structures and functions against a user-supplied original binary; it does not distribute Nintendo game files. The repository's own files are CC0-1.0.

### Confirmed player inventory data model

The project's `include/Sv/dSvPlayerInventory.h` declares `SvPlayerInventory` with a compile-time size assertion of `0x50` bytes:

- 16 pocket entries, each `SvFgName` (4 bytes), at inventory-relative offset `0x00`; total `0x40` bytes.
- 16 appearance bytes at inventory-relative offset `0x40`.
- `SvFgName` itself is asserted to be 4 bytes.
- The documented appearance values are default, present, mail, and wrapped present.
- The source implementation of `GetItem` returns the empty item for an invalid index or an item that cannot be in the inventory; it does not blindly expose every raw slot value.

The project's `include/Sv/dSvPlayer.h` places the inventory member at player-relative offset `0x6BD0`. The player structure is asserted to be `0xA480` bytes. The same player structure also contains a separate island inventory at `0x6FB0`, so the mobile overlay must not confuse the main 16 pocket slots with the island's separate 16 slots.

### Confirmed item-selection menu signals

The project's `include/Bs/dBsMenuItemSelect.h` describes the game's pocket-item selection menu:

- Static `s_IsOpen` is declared at game address `0x00950BAC`.
- The selected pocket slot is stored in `m_Selected` at object-relative offset `0x4C`.
- The class has a 16-slot constant.
- Its comments distinguish item-selection menus used for different requests (give, sell, wrap, and other contexts); therefore detecting this menu alone is not enough to decide whether the mobile overlay should replace the original UI.
- `BsMenuMgr` separately tracks the selected slot and masks for disabled/marked pocket slots.

### Critical region and runtime caveats

These findings are useful structural evidence, but they are not yet a safe runtime address recipe for Azahar:

1. The decompilation target is USA 1.5, which matches the intended title family, but the project's own README requires comparison against the user's exact original binary for strong validation. We have not performed that binary comparison in this session.
2. The player-relative offset `0x6BD0` is not an absolute emulated RAM address. We have not identified or validated the live `SvPlayer` instance pointer in the USA 1.5 process.
3. The static menu address `0x00950BAC` is an address reported by that project's binary analysis. It must not be treated as a universal runtime address without verifying the executable mapping and revision in Azahar.
4. Save-file offsets are not interchangeable with live process addresses.
5. No memory reads, writes, JNI bridge, or overlay connection were added based on these offsets.

### Safe next implementation gate

Before enabling live data, independently verify the exact USA 1.5 executable mapping and the live player pointer, then add a read-only test that checks the 16 entries against known in-game observations. Keep item appearance metadata and item IDs in the snapshot. Treat menu context separately from inventory contents. Do not write to guest memory or intercept the game's item-selection controls as part of this first test.

### Sources reviewed

- `https://github.com/RedShyGuy/acnl-decomp` — README and CC0-1.0 license.
- `include/Sv/dSvPlayerInventory.h` and `src/Sv/dSvPlayerInventory.cpp` — inventory layout and item validation.
- `include/Sv/dSvPlayer.h` — player-relative inventory offset and separate island inventory.
- `include/Bs/dBsMenuItemSelect.h` and `src/Bs/dBsMenuItemSelect.cpp` — menu-open state and selected-slot context.
- `include/Bs/dBsMenuMgr.h` — selected slot and pocket masks.

## Follow-up discovery: live current-player pointer (2026-12-16)

The USA Welcome amiibo 1.5 clean-room decompilation was inspected beyond the inventory member layout. It identifies a concrete global used by the game's own save API:

- `src/Sv/dSvApi.cpp` defines `g_pSvCurrentPlayer` at game address `0x00AB014C`.
- `include/Sv/dSvApi.h` declares that global as `SvPlayer* g_pSvCurrentPlayer` and documents it as the local console player pointer (NULL until the save code sets it).
- `SvGetCurrentPlayer()` at `0x002FBA40` returns NULL while main-save I/O is active; otherwise it returns `g_pSvCurrentPlayer`.
- The README specifies the USA 1.5 code.bin data segment as `0x00946000` onward. The global address `0x00AB014C` lies inside that data segment, so it is a plausible process virtual address for the matching executable.
- Combining this with the independently documented player-relative inventory member at `0x6BD0`, the candidate read-only chain is: read the 32-bit pointer at `0x00AB014C`; reject null or invalid pointers; then read exactly `0x50` bytes at `playerPointer + 0x6BD0`. The first `0x40` bytes are the 16 four-byte pocket entries and the next `0x10` bytes are appearance metadata.

### What this does and does not establish

This is a materially stronger route than scanning memory for a guessed player structure: the pointer is the exact global used by the game's own accessor, and the inventory offset is a member offset in the same USA 1.5 decompilation. It is still a candidate runtime mapping, not yet a tested Azahar read. The exact game dump has not been compared in this session, and the process-specific mapping must be checked in Azahar before enabling the sampler.

### Next implementation gate

- Select the process by the expected USA Welcome amiibo title ID, then validate the complete global-pointer read and the complete inventory range with process-specific memory checks.
- Perform both reads only from the synchronized emulation-thread callback, never from the Android UI thread.
- Treat a null player pointer, active save I/O, invalid pointer, invalid range, or title mismatch as “inventory unavailable”; never fall back to stale data.
- Publish an immutable read-only snapshot. Do not write guest memory or intercept game controls.
- Validate item IDs and appearance bytes against in-game observations before displaying them as authoritative. The separate menu-open flag and menu context remain a later task.

## Read-only inventory sampler added (2026-12-16)

A first native bridge implementation has now been added on the identity-controls feature branch:

- Registers a `Core::WorkPoint::FrameEnd` callback only for the decompilation target title ID `0x0004000000086300` (the original USA release with the matching 1.5 update), not for the standalone Welcome amiibo re-release.
- Samples once every four frames on the emulation thread; Android never calls the guest-memory APIs.
- Finds the matching process by `codeset->program_id`, validates the complete pointer-global and inventory ranges page by page, reads the 32-bit `g_pSvCurrentPlayer` pointer at `0x00AB014C`, then reads the `0x50)-byte inventory member at player-relative `0x6BD0`.
- Publishes only a mutex-protected byte snapshot through `NativeLibrary.getNewLeafInventorySnapshot()`. It returns an empty byte array when no valid snapshot is available.
- Unregisters the callback before core shutdown and clears the snapshot on shutdown. It performs no guest-memory writes and does not intercept controls.

### Current limitations and validation status

This is an experimental read-only transport, not yet a user-facing real inventory. It has not been compiled or run on a device. The exact user's game executable has not been compared against the decompilation target. The UI still displays clearly labelled illustrative slots; the new JNI snapshot is not yet decoded into item names/icons or connected to those slots. Save-I/O/menu-context handling and behavioral comparison against known in-game inventory contents remain required before calling the data authoritative.

### Android-side snapshot display hook

The New Leaf-only overlay now polls the JNI snapshot on the Android UI thread (250 ms interval) and, when exactly 0x50 bytes are available, displays each pocket's raw 16-bit item ID in hexadecimal and its appearance byte in the slot accessibility description. When no valid snapshot is published, the grid reverts to the explicitly illustrative emoji placeholders. The polling runnable is removed in `onDestroyView`. This is a diagnostic display only: item IDs are not yet translated to localized names or icons, and the UI labels the live path as experimental.

### Save-I/O guard added

A further source check located `SvSaveIo::State` at `0x00952490`; its `isSaving` byte is at offset `0x04` (`0x00952494`). The sampler now validates and reads this byte first and skips the inventory snapshot whenever any save operation is active. This is deliberately more conservative than checking only the main garden-data write. The source definitions are in the USA 1.5 decompilation's `include/Sv/dSvSaveIo.h` and `src/Sv/dSvSaveIo.cpp`. Runtime behavior remains uncompiled and untested.

### Executable identity caveat

The decompilation README identifies its target as Welcome amiibo USA 1.5, but its executable/config ID is `0x0004000000086300` (the original USA release updated to 1.5). The standalone Welcome amiibo re-release has a different ID, `0x0004000000198E00`. These are distinct program IDs and must not be treated as interchangeable. The native sampler is now gated to `0x0004000000086300`, matching the decompilation target; the Android New Leaf overlay remains gated to `0x0004000000198E00`. Therefore the read-only sampler deliberately does not read memory from the standalone re-release yet. Its code/data mapping must be independently established before enabling any reads there.

### Inventory snapshot validation and item-name lookup (2026-12-16)

The native sampler now also requires a 4-byte-aligned player pointer and validates all 16 entries before publishing a snapshot:
- Each item name is normalized with the documented 15-bit mask.
- Accepted names are the empty-item sentinel `0x7FFE`, field-item names `0x0001..0x00FD`, or usual item names `0x2000..0x372A`.
- Each appearance byte must be in the documented range `0..3`.
- If any slot fails validation, the entire snapshot is withheld rather than displaying a partially plausible inventory.

The Android app now bundles `src/android/app/src/main/assets/new_leaf_item_names.tsv`, generated from the decompilation's item-name list for the usual-item range. The overlay masks the name flag, translates common fruit and tool names into Portuguese, and resolves the remaining known IDs to their source item names. Unknown IDs remain visibly marked as IDs rather than guessed names. This is still a diagnostic read-only display; it does not yet render official game icons or implement item actions.

### Static consistency pass after item-name integration (2026-12-16)

A source-level consistency pass was performed against the saved branch:
- The bundled lookup contains 5,918 rows, spanning `0x2000..0x372A`, with no duplicate IDs.
- The native and Kotlin declarations for `getNewLeafInventorySnapshot()` are both present.
- The title-ID gate, save-I/O guard, player-pointer alignment check, 16-slot structure validation, callback unregistration, and Android polling cleanup are all present.
- The Android fragment consumes the bundled TSV, masks the documented name flag, and falls back to a visible raw ID for any unrecognized entry.
- A third-party notice records the lookup table's CC0 1.0 source.

This is a static source check only. No Gradle/CMake build, emulator run, device test, or live-game comparison has been performed. The native sampler must not be treated as confirmed working until those tests pass.


## Title-ID safety correction (2026-12-16)

- Verified the decompilation README and config path: the audited USA 1.5 executable target is `0004000000086300`.
- Verified the standalone Welcome amiibo re-release ID is `0004000000198E00`; these are separate releases, not aliases.
- Corrected the native sampler gate to `0004000000086300`. The overlay's UI gate remains on the standalone re-release ID, but no guest-memory sampling is enabled for it until its mapping is verified.
- The decomp source explicitly declares `g_pSvCurrentPlayer` at `0x00AB014C`, and `SvGetCurrentPlayer()` returns it. `SvSaveIo::s_State` is at `0x00952490`, and `isSaving` is its second byte, consistent with `0x00952494`. These source declarations support the candidate addresses for the decomp target only; they do not validate them against the standalone re-release binary or an actual running dump.
- This is a source-level safety correction only. No APK build, emulator run, or device test was performed.


### Honest empty-state behavior (2026-12-16)

- Removed illustrative emoji/demo items from the New Leaf inventory slots. Until a validated live snapshot exists, all 16 slots display a neutral dash instead of sample objects.
- The standalone Welcome amiibo overlay now states that real inventory reading is disabled because its executable mapping has not been validated. This prevents the UI from implying that the placeholder is a real player inventory.
- The current sampler gate remains on `0x0004000000086300`; the standalone overlay gate remains on `0x0004000000198E00`. They intentionally do not connect yet.
- This change affects presentation and truthfulness only; no memory access, game writes, compilation, or runtime testing was added.

- The Android overlay now checks the running title ID before calling the JNI snapshot getter. Because the overlay is currently enabled only for the standalone title (`0x0004000000198E00`) and the sampler is gated to the decomp target (`0x0004000000086300`), the updater exits immediately with a safety explanation instead of polling every 250 ms for a snapshot that cannot be produced.


## Follow-up: expose the overlay on the matching updated USA title (2026-12-16)

The Android overlay was previously launched only for the standalone Welcome amiibo title ID
`0x0004000000198E00`, while the native read-only sampler is deliberately restricted to the
updated original USA title ID `0x0004000000086300` because that is the executable targeted by
the inspected clean-room decompilation.

This left the supported sampler unreachable from the overlay. The launch gate now exposes the
same New Leaf Mobile overlay for either title ID:

- Standalone Welcome amiibo (`0x0004000000198E00`): overlay UI is available, but inventory
  reads remain blocked because its executable mapping has not been validated.
- Original USA release updated to Welcome amiibo 1.5 (`0x0004000000086300`): overlay UI and
  the existing experimental read-only sampler can now run together.

The inventory status text no longer incorrectly describes the matching updated original as
the unsupported standalone edition. The sampler remains read-only and title-gated; this change
does not validate the candidate addresses or item-ID ranges.

### Static source checks after the change

- The overlay launch condition includes both title IDs.
- The native sampler remains registered only for the decompilation target title ID.
- The standalone title still exits the UI updater before calling the native snapshot getter.
- The item-name parser remains present and mock/demo inventory data remains absent.
- The Android JNI CMake target includes `native.cpp`.

These are source-level checks only. No Kotlin/C++ compilation, Android APK build, emulator
launch, or device test was performed.
