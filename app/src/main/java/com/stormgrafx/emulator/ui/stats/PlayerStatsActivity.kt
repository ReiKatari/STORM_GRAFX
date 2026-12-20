package com.stormgrafx.emulator.ui.stats

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.ui.common.ProvideStormTvMode
import com.stormgrafx.emulator.ui.common.StormBottomBackBar
import com.stormgrafx.emulator.ui.common.StormTvInputDispatcher
import com.stormgrafx.emulator.ui.common.isSoftwareKeyboardVisible
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.library.PlayerStatsDialog
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PlayerStatsActivity : AppCompatActivity() {
    private var activeFocusManager: FocusManager? = null

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        imeVisibleProvider = { isSoftwareKeyboardVisible(window.decorView) },
        onBack = {
            finish()
            true
        },
    )

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, PlayerStatsActivity::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)
        AppThemeManager.applyImmersiveFullscreen(this)

        setContent {
            StormWatermelonTheme {
                ProvideStormTvMode {
                    val focusManager = LocalFocusManager.current
                    SideEffect { activeFocusManager = focusManager }

                    val roms by GrafxPrefs.cachedRomsFlow.collectAsState()
                    val boxArtMap = remember { mutableStateMapOf<String, String>() }
                    LaunchedEffect(roms) {
                        val loaded = withContext(Dispatchers.IO) {
                            buildMap {
                                for (rom in roms) {
                                    BoxArtRepository.getCachedBoxArtPath(this@PlayerStatsActivity, rom)?.let {
                                        put(rom.uriString, it)
                                    }
                                }
                            }
                        }
                        boxArtMap.clear()
                        boxArtMap.putAll(loaded)
                    }

                    val colors = watermelon
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.bg),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BarChart,
                                    contentDescription = null,
                                    tint = colors.green,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.menu_player_stats),
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        PlayerStatsDialog(
                            roms = roms,
                            boxArtMap = boxArtMap,
                            onDismiss = { finish() },
                        )

                        StormBottomBackBar(
                            onBack = { finish() },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.dispatchKeyEvent(event)
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.dispatchGenericMotionEvent(event)
        return tvInputDispatcher.dispatchGenericMotionEvent(event) { super.dispatchGenericMotionEvent(it) }
    }
}
