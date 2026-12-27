package com.example
import com.example.ui.screens.AdBlocker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
class AdBlockerTest{
 @Test fun blocksAdHosts(){assertTrue(AdBlocker.isBlocked("https://ads.doubleclick.net/x"));assertTrue(AdBlocker.isBlocked("https://popads.net/pop"))}
 @Test fun allowsVideoHosts(){assertFalse(AdBlocker.isBlocked("https://example.com/live"))}
}
