package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.EditorToolTab
import com.example.data.configureAppCheck
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.StandaloneAiStudioScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.theme.CineCutTheme
import com.example.viewmodel.CineCutViewModel

private const val ROUTE_STUDIO_HOME = "studio_home"
private const val ROUTE_EDITOR = "editor/{openAi}/{aiTab}"
private const val ROUTE_AI_HUB = "ai_hub/{aiTab}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CineCutTheme {
                val navController = rememberNavController()
                val cineCutViewModel: CineCutViewModel = viewModel()
                val projects by cineCutViewModel.projects.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_STUDIO_HOME
                ) {
                    composable(ROUTE_STUDIO_HOME) {
                        StudioHomeScreen(
                            projects = projects,
                            templates = cineCutViewModel.templates,
                            onCreateProjectFromMedia = { uris, template, tab ->
                                cineCutViewModel.createNewProject(uris, template, tab) {
                                    val openAi = tab == EditorToolTab.AI
                                    navController.navigate("editor/$openAi/1")
                                }
                            },
                            onOpenProject = { projectId, tab ->
                                cineCutViewModel.openProject(projectId, tab)
                                navController.navigate("editor/false/0")
                            },
                            onDeleteProject = { projectId ->
                                cineCutViewModel.deleteProject(projectId)
                            },
                            onOpenStandaloneAi = { tabIdx ->
                                navController.navigate("ai_hub/$tabIdx")
                            }
                        )
                    }

                    composable(
                        route = ROUTE_EDITOR,
                        arguments = listOf(
                            navArgument("openAi") { type = NavType.BoolType },
                            navArgument("aiTab") { type = NavType.IntType }
                        )
                    ) { backStackEntry ->
                        val openAi = backStackEntry.arguments?.getBoolean("openAi") ?: false
                        val aiTab = backStackEntry.arguments?.getInt("aiTab") ?: 0
                        EditorScreen(
                            viewModel = cineCutViewModel,
                            initialAiSheetOpen = openAi,
                            initialAiSheetTab = aiTab,
                            onBackToStudio = {
                                navController.popBackStack(ROUTE_STUDIO_HOME, inclusive = false)
                            }
                        )
                    }

                    composable(
                        route = ROUTE_AI_HUB,
                        arguments = listOf(
                            navArgument("aiTab") { type = NavType.IntType }
                        )
                    ) { backStackEntry ->
                        val aiTab = backStackEntry.arguments?.getInt("aiTab") ?: 0
                        StandaloneAiStudioScreen(
                            viewModel = cineCutViewModel,
                            initialTab = aiTab,
                            onBack = { navController.popBackStack() },
                            onOpenEditorWithAiAsset = {
                                navController.navigate("editor/false/0") {
                                    popUpTo(ROUTE_STUDIO_HOME)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
