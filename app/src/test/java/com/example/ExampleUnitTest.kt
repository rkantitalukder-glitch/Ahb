package com.example

import com.example.engine.BotAutomationEngine
import com.example.model.AppConfig
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun inboxDealPreset_isIncludedInDefaultPresets() {
    val presets = AppConfig.defaultRatePresets()
    val inbox = presets.firstOrNull { it.id == AppConfig.DEFAULT_PRESET_INBOXDEAL_IG_ID }
    assertNotNull(inbox)
    assertEquals("🍪 Instagram Cookies", inbox!!.taskButton)
    assertFalse(inbox.requiresTwoFa)
  }

  @Test
  fun botParsers_handleInboxDealAndTakslyFormats() {
    val inboxOverview = """
      📸 Instagram Cookies
      প্রতি valid অ্যাকাউন্ট ৳5.0
      বাকি লিমিট: ২০২৫ / ২০৯০১
      কীভাবে জমা দিতে চান?
    """.trimIndent()
    assertEquals(2025, BotAutomationEngine.parseRemainingSlots(inboxOverview))

    val inboxCreds = """
      👤 Username: hamid_ahmed1453
      🔐 Password: &5p5Hny#n1w0
      Create an account with the username and password above.
    """.trimIndent()
    val inboxTask = BotAutomationEngine.parseTaskPayload(inboxCreds)
    assertNotNull(inboxTask)
    assertEquals("", inboxTask!!.firstName)
    assertEquals("hamid_ahmed1453", inboxTask.username)

    val takslyCreds = """
      First name: Sachin Chaudhari
      Login: sachinchau2hari852m
      Password: 02i30Dz7f5qx
    """.trimIndent()
    val takslyTask = BotAutomationEngine.parseTaskPayload(takslyCreds)
    assertNotNull(takslyTask)
    assertEquals("Sachin Chaudhari", takslyTask!!.firstName)
    assertEquals("sachinchau2hari852m", takslyTask.username)
  }
}
