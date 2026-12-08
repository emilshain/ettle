package io.github.emilshain.ettle.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Material expressive shape set, taken from `androidx.compose.material3.MaterialShapes`
 * (Copyright 2024 The Android Open Source Project, Apache 2.0) and drawn through
 * [androidx.graphics.shapes] instead of upgrading Material to the version that ships the class.
 *
 * Only the four the illustrations use are here, with the same vertices, roundings and repetition
 * as the originals, so a shape here is the shape the reference app draws — not a lookalike.
 */
object ExpressiveShapes {

    private val cornerRound15 = CornerRounding(radius = .15f)
    private val cornerRound50 = CornerRounding(radius = .5f)

    /** A sun with eight soft points. */
    val Sunny: RoundedPolygon by lazy { sunny().normalized() }

    /** A four-lobed cookie. */
    val Cookie4Sided: RoundedPolygon by lazy { cookie4().normalized() }

    /** An eight-petal flower. */
    val Flower: RoundedPolygon by lazy { flower().normalized() }

    /** A ten-pointed burst with very small roundings. */
    val SoftBurst: RoundedPolygon by lazy { softBurst().normalized() }

    /** A nine-pointed cookie: a star whose points are rounded until they are almost lobes. */
    val Cookie9Sided: RoundedPolygon by lazy { cookie9().normalized() }

    private fun sunny(): RoundedPolygon {
        return RoundedPolygon.star(
            numVerticesPerRadius = 8,
            innerRadius = .8f,
            rounding = cornerRound15,
        )
    }

    private fun cookie9(): RoundedPolygon {
        return RoundedPolygon.star(
            numVerticesPerRadius = 9,
            innerRadius = .8f,
            rounding = cornerRound50,
        )
    }

    private fun cookie4(): RoundedPolygon {
        return customPolygon(
            listOf(
                PointNRound(Offset(1.237f, 1.236f), CornerRounding(0.258f)),
                PointNRound(Offset(0.500f, 0.918f), CornerRounding(0.233f)),
            ),
            4,
        )
    }

    private fun flower(): RoundedPolygon {
        return customPolygon(
            listOf(
                PointNRound(Offset(0.370f, 0.187f)),
                PointNRound(Offset(0.416f, 0.049f), CornerRounding(0.381f)),
                PointNRound(Offset(0.479f, 0.001f), CornerRounding(0.095f)),
            ),
            reps = 8,
            mirroring = true,
        )
    }

    private fun softBurst(): RoundedPolygon {
        return customPolygon(
            listOf(
                PointNRound(Offset(0.193f, 0.277f), CornerRounding(0.053f)),
                PointNRound(Offset(0.176f, 0.055f), CornerRounding(0.053f)),
            ),
            reps = 10,
        )
    }

    private data class PointNRound(
        val o: Offset,
        val r: CornerRounding = CornerRounding.Unrounded,
    )

    private fun doRepeat(
        points: List<PointNRound>,
        reps: Int,
        center: Offset,
        mirroring: Boolean,
    ) = if (mirroring) {
        buildList {
            val angles = points.map { (it.o - center).angleDegrees() }
            val distances = points.map { (it.o - center).getDistance() }
            val actualReps = reps * 2
            val sectionAngle = 360f / actualReps
            repeat(actualReps) {
                points.indices.forEach { index ->
                    val i = if (it % 2 == 0) index else points.lastIndex - index
                    if (i > 0 || it % 2 == 0) {
                        val a = (
                            sectionAngle * it +
                                if (it % 2 == 0) angles[i]
                                else sectionAngle - angles[i] + 2 * angles[0]
                            ).toRadians()
                        val finalPoint = Offset(cos(a), sin(a)) * distances[i] + center
                        add(PointNRound(finalPoint, points[i].r))
                    }
                }
            }
        }
    } else {
        points.size.let { np ->
            (0 until np * reps).map {
                val point = points[it % np].o.rotateDegrees((it / np) * 360f / reps, center)
                PointNRound(point, points[it % np].r)
            }
        }
    }

    private fun Offset.rotateDegrees(angle: Float, center: Offset = Offset.Zero) =
        (angle.toRadians()).let { a ->
            val off = this - center
            Offset(off.x * cos(a) - off.y * sin(a), off.x * sin(a) + off.y * cos(a)) + center
        }

    private fun Float.toRadians(): Float = this / 360f * 2 * PI.toFloat()

    private fun Offset.angleDegrees() = atan2(y, x) * 180f / PI.toFloat()

    private fun customPolygon(
        pnr: List<PointNRound>,
        reps: Int,
        center: Offset = Offset(0.5f, 0.5f),
        mirroring: Boolean = false,
    ): RoundedPolygon {
        val actualPoints = doRepeat(pnr, reps, center, mirroring)
        return RoundedPolygon(
            vertices = FloatArray(actualPoints.size * 2) { ix ->
                actualPoints[ix / 2].o.let { if (ix % 2 == 0) it.x else it.y }
            },
            perVertexRounding = buildList { for (p in actualPoints) add(p.r) },
            centerX = center.x,
            centerY = center.y,
        )
    }
}

/** The polygon as a [Shape]: scaled to the size it is drawn at and centred in it. */
fun RoundedPolygon.toShape(): Shape = object : Shape {
    private val androidPath = toPath()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        path.addPath(androidPath.asComposePath())
        path.transform(Matrix().apply { scale(x = size.width, y = size.height) })
        path.translate(size.center - path.getBounds().center)
        return Outline.Generic(path)
    }
}
