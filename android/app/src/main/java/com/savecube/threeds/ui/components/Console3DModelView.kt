package com.savecube.threeds.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.savecube.threeds.model.ConsoleType
import com.savecube.threeds.model.SyncState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Compose 120fps Real-Time 3D Perspective Console Model Renderer!
 * Renders authentic rotating 3D hardware models for every console (3DS, NDS, GBA, GBC, PSP, PS2,
 * NGC, Wii, PS1, N64, DC, SS, SFC, FC, MD, PCE, WS, VB, Arcade Cabinet, DOS PC, etc.)
 * with directional Lambert + specular lighting, painter's depth sorting, glowing screens & LEDs,
 * gentle levitation bob, and a breathing soft ground shadow.
 */
@Composable
fun Console3DModelView(
    consoleType: ConsoleType,
    syncState: SyncState? = null,
    showSyncBadge: Boolean = false,
    size: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val mesh = remember(consoleType) { ConsoleMeshFactory.buildMesh(consoleType) }
    val infinite = rememberInfiniteTransition(label = "console3d_${consoleType.id}")

    // Smooth continuous turntable rotation (360 deg every 9.5 seconds, like Nintendo 3DS Home Menu!)
    val yawRad by infinite.animateFloat(
        initialValue = -0.55f,
        targetValue = (-0.55f + 2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(tween(9500, easing = LinearEasing), RepeatMode.Restart),
        label = "yaw"
    )
    // Gentle levitation bob
    val bobPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "bob"
    )

    val bobOffset = sin(bobPhase) * 0.036f
    val pitchRad = 0.34f + sin(bobPhase) * 0.035f // Classic 3DS hero viewing tilt (~20 deg from above)
    val shadowScale = 0.88f - sin(bobPhase) * 0.07f
    val accentGlow = Color(consoleType.accentHex)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width * 0.5f
            val cy = this.size.height * (0.47f + bobOffset)
            val focal = this.size.minDimension * 1.18f
            val camDist = 3.25f

            // Subtle console-tinted showcase halo behind the 3D hardware
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentGlow.copy(alpha = 0.16f),
                        accentGlow.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(cx, this.size.height * 0.48f),
                    radius = this.size.minDimension * 0.49f
                ),
                radius = this.size.minDimension * 0.49f,
                center = Offset(cx, this.size.height * 0.48f)
            )

            // Grounded breathing shadow directly underneath the levitating hardware
            val shadowW = this.size.width * 0.56f * shadowScale
            val shadowH = (this.size.height * 0.075f).coerceAtLeast(4f)
            drawOval(
                color = Color.Black.copy(alpha = 0.14f),
                topLeft = Offset(cx - shadowW * 0.5f, this.size.height * 0.87f),
                size = Size(shadowW, shadowH)
            )

                val cosY = cos(yawRad)
                val sinY = sin(yawRad)
                val cosX = cos(pitchRad)
                val sinX = sin(pitchRad)

                // Key directional light from upper-front-left + cool rim fill
                val lx = -0.45f
                val ly = 0.78f
                val lz = 0.44f
                val lLen = sqrt(lx * lx + ly * ly + lz * lz)
                val nlx = lx / lLen
                val nly = ly / lLen
                val nlz = lz / lLen

                fun transform(v: Vec3): Vec3 {
                    // Rotate Y (turntable)
                    val x1 = v.x * cosY + v.z * sinY
                    val y1 = v.y
                    val z1 = -v.x * sinY + v.z * cosY
                    // Rotate X (tilt)
                    val y2 = y1 * cosX - z1 * sinX
                    val z2 = y1 * sinX + z1 * cosX
                    return Vec3(x1, y2, z2)
                }

                // Transform and depth-sort visible faces
                val renderFaces = ArrayList<ProjectedFace>(mesh.faces.size)
                for (face in mesh.faces) {
                    val tv0 = transform(face.v0)
                    val tv1 = transform(face.v1)
                    val tv2 = transform(face.v2)
                    val tv3 = transform(face.v3)

                    // Face normal in view space
                    val ux = tv1.x - tv0.x
                    val uy = tv1.y - tv0.y
                    val uz = tv1.z - tv0.z
                    val vx = tv2.x - tv0.x
                    val vy = tv2.y - tv0.y
                    val vz = tv2.z - tv0.z
                    var nx = uy * vz - uz * vy
                    var ny = uz * vx - ux * vz
                    var nz = ux * vy - uy * vx
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz)
                    if (nLen < 1e-5f) continue
                    nx /= nLen
                    ny /= nLen
                    nz /= nLen

                    val avgZ = (tv0.z + tv1.z + tv2.z + tv3.z) * 0.25f
                    val avgX = (tv0.x + tv1.x + tv2.x + tv3.x) * 0.25f
                    val avgY = (tv0.y + tv1.y + tv2.y + tv3.y) * 0.25f

                    // Back-face culling against perspective camera at (0, 0, camDist)
                    val toCamX = -avgX
                    val toCamY = -avgY
                    val toCamZ = camDist - avgZ
                    if (!face.doubleSided && (nx * toCamX + ny * toCamY + nz * toCamZ) <= 0f) {
                        continue
                    }

                    fun project(p: Vec3): Offset {
                        val depth = (camDist - p.z).coerceAtLeast(0.5f)
                        val s = focal / depth
                        return Offset(cx + p.x * s, cy - p.y * s)
                    }

                    val p0 = project(tv0)
                    val p1 = project(tv1)
                    val p2 = project(tv2)
                    val p3 = project(tv3)

                    val shaded = if (face.emissive) {
                        face.color
                    } else {
                        val ndotl = max(0f, nx * nlx + ny * nly + nz * nlz)
                        // Subtle bottom/back rim light so dark consoles (PSP/PS2/SS) always look crisp & dimensional
                        val rim = max(0f, -nz * 0.35f + ny * 0.2f)
                        val diffuse = 0.44f + ndotl * 0.56f + rim * 0.14f
                        // Specular highlight for glossy Nintendo plastic feel
                        val hx = nlx
                        val hy = nly
                        val hz = nlz + 1f
                        val hLen = sqrt(hx * hx + hy * hy + hz * hz)
                        val spec = if (face.glossy) {
                            val ndoth = max(0f, (nx * hx + ny * hy + nz * hz) / hLen)
                            val p8 = ndoth * ndoth * ndoth * ndoth
                            p8 * p8 * 0.34f
                        } else 0f
                        shadeColor(face.color, diffuse, spec)
                    }

                    // Slight depth bias for detail decals (screens, buttons, LEDs) so they never Z-fight;
                    // decals with a parent sortAnchor share their host chassis face's exact depth so off-center
                    // D-pads and ABXY buttons NEVER disappear behind the chassis at oblique rotation angles!
                    val sortZ = if (face.sortAnchor != null) {
                        transform(face.sortAnchor).z + face.zBias
                    } else {
                        avgZ + face.zBias
                    }
                    renderFaces.add(
                        ProjectedFace(
                            p0 = p0,
                            p1 = p1,
                            p2 = p2,
                            p3 = p3,
                            depthZ = sortZ,
                            color = shaded,
                            strokeAlpha = if (face.emissive) 0.18f else 0.12f
                        )
                    )
                }

                // Painter's sort: farthest first (smallest Z -> largest Z, since camera is at +camDist)
                renderFaces.sortBy { it.depthZ }

                val path = Path()
                for (rf in renderFaces) {
                    path.reset()
                    path.moveTo(rf.p0.x, rf.p0.y)
                    path.lineTo(rf.p1.x, rf.p1.y)
                    path.lineTo(rf.p2.x, rf.p2.y)
                    path.lineTo(rf.p3.x, rf.p3.y)
                    path.close()
                    drawPath(path, rf.color)
                    drawPath(
                        path,
                        color = Color.Black.copy(alpha = rf.strokeAlpha),
                        style = Stroke(width = 0.85.dp.toPx(), join = StrokeJoin.Round)
                    )
                }
            }

            if (showSyncBadge && syncState != null) {
                SyncStateCornerBadge(
                    state = syncState,
                    size = (size.value * 0.18f).dp.coerceIn(16.dp, 26.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                )
            }
        }
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class Face3D(
    val v0: Vec3,
    val v1: Vec3,
    val v2: Vec3,
    val v3: Vec3,
    val color: Color,
    val emissive: Boolean = false,
    val glossy: Boolean = true,
    val zBias: Float = 0f,
    val doubleSided: Boolean = false,
    val sortAnchor: Vec3? = null
)

