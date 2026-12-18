package dev.roundwear.widgets.nativeview

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout

class NumericPad(context: Context) : LinearLayout(context) {
    var onDigit: ((Int) -> Unit)? = null
    var onDelete: (() -> Unit)? = null
    var onConfirm: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        listOf("123", "456", "789", "⌫0✓").forEach { keys ->
            val row = LinearLayout(context).apply { gravity = Gravity.CENTER }
            keys.forEach { key ->
                val button = WearTextButton(context).apply {
                    text = key.toString()
                    setOnClickListener {
                        when (key) {
                            '⌫' -> onDelete?.invoke()
                            '✓' -> onConfirm?.invoke()
                            else -> onDigit?.invoke(key.digitToInt())
                        }
                    }
                }
                row.addView(button, LayoutParams(0, dp(44), 1f).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                })
            }
            addView(row)
        }
    }
}
