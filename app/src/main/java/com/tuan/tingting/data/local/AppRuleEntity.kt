package com.tuan.tingting.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tuan.tingting.parser.AppNotificationRule
import com.tuan.tingting.parser.NotificationMode
import com.tuan.tingting.parser.parseKeywordCsv

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val isEnabled: Boolean,
    val modeName: String,
    val includeKeywordsCsv: String,
    val excludeKeywordsCsv: String,
    val playChime: Boolean,
    val readContent: Boolean,
    val isCustomApp: Boolean
) {
    fun toDomain(): AppNotificationRule {
        return AppNotificationRule(
            packageName = packageName,
            appName = appName,
            isEnabled = isEnabled,
            mode = NotificationMode.fromName(modeName),
            includeKeywords = parseKeywordCsv(includeKeywordsCsv),
            excludeKeywords = parseKeywordCsv(excludeKeywordsCsv),
            playChime = playChime,
            readContent = readContent,
            isCustomApp = isCustomApp
        )
    }

    companion object {
        fun fromDomain(rule: AppNotificationRule): AppRuleEntity {
            return AppRuleEntity(
                packageName = rule.packageName,
                appName = rule.appName,
                isEnabled = rule.isEnabled,
                modeName = rule.mode.name,
                includeKeywordsCsv = rule.includeKeywords.joinToString(", "),
                excludeKeywordsCsv = rule.excludeKeywords.joinToString(", "),
                playChime = rule.playChime,
                readContent = rule.readContent,
                isCustomApp = rule.isCustomApp
            )
        }
    }
}
