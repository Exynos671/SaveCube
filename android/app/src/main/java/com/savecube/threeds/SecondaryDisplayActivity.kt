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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.savecube.threeds.state.ActiveModal
import com.savecube.threeds.state.AppStateHolder
import com.savecube.threeds.ui.screens.BottomScreenView
import com.savecube.threeds.ui.screens.TopScreenView
import com.savecube.threeds.ui.theme.SaveCubeThreeDsTheme
import java.lang.ref.WeakReference

class SecondaryDisplayActivity : ComponentActivity() {

    private val stateHolder: AppStateHolder
        get() = (application as SaveCubeApp).stateHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instanceRef = WeakReference(this)
        isActive = true
        enableImmersiveFullscreen()

        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                stateHolder.handleBackAction { MainActivity.exitAppSynchronized() }
            }
        })

        val myDisplayId = currentDisplayId()
        val isTopDisplay = myDisplayId == Display.DEFAULT_DISPLAY

        setContent {
            val state by stateHolder.uiState.collectAsState()

            LaunchedEffect(state.effectiveDualScreen) {
                if (!state.effectiveDualScreen) {
                    finish()
                }
            }

            SaveCubeThreeDsTheme(themeId = state.themeId) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isTopDisplay) {
                        TopScreenView(
                            state = state,
                            onOpenCloud = { stateHolder.openModal(ActiveModal.CLOUD_CONFIG) },
                            onOpenSettings = { stateHolder.openModal(ActiveModal.SETTINGS) },
                            onSyncAll = { stateHolder.syncAllSaves() },
                            onTogglePauseSync = { stateHolder.togglePauseSync() },
                            onStopSync = { stateHolder.stopSync() }
                        )
                    } else {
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
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isActive = true
        isForeground = true
        enableImmersiveFullscreen()
        // Symmetrically restore MainActivity on the paired display if the user resumed from Bottom Screen!
        if (stateHolder.uiState.value.effectiveDualScreen && !MainActivity.isForeground) {
            val now = SystemClock.uptimeMillis()
            if (now - MainActivity.lastDualBumpMs > 450L) {
                val myId = currentDisplayId()
                val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
                val other = dm.displays.firstOrNull { it.displayId != myId && it.state != Display.STATE_OFF }
                if (other != null) {
                    MainActivity.lastDualBumpMs = now
                    runCatching {
                        val i = Intent(this, MainActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                            )
                        }
                        val opts = ActivityOptions.makeBasic().setLaunchDisplayId(other.displayId)
                        startActivity(i, opts.toBundle())
                    }
                }
            }
        }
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
        if (!MainActivity.isForeground) {
            stateHolder.onAppBackgrounded()
        }
    }

    override fun onDestroy() {
        isActive = false
        isForeground = false
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_BUTTON_B) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                stateHolder.handleBackAction { MainActivity.exitAppSynchronized() }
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

    private fun currentDisplayId(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.displayId ?: intent.getIntExtra("target_display_id", 2)
        } else {
            intent.getIntExtra("target_display_id", 2)
        }

    private fun requestAllFilesPermission() {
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
        @Volatile var isActive: Boolean = false
        @Volatile var isForeground: Boolean = false
        private var instanceRef: WeakReference<SecondaryDisplayActivity>? = null

        fun closeIfRunning() {
            instanceRef?.get()?.let { act ->
                act.runOnUiThread {
                    if (!act.isFinishing) act.finishAndRemoveTask()
                }
            }
        }
    }
}
