package com.example.pomodoro.ui.settings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged

/**
 * 1文字ごとに保存する入力欄の、入力中の文字列。
 *
 * 保存した値は少し遅れて戻ってくる。それをそのまま欄へ入れると、その間に打った文字が消えるため、
 * 自分が保存した値の戻りは無視し、よそで変わった値だけを、編集していないときに取り込む。
 */
@Stable
internal class DraftField(saved: String, private val accepts: (String) -> Boolean = { true }) {
    val state = TextFieldState(saved)
    val text: String get() = state.text.toString()

    /** 最後に処理した文字列。[text] と違えば本人が入力したもの。 */
    private var known = saved
    /** 保存したが、まだ戻ってきていない値。 */
    private val unconfirmed = ArrayDeque<String>()
    private var editing = false
    /** 編集中に届いた、よそでの変更。 */
    private var held: String? = null

    /** 本人の入力なら [save] に渡す。受け付けられない途中の文字列は、欄に残すだけで保存しない。 */
    fun onTextChanged(text: String, save: (String) -> Unit) {
        if (text == known) return
        known = text
        held = null // 後から打ったほうを優先する
        if (accepts(text)) {
            unconfirmed += text
            save(text)
        }
    }

    fun onSavedChanged(saved: String) {
        val echo = unconfirmed.lastIndexOf(saved)
        if (echo >= 0) {
            repeat(echo + 1) { unconfirmed.removeFirst() }
            return
        }
        unconfirmed.clear()
        if (editing) held = saved else adopt(saved)
    }

    fun onFocusChanged(focused: Boolean) {
        editing = focused
        if (!focused) held?.let(::adopt)
    }

    private fun adopt(saved: String) {
        held = null
        known = saved
        if (text != saved) state.setTextAndPlaceCursorAtEnd(saved)
    }
}

@Composable
internal fun rememberDraft(
    saved: String,
    accepts: (String) -> Boolean = { true },
    save: (String) -> Unit
): DraftField {
    val currentSave by rememberUpdatedState(save)
    // 入力途中の文字列を端末の保存領域に残さないよう、rememberSaveable にはしない（Token も通るため）
    val draft = remember { DraftField(saved, accepts) }
    LaunchedEffect(draft) {
        snapshotFlow { draft.text }.collect { text -> draft.onTextChanged(text) { currentSave(it) } }
    }
    LaunchedEffect(draft, saved) { draft.onSavedChanged(saved) }
    return draft
}

internal fun Modifier.draftFocus(draft: DraftField): Modifier = onFocusChanged { draft.onFocusChanged(it.isFocused) }
