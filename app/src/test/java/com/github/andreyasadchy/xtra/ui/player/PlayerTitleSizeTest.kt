package com.github.andreyasadchy.xtra.ui.player

import android.app.Application
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.FragmentPlayerBinding
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(application = Application::class, sdk = [28], qualifiers = "mdpi")
class PlayerTitleSizeTest {

    private fun title(fontScale: Float): TextView {
        val app = RuntimeEnvironment.getApplication()
        val scaled = app.createConfigurationContext(Configuration(app.resources.configuration).apply { this.fontScale = fontScale })
        val context = ContextThemeWrapper(scaled, R.style.BaseDarkTheme)
        return FragmentPlayerBinding.inflate(LayoutInflater.from(context)).playerControls.title
    }

    private fun limits(title: TextView) =
        TextViewCompat.getAutoSizeMinTextSize(title) to TextViewCompat.getAutoSizeMaxTextSize(title)

    private fun sizes(fontScale: Float) = limits(title(fontScale).apply { keepPlayerTitleReadable() })

    @Test fun `a long title stays readable at the normal font size`() = assertEquals(11 to 15, sizes(1f))

    @Test fun `a small font keeps the readable limit`() = assertEquals(11 to 13, sizes(0.85f))

    @Test fun `a very small font keeps the limits the layout set`() {
        // 11dp would be as large as 15sp here, which Android rejects as a range.
        val title = title(0.7f)
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(title, 5, 10, 1, TypedValue.COMPLEX_UNIT_PX)
        title.keepPlayerTitleReadable()
        assertEquals(5 to 10, limits(title))
    }

    @Test fun `a large font never gets a smaller title than it had`() = assertEquals(14 to 30, sizes(2f))
}
