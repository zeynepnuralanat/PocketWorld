package com.pocketworld.app.ui.detail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.pocketworld.app.R
import com.pocketworld.app.databinding.SheetAddReviewBinding
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.common.collectWhileStarted
import com.pocketworld.app.ui.common.pop
import com.pocketworld.app.ui.common.shake

/**
 * Bottom sheet for writing a review.
 * Uses the ViewModel of the detail screen, so the review list there updates by itself.
 */
class AddReviewSheet : BottomSheetDialogFragment() {

    private var _binding: SheetAddReviewBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PlaceDetailViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = { AppViewModelFactory.Factory }
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetAddReviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }

        collectWhileStarted(viewModel.summary) { binding.tvPlace.text = it?.place?.name.orEmpty() }
        val words = resources.getStringArray(R.array.rating_words)
        binding.tvRatingWord.text = words[binding.ratingInput.rating.toInt()]

        binding.ratingInput.setOnRatingBarChangeListener { _, rating, fromUser ->
            binding.tvRatingWord.text = words[rating.toInt().coerceIn(0, 5)]
            if (fromUser) binding.tvRatingWord.pop()
        }

        binding.btnSubmit.setOnClickListener {
            val rating = binding.ratingInput.rating.toInt()
            val comment = binding.etComment.text?.toString().orEmpty().trim()
            if (rating == 0) {
                binding.tvRatingWord.text = getString(R.string.review_need_rating)
                binding.ratingInput.shake()
            } else {
                binding.btnSubmit.isEnabled = false // so a double tap doesn't add it twice
                viewModel.addReview(rating, comment)
                parentFragmentManager.setFragmentResult(RESULT_KEY, Bundle())
                dismiss()
            }
        }
        binding.etComment.setOnFocusChangeListener { _, _ -> binding.tilComment.error = null }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "add_review"
        const val RESULT_KEY = "review_added"
    }
}
