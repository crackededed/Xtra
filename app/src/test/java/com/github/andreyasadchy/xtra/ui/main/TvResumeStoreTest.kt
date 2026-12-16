package com.github.andreyasadchy.xtra.ui.main

import android.app.Application
import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.github.andreyasadchy.xtra.util.C
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(application = Application::class, sdk = [28])
class TvResumeStoreTest {
    private val accounts = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("resumeAccount", Context.MODE_PRIVATE)
    private val store = TvResumeStore(accounts)

    @Test fun `account change invalidates pointer without Activity even if same video is reopened`() {
        TvResumeStore.watchAccount(accounts)
        accounts.edit().putString(C.USER_ID, "11").apply()
        store.save("11", 77L, 120, 123L, eligible = true)
        assertEquals(77L, store.current()?.videoId)
        accounts.edit().putString(C.USER_ID, "22").apply()
        assertFalse(accounts.contains(TvResumeStore.KEY))
        store.save("22", 77L, 120, 879L, eligible = false)
        store.save("11", 77L, 120, 123L, eligible = true)
        assertNull(store.current())
        accounts.edit().putString(C.USER_ID, "11").apply()
        assertNull(store.current())
    }

    @Test fun `single local guest slot ignores explicit starts and clears on completion and deletion`() {
        store.save(store.owner, 77L, 120, 123L, eligible = true)
        store.save(store.owner, 99L, 120, 789L, eligible = false)
        assertEquals(77L, store.current()?.videoId)
        store.save(store.owner, 44L, 120, 789L, eligible = true)
        assertEquals(44L, store.current()?.videoId)
        store.save(store.owner, 44L, 120, 120_000L, eligible = true)
        assertNull(store.current())
        store.save(store.owner, 77L, 120, 123L, eligible = true)
        store.clear()
        assertNull(store.current())
    }
}
