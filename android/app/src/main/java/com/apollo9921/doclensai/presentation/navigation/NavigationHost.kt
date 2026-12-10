package com.apollo9921.doclensai.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.apollo9921.doclensai.presentation.DocLensScreenRoute

@Composable
fun NavigationHost(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Destination.Home
    ) {
        composable<Destination.Home> {
            DocLensScreenRoute()
        }
        composable<Destination.Chat> {
            //ChatScreen()
        }
    }
}