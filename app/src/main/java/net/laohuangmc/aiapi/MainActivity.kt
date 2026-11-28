package net.laohuangmc.aiapi

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import net.laohuangmc.aiapi.i18n.LanguageManager
import net.laohuangmc.aiapi.ui.AppRoot
import net.laohuangmc.aiapi.ui.theme.AiApiTheme
import net.laohuangmc.aiapi.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    /**
     * 在创建视图之前应用语言配置，确保首次组合时就能拿到正确的字符串资源。
     */
    override fun attachBaseContext(newBase: Context) {
        LanguageManager.init(newBase)
        super.attachBaseContext(LanguageManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as AiApiApp).repository

        setContent {
            val language by LanguageManager.current.collectAsStateWithLifecycle()

            // 当语言变化时，用对应 Locale 的 Context 覆盖本地配置，
            // 这样 stringResource() 与 LocalConfiguration 都会同步更新。
            val base = LocalContext.current
            val localizedContext = remember(language) { LanguageManager.wrap(base) }
            val localizedConfig = remember(language) {
                localizedContext.resources.configuration
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig
            ) {
                AiApiTheme(darkTheme = true) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        val vm: MainViewModel = viewModel(
                            factory = MainViewModel.factory(
                                application = application,
                                repo = repo
                            )
                        )
                        AppRoot(vm)
                    }
                }
            }
        }
    }

    /**
     * 系统配置变化时（如用户改了系统语言），如果当前是「跟随系统」，
     * 需要重建以应用新语言。
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (LanguageManager.current.value == LanguageManager.Option.FOLLOW_SYSTEM) {
            recreate()
        }
    }
}
