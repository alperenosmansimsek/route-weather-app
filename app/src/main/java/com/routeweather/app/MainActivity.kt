package com.routeweather.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.routeweather.app.ui.DetailsScreen
import com.routeweather.app.ui.Fmt
import com.routeweather.app.ui.SearchScreen
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // OpenStreetMap tile policy: identify the app; keep the tile cache in app storage (no permissions needed)
        Configuration.getInstance().apply {
            load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
            userAgentValue = "$packageName/${BuildConfigCompat.versionName(this@MainActivity)}"
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1565C0),
                    secondary = Color(0xFF00897B),
                    error = Color(0xFFD32F2F),
                ),
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Fmt.s = vm.s // date/duration texts follow the chosen language
                    val details = vm.detailsIndex
                    if (details != null) {
                        BackHandler { vm.closeDetails() }
                        DetailsScreen(vm, details)
                    } else {
                        SearchScreen(vm)
                    }
                }
            }
        }
    }
}

private object BuildConfigCompat {
    fun versionName(a: ComponentActivity): String = try {
        a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "1.0"
    } catch (e: Exception) {
        "1.0"
    }
}
