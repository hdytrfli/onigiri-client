package dev.hdytrfli.onigiri.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** One persisted SWR query payload. The key is the stable query identity, not a SQL key. */
@Entity(tableName = "query_cache")
data class QueryCacheEntity(
    @PrimaryKey val cacheKey: String,
    /**
     * Kept for schema compatibility, but new entries store their payload in
     * [QueryCacheChunkEntity]. A single row holding the whole payload can exceed the CursorWindow
     * limit for large libraries, which throws SQLiteBlobTooBigException on read.
     */
    val payload: String,
    val updatedAt: Long,
)

/**
 * A slice of a query payload. Each row stays far below the CursorWindow limit, so even very large
 * library payloads can be read back reliably.
 */
@Entity(tableName = "query_cache_chunks", primaryKeys = ["cacheKey", "chunkIndex"])
data class QueryCacheChunkEntity(
    val cacheKey: String,
    val chunkIndex: Int,
    val chunk: String,
)

/** Metadata for a cached query; reading it never pulls the payload into the CursorWindow. */
data class QueryCacheMeta(
    val cacheKey: String,
    val updatedAt: Long,
)
