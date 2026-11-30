package ca.tommysanterre.snackloop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Privacy rationale screen shown by Android Health Connect settings when inspecting
 * why Hyperbolic Time Chamber requests read access to exercise and heart-rate records.
 */
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HyperbolicTheme {
                Scaffold { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            "Health Connect Privacy",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            "Hyperbolic Time Chamber reads your cardio workouts, heart rate, distance, and calories from Health Connect solely to log your sessions automatically inside this offline app.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            "All health data stays strictly on your device in the app's local database. Nothing is uploaded, shared, or sent to any server unless you explicitly tap Copy history to copy your own Markdown summary.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { finish() }) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}
