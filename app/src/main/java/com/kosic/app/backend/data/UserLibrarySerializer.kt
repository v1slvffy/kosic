package com.kosic.app.backend.data

import com.kosic.app.backend.model.AppLanguage
import com.kosic.app.backend.model.AppPalette
import com.kosic.app.backend.model.AppSettings
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.EqualizerPreset
import com.kosic.app.backend.model.LastPlaybackState
import com.kosic.app.backend.model.RemixClip
import com.kosic.app.backend.model.RemixProject
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.SmoothMixStyle
import com.kosic.app.backend.model.ThemeMode
import com.kosic.app.backend.model.TransitionStyle
import com.kosic.app.backend.model.UserPlaylist
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON serializer / deserializer for [UserLibrarySnapshot].
 * Maintains full backward compatibility with existing `kosic_user_library.json` files.
 */
internal object UserLibrarySerializer {

    fun decode(rawJson: String): UserLibrarySnapshot {
        val root = JSONObject(rawJson)
        return UserLibrarySnapshot(
            playlists = decodePlaylists(root),
            favoriteIds = decodeLongSet(root, "favoriteIds"),
            recentTrackIds = decodeLongList(root, "recentTrackIds"),
            playCounts = decodePlayCounts(root),
            recentSearches = decodeStringList(root, "recentSearches"),
            settings = decodeSettings(root.optJSONObject("settings")),
            lastPlayback = decodeLastPlayback(root.optJSONObject("lastPlayback")),
            equalizer = decodeEqualizer(root.optJSONObject("equalizer")),
            customEqPresets = decodeCustomEqPresets(root),
            remixProjects = decodeRemixProjects(root),
        )
    }

    fun encode(snapshot: UserLibrarySnapshot): String {
        val root = JSONObject()
        root.put("playlists", encodePlaylists(snapshot.playlists))
        root.put("favoriteIds", JSONArray().apply { snapshot.favoriteIds.forEach { put(it) } })
        root.put("recentTrackIds", JSONArray().apply { snapshot.recentTrackIds.forEach { put(it) } })
        root.put("playCounts", JSONObject().apply {
            snapshot.playCounts.forEach { (id, count) -> put(id.toString(), count) }
        })
        root.put("recentSearches", JSONArray().apply { snapshot.recentSearches.forEach { put(it) } })
        root.put("settings", encodeSettings(snapshot.settings))
        snapshot.lastPlayback?.let { root.put("lastPlayback", encodeLastPlayback(it)) }
        root.put("equalizer", encodeEqualizer(snapshot.equalizer))
        root.put("customEqPresets", encodeCustomEqPresets(snapshot.customEqPresets))
        root.put("remixProjects", encodeRemixProjects(snapshot.remixProjects))
        return root.toString()
    }

    private fun decodePlaylists(root: JSONObject): List<UserPlaylist> {
        val arr = root.optJSONArray("playlists") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val ids = decodeLongList(obj, "trackIds")
                add(
                    UserPlaylist(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        trackIds = ids,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
            }
        }
    }

