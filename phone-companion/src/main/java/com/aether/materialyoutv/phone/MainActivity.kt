package com.aether.materialyoutv.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.aether.materialyoutv.phone.ui.CompanionApp
import com.aether.materialyoutv.phone.ui.CompanionTheme

class MainActivity : ComponentActivity() {

    private val viewModel: PhoneViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompanionTheme {
                CompanionApp(viewModel)
            }
        }
    }
}
