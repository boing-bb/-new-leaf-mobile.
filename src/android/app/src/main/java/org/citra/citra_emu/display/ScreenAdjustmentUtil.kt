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

    // Toggle the lower 3DS display as an overlay on top of the main screen while New Leaf's pocket UI is open.
    fun toggleAnimalCrossingInventoryLayout() {
        if (!isAnimalCrossingNewLeaf(NativeLibrary.getRunningTitleId())) {
            return
        }

        if (NativeLibrary.isPortraitMode()) {
            val currentLayout =
                CitraSettings.activeSettings.get(IntSetting.PORTRAIT_SCREEN_LAYOUT)
            val nextLayout =
                if (currentLayout == PortraitScreenLayout.ANIMAL_CROSSING_OVERLAY.int) {
                    PortraitScreenLayout.TOP_FULL_WIDTH.int
                } else {
                    PortraitScreenLayout.ANIMAL_CROSSING_OVERLAY.int
                }
            changePortraitOrientation(nextLayout)
        } else {
            val currentLayout = CitraSettings.activeSettings.get(IntSetting.SCREEN_LAYOUT)
            val nextLayout = if (currentLayout == ScreenLayout.ANIMAL_CROSSING_OVERLAY.int) {
                ScreenLayout.SINGLE_SCREEN.int
            } else {
                ScreenLayout.ANIMAL_CROSSING_OVERLAY.int
            }
            changeScreenOrientation(nextLayout)
        }
    }

    // Start New Leaf with only the main display; the lower display is composited over it on demand.
    fun prepareAnimalCrossingOverlayLayout(titleId: Long) {
        if (isAnimalCrossingNewLeaf(titleId)) {
            if (NativeLibrary.isPortraitMode()) {
                CitraSettings.activeSettings.setByCurrentState(
                    IntSetting.PORTRAIT_SCREEN_LAYOUT,
                    PortraitScreenLayout.TOP_FULL_WIDTH.int
                )
                SettingsFile.saveSetting(
                    IntSetting.PORTRAIT_SCREEN_LAYOUT,
                    CitraSettings.activeSettings
                )
            } else {
                CitraSettings.activeSettings.setByCurrentState(
                    IntSetting.SCREEN_LAYOUT,
                    ScreenLayout.SINGLE_SCREEN.int
                )
                SettingsFile.saveSetting(IntSetting.SCREEN_LAYOUT, CitraSettings.activeSettings)
            }
        }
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
    
    companion object {
        // New Leaf and Welcome amiibo title IDs for North America, Europe/Australia, and Japan.
        private val animalCrossingNewLeafTitleIds = setOf(
            0x0004000000086300L, // New Leaf - North America
            0x0004000000086400L, // New Leaf - Europe/Australia
            0x0004000000086200L, // New Leaf - Japan
            0x0004000000198E00L, // Welcome amiibo - North America
            0x0004000000198F00L, // Welcome amiibo - Europe/Australia
            0x0004000000198D00L  // Welcome amiibo - Japan
        )

        fun isAnimalCrossingNewLeaf(titleId: Long): Boolean =
            titleId in animalCrossingNewLeafTitleIds
    }
}
