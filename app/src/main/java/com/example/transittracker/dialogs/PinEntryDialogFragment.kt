package com.example.transittracker.dialogs

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.example.transittracker.R
import com.example.transittracker.databinding.DialogPinEntryBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class PinEntryDialogFragment(private val onPinEntered: (String) -> Unit) : DialogFragment() {

    private var _binding: DialogPinEntryBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogPinEntryBinding.inflate(LayoutInflater.from(context))

        return MaterialAlertDialogBuilder(requireContext())
            .setView(binding.root)
            .setTitle(getString(R.string.enter_admin_pin_label))
            .setPositiveButton(getString(R.string.submit_pin_button)) { _, _ ->
                val pin = binding.etPin.text.toString()
                onPinEntered(pin)
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                dialog.cancel()
            }
            .create()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // Avoid memory leaks
    }

    companion object {
        const val TAG = "PinEntryDialogFragment"
    }
} 