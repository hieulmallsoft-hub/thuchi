package com.sothuchi.app.data

import android.content.Context
import com.sothuchi.app.domain.RateTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Daily exchange rates from open.er-api.com (free, no account). Kept on the phone, so converting works offline with the
 * last rates read; they are refreshed when older than half a day. Nothing about the person is sent: it is a plain GET.
 */
class RateStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("rates", Context.MODE_PRIVATE)
    private val _table = MutableStateFlow(sp.getString("table", null)?.let(RateTable::fromJson))
    val table: StateFlow<RateTable?> = _table

    /** Reads fresh rates when the saved ones are missing or old. Returns false only if there are none at all afterwards. */
    suspend fun refresh(force: Boolean = false): Boolean {
        val cur = _table.value
        if (!force && cur != null && System.currentTimeMillis() - cur.fetchedAt < MAX_AGE) return true
        val fresh = withContext(Dispatchers.IO) { runCatching { download() }.getOrNull() }
        if (fresh != null) {
            sp.edit().putString("table", fresh.toJson()).apply()
            _table.value = fresh
        }
        return _table.value != null
    }

    private fun download(): RateTable? {
        val c = URL("https://open.er-api.com/v6/latest/USD").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000; c.readTimeout = 8000
            if (c.responseCode != 200) return null
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            if (o.optString("result") != "success") return null
            val r = o.getJSONObject("rates")
            val map = r.keys().asSequence().associateWith { r.getDouble(it) }.filterValues { it > 0 }
            return if (map.size > 20) RateTable(map, System.currentTimeMillis()) else null
        } finally { c.disconnect() }
    }

    private companion object { const val MAX_AGE = 12L * 60 * 60 * 1000 }
}
