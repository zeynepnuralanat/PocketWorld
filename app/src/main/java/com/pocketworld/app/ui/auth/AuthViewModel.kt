package com.pocketworld.app.ui.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketworld.app.data.AuthRepository
import com.pocketworld.app.data.AuthResult
import com.pocketworld.app.data.model.UserEntity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    enum class Mode { LOGIN, REGISTER }

    enum class Field { DISPLAY_NAME, USERNAME, PASSWORD, PASSWORD_AGAIN }

    data class FieldError(val field: Field, val messageRes: Int)

    private val _mode = MutableStateFlow(savedState.get<String>(KEY_MODE)?.let { Mode.valueOf(it) } ?: Mode.LOGIN)
    val mode: StateFlow<Mode> = _mode.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    sealed class Event {
        data class Errors(val errors: List<FieldError>) : Event()
        data class LoggedIn(val user: UserEntity) : Event()
    }

    // Channel, so an event is not shown again after rotation
    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setMode(mode: Mode) {
        _mode.value = mode
        savedState[KEY_MODE] = mode.name
    }

    fun submit(displayName: String, username: String, password: String, passwordAgain: String) {
        if (_loading.value) return
        val errors = validate(displayName, username, password, passwordAgain)
        if (errors.isNotEmpty()) {
            _events.trySend(Event.Errors(errors))
            return
        }
        viewModelScope.launch {
            _loading.value = true
            val result = if (_mode.value == Mode.LOGIN) {
                repository.login(username, password)
            } else {
                repository.register(displayName, username, password)
            }
            _loading.value = false
            when (result) {
                is AuthResult.Success -> _events.send(Event.LoggedIn(result.user))
                is AuthResult.Error -> _events.send(Event.Errors(listOf(result.toFieldError())))
            }
        }
    }

    private fun validate(displayName: String, username: String, password: String, passwordAgain: String): List<FieldError> {
        val errors = mutableListOf<FieldError>()
        val register = _mode.value == Mode.REGISTER
        if (register && displayName.isBlank()) {
            errors += FieldError(Field.DISPLAY_NAME, com.pocketworld.app.R.string.auth_err_required)
        }
        if (username.isBlank()) {
            errors += FieldError(Field.USERNAME, com.pocketworld.app.R.string.auth_err_required)
        } else if (register && !USERNAME_REGEX.matches(username.trim())) {
            errors += FieldError(Field.USERNAME, com.pocketworld.app.R.string.auth_err_username)
        }
        if (password.isEmpty()) {
            errors += FieldError(Field.PASSWORD, com.pocketworld.app.R.string.auth_err_required)
        } else if (register && password.length < 6) {
            errors += FieldError(Field.PASSWORD, com.pocketworld.app.R.string.auth_err_password)
        }
        if (register && password != passwordAgain) {
            errors += FieldError(Field.PASSWORD_AGAIN, com.pocketworld.app.R.string.auth_err_mismatch)
        }
        return errors
    }

    private fun AuthResult.Error.toFieldError(): FieldError = when (reason) {
        AuthResult.Reason.USER_NOT_FOUND -> FieldError(Field.USERNAME, com.pocketworld.app.R.string.auth_err_not_found)
        AuthResult.Reason.WRONG_PASSWORD -> FieldError(Field.PASSWORD, com.pocketworld.app.R.string.auth_err_wrong_password)
        AuthResult.Reason.USERNAME_TAKEN -> FieldError(Field.USERNAME, com.pocketworld.app.R.string.auth_err_taken)
    }

    companion object {
        private const val KEY_MODE = "mode"
        /** 3-24 characters: letters, digits, _ and . */
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_.]{3,24}$")
    }
}
