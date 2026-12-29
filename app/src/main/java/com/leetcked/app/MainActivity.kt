package com.leetcked.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.leetcked.app.ui.LeetckedApp
import com.leetcked.app.ui.LeetckedViewModel

class MainActivity : ComponentActivity() {
    private val applicationViewModel: LeetckedViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { LeetckedApp(applicationViewModel) }
    }

    override fun onResume() {
        super.onResume()
        applicationViewModel.refresh()
    }
}