private data class ProjectedFace(
    val p0: Offset,
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val depthZ: Float,
    val color: Color,
    val strokeAlpha: Float
)

private data class Mesh3D(val faces: List<Face3D>)

private fun shadeColor(c: Color, mul: Float, spec: Float): Color {
    val r = (c.red * mul + spec).coerceIn(0f, 1f)
    val g = (c.green * mul + spec).coerceIn(0f, 1f)
    val b = (c.blue * mul + spec).coerceIn(0f, 1f)
    return Color(r, g, b, c.alpha)
}

/**
 * Procedural 3D Console Mesh Builder — builds iconic, immediately recognizable 3D hardware
 * silhouettes for every supported handheld and home console!
 */
private object ConsoleMeshFactory {

    private class Builder {
        val faces = mutableListOf<Face3D>()
        private var lastTopAnchor: Vec3? = null
        private var lastFrontAnchor: Vec3? = null
        private var lastBackAnchor: Vec3? = null

        /**
         * Adds a 3D axis-aligned box centered at (cx, cy, cz) with size (w, h, d),
         * optionally rotated around a local X pivot (for clamshell lids like 3DS / NDS!).
         */
        fun addBox(
            cx: Float,
            cy: Float,
            cz: Float,
            w: Float,
            h: Float,
            d: Float,
            color: Color,
            topColor: Color = color,
            frontColor: Color = color,
            emissive: Boolean = false,
            glossy: Boolean = true,
            zBias: Float = 0f,
            pivotX: Float = 0f,
            pivotY: Float = 0f,
            pivotZ: Float = 0f,
            rotXDeg: Float = 0f,
            rotZDeg: Float = 0f,
            updateAnchors: Boolean = true
        ) {
            val hw = w * 0.5f
            val hh = h * 0.5f
            val hd = d * 0.5f

            fun pt(lx: Float, ly: Float, lz: Float): Vec3 {
                var x = cx + lx - pivotX
                var y = cy + ly - pivotY
                var z = cz + lz - pivotZ
                if (rotXDeg != 0f) {
                    val rad = (rotXDeg * PI / 180.0).toFloat()
                    val c = cos(rad)
                    val s = sin(rad)
                    val ny = y * c - z * s
                    val nz = y * s + z * c
                    y = ny
                    z = nz
                }
                if (rotZDeg != 0f) {
                    val rad = (rotZDeg * PI / 180.0).toFloat()
                    val c = cos(rad)
                    val s = sin(rad)
                    val nx = x * c - y * s
                    val ny = x * s + y * c
                    x = nx
                    y = ny
                }
                return Vec3(x + pivotX, y + pivotY, z + pivotZ)
            }

            // 8 corners
            val p000 = pt(-hw, -hh, -hd)
            val p100 = pt(hw, -hh, -hd)
            val p110 = pt(hw, hh, -hd)
            val p010 = pt(-hw, hh, -hd)
            val p001 = pt(-hw, -hh, hd)
            val p101 = pt(hw, -hh, hd)
            val p111 = pt(hw, hh, hd)
            val p011 = pt(-hw, hh, hd)

            if (updateAnchors) {
                lastTopAnchor = pt(0f, hh, 0f)
                lastFrontAnchor = pt(0f, 0f, hd)
                lastBackAnchor = pt(0f, 0f, -hd)
            }

            // Winding CCW when viewed from outside (+normal outward)
            faces.add(Face3D(p001, p101, p111, p011, frontColor, emissive, glossy, zBias)) // Front (+Z)
            faces.add(Face3D(p100, p000, p010, p110, color, emissive, glossy, zBias))      // Back (-Z)
            faces.add(Face3D(p011, p111, p110, p010, topColor, emissive, glossy, zBias))   // Top (+Y)
            faces.add(Face3D(p000, p100, p101, p001, color, emissive, glossy, zBias))      // Bottom (-Y)
            faces.add(Face3D(p101, p100, p110, p111, color, emissive, glossy, zBias))      // Right (+X)
            faces.add(Face3D(p000, p001, p011, p010, color, emissive, glossy, zBias))      // Left (-X)
        }

