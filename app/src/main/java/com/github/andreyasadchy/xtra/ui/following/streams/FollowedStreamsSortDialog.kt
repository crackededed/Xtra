package com.github.andreyasadchy.xtra.ui.following.streams

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.DialogFollowedStreamsSortBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class FollowedStreamsSortDialog : BottomSheetDialogFragment() {

    interface OnFilter {
        fun onSortSelected(sort: String, saveDefault: Boolean)
    }

    companion object {
        const val SORT_VIEWERS = "viewers"
        const val SORT_WATCHED = "watched"

        private const val SORT = "sort"

        fun newInstance(sort: String) = FollowedStreamsSortDialog().apply {
            arguments = bundleOf(SORT to sort)
        }
    }

    private var _binding: DialogFollowedStreamsSortBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogFollowedStreamsSortBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val behavior = BottomSheetBehavior.from(view.parent as View)
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        with(binding) {
            sort.check(if (requireArguments().getString(SORT) == SORT_WATCHED) R.id.most_watched else R.id.viewers_high)
            saveDefault.setOnClickListener { select(saveDefault = true) }
            apply.setOnClickListener { select(saveDefault = false) }
        }
    }

    private fun select(saveDefault: Boolean) {
        val sort = if (binding.sort.checkedRadioButtonId == R.id.most_watched) SORT_WATCHED else SORT_VIEWERS
        (parentFragment as OnFilter).onSortSelected(sort, saveDefault)
        dismiss()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
