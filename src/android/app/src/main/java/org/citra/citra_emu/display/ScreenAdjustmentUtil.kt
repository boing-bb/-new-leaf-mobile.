// Copyright 2023-2026 Citra Emulator Project / Azahar Emulator Project
// Licensed under GPLv3 or any later version
// Refer to the LICENSE.txt file included.

package org.citra.citra_emu.display

import android.content.Context
import android.os.Build
import android.view.WindowManager
import org.citra.citra_emu.NativeLibrary
import org.citra.citra_emu.R
import org.citra.citra_emu.features.settings.model.BooleanSetting
import org.citra.citra_emu.features.settings.model.CitraSettings
import org.citra.citra_emu.features.settings.model.IntListSetting
import org.citra.citra_emu.features.settings.model.IntSetting
import org.citra.citra_emu.features.settings.utils.SettingsFile
import org.citra.citra_emu.utils.EmulationMenuSettings

class ScreenAdjustmentUtil(private val context: Context, private val windowManager: WindowManager) {
    private var previousAnimalCrossingLandscapeLayout: Int? = null
    private var previousAnimalCrossingPortraitLayout: Int? = null
    private var previousAnimalCrossingSwapScreen: Boolean? = null
    private var previousAnimalCrossingAspectRatio: Int? = null
    private var animalCrossingLayoutAppliedAfterBoot = false

    private fun displayRotation(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display.rotation
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }

    private fun setScreenSwap(isEnabled: Boolean) {
        EmulationMenuSettings.swapScreens = isEnabled
        CitraSettings.activeSettings.setByCurrentState(BooleanSetting.SWAP_SCREEN, isEnabled)
        SettingsFile.saveSetting(BooleanSetting.SWAP_SCREEN, CitraSettings.activeSettings)
        NativeLibrary.swapScreens(isEnabled, displayRotation())
    }

    fun swapScreen() {
        setScreenSwap(!CitraSettings.activeSettings.get(BooleanSetting.SWAP_SCREEN))
    }

    fun cycleLayouts() {
        val landscapeLayoutsToCycle = CitraSettings.activeSettings.get(
            IntListSetting.LAYOUTS_TO_CYCLE
        )
        val landscapeValues =
            if (landscapeLayoutsToCycle.isNotEmpty()) {
                landscapeLayoutsToCycle.toIntArray()
            } else {
                context.resources.getIntArray(
                    R.array.landscapeValues
                )
            }
        val portraitValues = context.resources.getIntArray(R.array.portraitValues)

        if (NativeLibrary.isPortraitMode()) {
            val currentLayout = CitraSettings.activeSettings.get(IntSetting.PORTRAIT_SCREEN_LAYOUT)
            val pos = portraitValues.indexOf(currentLayout)
            val layoutOption = portraitValues[(pos + 1) % portraitValues.size]
            changePortraitOrientation(layoutOption)
        } else {
            val currentLayout = CitraSettings.activeSettings.get(IntSetting.SCREEN_LAYOUT)
            val pos = landscapeValues.indexOf(currentLayout)
            val layoutOption = landscapeValues[(pos + 1) % landscapeValues.size]
            changeScreenOrientation(layoutOption)
        }
    }

    fun changePortraitOrientation(layoutOption: Int) {
        CitraSettings.activeSettings.setByCurrentState(
            IntSetting.PORTRAIT_SCREEN_LAYOUT,
            layoutOption
        )
        SettingsFile.saveSetting(IntSetting.PORTRAIT_SCREEN_LAYOUT, CitraSettings.activeSettings)
        NativeLibrary.reloadSettings()
        NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
    }

    fun changeScreenOrientation(layoutOption: Int) {
        CitraSettings.activeSettings.setByCurrentState(IntSetting.SCREEN_LAYOUT, layoutOption)
        SettingsFile.saveSetting(IntSetting.SCREEN_LAYOUT, CitraSettings.activeSettings)
        NativeLibrary.reloadSettings()
        NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
    }

