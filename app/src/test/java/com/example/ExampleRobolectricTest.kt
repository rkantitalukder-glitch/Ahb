package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.metrics.MetricBucketA
import com.example.core.sync.RemoteGateTransport
import com.example.core.sync.SyncShardB
import com.example.core.telemetry.HwIdentityNode
import com.example.core.telemetry.NodePathC
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    assertEquals("Ojantha Nexus", appName)
  }

  @Test
  fun `permanent hwid is deterministic and caches only device identity`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val first = HwIdentityNode.getPermanentHwid(context)
    val second = HwIdentityNode.getPermanentHwid(context)

    assertEquals(first, second)
    assertTrue(first.matches(Regex("^NX-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}$")))

    val prefs = context.getSharedPreferences("nexus_hw_meta", Context.MODE_PRIVATE)
    assertEquals(first, prefs.getString("hw_fp_identity", null))
    assertFalse(prefs.contains("isApproved"))
    assertFalse(prefs.contains("license_approved"))
  }

  @Test
  fun `split xor nodes reconstruct expected endpoints dynamically`() {
    assertEquals("https://", MetricBucketA.scheme())
    assertEquals("api.github.com", MetricBucketA.apiHost())
    assertEquals("raw.githubusercontent.com", MetricBucketA.rawHost())
    assertEquals("rkantitalukder-glitch", SyncShardB.ownerSegment())
    assertEquals("-ojantha-nexus-license", SyncShardB.repoSegment())
    assertEquals("main", SyncShardB.branchSegment())

    assertEquals(
      "https://api.github.com/repos/rkantitalukder-glitch/-ojantha-nexus-license/contents/Userkey.txt?ref=main",
      NodePathC.buildApiUserkeyUrl()
    )
    assertEquals(
      "https://api.github.com/repos/rkantitalukder-glitch/-ojantha-nexus-license/contents/Update.json?ref=main",
      NodePathC.buildApiUpdateUrl()
    )
    assertEquals(
      "https://raw.githubusercontent.com/rkantitalukder-glitch/-ojantha-nexus-license/main/Userkey.txt?t=123456",
      NodePathC.buildRawUserkeyUrl(123456L)
    )
    assertEquals(
      "https://raw.githubusercontent.com/rkantitalukder-glitch/-ojantha-nexus-license/main/Update.json?t=123456",
      NodePathC.buildRawUpdateUrl(123456L)
    )
    assertEquals("https://t.me/rsmarketin", NodePathC.resolveTelegramChannelUrl())
  }

  @Test
  fun `license list matching ignores comments and rejects partial matches`() {
    val registry = """
      # Header comment
      NX-AAAA-BBBB-CCCC-DDDD # Buyer 1
      nx-1111-2222-3333-4444
      
    """.trimIndent()

    assertTrue(RemoteGateTransport.isHwidApproved(registry, "NX-AAAA-BBBB-CCCC-DDDD"))
    assertTrue(RemoteGateTransport.isHwidApproved(registry, "NX-1111-2222-3333-4444"))
    assertFalse(RemoteGateTransport.isHwidApproved(registry, "NX-AAAA-BBBB-CCCC"))
    assertFalse(RemoteGateTransport.isHwidApproved(registry, "Buyer 1"))
    assertFalse(RemoteGateTransport.isHwidApproved("", "NX-AAAA-BBBB-CCCC-DDDD"))
  }

  @Test
  fun `github contents base64 decode and update manifest parsing work cleanly`() {
    val rawFileText = "NX-9999-8888-7777-6666\n"
    val b64 = android.util.Base64.encodeToString(rawFileText.toByteArray(Charsets.UTF_8), android.util.Base64.DEFAULT)
    val apiPayload = JSONObject().put("content", b64).toString()

    assertEquals(rawFileText, RemoteGateTransport.decodeGithubContentsJson(apiPayload))

    val updateJson = JSONObject().apply {
      put("updateEnabled", true)
      put("version", "2.1")
      put("title", "New Release")
      put("message", "Download the latest build from Telegram.")
      put("forceJoinTelegram", true)
      put("updatedAt", "2026-12-13")
    }
    val meta = RemoteGateTransport.parseUpdateJsonObject(updateJson, NodePathC.resolveTelegramChannelUrl())
    assertTrue(meta.updateEnabled)
    assertEquals("2.1", meta.version)
    assertEquals("New Release", meta.title)
    assertEquals("https://t.me/rsmarketin", meta.telegramChannelUrl)
    assertTrue(meta.forceJoinTelegram)
    assertEquals("2026-12-13", meta.updatedAt)
  }

  @Test
  fun `runtime lease vault and backend xor paths enforce fail-closed behavior`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("/api/v1/gate/verify", NodePathC.resolveGateVerifyPath())
    assertEquals("X-App-Client-Key", NodePathC.resolveGateClientHeader())

    com.example.core.crypto.RuntimeLeaseVault.revokeLease()
    assertFalse(com.example.core.crypto.RuntimeLeaseVault.verifyLease(context))

    val hwid = HwIdentityNode.getPermanentHwid(context)
    com.example.core.crypto.RuntimeLeaseVault.grantLease(context, hwid)
    // In Robolectric default test APK, signing certs are absent so verifyLease fails closed cleanly
    assertFalse(com.example.core.crypto.RuntimeLeaseVault.verifyLease(context))
    com.example.core.crypto.RuntimeLeaseVault.revokeLease()
  }
}
