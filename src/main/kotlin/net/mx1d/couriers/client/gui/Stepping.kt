package net.mx1d.couriers.client.gui

// lands on multiples of the step, so 1 goes to 16 and 32 instead of 17 and 33
fun stepped(value: Int, up: Boolean, step: Int, range: IntRange): Int {
    val next = if (up) Math.floorDiv(value, step) + 1 else Math.ceilDiv(value, step) - 1
    return (next * step).coerceIn(range)
}

// how far to shift a dashed line so it seems to run from its start to its end
fun dashOffset(ticks: Float, speed: Float, period: Int): Float = (period - ticks * speed % period) % period
