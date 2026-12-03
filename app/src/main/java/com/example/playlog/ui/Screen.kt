package com.example.playlog.ui

sealed class Screen {
    object Login : Screen()
    object SignUp : Screen()
    object Home : Screen()
    object Search : Screen()
    object Library : Screen()
    object Friends : Screen()
    object Profile : Screen()
    object Lists : Screen()
    data class GameDetail(val gameId: Int) : Screen()
    data class ListDetail(val listId: String) : Screen()
    data class FriendProfile(val uid: String, val username: String) : Screen()
}
