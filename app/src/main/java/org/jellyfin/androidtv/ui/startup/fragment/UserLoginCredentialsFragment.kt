package org.jellyfin.androidtv.ui.startup.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.ApiClientErrorLoginState
import org.jellyfin.androidtv.auth.model.AuthenticatedState
import org.jellyfin.androidtv.auth.model.AuthenticatingState
import org.jellyfin.androidtv.auth.model.LoginState
import org.jellyfin.androidtv.auth.model.RequireSignInState
import org.jellyfin.androidtv.auth.model.ServerUnavailableState
import org.jellyfin.androidtv.auth.model.ServerVersionNotSupported
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.databinding.FragmentUserLoginCredentialsBinding
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.startup.UserLoginViewModel
import org.koin.androidx.viewmodel.ext.android.activityViewModel

internal const val PIN_LENGTH = 4

internal fun appendPinDigit(current: String, digit: String, maxLength: Int = PIN_LENGTH): String =
	if (current.length < maxLength) current + digit else current

internal fun removeLastPinDigit(current: String): String =
	if (current.isNotEmpty()) current.dropLast(1) else current

class UserLoginCredentialsFragment : Fragment() {
	private val userLoginViewModel: UserLoginViewModel by activityViewModel()
	private var _binding: FragmentUserLoginCredentialsBinding? = null
	private val binding get() = _binding!!

	private var usePinPadMode = false

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?
	): View {
		_binding = FragmentUserLoginCredentialsBinding.inflate(inflater, container, false)

		val forcedUsername = userLoginViewModel.forcedUsername
		usePinPadMode = forcedUsername != null

		with(binding.username) {
			if (forcedUsername != null) {
				isFocusable = false
				isEnabled = false
				setText(forcedUsername)
			}
		}

		with(binding.password) {
			setOnEditorActionListener { _, actionId, _ ->
				when (actionId) {
					EditorInfo.IME_ACTION_DONE -> {
						loginWithCredentials()
						true
					}

					else -> false
				}
			}
		}

		with(binding.confirm) {
			setOnClickListener { loginWithCredentials() }
		}

		applyModeVisibility()

		binding.pinPad.setContent {
			JellyfinTheme {
				val loginState by userLoginViewModel.loginState.collectAsState()
				if (usePinPadMode && forcedUsername != null) {
					PinPadLogin(
						username = forcedUsername,
						loginState = loginState,
						onSubmitPin = { pin ->
							userLoginViewModel.login(forcedUsername, pin)
						},
						onUseKeyboard = {
							usePinPadMode = false
							applyModeVisibility()
							binding.password.requestFocus()
						},
					)
				}
			}
		}

		return binding.root
	}

	private fun applyModeVisibility() {
		val showKeyboard = !usePinPadMode
		binding.usernameLabel.isVisible = showKeyboard
		binding.username.isVisible = showKeyboard
		binding.passwordLabel.isVisible = showKeyboard
		binding.password.isVisible = showKeyboard
		binding.confirm.isVisible = showKeyboard
		binding.error.isVisible = showKeyboard
		binding.pinPad.isVisible = usePinPadMode
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)

		if (!usePinPadMode) {
			if (binding.username.isFocusable) binding.username.requestFocus()
			else binding.password.requestFocus()
		}

		lifecycleScope.launch {
			viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
				userLoginViewModel.loginState.onEach { state ->
					when (state) {
						is ServerVersionNotSupported -> binding.error.setText(
							getString(
								R.string.server_issue_outdated_version,
								state.server.version,
								ServerRepository.recommendedServerVersion.toString()
							)
						)

						AuthenticatingState -> binding.error.setText(R.string.login_authenticating)
						RequireSignInState -> binding.error.setText(R.string.login_invalid_credentials)
						ServerUnavailableState,
						is ApiClientErrorLoginState -> binding.error.setText(R.string.login_server_unavailable)
						AuthenticatedState -> Unit
						null -> Unit
					}
				}.launchIn(this)
			}
		}
	}

	override fun onDestroyView() {
		super.onDestroyView()

		_binding = null
	}

	private fun loginWithCredentials() {
		when {
			binding.username.text.isNotBlank() -> lifecycleScope.launch {
				userLoginViewModel.login(
					binding.username.text.toString(),
					binding.password.text.toString()
				)
			}

			else -> binding.error.setText(R.string.login_username_field_empty)
		}
	}
}

