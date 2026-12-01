package me.myraclez.betternotes.ink

import androidx.ink.brush.Brush
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.InputToolType
import androidx.ink.brush.StockBrushes
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import me.myraclez.betternotes.core.model.BrushKind
import me.myraclez.betternotes.core.model.InputTool
import me.myraclez.betternotes.core.model.StrokeRecord

/** Converts between the stored [StrokeRecord] and androidx.ink objects. Runs off the draw path. */
object StrokeConversion {
    private val fountain: BrushFamily by lazy { StockBrushes.pressurePen() }
    private val ballpoint: BrushFamily by lazy { StockBrushes.marker() }
    private val highlighter: BrushFamily by lazy { StockBrushes.highlighter() }

    /** Highlighter ink is see-through so the writing under it stays readable. */
    private const val HIGHLIGHTER_ALPHA = 0x66

    fun brush(kind: BrushKind, color: Int, size: Float, epsilon: Float = StrokeRecord.DEFAULT_EPSILON): Brush {
        val family = when (kind) {
            BrushKind.FOUNTAIN_PEN, BrushKind.BRUSH_PEN -> fountain
            BrushKind.BALLPOINT_PEN -> ballpoint
            BrushKind.HIGHLIGHTER -> highlighter
        }
        val argb = if (kind == BrushKind.HIGHLIGHTER) (color and 0x00FFFFFF) or (HIGHLIGHTER_ALPHA shl 24) else color
        return Brush.createWithColorIntArgb(family, argb, size, epsilon)
    }

    fun toInk(record: StrokeRecord): Stroke {
        val batch = MutableStrokeInputBatch()
        val tool = record.inputTool.toInk()
        val hasPressure = record.pressures.isNotEmpty()
        val hasTilt = record.tilts.isNotEmpty()
        val hasOrientation = record.orientations.isNotEmpty()
        for (i in 0 until record.pointCount) {
            batch.add(
                tool,
                record.xs[i],
                record.ys[i],
                record.times[i].toLong(),
                StrokeInput.NO_STROKE_UNIT_LENGTH,
                if (hasPressure) record.pressures[i] else StrokeInput.NO_PRESSURE,
                if (hasTilt) record.tilts[i] else StrokeInput.NO_TILT,
                if (hasOrientation) record.orientations[i] else StrokeInput.NO_ORIENTATION,
            )
        }
        return Stroke(brush(record.brush, record.color, record.size, record.epsilon), batch)
    }

    fun toRecord(id: Long, kind: BrushKind, color: Int, stroke: Stroke): StrokeRecord {
        val inputs = stroke.inputs
        val count = inputs.size
        val scratch = StrokeInput()
        val xs = FloatArray(count)
        val ys = FloatArray(count)
        val times = IntArray(count)
        val pressures = if (inputs.hasPressure()) FloatArray(count) else FloatArray(0)
        val tilts = if (inputs.hasTilt()) FloatArray(count) else FloatArray(0)
        val orientations = if (inputs.hasOrientation()) FloatArray(count) else FloatArray(0)
        var tool = InputToolType.UNKNOWN
        for (i in 0 until count) {
            inputs.populate(i, scratch)
            if (i == 0) tool = scratch.toolType
            xs[i] = scratch.x
            ys[i] = scratch.y
            times[i] = scratch.elapsedTimeMillis.toInt()
            if (pressures.isNotEmpty()) pressures[i] = scratch.pressure
            if (tilts.isNotEmpty()) tilts[i] = scratch.tiltRadians
            if (orientations.isNotEmpty()) orientations[i] = scratch.orientationRadians
        }
        return StrokeRecord(
            id = id,
            brush = kind,
            color = color,
            size = stroke.brush.size,
            xs = xs,
            ys = ys,
            times = times,
            pressures = pressures,
            tilts = tilts,
            orientations = orientations,
            inputTool = tool.toModel(),
            epsilon = stroke.brush.epsilon,
        )
    }

    private fun Int.toInk(): InputToolType = when (this) {
        InputTool.STYLUS -> InputToolType.STYLUS
        InputTool.TOUCH -> InputToolType.TOUCH
        InputTool.MOUSE -> InputToolType.MOUSE
        else -> InputToolType.UNKNOWN
    }

    private fun InputToolType.toModel(): Int = when (this) {
        InputToolType.STYLUS -> InputTool.STYLUS
        InputToolType.TOUCH -> InputTool.TOUCH
        InputToolType.MOUSE -> InputTool.MOUSE
        else -> InputTool.UNKNOWN
    }
}
