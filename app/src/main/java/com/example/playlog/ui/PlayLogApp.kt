package com.example.playlog.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.playlog.R
import com.example.playlog.data.AppContainer
import com.example.playlog.ui.screens.FriendProfileScreen
import com.example.playlog.ui.screens.FriendsScreen
import com.example.playlog.ui.screens.GameDetailScreen
import com.example.playlog.ui.screens.HomeScreen
import com.example.playlog.ui.screens.LibraryScreen
import com.example.playlog.ui.screens.ListDetailScreen
import com.example.playlog.ui.screens.ListsScreen
import com.example.playlog.ui.screens.LoginScreen
import com.example.playlog.ui.screens.ProfileScreen
import com.example.playlog.ui.screens.SearchScreen
import com.example.playlog.ui.screens.SignUpScreen

private class Tab(val screen: Screen, val label: String, @param:DrawableRes val icon: Int)

private val tabs = listOf(
    Tab(Screen.Home, "Home", R.drawable.ic_home),
    Tab(Screen.Search, "Search", R.drawable.ic_search),
    Tab(Screen.Library, "Library", R.drawable.ic_library),
    Tab(Screen.Friends, "Friends", R.drawable.ic_friends),
    Tab(Screen.Profile, "Profile", R.drawable.ic_profile)
)

/** Root of the app. Keeps the stack of open screens and shows the bottom bar on the main tabs. Starts on Home when a user is logged in, on Login otherwise. */
@Composable
fun PlayLogApp() {
    val stack = remember {
        mutableStateListOf(if (AppContainer.auth.currentUserId != null) Screen.Home else Screen.Login)
    }
    val savedStates = rememberSaveableStateHolder()
    val current = stack.last()

    /**
     * Opens a screen on top of the current one.
     *
     * @param screen the screen to open
     */
    fun open(screen: Screen) = stack.add(screen)

    /** Closes the current screen and forgets what it saved. */
    fun back() {
        savedStates.removeState(current.toString())
        stack.removeAt(stack.lastIndex)
    }

    /**
     * Empties the stack and shows one screen, after log in or log out.
     *
     * @param screen the screen to show
     */
    fun resetTo(screen: Screen) {
        stack.clear()
        stack.add(screen)
    }

    BackHandler(enabled = stack.size > 1) { back() }

    Scaffold(bottomBar = {
        if (tabs.any { it.screen == current }) {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = tab.screen == current,
                        onClick = { if (tab.screen != current) resetTo(tab.screen) },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            savedStates.SaveableStateProvider(current.toString()) {
                when (current) {
                    Screen.Login -> LoginScreen(onLoggedIn = { resetTo(Screen.Home) }, onSignUp = { open(Screen.SignUp) })
                    Screen.SignUp -> SignUpScreen(onSignedUp = { resetTo(Screen.Home) }, onBack = ::back)
                    Screen.Home -> HomeScreen(onOpenGame = { open(Screen.GameDetail(it)) })
                    Screen.Search -> SearchScreen(onOpenGame = { open(Screen.GameDetail(it)) })
                    Screen.Library -> LibraryScreen(
                        onOpenGame = { open(Screen.GameDetail(it)) },
                        onOpenLists = { open(Screen.Lists) }
                    )
                    Screen.Lists -> ListsScreen(onBack = ::back, onOpenList = { open(Screen.ListDetail(it)) })
                    Screen.Friends -> FriendsScreen(onOpenFriend = { open(Screen.FriendProfile(it.uid, it.username)) })
                    Screen.Profile -> ProfileScreen(onLoggedOut = {
                        tabs.forEach { savedStates.removeState(it.screen.toString()) }
                        resetTo(Screen.Login)
                    })
                    is Screen.GameDetail -> GameDetailScreen(current.gameId, onBack = ::back)
                    is Screen.FriendProfile -> FriendProfileScreen(
                        current.uid,
                        current.username,
                        onBack = ::back,
                        onOpenGame = { open(Screen.GameDetail(it)) }
                    )
                    is Screen.ListDetail -> ListDetailScreen(
                        current.listId,
                        onBack = ::back,
                        onOpenGame = { open(Screen.GameDetail(it)) }
                    )
                }
            }
        }
    }
}
