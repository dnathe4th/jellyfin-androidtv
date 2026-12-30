package org.jellyfin.androidtv.auth.repository

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.toList
import org.jellyfin.androidtv.auth.model.AuthenticatedState
import org.jellyfin.androidtv.auth.model.AuthenticatingState
import org.jellyfin.androidtv.auth.model.AutomaticAuthenticateMethod
import org.jellyfin.androidtv.auth.model.PublicUser
import org.jellyfin.androidtv.auth.model.RequireSignInState
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.auth.model.ServerUnavailableState
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.Response
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.api.operations.UserApi
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.AuthenticationResult
import org.jellyfin.sdk.model.api.UserDto
import java.util.UUID

class AuthenticationRepositoryTests : FunSpec({
	beforeSpec {
		mockkStatic("org.jellyfin.sdk.api.client.extensions.UserApiExtensionsKt")
		mockkStatic("org.jellyfin.sdk.api.client.extensions.ApiClientExtensionsKt")
	}

	afterSpec {
		unmockkStatic("org.jellyfin.sdk.api.client.extensions.UserApiExtensionsKt")
		unmockkStatic("org.jellyfin.sdk.api.client.extensions.ApiClientExtensionsKt")
	}

	fun createFixture(alwaysAuthenticate: Boolean): Triple<AuthenticationRepositoryImpl, UserApi, Pair<Server, PublicUser>> {
		val serverId = UUID.randomUUID()
		val userId = UUID.randomUUID()
		val server = Server(
			id = serverId,
			name = "BEAST",
			address = "http://192.168.7.195:8096",
			version = "10.10.0",
			setupCompleted = true,
		)
		val user = PublicUser(
			id = userId,
			serverId = serverId,
			name = "Kids",
			accessToken = null,
			imageTag = null,
		)

		val userApi = mockk<UserApi>(relaxed = true)
		val transientApi = mockk<ApiClient>(relaxed = true)
		every { transientApi.userApi } returns userApi
		val jellyfin = mockk<Jellyfin>(relaxed = true) {
			every { options } returns mockk(relaxed = true)
			every { createApi(any(), any(), any(), any(), any()) } returns transientApi
		}
		val sessionRepository = mockk<SessionRepository>(relaxed = true) {
			coEvery { switchCurrentSession(serverId, userId) } returns true
		}
		val authStore = mockk<AuthenticationStore>(relaxed = true) {
			every { getUser(serverId, userId) } returns null
			every { getServer(serverId) } returns null
		}
		val userApiClient = mockk<ApiClient>(relaxed = true)
		val authPrefs = mockk<AuthenticationPreferences> {
			every { this@mockk[AuthenticationPreferences.alwaysAuthenticate] } returns alwaysAuthenticate
		}
		val deviceInfo = DeviceInfo(id = "test-device", name = "Living Room TV")

		val repo = AuthenticationRepositoryImpl(
			jellyfin = jellyfin,
			sessionRepository = sessionRepository,
			authenticationStore = authStore,
			userApiClient = userApiClient,
			authenticationPreferences = authPrefs,
			defaultDeviceInfo = deviceInfo,
		)
		return Triple(repo, userApi, server to user)
	}

	test("passwordless user signs in directly even when alwaysAuthenticate is enabled") {
		val (repo, userApi, target) = createFixture(alwaysAuthenticate = true)
		val (server, user) = target

		val userDto = mockk<UserDto>(relaxed = true) {
			every { id } returns user.id
			every { name } returns "Kids"
			every { primaryImageTag } returns null
		}
		val authResult = mockk<AuthenticationResult>(relaxed = true) {
			every { accessToken } returns "kids-token"
			every { this@mockk.user } returns userDto
		}
		coEvery { userApi.authenticateUserByName("Kids", "") } returns Response(authResult, 200, emptyMap())

		val states = repo.authenticate(server, AutomaticAuthenticateMethod(user)).toList()
		states shouldBe listOf(AuthenticatingState, AuthenticatedState)
	}

	test("password-protected user falls back to RequireSignInState on HTTP 401") {
		val (repo, userApi, target) = createFixture(alwaysAuthenticate = true)
		val (server, user) = target
		val dad = user.copy(name = "Dad")

		coEvery { userApi.authenticateUserByName("Dad", "") } throws InvalidStatusException(401)

		val states = repo.authenticate(server, AutomaticAuthenticateMethod(dad)).toList()
		states shouldBe listOf(AuthenticatingState, RequireSignInState)
	}

	test("passwordless user without cached token signs in directly when alwaysAuthenticate is disabled") {
		val (repo, userApi, target) = createFixture(alwaysAuthenticate = false)
		val (server, user) = target

		val userDto = mockk<UserDto>(relaxed = true) {
			every { id } returns user.id
			every { name } returns "Kids"
			every { primaryImageTag } returns null
		}
		val authResult = mockk<AuthenticationResult>(relaxed = true) {
			every { accessToken } returns "kids-token"
			every { this@mockk.user } returns userDto
		}
		coEvery { userApi.authenticateUserByName("Kids", "") } returns Response(authResult, 200, emptyMap())

		val states = repo.authenticate(server, AutomaticAuthenticateMethod(user)).toList()
		states shouldBe listOf(AuthenticatingState, AuthenticatedState)
	}

	test("timeout during passwordless login attempt emits ServerUnavailableState") {
		val (repo, userApi, target) = createFixture(alwaysAuthenticate = true)
		val (server, user) = target

		coEvery { userApi.authenticateUserByName("Kids", "") } throws TimeoutException("timed out")

		val states = repo.authenticate(server, AutomaticAuthenticateMethod(user)).toList()
		states shouldBe listOf(AuthenticatingState, ServerUnavailableState)
	}
})
