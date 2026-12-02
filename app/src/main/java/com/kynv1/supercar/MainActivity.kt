package com.kynv1.supercar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.kynv1.supercar.ui.navigation.SuperCarNavHost
import com.kynv1.supercar.ui.theme.SuperCarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SuperCarTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SuperCarNavHost(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}
