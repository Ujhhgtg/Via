package dev.ujhhgtg.via.data

import android.content.Context
import dev.ujhhgtg.via.data.db.ViaDatabase
import java.io.Closeable

/**
 * Lightweight handle backed by the process-wide [ViaDatabase] Room singleton.
 * [close] is a no-op so scoped `.use { }` callers never shut down the shared Room pool.
 */
class BrowserDatabase(context: Context) : Closeable {
    internal val room: ViaDatabase = ViaDatabase.get(context)

    override fun close() = Unit

    companion object {
        @Volatile
        private var shared: BrowserDatabase? = null

        fun shared(context: Context): BrowserDatabase = shared ?: synchronized(this) {
            shared ?: BrowserDatabase(context.applicationContext).also { shared = it }
        }
    }
}
