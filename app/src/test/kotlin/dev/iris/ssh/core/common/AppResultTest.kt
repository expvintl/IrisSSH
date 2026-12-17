package dev.iris.ssh.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppResultTest {
    @Test
    fun `map transforms success value`() {
        val result: AppResult<Int> = AppResult.Success(2)
        assertEquals(AppResult.Success(4), result.map { it * 2 })
    }

    @Test
    fun `map keeps failure unchanged`() {
        val failure: AppResult<Int> = AppResult.Failure(AppError.Authentication(attempts = 3))
        assertEquals(failure, failure.map { it * 2 })
        assertNull(failure.getOrNull())
    }
}

