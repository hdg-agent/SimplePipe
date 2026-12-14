package com.hdg.simplepipe.core.backup

/** A backup that SimplePipe cannot read. The message is for logs, not for users. */
sealed class BackupException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** The file is not a NewPipe backup: no `newpipe.db` entry, or not a database. */
    class NotANewPipeBackup(
        message: String,
        cause: Throwable? = null,
    ) : BackupException(message, cause)

    /** The backup comes from a NewPipe version newer than SimplePipe understands. */
    class UnsupportedNewPipeVersion(
        val version: Int,
    ) : BackupException("Unsupported NewPipe database version $version")

    /** The subscriptions file is not valid NewPipe JSON. */
    class InvalidSubscriptionsFile(
        cause: Throwable,
    ) : BackupException("Invalid NewPipe subscriptions file", cause)
}