    private fun encodePlaylists(list: List<UserPlaylist>): JSONArray = JSONArray().apply {
        list.forEach { pl ->
            put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("createdAt", pl.createdAt)
                    put("trackIds", JSONArray().apply { pl.trackIds.forEach { put(it) } })
                }
            )
        }
    }

    private fun decodeLongSet(root: JSONObject, key: String): Set<Long> {
        val arr = root.optJSONArray(key) ?: return emptySet()
        val set = mutableSetOf<Long>()
        for (i in 0 until arr.length()) set += arr.getLong(i)
        return set
    }

    private fun decodeLongList(root: JSONObject, key: String): List<Long> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { arr.getLong(it) }
    }

    private fun decodeStringList(root: JSONObject, key: String): List<String> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val term = arr.optString(i)
                if (term.isNotBlank()) add(term)
            }
        }
    }

    private fun decodePlayCounts(root: JSONObject): Map<Long, Int> {
        val obj = root.optJSONObject("playCounts") ?: return emptyMap()
        val counts = mutableMapOf<Long, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val id = key.toLongOrNull() ?: continue
            counts[id] = obj.optInt(key, 0)
        }
        return counts
    }

    private fun decodeSettings(sObj: JSONObject?): AppSettings {
        if (sObj == null) return AppSettings()
        val mObj = sObj.optJSONObject("smoothMix")
        val smoothMix = if (mObj != null) {
            val st = SmoothMixStyle.entries.firstOrNull { it.name == mObj.optString("style") }
                ?: SmoothMixStyle.SMOOTH
            SmoothMixConfig(
                durationSec = mObj.optInt("durationSec", 0).coerceIn(0, 15),
                style = st,
                curveBias = mObj.optDouble("curveBias", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                bassCrossoverHz = mObj.optInt("bassCrossoverHz", 185).coerceIn(120, 280),
                smartSilenceTrim = mObj.optBoolean("smartSilenceTrim", true),
            )
        } else {
            val sec = sObj.optInt("crossfadeSeconds", 0).coerceIn(0, 15)
            val bassSwap = sObj.optBoolean("crossfadeBassSwap", false)
            SmoothMixConfig(
                durationSec = sec,
                style = if (bassSwap) SmoothMixStyle.BASS_SWAP else SmoothMixStyle.SMOOTH,
            )
        }
        return AppSettings(
            language = AppLanguage.entries.firstOrNull { it.name == sObj.optString("language") }
                ?: AppLanguage.SYSTEM,
            themeMode = ThemeMode.entries.firstOrNull { it.name == sObj.optString("themeMode") }
                ?: ThemeMode.SYSTEM,
            dynamicColor = sObj.optBoolean("dynamicColor", true),
            palette = AppPalette.entries.firstOrNull { it.name == sObj.optString("palette") }
                ?: AppPalette.OCEAN,
            adaptivePlayerColors = sObj.optBoolean("adaptivePlayerColors", true),
            defaultSpeed = sObj.optDouble("defaultSpeed", 1.0).toFloat().coerceIn(0.5f, 2.0f),
            defaultPitch = sObj.optDouble("defaultPitch", 1.0).toFloat().coerceIn(0.5f, 2.0f),
            skipSilence = sObj.optBoolean("skipSilence", false),
            smoothMix = smoothMix,
        )
    }

    private fun encodeSettings(s: AppSettings): JSONObject = JSONObject().apply {
        put("language", s.language.name)
        put("themeMode", s.themeMode.name)
        put("dynamicColor", s.dynamicColor)
        put("palette", s.palette.name)
        put("adaptivePlayerColors", s.adaptivePlayerColors)
        put("defaultSpeed", s.defaultSpeed.toDouble())
        put("defaultPitch", s.defaultPitch.toDouble())
        put("skipSilence", s.skipSilence)
        put(
            "smoothMix",
            JSONObject().apply {
                put("durationSec", s.smoothMix.durationSec)
                put("style", s.smoothMix.style.name)
                put("curveBias", s.smoothMix.curveBias.toDouble())
                put("bassCrossoverHz", s.smoothMix.bassCrossoverHz)
                put("smartSilenceTrim", s.smoothMix.smartSilenceTrim)
            }
        )
    }

    private fun decodeLastPlayback(obj: JSONObject?): LastPlaybackState? {
        val tid = obj?.optLong("trackId", -1L) ?: -1L
        if (tid <= 0L || obj == null) return null
        val qIds = mutableListOf<Long>()
        val qArr = obj.optJSONArray("queueTrackIds") ?: JSONArray()
        for (i in 0 until qArr.length()) {
            val id = qArr.optLong(i, -1L)
            if (id > 0L) qIds += id
        }
        return LastPlaybackState(
            trackId = tid,
            queueTrackIds = qIds,
            positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
            shuffle = obj.optBoolean("shuffle", false),
            repeatMode = obj.optInt("repeatMode", 0),
        )
    }

    private fun encodeLastPlayback(lp: LastPlaybackState): JSONObject = JSONObject().apply {
        put("trackId", lp.trackId)
        put("positionMs", lp.positionMs)
        put("shuffle", lp.shuffle)
        put("repeatMode", lp.repeatMode)
        put("queueTrackIds", JSONArray().apply { lp.queueTrackIds.take(200).forEach { put(it) } })
    }

    private fun decodeEqualizer(eqObj: JSONObject?): EqualizerConfig {
        if (eqObj == null) return EqualizerConfig()
        val bArr = eqObj.optJSONArray("bandGainsDb")
        val bands = List(10) { i ->
            if (bArr != null && i < bArr.length()) {
                bArr.optDouble(i, 0.0).toFloat().coerceIn(-15f, 15f)
            } else 0f
        }
        return EqualizerConfig(
            enabled = eqObj.optBoolean("enabled", false),
            preampDb = eqObj.optDouble("preampDb", 0.0).toFloat().coerceIn(-12f, 12f),
            bandGainsDb = bands,
            bassDb = eqObj.optDouble("bassDb", 0.0).toFloat().coerceIn(-12f, 12f),
            trebleDb = eqObj.optDouble("trebleDb", 0.0).toFloat().coerceIn(-12f, 12f),
            balance = eqObj.optDouble("balance", 0.0).toFloat().coerceIn(-1f, 1f),
            limiterEnabled = eqObj.optBoolean("limiterEnabled", true),
            presetName = eqObj.optString("presetName", "Flat"),
        )
    }

    private fun encodeEqualizer(eq: EqualizerConfig): JSONObject = JSONObject().apply {
        put("enabled", eq.enabled)
        put("preampDb", eq.preampDb.toDouble())
        put("bassDb", eq.bassDb.toDouble())
        put("trebleDb", eq.trebleDb.toDouble())
        put("balance", eq.balance.toDouble())
        put("limiterEnabled", eq.limiterEnabled)
        put("presetName", eq.presetName)
        put("bandGainsDb", JSONArray().apply { eq.bandGainsDb.forEach { put(it.toDouble()) } })
    }

    private fun decodeCustomEqPresets(root: JSONObject): List<EqualizerPreset> {
        val arr = root.optJSONArray("customEqPresets") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val pObj = arr.getJSONObject(i)
                val id = pObj.optString("id")
                val name = pObj.optString("name")
                if (id.isBlank() || name.isBlank()) continue
                val bArr = pObj.optJSONArray("bandGainsDb")
                val bands = List(10) { idx ->
                    if (bArr != null && idx < bArr.length()) {
                        bArr.optDouble(idx, 0.0).toFloat().coerceIn(-15f, 15f)
                    } else 0f
                }
                add(
                    EqualizerPreset(
                        id = id,
                        name = name,
                        preampDb = pObj.optDouble("preampDb", 0.0).toFloat().coerceIn(-12f, 12f),
                        bandGainsDb = bands,
                        bassDb = pObj.optDouble("bassDb", 0.0).toFloat().coerceIn(-12f, 12f),
                        trebleDb = pObj.optDouble("trebleDb", 0.0).toFloat().coerceIn(-12f, 12f),
                        isBuiltIn = false,
                    )
                )
            }
        }
    }

    private fun encodeCustomEqPresets(presets: List<EqualizerPreset>): JSONArray = JSONArray().apply {
        presets.forEach { p ->
            put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("preampDb", p.preampDb.toDouble())
                    put("bassDb", p.bassDb.toDouble())
                    put("trebleDb", p.trebleDb.toDouble())
                    put("bandGainsDb", JSONArray().apply { p.bandGainsDb.forEach { put(it.toDouble()) } })
                }
            )
        }
    }

    private fun decodeRemixProjects(root: JSONObject): List<RemixProject> {
        val arr = root.optJSONArray("remixProjects") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val rObj = arr.getJSONObject(i)
                val rId = rObj.optString("id")
                val rName = rObj.optString("name")
                if (rId.isBlank() || rName.isBlank()) continue
                val cArr = rObj.optJSONArray("clips") ?: JSONArray()
                val clips = buildList {
                    for (j in 0 until cArr.length()) {
                        val cObj = cArr.getJSONObject(j)
                        val cid = cObj.optString("id")
                        val tid = cObj.optLong("trackId", -1L)
                        if (cid.isBlank() || tid <= 0L) continue
                        val style = TransitionStyle.entries.firstOrNull {
                            it.name == cObj.optString("transitionStyle")
                        } ?: TransitionStyle.SMOOTH
                        add(
                            RemixClip(
                                id = cid,
                                trackId = tid,
                                startMs = cObj.optLong("startMs", 0L).coerceAtLeast(0L),
                                endMs = cObj.optLong("endMs", 0L).coerceAtLeast(0L),
                                crossfadeNextMs = cObj.optLong("crossfadeNextMs", 6_000L).coerceIn(0L, 16_000L),
                                transitionStyle = style,
                                speed = cObj.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 2.0f),
                                pitch = cObj.optDouble("pitch", 1.0).toFloat().coerceIn(0.5f, 2.0f),
                                volume = cObj.optDouble("volume", 1.0).toFloat().coerceIn(0.2f, 1.5f),
                            )
                        )
                    }
                }
                add(
                    RemixProject(
                        id = rId,
                        name = rName,
                        clips = clips,
                        createdAt = rObj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = rObj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
    }

    private fun encodeRemixProjects(projects: List<RemixProject>): JSONArray = JSONArray().apply {
        projects.forEach { proj ->
            put(
                JSONObject().apply {
                    put("id", proj.id)
                    put("name", proj.name)
                    put("createdAt", proj.createdAt)
                    put("updatedAt", proj.updatedAt)
                    put(
                        "clips",
                        JSONArray().apply {
                            proj.clips.forEach { clip ->
                                put(
                                    JSONObject().apply {
                                        put("id", clip.id)
                                        put("trackId", clip.trackId)
                                        put("startMs", clip.startMs)
                                        put("endMs", clip.endMs)
                                        put("crossfadeNextMs", clip.crossfadeNextMs)
                                        put("transitionStyle", clip.transitionStyle.name)
                                        put("speed", clip.speed.toDouble())
                                        put("pitch", clip.pitch.toDouble())
                                        put("volume", clip.volume.toDouble())
                                    }
                                )
                            }
                        }
                    )
                }
            )
        }
    }
}
