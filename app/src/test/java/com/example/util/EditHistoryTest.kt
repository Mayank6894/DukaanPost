package com.example.util

import org.junit.Assert.*
import org.junit.Test

class EditHistoryTest {
    @Test fun repeatedUndoAndRedo() {
        val h = EditHistory("original").commit("rotate").commit("lighting").commit("background")
        val undone = h.undo().undo().undo()
        assertEquals("original", undone.current)
        assertFalse(undone.canUndo)
        assertEquals("background", undone.redo().redo().redo().current)
        assertFalse(undone.redo().redo().redo().canRedo)
    }
    @Test fun branchDiscardedAndNoopPreservesRedo() {
        val h = EditHistory(0).commit(1).commit(2).undo()
        assertTrue(h.commit(1).canRedo)
        assertFalse(h.commit(3).canRedo)
        assertEquals(1, h.commit(3).undo().current)
    }
    @Test fun historyBounded() {
        var h = EditHistory(0, limit=20)
        for(i in 1..30) h = h.commit(i)
        repeat(20) { h = h.undo() }
        assertEquals(10,h.current)
        assertFalse(h.canUndo)
    }
}