        /**
         * Adds a single-sided outward-facing (+Y) surface decal — CANNOT bleed through the underside
         * and inherits its host top face's sortAnchor so off-center D-pads/buttons NEVER vanish!
         */
        fun addTopDecal(
            cx: Float,
            y: Float,
            cz: Float,
            w: Float,
            d: Float,
            color: Color,
            emissive: Boolean = false,
            zBias: Float = 0.04f,
            pivotY: Float = 0f,
            pivotZ: Float = 0f,
            rotXDeg: Float = 0f
        ) {
            val hw = w * 0.5f
            val hd = d * 0.5f
            val liftY = y + 0.008f
            fun pt(lx: Float, ly: Float, lz: Float): Vec3 {
                val x = cx + lx
                var py = ly - pivotY
                var pz = cz + lz - pivotZ
                if (rotXDeg != 0f) {
                    val rad = (rotXDeg * PI / 180.0).toFloat()
                    val c = cos(rad)
                    val s = sin(rad)
                    val ny = py * c - pz * s
                    val nz = py * s + pz * c
                    py = ny
                    pz = nz
                }
                return Vec3(x, py + pivotY, pz + pivotZ)
            }
            val p011 = pt(-hw, liftY, hd)
            val p111 = pt(hw, liftY, hd)
            val p110 = pt(hw, liftY, -hd)
            val p010 = pt(-hw, liftY, -hd)
            faces.add(
                Face3D(
                    p011, p111, p110, p010,
                    color, emissive, glossy = true,
                    zBias = zBias * 0.12f,
                    sortAnchor = lastTopAnchor
                )
            )
        }

        /**
         * Adds a single-sided outward-facing (+Z) front decal — 100% back-face culled from behind
         * and inherits its host front face's sortAnchor so D-pads/ABXY/screens NEVER vanish at any angle!
         */
        fun addFrontDecal(
            cx: Float,
            cy: Float,
            z: Float,
            w: Float,
            h: Float,
            color: Color,
            emissive: Boolean = false,
            zBias: Float = 0.04f,
            pivotY: Float = 0f,
            pivotZ: Float = 0f,
            rotXDeg: Float = 0f,
            rotZDeg: Float = 0f
        ) {
            val hw = w * 0.5f
            val hh = h * 0.5f
            val liftZ = z + 0.008f
            fun pt(lx: Float, ly: Float, lz: Float): Vec3 {
                var x = cx + lx
                var y = cy + ly - pivotY
                var pz = lz - pivotZ
                if (rotXDeg != 0f) {
                    val rad = (rotXDeg * PI / 180.0).toFloat()
                    val c = cos(rad)
                    val s = sin(rad)
                    val ny = y * c - pz * s
                    val nz = y * s + pz * c
                    y = ny
                    pz = nz
                }
                if (rotZDeg != 0f) {
                    val rad = (rotZDeg * PI / 180.0).toFloat()
                    val c = cos(rad)
                    val s = sin(rad)
                    val nx = x * c - y * s
                    val ny = x * s + y * c
                    x = nx
                    y = ny
                }
                return Vec3(x, y + pivotY, pz + pivotZ)
            }
            val p001 = pt(-hw, -hh, liftZ)
            val p101 = pt(hw, -hh, liftZ)
            val p111 = pt(hw, hh, liftZ)
            val p011 = pt(-hw, hh, liftZ)
            faces.add(
                Face3D(
                    p001, p101, p111, p011,
                    color, emissive, glossy = true,
                    zBias = zBias * 0.12f,
                    sortAnchor = lastFrontAnchor
                )
            )
        }

        /**
         * Adds a single-sided outward-facing (-Z) back decal (e.g. 3DS outer twin 3D cameras, PSP UMD ring!).
         */
        fun addBackDecal(
            cx: Float,
            cy: Float,
            z: Float,
            w: Float,
            h: Float,
            color: Color,
            emissive: Boolean = false,
            zBias: Float = 0.04f,
            pivotY: Float = 0f,
            pivotZ: Float = 0f,
            rotXDeg: Float = 0f
        ) {
            val hw = w * 0.5f
            val hh = h * 0.5f
            val liftZ = z - 0.008f
            fun pt(lx: Float, ly: Float, lz: Float): Vec3 {
                val x = cx + lx
                var y = cy + ly - pivotY
                var pz = lz - pivotZ
                if (rotXDeg != 0f) {
                    val rad = (rotXDeg * PI / 180.0).toFloat()
                    val c = cos(rad)
                    val s = sin(rad)
                    val ny = y * c - pz * s
                    val nz = y * s + pz * c
                    y = ny
                    pz = nz
                }
                return Vec3(x, y + pivotY, pz + pivotZ)
            }
            val p100 = pt(hw, -hh, liftZ)
            val p000 = pt(-hw, -hh, liftZ)
            val p010 = pt(-hw, hh, liftZ)
            val p110 = pt(hw, hh, liftZ)
            faces.add(
                Face3D(
                    p100, p000, p010, p110,
                    color, emissive, glossy = true,
                    zBias = zBias * 0.12f,
                    sortAnchor = lastBackAnchor
                )
            )
        }

        fun build(): Mesh3D = Mesh3D(faces)
    }

    fun buildMesh(consoleType: ConsoleType): Mesh3D = when (consoleType) {
        ConsoleType.N3DS -> build3DS()
        ConsoleType.NDS -> buildNDS()
        ConsoleType.GBA -> buildGBA()
        ConsoleType.GBC -> buildGBC()
        ConsoleType.PSP -> buildPSP()
        ConsoleType.PS2 -> buildPS2()
        ConsoleType.NGC -> buildNGC()
        ConsoleType.WII -> buildWii()
        ConsoleType.PS1 -> buildPS1()
        ConsoleType.N64 -> buildN64()
        ConsoleType.DC -> buildDreamcast()
        ConsoleType.SS -> buildSaturn()
        ConsoleType.SFC -> buildSFC()
        ConsoleType.FC -> buildFC()
        ConsoleType.MD -> buildMegaDrive()
        ConsoleType.ARCADE -> buildArcade()
        ConsoleType.DOS -> buildDosPc()
        ConsoleType.VB -> buildVirtualBoy()
        ConsoleType.PCE -> buildPce()
        ConsoleType.WS -> buildWonderSwan()
        else -> buildGenericCartridge(Color(consoleType.accentHex), Color(consoleType.secondaryHex))
    }

