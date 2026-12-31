package com.zex.sevenbrowser.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BrowserDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL UNIQUE,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                visited_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_history_visited ON history(visited_at DESC)")
        db.execSQL(
            """
            CREATE TABLE shortcuts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL UNIQUE,
                sort_order INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE site_permissions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                origin TEXT NOT NULL,
                permission_type TEXT NOT NULL,
                decision TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                UNIQUE(origin, permission_type)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE saved_tabs (
                id TEXT PRIMARY KEY,
                url TEXT NOT NULL,
                title TEXT NOT NULL,
                desktop_mode INTEGER NOT NULL,
                last_active_at INTEGER NOT NULL,
                is_selected INTEGER NOT NULL
            )
            """.trimIndent()
        )
        seedDefaultShortcuts(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema version 1; migrations will be added explicitly on future increments.
    }

    private fun seedDefaultShortcuts(db: SQLiteDatabase) {
        val defaults = listOf(
            "Google" to "https://www.google.com",
            "Wikipedia" to "https://www.wikipedia.org",
            "GitHub" to "https://github.com",
            "YouTube" to "https://m.youtube.com"
        )
        defaults.forEachIndexed { index, (title, url) ->
            val values = ContentValues().apply {
                put("title", title)
                put("url", url)
                put("sort_order", index)
            }
            db.insertWithOnConflict("shortcuts", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    suspend fun getBookmarks(query: String = ""): List<BookmarkItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<BookmarkItem>()
        val db = readableDatabase
        val cursor = if (query.isBlank()) {
            db.query("bookmarks", null, null, null, null, null, "created_at DESC")
        } else {
            val like = "%${query.trim()}%"
            db.query(
                "bookmarks",
                null,
                "title LIKE ? OR url LIKE ?",
                arrayOf(like, like),
                null,
                null,
                "created_at DESC"
            )
        }
        cursor.use {
            while (it.moveToNext()) {
                items.add(
                    BookmarkItem(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        title = it.getString(it.getColumnIndexOrThrow("title")),
                        url = it.getString(it.getColumnIndexOrThrow("url")),
                        createdAt = it.getLong(it.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        items
    }

    suspend fun upsertBookmark(title: String, url: String) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("title", title.ifBlank { UrlUtils.displayHost(url) })
            put("url", url)
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            "bookmarks",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    suspend fun updateBookmark(id: Long, title: String, url: String) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("title", title.ifBlank { UrlUtils.displayHost(url) })
            put("url", url)
        }
        writableDatabase.update("bookmarks", values, "id = ?", arrayOf(id.toString()))
    }

    suspend fun deleteBookmark(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.delete("bookmarks", "id = ?", arrayOf(id.toString()))
    }

    suspend fun deleteBookmarkByUrl(url: String) = withContext(Dispatchers.IO) {
        writableDatabase.delete("bookmarks", "url = ?", arrayOf(url))
    }

    suspend fun isBookmarked(url: String): Boolean = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery(
            "SELECT 1 FROM bookmarks WHERE url = ? LIMIT 1",
            arrayOf(url)
        ).use { it.moveToFirst() }
    }

    suspend fun getHistory(query: String = "", limit: Int = 250): List<HistoryItem> =
        withContext(Dispatchers.IO) {
            val items = mutableListOf<HistoryItem>()
            val db = readableDatabase
            val cursor = if (query.isBlank()) {
                db.query("history", null, null, null, null, null, "visited_at DESC", limit.toString())
            } else {
                val like = "%${query.trim()}%"
                db.query(
                    "history",
                    null,
                    "title LIKE ? OR url LIKE ?",
                    arrayOf(like, like),
                    null,
                    null,
                    "visited_at DESC",
                    limit.toString()
                )
            }
            cursor.use {
                while (it.moveToNext()) {
                    items.add(
                        HistoryItem(
                            id = it.getLong(it.getColumnIndexOrThrow("id")),
                            title = it.getString(it.getColumnIndexOrThrow("title")),
                            url = it.getString(it.getColumnIndexOrThrow("url")),
                            visitedAt = it.getLong(it.getColumnIndexOrThrow("visited_at"))
                        )
                    )
                }
            }
            items
        }

    suspend fun getRecentDistinctSites(limit: Int = 6): List<HistoryItem> =
        withContext(Dispatchers.IO) {
            val items = mutableListOf<HistoryItem>()
            readableDatabase.rawQuery(
                """
                SELECT id, title, url, MAX(visited_at) AS visited_at
                FROM history
                GROUP BY url
                ORDER BY visited_at DESC
                LIMIT ?
                """.trimIndent(),
                arrayOf(limit.toString())
            ).use {
                while (it.moveToNext()) {
                    items.add(
                        HistoryItem(
                            id = it.getLong(it.getColumnIndexOrThrow("id")),
                            title = it.getString(it.getColumnIndexOrThrow("title")),
                            url = it.getString(it.getColumnIndexOrThrow("url")),
                            visitedAt = it.getLong(it.getColumnIndexOrThrow("visited_at"))
                        )
                    )
                }
            }
            items
        }

    suspend fun recordVisit(title: String, url: String) = withContext(Dispatchers.IO) {
        if (UrlUtils.isHome(url) || !UrlUtils.isSafeWebUrl(url)) return@withContext
        val db = writableDatabase
        val now = System.currentTimeMillis()
        // Collapse consecutive duplicates of the same URL to keep history readable.
        val lastUrl = db.rawQuery(
            "SELECT id, url FROM history ORDER BY visited_at DESC LIMIT 1",
            null
        ).use {
            if (it.moveToFirst()) it.getLong(0) to it.getString(1) else null
        }
        if (lastUrl != null && lastUrl.second == url) {
            val update = ContentValues().apply {
                put("title", title.ifBlank { UrlUtils.displayHost(url) })
                put("visited_at", now)
            }
            db.update("history", update, "id = ?", arrayOf(lastUrl.first.toString()))
        } else {
            val values = ContentValues().apply {
                put("title", title.ifBlank { UrlUtils.displayHost(url) })
                put("url", url)
                put("visited_at", now)
            }
            db.insert("history", null, values)
        }
    }

    suspend fun deleteHistoryItem(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.delete("history", "id = ?", arrayOf(id.toString()))
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        writableDatabase.delete("history", null, null)
    }

    suspend fun getShortcuts(): List<ShortcutItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<ShortcutItem>()
        readableDatabase.query("shortcuts", null, null, null, null, null, "sort_order ASC, id ASC").use {
            while (it.moveToNext()) {
                items.add(
                    ShortcutItem(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        title = it.getString(it.getColumnIndexOrThrow("title")),
                        url = it.getString(it.getColumnIndexOrThrow("url")),
                        sortOrder = it.getInt(it.getColumnIndexOrThrow("sort_order"))
                    )
                )
            }
        }
        items
    }

    suspend fun addShortcut(title: String, url: String) = withContext(Dispatchers.IO) {
        val nextOrder = readableDatabase.rawQuery(
            "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM shortcuts",
            null
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        val values = ContentValues().apply {
            put("title", title.ifBlank { UrlUtils.displayHost(url) })
            put("url", url)
            put("sort_order", nextOrder)
        }
        writableDatabase.insertWithOnConflict("shortcuts", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun deleteShortcut(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.delete("shortcuts", "id = ?", arrayOf(id.toString()))
    }

    suspend fun getSitePermissions(): List<SitePermissionItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<SitePermissionItem>()
        readableDatabase.query("site_permissions", null, null, null, null, null, "updated_at DESC").use {
            while (it.moveToNext()) {
                val decision = runCatching {
                    PermissionDecision.valueOf(it.getString(it.getColumnIndexOrThrow("decision")))
                }.getOrDefault(PermissionDecision.BLOCK)
                items.add(
                    SitePermissionItem(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        origin = it.getString(it.getColumnIndexOrThrow("origin")),
                        permissionType = it.getString(it.getColumnIndexOrThrow("permission_type")),
                        decision = decision,
                        updatedAt = it.getLong(it.getColumnIndexOrThrow("updated_at"))
                    )
                )
            }
        }
        items
    }

    suspend fun getPermissionDecision(origin: String, permissionType: String): PermissionDecision? =
        withContext(Dispatchers.IO) {
            readableDatabase.query(
                "site_permissions",
                arrayOf("decision"),
                "origin = ? AND permission_type = ?",
                arrayOf(origin, permissionType),
                null,
                null,
                null
            ).use {
                if (it.moveToFirst()) {
                    runCatching { PermissionDecision.valueOf(it.getString(0)) }.getOrNull()
                } else {
                    null
                }
            }
        }

    suspend fun setSitePermission(origin: String, permissionType: String, decision: PermissionDecision) =
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply {
                put("origin", origin)
                put("permission_type", permissionType)
                put("decision", decision.name)
                put("updated_at", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict(
                "site_permissions",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
        }

    suspend fun deleteSitePermission(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.delete("site_permissions", "id = ?", arrayOf(id.toString()))
    }

    suspend fun clearSitePermissions() = withContext(Dispatchers.IO) {
        writableDatabase.delete("site_permissions", null, null)
    }

    suspend fun saveTabs(tabs: List<BrowserTab>, selectedTabId: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("saved_tabs", null, null)
            tabs.filter { !it.isIncognito }.forEach { tab ->
                val values = ContentValues().apply {
                    put("id", tab.id)
                    put("url", tab.url)
                    put("title", tab.title)
                    put("desktop_mode", if (tab.desktopMode) 1 else 0)
                    put("last_active_at", tab.lastActiveAt)
                    put("is_selected", if (tab.id == selectedTabId) 1 else 0)
                }
                db.insert("saved_tabs", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun loadSavedTabs(): Pair<List<BrowserTab>, String?> = withContext(Dispatchers.IO) {
        val tabs = mutableListOf<BrowserTab>()
        var selectedId: String? = null
        readableDatabase.query("saved_tabs", null, null, null, null, null, "last_active_at ASC").use {
            while (it.moveToNext()) {
                val id = it.getString(it.getColumnIndexOrThrow("id"))
                val isSelected = it.getInt(it.getColumnIndexOrThrow("is_selected")) == 1
                if (isSelected) selectedId = id
                tabs.add(
                    BrowserTab(
                        id = id,
                        url = it.getString(it.getColumnIndexOrThrow("url")),
                        title = it.getString(it.getColumnIndexOrThrow("title")),
                        desktopMode = it.getInt(it.getColumnIndexOrThrow("desktop_mode")) == 1,
                        lastActiveAt = it.getLong(it.getColumnIndexOrThrow("last_active_at")),
                        isSecure = it.getString(it.getColumnIndexOrThrow("url")).startsWith("https://")
                    )
                )
            }
        }
        tabs to selectedId
    }

    suspend fun clearSavedTabs() = withContext(Dispatchers.IO) {
        writableDatabase.delete("saved_tabs", null, null)
    }

    companion object {
        private const val DB_NAME = "seven_browser.db"
        private const val DB_VERSION = 1
    }
}
