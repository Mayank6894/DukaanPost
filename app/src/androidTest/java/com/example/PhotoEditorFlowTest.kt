package com.example

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ui.screens.PhotoStudioDialog
import com.example.ui.theme.DukaanPostTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class PhotoEditorFlowTest {
    @get:Rule val ui=createComposeRule()
    @Test fun multipleEditsUndoRedoAndSave() {
        val source=Bitmap.createBitmap(40,20,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.rgb(80,80,80))}
        val output=AtomicReference<Bitmap?>(null)
        ui.setContent {
            DukaanPostTheme {
                PhotoStudioDialog(source,source,onDismiss={},onApply={bitmap,done->output.set(bitmap);done(true)})
            }
        }
        ui.onNodeWithText("Undo").assertIsNotEnabled()
        ui.onNodeWithText("Rotate").performScrollTo().performClick()
        ui.onNodeWithText("Square crop").performScrollTo().performClick()
        ui.onNodeWithText("Undo").performScrollTo().performClick()
        ui.onNodeWithText("Undo").performScrollTo().performClick().assertIsNotEnabled()
        ui.onNodeWithText("Redo").performScrollTo().performClick()
        ui.onNodeWithText("Redo").performScrollTo().performClick().assertIsNotEnabled()
        ui.onNodeWithText("Save photo").performScrollTo().performClick()
        ui.waitUntil(timeoutMillis=10000){output.get()!=null}
        assertEquals(20,output.get()!!.width)
        assertEquals(20,output.get()!!.height)
    }
}