    // 1. Nintendo 3DS — Metallic Crimson Clamshell with Wide Top 3D Screen + Lower 4:3 Touch Screen + Circle Pad!
    private fun build3DS(): Mesh3D = Builder().apply {
        val shellRed = Color(0xFFD92B2B)
        val innerDark = Color(0xFF23272D)
        val hingeDark = Color(0xFF1A1D22)
        val screenGlow = Color(0xFF47C8FF)
        val screenGlow2 = Color(0xFF7AE1FF)

        // Lower base deck
        addBox(0f, -0.36f, 0.24f, 1.56f, 0.16f, 0.92f, color = shellRed, topColor = innerDark)
        // Lower 4:3 touch screen
        addTopDecal(0f, -0.27f, 0.25f, 0.72f, 0.56f, color = screenGlow, emissive = true, zBias = 0.06f)
        // Left Circle Pad + D-pad
        addTopDecal(-0.56f, -0.27f, 0.12f, 0.22f, 0.22f, color = Color(0xFFD0D5DC), zBias = 0.07f)
        addTopDecal(-0.56f, -0.27f, 0.42f, 0.18f, 0.06f, color = Color(0xFF3E444D), zBias = 0.07f)
        addTopDecal(-0.56f, -0.27f, 0.42f, 0.06f, 0.18f, color = Color(0xFF3E444D), zBias = 0.07f)
        // Right ABXY colorful buttons (New 3DS iconic 4 colors!)
        addTopDecal(0.56f, -0.27f, 0.16f, 0.08f, 0.08f, color = Color(0xFF2196F3), emissive = true, zBias = 0.08f) // X
        addTopDecal(0.56f, -0.27f, 0.34f, 0.08f, 0.08f, color = Color(0xFFFFC107), emissive = true, zBias = 0.08f) // B
        addTopDecal(0.47f, -0.27f, 0.25f, 0.08f, 0.08f, color = Color(0xFF4CAF50), emissive = true, zBias = 0.08f) // Y
        addTopDecal(0.65f, -0.27f, 0.25f, 0.08f, 0.08f, color = Color(0xFFF44336), emissive = true, zBias = 0.08f) // A
        // Power LED
        addTopDecal(0.64f, -0.27f, 0.58f, 0.07f, 0.04f, color = Color(0xFF00E676), emissive = true, zBias = 0.08f)

        // Hinge barrel
        addBox(0f, -0.27f, -0.22f, 1.48f, 0.14f, 0.14f, color = hingeDark)

        // Upper lid open at ~120 degrees (pivoted around hinge y=-0.27, z=-0.22)
        val lidTilt = -22f
        addBox(
            cx = 0f, cy = 0.22f, cz = -0.26f, w = 1.56f, h = 0.94f, d = 0.12f,
            color = shellRed, frontColor = innerDark,
            pivotY = -0.25f, pivotZ = -0.22f, rotXDeg = lidTilt
        )
        // Upper widescreen 16:9 3D display
        addFrontDecal(
            cx = 0f, cy = 0.22f, z = -0.19f, w = 1.12f, h = 0.66f,
            color = screenGlow2, emissive = true, zBias = 0.08f,
            pivotY = -0.25f, pivotZ = -0.22f, rotXDeg = lidTilt
        )
        // Tiny front camera dot
        addFrontDecal(
            cx = 0f, cy = 0.61f, z = -0.19f, w = 0.06f, h = 0.06f,
            color = Color(0xFF90A4AE), zBias = 0.09f,
            pivotY = -0.25f, pivotZ = -0.22f, rotXDeg = lidTilt
        )
        // Outer lid back: authentic 3DS twin 3D stereo cameras!
        addBackDecal(
            cx = -0.22f, cy = 0.44f, z = -0.32f, w = 0.11f, h = 0.11f,
            color = Color(0xFF1F252C), zBias = 0.05f,
            pivotY = -0.25f, pivotZ = -0.22f, rotXDeg = lidTilt
        )
        addBackDecal(
            cx = 0.22f, cy = 0.44f, z = -0.32f, w = 0.11f, h = 0.11f,
            color = Color(0xFF1F252C), zBias = 0.05f,
            pivotY = -0.25f, pivotZ = -0.22f, rotXDeg = lidTilt
        )
        addBackDecal(
            cx = -0.22f, cy = 0.44f, z = -0.325f, w = 0.05f, h = 0.05f,
            color = Color(0xFF78909C), zBias = 0.08f,
            pivotY = -0.25f, pivotZ = -0.22f, rotXDeg = lidTilt
        )
        addBackDecal(
            cx = 0.22f, cy = 0.44f, z = -0.325f, w = 0.05f, h = 0.05f,
            color = Color(0xFF78909C), zBias = 0.08f,
            pivotY = -0.25f, pivotZ = -0.22f, rotXDeg = lidTilt
        )
    }.build()

    // 2. Nintendo DS Lite — Sleek Cobalt Blue / Pearl Dual-Screen Clamshell!
    private fun buildNDS(): Mesh3D = Builder().apply {
        val dsBlue = Color(0xFF1976D2)
        val dsInner = Color(0xFF2196F3)
        val bezel = Color(0xFF172230)
        val screenCyan = Color(0xFF64D8FF)

        addBox(0f, -0.36f, 0.22f, 1.50f, 0.16f, 0.88f, color = dsBlue, topColor = dsInner)
        addTopDecal(0f, -0.27f, 0.23f, 0.72f, 0.56f, color = bezel, zBias = 0.05f)
        addTopDecal(0f, -0.26f, 0.23f, 0.64f, 0.48f, color = screenCyan, emissive = true, zBias = 0.07f)
        // D-pad & Buttons
        addTopDecal(-0.54f, -0.27f, 0.22f, 0.20f, 0.06f, color = Color(0xFFECEFF1), zBias = 0.07f)
        addTopDecal(-0.54f, -0.27f, 0.22f, 0.06f, 0.20f, color = Color(0xFFECEFF1), zBias = 0.07f)
        addTopDecal(0.54f, -0.27f, 0.14f, 0.07f, 0.07f, color = Color(0xFFECEFF1), zBias = 0.07f)
        addTopDecal(0.54f, -0.27f, 0.30f, 0.07f, 0.07f, color = Color(0xFFECEFF1), zBias = 0.07f)
        addTopDecal(0.46f, -0.27f, 0.22f, 0.07f, 0.07f, color = Color(0xFFECEFF1), zBias = 0.07f)
        addTopDecal(0.62f, -0.27f, 0.22f, 0.07f, 0.07f, color = Color(0xFFECEFF1), zBias = 0.07f)

        // Center hinge
        addBox(0f, -0.26f, -0.20f, 1.44f, 0.14f, 0.14f, color = Color(0xFF115293))
        // Upper lid (matching 4:3 screen)
        val tilt = -20f
        addBox(
            0f, 0.20f, -0.24f, 1.50f, 0.88f, 0.12f,
            color = dsBlue, frontColor = dsInner,
            pivotY = -0.25f, pivotZ = -0.20f, rotXDeg = tilt
        )
        addFrontDecal(
            0f, 0.20f, -0.17f, 0.72f, 0.56f, color = bezel, zBias = 0.06f,
            pivotY = -0.25f, pivotZ = -0.20f, rotXDeg = tilt
        )
        addFrontDecal(
            0f, 0.20f, -0.16f, 0.64f, 0.48f, color = screenCyan, emissive = true, zBias = 0.08f,
            pivotY = -0.25f, pivotZ = -0.20f, rotXDeg = tilt
        )
    }.build()

