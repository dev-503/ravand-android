package ir.ravand.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import ir.ravand.app.ui.RavandTheme
import ir.ravand.app.v2.ApiClient
import ir.ravand.app.v2.SessionStore
import ir.ravand.app.v2.ui.AdminAppRoot
import ir.ravand.app.v2.ui.EmployeeAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionStore(applicationContext)
        val api = ApiClient(session)

        setContent {
            var themeId by remember { mutableStateOf(session.theme) }
            var fontId by remember { mutableStateOf(session.font) }

            RavandTheme(themeId = themeId, fontId = fontId) {
                Surface(Modifier.fillMaxSize()) {
                    if (BuildConfig.IS_ADMIN) {
                        AdminAppRoot(
                            session = session,
                            api = api,
                            onThemeChanged = { t, f ->
                                themeId = t
                                fontId = f
                            },
                        )
                    } else {
                        EmployeeAppRoot(
                            session = session,
                            api = api,
                        )
                    }
                }
            }
        }
    }
}
