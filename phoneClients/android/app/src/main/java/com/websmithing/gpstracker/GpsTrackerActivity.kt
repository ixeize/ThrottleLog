package com.websmithing.gpstracker

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.websmithing.gpstracker.ui.HistoryFragment
import com.websmithing.gpstracker.ui.HomeFragment
import com.websmithing.gpstracker.ui.PerformanceFragment
import com.websmithing.gpstracker.ui.ProfileFragment
import com.websmithing.gpstracker.ui.TrackingViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class GpsTrackerActivity : AppCompatActivity() {

    private lateinit var mainToolbar: MaterialToolbar
    private val viewModel: TrackingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        mainToolbar = findViewById(R.id.toolbar)
        setSupportActionBar(mainToolbar)
        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    mainToolbar.visibility = View.GONE
                    loadFragment(HomeFragment())
                    true
                }
                R.id.nav_history -> {
                    mainToolbar.visibility = View.VISIBLE
                    mainToolbar.title = getString(R.string.nav_history)
                    loadFragment(HistoryFragment())
                    true
                }
                R.id.nav_performance -> {
                    mainToolbar.visibility = View.VISIBLE
                    mainToolbar.title = getString(R.string.nav_performance)
                    loadFragment(PerformanceFragment())
                    true
                }
                R.id.nav_profile -> {
                    mainToolbar.visibility = View.VISIBLE
                    mainToolbar.title = getString(R.string.nav_profile)
                    loadFragment(ProfileFragment())
                    true
                }
                else -> false
            }
        }

        // Default fragment
        if (savedInstanceState == null) {
            bottomNavigation.selectedItemId = R.id.nav_home
        }

        observeSettings()
    }

    private fun observeSettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.oledDarkMode.collect { mode ->
                    val isOled = mode == "oled"
                    val color = if (isOled) Color.BLACK else Color.TRANSPARENT
                    findViewById<View>(android.R.id.content).setBackgroundColor(color)
                    
                    // Also update toolbar and bottom nav if they have background colors
                    mainToolbar.setBackgroundColor(if (isOled) Color.BLACK else getColor(R.color.surface))
                    findViewById<BottomNavigationView>(R.id.bottom_navigation)
                        .setBackgroundColor(if (isOled) Color.BLACK else getColor(R.color.surfaceVariant))
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.isHudMode.collect { isHud ->
                    val visibility = if (isHud) View.GONE else View.VISIBLE
                    mainToolbar.visibility = visibility
                    findViewById<View>(R.id.bottom_navigation).visibility = visibility
                }
            }
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.nav_host_fragment, fragment)
            .commit()
    }
}
