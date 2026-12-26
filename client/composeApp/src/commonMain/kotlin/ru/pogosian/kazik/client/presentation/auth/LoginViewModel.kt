package ru.pogosian.kazik.client.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.pogosian.kazik.client.business.Validation
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.services.AuthService
import ru.pogosian.kazik.client.business.tr

data class LoginState(
    val registration: Boolean,
    val username: String,
    val email: String,
    val password: String,
    val usernameError: String?,
    val emailError: String?,
    val passwordError: String?,
    val error: String?,
    val notice: String?,
    val busy: Boolean,
)

private val EMPTY_FORM = LoginState(
    registration = false,
    username = "",
    email = "",
    password = "",
    usernameError = null,
    emailError = null,
    passwordError = null,
    error = null,
    notice = null,
    busy = false,
)

class LoginViewModel(private val authService: AuthService) : ViewModel() {
    private val mutable = MutableStateFlow(EMPTY_FORM)
    val state: StateFlow<LoginState> = mutable

    fun username(value: String) = mutable.update { it.copy(username = value, usernameError = null) }

    fun email(value: String) = mutable.update { it.copy(email = value, emailError = null) }

    fun password(value: String) = mutable.update { it.copy(password = value, passwordError = null) }

    fun toggleMode() = mutable.update {
        it.copy(registration = !it.registration, usernameError = null, emailError = null, passwordError = null, error = null, notice = null)
    }

    fun submit() {
        val form = mutable.value
        if (form.busy) return
        val checked = form.copy(
            usernameError = if (form.registration) {
                Validation.username(
                    form.username,
                )
            } else {
                Validation.required(form.username, tr("имя пользователя", "a username"))
            },
            emailError = if (form.registration) Validation.email(form.email) else null,
            passwordError = if (form.registration) Validation.password(form.password) else Validation.required(form.password, tr("пароль", "a password")),
            error = null,
            notice = null,
        )
        mutable.value = checked
        if (listOf(checked.usernameError, checked.emailError, checked.passwordError).any { it != null }) return

        mutable.update { it.copy(busy = true) }
        viewModelScope.launch {
            if (!form.registration || register(form)) login(form)
        }
    }

    private suspend fun register(form: LoginState): Boolean = try {
        authService.register(form.username, form.email, form.password)
        true
    } catch (e: ApiException) {
        val hint = if (e.outcomeUnknown) {
            tr(
                " Аккаунт мог создаться — попробуйте войти с этими данными.",
                " The account may have been created — try logging in.",
            )
        } else {
            ""
        }
        mutable.update { it.copy(busy = false, error = e.userMessage + hint) }
        false
    }

    private suspend fun login(form: LoginState) = try {
        authService.login(form.username, form.password)
        mutable.value = EMPTY_FORM
    } catch (e: ApiException) {
        val notice = if (form.registration) tr("Аккаунт создан. Нажмите «Войти».", "Account created. Tap “Log in”.") else null
        mutable.update { it.copy(busy = false, registration = false, notice = notice, error = e.userMessage) }
    }
}
