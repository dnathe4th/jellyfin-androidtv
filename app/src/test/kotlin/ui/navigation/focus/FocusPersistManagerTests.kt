package org.jellyfin.androidtv.ui.navigation.focus

import androidx.compose.ui.focus.FocusRequester
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify

class FocusPersistManagerTests : FunSpec({
	test("restore with missing key re-enables initial focus fallback") {
		val manager = FocusPersistManager()
		val initial = mockk<FocusRequester>()
		every { initial.requestFocus() } returns true

		manager.register("home", initial, initialFocus = true)
		manager.restore("deleted-row-key")
		manager.requestInitialFocus(initial)

		verify(exactly = 1) { initial.requestFocus() }
	}

	test("requestInitialFocus safely ignores IllegalStateException from detached nodes") {
		val manager = FocusPersistManager()
		val detached = mockk<FocusRequester>()
		every { detached.requestFocus() } throws IllegalStateException("FocusRequester is not initialized")

		manager.register("home", detached, initialFocus = true)
		// Should not throw
		manager.requestInitialFocus(detached)
		manager.save() shouldBe null
	}

	test("requestRestoredFocus safely ignores IllegalStateException and restores valid key") {
		val manager = FocusPersistManager()
		val detached = mockk<FocusRequester>()
		every { detached.requestFocus() } throws IllegalStateException("Detached")

		manager.register("row-1", detached, initialFocus = false)
		manager.restore("row-1")
		// Should not throw
		manager.requestRestoredFocus("row-1", detached)
	}
})
