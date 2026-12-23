package com.example.pomodoro.ui.settings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.example.pomodoro.ui.theme.isHexColor
import org.junit.Assert.assertEquals
import org.junit.Test

class DraftFieldTest {

    private val saved = mutableListOf<String>()

    private fun DraftField.type(text: String) {
        state.setTextAndPlaceCursorAtEnd(text)
        onTextChanged(text) { saved += it }
    }

    /** 遅れて戻ってきた自分の保存値で、打った文字は消えない。 */
    @Test
    fun lateEchoDoesNotDropTypedText() {
        val draft = DraftField("")
        draft.onFocusChanged(true)
        draft.type("1")
        draft.type("19")
        draft.onSavedChanged("1")
        assertEquals("19", draft.text)
        // 欄を離れた直後に戻ってきても同じ
        draft.type("192")
        draft.onFocusChanged(false)
        draft.onSavedChanged("19")
        draft.onSavedChanged("192")
        assertEquals("192", draft.text)
        assertEquals(listOf("1", "19", "192"), saved)
    }

    /** 戻りが間引かれても、その後のよその変更を取り込む。 */
    @Test
    fun conflatedEchoesAreForgotten() {
        val draft = DraftField("")
        draft.type("a")
        draft.type("ab")
        draft.onSavedChanged("ab")
        draft.onSavedChanged("a")
        assertEquals("a", draft.text)
    }

    /** よその変更は編集を終えてから取り込み、保存し直さない。 */
    @Test
    fun externalChangeWaitsForEndOfEditing() {
        val draft = DraftField("old")
        draft.onFocusChanged(true)
        draft.onSavedChanged("new")
        assertEquals("old", draft.text)
        draft.onFocusChanged(false)
        assertEquals("new", draft.text)
        draft.onTextChanged(draft.text) { saved += it }
        assertEquals(emptyList<String>(), saved)
    }

    /** よその変更の後に打ったら、打ったほうを残す。 */
    @Test
    fun typingAfterExternalChangeWins() {
        val draft = DraftField("old")
        draft.onFocusChanged(true)
        draft.onSavedChanged("new")
        draft.type("mine")
        draft.onFocusChanged(false)
        assertEquals("mine", draft.text)
    }

    /** 途中の色コードは欄に残すだけで保存しない。 */
    @Test
    fun incompleteHexIsKeptButNotSaved() {
        val draft = DraftField("#FFFFFF", ::isHexColor)
        draft.onFocusChanged(true)
        draft.type("#12")
        draft.onFocusChanged(false)
        assertEquals("#12", draft.text)
        draft.type("#123456")
        assertEquals(listOf("#123456"), saved)
    }

    /** ポートは5桁までの数字だけ。 */
    @Test
    fun portAcceptsUpToFiveDigits() {
        fun accepted(text: String): String {
            val state = TextFieldState("80")
            state.edit {
                replace(0, length, text)
                with(PortOnly) { transformInput() }
            }
            return state.text.toString()
        }
        assertEquals("13520", accepted("13520"))
        assertEquals("", accepted(""))
        listOf("135200", "80a", "-1", "８０").forEach { assertEquals("80", accepted(it)) }
    }
}
