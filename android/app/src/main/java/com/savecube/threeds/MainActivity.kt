package com.savecube.threeds

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.savecube.threeds.model.LayoutMode
import com.savecube.threeds.state.ActiveModal
import com.savecube.threeds.state.AppStateHolder
import com.savecube.threeds.ui.screens.ActiveModalOverlay
import com.savecube.threeds.ui.screens.BottomScreenView
import com.savecube.threeds.ui.screens.SingleScreenView
import com.savecube.threeds.ui.screens.TopScreenView
import com.savecube.threeds.ui.theme.SaveCubeThreeDsTheme

class MainActivity : ComponentActivity() {

    private val stateHolder: AppStateHolder
        get() = (application as SaveCubeApp).stateHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instanceRef = java.lang.ref.WeakReference(this)
        enableImmersiveFullscreen()
        applyIntentOverrides(intent)

        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                stateHolder.handleBackAction { exitAppSynchronized() }
            }
        })

        val currentDisplayId = currentDisplayId()
        val otherDisplay = findPairedDisplay(currentDisplayId)
        stateHolder.setHasSecondaryDisplay(otherDisplay != null)

        stateHolder.onLayoutModeChangedCallback = {
            syncSecondaryDisplayWindow(forceBringToFront = true)
        }

        setContent {
            val state by stateHolder.uiState.collectAsState()
            val isTopDisplay = currentDisplayId == Display.DEFAULT_DISPLAY

            LaunchedEffect(state.effectiveDualScreen) {
                syncSecondaryDisplayWindow(forceBringToFront = false)
            }

            SaveCubeThreeDsTheme(themeId = state.themeId) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (state.effectiveDualScreen && isTopDisplay) {
                        TopScreenView(
                            state = state,
                            onOpenCloud = { stateHolder.openModal(ActiveModal.CLOUD_CONFIG) },
                            onOpenSettings = { stateHolder.openModal(ActiveModal.SETTINGS) },
                            onSyncAll = { stateHolder.syncAllSaves() },
                            onTogglePauseSync = { stateHolder.togglePauseSync() },
                            onStopSync = { stateHolder.stopSync() }
                        )
                    } else if (state.effectiveDualScreen && !isTopDisplay) {
                        BottomScreenView(
                            state = state,
                            onRequestStoragePermission = { requestAllFilesPermission() },
                            onSelectFolder = { stateHolder.selectFolder(it) },
                            onOpenConsole = { stateHolder.openConsoleFolder(it) },
                            onCloseConsole = { stateHolder.closeConsoleFolder() },
                            onSelectSave = { stateHolder.selectSave(it) },
                            onOpenGameGroupDetail = { stateHolder.openGameGroupDetail(it) },
                            onSmartSyncGameGroup = { stateHolder.smartSyncGameGroup(it) },
                            onSyncConsole = { stateHolder.syncConsole(it) },
                            onSyncAll = { stateHolder.syncAllSaves() },
                            onRefresh = { stateHolder.refreshAll(connectCloud = true, userInitiated = true) },
                            onCycleZoom = { stateHolder.cycleGridDensity(1) },
                            onOpenModal = { stateHolder.openModal(it) },
                            onSetFilter = { stateHolder.setSyncFilter(it) },
                            onToggleShowPrepackaged = { stateHolder.toggleShowPrepackaged() },
                            onTogglePauseSync = { stateHolder.togglePauseSync() },
                            onStopSync = { stateHolder.stopSync() },
                            onGridColumnsChanged = { stateHolder.currentGridColumns = it }
                        )
                        BoundModalOverlay(stateHolder = stateHolder, onGrantPerm = { requestAllFilesPermission() })
                    } else {
                        SingleScreenView(
                            state = state,
                            onRequestStoragePermission = { requestAllFilesPermission() },
                            onSelectFolder = { stateHolder.selectFolder(it) },
                            onOpenConsole = { stateHolder.openConsoleFolder(it) },
                            onCloseConsole = { stateHolder.closeConsoleFolder() },
                            onSelectSave = { stateHolder.selectSave(it) },
                            onOpenGameGroupDetail = { stateHolder.openGameGroupDetail(it) },
                            onSmartSyncGameGroup = { stateHolder.smartSyncGameGroup(it) },
                            onSyncConsole = { stateHolder.syncConsole(it) },
                            onSyncAll = { stateHolder.syncAllSaves() },
                            onRefresh = { stateHolder.refreshAll(connectCloud = true, userInitiated = true) },
                            onCycleZoom = { stateHolder.cycleGridDensity(1) },
                            onOpenModal = { stateHolder.openModal(it) },
                            onSetFilter = { stateHolder.setSyncFilter(it) },
                            onToggleShowPrepackaged = { stateHolder.toggleShowPrepackaged() },
                            onTogglePauseSync = { stateHolder.togglePauseSync() },
                            onStopSync = { stateHolder.stopSync() },
                            onGridColumnsChanged = { stateHolder.currentGridColumns = it }
                        )
                        BoundModalOverlay(stateHolder = stateHolder, onGrantPerm = { requestAllFilesPermission() })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyIntentOverrides(intent)
        syncSecondaryDisplayWindow(forceBringToFront = true)
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
        lastDisplayId = currentDisplayId()
        enableImmersiveFullscreen()
        stateHolder.updateStoragePermissionState()
        val other = findPairedDisplay(currentDisplayId())
        stateHolder.setHasSecondaryDisplay(other != null)
        // Always restore the paired secondary display when returning from desktop / recents!
        syncSecondaryDisplayWindow(forceBringToFront = true)
        // Automatically rescan newly saved emulator progress when returning from background!
        stateHolder.onAppForegrounded()
    }

    override fun onPause() {
        super.onPause()
        isForeground = false
    }

    override fun onStop() {
        super.onStop()
        isForeground = false
        if (!SecondaryDisplayActivity.isForeground) {
            stateHolder.onAppBackgrounded()
        }
    }

    override fun onDestroy() {
        isForeground = false
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_BUTTON_B) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                stateHolder.handleBackAction { exitAppSynchronized() }
            }
            return true
        }
        if (isHandledGamepadKey(code)) {
            val modalOpen = stateHolder.uiState.value.activeModal != ActiveModal.NONE
            if (!modalOpen) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    val handled = stateHolder.handleKeyDown(code, stateHolder.currentGridColumns)
                    if (handled) return true
                } else if (event.action == KeyEvent.ACTION_UP) {
                    return true
                }
            } else if (code == KeyEvent.KEYCODE_ESCAPE) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    stateHolder.closeModal()
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val isJoystick = (ev.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (ev.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (isJoystick && ev.action == MotionEvent.ACTION_MOVE) {
            val leftTrig = maxOf(
                ev.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                ev.getAxisValue(MotionEvent.AXIS_BRAKE)
            )
            val rightTrig = maxOf(
                ev.getAxisValue(MotionEvent.AXIS_RTRIGGER),
                ev.getAxisValue(MotionEvent.AXIS_GAS)
            )
            stateHolder.handleGamepadTriggers(leftTrig, rightTrig)

            val axisX = ev.getAxisValue(MotionEvent.AXIS_X)
            val axisY = ev.getAxisValue(MotionEvent.AXIS_Y)
            val hatX = ev.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = ev.getAxisValue(MotionEvent.AXIS_HAT_Y)
            if (stateHolder.handleGamepadAxis(axisX, axisY, hatX, hatY)) {
                return true
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    private fun applyIntentOverrides(intent: Intent?) {
        val modeStr = intent?.getStringExtra("force_layout_mode")
        if (!modeStr.isNullOrBlank()) {
            stateHolder.setLayoutMode(LayoutMode.fromId(modeStr))
        }
        val openConsoleStr = intent?.getStringExtra("open_console")
        if (!openConsoleStr.isNullOrBlank()) {
            if (openConsoleStr == "HOME") {
                stateHolder.closeConsoleFolder()
            } else {
                stateHolder.openConsoleFolder(com.savecube.threeds.model.ConsoleType.fromId(openConsoleStr))
            }
        }
        val modalStr = intent?.getStringExtra("open_modal")
        if (!modalStr.isNullOrBlank()) {
            val modal = when (modalStr.lowercase()) {
                "cloud" -> ActiveModal.CLOUD_CONFIG
                "settings" -> ActiveModal.SETTINGS
                "logs" -> ActiveModal.LOGS_AND_DEVICES
                "none" -> ActiveModal.NONE
                else -> null
            }
            if (modal != null) stateHolder.openModal(modal)
        }
    }

    private fun syncSecondaryDisplayWindow(forceBringToFront: Boolean) {
        val s = stateHolder.uiState.value
        val curId = currentDisplayId()
        val other = findPairedDisplay(curId)
        if (s.effectiveDualScreen && other != null) {
            val now = SystemClock.uptimeMillis()
            val needsRestore = !SecondaryDisplayActivity.isForeground || !SecondaryDisplayActivity.isActive
            if ((needsRestore || forceBringToFront) && (now - lastDualBumpMs > 450L)) {
                lastDualBumpMs = now
                launchSecondaryOn(other.displayId)
            }
        } else {
            SecondaryDisplayActivity.closeIfRunning()
        }
    }

    private fun launchSecondaryOn(targetDisplayId: Int) {
        runCatching {
            val intent = Intent(this, SecondaryDisplayActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
                putExtra("target_display_id", targetDisplayId)
            }
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(targetDisplayId)
            startActivity(intent, options.toBundle())
        }
    }

    private fun currentDisplayId(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.displayId
        }

    private fun findPairedDisplay(currentId: Int): Display? {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return dm.displays.firstOrNull { d ->
            d.displayId != currentId && d.state != Display.STATE_OFF
        }
    }

    fun requestAllFilesPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    companion object {
        @Volatile var isForeground: Boolean = false
        @Volatile var lastDisplayId: Int = Display.DEFAULT_DISPLAY
        @Volatile var lastDualBumpMs: Long = 0L
        private var instanceRef: java.lang.ref.WeakReference<MainActivity>? = null

        fun exitAppSynchronized() {
            lastDualBumpMs = SystemClock.uptimeMillis() + 1500L
            SecondaryDisplayActivity.closeIfRunning()
            instanceRef?.get()?.let { act ->
                act.runOnUiThread {
                    if (!act.isFinishing) {
                        act.finishAndRemoveTask()
                    }
                }
            }
        }
    }
}

fun isHandledGamepadKey(keyCode: Int): Boolean = keyCode in setOf(
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_BUTTON_A,
    KeyEvent.KEYCODE_BUTTON_B,
    KeyEvent.KEYCODE_BUTTON_X,
    KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_BUTTON_L1,
    KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_BUTTON_L2,
    KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_START,
    KeyEvent.KEYCODE_BUTTON_SELECT,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_BACK,
    KeyEvent.KEYCODE_ESCAPE
)

@Composable
fun BoundModalOverlay(
    stateHolder: AppStateHolder,
    onGrantPerm: () -> Unit
) {
    val state by stateHolder.uiState.collectAsState()
    ActiveModalOverlay(
        state = state,
        onClose = { stateHolder.closeModal() },
        onSaveCloudConfig = { stateHolder.saveCloudConfig(it, testAfter = true) },
        onTestCloudConfig = { stateHolder.testCloudConnectionOnly(it) },
        onStartOneDriveLogin = { cid, base -> stateHolder.startOneDriveDeviceLogin(cid, base) },
        onUploadSave = { stateHolder.uploadSingleSave(it) },
        onDownloadSave = { entry, ver -> stateHolder.downloadSingleSave(entry, ver) },
        onUploadGameGroup = { stateHolder.uploadGameGroup(it) },
        onDownloadGameGroup = { stateHolder.downloadGameGroup(it) },
        onDeleteCloudOnly = { stateHolder.deleteCloudOnly(it) },
        onDeleteLocalOnly = { stateHolder.deleteLocalOnly(it) },
        onDeleteBoth = { stateHolder.deleteBothLocalAndCloud(it) },
        onRestoreLocalBackup = { entry, bk -> stateHolder.restoreFromLocalBackup(entry, bk) },
        onToggleSavePlayed = { stateHolder.toggleSavePlayedStatus(it) },
        onSetTheme = { stateHolder.setTheme(it) },
        onSetLayoutMode = { stateHolder.setLayoutMode(it) },
        onAddCustomPath = { c, l, p, d -> stateHolder.addCustomPath(c, l, p, d) },
        onRemoveCustomPath = { stateHolder.removeCustomPath(it) },
        onSetSearchQuery = { stateHolder.setSearchQuery(it) },
        onSetFilter = { stateHolder.setSyncFilter(it) },
        onRequestStoragePermission = onGrantPerm
    )
}
