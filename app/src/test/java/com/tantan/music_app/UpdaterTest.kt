package com.tantan.music_app

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdaterTest {
    @Test
    fun onlyNewerVersionIsOffered() {
        fun see(end: String) = newerVersion("https://github.com/a/b/releases$end", "1.9")
        assertEquals(listOf(null, null, null, null), listOf("", "/tag/v1.8", "/tag/v1.9", "/tag/v1.9.0").map(::see))
        assertEquals(listOf("1.9.1", "1.10", "2.0"), listOf("/tag/v1.9.1", "/tag/v1.10", "/tag/v2.0").map(::see))
    }
}
