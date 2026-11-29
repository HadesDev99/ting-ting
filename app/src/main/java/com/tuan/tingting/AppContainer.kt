package com.tuan.tingting

import android.content.Context
import com.tuan.tingting.data.AppRuleRepository
import com.tuan.tingting.data.TransactionRepository
import com.tuan.tingting.data.local.AppDatabase
import com.tuan.tingting.data.preferences.SettingsRepository
import com.tuan.tingting.parser.NotificationDeduplicator
import com.tuan.tingting.parser.TransferParserEngine
import com.tuan.tingting.speech.SpeechQueueManager

class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.create(context)
    val transactionRepository: TransactionRepository = TransactionRepository(database.transactionDao(), context)
    val appRuleRepository: AppRuleRepository = AppRuleRepository(database.appRuleDao())
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val parserEngine: TransferParserEngine = TransferParserEngine()
    val deduplicator: NotificationDeduplicator = NotificationDeduplicator()
    val speechQueueManager: SpeechQueueManager = SpeechQueueManager(context)
}
