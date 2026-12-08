package com.neotype.keyboard

import android.content.ClipboardManager
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

class NeoTypeService : InputMethodService() {
    private var web: WebView? = null
    private val main = Handler(Looper.getMainLooper())
    private var clipMgr: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        js("window.onClip&&onClip(" + JSONObject.quote(clipText()) + ")")
    }

    private fun js(code: String) { web?.evaluateJavascript(code, null) }
    private fun clipText(): String = try {
        clipMgr?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
    } catch (e: Exception) { "" }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        clipMgr = getSystemService(ClipboardManager::class.java)
        clipMgr?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clipMgr?.removePrimaryClipChangedListener(clipListener)
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val w = WebView(this)
        w.setBackgroundColor(Color.TRANSPARENT)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.overScrollMode = View.OVER_SCROLL_NEVER
        w.isVerticalScrollBarEnabled = false
        w.addJavascriptInterface(Bridge(), "NeoAndroid")
        w.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(280))
        w.loadUrl("file:///android_asset/keyboard.html")
        web = w
        return w
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        js("window.onStart&&onStart()")
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        js("window.onCursor&&onCursor()")
    }

    inner class Bridge {
        private fun ui(f: () -> Unit) { main.post { f() } }
        private fun <T> ask(def: T, f: () -> T): T {
            val t = FutureTask { f() }
            main.post(t)
            return try { t.get(400, TimeUnit.MILLISECONDS) } catch (e: Exception) { def }
        }

        @JavascriptInterface fun commit(s: String) = ui { currentInputConnection?.commitText(s, 1) }

        @JavascriptInterface fun del() = ui {
            val ic = currentInputConnection ?: return@ui
            val sel = ic.getSelectedText(0)
            if (!sel.isNullOrEmpty()) ic.commitText("", 1)
            else if (ic.getTextBeforeCursor(1, 0).isNullOrEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            else ic.deleteSurroundingTextInCodePoints(1, 0)
        }

        @JavascriptInterface fun replace(n: Int, s: String) = ui {
            val ic = currentInputConnection ?: return@ui
            ic.beginBatchEdit()
            if (n > 0) ic.deleteSurroundingText(n, 0)
            ic.commitText(s, 1)
            ic.endBatchEdit()
        }

        @JavascriptInterface fun before(n: Int): String =
            ask("") { currentInputConnection?.getTextBeforeCursor(n, 0)?.toString() ?: "" }

        @JavascriptInterface fun enter() = ui {
            val ic = currentInputConnection ?: return@ui
            val ei = currentInputEditorInfo
            val action = ei.imeOptions and EditorInfo.IME_MASK_ACTION
            val multi = ei.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
            val noAction = ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
            if (multi || noAction || action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED)
                sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            else ic.performEditorAction(action)
        }

        @JavascriptInterface fun menu(name: String) = ui {
            val id = when (name) {
                "copy" -> android.R.id.copy
                "cut" -> android.R.id.cut
                "paste" -> android.R.id.paste
                else -> android.R.id.selectAll
            }
            currentInputConnection?.performContextMenuAction(id)
        }

        @JavascriptInterface fun clear() = ui {
            val ic = currentInputConnection ?: return@ui
            ic.performContextMenuAction(android.R.id.selectAll)
            ic.commitText("", 1)
        }

        @JavascriptInterface fun clip(): String = ask("") { clipText() }

        @JavascriptInterface fun buzz() = ui { web?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }

        @JavascriptInterface fun hide() = ui { requestHideSelf(0) }

        @JavascriptInterface fun resize(h: Int) = ui {
            val v = web ?: return@ui
            v.layoutParams.height = dp(h.coerceIn(150, 600))
            v.requestLayout()
        }
    }
}