@Composable
private fun PinPadLogin(
	username: String,
	loginState: LoginState?,
	onSubmitPin: (String) -> Unit,
	onUseKeyboard: () -> Unit,
) {
	var pin by remember { mutableStateOf("") }
	val centerFocus = remember { FocusRequester() }

	LaunchedEffect(Unit) {
		runCatching { centerFocus.requestFocus() }
	}

	LaunchedEffect(loginState) {
		if (loginState is RequireSignInState || loginState is ApiClientErrorLoginState) {
			pin = ""
			runCatching { centerFocus.requestFocus() }
		}
	}

	val statusText = when (loginState) {
		AuthenticatingState -> "Signing in…"
		RequireSignInState, is ApiClientErrorLoginState -> "Incorrect PIN — try again"
		ServerUnavailableState -> "Server unavailable"
		else -> "Enter 4-digit PIN for $username"
	}

	fun enterDigit(digit: String) {
		if (loginState is AuthenticatingState) return
		val next = appendPinDigit(pin, digit)
		pin = next
		if (next.length == PIN_LENGTH) {
			onSubmitPin(next)
		}
	}

	Column(
		verticalArrangement = Arrangement.spacedBy(10.dp),
		horizontalAlignment = Alignment.Start,
	) {
		Text(
			text = statusText,
			fontSize = 16.sp,
			fontWeight = FontWeight.Medium,
			color = if (loginState is RequireSignInState || loginState is ApiClientErrorLoginState) {
				Color(0xFFFF8A80)
			} else {
				Color(0xFFF6E7C1)
			},
		)

		Row(
			horizontalArrangement = Arrangement.spacedBy(14.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			repeat(PIN_LENGTH) { idx ->
				val filled = idx < pin.length
				Box(
					modifier = Modifier
						.size(18.dp)
						.clip(CircleShape)
						.background(if (filled) Color(0xFFF6C453) else Color.Transparent)
						.border(2.dp, Color(0xFFF6C453), CircleShape)
				)
			}
		}

		Spacer(Modifier.height(4.dp))

		val digitRows = listOf(
			listOf("1", "2", "3"),
			listOf("4", "5", "6"),
			listOf("7", "8", "9"),
		)

		digitRows.forEach { row ->
			Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
				row.forEach { digit ->
					Button(
						onClick = { enterDigit(digit) },
						modifier = Modifier
							.width(72.dp)
							.then(if (digit == "5") Modifier.focusRequester(centerFocus) else Modifier),
					) {
						Text(digit, fontSize = 18.sp, fontWeight = FontWeight.Bold)
					}
				}
			}
		}

		Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			Button(
				onClick = { pin = removeLastPinDigit(pin) },
				modifier = Modifier.width(72.dp),
			) {
				Text("⌫", fontSize = 18.sp)
			}
			Button(
				onClick = { enterDigit("0") },
				modifier = Modifier.width(72.dp),
			) {
				Text("0", fontSize = 18.sp, fontWeight = FontWeight.Bold)
			}
			Button(
				onClick = { if (pin.isNotEmpty()) onSubmitPin(pin) },
				modifier = Modifier.width(72.dp),
			) {
				Text("✓", fontSize = 18.sp, fontWeight = FontWeight.Bold)
			}
		}

		Spacer(Modifier.height(4.dp))

		Button(onClick = onUseKeyboard) {
			Text("Use full keyboard", fontSize = 13.sp)
		}
	}
}
