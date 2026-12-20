package com.example.dinorunner.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import org.json.JSONObject

/** Tight art hitboxes in 0..1 coordinates relative to the standard dino collision box. */
data class HitBoxFrac(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class SheetAnim(val row: Int, val start: Int, val count: Int, val fps: Float)

enum class CharacterArtKind { DINO_SKIN, MOON_KNIGHT, KNIGHT, CAT, TREX, WEB_SLINGER, SHEET }

data class CharacterSpec(
    val id: String,
    val name: String,
    val description: String,
    val price: Int,
    val kind: CharacterArtKind,
    val priceDiamonds: Int = 0,
    val skinId: String? = null,
    val runFrames: Int = 4,
    val duckFrames: Int = 2,
    val runFps: Float = 12f,
    val runHitbox: HitBoxFrac,
    val duckHitbox: HitBoxFrac,
    // External sheet manifest fields (only used when kind == SHEET)
    val sheetFile: String? = null,
    val frameW: Int = 0,
    val frameH: Int = 0,
    val pivotX: Float = 0.5f,
    val pivotY: Float = 1f,
    val displayHeight: Int = 0, // 0 = fit the gameplay collision box
    val sheetAnims: Map<String, SheetAnim> = emptyMap(),
    val external: Boolean = false
) {
    val costsDiamonds: Boolean get() = priceDiamonds > 0
    val costAmount: Int get() = if (costsDiamonds) priceDiamonds else price
    val costLabel: String get() = if (costsDiamonds) "$priceDiamonds DIAMONDS" else "$price COINS"
}

/**
 * Built-in original characters + optional external sprite sheets dropped into
 * app/src/main/assets/characters/ with a manifest.json (see README "Adding a character").
 *
 * The 8 classic palette dinos keep their legacy skin ids, so old saves migrate 1:1.
 */
object CharacterCatalog {
    // Built-in characters all share the original Chromium-style fair gameplay hitbox.
    // The visual sprite may differ in size, but speed/jump/collision rules stay identical.
    private val STANDARD_RUN_BOX = HitBoxFrac(0.18f, 0.08f, 0.82f, 0.92f)
    private val STANDARD_DUCK_BOX = HitBoxFrac(0.18f, 0.08f, 0.82f, 0.92f)

    private fun dino(id: String, name: String, desc: String, price: Int, priceDiamonds: Int = 0) = CharacterSpec(
        id = id, name = name, description = desc, price = price, priceDiamonds = priceDiamonds,
        kind = CharacterArtKind.DINO_SKIN, skinId = id,
        runFrames = 2, duckFrames = 2, runFps = 9f,
        runHitbox = STANDARD_RUN_BOX, duckHitbox = STANDARD_DUCK_BOX
    )

    private fun painted(id: String, name: String, desc: String, price: Int, kind: CharacterArtKind, priceDiamonds: Int = 0) =
        CharacterSpec(
            id = id, name = name, description = desc, price = price, priceDiamonds = priceDiamonds, kind = kind,
            runFrames = 4, duckFrames = 2, runFps = 18f,
            runHitbox = STANDARD_RUN_BOX, duckHitbox = STANDARD_DUCK_BOX
        )

    // User-supplied sprite artwork packed into 120x96 cells: 10 columns in one row.
    // Layout: [idle 0-1][run 2-5][jump 6][duck 7-8][dead 9].
    private fun spriteSheet(
        id: String, name: String, desc: String, priceDiamonds: Int,
        file: String, duckStart: Int, duckCount: Int, runFps: Float
    ) = CharacterSpec(
        id = id, name = name, description = desc, price = 0, priceDiamonds = priceDiamonds,
        kind = CharacterArtKind.SHEET,
        runFrames = 4, duckFrames = duckCount, runFps = runFps,
        runHitbox = STANDARD_RUN_BOX, duckHitbox = STANDARD_DUCK_BOX,
        sheetFile = file, frameW = 120, frameH = 96,
        pivotX = 0.5f, pivotY = 1f, displayHeight = 96,
        sheetAnims = mapOf(
            "idle" to SheetAnim(row = 0, start = 0, count = 2, fps = 3f),
            "run" to SheetAnim(row = 0, start = 2, count = 4, fps = runFps),
            "jump" to SheetAnim(row = 0, start = 6, count = 1, fps = 1f),
            "duck" to SheetAnim(row = 0, start = duckStart, count = duckCount, fps = 8f),
            "dead" to SheetAnim(row = 0, start = 9, count = 1, fps = 1f)
        ),
        external = false
    )

    val builtIns: List<CharacterSpec> = listOf(
        dino("classic", "Classic", "The original grey pixel dino. Free and always ready.", 0),
        dino("mint", "Mint", "Cool mint-green dino with a bright cream belly.", 150),
        dino("blaze", "Blaze", "Orange dino with a peach belly and bright bold pixels.", 300),
        painted("cat", "Tabby Cat", "Ginger tabby with cream muzzle and paws, dark stripes and a flicking striped tail.", 450, CharacterArtKind.CAT),
        dino("royal", "Royal", "Deep royal-blue dino with periwinkle highlights.", 500),
        dino("ghost", "Ghost", "Pale ghost-grey dino that almost glows.", 700),
        painted("trex", "T-Rex", "Rust-striped tyrant lizard: cream belly, heavy legs, tiny arms, big toothy grin.", 750, CharacterArtKind.TREX),
        dino("gold", "Gold", "Golden dino plated with warm yellow shine.", 0, priceDiamonds = 5),
        painted("knight", "Knight", "Steel plate, visored helm, brown leather belt, kite shield and a drawn longsword.", 0, CharacterArtKind.KNIGHT, priceDiamonds = 15),
        dino("neon", "Neon", "Electric green dino from the arcade grid.", 1200),
        painted("moon_knight", "Moon Knight", "White hood and flowing cape, dark face with glowing eyes, gold crescent on wrapped armour.", 0, CharacterArtKind.MOON_KNIGHT, priceDiamonds = 30),
        dino("lava", "Lava", "Dark volcanic red dino with molten orange belly.", 1500),
        painted("web_slinger", "Web Slinger", "Red webbed mask and chest, big white eyes, blue sleeves and a black spider emblem.", 0, CharacterArtKind.WEB_SLINGER, priceDiamonds = 10)
    )

    private val allList = builtIns.toMutableList()
    private val externalSheets = mutableMapOf<String, Bitmap>()
    private var loaded = false

    val all: List<CharacterSpec> get() = allList

    fun byId(id: String): CharacterSpec = allList.find { it.id == id } ?: allList.first()

    fun legacySkinId(skinId: String): String {
        val mapped = when (skinId) {
            "classic", "mint", "blaze", "royal", "ghost", "gold", "neon", "lava" -> skinId
            else -> "classic"
        }
        return if (allList.any { it.id == mapped }) mapped else "classic"
    }

    /** v1.3 saves store skin ids; they map 1:1 to classic characters, plus the free starter. */
    fun migrateOwned(oldSkins: Set<String>): MutableSet<String> {
        val out = mutableSetOf("classic")
        for (s in oldSkins) out.add(legacySkinId(s))
        return out
    }

    fun sheetBitmap(characterId: String): Bitmap? = externalSheets[characterId]

    /** Loads bundled sprite sheets (Gold / Moon Knight / Web Slinger) and optional external sheets. */
    fun loadExternal(context: Context) {
        if (loaded) return
        loaded = true
        // Bundled artwork for built-in SHEET characters.
        for (spec in allList) {
            if (spec.kind != CharacterArtKind.SHEET || spec.external) continue
            val file = spec.sheetFile ?: continue
            if (externalSheets.containsKey(spec.id)) continue
            try {
                context.assets.open("characters/$file").use { input ->
                    BitmapFactory.decodeStream(input)?.let { externalSheets[spec.id] = it }
                }
            } catch (e: Exception) {
                Log.w("DinoAssets", "Cannot open bundled sheet characters/$file (${e.message})")
            }
        }
        // Optional external manifest (absent by default).
        try {
            val text = context.assets.open("characters/manifest.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val arr = root.optJSONArray("characters") ?: return
            val added = mutableListOf<CharacterSpec>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id").trim()
                if (id.isEmpty() || allList.any { it.id == id }) continue
                val fs = o.optJSONArray("frameSize")
                val fw = fs?.optInt(0, 0) ?: 0
                val fh = fs?.optInt(1, 0) ?: 0
                val sheetFile = o.optString("sheet", "")
                if (fw <= 0 || fh <= 0 || sheetFile.isEmpty()) {
                    Log.w("DinoAssets", "Skipping character $id: frameSize/sheet missing")
                    continue
                }
                val animsObj = o.optJSONObject("animations")
                if (animsObj == null) {
                    Log.w("DinoAssets", "Skipping character $id: animations missing")
                    continue
                }
                val anims = mutableMapOf<String, SheetAnim>()
                for (key in animsObj.keys()) {
                    val a = animsObj.getJSONObject(key)
                    val count = a.optInt("count", 1)
                    if (count <= 0) continue
                    anims[key] = SheetAnim(
                        row = a.optInt("row", 0),
                        start = a.optInt("start", 0),
                        count = count,
                        fps = a.optDouble("fps", 10.0).toFloat()
                    )
                }
                if (anims["run"] == null) {
                    Log.w("DinoAssets", "Skipping character $id: run animation required")
                    continue
                }
                val sheet = try {
                    context.assets.open("characters/$sheetFile").use { BitmapFactory.decodeStream(it) }
                } catch (e: Exception) {
                    Log.w("DinoAssets", "Skipping character $id: cannot open characters/$sheetFile (${e.message})")
                    null
                }
                if (sheet == null) continue
                // Validate that every declared frame lies inside the sheet.
                var valid = true
                for ((_, a) in anims) {
                    val cols = sheet.width / fw
                    val rows = sheet.height / fh
                    if (a.row < 0 || a.row >= rows || a.start < 0 || a.start + a.count > cols) {
                        Log.w("DinoAssets", "Skipping character $id: animation frame out of sheet bounds")
                        valid = false
                        break
                    }
                }
                if (!valid) continue

                val hb = o.optJSONObject("hitbox")
                val runArr = hb?.optJSONArray("run")
                val duckArr = hb?.optJSONArray("duck")
                val runH = if (runArr != null && runArr.length() >= 4) HitBoxFrac(
                    runArr.optDouble(0, 0.1).toFloat(), runArr.optDouble(1, 0.05).toFloat(),
                    runArr.optDouble(2, 0.9).toFloat(), runArr.optDouble(3, 0.97).toFloat()
                ) else STANDARD_RUN_BOX
                val duckH = if (duckArr != null && duckArr.length() >= 4) HitBoxFrac(
                    duckArr.optDouble(0, 0.08).toFloat(), duckArr.optDouble(1, 0.22).toFloat(),
                    duckArr.optDouble(2, 0.92).toFloat(), duckArr.optDouble(3, 0.97).toFloat()
                ) else STANDARD_DUCK_BOX
                val pivot = o.optJSONArray("pivot")
                val run = anims["run"]!!
                externalSheets[id] = sheet
                added.add(
                    CharacterSpec(
                        id = id,
                        name = o.optString("name", id),
                        description = o.optString("description", "Custom character."),
                        price = o.optInt("price", 500),
                        kind = CharacterArtKind.SHEET,
                        runFrames = run.count,
                        duckFrames = anims["duck"]?.count ?: run.count,
                        runFps = run.fps,
                        runHitbox = runH,
                        duckHitbox = duckH,
                        sheetFile = sheetFile,
                        frameW = fw,
                        frameH = fh,
                        pivotX = pivot?.optDouble(0, 0.5)?.toFloat() ?: 0.5f,
                        pivotY = pivot?.optDouble(1, 1.0)?.toFloat() ?: 1f,
                        displayHeight = o.optInt("displayHeight", 0),
                        sheetAnims = anims,
                        external = true
                    )
                )
            }
            if (added.isNotEmpty()) {
                allList.addAll(added)
                Log.i("DinoAssets", "Loaded ${added.size} external character(s)")
            }
        } catch (e: Exception) {
            // No external manifest bundled: expected for the built-in original roster.
            Log.d("DinoAssets", "No external character manifest: ${e.message}")
        }
    }
}
