package com.example.transittracker.dialogs

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.fragment.app.DialogFragment
import com.example.transittracker.R
import com.example.transittracker.databinding.DialogPinEntryBinding

class PinEntryDialogFragment(private val onPinEntered: (String) -> Unit) : DialogFragment() {

    private var _binding: DialogPinEntryBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.window?.requestFeature(Window.FEATURE_NO_TITLE)
        return dialog
    }

    override fun getTheme(): Int {
        val context = requireContext().applicationContext
        val isDark = com.example.transittracker.utils.ThemeManager.isDarkTheme(context)
        return if (isDark) R.style.Theme_TransitTracker_Dialog_Dark else R.style.Theme_TransitTracker_Dialog_Light
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogPinEntryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Set dialog to be full screen
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        
        setupClickListeners()
        
        // Focus on password input
        binding.etPin.requestFocus()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setDimAmount(0f) // Remove default dim since we handle it in layout
    }

    private fun setupClickListeners() {
        // Submit button
        binding.btnSubmit.setOnClickListener {
            val pin = binding.etPin.text.toString()
            onPinEntered(pin)
            dismiss()
        }

        // Cancel button
        binding.btnCancel.setOnClickListener {
            dismiss()
        }

        // Close dialog when clicking outside the card (on the overlay)
        binding.root.setOnClickListener {
            dismiss()
        }

        // Prevent dismiss when clicking on the card itself
        binding.cvDialog.setOnClickListener {
            // Do nothing - prevents closing dialog when clicking on card
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "PinEntryDialogFragment"
    }
} 