    // 3. Game Boy Advance (AGB-001) — Iconic Indigo Horizontal Handheld!
    private fun buildGBA(): Mesh3D = Builder().apply {
        val indigo = Color(0xFF5E35B1)
        val grip = Color(0xFF4527A0)
        val gray = Color(0xFFB0BEC5)

        // Side ergonomic shoulder grips (slightly recessed so front faceplate stays clean & flat!)
        addBox(-0.84f, -0.02f, -0.02f, 0.20f, 0.76f, 0.20f, color = indigo, updateAnchors = false)
        addBox(0.84f, -0.02f, -0.02f, 0.20f, 0.76f, 0.20f, color = indigo, updateAnchors = false)
        // L & R shoulder bumpers
        addBox(-0.68f, 0.46f, -0.02f, 0.40f, 0.10f, 0.20f, color = gray, updateAnchors = false)
        addBox(0.68f, 0.46f, -0.02f, 0.40f, 0.10f, 0.20f, color = gray, updateAnchors = false)
        // GBA Cartridge peeking slightly on top back
        addBox(0f, 0.44f, -0.09f, 0.68f, 0.14f, 0.09f, color = Color(0xFF37474F), updateAnchors = false)
        // Bottom trim
        addBox(0f, -0.43f, -0.01f, 1.32f, 0.08f, 0.20f, color = grip, updateAnchors = false)
        // Main center body (sets front anchor for screen, D-pad & A/B buttons!)
        addBox(0f, 0f, 0f, 1.66f, 0.88f, 0.24f, color = indigo)
        // Dark screen bezel + glowing 3:2 screen
        addFrontDecal(0f, 0.05f, 0.12f, 0.94f, 0.66f, color = Color(0xFF21262D), zBias = 0.05f)
        addFrontDecal(0f, 0.06f, 0.125f, 0.78f, 0.52f, color = Color(0xFF7CE8A8), emissive = true, zBias = 0.08f)
        // Left D-Pad
        addFrontDecal(-0.64f, 0.10f, 0.125f, 0.22f, 0.075f, color = gray, zBias = 0.08f)
        addFrontDecal(-0.64f, 0.10f, 0.125f, 0.075f, 0.22f, color = gray, zBias = 0.08f)
        // Right A & B buttons (angled slightly like real GBA!)
        addFrontDecal(0.58f, 0.04f, 0.125f, 0.12f, 0.12f, color = gray, zBias = 0.08f)
        addFrontDecal(0.72f, 0.14f, 0.125f, 0.12f, 0.12f, color = gray, zBias = 0.08f)
        // Green power LED
        addFrontDecal(0.56f, 0.32f, 0.125f, 0.05f, 0.05f, color = Color(0xFF00E676), emissive = true, zBias = 0.09f)
    }.build()

    // 4. Game Boy Color — Classic Upright Handheld!
    private fun buildGBC(): Mesh3D = Builder().apply {
        val teal = Color(0xFF2E9E5B)
        val dark = Color(0xFF222831)
        addBox(0f, 0f, 0f, 0.96f, 1.56f, 0.26f, color = teal)
        addFrontDecal(0f, 0.34f, 0.14f, 0.76f, 0.64f, color = dark, zBias = 0.05f)
        addFrontDecal(0f, 0.34f, 0.15f, 0.56f, 0.48f, color = Color(0xFFAED581), emissive = true, zBias = 0.08f)
        addFrontDecal(-0.31f, 0.42f, 0.15f, 0.05f, 0.05f, color = Color(0xFFFF3D00), emissive = true, zBias = 0.09f)
        // D-pad
        addFrontDecal(-0.24f, -0.26f, 0.14f, 0.24f, 0.08f, color = dark, zBias = 0.08f)
        addFrontDecal(-0.24f, -0.26f, 0.14f, 0.08f, 0.24f, color = dark, zBias = 0.08f)
        // A & B
        addFrontDecal(0.18f, -0.32f, 0.14f, 0.12f, 0.12f, color = Color(0xFFD81B60), zBias = 0.08f)
        addFrontDecal(0.32f, -0.22f, 0.14f, 0.12f, 0.12f, color = Color(0xFFD81B60), zBias = 0.08f)
        // Start / Select
        addFrontDecal(-0.08f, -0.58f, 0.14f, 0.12f, 0.04f, color = dark, zBias = 0.08f)
        addFrontDecal(0.08f, -0.58f, 0.14f, 0.12f, 0.04f, color = dark, zBias = 0.08f)
    }.build()

    // 5. PlayStation Portable (PSP) — Glossy Piano-Black Widescreen Handheld + Silver Chrome Trim!
    private fun buildPSP(): Mesh3D = Builder().apply {
        val pianoBlack = Color(0xFF20252C)
        val chrome = Color(0xFFCFD8DC)
        val screenBlue = Color(0xFF39A9FF)

        // Chrome side arcs & top/bottom rim (recessed behind main front faceplate!)
        addBox(-0.88f, 0f, -0.01f, 0.14f, 0.70f, 0.18f, color = pianoBlack, updateAnchors = false)
        addBox(0.88f, 0f, -0.01f, 0.14f, 0.70f, 0.18f, color = pianoBlack, updateAnchors = false)
        addBox(0f, 0.42f, -0.005f, 1.62f, 0.05f, 0.20f, color = chrome, updateAnchors = false)
        addBox(0f, -0.42f, -0.005f, 1.62f, 0.05f, 0.20f, color = chrome, updateAnchors = false)
        // Main center chassis (sets front & back anchors!)
        addBox(0f, 0f, 0f, 1.76f, 0.80f, 0.22f, color = pianoBlack)
        // Iconic UMD chrome ring on back (single-sided back decal, NEVER clips through front!)
        addBackDecal(0f, 0f, -0.11f, 0.50f, 0.50f, color = chrome, zBias = 0.05f)
        addBackDecal(0f, 0f, -0.114f, 0.34f, 0.34f, color = pianoBlack, zBias = 0.07f)
        // Glossy 16:9 Widescreen
        addFrontDecal(0f, 0.03f, 0.11f, 1.02f, 0.56f, color = screenBlue, emissive = true, zBias = 0.07f)
        // Left D-pad + Analog nub
        addFrontDecal(-0.69f, 0.12f, 0.11f, 0.21f, 0.07f, color = Color(0xFF607D8B), zBias = 0.08f)
        addFrontDecal(-0.69f, 0.12f, 0.11f, 0.07f, 0.21f, color = Color(0xFF607D8B), zBias = 0.08f)
        addFrontDecal(-0.68f, -0.18f, 0.11f, 0.14f, 0.14f, color = Color(0xFF90A4AE), zBias = 0.08f)
        // Right PlayStation colorful symbols
        addFrontDecal(0.69f, 0.20f, 0.11f, 0.08f, 0.08f, color = Color(0xFF4CAF50), emissive = true, zBias = 0.08f)
        addFrontDecal(0.69f, -0.02f, 0.11f, 0.08f, 0.08f, color = Color(0xFF42A5F5), emissive = true, zBias = 0.08f)
        addFrontDecal(0.59f, 0.09f, 0.11f, 0.08f, 0.08f, color = Color(0xFFEC407A), emissive = true, zBias = 0.08f)
        addFrontDecal(0.79f, 0.09f, 0.11f, 0.08f, 0.08f, color = Color(0xFFEF5350), emissive = true, zBias = 0.08f)
        // Green power LED
        addFrontDecal(0.81f, -0.22f, 0.11f, 0.05f, 0.05f, color = Color(0xFF00E676), emissive = true, zBias = 0.09f)
    }.build()

