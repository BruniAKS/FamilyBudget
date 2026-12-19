package ru.familybudget.core.importing

object Csv {
    fun records(text: String, separator: Char = ';'): List<List<String>> {
        val src = text.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var i = 0
        var quoted = false
        while (i < src.length) {
            val c = src[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < src.length && src[i + 1] == '"') {
                        cell.append('"')
                        i += 2
                    } else {
                        quoted = false
                        i++
                    }
                } else {
                    cell.append(c)
                    i++
                }
            } else {
                when (c) {
                    '"' -> {
                        quoted = true
                        i++
                    }
                    separator -> {
                        row.add(cell.toString())
                        cell.clear()
                        i++
                    }
                    '\n' -> {
                        row.add(cell.toString())
                        cell.clear()
                        if (row.any { it.isNotBlank() }) rows.add(row.toList())
                        row.clear()
                        i++
                    }
                    '\r' -> i++
                    else -> {
                        cell.append(c)
                        i++
                    }
                }
            }
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            if (row.any { it.isNotBlank() }) rows.add(row.toList())
        }
        return rows
    }

    fun escape(value: String): String {
        val needs = value.any { it == ';' || it == '"' || it == '\n' || it == '\r' }
        if (!needs) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }
}
