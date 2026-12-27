package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Arushi", appName)

    val hiConfig = android.content.res.Configuration(context.resources.configuration).apply {
      setLocale(java.util.Locale.forLanguageTag("hi-IN"))
    }
    val hiContext = context.createConfigurationContext(hiConfig)
    assertEquals("अरुशी", hiContext.getString(R.string.app_name))
  }
}
