package com.github.andreyasadchy.xtra.ui.main

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.github.andreyasadchy.xtra.db.AppDatabase
import com.github.andreyasadchy.xtra.model.VideoPosition
import com.github.andreyasadchy.xtra.ui.player.videoSourceStartPosition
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
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val accounts = context.getSharedPreferences("resumeAccount", Context.MODE_PRIVATE)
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

    @Test fun `late shared Room save for same video cannot change next account launch seed`() {
        TvResumeStore.watchAccount(accounts)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val positions = database.videoPositions()
            // Account A's service captures its value but has not written to Room yet.
            accounts.edit().putString(C.USER_ID, "11").apply()
            store.save("11", 77L, 120, 45_000L, eligible = true)
            val lateA = VideoPosition(77L, 45_000L)

            accounts.edit().putString(C.USER_ID, "22").apply()
            store.save("22", 77L, 120, 7_000L, eligible = true)
            positions.insert(VideoPosition(77L, 7_000L))
            val selected = requireNotNull(store.current())
            positions.insert(lateA)
            store.save("11", 77L, 120, 45_000L, eligible = true)

            assertEquals(45_000L, positions.getById(77L)?.position)
            assertEquals(selected, store.current())
            // The same resolver used immediately before the TV backend receives its position.
            val seed = store.automaticPosition(selected.owner, "77", 120)
            assertEquals(7_000L, seed)
            assertEquals(7_000L, videoSourceStartPosition(seed, true,
                { positions.getById(77L)!!.position }, { 0L }))
            assertNull(store.automaticPosition("11", "77", 120))
            assertNull(store.automaticPosition(selected.owner, "78", 120))
            assertNull(store.automaticPosition(selected.owner, "77", 7))
            store.clear()
            assertNull(store.automaticPosition(selected.owner, "77", 120))
        } finally {
            database.close()
        }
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
