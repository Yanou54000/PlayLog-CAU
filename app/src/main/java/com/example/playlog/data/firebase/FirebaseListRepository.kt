package com.example.playlog.data.firebase

import com.example.playlog.data.ListRepository
import com.example.playlog.model.GameList
import com.example.playlog.model.ListItem

class FirebaseListRepository : ListRepository {
    /**
     * Gives the lists collection of the logged-in user.
     *
     * @return users/{uid}/lists
     */
    private fun lists() = userDoc().collection("lists")

    override suspend fun getLists(): List<GameList> =
        lists().get().await().documents
            .mapNotNull { doc -> doc.data?.let { Mapping.listFromMap(doc.id, it) } }
            .sortedByDescending { it.updatedAt }

    override suspend fun getList(listId: String): GameList? =
        lists().document(listId).get().await().data?.let { Mapping.listFromMap(listId, it) }

    override suspend fun createList(name: String, description: String): String {
        val doc = lists().document()
        doc.set(
            mapOf(
                "name" to requireName(name),
                "description" to description.trim(),
                "items" to emptyList<Map<String, Any?>>(),
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        return doc.id
    }

    override suspend fun updateList(listId: String, name: String, description: String) {
        lists().document(listId).update(
            mapOf(
                "name" to requireName(name),
                "description" to description.trim(),
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
    }

    override suspend fun deleteList(listId: String) {
        lists().document(listId).delete().await()
    }

    override suspend fun addGame(listId: String, item: ListItem) {
        val list = getList(listId) ?: throw IllegalArgumentException("This list no longer exists.")
        if (list.items.any { it.gameId == item.gameId }) return
        saveItems(listId, list.items + item)
    }

    override suspend fun removeGame(listId: String, gameId: Int) {
        val list = getList(listId) ?: return
        saveItems(listId, list.items.filterNot { it.gameId == gameId })
    }

    /**
     * Replaces the games of a list.
     *
     * @param listId id of the list
     * @param items the new games
     */
    private suspend fun saveItems(listId: String, items: List<ListItem>) {
        lists().document(listId).update(
            mapOf("items" to items.map(Mapping::itemToMap), "updatedAt" to System.currentTimeMillis())
        ).await()
    }

    /**
     * Checks the name of a list. Throws if it is empty.
     *
     * @param name name typed by the user
     * @return the name without spaces around it
     */
    private fun requireName(name: String): String =
        name.trim().ifEmpty { throw IllegalArgumentException("The list needs a name.") }
}
