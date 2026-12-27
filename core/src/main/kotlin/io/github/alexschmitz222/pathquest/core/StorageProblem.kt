// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.FileSystemException

/** Why the storage did not do what was asked. DEVICE: the storage itself is at fault. */
enum class StorageProblem {
    FULL, DENIED, DEVICE, OTHER;

    companion object {
        // Java hands on the words of the system only, which are never translated; its number of the error is lost.
        private val WORDS = mapOf(
            FULL to listOf("No space left on device", "Quota exceeded", "Disk quota exceeded"),
            DENIED to listOf("Permission denied", "Operation not permitted"),
            DEVICE to listOf("I/O error", "Input/output error", "Read-only file system", "Structure needs cleaning"),
        )
        private val LAST_BRACKETS = Regex("""\(([^()]+)\)\s*$""")

        fun of(error: IOException): StorageProblem {
            val message = message(error)
            return WORDS.entries.firstOrNull { (_, words) -> words.any { it.equals(message, ignoreCase = true) } }?.key ?: OTHER
        }

        /** The words of the system, such as "Permission denied". Never the path: the names of the files tell about places. */
        fun message(error: IOException): String {
            val text = when (error) {
                is AccessDeniedException -> "Permission denied"
                is FileSystemException -> error.reason
                // "/folder/file: open failed: EACCES (Permission denied)"
                else -> error.message?.let { LAST_BRACKETS.find(it)?.groupValues?.get(1) ?: it }
            }
            return text?.takeIf { it.isNotBlank() && '/' !in it.replace("I/O", "").replace("Input/output", "") } ?: error.javaClass.simpleName
        }
    }
}