    // 6. PlayStation 2 — Iconic Asymmetric Stepped Black Monolith on Cobalt Blue Vertical Stand!
    private fun buildPS2(): Mesh3D = Builder().apply {
        val matteBlack = Color(0xFF1F242B)
        val innerBlack = Color(0xFF14181E)
        val ps2Blue = Color(0xFF1565C0)
        // Blue vertical stand
        addBox(0f, -0.76f, 0f, 0.72f, 0.14f, 1.06f, color = ps2Blue)
        // Main taller right block
        addBox(0.08f, 0.04f, 0f, 0.34f, 1.48f, 0.96f, color = matteBlack)
        // Stepped narrower left sub-block (PS2 signature asymmetric profile!)
        addBox(-0.16f, -0.06f, -0.02f, 0.22f, 1.28f, 0.86f, color = innerBlack, updateAnchors = false)
        // Signature PlayStation blue accent strip
        addFrontDecal(0.08f, 0.04f, 0.49f, 0.06f, 0.68f, color = Color(0xFF29B6F6), emissive = true, zBias = 0.06f)
        // Disc tray slot
        addFrontDecal(0.08f, 0.42f, 0.49f, 0.24f, 0.12f, color = Color(0xFF37474F), zBias = 0.05f)
        // Power (green) & Eject (blue) LEDs
        addFrontDecal(0.18f, 0.64f, 0.49f, 0.06f, 0.06f, color = Color(0xFF00E676), emissive = true, zBias = 0.08f)
        addFrontDecal(0.18f, 0.54f, 0.49f, 0.06f, 0.06f, color = Color(0xFF29B6F6), emissive = true, zBias = 0.08f)
    }.build()

    // 7. Nintendo GameCube — Iconic Indigo Purple Cube with Disc Lid, Controller Ports & Orange LED!
    private fun buildNGC(): Mesh3D = Builder().apply {
        val indigo = Color(0xFF5C43B8)
        val lidDark = Color(0xFF2A2540)
        val frontPanel = Color(0xFFD5DAE2)

        // Main cube body
        addBox(0f, -0.04f, 0f, 1.12f, 0.98f, 1.12f, color = indigo)
        // Top circular-style disc cover jewel
        addTopDecal(0f, 0.46f, -0.02f, 0.74f, 0.74f, color = Color(0xFF473198), zBias = 0.05f)
        addTopDecal(0f, 0.47f, -0.02f, 0.34f, 0.34f, color = lidDark, zBias = 0.07f)
        // Power/Reset/Open top buttons
        addTopDecal(-0.42f, 0.46f, 0.36f, 0.14f, 0.14f, color = Color(0xFFCFD8DC), zBias = 0.07f)
        addTopDecal(0.42f, 0.46f, 0.36f, 0.14f, 0.14f, color = Color(0xFFCFD8DC), zBias = 0.07f)
        // Glowing orange Power LED
        addTopDecal(0f, 0.46f, 0.46f, 0.10f, 0.06f, color = Color(0xFFFF6D00), emissive = true, zBias = 0.08f)
        // Front light-gray face plate with 4 controller ports + 2 memcard slots
        addFrontDecal(0f, -0.06f, 0.57f, 0.96f, 0.62f, color = frontPanel, zBias = 0.05f)
        for (i in 0..3) {
            val px = -0.30f + i * 0.20f
            addFrontDecal(px, -0.20f, 0.58f, 0.11f, 0.11f, color = Color(0xFF37474F), zBias = 0.08f)
        }
        addFrontDecal(-0.20f, 0.08f, 0.58f, 0.26f, 0.09f, color = Color(0xFF90A4AE), zBias = 0.08f)
        addFrontDecal(0.20f, 0.08f, 0.58f, 0.26f, 0.09f, color = Color(0xFF90A4AE), zBias = 0.08f)
        // Rear carrying handle
        addBox(0f, 0.24f, -0.64f, 0.68f, 0.12f, 0.14f, color = indigo)
    }.build()

    // 8. Nintendo Wii — Iconic Slanted Pearl-White Tower with Neon-Cyan Glowing Disc Slot!
    private fun buildWii(): Mesh3D = Builder().apply {
        val pearlWhite = Color(0xFFF5F7FA)
        val silverStand = Color(0xFFB0BEC5)
        val wiiCyan = Color(0xFF00E5FF)

        // Silver slanted base stand
        addBox(0f, -0.74f, 0f, 0.72f, 0.14f, 1.06f, color = silverStand)
        // Sleek vertical white body (slightly tilted back 8 degrees like the real Wii stand!)
        val tilt = -8f
        addBox(
            0f, 0.04f, 0f, 0.34f, 1.44f, 1.00f, color = pearlWhite,
            pivotY = -0.70f, pivotZ = 0f, rotXDeg = tilt
        )
        // Iconic glowing neon-cyan disc slot along right front edge!
        addFrontDecal(
            0.09f, 0.08f, 0.51f, 0.05f, 0.92f, color = wiiCyan, emissive = true, zBias = 0.08f,
            pivotY = -0.70f, pivotZ = 0f, rotXDeg = tilt
        )
        // Power LED (green) & Reset/Eject dots
        addFrontDecal(
            -0.08f, 0.56f, 0.51f, 0.07f, 0.07f, color = Color(0xFF00E676), emissive = true, zBias = 0.08f,
            pivotY = -0.70f, pivotZ = 0f, rotXDeg = tilt
        )
        addFrontDecal(
            -0.08f, 0.38f, 0.51f, 0.06f, 0.06f, color = Color(0xFFCFD8DC), zBias = 0.07f,
            pivotY = -0.70f, pivotZ = 0f, rotXDeg = tilt
        )
        addFrontDecal(
            -0.08f, -0.52f, 0.51f, 0.06f, 0.06f, color = Color(0xFFCFD8DC), zBias = 0.07f,
            pivotY = -0.70f, pivotZ = 0f, rotXDeg = tilt
        )
    }.build()

