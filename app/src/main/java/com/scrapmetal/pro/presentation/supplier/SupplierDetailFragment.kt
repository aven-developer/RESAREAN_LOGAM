package com.scrapmetal.pro.presentation.supplier

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.FragmentSupplierDetailBinding
import com.scrapmetal.pro.utils.WhatsAppHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

@AndroidEntryPoint
class SupplierDetailFragment : Fragment() {

    private var _binding: FragmentSupplierDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SupplierDetailViewModel by viewModels()

    private lateinit var transactionAdapter: SupplierTransactionAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSupplierDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        setupMenu()
        setupRecyclerView()
        observeViewModel()
    }

    private fun setupMenu() {
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_supplier_detail, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return if (menuItem.itemId == R.id.action_edit) {
                    val supplier = viewModel.supplier.value ?: return true
                    AddEditSupplierBottomSheet(supplier) { name, phone, address ->
                        viewModel.updateSupplier(name, phone, address)
                    }.show(childFragmentManager, "EditSupplierSheet")
                    true
                } else false
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    private fun setupRecyclerView() {
        transactionAdapter = SupplierTransactionAdapter { transactionId ->
            val action = SupplierDetailFragmentDirections.actionSupplierDetailToTransactionDetail(transactionId)
            findNavController().navigate(action)
        }
        binding.rvTransactions.apply {
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
            adapter = transactionAdapter
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.supplier.collectLatest { supplier ->
                        if (supplier != null) {
                            binding.tvName.text = supplier.name
                            binding.tvAvatarInitial.text = supplier.name.firstOrNull()?.uppercase() ?: "?"
                            binding.tvPhone.text = supplier.phone.ifBlank { "Nomor tidak tersedia" }
                            binding.tvAddress.text = supplier.address.ifBlank { "Alamat belum diisi — tekan Edit untuk menambahkan" }

                            binding.btnWhatsApp.setOnClickListener {
                                WhatsAppHelper.openWhatsApp(requireContext(), supplier.phone, "Halo Bapak/Ibu ${supplier.name},")
                            }

                            binding.btnSendPrices.setOnClickListener {
                                val materials = viewModel.materials.value
                                val message = WhatsAppHelper.generatePriceMessage(materials)
                                WhatsAppHelper.openWhatsApp(requireContext(), supplier.phone, message)
                            }
                        }
                    }
                }

                launch {
                    viewModel.transactions.collectLatest { transactions ->
                        transactionAdapter.submitList(transactions)

                        val isEmpty = transactions.isEmpty()
                        binding.rvTransactions.isVisible = !isEmpty
                        binding.tvEmptyTx.isVisible = isEmpty

                        // Dynamically calculate total transactions and value
                        binding.tvTotalTx.text = transactions.size.toString()
                        val totalSum = transactions.sumOf { it.transaction.totalPrice }
                        binding.tvTotalValue.text = totalSum.toRupiah()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
