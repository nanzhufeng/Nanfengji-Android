package com.nanzhufeng.expensecapture.debug

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.MotionEvent
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Controlled input recipient, only in Debug and only on the disposable emulator. */
class InputIsolationPreviewActivity : Activity() {
    companion object { var current: InputIsolationPreviewActivity? = null; private set }
    private lateinit var editor: EditText
    private lateinit var tapTarget: Button
    private lateinit var scroll: ScrollView
    private var clicks = 0
    private var downs = 0
    private var cancels = 0
    private var maxPointers = 0
    private var lastTool = 0
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        check(Build.PRODUCT == "sdk_gphone64_arm64")
        current = this
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        column.addView(TextView(this).apply { text = "Input isolation verification"; textSize = 20f })
        editor = EditText(this).apply {
            hint = "Keyboard input"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = true
        }
        column.addView(editor)
        tapTarget = Button(this).apply { text = "Tap target"; setOnClickListener { clicks++ } }
        column.addView(tapTarget)
        scroll = ScrollView(this)
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        repeat(60) { index -> rows.addView(TextView(this).apply {
            text = "Verification row $index"; textSize = 24f; setPadding(24, 24, 24, 24)
        }) }
        scroll.addView(rows)
        column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(column)
    }
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        maxPointers = maxOf(maxPointers, event.pointerCount)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) { downs++; lastTool = event.getToolType(0) }
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) cancels++
        return super.dispatchTouchEvent(event)
    }
    fun snapshot() = Bundle().apply {
        putInt("clicks", clicks); putInt("downs", downs); putInt("cancels", cancels)
        putInt("maxPointers", maxPointers); putInt("lastTool", lastTool)
        putInt("scrollY", scroll.scrollY)
        // Only report whether the controlled test literal arrived, never arbitrary entered text.
        putBoolean("typedExpected", editor.text.toString() == "qqq")
        putInt("textLength", editor.length())
        putBoolean("editorFocused", editor.hasFocus())
        putBoolean("imeVisible", editor.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true)
        for ((name, view) in listOf("editor" to editor, "tap" to tapTarget)) {
            val location = IntArray(2); view.getLocationOnScreen(location)
            putInt(name + "X", location[0] + view.width / 2)
            putInt(name + "Y", location[1] + view.height / 2)
        }
    }
    override fun onDestroy() { if (current === this) current = null; super.onDestroy() }
}
