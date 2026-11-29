package com.tuan.tingting.data

import com.tuan.tingting.data.local.AppRuleDao
import com.tuan.tingting.data.local.AppRuleEntity
import com.tuan.tingting.parser.AppNotificationRule
import com.tuan.tingting.parser.BankProfile
import com.tuan.tingting.parser.KnownBanks
import com.tuan.tingting.parser.NotificationMode
import com.tuan.tingting.parser.parseKeywordCsv
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AppRuleRepository(private val dao: AppRuleDao) {

    private val mutex = Mutex()

    fun observeRules(): Flow<List<AppNotificationRule>> = dao.observeAll().map { entities ->
        mergeWithDefaults(entities).values.toList()
    }

    fun observeRulesByPackage(): Flow<Map<String, AppNotificationRule>> = dao.observeAll().map { entities ->
        mergeWithDefaults(entities)
    }

    suspend fun saveRule(rule: AppNotificationRule) {
        mutex.withLock {
            dao.upsert(AppRuleEntity.fromDomain(rule))
        }
    }

    suspend fun toggleRuleEnabled(rule: AppNotificationRule, enabled: Boolean) {
        mutex.withLock {
            dao.upsert(AppRuleEntity.fromDomain(rule.copy(isEnabled = enabled)))
        }
    }

    suspend fun saveBankProfileEnabled(profile: BankProfile, enabled: Boolean) {
        mutex.withLock {
            val currentMap = mergeWithDefaults(dao.getAllOnce())
            val updated = profile.packageNames.map { pkg ->
                val existing = currentMap[pkg] ?: defaultRuleForProfile(profile, pkg)
                AppRuleEntity.fromDomain(existing.copy(isEnabled = enabled))
            }
            dao.upsertAll(updated)
        }
    }

    suspend fun saveBankProfileRule(
        profile: BankProfile,
        isEnabled: Boolean,
        mode: NotificationMode,
        includeCsv: String,
        excludeCsv: String,
        playChime: Boolean,
        readContent: Boolean
    ) {
        val includeList = parseKeywordCsv(includeCsv)
        val excludeList = parseKeywordCsv(excludeCsv)
        val entities = profile.packageNames.map { pkg ->
            AppRuleEntity.fromDomain(
                AppNotificationRule(
                    packageName = pkg,
                    appName = profile.displayName,
                    isEnabled = isEnabled,
                    mode = mode,
                    includeKeywords = includeList,
                    excludeKeywords = excludeList,
                    playChime = playChime,
                    readContent = readContent,
                    isCustomApp = false
                )
            )
        }
        mutex.withLock {
            dao.upsertAll(entities)
        }
    }

    suspend fun enablePackages(packageNames: Collection<String>) {
        if (packageNames.isEmpty()) return
        val expandedPackages = packageNames
            .flatMap { pkg -> KnownBanks.findByPackage(pkg)?.packageNames ?: listOf(pkg) }
            .distinct()
        mutex.withLock {
            val currentMap = mergeWithDefaults(dao.getAllOnce())
            val entities = expandedPackages.mapNotNull { pkg ->
                val existing = currentMap[pkg] ?: return@mapNotNull null
                AppRuleEntity.fromDomain(existing.copy(isEnabled = true))
            }
            if (entities.isNotEmpty()) {
                dao.upsertAll(entities)
            }
        }
    }

    suspend fun deleteCustomRule(packageName: String) {
        mutex.withLock {
            dao.deleteByPackage(packageName)
        }
    }

    suspend fun disableAll() {
        mutex.withLock {
            val currentMap = mergeWithDefaults(dao.getAllOnce())
            val disabled = currentMap.values.map {
                AppRuleEntity.fromDomain(it.copy(isEnabled = false))
            }
            if (disabled.isNotEmpty()) {
                dao.upsertAll(disabled)
            }
        }
    }

    private fun mergeWithDefaults(entities: List<AppRuleEntity>): Map<String, AppNotificationRule> {
        val result = LinkedHashMap<String, AppNotificationRule>()
        for (profile in KnownBanks.all) {
            for (pkg in profile.packageNames) {
                result[pkg] = defaultRuleForProfile(profile, pkg)
            }
        }
        for (entity in entities) {
            result[entity.packageName] = entity.toDomain()
        }
        return result
    }

    private fun defaultRuleForProfile(profile: BankProfile, packageName: String): AppNotificationRule {
        return AppNotificationRule(
            packageName = packageName,
            appName = profile.displayName,
            isEnabled = profile.enabledByDefault,
            mode = NotificationMode.INCOMING_TRANSFER,
            isCustomApp = false
        )
    }
}
