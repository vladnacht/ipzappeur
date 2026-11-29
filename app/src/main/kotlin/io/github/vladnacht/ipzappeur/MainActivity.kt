package io.github.vladnacht.ipzappeur

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.ui.theme.IpzTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IpzTheme {
                Text("IPZappeur")
            }
        }
    }
}
