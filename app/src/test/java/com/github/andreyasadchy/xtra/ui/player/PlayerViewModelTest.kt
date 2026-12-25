package com.github.andreyasadchy.xtra.ui.player

 import com.github.andreyasadchy.xtra.repository.BookmarksRepository
 import com.github.andreyasadchy.xtra.repository.GraphQLRepository
 import com.github.andreyasadchy.xtra.repository.HelixRepository
 import com.github.andreyasadchy.xtra.repository.LocalFollowChannelRepository
 import com.github.andreyasadchy.xtra.repository.NotificationUsersRepository
 import com.github.andreyasadchy.xtra.repository.OfflineRepository
 import com.github.andreyasadchy.xtra.repository.PlayerRepository
 import com.github.andreyasadchy.xtra.repository.ShownNotificationsRepository
 import com.github.andreyasadchy.xtra.repository.TranslateAllMessagesUsersRepository
 import kotlinx.coroutines.Dispatchers
 import kotlinx.coroutines.ExperimentalCoroutinesApi
 import kotlinx.coroutines.test.StandardTestDispatcher
 import kotlinx.coroutines.test.advanceUntilIdle
 import kotlinx.coroutines.test.resetMain
 import kotlinx.coroutines.test.runTest
 import kotlinx.coroutines.test.setMain
 import okhttp3.OkHttpClient
 import org.junit.After
 import org.junit.Assert.*
 import org.junit.Before
 import org.junit.Test
 import com.github.andreyasadchy.xtra.util.C
 import org.mockito.kotlin.any
 import org.mockito.kotlin.anyOrNull
 import org.mockito.kotlin.mock
 import org.mockito.kotlin.wheneverBlocking
 import java.util.concurrent.ExecutorService
 
 @OptIn(ExperimentalCoroutinesApi::class)
 class PlayerViewModelTest {
 
     private val testDispatcher = StandardTestDispatcher()
     private lateinit var graphQLRepository: GraphQLRepository
     private lateinit var helixRepository: HelixRepository
     private lateinit var localFollowsChannel: LocalFollowChannelRepository
     private lateinit var shownNotificationsRepository: ShownNotificationsRepository
     private lateinit var notificationUsersRepository: NotificationUsersRepository
     private lateinit var translateAllMessagesUsersRepository: TranslateAllMessagesUsersRepository
     private lateinit var okHttpClient: OkHttpClient
     private lateinit var playerRepository: PlayerRepository
     private lateinit var bookmarksRepository: BookmarksRepository
     private lateinit var offlineRepository: OfflineRepository
     private lateinit var cronetExecutor: ExecutorService
     private lateinit var viewModel: PlayerViewModel
 
     @Before
     fun setup() {
         Dispatchers.setMain(testDispatcher)
         graphQLRepository = mock()
         helixRepository = mock()
         localFollowsChannel = mock()
         shownNotificationsRepository = mock()
         notificationUsersRepository = mock()
         translateAllMessagesUsersRepository = mock()
         okHttpClient = mock()
         playerRepository = mock()
         bookmarksRepository = mock()
         offlineRepository = mock()
         cronetExecutor = mock()
         
         viewModel = PlayerViewModel(
             graphQLRepository = graphQLRepository,
             helixRepository = helixRepository,
             localFollowsChannel = localFollowsChannel,
             shownNotificationsRepository = shownNotificationsRepository,
             notificationUsersRepository = notificationUsersRepository,
             translateAllMessagesUsersRepository = translateAllMessagesUsersRepository,
             httpEngine = null,
             cronetEngine = null,
             cronetExecutor = cronetExecutor,
             okHttpClient = okHttpClient,
             playerRepository = playerRepository,
             bookmarksRepository = bookmarksRepository,
             offlineRepository = offlineRepository
         )
     }
 
     @After
     fun tearDown() {
         Dispatchers.resetMain()
     }
 
     @Test
     fun `a created clip keeps the title the viewer asked for`() = runTest(testDispatcher) {
         wheneverBlocking { helixRepository.createClip(anyOrNull(), any(), any(), anyOrNull(), anyOrNull()) }
             .thenReturn(202 to """{"data":[{"id":"clip-id","edit_url":""}]}""")
         wheneverBlocking { helixRepository.clipExists(anyOrNull(), any(), any()) }.thenReturn(true)
         viewModel.createClip("OkHttp", mapOf(C.HEADER_TOKEN to "Bearer token"), "channel", ClipRequest("Big play", 30f), { null }, {})
         advanceUntilIdle()
         assertEquals(ClipCreationResult.Created("clip-id", null, "Big play"), viewModel.clipCreation.value)
     }
 }
