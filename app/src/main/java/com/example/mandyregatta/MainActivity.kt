package com.example.mandyregatta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.mandyregatta.ui.screens.BoatListScreen
import com.example.mandyregatta.ui.screens.HomeScreen
import com.example.mandyregatta.ui.screens.PolarEditScreen
import com.example.mandyregatta.ui.screens.RaceScreen
import com.example.mandyregatta.ui.screens.RouteRoutingScreen
import com.example.mandyregatta.ui.screens.StartLineSetupScreen
import com.example.mandyregatta.ui.screens.StartingProcedureScreen
import com.example.mandyregatta.ui.theme.MandyRegattaTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            MandyRegattaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    NavHost(
                        navController = navController,
                        startDestination = "home"
                    ) {
                        composable("home") {
                            HomeScreen(
                                onNavigateToStartingProcedure = {
                                    navController.navigate("boat_list")
                                },
                                onNavigateToRouteRouting = {
                                    navController.navigate("route_routing")
                                }
                            )
                        }

                        composable("route_routing") {
                            RouteRoutingScreen(
                                onBack = {
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable("boat_list") {
                            BoatListScreen(
                                onNavigateToPolarEdit = { boatId ->
                                    navController.navigate(
                                        "polar_edit/$boatId"
                                    )
                                },
                                onNavigateToRaceSetup = { boatId ->
                                    // Play nero
                                    navController.navigate(
                                        "race_setup/$boatId"
                                    )
                                },
                                onNavigateToDirectRace = { boatId ->
                                    // Play verde
                                    navController.navigate(
                                        "starting_procedure?boatId=$boatId"
                                    )
                                }
                            )
                        }

                        composable(
                            route = "polar_edit/{boatId}"
                        ) { backStackEntry ->
                            val boatId =
                                backStackEntry.arguments
                                    ?.getString("boatId")
                                    ?: ""

                            PolarEditScreen(
                                boatId = boatId,
                                onBack = {
                                    navController.popBackStack()
                                }
                            )
                        }

                        // Percorso originale del Play nero.
                        composable(
                            route = "race_setup/{boatId}"
                        ) { backStackEntry ->
                            val boatId =
                                backStackEntry.arguments
                                    ?.getString("boatId")
                                    ?: ""

                            StartLineSetupScreen(
                                boatId = boatId,
                                onBack = {
                                    navController.popBackStack()
                                },
                                onNavigateToRace = {
                                    navController.navigate(
                                        "race?boatId=$boatId"
                                    )
                                }
                            )
                        }

                        // Schermata originale aperta dal Play nero.
                        composable(
                            route = "race?boatId={boatId}",
                            arguments = listOf(
                                navArgument("boatId") {
                                    defaultValue = ""
                                }
                            )
                        ) { backStackEntry ->
                            val boatId =
                                backStackEntry.arguments
                                    ?.getString("boatId")
                                    ?: ""

                            RaceScreen(
                                boatId = boatId,
                                onBack = {
                                    navController.popBackStack()
                                }
                            )
                        }

                        // Nuova schermata aperta dal Play verde.
                        composable(
                            route = "starting_procedure?boatId={boatId}",
                            arguments = listOf(
                                navArgument("boatId") {
                                    defaultValue = ""
                                }
                            )
                        ) { backStackEntry ->
                            val boatId =
                                backStackEntry.arguments
                                    ?.getString("boatId")
                                    ?: ""

                            StartingProcedureScreen(
                                boatId = boatId,
                                onBack = {
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}