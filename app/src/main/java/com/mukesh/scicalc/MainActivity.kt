package com.mukesh.scicalc

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mukesh.scicalc.databinding.ActivityMainBinding
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private var expression = ""
    private var result = ""
    private var lastWasResult = false
    private val history = mutableListOf<String>()
    // Always format with '.' as the decimal separator and ASCII digits. The
    // formatted result is fed back in as the next expression, and the parser
    // only understands '.', so a locale like German (0,5) or Arabic/Hindi
    // digits would otherwise break every follow-up calculation.
    private val fmt = DecimalFormat("0.##########", DecimalFormatSymbols(Locale.US))

    // DecimalFormat renders tiny negatives (e.g. sin(-180°) = -1.2e-16) as
    // "-0", which then shows on screen and is fed back as the next expression.
    private fun formatNumber(v: Double): String {
        val s = fmt.format(v)
        return if (s == "-0") "0" else s
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        setupBasicButtons()
        setupSciButtons()

        // Rotation recreates the activity: restore the display state, and always
        // derive the DEG/RAD label from Calculator.isDeg (a process-wide
        // singleton) so the label can't disagree with the active mode.
        savedInstanceState?.let {
            expression = it.getString(KEY_EXPRESSION, "")
            result = it.getString(KEY_RESULT, "")
            lastWasResult = it.getBoolean(KEY_LAST_WAS_RESULT, false)
            history.addAll(it.getStringArrayList(KEY_HISTORY) ?: emptyList())
            b.tvExpression.text = it.getString(KEY_EXPRESSION_TEXT, "")
            b.tvResult.text = it.getString(KEY_RESULT_TEXT, "0")
        }
        b.btnDeg.text = if (Calculator.isDeg) "DEG" else "RAD"

        b.btnDeg.setOnClickListener {
            Calculator.isDeg = !Calculator.isDeg
            b.btnDeg.text = if (Calculator.isDeg) "DEG" else "RAD"
        }

        b.btnHistory.setOnClickListener {
            if (history.isEmpty()) return@setOnClickListener
            val msg = history.takeLast(5).joinToString("\n")
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_EXPRESSION, expression)
        outState.putString(KEY_RESULT, result)
        outState.putBoolean(KEY_LAST_WAS_RESULT, lastWasResult)
        outState.putStringArrayList(KEY_HISTORY, ArrayList(history))
        outState.putString(KEY_EXPRESSION_TEXT, b.tvExpression.text.toString())
        outState.putString(KEY_RESULT_TEXT, b.tvResult.text.toString())
    }

    private fun setupBasicButtons() {
        val digitIds = mapOf(
            R.id.btn0 to "0", R.id.btn1 to "1", R.id.btn2 to "2",
            R.id.btn3 to "3", R.id.btn4 to "4", R.id.btn5 to "5",
            R.id.btn6 to "6", R.id.btn7 to "7", R.id.btn8 to "8", R.id.btn9 to "9"
        )
        digitIds.forEach { (id, d) -> findViewById<Button>(id).setOnClickListener { onDigit(d) } }

        b.btnDot.setOnClickListener { onDigit(".") }
        b.btnPlus.setOnClickListener { onOp("+") }
        b.btnMinus.setOnClickListener { onOp("-") }
        b.btnMul.setOnClickListener { onOp("×") }
        b.btnDiv.setOnClickListener { onOp("÷") }
        b.btnOpenParen.setOnClickListener { onDigit("(") }
        b.btnCloseParen.setOnClickListener { onDigit(")") }
        b.btnPi.setOnClickListener { onDigit("π") }
        b.btnE.setOnClickListener { onDigit("e") }
        b.btnPercent.setOnClickListener { onOp("%") }
        b.btnPow.setOnClickListener { onOp("^") }

        b.btnClear.setOnClickListener { clear() }
        b.btnBack.setOnClickListener { backspace() }
        b.btnEquals.setOnClickListener { evaluate() }
    }

    private fun setupSciButtons() {
        val funcMap = mapOf(
            R.id.btnSin to "sin", R.id.btnCos to "cos", R.id.btnTan to "tan",
            R.id.btnAsin to "asin", R.id.btnAcos to "acos", R.id.btnAtan to "atan",
            R.id.btnLn to "ln", R.id.btnLog to "log", R.id.btnLog2 to "log2",
            R.id.btnSqrt to "√", R.id.btnCbrt to "∛", R.id.btnSq to "x²",
            R.id.btnCube to "x³", R.id.btnInv to "1/x", R.id.btnFact to "x!",
            R.id.btnExp to "eˣ", R.id.btnPow10 to "10ˣ", R.id.btnAbs to "abs"
        )
        funcMap.forEach { (id, func) ->
            findViewById<Button>(id).setOnClickListener { onFunction(func) }
        }
    }

    private fun onDigit(d: String) {
        if (lastWasResult && (d == "." || d.first().isDigit())) {
            expression = ""
        }
        // Whatever is typed next, the result is now part of an ordinary
        // expression. Leaving the flag set after "(", ")", "π" or "e" made the
        // following digit wipe the whole expression: "5" "=" "π" "2" gave 2.
        lastWasResult = false
        expression += d
        b.tvExpression.text = expression
        liveResult()
    }

    private fun onOp(op: String) {
        if (lastWasResult) lastWasResult = false
        if (expression.isEmpty() && result.isNotEmpty()) expression = result
        expression += op
        b.tvExpression.text = expression
    }

    private fun onFunction(func: String) {
        try {
            // Apply the function to what is on screen: the typed expression
            // (e.g. "45" then sin), not just the last '=' result, which is
            // empty until the user evaluates and made sin(45) compute sin(0).
            val cur = when {
                expression.isNotEmpty() -> Calculator.compute(expression)
                result.isNotEmpty() -> result.toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
            val r = Calculator.applyFunc(func, cur)
            result = formatNumber(r)
            b.tvResult.text = result
            expression = result
            b.tvExpression.text = "$func(${formatNumber(cur)}) ="
            lastWasResult = true
        } catch (e: Exception) {
            b.tvResult.text = "Error"
        }
    }

    private fun evaluate() {
        val expr = expression.ifEmpty { return }
        try {
            val r = Calculator.compute(expr)
            result = formatNumber(r)
            history.add("$expr = $result")
            b.tvResult.text = result
            b.tvExpression.text = "$expr ="
            expression = result
            lastWasResult = true
        } catch (e: Exception) {
            b.tvResult.text = "Error"
        }
    }

    private fun liveResult() {
        try {
            if (expression.length > 2) {
                val r = Calculator.compute(expression)
                b.tvResult.text = formatNumber(r)
            }
        } catch (_: Exception) {}
    }

    private fun clear() {
        expression = ""; result = ""; lastWasResult = false
        b.tvExpression.text = ""; b.tvResult.text = "0"
    }

    private fun backspace() {
        if (expression.isNotEmpty()) {
            // Once the user edits a result it is an ordinary expression again.
            // Leaving lastWasResult set made the next digit wipe it, so "12"
            // -> backspace -> "5" gave 5 instead of 15.
            lastWasResult = false
            expression = expression.dropLast(1)
            b.tvExpression.text = expression
            if (expression.isEmpty()) {
                // Nothing left to evaluate: don't leave the old live result on
                // screen, and don't let onOp()/onFunction() silently reuse it.
                result = ""
                b.tvResult.text = "0"
            } else {
                liveResult()
            }
        }
    }

    private companion object {
        const val KEY_EXPRESSION = "expression"
        const val KEY_RESULT = "result"
        const val KEY_LAST_WAS_RESULT = "lastWasResult"
        const val KEY_HISTORY = "history"
        const val KEY_EXPRESSION_TEXT = "expressionText"
        const val KEY_RESULT_TEXT = "resultText"
    }
}