    // 9. PlayStation 1 — Classic Warm Gray Deck with Central CD Lid!
    private fun buildPS1(): Mesh3D = Builder().apply {
        val psGray = Color(0xFFC7CCD1)
        val psDark = Color(0xFF7B858E)
        addBox(0f, -0.14f, 0f, 1.48f, 0.34f, 1.12f, color = psGray)
        // Raised CD disc lid
        addBox(0f, 0.05f, -0.02f, 0.80f, 0.06f, 0.80f, color = Color(0xFFD7DCE0), zBias = 0.04f, updateAnchors = false)
        // Power / Reset / Open buttons
        addTopDecal(-0.54f, 0.05f, 0.28f, 0.18f, 0.18f, color = psDark, zBias = 0.06f)
        addTopDecal(0.54f, 0.05f, 0.28f, 0.18f, 0.18f, color = psDark, zBias = 0.06f)
        addTopDecal(-0.54f, 0.05f, 0.44f, 0.06f, 0.04f, color = Color(0xFF00E676), emissive = true, zBias = 0.07f)
        // Controller ports
        addFrontDecal(-0.34f, -0.16f, 0.57f, 0.34f, 0.16f, color = Color(0xFF455A64), zBias = 0.06f)
        addFrontDecal(0.34f, -0.16f, 0.57f, 0.34f, 0.16f, color = Color(0xFF455A64), zBias = 0.06f)
    }.build()

    // 10. Nintendo 64 — Charcoal Sculpted Body with Cartridge & 4 Front Ports!
    private fun buildN64(): Mesh3D = Builder().apply {
        val charcoal = Color(0xFF323842)
        addBox(0f, -0.14f, 0f, 1.46f, 0.38f, 1.06f, color = charcoal)
        addBox(0f, 0.08f, -0.16f, 0.88f, 0.18f, 0.52f, color = Color(0xFF3E4652))
        // Iconic N64 cartridge inserted on top!
        addBox(0f, 0.34f, -0.18f, 0.72f, 0.40f, 0.14f, color = Color(0xFF90A4AE))
        addFrontDecal(0f, 0.34f, -0.10f, 0.48f, 0.24f, color = Color(0xFF43A047), emissive = true, zBias = 0.07f)
        // Red power LED + 4 controller ports
        addFrontDecal(0f, -0.02f, 0.54f, 0.08f, 0.05f, color = Color(0xFFFF1744), emissive = true, zBias = 0.08f)
        for (i in 0..3) {
            addFrontDecal(-0.42f + i * 0.28f, -0.20f, 0.54f, 0.14f, 0.10f, color = Color(0xFF1A1E24), zBias = 0.07f)
        }
    }.build()

    // 11. Sega Dreamcast — Crisp White Square Deck with Iconic Orange Swirl & 4 Ports!
    private fun buildDreamcast(): Mesh3D = Builder().apply {
        val dcWhite = Color(0xFFF3F5F8)
        val dcOrange = Color(0xFFFF6D00)
        addBox(0f, -0.12f, 0f, 1.36f, 0.42f, 1.32f, color = dcWhite)
        addBox(0f, 0.11f, -0.04f, 0.86f, 0.06f, 0.86f, color = Color(0xFFE6EAF0), zBias = 0.04f, updateAnchors = false)
        // Orange Dreamcast Swirl Emblem
        addTopDecal(0f, 0.15f, -0.04f, 0.26f, 0.26f, color = dcOrange, emissive = true, zBias = 0.08f)
        // Orange triangle LED
        addTopDecal(0f, 0.12f, 0.54f, 0.10f, 0.10f, color = dcOrange, emissive = true, zBias = 0.08f)
        for (i in 0..3) {
            addFrontDecal(-0.39f + i * 0.26f, -0.16f, 0.67f, 0.14f, 0.14f, color = Color(0xFFB0BEC5), zBias = 0.06f)
        }
    }.build()

    // 12. Sega Saturn — Classic Dark Navy/Slate Deck!
    private fun buildSaturn(): Mesh3D = Builder().apply {
        val saturnBlue = Color(0xFF283593)
        val slate = Color(0xFF1E2652)
        addBox(0f, -0.14f, 0f, 1.50f, 0.36f, 1.18f, color = saturnBlue)
        addBox(-0.18f, 0.06f, 0f, 0.82f, 0.08f, 0.82f, color = slate, updateAnchors = false)
        addTopDecal(0.48f, 0.06f, 0.28f, 0.18f, 0.14f, color = Color(0xFF7986CB), zBias = 0.07f)
        addTopDecal(0.48f, 0.06f, -0.24f, 0.26f, 0.36f, color = Color(0xFF151B3B), zBias = 0.06f)
    }.build()

    // 13. Super Famicom / SNES
    private fun buildSFC(): Mesh3D = Builder().apply {
        val sfcGray = Color(0xFFD5D9DF)
        val darkGray = Color(0xFF607D8B)
        addBox(0f, -0.14f, 0f, 1.48f, 0.36f, 1.18f, color = sfcGray)
        addBox(0f, 0.06f, -0.12f, 0.94f, 0.10f, 0.42f, color = darkGray, updateAnchors = false)
        // Iconic 4-color SFC logo dots
        addTopDecal(-0.34f, 0.06f, 0.38f, 0.10f, 0.08f, color = Color(0xFFE53935), emissive = true, zBias = 0.07f)
        addTopDecal(-0.20f, 0.06f, 0.38f, 0.10f, 0.08f, color = Color(0xFFFDD835), emissive = true, zBias = 0.07f)
        addTopDecal(-0.06f, 0.06f, 0.38f, 0.10f, 0.08f, color = Color(0xFF1E88E5), emissive = true, zBias = 0.07f)
        addTopDecal(0.08f, 0.06f, 0.38f, 0.10f, 0.08f, color = Color(0xFF43A047), emissive = true, zBias = 0.07f)
    }.build()

    // 14. Famicom — Classic Cream White & Deep Crimson!
    private fun buildFC(): Mesh3D = Builder().apply {
        val cream = Color(0xFFF5EFE0)
        val crimson = Color(0xFFB71C1C)
        val gold = Color(0xFFD4AF37)
        addBox(0f, -0.16f, 0f, 1.46f, 0.34f, 1.10f, color = cream, topColor = crimson)
        addBox(0f, 0.16f, -0.06f, 0.72f, 0.34f, 0.14f, color = Color(0xFFFFCA28))
        addFrontDecal(0f, -0.14f, 0.56f, 1.24f, 0.14f, color = gold, zBias = 0.06f)
    }.build()

