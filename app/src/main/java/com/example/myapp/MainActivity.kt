package com.example.myapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.myapp.databinding.ActivityMainBinding
import com.google.android.material.tabs.TabLayoutMediator

/** Main four-destination shell; existing features remain in their grouped secondary destinations. */
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    private data class Destination(val title: String, val icon: Int)
    private val destinations = listOf(
        Destination("Run", R.drawable.ic_nav_run),
        Destination("Builder", R.drawable.ic_nav_builder),
        Destination("Assets", R.drawable.ic_nav_assets),
        Destination("More", R.drawable.ic_nav_more)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.hide()
        EdgeToEdge.apply(this, binding.root)

        binding.pager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount() = destinations.size
            override fun createFragment(position: Int): Fragment = when (position) {
                0 -> RunFragment()
                1 -> BuilderHubFragment()
                2 -> AssetsHubFragment()
                else -> MoreHubFragment()
            }
        }
        binding.pager.offscreenPageLimit = 1
        TabLayoutMediator(binding.tabs, binding.pager) { tab, position ->
            tab.text = destinations[position].title
            tab.setIcon(destinations[position].icon)
            tab.contentDescription = destinations[position].title
        }.attach()

    }
}
