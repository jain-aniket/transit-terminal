package com.example.transittracker.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.transittracker.R
import com.example.transittracker.databinding.ActivityConfigurationBinding
import com.example.transittracker.dialogs.PinEntryDialogFragment
import com.example.transittracker.viewmodel.ConfigurationViewModel
import timber.log.Timber

class ConfigurationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityConfigurationBinding
    private val viewModel: ConfigurationViewModel by viewModels()
    private var selectedBusId: String = ""

    companion object {
        fun newIntent(context: Context): Intent {
            return Intent(context, ConfigurationActivity::class.java)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Apply theme before setting content view
        com.example.transittracker.utils.ThemeManager.applyThemeToActivity(this)
        
        binding = ActivityConfigurationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupObservers()
        setupClickListeners()

        // Load existing Bus ID if available
        viewModel.currentBusId.observe(this) { currentBusId ->
            currentBusId?.let {
                selectedBusId = it
                updateButtonSelection(it)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        com.example.transittracker.utils.AppForegroundState.isConfigActivityVisible = true
    }

    override fun onPause() {
        super.onPause()
        com.example.transittracker.utils.AppForegroundState.isConfigActivityVisible = false
    }

    private fun setupObservers() {
        viewModel.busIdSaveStatus.observe(this) { (success, message) ->
            message?.let {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
            }
            if (success) {
                Timber.i("Bus ID successfully saved. Finishing ConfigurationActivity.")
                finish()
            }
        }
    }

    private fun setupClickListeners() {
        // Bus line button listeners
        binding.btnRLine.setOnClickListener { selectBusLine("R-Line", it as Button) }
        binding.btnPLine.setOnClickListener { selectBusLine("P-Line", it as Button) }
        binding.btnCLine.setOnClickListener { selectBusLine("C-Line", it as Button) }
        binding.btnHLine.setOnClickListener { selectBusLine("H-Line", it as Button) }
        binding.btnNSSouth.setOnClickListener { selectBusLine("NS South", it as Button) }
        binding.btnNSNorth.setOnClickListener { selectBusLine("NS North", it as Button) }

        // Save button listener
        binding.btnSaveBusId.setOnClickListener {
            if (selectedBusId.isNotEmpty()) {
                viewModel.saveBusId(selectedBusId)
            } else {
                Toast.makeText(this, getString(R.string.bus_id_empty_toast), Toast.LENGTH_SHORT).show()
            }
        }

        // Theme toggle listener
        binding.ivThemeToggle.setOnClickListener {
            com.example.transittracker.utils.ThemeManager.toggleTheme(this)
            // Recreate activity to apply new theme
            recreate()
        }
    }

    private fun selectBusLine(busId: String, selectedButton: Button) {
        selectedBusId = busId
        updateButtonSelection(busId)
    }

    private fun updateButtonSelection(selectedBusId: String) {
        // Reset all buttons to default state
        val buttons = listOf(
            binding.btnRLine,
            binding.btnPLine,
            binding.btnCLine,
            binding.btnHLine,
            binding.btnNSSouth,
            binding.btnNSNorth
        )

        buttons.forEach { button ->
            button.setBackgroundResource(com.example.transittracker.utils.ThemeManager.getSecondaryButtonBackground(this))
            button.setTextColor(com.example.transittracker.utils.ThemeManager.getPrimaryTextColor(this).let { getColor(it) })
        }

        // Highlight selected button
        val selectedButton = when (selectedBusId) {
            "R-Line" -> binding.btnRLine
            "P-Line" -> binding.btnPLine
            "C-Line" -> binding.btnCLine
            "H-Line" -> binding.btnHLine
            "NS South" -> binding.btnNSSouth
            "NS North" -> binding.btnNSNorth
            else -> null
        }

        selectedButton?.let {
            it.setBackgroundResource(R.drawable.bg_button_primary)
            val isDark = com.example.transittracker.utils.ThemeManager.isDarkTheme(this)
            val selectedTextColor = if (isDark) android.R.color.black else R.color.white
            it.setTextColor(getColor(selectedTextColor))
        }
    }
} 