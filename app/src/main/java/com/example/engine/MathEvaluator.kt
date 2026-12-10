package com.example.engine

import kotlin.math.sqrt

object MathEvaluator {
    fun evaluateSpokenExpression(expression: String): String? {
        val normalized = expression.lowercase()
            .replace("plus", "+")
            .replace("added to", "+")
            .replace("minus", "-")
            .replace("subtracted by", "-")
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace(Regex("""(?<=\d)\s*x\s*(?=\d)"""), " * ")
            .replace("divided by", "/")
            .replace("over", "/")
            .replace("square root of", "sqrt")
            .replace("root of", "sqrt")
            .replace("percent of", "%")

        try {
            // Square root test
            if (normalized.contains("sqrt")) {
                val numPart = normalized.substringAfter("sqrt").trim().filter { it.isDigit() || it == '.' }
                val value = numPart.toDoubleOrNull()
                if (value != null) {
                    val result = sqrt(value)
                    val resultString = if (result % 1.0 == 0.0) result.toLong().toString() else String.format("%.2f", result)
                    return "Square root of $numPart is $resultString"
                }
            }

            // Percentage test
            if (normalized.contains("%")) {
                val parts = normalized.split("%").map { it.trim().filter { c -> c.isDigit() || c == '.' } }
                if (parts.size == 2) {
                    val p = parts[0].toDoubleOrNull()
                    val total = parts[1].toDoubleOrNull()
                    if (p != null && total != null) {
                        val res = (p / 100.0) * total
                        val resStr = if (res % 1.0 == 0.0) res.toLong().toString() else String.format("%.2f", res)
                        return "$p percent of $total is $resStr"
                    }
                }
            }

            // Simple binary operations (+, -, *, /)
            val regex = Regex("""(-?\d+(\.\d+)?)\s*([\+\-\*/])\s*(-?\d+(\.\d+)?)""")
            val match = regex.find(normalized)
            if (match != null) {
                val (num1Str, _, op, num2Str) = match.destructured
                val num1 = num1Str.toDouble()
                val num2 = num2Str.toDouble()

                val result = when (op) {
                    "+" -> num1 + num2
                    "-" -> num1 - num2
                    "*" -> num1 * num2
                    "/" -> if (num2 != 0.0) num1 / num2 else Double.NaN
                    else -> Double.NaN
                }

                if (result.isNaN()) {
                    return "Cannot divide by zero"
                }

                val resultString = if (result % 1.0 == 0.0) result.toLong().toString() else String.format("%.2f", result)
                val opName = when (op) {
                    "+" -> "plus"
                    "-" -> "minus"
                    "*" -> "multiplied by"
                    "/" -> "divided by"
                    else -> "equals"
                }
                return "$num1Str $opName $num2Str equals $resultString"
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return null
    }
}
