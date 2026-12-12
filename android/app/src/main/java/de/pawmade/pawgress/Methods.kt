package de.pawmade.pawgress

enum class Method(val key: String, val title: String, val kg: String?, val quantity: String = "Wiederholungen") {
    BAR("weight_reps", "Gewicht × Wiederholungen", "Gewicht (kg)"),
    REPS("reps", "Nur Wiederholungen", null),
    EXTRA("extra", "Körpergewicht + Zusatz", "Zusatz (kg)"),
    SUPPORT("support", "Mit Unterstützung", "Hilfe (kg)"),
    TIME("time", "Dauer", null, "Sekunden"),
    CARRY("carry", "Gewicht × Distanz", "Gesamt (kg)", "Meter"),
    PAIR("pair", "Zwei Hanteln gleichzeitig", "Je Hantel (kg)"),
    SIDE("side", "Links und rechts getrennt", "Je Seite (kg)", "Links");

    val basis get() = when (this) {
        PAIR -> "per_dumbbell"
        SIDE -> "per_side"
        EXTRA, SUPPORT, TIME, REPS -> key
        else -> "total"
    }
}

fun methodOf(key: String) = Method.entries.first { it.key == key }

val catalog = listOf(
    Exercise("bench-press", "Bankdrücken", "Brust", equipment = "Langhantel"),
    Exercise("pushup", "Liegestütze", "Brust", "reps"),
    Exercise("chest", "Brustpresse", "Brust", equipment = "Maschine"),
    Exercise("fly", "Butterfly", "Brust", equipment = "Maschine"),
    Exercise("pullup", "Klimmzüge", "Rücken", "extra", "Stange"),
    Exercise("assisted", "Klimmzüge mit Hilfe", "Rücken", "support", "Maschine"),
    Exercise("lat", "Latzug", "Rücken", equipment = "Kabelzug"),
    Exercise("row", "Rudern sitzend", "Rücken", equipment = "Kabelzug"),
    Exercise("single-row", "Einarmiges Rudern", "Rücken", "side", "Kurzhantel"),
    Exercise("deadlift", "Kreuzheben", "Rücken", equipment = "Langhantel"),
    Exercise("squat", "Kniebeugen", "Beine", equipment = "Langhantel"),
    Exercise("leg-press", "Beinpresse", "Beine", equipment = "Maschine"),
    Exercise("leg-curl", "Beinbeuger", "Beine", equipment = "Maschine"),
    Exercise("leg-extension", "Beinstrecker", "Beine", equipment = "Maschine"),
    Exercise("hip", "Hip Thrust", "Gesäß", equipment = "Langhantel"),
    Exercise("press", "Schulterdrücken", "Schultern", "pair", "Kurzhanteln"),
    Exercise("lateral", "Seitheben", "Schultern", "pair", "Kurzhanteln"),
    Exercise("curl", "Bizepscurls", "Arme", "pair", "Kurzhanteln"),
    Exercise("triceps", "Trizepsdrücken", "Arme", equipment = "Kabelzug"),
    Exercise("dip", "Dips", "Arme", "extra", "Barren"),
    Exercise("crunch", "Crunches", "Rumpf", "reps"),
    Exercise("plank", "Plank", "Rumpf", "time"),
    Exercise("hang", "Dead Hang", "Unterarme", "time", "Stange"),
    Exercise("carry", "Farmer’s Walk", "Ganzkörper", "carry", "Kurzhanteln")
)

fun Lift.validated(): Lift? {
    val type = methodOf(method)
    val g = if (type.kg == null) null else {
        val kg = weight.replace(',', '.')
        if (!kg.matches(Regex("[0-9]{1,4}([.][0-9]{1,3})?"))) return null
        kg.toBigDecimal().movePointRight(3).intValueExact()
    }
    if (g == 0 && type != Method.EXTRA) return null
    val n = reps.toIntOrNull() ?: return null
    if (n <= 0 || (type == Method.SIDE && (right.toIntOrNull() ?: 0) <= 0)) return null
    return copy(grams = g, count = n, done = true)
}

fun Lift.volumeGrams(): Long? {
    if (!done || warmup) return null
    val weightGrams = grams?.toLong() ?: return null
    return when (methodOf(method)) {
        Method.BAR -> weightGrams * count!!
        Method.PAIR -> weightGrams * 2 * count!!
        Method.SIDE -> weightGrams * (count!!.toLong() + right.toInt())
        else -> null
    }
}

fun Lift.summary() = when (methodOf(method)) {
    Method.TIME -> "$reps s"
    Method.REPS -> "$reps Wdh."
    Method.CARRY -> "$weight kg · $reps m"
    Method.EXTRA -> "+$weight kg × $reps"
    Method.SUPPORT -> "$weight kg Hilfe × $reps"
    Method.PAIR -> "2 × $weight kg · $reps Wdh."
    Method.SIDE -> "$weight kg · L $reps / R $right"
    Method.BAR -> "$weight kg  ×  $reps"
}

fun remaining(end: Long, now: Long) = ((end - now).coerceAtLeast(0) + 999) / 1000
fun clock(seconds: Long): String = "%02d:%02d".format(seconds / 60, seconds % 60)
