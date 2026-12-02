package com.kynv1.supercar.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute

@Composable
fun SuperCarNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(navController = navController, startDestination = Booking, modifier = modifier) {
        composable<Booking> { Placeholder("Booking") }
        composable<WaitingDriver> { entry ->
            Placeholder("WaitingDriver ${entry.toRoute<WaitingDriver>().tripId}")
        }
        composable<TripDetail> { entry ->
            Placeholder("TripDetail ${entry.toRoute<TripDetail>().tripId}")
        }
        composable<Rating> { entry ->
            Placeholder("Rating ${entry.toRoute<Rating>().tripId}")
        }
        composable<Tracking> { entry ->
            Placeholder("Tracking ${entry.toRoute<Tracking>().shareToken}")
        }
    }
}

/** Temporary destination body; replaced by real screens in later phases. */
@Composable
private fun Placeholder(label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(label) }
}
