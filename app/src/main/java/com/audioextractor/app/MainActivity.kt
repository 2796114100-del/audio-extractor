package com.audioextractor.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.audioextractor.app.data.AudioLibrary
import com.audioextractor.app.extract.ExtractScreen
import com.audioextractor.app.library.LibraryScreen
import com.audioextractor.app.player.PlaybackManager
import com.audioextractor.app.player.PlayerScreen
import com.audioextractor.app.ui.theme.AudioExtractorTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        AudioLibrary.init(this)
        PlaybackManager.init(this)
        requestNotificationPermissionIfNeeded()

        setContent {
            AudioExtractorTheme {
                AppNavHost()
            }
        }
    }

    /** Android 13+ 需要通知权限才能显示锁屏媒体控制 */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            val launcher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

object Routes {
    const val LIBRARY = "library"
    const val EXTRACT = "extract?uri={uri}"
    const val PLAYER = "player"
    fun extract(uri: String) = "extract?uri=${android.net.Uri.encode(uri)}"
}

@Composable
fun AppNavHost(nav: NavHostController = rememberNavController()) {
    NavHost(navController = nav, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) { LibraryScreen(nav = nav) }
        composable(Routes.EXTRACT) { entry ->
            val uri = entry.arguments?.getString("uri")?.let { android.net.Uri.parse(it) }
            ExtractScreen(nav = nav, sourceUri = uri)
        }
        composable(Routes.PLAYER) { PlayerScreen(nav = nav) }
    }
}
