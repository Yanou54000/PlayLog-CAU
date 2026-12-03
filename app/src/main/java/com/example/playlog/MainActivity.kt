package com.example.playlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.playlog.ui.PlayLogApp
import com.example.playlog.ui.theme.PlayLogTheme
import com.google.firebase.FirebaseApp

class MainActivity : ComponentActivity() {
    /**
     * Starts the app. Shows PlayLog, or a message when app/google-services.json is missing.
     *
     * @param savedInstanceState state saved by Android, not used
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val firebaseReady = FirebaseApp.getApps(this).isNotEmpty()
        setContent {
            PlayLogTheme {
                if (firebaseReady) {
                    PlayLogApp()
                } else {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Firebase is not configured. Add app/google-services.json (see README).")
                    }
                }
            }
        }
    }
}
