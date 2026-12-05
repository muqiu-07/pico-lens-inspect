package com.example.lensinspect.content

import android.content.Context
import android.util.Log
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 验货历史落盘。零新依赖：`org.json` + `filesDir`。
 *
 * 单向数据流：本类持有 [records]，UI 只订阅，禁止直接改列表；
 * 写入统一走 [add]（IO 线程 + 互斥锁）。
 */
class HistoryStore(context: Context) {
    private val dir: File = context.applicationContext.filesDir
    private val file = File(dir, FILE_NAME)
    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<InspectionRecordV2>>(emptyList())
    val records: StateFlow<List<InspectionRecordV2>> = _records.asStateFlow()

    /** 启动时加载；解析失败则备份坏文件并以空列表启动，不崩。 */
    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _records.value = if (!file.exists()) {
                emptyList()
            } else {
                runCatching { decode(file.readText(Charsets.UTF_8)) }
                    .getOrElse { error ->
                        Log.w(TAG, "history.json 解析失败，备份后以空历史启动", error)
                        backupCorrupt()
                        emptyList()
                    }
            }
        }
    }

    /** 追加一条记录：按时间倒序，全局最多保留 [MAX_RECORDS] 条。 */
    suspend fun add(record: InspectionRecordV2) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = (listOf(record) + _records.value.filterNot { it.id == record.id })
                .sortedByDescending { it.timestamp }
                .take(MAX_RECORDS)
            _records.value = next
            runCatching { file.writeText(encode(next), Charsets.UTF_8) }
                .onFailure { Log.w(TAG, "history.json 写入失败", it) }
        }
    }

    private fun backupCorrupt() {
        runCatching {
            file.renameTo(File(dir, "history.corrupt.${System.currentTimeMillis()}.json"))
        }.onFailure { Log.w(TAG, "坏文件备份失败", it) }
    }

    private fun encode(records: List<InspectionRecordV2>): String = JSONObject().apply {
        put("version", VERSION)
        put(
            "records",
            JSONArray().apply { records.forEach { put(it.toJson()) } },
        )
    }.toString()

    private fun decode(text: String): List<InspectionRecordV2> {
        val array = JSONObject(text).optJSONArray("records") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.toRecordOrNull()
        }
    }

    companion object {
        private const val TAG = "HistoryStore"
        private const val FILE_NAME = "history.json"
        private const val VERSION = 1
        private const val MAX_RECORDS = 50
    }
}

/** 记录 → JSON，供落盘与导出共用。 */
internal fun InspectionRecordV2.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("modelKey", modelKey)
    put("modelName", modelName)
    put("modelSpec", modelSpec)
    put("timestamp", timestamp)
    put("operator", operator)
    put("readCount", readCount)
    put("totalRegions", totalRegions)
    put("flaggedCount", flaggedCount)
    put("verdict", verdict.name)
    put("conclusionText", conclusionText)
    put("wearDeltaFromPrevious", wearDeltaFromPrevious ?: JSONObject.NULL)
    put("newFlags", JSONArray(newFlags))
    put(
        "regions",
        JSONArray().apply {
            regions.forEach { finding ->
                put(
                    JSONObject().apply {
                        put("id", finding.id)
                        put("name", finding.name)
                        put("wear", finding.wear)
                        put("toleranceMm", finding.toleranceMm.toDouble())
                        put("repaired", finding.repaired)
                        put("read", finding.read)
                        put("flagged", finding.flagged)
                        put("conclusion", finding.conclusion)
                        put("overBy", finding.overBy)
                        put("repairHit", finding.repairHit)
                        put("basisCode", finding.basis.code)
                    },
                )
            }
        },
    )
}

/** JSON → 记录；字段缺失时按未检/未读降级，保证旧文件也能打开。 */
internal fun JSONObject.toRecordOrNull(): InspectionRecordV2? {
    val modelKey = optString("modelKey")
    if (modelKey.isEmpty()) return null
    val array = optJSONArray("regions") ?: JSONArray()
    val findings = (0 until array.length()).mapNotNull { index ->
        array.optJSONObject(index)?.let { obj ->
            val wear = obj.optInt("wear")
            val repaired = obj.optBoolean("repaired")
            // 旧版本记录没有 overBy/repairHit，按同一套规则现算，避免历史条目显示空依据
            val derived = flagBasisOf(wear, repaired)
            RegionFinding(
                id = obj.optString("id"),
                name = obj.optString("name"),
                wear = wear,
                toleranceMm = obj.optDouble("toleranceMm", 0.0).toFloat(),
                repaired = repaired,
                read = obj.optBoolean("read"),
                flagged = obj.optBoolean("flagged"),
                conclusion = obj.optString("conclusion"),
                overBy = if (obj.has("overBy")) obj.optInt("overBy") else derived.overBy,
                repairHit = if (obj.has("repairHit")) obj.optBoolean("repairHit") else derived.repairedHit,
            )
        }
    }
    val verdict = runCatching { Verdict.valueOf(optString("verdict")) }
        .getOrDefault(Verdict.INCOMPLETE)
    return InspectionRecordV2(
        id = optString("id"),
        modelKey = modelKey,
        modelName = optString("modelName"),
        modelSpec = optString("modelSpec"),
        timestamp = optLong("timestamp"),
        operator = optString("operator", "operator-01"),
        readCount = optInt("readCount"),
        totalRegions = optInt("totalRegions", findings.size),
        flaggedCount = optInt("flaggedCount"),
        verdict = verdict,
        conclusionText = optString("conclusionText"),
        regions = findings,
        wearDeltaFromPrevious = if (isNull("wearDeltaFromPrevious")) {
            null
        } else {
            optInt("wearDeltaFromPrevious")
        },
        newFlags = optJSONArray("newFlags")?.let { flags ->
            (0 until flags.length()).map { flags.optString(it) }
        } ?: emptyList(),
    )
}
