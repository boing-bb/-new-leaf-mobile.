// Copyright 2023-2026 Citra Emulator Project / Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

package org.citra.citra_emu.utils

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import org.citra.citra_emu.CitraApplication
import org.citra.citra_emu.NativeLibrary
import org.citra.citra_emu.utils.PermissionsHandler.hasWriteAccess

/**
 * A service that spawns its own thread in order to copy several binary and shader files
 * from the Citra APK to the external file system.
 */
object DirectoryInitialization {
    private const val SYS_DIR_VERSION = "sysDirectoryVersion"

    @Volatile
    private var directoryState: DirectoryInitializationState? = null
    var userPath: String? = null
    val internalUserPath: String
        get() = CitraApplication.appContext.filesDir.canonicalPath
    private val isCitraDirectoryInitializationRunning = AtomicBoolean(false)

    val context: Context get() = CitraApplication.appContext

    @JvmStatic
    fun start(): DirectoryInitializationState? {
        if (!isCitraDirectoryInitializationRunning.compareAndSet(false, true)) {
            return null
        }

        if (directoryState != DirectoryInitializationState.CITRA_DIRECTORIES_INITIALIZED) {
            directoryState = if (hasWriteAccess(context)) {
                if (setCitraUserDirectory()) {
                    CitraApplication.documentsTree.setRoot(Uri.parse(userPath))
                    installBundledMods(context)
                    NativeLibrary.createLogFile()
                    NativeLibrary.logUserDirectory(userPath.toString())
                    NativeLibrary.createConfigFile()
                    GpuDriverHelper.initializeDriverParameters()
                    DirectoryInitializationState.CITRA_DIRECTORIES_INITIALIZED
                } else {
                    DirectoryInitializationState.CANT_FIND_EXTERNAL_STORAGE
                }
            } else {
                DirectoryInitializationState.EXTERNAL_STORAGE_PERMISSION_NEEDED
            }
        }
        isCitraDirectoryInitializationRunning.set(false)
        return directoryState
    }

    /**
     * Installs the bundled New Leaf mod tree into Azahar's load directory.
     *
     * APK assets are copied through DocumentsTree because the selected user directory
     * is a Storage Access Framework tree URI, not a normal filesystem path.
     */
    private fun installBundledMods(context: Context) {
        val assetRoot = "newleaf_mods"
        try {
            val entries = context.assets.list(assetRoot)
            if (entries.isNullOrEmpty()) return
            copyAssetTreeToDocuments(assetRoot, "/load/mods", context)
            Log.info("[DirectoryInitialization] Bundled New Leaf mods installed")
        } catch (e: Exception) {
            Log.error("[DirectoryInitialization] Failed to install bundled New Leaf mods: ${e.message}")
        }
    }

    private fun copyAssetTreeToDocuments(assetPath: String, targetPath: String, context: Context) {
        val entries = context.assets.list(assetPath)
        if (!entries.isNullOrEmpty()) {
            if (CitraApplication.documentsTree.folderUriHelper(targetPath, true) == null) {
                throw IOException("Cannot create mod directory: $targetPath")
            }
            for (entry in entries) {
                copyAssetTreeToDocuments(
                    "$assetPath/$entry",
                    "$targetPath/$entry",
                    context
                )
            }
            return
        }

        val parentPath = targetPath.substringBeforeLast('/')
        val filename = targetPath.substringAfterLast('/')
        if (CitraApplication.documentsTree.folderUriHelper(parentPath, true) == null) {
            throw IOException("Cannot create mod directory: $parentPath")
        }

        // Preserve existing user files. If an earlier installation was interrupted after
        // creating a file but before writing its bytes, retry the empty file instead of
        // treating it as a completed installation.
        val fileExists = CitraApplication.documentsTree.exists(targetPath)
        if (fileExists && CitraApplication.documentsTree.getFileSize(targetPath) > 0L) return
        if (!fileExists &&
            !CitraApplication.documentsTree.createFile(parentPath, filename)
        ) {
            throw IOException("Cannot create mod file: $targetPath")
        }

        val destinationUri = CitraApplication.documentsTree.getUri(targetPath)
        if (destinationUri == Uri.EMPTY) {
            throw IOException("Cannot resolve mod file: $targetPath")
        }

        context.assets.open(assetPath).use { input ->
            val output = context.contentResolver.openOutputStream(destinationUri, "wt")
                ?: throw IOException("Cannot open mod file for writing: $targetPath")
            output.use { input.copyTo(it) }
        }
    }

    private fun deleteDirectoryRecursively(file: File) {
        if (file.isDirectory) {
            for (child in file.listFiles()!!) {
                deleteDirectoryRecursively(child)
            }
        }
        file.delete()
    }

    @JvmStatic
    fun areCitraDirectoriesReady(): Boolean =
        directoryState == DirectoryInitializationState.CITRA_DIRECTORIES_INITIALIZED

    fun resetCitraDirectoryState() {
        directoryState = null
        isCitraDirectoryInitializationRunning.compareAndSet(true, false)
    }

    val userDirectory: String?
        get() {
            checkNotNull(directoryState) {
                "DirectoryInitialization has to run at least once!"
            }
            check(!isCitraDirectoryInitializationRunning.get()) {
                "DirectoryInitialization has to finish running first!"
            }
            return userPath
        }

    fun setCitraUserDirectory(): Boolean {
        val dataPath = PermissionsHandler.citraDirectory
        if (dataPath.toString().isNotEmpty()) {
            userPath = dataPath.toString()
            android.util.Log.d("[Azahar Frontend]", "[DirectoryInitialization] User Dir: $userPath")
            return true
        }
        return false
    }

    private fun copyAsset(asset: String, output: File, overwrite: Boolean, context: Context) {
        Log.debug("[DirectoryInitialization] Copying File $asset to $output")
        try {
            if (!output.exists() || overwrite) {
                val inputStream = context.assets.open(asset)
                val outputStream = FileOutputStream(output)
                copyFile(inputStream, outputStream)
                inputStream.close()
                outputStream.close()
            }
        } catch (e: IOException) {
            Log.error("[DirectoryInitialization] Failed to copy asset file: $asset" + e.message)
        }
    }

    private fun copyAssetFolder(
        assetFolder: String,
        outputFolder: File,
        overwrite: Boolean,
        context: Context
    ) {
        Log.debug("[DirectoryInitialization] Copying Folder $assetFolder to $outputFolder")
        try {
            var createdFolder = false
            for (file in context.assets.list(assetFolder)!!) {
                if (!createdFolder) {
                    outputFolder.mkdir()
                    createdFolder = true
                }
                copyAssetFolder(
                    assetFolder + File.separator + file,
                    File(outputFolder, file),
                    overwrite,
                    context
                )
                copyAsset(
                    assetFolder + File.separator + file,
                    File(outputFolder, file),
                    overwrite,
                    context
                )
            }
        } catch (e: IOException) {
            Log.error(
                "[DirectoryInitialization] Failed to copy asset folder: $assetFolder" +
                    e.message
            )
        }
    }

    @Throws(IOException::class)
    private fun copyFile(inputStream: InputStream, outputStream: OutputStream) {
        val buffer = ByteArray(1024)
        var read: Int
        while (inputStream.read(buffer).also { read = it } != -1) {
            outputStream.write(buffer, 0, read)
        }
    }

    enum class DirectoryInitializationState {
        CITRA_DIRECTORIES_INITIALIZED,
        EXTERNAL_STORAGE_PERMISSION_NEEDED,
        CANT_FIND_EXTERNAL_STORAGE
    }
}
