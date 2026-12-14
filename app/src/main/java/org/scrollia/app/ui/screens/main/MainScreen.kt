/**
 * Copyright (c) [2022 - Present] Stɑrry Shivɑm
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.scrollia.app.ui.screens.main

import android.annotation.SuppressLint
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.scrollia.app.MainViewModel
import org.scrollia.app.helpers.NetworkObserver
import org.scrollia.app.ui.navigation.BottomBarScreen
import org.scrollia.app.ui.navigation.NavGraph
import org.scrollia.app.ui.navigation.Screens
import org.scrollia.app.ui.screens.reader.main.activities.ReaderActivity
import org.scrollia.app.ui.screens.reader.main.activities.ReaderConstants
import org.scrollia.app.ui.theme.interFont

/**
 * Padding for the bottom navigation bar.
 */
val bottomNavPadding = 70.dp

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun MainScreen(
    intent: Intent,
    intentNonce: Int = 0,
    startDestination: String,
    networkStatus: NetworkObserver.Status,
) {
    val navController = rememberNavController()
    Scaffold(
        bottomBar = {
            BottomBar(navController = navController)
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        NavGraph(
            startDestination = startDestination,
            navController = navController,
            networkStatus = networkStatus
        )

        HandleLaunchIntent(intent, intentNonce, navController)
    }
}

@Composable
private fun BottomBar(navController: NavHostController) {
    val screens = listOf(
        BottomBarScreen.Explore,
        BottomBarScreen.Library,
        BottomBarScreen.Settings,
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val bottomBarDestination = screens.any { it.route == currentDestination?.route }

    AnimatedVisibility(
        visible = bottomBarDestination,
        modifier = Modifier.fillMaxWidth(),
        enter = slideInVertically(initialOffsetY = { it }),
        exit = slideOutVertically(targetOffsetY = { it }),
        content = {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp))
                    .padding(12.dp)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                screens.forEach { screen ->
                    val isSelected = screen.route == currentDestination?.route
                    CustomBottomNavigationItem(screen = screen, isSelected = isSelected) {
                        if (!isSelected) navController.navigateToTab(screen.route)
                    }
                }
            }
        })
}

@Composable
private fun CustomBottomNavigationItem(
    screen: BottomBarScreen,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val background =
        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent
    val contentColor =
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {

            Icon(
                imageVector = ImageVector.vectorResource(id = screen.icon),
                contentDescription = stringResource(id = screen.title),
                tint = contentColor
            )

            Text(
                text = stringResource(id = screen.title),
                color = contentColor,
                fontFamily = interFont,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
private fun HandleLaunchIntent(
    intent: Intent,
    intentNonce: Int,
    navController: NavController,
) {
    val context = LocalContext.current
    LaunchedEffect(intentNonce, intent.dataString) {
        val data = intent.data ?: return@LaunchedEffect
        when {
            data.scheme == MainViewModel.LAUNCHER_SHORTCUT_SCHEME -> {
                val libraryItemId = intent.getIntExtra(MainViewModel.LC_SC_LIBRARY_ITEM_ID, -100)
                if (libraryItemId != -100) {
                    val readerIntent = Intent(context, ReaderActivity::class.java)
                    readerIntent.putExtra(ReaderConstants.EXTRA_LIBRARY_ITEM_ID, libraryItemId)
                    context.startActivity(readerIntent)
                    return@LaunchedEffect
                }
                if (intent.getBooleanExtra(MainViewModel.LC_SC_BOOK_LIBRARY, false)) {
                    navController.navigateToTab(BottomBarScreen.Library.route)
                }
            }
            data.scheme == "https"
                && data.host == "scrollia.org"
                && data.path == "/book.html" -> {
                val bookId = data.getQueryParameter("id")?.takeIf { it.all(Char::isDigit) }
                    ?: return@LaunchedEffect
                val lang = data.getQueryParameter("lang")
                navController.navigate(Screens.BookDetailScreen.withBookId(bookId, lang)) {
                    launchSingleTop = true
                }
            }
        }
    }
}

/**
 * Standard bottom-tab navigation: one copy of each tab above the start tab, each tab's state
 * (screen, view model, scroll, inner back stack) saved when leaving and restored on return.
 * Back from another tab's root therefore returns to Library, the start tab.
 */
fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}