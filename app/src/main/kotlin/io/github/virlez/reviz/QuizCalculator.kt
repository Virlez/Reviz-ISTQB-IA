package io.github.virlez.reviz

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs

private const val INVALID = "Vérifie les nombres, les opérations et les parenthèses."
private val calculationTokens = Regex("""\s+|(?:\d+(?:\.\d*)?|\.\d+)(?:e[+-]?\d+)?|[()+*/%\-]""", RegexOption.IGNORE_CASE)

internal fun evaluateQuizCalculation(expression: String): Double {
    val input = expression.replace(',', '.').replace('×', '*').replace('÷', '/').replace('−', '-')
    val tokens = calculationTokens.findAll(input).map { it.value }.toList()
    require(tokens.joinToString("") == input) { INVALID }
    return CalculationParser(tokens.filterNot { it.isBlank() }).evaluate()
}

private class CalculationParser(private val tokens: List<String>) {
    private var position = 0

    fun evaluate(): Double {
        val result = sum()
        require(position == tokens.size) { INVALID }
        require(result.isFinite()) { "Résultat hors limites." }
        return result
    }

    private fun sum(): Double {
        var result = product()
        while (peek() == "+" || peek() == "-") {
            val operator = peek()
            position++
            val operand = product()
            result = if (operator == "+") result + operand else result - operand
        }
        return result
    }

    private fun product(): Double {
        var result = factor()
        while (peek() == "*" || peek() == "/") {
            val operator = peek()
            position++
            val operand = factor()
            if (operator == "/") require(operand != 0.0) { "Division par zéro." }
            result = if (operator == "*") result * operand else result / operand
        }
        return result
    }

    private fun factor(): Double {
        val value = when (val token = tokens.getOrNull(position++)) {
            "+" -> return factor()
            "-" -> return -factor()
            "(" -> sum().also { require(tokens.getOrNull(position++) == ")") { INVALID } }
            else -> requireNotNull(token?.toDoubleOrNull()) { INVALID }
        }
        if (peek() != "%") return value
        position++
        return value / 100
    }

    private fun peek(): String? = tokens.getOrNull(position)
}

internal data class CalculatorState(
    val expression: String = "",
    val previous: String = "",
    val evaluated: Boolean = false,
    val error: String = ""
) {
    val display get() = readable(expression).ifEmpty { "0" }

    fun enter(key: String): CalculatorState {
        if (key == "C") return CalculatorState()
        if (key == "=") {
            if (expression.isEmpty() || evaluated) return this
            return try {
                val number = evaluateQuizCalculation(expression)
                val rounded = BigDecimal.valueOf(number).round(MathContext(15)).stripTrailingZeros()
                val result = if (number == 0.0 || abs(number) in 1e-6..<1e21) rounded.toPlainString() else rounded.toString()
                CalculatorState(result, display + " =", evaluated = true)
            } catch (exception: IllegalArgumentException) {
                copy(error = exception.message ?: INVALID)
            }
        }
        if (key == "⌫") return CalculatorState(expression.dropLast(1))
        val fresh = evaluated && (key.singleOrNull()?.isDigit() == true || key == "." || key == "(")
        val prefix = if (fresh) "" else expression
        return CalculatorState(if (prefix.length < 120) prefix + key else prefix)
    }

    companion object {
        val Saver = listSaver<CalculatorState, Any>(
            save = { listOf(it.expression, it.previous, it.evaluated, it.error) },
            restore = { CalculatorState(it[0] as String, it[1] as String, it[2] as Boolean, it[3] as String) }
        )
    }
}

private fun readable(expression: String) = expression.replace('.', ',')
    .replace('*', '×').replace('/', '÷').replace('-', '−')

private val keys = listOf(
    listOf("C", "(", ")", "/"),
    listOf("7", "8", "9", "*"),
    listOf("4", "5", "6", "-"),
    listOf("1", "2", "3", "+"),
    listOf("0", ".", "%", "=")
)

@Composable
internal fun QuizCalculatorDialog(state: CalculatorState, onChange: (CalculatorState) -> Unit, onClose: () -> Unit, clock: String? = null) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Calculatrice", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onClose) { Text("Fermer") }
                }
                if (clock != null) Text("Temps restant · $clock", style = MaterialTheme.typography.labelLarge)
                Surface(color = MaterialTheme.colorScheme.background, shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                            if (state.previous.isNotEmpty()) Text(state.previous, Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                            Text(state.display, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.End)
                        }
                        TextButton(onClick = { onChange(state.enter("⌫")) },
                            modifier = Modifier.semantics { contentDescription = "Effacer le dernier caractère" }) {
                            Text("⌫")
                        }
                    }
                }
                if (state.error.isNotEmpty()) Text(state.error, color = MaterialTheme.colorScheme.error)
                for (row in keys) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (key in row) {
                            FilledTonalButton(
                                onClick = { onChange(state.enter(key)) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(0.dp),
                                colors = if (key == "=") ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) else ButtonDefaults.filledTonalButtonColors()
                            ) { Text(readable(key), style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                }
            }
        }
    }
}
