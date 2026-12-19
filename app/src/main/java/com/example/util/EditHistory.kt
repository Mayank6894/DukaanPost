package com.example.util

/** Immutable bounded snapshots; a slider gesture commits only one edit. */
data class EditHistory<T>(
    val current: T,
    val past: List<T> = emptyList(),
    val future: List<T> = emptyList(),
    val limit: Int = 20
) {
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()
    fun commit(next: T): EditHistory<T> =
        if (next == current) this else copy(current = next, past = (past + current).takeLast(limit), future = emptyList())
    fun undo(): EditHistory<T> =
        if (!canUndo) this else copy(current = past.last(), past = past.dropLast(1), future = listOf(current) + future)
    fun redo(): EditHistory<T> =
        if (!canRedo) this else copy(current = future.first(), past = (past + current).takeLast(limit), future = future.drop(1))
}
