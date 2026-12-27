package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.device.DailyPlanTimeFormatter
import com.example.device.DailyReminderParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DailyReminderTest {

    @Test
    fun formatTime12HourHandlesBoundaryTimes() {
        assertEquals("12:05 AM", DailyPlanTimeFormatter.formatTime12Hour(0, 5))
        assertEquals("7:00 AM", DailyPlanTimeFormatter.formatTime12Hour(7, 0))
        assertEquals("12:30 PM", DailyPlanTimeFormatter.formatTime12Hour(12, 30))
        assertEquals("6:45 PM", DailyPlanTimeFormatter.formatTime12Hour(18, 45))
        assertEquals("11:59 PM", DailyPlanTimeFormatter.formatTime12Hour(23, 59))
    }

    @Test
    fun nextTriggerMillisSchedulesTodayIfFutureElseTomorrow() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val futureMs = DailyPlanTimeFormatter.nextTriggerMillis(15, 30, base.timeInMillis)
        val futureCal = Calendar.getInstance().apply { timeInMillis = futureMs }
        assertEquals(10, futureCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(15, futureCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, futureCal.get(Calendar.MINUTE))

        val pastMs = DailyPlanTimeFormatter.nextTriggerMillis(8, 15, base.timeInMillis)
        val pastCal = Calendar.getInstance().apply { timeInMillis = pastMs }
        assertEquals(11, pastCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, pastCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, pastCal.get(Calendar.MINUTE))
    }

    @Test
    fun parseAddReminderSupportsEnglishAndHindi() {
        val enWater = DailyReminderParser.parseAddReminder("Remind me to drink water at 10:30 AM")
        assertNotNull(enWater)
        assertEquals(10, enWater!!.hour)
        assertEquals(30, enWater.minute)
        assertTrue(enWater.title.lowercase(Locale.ROOT).contains("drink water"))
        assertFalse(enWater.repeatDaily)

        val enDaily = DailyReminderParser.parseAddReminder("Add to my daily plan workout at 6 PM")
        assertNotNull(enDaily)
        assertEquals(18, enDaily!!.hour)
        assertEquals(0, enDaily.minute)
        assertTrue(enDaily.title.lowercase(Locale.ROOT).contains("workout"))
        assertTrue(enDaily.repeatDaily)

        val hiYoga = DailyReminderParser.parseAddReminder("सुबह 7 बजे योग का रिमाइंडर लगाओ")
        assertNotNull(hiYoga)
        assertEquals(7, hiYoga!!.hour)
        assertEquals(0, hiYoga.minute)
        assertTrue(hiYoga.title.contains("योग"))

        val hiWalk = DailyReminderParser.parseAddReminder("शाम 6:30 बजे वॉक का रिमाइंडर सेट करो")
        assertNotNull(hiWalk)
        assertEquals(18, hiWalk!!.hour)
        assertEquals(30, hiWalk.minute)
        assertTrue(hiWalk.title.contains("वॉक"))

        assertNull(DailyReminderParser.parseAddReminder("What is the weather today"))
    }

    @Test
    fun isShowPlanQueryMatchesEnglishAndHindi() {
        assertTrue(DailyReminderParser.isShowPlanQuery("Show my daily plan"))
        assertTrue(DailyReminderParser.isShowPlanQuery("what's my daily plan?"))
        assertTrue(DailyReminderParser.isShowPlanQuery("आज का प्लान दिखाओ"))
        assertTrue(DailyReminderParser.isShowPlanQuery("मेरे रिमाइंडर बताओ"))
        assertFalse(DailyReminderParser.isShowPlanQuery("Turn on flashlight"))
    }

    @Test
    fun dailyPlanStringsExistInEnglishAndHindi() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val hiConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi-IN"))
        }
        val hiContext = baseContext.createConfigurationContext(hiConfig)
        val ids = listOf(
            R.string.routines_tab_routines,
            R.string.routines_tab_daily_plan,
            R.string.daily_plan_add_btn,
            R.string.daily_plan_reset_day_btn,
            R.string.daily_plan_ai_plan_btn,
            R.string.daily_plan_voice_tip,
            R.string.daily_plan_notif_channel_name,
        )
        ids.forEach { resId ->
            assertTrue("EN blank for $resId", baseContext.getString(resId).isNotBlank())
            assertTrue("HI blank for $resId", hiContext.getString(resId).isNotBlank())
        }
    }
}
