package org.jellyfin.androidtv.ui.startup.fragment

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PinPadTests : FunSpec({
	test("appendPinDigit appends up to PIN_LENGTH and ignores overflow") {
		var pin = ""
		pin = appendPinDigit(pin, "1")
		pin = appendPinDigit(pin, "2")
		pin = appendPinDigit(pin, "3")
		pin = appendPinDigit(pin, "4")
		pin shouldBe "1234"
		appendPinDigit(pin, "5") shouldBe "1234"
	}

	test("removeLastPinDigit drops one digit safely even when empty") {
		removeLastPinDigit("1234") shouldBe "123"
		removeLastPinDigit("1") shouldBe ""
		removeLastPinDigit("") shouldBe ""
	}
})
