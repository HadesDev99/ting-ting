package com.tuan.tingting.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.tuan.tingting.data.local.TransactionDao
import com.tuan.tingting.data.local.TransactionEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionRepository(
    private val dao: TransactionDao,
    private val context: Context? = null
) {

    fun observeRecent(limit: Int = 10): Flow<List<TransactionEntity>> = dao.observeRecent(limit)

    fun observeAll(): Flow<List<TransactionEntity>> = dao.observeAll()

    fun observeTodayTotal(): Flow<Long> = observeTodayStartMillis().flatMapLatest { start ->
        dao.observeTotalSince(start)
    }

    fun observeTodayCount(): Flow<Int> = observeTodayStartMillis().flatMapLatest { start ->
        dao.observeCountSince(start)
    }

    suspend fun insert(transaction: TransactionEntity): Long = dao.insert(transaction)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()

    fun observeTodayStartMillis(): Flow<Long> = callbackFlow {
        trySend(todayStartMillis())

        val appContext = context?.applicationContext ?: context
        val receiver = if (appContext != null) {
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    trySend(todayStartMillis())
                }
            }.also { br ->
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                }
                ContextCompat.registerReceiver(
                    appContext,
                    br,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
            }
        } else {
            null
        }

        val tickerJob = launch {
            while (isActive) {
                delay(60_000L)
                trySend(todayStartMillis())
            }
        }

        awaitClose {
            tickerJob.cancel()
            if (appContext != null && receiver != null) {
                try {
                    appContext.unregisterReceiver(receiver)
                } catch (_: IllegalArgumentException) {
                    // Receiver already unregistered
                }
            }
        }
    }.distinctUntilChanged()

    companion object {
        fun todayStartMillis(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun nextMidnightMillis(): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = todayStartMillis()
                add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }

        fun yesterdayRangeMillis(): Pair<Long, Long> {
            val todayStart = todayStartMillis()
            val cal = Calendar.getInstance().apply {
                timeInMillis = todayStart
                add(Calendar.DAY_OF_YEAR, -1)
            }
            return cal.timeInMillis to todayStart
        }

        fun last7DaysStartMillis(): Long {
            val todayStart = todayStartMillis()
            val cal = Calendar.getInstance().apply {
                timeInMillis = todayStart
                add(Calendar.DAY_OF_YEAR, -6)
            }
            return cal.timeInMillis
        }
    }
}
