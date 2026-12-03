package com.futurecode.voicelockscreen.activity

import android.content.Intent
import android.os.Bundle
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.databinding.ActivityMainBinding

class MainActivity : BaseActivity() {
    private var navController: NavController? = null
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        configureBrandedSystemBars()
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment?
        navController = navHostFragment!!.navController
        applyPreloginInsets(navHostFragment.navController)

    }

    private fun applyPreloginInsets(controller: NavController) {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, insets ->
            if (controller.currentDestination?.id == R.id.splashFragment) {
                root.updatePadding(left = 0, top = 0, right = 0, bottom = 0)
                return@setOnApplyWindowInsetsListener insets
            }

            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            root.updatePadding(left = safe.left, top = safe.top, right = safe.right, bottom = safe.bottom)
            WindowInsetsCompat.CONSUMED
        }
        controller.addOnDestinationChangedListener { _, _, _ ->
            ViewCompat.requestApplyInsets(binding.root)
        }
    }

    fun goToMain() {
        val intent = Intent(this, HomeActivity::class.java)
        startActivity(intent)
        finish()
    }
}
