package com.lebaillyapp.atlaskitpoc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.lebaillyapp.atlaskitpoc.ui.screen.AtlasFlipbookScreen
import com.lebaillyapp.atlaskitpoc.ui.screen.AtlasInspectorScreen
import com.lebaillyapp.atlaskitpoc.ui.theme.AtlasKitPoCTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AtlasKitPoCTheme {
                AtlasFlipbookScreen(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
