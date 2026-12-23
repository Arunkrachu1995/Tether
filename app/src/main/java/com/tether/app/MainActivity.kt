package com.tether.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.tether.app.ui.navigation.TetherNavGraph
import com.tether.app.ui.theme.TetherTheme
import com.tether.app.viewmodel.TetherViewModel

class MainActivity : ComponentActivity() {
    private val vm: TetherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(vm)
        setContent {
            TetherTheme {
                TetherNavGraph()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        vm.lockStealthVault()
    }
}
