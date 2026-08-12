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
import com.example.mandyregatta.ui.screens.PolarEditScreen
import com.example.mandyregatta.ui.screens.RaceScreen
import com.example.mandyregatta.ui.screens.StartLineSetupScreen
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
                    NavHost(navController = navController, startDestination = "boat_list") {

                        composable("boat_list") {
                            BoatListScreen(
                                onNavigateToPolarEdit = { boatId ->
                                    navController.navigate("polar_edit/$boatId")
                                },
                                onNavigateToRaceSetup = { boatId ->
                                    navController.navigate("race?boatId=$boatId")
                                }
                            )
                        }

                        composable("polar_edit/{boatId}") { backStackEntry ->
                            val boatId = backStackEntry.arguments?.getString("boatId") ?: ""
                            PolarEditScreen(
                                boatId = boatId,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("race_setup/{boatId}") { backStackEntry ->
                            val boatId = backStackEntry.arguments?.getString("boatId") ?: ""
                            StartLineSetupScreen(
                                boatId = boatId,
                                onBack = { navController.popBackStack() },
                                onNavigateToRace = {
                                    navController.navigate("race?boatId=$boatId")
                                }
                            )
                        }

                        composable(
                            route = "race?boatId={boatId}",
                            arguments = listOf(navArgument("boatId") { defaultValue = "" })
                        ) { backStackEntry ->
                            val boatId = backStackEntry.arguments?.getString("boatId") ?: ""
                            RaceScreen(
                                boatId = boatId,
                                onBack = { navController.popBackStack() }
                            )
                        }

                    }
                }
            }
        }
    }
}