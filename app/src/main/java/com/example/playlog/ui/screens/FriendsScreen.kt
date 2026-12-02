package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.model.Friend
import com.example.playlog.model.FriendRequest
import com.example.playlog.model.RequestStatus
import com.example.playlog.ui.components.EmptyBox
import com.example.playlog.ui.components.ErrorBox
import com.example.playlog.ui.components.LoadingBox
import com.example.playlog.ui.components.PlayLogTopBar
import com.example.playlog.ui.components.SectionTitle
import com.example.playlog.ui.components.launchWithToast
import com.example.playlog.ui.components.showToast
import kotlinx.coroutines.CancellationException

/**
 * Friends tab: send a friend request by username, answer the requests you received, and see your friends.
 * Tapping a friend opens their profile with what they did lately.
 *
 * @param onOpenFriend called with the friend when their card is tapped
 */
@Composable
fun FriendsScreen(onOpenFriend: (Friend) -> Unit) {
    var friends by remember { mutableStateOf<List<Friend>?>(null) }
    var incoming by remember { mutableStateOf<List<FriendRequest>>(emptyList()) }
    var outgoing by remember { mutableStateOf<List<FriendRequest>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var username by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(retry) {
        friends = null
        error = null
        try {
            incoming = AppContainer.friends.incomingRequests()
            outgoing = AppContainer.friends.outgoingRequests()
            friends = AppContainer.friends.getFriends()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your friends"
        }
    }

    Scaffold(topBar = { PlayLogTopBar("Friends") }) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        scope.launchWithToast(context) {
                            val request = AppContainer.friends.sendRequest(username.trim())
                            username = ""
                            val message = if (request.status == RequestStatus.ACCEPTED) {
                                "You and ${request.fromName} are now friends"
                            } else {
                                "Request sent to ${request.toName}"
                            }
                            showToast(context, message)
                            retry++
                        }
                    }, enabled = username.isNotBlank()) { Text("Send") }
                }
            }
            val list = friends
            val errorText = error
            when {
                errorText != null -> item { ErrorBox(errorText, onRetry = { retry++ }) }
                list == null -> item { LoadingBox() }
                else -> {
                    if (incoming.isNotEmpty()) {
                        item { SectionTitle("Friend requests (${incoming.size})") }
                        items(incoming, key = { "in_" + it.id }) { request ->
                            RequestRow(
                                text = "${request.fromName} wants to be your friend",
                                actions = {
                                    Button(onClick = {
                                        scope.launchWithToast(context) {
                                            AppContainer.friends.acceptRequest(request)
                                            showToast(context, "You and ${request.fromName} are now friends")
                                            retry++
                                        }
                                    }) { Text("Accept") }
                                    TextButton(onClick = {
                                        scope.launchWithToast(context) {
                                            AppContainer.friends.deleteRequest(request)
                                            retry++
                                        }
                                    }) { Text("Decline") }
                                }
                            )
                        }
                    }
                    if (outgoing.isNotEmpty()) {
                        item { SectionTitle("Sent requests (${outgoing.size})") }
                        items(outgoing, key = { "out_" + it.id }) { request ->
                            RequestRow(
                                text = "Waiting for ${request.toName}",
                                actions = {
                                    TextButton(onClick = {
                                        scope.launchWithToast(context) {
                                            AppContainer.friends.deleteRequest(request)
                                            retry++
                                        }
                                    }) { Text("Cancel") }
                                }
                            )
                        }
                    }
                    item { SectionTitle("Friends (${list.size})") }
                    if (list.isEmpty()) item { EmptyBox("Send a friend request with their username.") }
                    items(list, key = { it.uid }) { friend ->
                        FriendRow(friend, onOpen = { onOpenFriend(friend) }, onRemove = {
                            scope.launchWithToast(context) {
                                AppContainer.friends.removeFriend(friend.uid)
                                showToast(context, "Removed ${friend.username}")
                                retry++
                            }
                        })
                    }
                }
            }
        }
    }
}

/**
 * One friend request with its buttons.
 *
 * @param text sentence shown for the request
 * @param actions buttons on the right, such as Accept and Decline
 */
@Composable
private fun RequestRow(text: String, actions: @Composable RowScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            actions()
        }
    }
}

/**
 * One friend, tappable, with a Remove button.
 *
 * @param friend the friend
 * @param onOpen called when the card is tapped
 * @param onRemove called when Remove is tapped
 */
@Composable
private fun FriendRow(friend: Friend, onOpen: () -> Unit, onRemove: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(friend.username, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onRemove) { Text("Remove") }
        }
    }
}
