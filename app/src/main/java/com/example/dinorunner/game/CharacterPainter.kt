package com.example.dinorunner.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF

/**
 * Original pixel-art characters painted procedurally at 34x30 (duck 34x15) native pixels,
 * then nearest-neighbour upscaled 3x once and cached. Style/design references:
 * white cowl+crescent Moon Knight, plate Knight with kite shield, ginger tabby, rust T-Rex,
 * red/blue web-slinger. Not copies of any sprite sheet.
 */
object CharacterPainter {
    const val W = 34
    const val H = 30
    const val DUCK_H = 15
    const val SCALE = 3

    private class Px(val c: Canvas) {
        val fill = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        val line = Paint().apply {
            isAntiAlias = false
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.SQUARE
            strokeJoin = Paint.Join.MITER
        }

        fun r(x: Int, y: Int, w: Int, h: Int, col: Int) {
            fill.color = col
            c.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), fill)
        }

        fun px(x: Int, y: Int, col: Int) = r(x, y, 1, 1, col)

        fun oval(x: Int, y: Int, w: Int, h: Int, col: Int) {
            fill.color = col
            c.drawOval(RectF(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat()), fill)
        }

        fun seg(x1: Int, y1: Int, x2: Int, y2: Int, w: Int, col: Int) {
            line.color = col
            line.strokeWidth = w.toFloat()
            c.drawLine(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), line)
        }

        fun poly(col: Int, vararg pts: Int) {
            if (pts.size < 6) return
            val path = Path()
            path.moveTo(pts[0].toFloat(), pts[1].toFloat())
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(pts[i].toFloat(), pts[i + 1].toFloat())
                i += 2
            }
            path.close()
            fill.color = col
            c.drawPath(path, fill)
        }

        fun dots(rows: List<String>, ox: Int, oy: Int, col: Int) {
            for (y in rows.indices) for (x in rows[y].indices) {
                if (rows[y][x] == '#') px(ox + x, oy + y, col)
            }
        }
    }

    fun render(kind: CharacterArtKind, pose: String, frame: Int): Bitmap {
        val h = if (pose == "duck") DUCK_H else H
        val raw = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val px = Px(Canvas(raw))
        when (kind) {
            CharacterArtKind.MOON_KNIGHT -> moonKnight(px, pose, frame)
            CharacterArtKind.KNIGHT -> knight(px, pose, frame)
            CharacterArtKind.CAT -> cat(px, pose, frame)
            CharacterArtKind.TREX -> trex(px, pose, frame)
            CharacterArtKind.WEB_SLINGER -> webSlinger(px, pose, frame)
            else -> {}
        }
        // Native 1x bitmap. The renderer upscales by an integer factor with nearest-neighbor.
        return raw
    }

    private fun arm(p: Px, sx: Int, sy: Int, hx: Int, hy: Int, w: Int, main: Int, shade: Int, outline: Int) {
        p.seg(sx, sy, hx, hy, w + 2, outline)
        p.seg(sx, sy, hx, hy, w, main)
        val mx = (sx + hx) / 2
        val my = (sy + hy) / 2
        p.seg(mx - 1, my - 1, mx + 1, my + 1, 1, shade)
    }

    private fun leg(
        p: Px, hipX: Int, hipY: Int, footX: Int, footY: Int, bend: Int,
        main: Int, light: Int, shade: Int, outline: Int, boot: Int
    ) {
        val kneeX = (hipX + footX) / 2 + bend
        val kneeY = (hipY + footY) / 2
        p.seg(hipX, hipY, kneeX, kneeY, 5, outline)
        p.seg(hipX, hipY, kneeX, kneeY, 3, main)
        p.seg(kneeX, kneeY, footX, footY - 2, 4, outline)
        p.seg(kneeX, kneeY, footX, footY - 2, 2, light)
        // wraps / plate bands
        p.seg((hipX + kneeX) / 2, (hipY + kneeY) / 2, (hipX + kneeX) / 2 + 1, (hipY + kneeY) / 2, 1, shade)
        p.seg((kneeX + footX) / 2, (kneeY + footY) / 2 - 1, (kneeX + footX) / 2 + 1, (kneeY + footY) / 2 - 1, 1, shade)
        // boot
        p.r(footX - 2, footY - 3, 7, 3, outline)
        p.r(footX - 1, footY - 3, 5, 2, boot)
        p.r(footX - 1, footY - 3, 2, 1, light)
        p.px(footX + 4, footY - 2, outline)
    }

    // ------------------------------------------------------------ Moon Knight
    private val MK_CRESCENT = listOf(
        "..###.",
        ".###..",
        "###...",
        "###...",
        "###...",
        ".###..",
        "..###."
    )

    private fun moonKnight(p: Px, pose: String, frame: Int) {
        val OUTLINE = 0xFF171724.toInt()
        val CAPE = 0xFFF4F4F0.toInt()
        val CAPE_LIGHT = 0xFFFFFFFF.toInt()
        val CAPE_SHADE = 0xFFB9C2D4.toInt()
        val ARMOR = 0xFF7C859C.toInt()
        val ARMOR_MID = 0xFFB9C2D3.toInt()
        val ARMOR_LIGHT = 0xFFE6E9F0.toInt()
        val ARMOR_DARK = 0xFF3C4258.toInt()
        val ARMOR_DEEP = 0xFF282C3D.toInt()
        val FACE = 0xFF101018.toInt()
        val EYE = 0xFFFFFFFF.toInt()
        val WRAP = 0xFFE2E6EE.toInt()
        val WRAP_SHADE = 0xFF9099AE.toInt()
        val GOLD = 0xFFF2C94C.toInt()
        val GOLD_LIGHT = 0xFFFFF3B0.toInt()
        val BELT = 0xFF7B5E36.toInt()

        if (pose == "duck") {
            // Low sliding lunge (34x15): horizontal body, head thrust forward, cape streaming back-up.
            val f2 = frame and 1
            // streaming cape behind and above the back
            p.poly(OUTLINE, 1, 13, 4, 8, 11, 6, 15, 9, 12, 13, 5, 14)
            p.poly(CAPE, 2, 12, 5, 9, 10, 7, 13, 9, 11, 12, 5, 13)
            p.poly(CAPE_SHADE, 4, 10, 9, 8, 11, 9, 8, 12, 4, 13)
            p.seg(6, 9, 10, 8, 1, CAPE_LIGHT)
            p.seg(4, 12, 8, 11 + f2, 1, CAPE_SHADE)
            // trailing leg stretched back along the ground
            p.seg(13, 10, 7, 12 + f2, 4, OUTLINE); p.seg(13, 10, 7, 12 + f2, 2, ARMOR_MID)
            p.r(3, 12 + f2, 5, 2, OUTLINE); p.r(4, 12 + f2, 3, 1, ARMOR)
            p.px(3, 13 + f2, GOLD)
            // bent front knee tucked under the chest
            p.seg(18, 10, 21, 12 - f2, 4, OUTLINE); p.seg(18, 10, 21, 12 - f2, 2, ARMOR)
            p.r(20, 12 - f2, 5, 2, OUTLINE); p.r(21, 12 - f2, 4, 1, ARMOR_LIGHT)
            // flat horizontal torso
            p.poly(OUTLINE, 11, 8, 21, 6, 26, 8, 24, 12, 12, 12)
            p.poly(ARMOR_DARK, 12, 8, 21, 7, 24, 9, 22, 11, 13, 11)
            p.r(14, 8, 7, 2, ARMOR); p.r(15, 8, 4, 1, ARMOR_LIGHT)
            p.r(12, 10, 10, 2, BELT); p.r(16, 10, 2, 1, GOLD)
            p.px(13, 10, GOLD_LIGHT)
            // crescent crest on the shoulder/back
            p.r(11, 9, 2, 2, GOLD); p.px(11, 9, GOLD_LIGHT)
            // cowl stretched low and forward
            p.oval(22, 5, 11, 9, OUTLINE)
            p.oval(23, 6, 9, 7, CAPE)
            p.r(24, 6, 5, 1, CAPE_LIGHT)
            p.r(26, 8, 5, 2, FACE)
            p.px(27, 8, EYE); p.px(30, 8, EYE)
            p.r(24, 9, 4, 1, CAPE_SHADE)
            p.px(31, 7, CAPE_SHADE)
            // shield tucked low in front, scraping the floor
            p.oval(27, 9, 6, 5, OUTLINE)
            p.oval(28, 10, 4, 3, ARMOR)
            p.r(29, 11, 2, 1, GOLD)
            // bracing arm reaching to the ground
            p.seg(19, 9, 23, 13, 3, OUTLINE); p.seg(19, 9, 23, 13, 2, WRAP)
            p.r(22, 12, 3, 2, ARMOR_DARK)
            return
        }

        if (pose == "dead") {
            // fallen on back, cape spread
            p.poly(OUTLINE, 2, 26, 6, 20, 15, 21, 22, 24, 28, 27, 26, 29, 10, 29, 3, 29)
            p.poly(CAPE, 4, 26, 8, 22, 15, 23, 21, 25, 25, 28, 10, 28, 5, 28)
            p.seg(8, 23, 14, 28, 1, CAPE_SHADE)
            p.seg(13, 24, 19, 28, 1, CAPE_SHADE)
            // legs stretched
            arm(p, 16, 24, 9, 22, 4, WRAP_SHADE, ARMOR_DARK, OUTLINE)
            arm(p, 17, 26, 8, 27, 4, WRAP, ARMOR_MID, OUTLINE)
            p.r(5, 21, 4, 3, ARMOR_MID); p.r(4, 26, 5, 2, ARMOR_MID)
            // torso
            p.poly(OUTLINE, 16, 20, 26, 21, 28, 25, 24, 28, 16, 27, 14, 23)
            p.poly(ARMOR_DEEP, 17, 21, 25, 22, 27, 25, 23, 27, 17, 26, 15, 23)
            p.r(18, 22, 6, 3, ARMOR)
            p.dots(listOf(".###", "###.", "##..", ".##."), 19, 23, GOLD)
            p.r(16, 26, 9, 1, BELT)
            // arm flopped
            arm(p, 24, 23, 30, 26, 3, WRAP, ARMOR_MID, OUTLINE)
            // head cowl lying sideways
            p.oval(24, 17, 10, 10, OUTLINE)
            p.oval(25, 18, 8, 8, CAPE)
            p.r(27, 21, 5, 4, FACE)
            p.r(28, 22, 1, 1, EYE); p.px(31, 22, EYE)
            p.r(27, 23, 2, 1, CAPE_SHADE)
            return
        }

        val run = pose == "run"
        val jump = pose == "jump"
        val idle = pose == "idle"
        val f = frame and 3
        val bob = when {
            run -> intArrayOf(0, 1, 0, 1)[f]
            idle -> frame and 1
            else -> 0
        }
        val flow = when {
            run -> intArrayOf(0, -1, 0, 1)[f]
            jump -> -2
            else -> 0
        }
        // huge white cape behind
        p.poly(OUTLINE, 14, 9 + bob, 8, 10 + bob, 2 + flow, 16, 0 + flow, 24, 3 + flow, 29, 8, 25, 13, 20, 16, 15 + bob)
        p.poly(CAPE, 14, 10 + bob, 9, 11 + bob, 4 + flow, 16, 2 + flow, 24, 5 + flow, 27, 9, 23, 13, 19, 15, 14 + bob)
        p.poly(CAPE_SHADE, 9, 12 + bob, 5 + flow, 17, 3 + flow, 24, 6 + flow, 26, 8, 21, 12, 15 + bob)
        p.poly(CAPE_LIGHT, 13, 11 + bob, 10, 12 + bob, 6 + flow, 17, 8, 15 + bob)
        p.seg(12, 13 + bob, 8, 23, 1, CAPE_SHADE)
        p.seg(10, 12 + bob, 5 + flow, 22, 1, CAPE_SHADE)
        p.seg(14, 12 + bob, 12, 19 + bob, 1, CAPE_SHADE)

        val G = H
        val footBackX: Int
        val footFrontX: Int
        val liftBack: Int
        val liftFront: Int
        when {
            run -> {
                footBackX = intArrayOf(9, 15, 22, 17)[f]
                liftBack = intArrayOf(2, 0, 4, 0)[f]
                footFrontX = intArrayOf(25, 21, 15, 20)[f]
                liftFront = intArrayOf(0, 3, 0, 4)[f]
            }
            jump -> {
                footBackX = 13; liftBack = 5; footFrontX = 24; liftFront = 4
            }
            else -> {
                footBackX = 12 + (if (idle && frame == 1) 1 else 0)
                liftBack = 0; footFrontX = 23; liftFront = 0
            }
        }
        // back leg
        leg(p, 14, 20 + bob, footBackX, G - liftBack, -1, WRAP_SHADE, CAPE_SHADE, ARMOR_DARK, OUTLINE, ARMOR_MID)
        // back arm
        val bhx: Int
        val bhy: Int
        when {
            run -> { bhx = intArrayOf(9, 12, 18, 15)[f]; bhy = intArrayOf(17, 19, 16, 19)[f] }
            jump -> { bhx = 10; bhy = 14 }
            else -> { bhx = 11; bhy = 18 }
        }
        arm(p, 14, 12 + bob, bhx, bhy, 3, WRAP_SHADE, ARMOR_DARK, OUTLINE)
        p.r(bhx - 1, bhy - 1, 3, 3, WRAP_SHADE)

        // armoured torso
        p.poly(OUTLINE, 14, 9 + bob, 25, 9 + bob, 25, 17 + bob, 22, 21 + bob, 15, 21 + bob, 12, 18 + bob)
        p.poly(ARMOR_DEEP, 15, 10 + bob, 24, 10 + bob, 24, 17 + bob, 21, 20 + bob, 16, 20 + bob, 13, 18 + bob)
        p.r(16, 11 + bob, 7, 4, ARMOR)
        p.r(17, 11 + bob, 4, 2, ARMOR_LIGHT)
        p.r(16, 16 + bob, 7, 1, ARMOR_DARK)
        p.r(17, 18 + bob, 5, 1, ARMOR_DARK)
        p.r(13, 14 + bob, 1, 4, WRAP_SHADE)
        p.r(24, 13 + bob, 1, 4, WRAP_SHADE)
        // crescent moon heraldry
        p.dots(MK_CRESCENT, 17, 13 + bob, GOLD)
        // belt
        p.r(13, 20 + bob, 11, 2, BELT)
        p.r(18, 20 + bob, 3, 2, GOLD)
        p.px(19, 20 + bob, GOLD_LIGHT)
        // front leg
        leg(p, 19, 20 + bob, footFrontX, G - liftFront, 1, WRAP, CAPE, ARMOR_MID, OUTLINE, ARMOR_MID)

        // cowl + face
        p.oval(18, 1 + bob, 12, 12, OUTLINE)
        p.oval(19, 2 + bob, 10, 11, CAPE)
        p.r(21, 5 + bob, 7, 5, FACE)
        p.r(22, 4 + bob, 5, 2, CAPE)
        p.r(22, 6 + bob, 2, 1, EYE)
        p.r(26, 6 + bob, 1, 1, EYE)
        p.px(23, 5 + bob, FACE)
        p.px(26, 5 + bob, FACE)
        p.seg(20, 4 + bob, 21, 10 + bob, 1, CAPE_SHADE)
        p.r(26, 3 + bob, 2, 3, CAPE_SHADE)
        p.px(20, 3 + bob, CAPE_LIGHT)
        p.r(22, 9 + bob, 4, 1, CAPE_SHADE)

        // front arm + wrapped fist
        val fhx: Int
        val fhy: Int
        when {
            run -> { fhx = intArrayOf(28, 25, 19, 23)[f]; fhy = intArrayOf(16, 19, 17, 14)[f] }
            jump -> { fhx = 29; fhy = 10 }
            else -> { fhx = 27; fhy = 17 + bob }
        }
        arm(p, 23, 12 + bob, fhx, fhy, 3, WRAP, ARMOR_MID, OUTLINE)
        p.r(fhx - 1, fhy - 1, 4, 4, OUTLINE)
        p.r(fhx, fhy, 2, 2, CAPE)
        p.px(fhx + 1, fhy + 1, WRAP_SHADE)
    }

    // ------------------------------------------------------------ Knight
    private fun knight(p: Px, pose: String, frame: Int) {
        val OUTLINE = 0xFF17202E.toInt()
        val STEEL_L = 0xFFE6EEF8.toInt()
        val STEEL = 0xFFB4C4D8.toInt()
        val STEEL_M = 0xFF8598B2.toInt()
        val STEEL_D = 0xFF4E607C.toInt()
        val STEEL_DEEP = 0xFF2B394E.toInt()
        val LEATHER = 0xFFB26A35.toInt()
        val LEATHER_D = 0xFF743E1C.toInt()
        val GOLD = 0xFFE7B94A.toInt()
        val GOLD_L = 0xFFFFF0B8.toInt()
        val CAPE = 0xFF3D5270.toInt()
        val CAPE_D = 0xFF26364E.toInt()
        val SHIELD = 0xFF2F5069.toInt()
        val SHIELD_L = 0xFF4F7B98.toInt()
        val SHIELD_RIM = 0xFFB9C8D8.toInt()
        val EMBLEM = 0xFFC64B3A.toInt()
        val BLADE_L = 0xFFF2F7FC.toInt()
        val BLADE = 0xFFC5D2E2.toInt()
        val BLADE_D = 0xFF7F92AC.toInt()
        val SLIT = 0xFF111A26.toInt()

        if (pose == "duck") {
            // shield braced in front, crouched behind it
            p.poly(OUTLINE, 4, 6, 11, 4, 17, 6, 14, 12, 7, 13, 3, 11)
            p.poly(CAPE, 5, 7, 11, 5, 15, 7, 13, 11, 8, 12, 5, 10)
            p.seg(8, 6, 7, 11, 1, CAPE_D)
            // crouched leg
            p.seg(12, 10, 11, 13, 5, OUTLINE); p.seg(12, 10, 11, 13, 3, STEEL_M)
            p.r(9, 12, 6, 3, OUTLINE); p.r(10, 12, 4, 2, STEEL_D)
            // torso
            p.poly(OUTLINE, 11, 5, 22, 5, 23, 10, 20, 12, 12, 12, 10, 9)
            p.poly(STEEL_D, 12, 6, 21, 6, 22, 9, 19, 11, 13, 11, 11, 9)
            p.r(13, 6, 6, 3, STEEL)
            p.r(14, 6, 3, 1, STEEL_L)
            p.r(11, 10, 11, 2, LEATHER); p.r(15, 10, 3, 1, GOLD)
            // helm
            p.oval(19, 2, 11, 10, OUTLINE)
            p.oval(20, 3, 9, 8, STEEL)
            p.r(21, 3, 5, 2, STEEL_L)
            p.r(23, 6, 6, 2, SLIT)
            p.px(27, 6, STEEL_L)
            p.r(21, 9, 6, 1, STEEL_D)
            // heavy shield in front
            p.oval(23, 4, 10, 10, OUTLINE)
            p.oval(24, 5, 8, 8, SHIELD_RIM)
            p.oval(25, 6, 6, 6, SHIELD)
            p.r(27, 7, 2, 4, EMBLEM); p.px(27, 8, GOLD)
            p.px(24, 7, STEEL_L); p.px(31, 10, STEEL_D)
            // sword tip over shoulder
            p.seg(18, 5, 23, 1, 1, OUTLINE)
            p.seg(18, 4, 22, 1, 1, BLADE_L)
            return
        }

        if (pose == "dead") {
            // fallen with shield on top, sword on ground
            p.poly(OUTLINE, 2, 27, 6, 22, 14, 23, 22, 26, 28, 28, 24, 30, 8, 30, 2, 29)
            p.poly(CAPE, 4, 27, 8, 24, 14, 25, 20, 27, 23, 29, 9, 29, 4, 29)
            p.seg(8, 25, 12, 29, 1, CAPE_D)
            // legs
            arm(p, 16, 25, 8, 23, 4, STEEL_M, STEEL_D, OUTLINE)
            arm(p, 17, 27, 8, 28, 4, STEEL, STEEL_L, OUTLINE)
            p.r(5, 22, 5, 3, STEEL_D); p.r(4, 27, 5, 2, STEEL_D)
            // torso
            p.poly(OUTLINE, 15, 21, 24, 21, 27, 25, 24, 29, 16, 28, 14, 24)
            p.poly(STEEL_D, 16, 22, 23, 22, 25, 25, 23, 28, 17, 27, 15, 24)
            p.r(17, 23, 5, 2, STEEL)
            p.r(15, 26, 9, 2, LEATHER); p.px(19, 26, GOLD)
            // helm sideways
            p.oval(23, 18, 10, 10, OUTLINE)
            p.oval(24, 19, 8, 8, STEEL)
            p.r(26, 19, 4, 2, STEEL_L)
            p.r(27, 22, 5, 2, SLIT)
            p.r(25, 25, 8, 1, STEEL_D)
            p.px(32, 23, BLADE_L) // sword tip by helm
            // shield resting
            p.oval(12, 27, 10, 3, OUTLINE)
            p.oval(13, 27, 8, 2, SHIELD_RIM)
            p.r(17, 27, 1, 2, EMBLEM)
            return
        }

        val run = pose == "run"
        val jump = pose == "jump"
        val idle = pose == "idle"
        val f = frame and 3
        val bob = when {
            run -> intArrayOf(0, 1, 0, 1)[f]
            idle -> frame and 1
            else -> 0
        }
        val flow = when {
            run -> intArrayOf(0, -1, 0, 1)[f]
            jump -> -2
            else -> 0
        }
        // tattered blue cape behind
        p.poly(OUTLINE, 13, 8 + bob, 8, 9 + bob, 3 + flow, 15, 1 + flow, 23, 5 + flow, 26, 9, 22, 12, 19 + bob)
        p.poly(CAPE, 13, 9 + bob, 9, 10 + bob, 5 + flow, 15, 3 + flow, 22, 6 + flow, 24, 9, 21, 12, 18 + bob)
        p.seg(9, 11 + bob, 6 + flow, 21, 1, CAPE_D)
        p.seg(11, 13 + bob, 9, 20, 1, CAPE_D)

        val G = H
        val footBackX: Int
        val footFrontX: Int
        val liftBack: Int
        val liftFront: Int
        when {
            run -> {
                footBackX = intArrayOf(9, 15, 22, 17)[f]
                liftBack = intArrayOf(2, 0, 4, 0)[f]
                footFrontX = intArrayOf(25, 21, 15, 20)[f]
                liftFront = intArrayOf(0, 3, 0, 4)[f]
            }
            jump -> {
                footBackX = 13; liftBack = 5; footFrontX = 24; liftFront = 4
            }
            else -> {
                footBackX = 12 + (if (idle && frame == 1) 1 else 0)
                liftBack = 0; footFrontX = 23; liftFront = 0
            }
        }
        // back leg
        leg(p, 14, 20 + bob, footBackX, G - liftBack, -1, STEEL_M, STEEL, STEEL_D, OUTLINE, STEEL_D)
        // sword arm (behind body): grip swings, blade angles back or up
        val handX: Int
        val handY: Int
        val bladeX: Int
        val bladeY: Int
        when {
            run -> {
                handX = intArrayOf(9, 12, 17, 15)[f]
                handY = intArrayOf(16, 18, 15, 18)[f]
                bladeX = intArrayOf(3, 5, 9, 8)[f]
                bladeY = intArrayOf(7, 9, 6, 9)[f]
            }
            jump -> { handX = 10; handY = 14; bladeX = 4; bladeY = 5 }
            else -> { handX = 11; handY = 17 + bob; bladeX = 8; bladeY = 5 + bob }
        }
        arm(p, 14, 12 + bob, handX, handY, 3, STEEL, STEEL_D, OUTLINE)
        p.r(handX - 1, handY - 1, 3, 3, LEATHER_D)
        // sword: grip, crossguard, long blade with highlight + dark edge
        p.seg(handX, handY, bladeX, bladeY, 3, OUTLINE)
        p.seg(handX, handY, bladeX, bladeY, 2, BLADE)
        p.seg(handX, handY, (handX + bladeX) / 2, (handY + bladeY) / 2, 1, BLADE_L)
        val gx = handX + (bladeX - handX) / 28
        val gy = handY
        p.seg(handX - 2, handY + 2, handX + 2, handY - 1, 2, OUTLINE)
        p.seg(handX - 1, handY + 1, handX + 1, handY, 1, GOLD)
        // crossguard near blade base (approx one third out)
        val cx = handX + (bladeX - handX) * 3 / 10
        val cy = handY + (bladeY - handY) * 3 / 10
        p.seg(cx - 2, cy + 2, cx + 2, cy - 2, 1, GOLD)
        p.px(bladeX, bladeY, BLADE_L)

        // cuirass
        p.poly(OUTLINE, 13, 9 + bob, 24, 9 + bob, 25, 16 + bob, 22, 21 + bob, 15, 21 + bob, 12, 17 + bob)
        p.poly(STEEL_D, 14, 10 + bob, 23, 10 + bob, 24, 16 + bob, 21, 20 + bob, 16, 20 + bob, 13, 17 + bob)
        p.r(15, 11 + bob, 7, 4, STEEL)
        p.r(16, 11 + bob, 4, 2, STEEL_L)
        p.r(15, 15 + bob, 5, 1, STEEL_M)
        p.r(16, 17 + bob, 4, 1, STEEL_M)
        p.r(23, 13 + bob, 1, 4, STEEL_M)
        // diagonal leather belt and gold buckle
        p.seg(13, 18 + bob, 23, 20 + bob, 2, LEATHER)
        p.seg(13, 18 + bob, 23, 20 + bob, 1, LEATHER_D)
        p.r(18, 19 + bob, 3, 2, GOLD)
        p.px(19, 19 + bob, GOLD_L)
        // front leg
        leg(p, 19, 20 + bob, footFrontX, G - liftFront, 1, STEEL, STEEL_L, STEEL_D, OUTLINE, STEEL_D)

        // helmet with visor slit
        p.oval(18, 1 + bob, 12, 12, OUTLINE)
        p.oval(19, 2 + bob, 10, 10, STEEL)
        p.r(21, 2 + bob, 5, 2, STEEL_L)
        p.r(20, 4 + bob, 3, 5, STEEL_M)
        p.r(23, 6 + bob, 6, 2, SLIT)
        p.px(28, 6 + bob, STEEL_L)
        p.r(21, 9 + bob, 6, 2, STEEL_D)
        p.r(22, 10 + bob, 4, 1, OUTLINE)
        p.px(20, 5 + bob, STEEL_L)

        // round-ish kite shield held on front arm, animated slightly
        val sx = if (run) intArrayOf(25, 24, 23, 24)[f] else if (jump) 26 else 24
        val sy = (if (jump) 7 else 9) + bob
        arm(p, 22, 13 + bob, sx + 1, sy + 6, 3, STEEL, STEEL_D, OUTLINE)
        p.oval(sx, sy, 10, 13, OUTLINE)
        p.oval(sx + 1, sy + 1, 8, 11, SHIELD_RIM)
        p.oval(sx + 2, sy + 2, 6, 9, SHIELD)
        p.poly(SHIELD_L, sx + 2, sy + 3, sx + 5, sy + 2, sx + 4, sy + 6, sx + 2, sy + 7)
        p.r(sx + 4, sy + 4, 2, 6, EMBLEM)
        p.r(sx + 3, sy + 6, 4, 2, EMBLEM)
        p.px(sx + 4, sy + 6, GOLD_L)
        p.px(sx + 2, sy + 2, STEEL_L)
        p.px(sx + 8, sy + 9, STEEL_D)
        p.px(sx + 5, sy + 12, STEEL_D)
    }

    // ------------------------------------------------------------ Tabby cat
    private fun cat(p: Px, pose: String, frame: Int) {
        val OUT = 0xFF37251A.toInt()
        val ORANGE = 0xFFCB7A3C.toInt()
        val ORANGE_L = 0xFFE59A55.toInt()
        val ORANGE_D = 0xFFA85B28.toInt()
        val STRIPE = 0xFF74421F.toInt()
        val CREAM = 0xFFF4D9A8.toInt()
        val CREAM_D = 0xFFD6B481.toInt()
        val PINK = 0xFFE89A9A.toInt()
        val EYE = 0xFF9BD05A.toInt()
        val EYE_D = 0xFF253418.toInt()

        fun tail(x0: Int, y0: Int, lift: Int, phase: Int) {
            val pts = arrayOf(
                intArrayOf(x0, y0, x0 - 3, y0 - 2, x0 - 6, y0 - 5 - lift, x0 - 8, y0 - 9 - lift),
                intArrayOf(x0, y0, x0 - 4, y0 - 1, x0 - 8, y0 - 3 - lift, x0 - 10, y0 - 7 - lift),
                intArrayOf(x0, y0, x0 - 3, y0 - 3, x0 - 5, y0 - 7 - lift, x0 - 6, y0 - 10 - lift),
                intArrayOf(x0, y0, x0 - 4, y0 - 2, x0 - 7, y0 - 4 - lift, x0 - 9, y0 - 8 - lift)
            )[phase and 3]
            for (i in 0 until 3) p.seg(pts[i * 2], pts[i * 2 + 1], pts[i * 2 + 2], pts[i * 2 + 3], 4, OUT)
            for (i in 0 until 3) p.seg(pts[i * 2], pts[i * 2 + 1], pts[i * 2 + 2], pts[i * 2 + 3], 2, ORANGE)
            val tx = pts[6]; val ty = pts[7]
            p.r(tx - 1, ty - 1, 3, 3, OUT); p.r(tx - 1, ty - 1, 2, 2, CREAM)
            p.px((pts[2] + pts[4]) / 2, (pts[3] + pts[5]) / 2, STRIPE)
            p.px((pts[4] + pts[6]) / 2, (pts[5] + pts[7]) / 2, STRIPE)
        }

        fun catHead(hx: Int, hy: Int, earBack: Boolean, dead: Boolean) {
            // ears
            p.poly(OUT, hx + 1, hy + 3, hx + 2, hy - 1, hx + 5, hy + 2)
            p.poly(ORANGE, hx + 2, hy + 2, hx + 2, hy, hx + 4, hy + 2)
            p.px(hx + 2, hy + 2, PINK)
            p.poly(OUT, hx + 6, hy + 1, hx + 9, hy - 2 + (if (earBack) 1 else 0), hx + 10, hy + 3)
            p.poly(ORANGE, hx + 7, hy + 1, hx + 9, hy - 1 + (if (earBack) 1 else 0), hx + 9, hy + 2)
            p.px(hx + 8, hy + 1, PINK)
            // head
            p.oval(hx, hy + 1, 11, 10, OUT)
            p.oval(hx + 1, hy + 2, 9, 8, ORANGE)
            p.r(hx + 2, hy + 2, 3, 1, ORANGE_L)
            p.r(hx + 5, hy + 2, 1, 3, STRIPE)
            p.r(hx + 2, hy + 4, 2, 1, STRIPE)
            // cream muzzle & chin
            p.oval(hx + 5, hy + 6, 6, 4, CREAM)
            p.r(hx + 7, hy + 8, 4, 2, CREAM_D)
            // eyes + nose + whiskers
            if (dead) {
                p.seg(hx + 3, hy + 5, hx + 5, hy + 7, 1, EYE_D)
                p.seg(hx + 5, hy + 5, hx + 3, hy + 7, 1, EYE_D)
            } else {
                p.r(hx + 3, hy + 5, 2, 2, OUT)
                p.px(hx + 4, hy + 5, EYE); p.px(hx + 4, hy + 6, EYE_D)
            }
            p.r(hx + 9, hy + 7, 2, 1, PINK)
            p.px(hx + 9, hy + 8, OUT)
            p.seg(hx + 10, hy + 8, hx + 12, hy + 7, 1, OUT)
            p.seg(hx + 10, hy + 8, hx + 12, hy + 9, 1, OUT)
        }

        if (pose == "duck") {
            val G = 15
            tail(8, 10, 0, 0)
            // tucked legs
            arm(p, 10, 10, 8, G - 1, 3, ORANGE_D, STRIPE, OUT)
            arm(p, 22, 10, 23, G - 1, 3, ORANGE, CREAM_D, OUT)
            // crouched body
            p.oval(5, 6, 21, 8, OUT)
            p.oval(6, 7, 19, 6, ORANGE)
            p.oval(8, 10, 15, 3, CREAM)
            p.seg(11, 8, 12, 11, 2, STRIPE)
            p.seg(15, 8, 16, 11, 2, STRIPE)
            p.seg(19, 8, 20, 11, 2, STRIPE)
            p.r(6, 8, 3, 1, ORANGE_L)
            catHead(21, 4, true, false)
            p.r(22, 12, 8, 2, OUT); p.r(23, 12, 6, 1, CREAM)
            return
        }

        if (pose == "dead") {
            // lying on side, legs in the air
            tail(8, 24, 0, 1)
            p.oval(5, 21, 21, 8, OUT)
            p.oval(6, 22, 19, 6, ORANGE)
            p.oval(10, 25, 12, 3, CREAM)
            p.seg(10, 23, 11, 27, 2, STRIPE)
            p.seg(15, 23, 16, 27, 2, STRIPE)
            p.seg(19, 23, 20, 27, 2, STRIPE)
            // stiff little legs
            arm(p, 9, 22, 6, 18, 2, ORANGE_D, STRIPE, OUT)
            arm(p, 13, 22, 12, 17, 2, ORANGE, CREAM_D, OUT)
            arm(p, 20, 22, 22, 18, 2, ORANGE, CREAM_D, OUT)
            catHead(22, 16, false, true)
            return
        }

        val run = pose == "run"
        val jump = pose == "jump"
        val idle = pose == "idle"
        val f = frame and 3
        val bob = if (run) intArrayOf(0, 1, 0, 1)[f] else if (idle) frame and 1 else 0
        val G = H
        val phase: Int
        val footFrontX: Int
        val footBackX: Int
        val liftFront: Int
        val liftBack: Int
        when {
            run -> {
                phase = f
                footFrontX = intArrayOf(27, 23, 17, 21)[f]
                footBackX = intArrayOf(8, 14, 23, 17)[f]
                liftFront = intArrayOf(0, 4, 0, 4)[f]
                liftBack = intArrayOf(3, 0, 5, 0)[f]
            }
            jump -> {
                phase = 1
                footFrontX = 27; footBackX = 6; liftFront = 6; liftBack = 5
            }
            else -> {
                phase = frame and 1
                footFrontX = 24; footBackX = 10; liftFront = 0; liftBack = 0
            }
        }
        tail(8, 15 + bob, if (jump) 1 else 0, phase)
        // far legs (shaded, opposite phase)
        val farFrontX = footFrontX - 3
        val farBackX = footBackX + 2
        arm(p, 21, 18 + bob, farFrontX, G - (if (liftFront > 0) 0 else 2), 2, ORANGE_D, STRIPE, OUT)
        arm(p, 9, 18 + bob, farBackX, G - (if (liftBack > 0) 0 else 2), 2, ORANGE_D, STRIPE, OUT)
        p.r(farFrontX - 1, G - 2, 4, 2, CREAM_D)
        p.r(farBackX - 1, G - 2, 4, 2, CREAM_D)
        // body
        p.oval(5, 10 + bob, 21, 12, OUT)
        p.oval(6, 11 + bob, 19, 10, ORANGE)
        p.oval(10, 14 + bob, 14, 6, ORANGE_L)
        p.oval(14, 17 + bob, 11, 4, CREAM)
        // tabby stripes across back
        p.seg(10, 12 + bob, 11, 17 + bob, 2, STRIPE)
        p.seg(14, 11 + bob, 15, 17 + bob, 2, STRIPE)
        p.seg(18, 11 + bob, 19, 17 + bob, 2, STRIPE)
        p.seg(21, 12 + bob, 22, 16 + bob, 1, STRIPE)
        p.r(8, 12 + bob, 3, 1, ORANGE_L)
        // near legs
        arm(p, 23, 18 + bob, footFrontX, G - liftFront, 2, ORANGE, CREAM_D, OUT)
        arm(p, 11, 18 + bob, footBackX, G - liftBack, 2, ORANGE, STRIPE, OUT)
        p.r(footFrontX - 1, G - liftFront - 2, 4, 2, CREAM)
        p.r(footBackX - 1, G - liftBack - 2, 4, 2, CREAM)
        p.px(footFrontX + 2, G - liftFront - 1, OUT)
        p.px(footBackX + 2, G - liftBack - 1, OUT)
        // head (slightly ahead)
        catHead(21, 4 + bob, false, false)
    }

    // ------------------------------------------------------------ T-Rex
    private fun trex(p: Px, pose: String, frame: Int) {
        val OUT = 0xFF2B170B.toInt()
        val ORANGE = 0xFFD5641C.toInt()
        val ORANGE_L = 0xFFF08A3B.toInt()
        val ORANGE_D = 0xFFB04A13.toInt()
        val RUST = 0xFF8C3510.toInt()
        val CREAM = 0xFFF3C97D.toInt()
        val CREAM_D = 0xFFD7A55A.toInt()
        val WHITE = 0xFFFFF8E8.toInt()
        val MOUTH = 0xFF4A1A10.toInt()
        val PUPIL = 0xFF17100A.toInt()

        fun head(hx: Int, hy: Int, bite: Int) {
            // upper skull
            p.poly(OUT, hx, hy + 2, hx + 4, hy, hx + 9, hy, hx + 11, hy + 2, hx + 12, hy + 5,
                hx + 12, hy + 7, hx + 8, hy + 8, hx + 4, hy + 7, hx, hy + 6)
            p.poly(ORANGE, hx + 1, hy + 3, hx + 4, hy + 1, hx + 8, hy + 1, hx + 10, hy + 3, hx + 11, hy + 5,
                hx + 11, hy + 6, hx + 7, hy + 7, hx + 4, hy + 6, hx + 1, hy + 5)
            p.r(hx + 4, hy + 1, 4, 1, ORANGE_L)
            p.r(hx + 1, hy + 3, 3, 1, RUST)
            // eye + brow
            p.r(hx + 5, hy + 3, 3, 2, OUT)
            p.r(hx + 6, hy + 3, 2, 1, WHITE)
            p.px(hx + 7, hy + 3, PUPIL)
            p.r(hx + 4, hy + 2, 4, 1, OUT)
            // nostril
            p.px(hx + 10, hy + 4, OUT)
            // lower jaw
            val jawY = hy + 7 + bite
            p.poly(OUT, hx + 2, hy + 6, hx + 9, hy + 7, hx + 10, jawY + 2, hx + 6, jawY + 3, hx + 2, jawY + 1)
            p.poly(ORANGE_D, hx + 3, hy + 7, hx + 9, hy + 7, hx + 9, jawY + 1, hx + 6, jawY + 2, hx + 3, jawY)
            // open mouth + teeth
            p.r(hx + 4, hy + 7, 6, 1 + bite, MOUTH)
            for (i in 0 until 3) {
                p.px(hx + 4 + i * 2, hy + 7, WHITE)
                if (bite == 0) p.px(hx + 5 + i * 2, hy + 9, WHITE)
            }
            if (bite > 0) for (i in 0 until 2) p.px(hx + 5 + i * 2, jawY, WHITE)
            p.r(hx + 2, hy + 5, 2, 3, CREAM_D)
        }

        if (pose == "duck") {
            val G = 15
            // tail
            p.seg(13, 9, 7, 10, 6, OUT); p.seg(7, 10, 1, 11, 4, OUT); p.seg(1, 11, 0, 9, 2, OUT)
            p.seg(13, 9, 7, 10, 4, ORANGE); p.seg(7, 10, 1, 11, 2, ORANGE); p.seg(1, 11, 0, 9, 1, ORANGE_L)
            p.seg(10, 9, 10, 11, 2, RUST); p.seg(5, 10, 5, 11, 1, RUST)
            // folded legs
            p.seg(14, 10, 11, 13, 5, OUT); p.seg(14, 10, 11, 13, 3, ORANGE_D)
            p.seg(20, 10, 23, 13, 5, OUT); p.seg(20, 10, 23, 13, 3, ORANGE)
            p.r(9, 13, 5, 2, ORANGE_D); p.r(22, 13, 6, 2, ORANGE)
            p.px(13, 14, WHITE); p.px(27, 14, WHITE)
            // body
            p.poly(OUT, 8, 7, 12, 5, 22, 5, 26, 8, 24, 12, 12, 12, 8, 10)
            p.poly(ORANGE, 9, 7, 12, 6, 22, 6, 25, 8, 23, 11, 12, 11, 9, 9)
            p.r(12, 9, 11, 2, CREAM)
            p.r(10, 6, 3, 2, RUST); p.r(15, 5, 2, 2, RUST); p.r(20, 5, 2, 2, RUST)
            // tiny arm
            p.seg(22, 9, 27, 11, 2, OUT); p.seg(22, 9, 27, 11, 1, ORANGE_L)
            p.px(27, 11, WHITE)
            head(21, 2, 1)
            return
        }

        if (pose == "dead") {
            // lying on back, legs in the air, X eye
            p.seg(10, 24, 4, 26, 6, OUT); p.seg(4, 26, 0, 24, 3, OUT)
            p.seg(10, 24, 4, 26, 4, ORANGE); p.seg(4, 26, 0, 24, 2, ORANGE)
            p.seg(7, 25, 7, 27, 1, RUST)
            // body
            p.oval(7, 19, 19, 10, OUT)
            p.oval(8, 20, 17, 8, ORANGE)
            p.oval(11, 25, 11, 3, CREAM)
            p.seg(11, 21, 12, 25, 2, RUST)
            p.seg(15, 20, 16, 25, 2, RUST)
            p.seg(19, 20, 20, 25, 2, RUST)
            // legs up
            arm(p, 12, 22, 9, 16, 4, ORANGE, CREAM, OUT)
            arm(p, 19, 22, 21, 15, 4, ORANGE, CREAM, OUT)
            p.r(7, 14, 4, 2, OUT); p.r(8, 14, 2, 2, CREAM)
            p.r(20, 13, 4, 2, OUT); p.r(21, 13, 2, 2, CREAM)
            // head on its side
            p.poly(OUT, 22, 19, 29, 17, 33, 20, 33, 26, 30, 28, 24, 26)
            p.poly(ORANGE, 23, 20, 29, 18, 32, 21, 32, 25, 29, 27, 24, 25)
            p.r(24, 21, 4, 1, RUST)
            // X eye
            p.seg(27, 20, 29, 22, 1, OUT); p.seg(29, 20, 27, 22, 1, OUT)
            p.r(29, 24, 3, 1, MOUTH); p.px(30, 23, WHITE); p.px(31, 25, WHITE)
            return
        }

        val run = pose == "run"
        val jump = pose == "jump"
        val idle = pose == "idle"
        val f = frame and 3
        val bob = when {
            run -> intArrayOf(0, 1, 0, 1)[f]
            idle -> frame and 1
            else -> 0
        }
        val G = H
        // tail
        val sway = when {
            run -> intArrayOf(-1, 0, 1, 0)[f]
            idle -> if (frame == 0) 0 else 1
            jump -> -2
            else -> 0
        }
        val tA = 16 + bob
        p.seg(12, tA, 7, 18, 7, OUT); p.seg(7, 18, 2, 20 + sway, 5, OUT); p.seg(2, 20 + sway, 0, 17 + sway, 3, OUT)
        p.seg(12, tA, 7, 18, 5, ORANGE); p.seg(7, 18, 2, 20 + sway, 3, ORANGE); p.seg(2, 20 + sway, 0, 17 + sway, 2, ORANGE_L)
        p.seg(9, 17 + bob / 2, 9, 20, 2, RUST)
        p.seg(4, 19, 4, 21 + sway, 2, RUST)

        val footBackX: Int
        val footFrontX: Int
        val liftBack: Int
        val liftFront: Int
        when {
            run -> {
                footBackX = intArrayOf(13, 19, 24, 18)[f]
                liftBack = intArrayOf(2, 0, 4, 0)[f]
                footFrontX = intArrayOf(26, 20, 15, 21)[f]
                liftFront = intArrayOf(0, 3, 0, 4)[f]
            }
            jump -> { footBackX = 14; liftBack = 5; footFrontX = 25; liftFront = 4 }
            else -> {
                footBackX = 13 + (if (idle && frame == 1) 1 else 0)
                liftBack = 0; footFrontX = 24; liftFront = 0
            }
        }
        // back leg (darker)
        leg(p, 14, 19 + bob, footBackX, G - liftBack, -1, ORANGE_D, ORANGE, RUST, OUT, ORANGE_D)
        // body
        p.oval(9, 10 + bob, 17, 13, OUT)
        p.oval(10, 11 + bob, 15, 11, ORANGE)
        p.oval(13, 16 + bob, 11, 5, CREAM)
        p.r(12, 12 + bob, 4, 2, ORANGE_L)
        // back stripes
        p.seg(12, 11 + bob, 13, 17 + bob, 2, RUST)
        p.seg(16, 10 + bob, 17, 16 + bob, 2, RUST)
        p.seg(20, 11 + bob, 21, 16 + bob, 2, RUST)
        p.seg(23, 13 + bob, 22, 17 + bob, 1, RUST)
        // tiny arm
        val armY = if (jump) 15 else 17 + bob
        p.seg(22, 16 + bob, 27, armY, 2, OUT)
        p.seg(22, 16 + bob, 27, armY, 1, ORANGE_L)
        p.px(27, armY, WHITE)
        // front leg
        leg(p, 20, 19 + bob, footFrontX, G - liftFront, 1, ORANGE, ORANGE_L, RUST, OUT, ORANGE)
        // claws
        p.px(footFrontX + 3, G - liftFront - 1, WHITE)
        // head
        head(21, 3 + bob, if (jump) 0 else (if (run) intArrayOf(0, 1, 0, 0)[f] else 0))
    }

    // ------------------------------------------------------------ Web Slinger
    private val SPIDER_EMBLEM = listOf(
        "#.....#",
        ".#...#.",
        "..###..",
        "#######",
        "..###..",
        ".#...#.",
        "#.....#"
    )

    private fun webSlinger(p: Px, pose: String, frame: Int) {
        val OUT = 0xFF15131F.toInt()
        val RED = 0xFFC9242E.toInt()
        val RED_D = 0xFF8D141C.toInt()
        val RED_L = 0xFFE84850.toInt()
        val BLUE = 0xFF2142A0.toInt()
        val BLUE_D = 0xFF14275F.toInt()
        val BLUE_L = 0xFF3D65CE.toInt()
        val WEB = 0xFF5C0D16.toInt()
        val BLACK = 0xFF101018.toInt()
        val EYE_W = 0xFFFFFFFF.toInt()
        val EYE_B = 0xFFCFE2FF.toInt()

        fun webMask(p: Px, ox: Int, oy: Int, w: Int, h: Int, vertical: Boolean) {
            // simple web lines on red mask/chest
            if (vertical) {
                p.seg(ox + w / 2, oy, ox + w / 2, oy + h - 1, 1, WEB)
                p.seg(ox + 1, oy + h / 3, ox + w - 2, oy + h / 3, 1, WEB)
                p.seg(ox + 1, oy + h * 2 / 3, ox + w - 2, oy + h * 2 / 3, 1, WEB)
            } else {
                p.seg(ox, oy + h / 2, ox + w - 1, oy + h / 2, 1, WEB)
                p.seg(ox + w / 2, oy, ox + w / 2, oy + h - 1, 1, WEB)
            }
        }

        if (pose == "duck") {
            // Low crawling slide (34x15): belly near the floor, head & web-arm leading forward.
            val f2 = frame and 1
            // trailing legs tucked and kicking back
            p.seg(14, 9, 7, 10 + f2, 4, OUT); p.seg(14, 9, 7, 10 + f2, 2, BLUE_D)
            p.r(3, 10 + f2, 5, 2, OUT); p.r(4, 10 + f2, 4, 1, RED_D)
            p.seg(15, 11, 11, 13 - f2, 4, OUT); p.seg(15, 11, 11, 13 - f2, 2, BLUE)
            p.r(7, 13 - f2, 5, 2, OUT)
            // thin flat torso skimming the ground
            p.poly(OUT, 11, 8, 21, 6, 26, 8, 24, 13, 11, 13)
            p.poly(RED, 12, 8, 21, 7, 24, 9, 22, 12, 12, 12)
            p.poly(BLUE, 12, 11, 22, 11, 23, 13, 12, 13)
            // chest spider mark
            p.px(17, 9, BLACK); p.px(19, 9, BLACK); p.r(18, 9, 1, 2, BLACK)
            p.px(16, 10, BLACK); p.px(20, 10, BLACK)
            // head low, chin forward
            p.oval(20, 5, 11, 9, OUT)
            p.oval(21, 6, 9, 7, RED)
            p.seg(25, 6, 25, 12, 1, WEB)
            p.seg(22, 9, 29, 9, 1, WEB)
            p.seg(23, 11, 27, 11, 1, WEB)
            // narrowed determined eyes
            p.poly(OUT, 22, 8, 25, 7, 27, 8, 25, 9)
            p.poly(EYE_W, 23, 8, 25, 8, 26, 8, 25, 8)
            p.poly(OUT, 28, 8, 30, 7, 32, 8, 30, 9)
            p.poly(EYE_W, 29, 8, 30, 8, 31, 8, 30, 8)
            // red mask edge / brow highlight
            p.r(22, 6, 5, 1, RED_L)
            // web-shooting arm stretched forward-down to brace
            p.seg(21, 10, 29, 12, 3, OUT); p.seg(21, 10, 29, 12, 2, BLUE)
            p.r(28, 11, 4, 3, OUT); p.r(29, 12, 3, 1, RED_D)
            // web line shooting from the wrist
            p.seg(32, 11, 33, 10, 1, EYE_W)
            return
        }

        if (pose == "dead") {
            // sprawled on ground
            p.poly(OUT, 3, 24, 8, 21, 18, 22, 25, 25, 31, 27, 28, 29, 10, 29, 4, 28)
            p.poly(RED, 5, 25, 9, 22, 17, 23, 23, 26, 28, 28, 10, 28, 5, 28)
            p.poly(BLUE, 13, 24, 22, 25, 26, 28, 14, 28)
            // legs
            arm(p, 15, 25, 8, 23, 4, BLUE_D, BLACK, OUT)
            arm(p, 16, 27, 8, 28, 4, BLUE, BLUE_D, OUT)
            p.r(5, 22, 5, 3, RED_D); p.r(4, 27, 5, 2, RED_D)
            // arm
            arm(p, 23, 25, 30, 27, 3, BLUE_D, BLACK, OUT)
            p.r(29, 26, 4, 3, RED_D)
            // head sideways
            p.oval(25, 18, 10, 10, OUT)
            p.oval(26, 19, 8, 8, RED)
            p.seg(30, 19, 30, 26, 1, WEB)
            p.seg(27, 23, 33, 23, 1, WEB)
            // white eye, half closed
            p.poly(EYE_W, 28, 21, 31, 21, 31, 23, 29, 23)
            p.seg(28, 24, 32, 24, 1, BLACK)
            return
        }

        val run = pose == "run"
        val jump = pose == "jump"
        val idle = pose == "idle"
        val f = frame and 3
        val bob = when {
            run -> intArrayOf(0, 1, 0, 1)[f]
            idle -> frame and 1
            else -> 0
        }
        val G = H
        val footBackX: Int
        val footFrontX: Int
        val liftBack: Int
        val liftFront: Int
        when {
            run -> {
                footBackX = intArrayOf(9, 15, 22, 17)[f]
                liftBack = intArrayOf(2, 0, 4, 0)[f]
                footFrontX = intArrayOf(26, 22, 15, 20)[f]
                liftFront = intArrayOf(0, 3, 0, 4)[f]
            }
            jump -> { footBackX = 12; liftBack = 6; footFrontX = 23; liftFront = 5 }
            else -> {
                footBackX = 12 + (if (idle && frame == 1) 1 else 0)
                liftBack = 0; footFrontX = 23; liftFront = 0
            }
        }
        // back arm (blue sleeve + red glove)
        val bhx: Int
        val bhy: Int
        when {
            run -> { bhx = intArrayOf(9, 12, 19, 15)[f]; bhy = intArrayOf(15, 18, 15, 18)[f] }
            jump -> { bhx = 8; bhy = 13 }
            else -> { bhx = 11; bhy = 17 + bob }
        }
        arm(p, 14, 12 + bob, bhx, bhy, 3, BLUE_D, BLACK, OUT)
        p.r(bhx - 1, bhy - 1, 3, 3, RED_D)
        // back leg
        leg(p, 14, 20 + bob, footBackX, G - liftBack, -1, BLUE_D, BLUE, BLACK, OUT, RED_D)
        // torso: red chest, blue side/underarm
        p.poly(OUT, 14, 9 + bob, 25, 9 + bob, 25, 17 + bob, 22, 21 + bob, 15, 21 + bob, 12, 18 + bob)
        p.poly(BLUE_D, 13, 14 + bob, 16, 13 + bob, 21, 14 + bob, 24, 17 + bob, 22, 20 + bob, 15, 20 + bob, 13, 18 + bob)
        p.poly(RED, 15, 10 + bob, 24, 10 + bob, 24, 16 + bob, 21, 19 + bob, 16, 19 + bob, 14, 16 + bob)
        p.r(16, 10 + bob, 5, 2, RED_L)
        webMask(p, 16, 10 + bob, 7, 9, true)
        // black spider emblem
        p.dots(SPIDER_EMBLEM, 18, 13 + bob, BLACK)
        p.r(14, 18 + bob, 9, 2, BLUE_D)
        // front leg blue with red boot
        leg(p, 19, 20 + bob, footFrontX, G - liftFront, 1, BLUE, BLUE_L, BLUE_D, OUT, RED)
        // front arm
        val fhx: Int
        val fhy: Int
        when {
            run -> { fhx = intArrayOf(29, 25, 19, 24)[f]; fhy = intArrayOf(15, 18, 16, 13)[f] }
            jump -> { fhx = 31; fhy = 11 }
            idle -> { fhx = 28; fhy = 16 + bob }
            else -> { fhx = 28; fhy = 16 + bob }
        }
        arm(p, 23, 12 + bob, fhx, fhy, 3, BLUE, BLUE_D, OUT)
        p.seg((23 + fhx) / 2, (12 + fhy) / 2 - 1, (23 + fhx) / 2 + 1, (12 + fhy) / 2 - 1, 1, BLUE_L)
        p.r(fhx - 1, fhy - 1, 4, 4, OUT)
        p.r(fhx, fhy, 2, 2, RED)
        p.px(fhx, fhy, RED_L)
        if (jump) {
            // thwip line from wrist
            p.seg(fhx + 2, fhy + 1, 33, 8, 1, 0xFFF2F2F2.toInt())
        }
        // masked head
        p.oval(18, 1 + bob, 12, 11, OUT)
        p.oval(19, 2 + bob, 10, 9, RED)
        p.r(21, 2 + bob, 4, 2, RED_L)
        // web lines on mask
        p.seg(24, 2 + bob, 24, 10 + bob, 1, WEB)
        p.seg(20, 5 + bob, 28, 5 + bob, 1, WEB)
        p.seg(20, 8 + bob, 28, 8 + bob, 1, WEB)
        p.seg(21, 3 + bob, 22, 4 + bob, 1, WEB)
        p.seg(27, 3 + bob, 26, 4 + bob, 1, WEB)
        // big white angled eyes with black rims
        p.poly(OUT, 21, 5 + bob, 24, 4 + bob, 25, 7 + bob, 22, 8 + bob)
        p.poly(EYE_W, 22, 5 + bob, 23, 5 + bob, 24, 7 + bob, 22, 7 + bob)
        p.px(23, 6 + bob, EYE_B)
        p.poly(OUT, 25, 5 + bob, 28, 4 + bob, 29, 7 + bob, 26, 8 + bob)
        p.poly(EYE_W, 26, 5 + bob, 27, 5 + bob, 28, 7 + bob, 26, 7 + bob)
        p.px(27, 6 + bob, EYE_B)
    }
}
