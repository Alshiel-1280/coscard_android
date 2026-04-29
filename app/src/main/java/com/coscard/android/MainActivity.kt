package com.coscard.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.coscard.android.ui.CosCardApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as CosCardApplication).repository
        setContent {
            CosCardApp(repository = repository)
        }
    }
}
