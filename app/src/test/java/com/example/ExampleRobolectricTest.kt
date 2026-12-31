package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `game engine initializes cleanly and spawns enemies`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = com.example.game.GameEngine(context)
    assertTrue("Expected enemies to spawn during init", engine.targets.isNotEmpty())
    engine.startGame()
    assertTrue("Expected player grounded after startGame", engine.isGrounded)
    engine.triggerJump()
    assertTrue("Expected player airborne after triggerJump", !engine.isGrounded)
  }
}
