package com.example.myapp

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.myapp.databinding.ActivityMainBinding

/** Main navigation: common tasks stay one tap away; advanced tools live under More. */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var selectedDestination: Int = R.id.nav_home
    private var morePage: String? = null
    private var changingSelection = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        selectedDestination = savedInstanceState?.getInt(KEY_DESTINATION) ?: R.id.nav_home
        morePage = savedInstanceState?.getString(KEY_MORE_PAGE)

        binding.bottomNav.setOnItemSelectedListener { item ->
            if (!changingSelection) {
                selectedDestination = item.itemId
                morePage = null
                showRoot(item.itemId)
            }
            true
        }

        binding.toolbar.setNavigationOnClickListener {
            if (morePage != null) showMore()
        }

        changingSelection = true
        binding.bottomNav.selectedItemId = selectedDestination
        changingSelection = false

        if (morePage != null && selectedDestination == R.id.nav_more) {
            showMorePage(morePage!!)
        } else {
            showRoot(selectedDestination)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    morePage != null -> showMore()
                    selectedDestination != R.id.nav_home -> selectDestination(R.id.nav_home)
                    else -> finish()
                }
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(KEY_DESTINATION, selectedDestination)
        outState.putString(KEY_MORE_PAGE, morePage)
        super.onSaveInstanceState(outState)
    }

    fun openSetup() = selectDestination(R.id.nav_setup)

    fun openMorePage(page: String) {
        selectedDestination = R.id.nav_more
        changingSelection = true
        binding.bottomNav.selectedItemId = R.id.nav_more
        changingSelection = false
        showMorePage(page)
    }

    private fun selectDestination(id: Int) {
        changingSelection = true
        binding.bottomNav.selectedItemId = id
        changingSelection = false
        selectedDestination = id
        morePage = null
        showRoot(id)
    }

    private fun showRoot(id: Int) {
        val (fragment, title, subtitle) = when (id) {
            R.id.nav_builder -> Triple(ClicksFragment(), "Builder", "Create and manage automation steps")
            R.id.nav_setup -> Triple(SetupFragment(), "Setup", "Calibrate your screen and saved points")
            R.id.nav_library -> Triple(LibraryFragment(), "Library", "Review and organize recognized tiles")
            R.id.nav_more -> Triple(MoreFragment(), "More tools", "Loadouts, logic and developer tools")
            else -> Triple(RunFragment(), "MyApp", "Your automation workspace")
        }
        binding.toolbar.title = title
        binding.toolbar.subtitle = subtitle
        binding.toolbar.navigationIcon = null
        supportFragmentManager.beginTransaction()
            .replace(R.id.contentContainer, fragment)
            .commit()
    }

    private fun showMore() {
        morePage = null
        binding.toolbar.title = "More tools"
        binding.toolbar.subtitle = "Loadouts, logic and developer tools"
        binding.toolbar.navigationIcon = null
        supportFragmentManager.beginTransaction()
            .replace(R.id.contentContainer, MoreFragment())
            .commit()
    }

    private fun showMorePage(page: String) {
        morePage = page
        val (fragment, title, subtitle) = when (page) {
            PAGE_LOADOUT -> Triple(LoadoutFragment(), "Loop settings", "Tune timing, safety and step order")
            PAGE_LOGIC -> Triple(LogicFragment(), "Values & logic", "Reusable functions, values and Termux")
            PAGE_CODE -> Triple(CodeFragment(), "Code reference", "Read-only automation source files")
            else -> Triple(MoreFragment(), "More tools", "Loadouts, logic and developer tools")
        }
        binding.toolbar.title = title
        binding.toolbar.subtitle = subtitle
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back_24)
        supportFragmentManager.beginTransaction()
            .replace(R.id.contentContainer, fragment)
            .commit()
    }

    companion object {
        private const val KEY_DESTINATION = "main_destination"
        private const val KEY_MORE_PAGE = "more_page"
        const val PAGE_LOADOUT = "loadout"
        const val PAGE_LOGIC = "logic"
        const val PAGE_CODE = "code"
    }
}
