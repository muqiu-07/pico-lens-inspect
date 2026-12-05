package com.example.lensinspect.content

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 导出结果：成功分享 / 无接收方落盘 / 失败。 */
internal sealed interface ExportResult {
    data class Shared(val fileCount: Int) : ExportResult
    data class Fallback(val directory: File) : ExportResult
    data class Failed(val reason: String) : ExportResult
}

/**
 * 导出一份验收报告：人类可读的 `.txt` + 机器可读的 `.json`。
 *
 * 有接收方时走 `ACTION_SEND_MULTIPLE`；没有接收方（模拟器常见）时文件已落在
 * `filesDir/reports/`，由调用方 Toast 显示完整路径——这不算失败。
 */
internal fun exportInspectionReport(context: Context, record: InspectionRecordV2): ExportResult {
    val dir = File(context.filesDir, "reports")
    if (!dir.exists() && !dir.mkdirs()) {
        return ExportResult.Failed("无法创建导出目录")
    }
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(record.timestamp))
    val base = "inspection-${record.modelKey}-$stamp"
    val txt = File(dir, "$base.txt")
    val json = File(dir, "$base.json")
    return runCatching {
        txt.writeText(reportText(record), Charsets.UTF_8)
        json.writeText(record.toJson().toString(2), Charsets.UTF_8)
        val authority = "${context.packageName}.fileprovider"
        val uris = listOf(txt, json).map {
            FileProvider.getUriForFile(context, authority, it)
        }
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/plain"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val hasReceiver = context.packageManager
            .resolveActivity(send, PackageManager.MATCH_DEFAULT_ONLY) != null
        if (!hasReceiver) {
            ExportResult.Fallback(dir)
        } else {
            val chooser = Intent.createChooser(send, "导出验收报告")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            ExportResult.Shared(uris.size)
        }
    }.getOrElse { error ->
        if (error is ActivityNotFoundException) {
            ExportResult.Fallback(dir)
        } else {
            ExportResult.Failed(error.message ?: "导出失败")
        }
    }
}

/** 给人读的纯文本报告。 */
internal fun reportText(record: InspectionRecordV2): String = buildString {
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(record.timestamp))
    appendLine("AI 镜头验收报告")
    appendLine("机型：${record.modelName}（${record.modelSpec}）")
    appendLine("时间：$time")
    appendLine("验货员：${record.operator}")
    appendLine("记录号：${record.id}")
    appendLine()
    appendLine("结论：${record.verdict.label}")
    appendLine(record.conclusionText)
    appendLine()
    appendLine("判定依据")
    appendLine("- 磨损阈值：≥ $FLAG_THRESHOLD% 进入复查（超出的整数点记为 pt）")
    appendLine("- 拆修史：有则一票复查，与磨损高低无关")
    appendLine("- 未读分区：只要存在，结论降级为「${Verdict.INCOMPLETE.label}」")
    appendLine("- 本次摘要：${record.basisSummary.line}")
    appendLine()
    appendLine("分区明细（已检 ${record.readCount}/${record.totalRegions}）")
    record.regions.forEach { finding ->
        val state = when {
            finding.flagged -> "复查"
            finding.read -> "已检"
            else -> "未检"
        }
        val repair = if (finding.repaired) "拆修：有" else "拆修：无"
        val tolerance = "%.2f".format(finding.toleranceMm)
        appendLine("- ${finding.name}  磨损 ${finding.wear}%  公差 ±${tolerance}mm  $repair  $state")
        if (finding.flagged) {
            appendLine("    依据：${finding.basisText}〔${finding.basis.code}〕")
        }
    }
    record.wearDeltaFromPrevious?.let { delta ->
        val sign = if (delta >= 0) "+" else ""
        appendLine()
        appendLine("对比上次：已检最高磨损变化 $sign$delta%")
    }
    if (record.newFlags.isNotEmpty()) {
        appendLine("本次新增复查：${record.newFlags.joinToString("、")}")
    }
    appendLine()
    appendLine("听感映射对照表（刻意可听化：音高 = 触觉基频 ×4，偏置到人耳中频段）")
    appendLine("- 卡口螺纹  触觉 90Hz  → 听感 360Hz   共振峰 1.8k / 3.2kHz")
    appendLine("- 镜片组    触觉 320Hz → 听感 1.28kHz 共振峰 4.0k / 6.0kHz")
    appendLine("- 光圈叶片  触觉 260Hz → 听感 1.04kHz 共振峰 2.4k / 4.8kHz")
    appendLine("- 对焦马达  触觉 200Hz → 听感 800Hz   共振峰 900 / 1.6kHz + 7Hz 调幅")
    appendLine("- 防抖组件  触觉 150Hz → 听感 600Hz   共振峰 600 / 1.2kHz + 5Hz 调幅")
    appendLine()
    appendLine("说明：磨损与拆修数据为演示数据，实际验收以真机检测为准。")
}
