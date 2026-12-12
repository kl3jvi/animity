package com.kl3jvi.animity.ui.activities.intro

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.kl3jvi.animity.databinding.IntroItem1Binding

/** Onboarding pages: only the key art swipes; [IntroActivity] shows each page's copy. */
class IntroPagerAdapter : ListAdapter<IntroItem, IntroPagerAdapter.PageHolder>(DIFF) {
    class PageHolder(val binding: IntroItem1Binding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ) = PageHolder(IntroItem1Binding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(
        holder: PageHolder,
        position: Int,
    ) {
        holder.binding.art.load(getItem(position).image) { crossfade(true) }
    }

    private companion object {
        val DIFF =
            object : DiffUtil.ItemCallback<IntroItem>() {
                override fun areItemsTheSame(
                    oldItem: IntroItem,
                    newItem: IntroItem,
                ) = oldItem.title == newItem.title

                override fun areContentsTheSame(
                    oldItem: IntroItem,
                    newItem: IntroItem,
                ) = oldItem == newItem
            }
    }
}
