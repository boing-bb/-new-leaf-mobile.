# New Leaf Integration Audit

Date: 2026-12-16
Branch: `new-leaf-android-app`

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
