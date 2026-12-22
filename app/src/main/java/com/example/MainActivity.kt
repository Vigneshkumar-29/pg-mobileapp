package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.PgDatabase
import com.example.data.model.ThemeMode
import com.example.data.repository.PgRepository
import com.example.ui.NestPgApp
import com.example.ui.theme.NestPgTheme
import com.example.ui.viewmodel.DemoSessionHandle
import com.example.ui.viewmodel.PgViewModel
import com.example.ui.viewmodel.PgViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = PgDatabase.getInstance(applicationContext)
        val repository = PgRepository(database.pgDao(), isDemoSandbox = false)
        val demoSessionFactory: (() -> DemoSessionHandle)? = if (BuildConfig.DEBUG) {
            {
                val demoDb = PgDatabase.createInMemoryDemoInstance(applicationContext)
                DemoSessionHandle(
                    repository = PgRepository(demoDb.pgDao(), isDemoSandbox = true),
                    close = { demoDb.close() }
                )
            }
        } else {
            null
        }
        val viewModelFactory = PgViewModelFactory(repository, demoSessionFactory)

        setContent {
            val pgViewModel: PgViewModel = viewModel(factory = viewModelFactory)
            val uiState by pgViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (uiState.profile.appThemeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            NestPgTheme(darkTheme = useDarkTheme) {
                NestPgApp(viewModel = pgViewModel)
            }
        }
    }
}
