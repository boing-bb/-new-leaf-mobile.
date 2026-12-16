# New Leaf Android App — Architecture Plan

## Goal

Create a distinct Android application built on the Azahar emulator engine, tailored for Animal Crossing: New Leaf (Welcome amiibo). The app must retain the emulator's general 3DS capabilities internally while presenting a game-focused, single-screen experience for the supported New Leaf title.

## Repository strategy

- This branch, `new-leaf-android-app`, starts from the upstream-derived `master` branch.
- The earlier `feature/mobile-single-screen` work is preserved and is not used as the foundation for the new app. Its framebuffer/layout experiments and 3GX probe remain reference material only.
- Keep the existing Azahar native emulation core and Android integration. Do not duplicate or rewrite the emulator engine.
- Build the new app as a separate Android product flavor/application identity, so it can be installed separately and tested without replacing a regular Azahar installation.

## Product requirements

1. A distinct app name, icon, package identity, and launch experience.
2. Launch and run the user's own supported New Leaf game through the Azahar engine.
3. A single primary gameplay presentation; do not merely swap the 3DS screens or leave a miniature second screen visible.
4. A game-aware inventory interface opened with the Y input, designed as an Android overlay.
5. Dialogues, NPC choices, and contextual menus should be surfaced in the primary display where technically possible.
6. Show the map or other secondary information only when contextually appropriate.
7. Preserve touch, controller, save data, audio, and normal emulator stability.

## Architecture

### Layer 1 — Azahar engine

Reuse Azahar's existing C++ core, renderer, input pipeline, audio, save-state, filesystem, and Android JNI integration. Avoid invasive engine changes until a small, testable integration point is proven necessary.

### Layer 2 — New Leaf game bridge

Implement a narrowly scoped bridge for the supported New Leaf Welcome amiibo title. It must first identify the running title and expose read-only game/UI state. Only after state detection is validated should it support controlled input or memory interaction.

The open-source Vapecord New Leaf plugin was studied as a source of research leads (inventory-open state, selected/hovered slot concepts, menu contexts, and USA Welcome amiibo title support). Its PolyForm Noncommercial license means its implementation must not be copied into a distributable app without a separate license review. Region-specific offsets and assumptions must be independently validated against the supported game revision.

The Stars Deluxe Pokémon project is an architectural reference only: a title-specific plugin/bridge communicating game state to an Android host overlay. Pokémon-specific offsets, hooks, and game logic must never be reused for New Leaf.

### Layer 3 — Android presentation

Add a New Leaf-specific presentation layer in the Android app. It will consume structured state from the game bridge and render native Android overlays for inventory and contextual UI. The first milestone is a safe, visible overlay prototype with mock state; the next is connecting validated live game state.

## Build and validation gates

1. **Baseline:** build the unmodified Azahar Android app from this branch and record the exact toolchain/build result.
2. **Separate app identity:** add a dedicated product flavor and verify it builds and installs alongside Azahar.
3. **Presentation prototype:** add a New Leaf-specific overlay using mock data; verify touch/controller dismissal and that the base game renderer remains intact.
4. **Bridge proof:** build and validate a minimal title-specific bridge independently. No guessed offsets or unverified writes.
5. **Live inventory:** connect the validated inventory-open and slot state to the overlay.
6. **Contextual UI:** extend to dialogue, NPC choices, and map behavior only after each state is independently verified.

Every gate must pass before moving to the next. Do not publish an APK as a completed New Leaf port while it only changes screen layout or displays mock UI.

## Licensing and distribution

Azahar is GPL-licensed; preserve its notices and comply with the applicable source-distribution requirements. Keep third-party code under its own license and do not copy non-commercial-only plugin code into a distributable build. The user supplies their own game files; do not bundle copyrighted game data.

## Current known risks

- Android Gradle Plugin resolution and CI configuration have failed in earlier experiments; establish a clean baseline before feature work.
- The previous single-screen framebuffer approach only changed which 3DS screen was shown and did not create an integrated inventory.
- The earlier raw 3GX probe did not yet produce a validated artifact. Treat the 3GX loader path as unproven until a minimal probe compiles and runs on-device.
- A native Android overlay cannot infer game state by itself; a validated bridge is required for real inventory/dialogue integration.
