package com.hdg.simplepipe.core.backup.sql

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement

/** Runs [sql] and maps every row with [map]. */
internal inline fun <T> SQLiteConnection.query(
    sql: String,
    map: (SQLiteStatement) -> T,
): List<T> =
    prepare(sql).use { statement ->
        buildList { while (statement.step()) add(map(statement)) }
    }

/** Runs a statement with positional arguments (`?`), binding `null`, numbers, booleans and strings. */
internal fun SQLiteConnection.execute(
    sql: String,
    vararg args: Any?,
) {
    prepare(sql).use { statement ->
        args.forEachIndexed { index, value ->
            val position = index + 1
            when (value) {
                null -> statement.bindNull(position)
                is Long -> statement.bindLong(position, value)
                is Int -> statement.bindLong(position, value.toLong())
                is Boolean -> statement.bindLong(position, if (value) 1L else 0L)
                is String -> statement.bindText(position, value)
                else -> error("Unsupported argument type: ${value::class}")
            }
        }
        statement.step()
    }
}

/** Runs [block] in an immediate transaction, rolling back if it throws. */
internal inline fun <T> SQLiteConnection.transaction(block: () -> T): T {
    execute("BEGIN IMMEDIATE TRANSACTION")
    return try {
        block().also { execute("COMMIT TRANSACTION") }
    } catch (throwable: Throwable) {
        execute("ROLLBACK TRANSACTION")
        throw throwable
    }
}

internal fun SQLiteConnection.userVersion(): Int = query("PRAGMA user_version") { it.getLong(0).toInt() }.single()

internal fun SQLiteStatement.longOrNull(column: Int): Long? = if (isNull(column)) null else getLong(column)

internal fun SQLiteStatement.textOrNull(column: Int): String? = if (isNull(column)) null else getText(column)
