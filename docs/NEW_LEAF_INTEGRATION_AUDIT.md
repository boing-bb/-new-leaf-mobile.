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