    // New Leaf uses the emulator's native single-screen renderer. Swapping the
    // primary screen exposes the original lower-screen UI without compositing
    // a second framebuffer or changing the game's artwork.
    private fun applyAnimalCrossingSingleScreen(refreshRenderer: Boolean = true) {
        CitraSettings.activeSettings.setByCurrentState(
            IntSetting.SCREEN_LAYOUT,
            ScreenLayout.SINGLE_SCREEN.int
        )
        CitraSettings.activeSettings.setByCurrentState(
            IntSetting.PORTRAIT_SCREEN_LAYOUT,
            PortraitScreenLayout.SINGLE_SCREEN.int
        )
        SettingsFile.saveSetting(IntSetting.SCREEN_LAYOUT, CitraSettings.activeSettings)
        SettingsFile.saveSetting(IntSetting.PORTRAIT_SCREEN_LAYOUT, CitraSettings.activeSettings)
        if (refreshRenderer) {
            NativeLibrary.reloadSettings()
            NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
            NativeLibrary.swapScreens(
                CitraSettings.activeSettings.get(BooleanSetting.SWAP_SCREEN),
                displayRotation()
            )
        }
    }

    // Returns true when the lower 3DS screen is now visible.
    fun toggleAnimalCrossingScreen(titleId: Long): Boolean {
        if (!isAnimalCrossingNewLeaf(titleId)) return false
        val showBottomScreen = !CitraSettings.activeSettings.get(BooleanSetting.SWAP_SCREEN)
        setScreenSwap(showBottomScreen)
        return showBottomScreen
    }

    fun prepareAnimalCrossingSingleScreen(titleId: Long) {
        if (!isAnimalCrossingNewLeaf(titleId)) return
        if (previousAnimalCrossingLandscapeLayout == null) {
            previousAnimalCrossingLandscapeLayout =
                CitraSettings.activeSettings.get(IntSetting.SCREEN_LAYOUT)
            previousAnimalCrossingPortraitLayout =
                CitraSettings.activeSettings.get(IntSetting.PORTRAIT_SCREEN_LAYOUT)
            previousAnimalCrossingSwapScreen =
                CitraSettings.activeSettings.get(BooleanSetting.SWAP_SCREEN)
            previousAnimalCrossingAspectRatio =
                CitraSettings.activeSettings.get(IntSetting.ASPECT_RATIO)
        }
        animalCrossingLayoutAppliedAfterBoot = false
        CitraSettings.activeSettings.setByCurrentState(BooleanSetting.SWAP_SCREEN, false)
        // Use one shared viewport for both 3DS displays. The bottom display has a
        // different native aspect ratio; Stretch keeps the transition geometry stable.
        CitraSettings.activeSettings.setByCurrentState(IntSetting.ASPECT_RATIO, 5)
        SettingsFile.saveSetting(IntSetting.ASPECT_RATIO, CitraSettings.activeSettings)
        EmulationMenuSettings.swapScreens = false
        SettingsFile.saveSetting(BooleanSetting.SWAP_SCREEN, CitraSettings.activeSettings)
        applyAnimalCrossingSingleScreen(refreshRenderer = false)
    }

    // Apply after boot because the game-specific configuration is loaded by the native core.
    fun onAnimalCrossingEmulationStarted(titleId: Long) {
        if (!isAnimalCrossingNewLeaf(titleId) || animalCrossingLayoutAppliedAfterBoot) return
        animalCrossingLayoutAppliedAfterBoot = true
        applyAnimalCrossingSingleScreen(refreshRenderer = true)
    }

