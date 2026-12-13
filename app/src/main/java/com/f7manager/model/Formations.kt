package com.f7manager.model

/** Posición de un puesto sobre el campo: x de 0 (izquierda) a 1, y de 0 (portería rival) a 1 (portería propia). */
data class SlotSpec(val label: String, val x: Float, val y: Float)

data class Formation(val name: String, val slots: List<SlotSpec>)

object Formations {
    const val DEFAULT = "3-2-1"

    /** Todas las formaciones tienen 7 puestos; el puesto 0 es siempre el portero. */
    val all: List<Formation> = listOf(
        build("3-2-1", listOf("DEF", "DEF", "DEF"), listOf("MED", "MED"), listOf("DEL")),
        build("2-3-1", listOf("DEF", "DEF"), listOf("MED", "MED", "MED"), listOf("DEL")),
        build("3-1-2", listOf("DEF", "DEF", "DEF"), listOf("MED"), listOf("DEL", "DEL")),
        build("2-2-2", listOf("DEF", "DEF"), listOf("MED", "MED"), listOf("DEL", "DEL")),
        build("3-3", listOf("DEF", "DEF", "DEF"), listOf("EXT", "DEL", "EXT")),
        build("2-1-2-1", listOf("DEF", "DEF"), listOf("MCD"), listOf("MED", "MED"), listOf("DEL")),
        build("1-3-2", listOf("LIB"), listOf("MED", "MED", "MED"), listOf("DEL", "DEL")),
    )

    fun byName(name: String?): Formation = all.firstOrNull { it.name == name } ?: all.first()

    private fun build(name: String, vararg rows: List<String>): Formation {
        val slots = mutableListOf(SlotSpec("POR", 0.5f, 0.88f))
        val n = rows.size
        rows.forEachIndexed { i, row ->
            val y = if (n == 1) 0.5f else 0.70f - i * (0.54f / (n - 1))
            row.forEachIndexed { j, label ->
                slots += SlotSpec(label, (j + 1f) / (row.size + 1f), y)
            }
        }
        check(slots.size == 7) { "La formación $name debe tener 7 puestos" }
        return Formation(name, slots)
    }
}
