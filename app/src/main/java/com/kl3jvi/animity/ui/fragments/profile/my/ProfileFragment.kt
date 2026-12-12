package com.kl3jvi.animity.ui.fragments.profile.my

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.kl3jvi.animity.R
import com.kl3jvi.animity.databinding.FragmentProfileBinding
import com.kl3jvi.animity.ui.fragments.base.AnimityFragment
import com.kl3jvi.animity.utils.Constants.Companion.showSnack
import com.kl3jvi.animity.utils.UiResult
import com.kl3jvi.animity.utils.collect
import com.kl3jvi.animity.utils.epoxy.setupBottomNavScrollListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.ExperimentalCoroutinesApi

@ExperimentalCoroutinesApi
@AndroidEntryPoint
class ProfileFragment : AnimityFragment(R.layout.fragment_profile) {
    private val viewModel: ProfileViewModel by viewModels()
    private var binding: FragmentProfileBinding? = null

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        val views = FragmentProfileBinding.bind(view)
        binding = views

        views.profileToolbar.attachToProfileList(views.profileRv, views.toolbarTitle)
        views.profileToolbar.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.action_airing_schedule -> findNavController().navigate(R.id.scheduleFragment)
                R.id.action_settings -> findNavController().navigate(R.id.open_settings_fragment)
            }
            true
        }
        getProfileData()
    }

    private fun getProfileData() {
        collect(viewModel.profileData) { userData ->
            binding?.profileRv
                ?.setupBottomNavScrollListener(listener)
                ?.withModels {
                    when (userData) {
                        is UiResult.Error -> {
                            Toast.makeText(
                                requireContext(),
                                userData.throwable.localizedMessage ?: "",
                                Toast.LENGTH_LONG,
                            ).show()
                            showLoading(false)
                        }

                        UiResult.Loading -> showLoading(true)

                        is UiResult.Success -> {
                            showLoading(false)
                            binding?.toolbarTitle?.text = userData.data.userData.name
                            buildProfile(
                                profileType = ProfileType.ME,
                                userData = userData.data,
                            )
                        }
                    }
                }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    override fun showLoading(show: Boolean) {
        binding?.loading?.isVisible = show
        binding?.profileRv?.isVisible = !show
    }

    override fun handleError(e: Throwable) = showSnack(binding?.root, e.message)
}