    // 15. Sega Mega Drive — Glossy Black with Central Ring!
    private fun buildMegaDrive(): Mesh3D = Builder().apply {
        val black = Color(0xFF1E2229)
        addBox(0f, -0.14f, 0f, 1.54f, 0.34f, 1.18f, color = black)
        addBox(0.08f, 0.05f, 0.04f, 0.86f, 0.06f, 0.86f, color = Color(0xFF2D333D))
        addTopDecal(0.08f, 0.09f, 0.04f, 0.52f, 0.12f, color = Color(0xFFD4AF37), emissive = true, zBias = 0.07f)
        addTopDecal(-0.54f, 0.06f, 0.24f, 0.14f, 0.24f, color = Color(0xFFE53935), zBias = 0.07f)
    }.build()

    // 16. Upright Arcade Cabinet — CRT Screen, Glowing Marquee, Joystick & Buttons!
    private fun buildArcade(): Mesh3D = Builder().apply {
        val cabRed = Color(0xFFC62828)
        val cabDark = Color(0xFF263238)
        // Base cabinet body
        addBox(0f, -0.14f, -0.04f, 0.94f, 1.46f, 0.80f, color = cabRed)
        // Top glowing marquee header
        addBox(0f, 0.62f, 0.06f, 0.94f, 0.24f, 0.86f, color = cabDark)
        addFrontDecal(0f, 0.62f, 0.50f, 0.82f, 0.18f, color = Color(0xFFFFD54F), emissive = true, zBias = 0.08f)
        // CRT screen
        addFrontDecal(0f, 0.20f, 0.38f, 0.72f, 0.50f, color = Color(0xFF40C4FF), emissive = true, zBias = 0.07f)
        // Control deck protruding forward
        addBox(0f, -0.18f, 0.44f, 0.94f, 0.14f, 0.34f, color = cabDark)
        // Red arcade joystick ball + colorful buttons
        addTopDecal(-0.26f, -0.07f, 0.46f, 0.14f, 0.14f, color = Color(0xFFFF1744), emissive = true, zBias = 0.09f)
        addTopDecal(0.10f, -0.10f, 0.44f, 0.09f, 0.09f, color = Color(0xFF00E676), emissive = true, zBias = 0.09f)
        addTopDecal(0.24f, -0.10f, 0.44f, 0.09f, 0.09f, color = Color(0xFF29B6F6), emissive = true, zBias = 0.09f)
        addTopDecal(0.36f, -0.10f, 0.48f, 0.09f, 0.09f, color = Color(0xFFFFCA28), emissive = true, zBias = 0.09f)
    }.build()

    // 17. Retro DOS PC — Beige Desktop + CRT Monitor!
    private fun buildDosPc(): Mesh3D = Builder().apply {
        val beige = Color(0xFFE6DEC8)
        val dark = Color(0xFF37474F)
        addBox(0f, -0.44f, 0f, 1.38f, 0.34f, 0.96f, color = beige)
        addFrontDecal(0.36f, -0.44f, 0.49f, 0.34f, 0.08f, color = dark, zBias = 0.06f)
        addBox(0f, 0.18f, -0.04f, 1.06f, 0.84f, 0.86f, color = beige)
        addFrontDecal(0f, 0.20f, 0.40f, 0.82f, 0.62f, color = Color(0xFF1B5E20), emissive = true, zBias = 0.07f)
        addFrontDecal(-0.18f, 0.32f, 0.41f, 0.34f, 0.06f, color = Color(0xFF69F0AE), emissive = true, zBias = 0.09f)
    }.build()

    // 18. Virtual Boy — Iconic Red Visor on Stand!
    private fun buildVirtualBoy(): Mesh3D = Builder().apply {
        val vbRed = Color(0xFFD32F2F)
        val dark = Color(0xFF212121)
        addBox(0f, 0.22f, 0f, 1.36f, 0.62f, 0.74f, color = vbRed)
        addFrontDecal(0f, 0.22f, 0.38f, 1.12f, 0.34f, color = dark, zBias = 0.06f)
        addBox(-0.42f, -0.34f, 0f, 0.10f, 0.62f, 0.12f, color = dark)
        addBox(0.42f, -0.34f, 0f, 0.10f, 0.62f, 0.12f, color = dark)
        addBox(0f, -0.62f, 0f, 1.04f, 0.08f, 0.36f, color = dark)
    }.build()

    // 19. PC Engine — Compact Iconic White Square Console!
    private fun buildPce(): Mesh3D = Builder().apply {
        addBox(0f, -0.10f, 0f, 1.14f, 0.36f, 1.14f, color = Color(0xFFF5F5F5))
        addFrontDecal(0f, -0.10f, 0.58f, 0.68f, 0.09f, color = Color(0xFF455A64), zBias = 0.06f)
        addTopDecal(0f, 0.09f, 0f, 0.54f, 0.54f, color = Color(0xFFFF7043), zBias = 0.06f)
    }.build()

    // 20. WonderSwan — Sleek Horizontal Handheld!
    private fun buildWonderSwan(): Mesh3D = Builder().apply {
        val wsTeal = Color(0xFF00838F)
        addBox(0f, 0f, 0f, 1.56f, 0.80f, 0.20f, color = wsTeal)
        addFrontDecal(0.06f, 0.04f, 0.11f, 0.82f, 0.56f, color = Color(0xFF80DEEA), emissive = true, zBias = 0.07f)
        addFrontDecal(-0.58f, 0.12f, 0.11f, 0.18f, 0.18f, color = Color(0xFF263238), zBias = 0.07f)
        addFrontDecal(-0.58f, -0.16f, 0.11f, 0.18f, 0.18f, color = Color(0xFF263238), zBias = 0.07f)
    }.build()

    // Fallback: Glossy 3D Retro Game Cartridge with Gold Connector Pins!
    private fun buildGenericCartridge(accent: Color, secondary: Color): Mesh3D = Builder().apply {
        addBox(0f, 0f, 0f, 1.18f, 1.30f, 0.22f, color = accent)
        addFrontDecal(0f, 0.12f, 0.12f, 0.90f, 0.74f, color = secondary, emissive = true, zBias = 0.06f)
        addBox(0f, -0.68f, 0f, 0.94f, 0.12f, 0.14f, color = Color(0xFFD4AF37))
    }.build()
}
