// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.FileSystemException
import java.nio.file.NoSuchFileException
import kotlin.test.Test
import kotlin.test.assertEquals

class StorageProblemTest {
    private fun check(problem: StorageProblem, message: String, error: IOException) {
        assertEquals(message, StorageProblem.message(error))
        assertEquals(problem, StorageProblem.of(error))
    }

    @Test fun `the words of Android and Java are understood`() {
        check(StorageProblem.FULL, "No space left on device", IOException("write failed: ENOSPC (No space left on device)"))
        check(StorageProblem.FULL, "No space left on device", IOException("No space left on device"))
        check(StorageProblem.FULL, "No space left on device", FileSystemException("/a/09182.json", null, "No space left on device"))
        check(StorageProblem.DENIED, "Permission denied", FileNotFoundException("/a/09182.json: open failed: EACCES (Permission denied)"))
        check(StorageProblem.DENIED, "Permission denied", FileNotFoundException("/a/09182.json (Permission denied)"))
        check(StorageProblem.DENIED, "Permission denied", AccessDeniedException("/a/09182.json"))
        check(StorageProblem.DEVICE, "I/O error", IOException("read failed: EIO (I/O error)"))
        check(StorageProblem.DEVICE, "Read-only file system", FileSystemException("/a", null, "Read-only file system"))
        check(StorageProblem.OTHER, "Too many open files", IOException("open failed: EMFILE (Too many open files)"))
    }

    @Test fun `a path is never shown`() {
        check(StorageProblem.OTHER, "NoSuchFileException", NoSuchFileException("/a/09182.json"))
        check(StorageProblem.OTHER, "IOException", IOException("/a/09182.json"))
        check(StorageProblem.OTHER, "IOException", IOException())
    }
}
