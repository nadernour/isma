package app.isma

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.isma.ui.IsmaApp
import app.isma.ui.IsmaTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLanguage().withAppTheme())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        // The app draws the color behind the system's buttons itself, see IsmaApp
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)
        if (appTheme == AppTheme.BLACK) window.setBackgroundDrawable(Color.BLACK.toDrawable())
        setContent {
            val theme by remember { appThemes }.collectAsStateWithLifecycle(appTheme)
            IsmaTheme(isBlack = theme == AppTheme.BLACK) {
                IsmaApp()
            }
        }
    }
}
