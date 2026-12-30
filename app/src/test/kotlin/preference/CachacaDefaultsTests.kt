package org.jellyfin.androidtv.preference

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.constant.GridDirection
import org.jellyfin.androidtv.constant.HomeSectionType
import org.jellyfin.androidtv.constant.PosterSize
import org.jellyfin.androidtv.preference.constant.StillWatchingBehavior
import org.jellyfin.androidtv.preference.constant.UserSelectBehavior

class CachacaDefaultsTests : FunSpec({
	test("LibraryPreferences defaults to full-width vertical grid with large posters") {
		LibraryPreferences.posterSize.defaultValue shouldBe PosterSize.LARGE
		LibraryPreferences.gridDirection.defaultValue shouldBe GridDirection.VERTICAL
	}

	test("AuthenticationPreferences defaults to alwaysAuthenticate with manual profile selection") {
		AuthenticationPreferences.alwaysAuthenticate.defaultValue shouldBe true
		AuthenticationPreferences.autoLoginUserBehavior.defaultValue shouldBe UserSelectBehavior.DISABLED
	}

	test("UserPreferences defaults are tuned for local home-projector family viewing") {
		UserPreferences.maxBitrate.defaultValue shouldBe "120"
		UserPreferences.resumeSubtractDuration.defaultValue shouldBe "5"
		UserPreferences.cinemaModeEnabled.defaultValue shouldBe false
		UserPreferences.stillWatchingBehavior.defaultValue shouldBe StillWatchingBehavior.DEFAULT
		UserPreferences.subtitlesTextSize.defaultValue shouldBe 28f
		UserPreferences.subtitlesTextWeight.defaultValue shouldBe 700
	}

	test("UserSettingPreferences default home sections exclude Live TV, audio, and book clutter") {
		val defaults = listOf(
			UserSettingPreferences.homesection0.defaultValue,
			UserSettingPreferences.homesection1.defaultValue,
			UserSettingPreferences.homesection2.defaultValue,
			UserSettingPreferences.homesection3.defaultValue,
			UserSettingPreferences.homesection4.defaultValue,
			UserSettingPreferences.homesection5.defaultValue,
			UserSettingPreferences.homesection6.defaultValue,
		)
		defaults shouldBe listOf(
			HomeSectionType.LIBRARY_TILES_SMALL,
			HomeSectionType.RESUME,
			HomeSectionType.NEXT_UP,
			HomeSectionType.LATEST_MEDIA,
			HomeSectionType.NONE,
			HomeSectionType.NONE,
			HomeSectionType.NONE,
		)
	}
})
