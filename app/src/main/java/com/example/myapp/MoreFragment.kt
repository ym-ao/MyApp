package com.example.myapp

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.myapp.databinding.FragmentMoreBinding

/** A simple directory for advanced screens, so the bottom bar stays uncluttered. */
class MoreFragment : Fragment() {
    private var _binding: FragmentMoreBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMoreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.cardLoadouts.setOnClickListener { (activity as? MainActivity)?.openMorePage(MainActivity.PAGE_LOADOUT) }
        binding.cardLogic.setOnClickListener { (activity as? MainActivity)?.openMorePage(MainActivity.PAGE_LOGIC) }
        binding.cardCode.setOnClickListener { (activity as? MainActivity)?.openMorePage(MainActivity.PAGE_CODE) }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
