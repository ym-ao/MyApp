package com.example.myapp

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.myapp.databinding.FragmentHubBinding
import com.google.android.material.tabs.TabLayoutMediator

/** A compact secondary-navigation shell that groups existing destinations without changing them. */
abstract class HubFragment : Fragment() {
    protected abstract val title: String
    protected abstract val subtitle: String
    protected abstract val pageTitles: List<String>
    protected abstract fun page(position: Int): Fragment

    private var _binding: FragmentHubBinding? = null
    protected val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHubBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.hubTitle.text = title
        binding.hubSubtitle.text = subtitle
        binding.hubTabs.visibility = if (pageTitles.size > 1) View.VISIBLE else View.GONE
        binding.hubPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount() = pageTitles.size
            override fun createFragment(position: Int) = page(position)
        }
        TabLayoutMediator(binding.hubTabs, binding.hubPager) { tab, position ->
            tab.text = pageTitles[position]
        }.attach()
    }

    override fun onDestroyView() {
        binding.hubPager.adapter = null
        _binding = null
        super.onDestroyView()
    }
}

class BuilderHubFragment : HubFragment() {
    override val title = "Automation builder"
    override val subtitle = "Compose sequences, tune behavior and build reusable logic."
    override val pageTitles = listOf("Steps", "Loadouts", "Values & functions")
    override fun page(position: Int): Fragment = when (position) {
        0 -> ClicksFragment()
        1 -> LoadoutFragment()
        else -> LogicFragment()
    }
}

class AssetsHubFragment : HubFragment() {
    override val title = "Assets & resources"
    override val subtitle = "Manage board profiles, click points, OCR and tile references."
    override val pageTitles = listOf("Tile library", "Grid & click points")
    override fun page(position: Int): Fragment = if (position == 0) LibraryFragment() else SetupFragment()
}

class MoreHubFragment : HubFragment() {
    override val title = "More tools"
    override val subtitle = "Inspect the automation engine and its supporting components."
    override val pageTitles = listOf("Code reference")
    override fun page(position: Int): Fragment = CodeFragment()
}
