package com.example.transittracker.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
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

    companion object {
        fun newIntent(context: Context): Intent {
            return Intent(context, ConfigurationActivity::class.java)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityConfigurationBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.title_activity_configuration)

        setupObservers()
        setupClickListeners()

        // Load existing Bus ID if available
        viewModel.currentBusId.observe(this) {
            currentBusId -> binding.etBusId.setText(currentBusId)
        }
    }

    private fun setupObservers() {
        viewModel.busIdSaveStatus.observe(this) { (success, message) ->
            message?.let {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
            }
            if (success) {
                // Optionally navigate back or indicate success
                Timber.i("Bus ID successfully saved. Finishing ConfigurationActivity.")
                // If this activity was launched to setup, it might make sense to go to MainActivity
                // Or simply finish if it was launched from MainActivity settings.
                // For now, just finish.
                finish()
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnSaveBusId.setOnClickListener {
            val busId = binding.etBusId.text.toString().trim().uppercase()
            viewModel.saveBusId(busId)
        }
    }

    // This activity itself is PIN protected by MainActivity before launching it.
    // If direct access to this activity needs PIN, it would be implemented here.
    // For now, PIN check is primarily for exiting Kiosk in MainActivity.
} 