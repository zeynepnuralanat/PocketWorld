package com.pocketworld.app.ui.auth

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.android.material.textfield.TextInputLayout
import com.pocketworld.app.R
import com.pocketworld.app.data.SeedData
import com.pocketworld.app.databinding.FragmentAuthBinding
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.common.applySystemBarPadding
import com.pocketworld.app.ui.common.collectWhileStarted
import com.pocketworld.app.ui.common.navigateSafely
import com.pocketworld.app.ui.common.riseIn
import com.pocketworld.app.ui.common.shake

/** Login and register screen. */
class AuthFragment : Fragment(R.layout.fragment_auth) {

    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthViewModel by viewModels { AppViewModelFactory.Factory }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAuthBinding.bind(view)
        val form = binding.form

        binding.scroll.applySystemBarPadding(top = true, bottom = true, ime = true)

        // Only on first open, not after rotation
        if (savedInstanceState == null) {
            binding.brandBlock.ivLogo.riseIn(100)
            binding.brandBlock.tvWordmark.riseIn(180)
            binding.brandBlock.tvTagline.riseIn(260)
            binding.brandBlock.tvCity.riseIn(320)
            form.formCard.riseIn(380, distance = 120f)
        }

        form.modeToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.setMode(
                if (checkedId == R.id.btn_mode_register) AuthViewModel.Mode.REGISTER else AuthViewModel.Mode.LOGIN
            )
        }

        form.btnSubmit.setOnClickListener { submit() }
        form.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE && viewModel.mode.value == AuthViewModel.Mode.LOGIN) {
                submit(); true
            } else false
        }
        form.etPasswordAgain.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }

        // Fills in the demo account
        form.chipDemo.setOnClickListener {
            form.modeToggle.check(R.id.btn_mode_login)
            form.etUsername.setText(SeedData.DEMO_USERNAME)
            form.etPassword.setText(SeedData.DEMO_PASSWORD)
            form.btnSubmit.requestFocus()
        }

        listOf(form.tilDisplayName, form.tilUsername, form.tilPassword, form.tilPasswordAgain).forEach { til ->
            til.editText?.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: android.text.Editable?) { til.error = null }
            })
        }

        collectWhileStarted(viewModel.mode) { renderMode(it) }
        collectWhileStarted(viewModel.loading) { loading ->
            form.progress.isVisible = loading
            form.btnSubmit.isEnabled = !loading
            val register = viewModel.mode.value == AuthViewModel.Mode.REGISTER
            form.btnSubmit.text = if (loading) "" else getString(if (register) R.string.auth_register else R.string.auth_login)
            form.btnSubmit.icon = if (loading) null else androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.ic_arrow_forward)
        }
        collectWhileStarted(viewModel.events) { event ->
            when (event) {
                is AuthViewModel.Event.Errors -> showErrors(event.errors)
                is AuthViewModel.Event.LoggedIn -> {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.auth_welcome_toast, event.user.displayName.substringBefore(' ')),
                        Toast.LENGTH_SHORT
                    ).show()
                    navigateSafely(R.id.action_auth_to_explore)
                }
            }
        }
    }

    private var renderedMode: AuthViewModel.Mode? = null

    private fun renderMode(mode: AuthViewModel.Mode) {
        val form = binding.form
        val register = mode == AuthViewModel.Mode.REGISTER
        // No animation the first time
        if (renderedMode != null && renderedMode != mode) {
            TransitionManager.beginDelayedTransition(form.formContainer, AutoTransition().setDuration(260))
        }
        renderedMode = mode
        form.modeToggle.check(if (register) R.id.btn_mode_register else R.id.btn_mode_login)
        form.tilDisplayName.isVisible = register
        form.tilPasswordAgain.isVisible = register
        form.tvFormTitle.setText(if (register) R.string.auth_create_account else R.string.auth_welcome_back)
        form.tvFormSubtitle.setText(if (register) R.string.auth_register_sub else R.string.auth_login_sub)
        form.btnSubmit.setText(if (register) R.string.auth_register else R.string.auth_login)
        form.etPassword.imeOptions = if (register) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE
        form.chipDemo.isVisible = !register
        listOf(form.tilDisplayName, form.tilUsername, form.tilPassword, form.tilPasswordAgain).forEach { it.error = null }
    }

    private fun submit() {
        val form = binding.form
        viewModel.submit(
            displayName = form.etDisplayName.text?.toString().orEmpty(),
            username = form.etUsername.text?.toString().orEmpty(),
            password = form.etPassword.text?.toString().orEmpty(),
            passwordAgain = form.etPasswordAgain.text?.toString().orEmpty()
        )
    }

    private fun showErrors(errors: List<AuthViewModel.FieldError>) {
        val form = binding.form
        errors.forEach { e ->
            val til: TextInputLayout = when (e.field) {
                AuthViewModel.Field.DISPLAY_NAME -> form.tilDisplayName
                AuthViewModel.Field.USERNAME -> form.tilUsername
                AuthViewModel.Field.PASSWORD -> form.tilPassword
                AuthViewModel.Field.PASSWORD_AGAIN -> form.tilPasswordAgain
            }
            til.error = getString(e.messageRes)
        }
        form.formCard.shake()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
