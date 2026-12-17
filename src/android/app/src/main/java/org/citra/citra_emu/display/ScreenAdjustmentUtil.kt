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
    fun swapScreen() {
        val isEnabled = !EmulationMenuSettings.swapScreens
        val displayRotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display.rotation
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
        EmulationMenuSettings.swapScreens = isEnabled
        NativeLibrary.swapScreens(
            isEnabled,
            displayRotation
        )
        CitraSettings.activeSettings.setByCurrentState(BooleanSetting.SWAP_SCREEN, isEnabled)
        SettingsFile.saveSetting(BooleanSetting.SWAP_SCREEN, CitraSettings.activeSettings)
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

    // Keep both orientation profiles synchronized so Android rotation never falls
    // back to the stacked default layout while New Leaf is running.
    private fun applyAnimalCrossingDisplayMode(showCompactOverlay: Boolean, refreshRenderer: Boolean = true) {
        val landscapeLayout = if (showCompactOverlay) {
            ScreenLayout.ANIMAL_CROSSING_OVERLAY.int
        } else {
            ScreenLayout.ANIMAL_CROSSING_BOTTOM_SCREEN.int
        }
        val portraitLayout = if (showCompactOverlay) {
            PortraitScreenLayout.ANIMAL_CROSSING_OVERLAY.int
        } else {
            PortraitScreenLayout.ANIMAL_CROSSING_BOTTOM_SCREEN.int
        }

        CitraSettings.activeSettings.setByCurrentState(IntSetting.SCREEN_LAYOUT, landscapeLayout)
        CitraSettings.activeSettings.setByCurrentState(
            IntSetting.PORTRAIT_SCREEN_LAYOUT,
            portraitLayout
        )
        SettingsFile.saveSetting(IntSetting.SCREEN_LAYOUT, CitraSettings.activeSettings)
        SettingsFile.saveSetting(IntSetting.PORTRAIT_SCREEN_LAYOUT, CitraSettings.activeSettings)
        if (refreshRenderer) {
            NativeLibrary.reloadSettings()
            NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
        }
    }

    // Returns true while the lower 3DS display is expanded to the full play area.
    fun toggleAnimalCrossingDisplayMode(): Boolean {
        if (!isAnimalCrossingNewLeaf(NativeLibrary.getRunningTitleId())) return false
        val lowerScreenExpanded = if (NativeLibrary.isPortraitMode()) {
            CitraSettings.activeSettings.get(IntSetting.PORTRAIT_SCREEN_LAYOUT) ==
                PortraitScreenLayout.ANIMAL_CROSSING_BOTTOM_SCREEN.int
        } else {
            CitraSettings.activeSettings.get(IntSetting.SCREEN_LAYOUT) ==
                ScreenLayout.ANIMAL_CROSSING_BOTTOM_SCREEN.int
        }
        val showCompactOverlay = lowerScreenExpanded
        applyAnimalCrossingDisplayMode(showCompactOverlay)
        return !showCompactOverlay
    }

    fun prepareAnimalCrossingOverlayLayout(titleId: Long) {
        if (!isAnimalCrossingNewLeaf(titleId)) return
        if (previousAnimalCrossingLandscapeLayout == null) {
            previousAnimalCrossingLandscapeLayout =
                CitraSettings.activeSettings.get(IntSetting.SCREEN_LAYOUT)
            previousAnimalCrossingPortraitLayout =
                CitraSettings.activeSettings.get(IntSetting.PORTRAIT_SCREEN_LAYOUT)
        }
        applyAnimalCrossingDisplayMode(showCompactOverlay = true, refreshRenderer = false)
    }

    // Restore the user's layout preferences after the New Leaf session ends.
    fun restoreAnimalCrossingDisplayLayout() {
        val landscapeLayout = previousAnimalCrossingLandscapeLayout ?: return
        val portraitLayout = previousAnimalCrossingPortraitLayout ?: return
        CitraSettings.activeSettings.setByCurrentState(IntSetting.SCREEN_LAYOUT, landscapeLayout)
        CitraSettings.activeSettings.setByCurrentState(
            IntSetting.PORTRAIT_SCREEN_LAYOUT,
            portraitLayout
        )
        SettingsFile.saveSetting(IntSetting.SCREEN_LAYOUT, CitraSettings.activeSettings)
        SettingsFile.saveSetting(IntSetting.PORTRAIT_SCREEN_LAYOUT, CitraSettings.activeSettings)
        previousAnimalCrossingLandscapeLayout = null
        previousAnimalCrossingPortraitLayout = null
        NativeLibrary.reloadSettings()
        NativeLibrary.updateFramebuffer(NativeLibrary.isPortraitMode())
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
