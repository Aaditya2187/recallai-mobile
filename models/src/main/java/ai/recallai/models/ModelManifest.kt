package ai.recallai.models

import org.json.JSONObject

data class ModelManifest(
    val assets: List<ModelAsset>,
)

data class ModelAsset(
    val id: String,
    val fileName: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val description: String,
)

object ModelManifestParser {
    fun parse(raw: String): ModelManifest {
        val root = JSONObject(raw)
        val arr = root.getJSONArray("assets")
        val assets = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ModelAsset(
                id = o.getString("id"),
                fileName = o.getString("fileName"),
                url = o.getString("url"),
                sha256 = o.optString("sha256", ""),
                sizeBytes = o.optLong("sizeBytes", 0),
                description = o.optString("description", ""),
            )
        }
        return ModelManifest(assets)
    }
}