    // Restore the user's previous layout and screen order when leaving New Leaf.
    fun restoreAnimalCrossingDisplayLayout() {
        val landscapeLayout = previousAnimalCrossingLandscapeLayout ?: return
        val portraitLayout = previousAnimalCrossingPortraitLayout ?: return
        val previousSwap = previousAnimalCrossingSwapScreen ?: false
        val previousAspectRatio = previousAnimalCrossingAspectRatio ?: 0
        CitraSettings.activeSettings.setByCurrentState(IntSetting.SCREEN_LAYOUT, landscapeLayout)
        CitraSettings.activeSettings.setByCurrentState(
            IntSetting.PORTRAIT_SCREEN_LAYOUT,
            portraitLayout
        )
        CitraSettings.activeSettings.setByCurrentState(BooleanSetting.SWAP_SCREEN, previousSwap)
        CitraSettings.activeSettings.setByCurrentState(IntSetting.ASPECT_RATIO, previousAspectRatio)
        SettingsFile.saveSetting(IntSetting.SCREEN_LAYOUT, CitraSettings.activeSettings)
        SettingsFile.saveSetting(IntSetting.PORTRAIT_SCREEN_LAYOUT, CitraSettings.activeSettings)
        SettingsFile.saveSetting(BooleanSetting.SWAP_SCREEN, CitraSettings.activeSettings)
        SettingsFile.saveSetting(IntSetting.ASPECT_RATIO, CitraSettings.activeSettings)
        previousAnimalCrossingLandscapeLayout = null
        previousAnimalCrossingPortraitLayout = null
        previousAnimalCrossingSwapScreen = null
        previousAnimalCrossingAspectRatio = null
        animalCrossingLayoutAppliedAfterBoot = false
        NativeLibrary.reloadSettings()
        NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
        NativeLibrary.swapScreens(previousSwap, displayRotation())
        EmulationMenuSettings.swapScreens = previousSwap
    }

    companion object {
        private val animalCrossingNewLeafTitleIds = setOf(
            0x0004000000086300L, // New Leaf - North America
            0x0004000000086400L, // New Leaf - Europe/Australia
            0x0004000000086200L, // New Leaf - Japan
            0x0004000000198E00L, // Welcome amiibo - North America
            0x0004000000198F00L, // Welcome amiibo - Europe/Australia
            0x0004000000198D00L // Welcome amiibo - Japan
        )

        fun isAnimalCrossingNewLeaf(titleId: Long): Boolean =
            titleId in animalCrossingNewLeafTitleIds
    }

    fun changeSecondaryOrientation(layoutOption: Int) {
        CitraSettings.activeSettings.setByCurrentState(
            IntSetting.SECONDARY_DISPLAY_LAYOUT,
            layoutOption
        )
        SettingsFile.saveSetting(IntSetting.SECONDARY_DISPLAY_LAYOUT, CitraSettings.activeSettings)
        NativeLibrary.reloadSettings()
        NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
    }

    fun enableSecondaryDisplay(layoutOption: Int) {
        CitraSettings.activeSettings.setByCurrentState(
            BooleanSetting.ENABLE_SECONDARY_DISPLAY,
            true
        )
        SettingsFile.saveSetting(
            BooleanSetting.ENABLE_SECONDARY_DISPLAY,
            CitraSettings.activeSettings
        )
        changeSecondaryOrientation(layoutOption)
    }

    fun disableSecondaryDisplay() {
        CitraSettings.activeSettings.setByCurrentState(
            BooleanSetting.ENABLE_SECONDARY_DISPLAY,
            false
        )
        SettingsFile.saveSetting(
            BooleanSetting.ENABLE_SECONDARY_DISPLAY,
            CitraSettings.activeSettings
        )
    }

    fun toggleScreenUpright() {
        val uprightBoolean = CitraSettings.activeSettings.get(BooleanSetting.UPRIGHT_SCREEN)
        CitraSettings.activeSettings.setByCurrentState(
            BooleanSetting.UPRIGHT_SCREEN,
            !uprightBoolean
        )
        SettingsFile.saveSetting(BooleanSetting.UPRIGHT_SCREEN, CitraSettings.activeSettings)
        NativeLibrary.reloadSettings()
        NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
    }
}
