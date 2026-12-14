
package com.team.digitaldetox

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.team.digitaldetox.debug.DebugWebServer
import com.team.digitaldetox.feature.world.ResidentStock
import com.team.digitaldetox.navigation.AppNavGraph
import com.team.digitaldetox.ui.theme.DigitalDetoxTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            DebugWebServer.startIfNotRunning(this)
        }

        setContent {
            DigitalDetoxTheme {
                AppNavGraph()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Village residents give gifts only on days the app is opened.
        ResidentStock.recordVisit(this)
    }
}
