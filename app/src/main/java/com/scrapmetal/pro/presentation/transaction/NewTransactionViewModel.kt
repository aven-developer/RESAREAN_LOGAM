package com.scrapmetal.pro.presentation.transaction

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.usecase.transaction.CreateTransactionUseCase
import com.scrapmetal.pro.utils.Resource
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject
import com.scrapmetal.pro.utils.toRupiah

sealed class TransactionEvent {
    data class NavigateToReceipt(
        val transactionId: String,
        val receiptNumber: String,
        val supplierName: String,
        val totalWeight: Float,
        val totalPrice: Long,
        val itemLabels: Array<String>,
        val paymentMethod: String,
        val transactionType: String
    ) : TransactionEvent()
    data class ShowConfirmationDialog(val totalPrice: Long) : TransactionEvent()
    data class ShowError(val message: String) : TransactionEvent()
    data class ShowToast(val message: String) : TransactionEvent()
}

data class NewTransactionUiState(
    val suppliers: List<SupplierEntity> = emptyList(),
    val materials: List<MaterialPriceEntity> = emptyList(),
    val cartItems: List<CartItem> = emptyList(),
    val selectedSupplierId: String = "",
    val selectedSupplierName: String = "",
    val transactionType: String = "PURCHASE", // PURCHASE or SALE
    val notes: String = "",
    val paymentMethod: String = "TUNAI", // TUNAI atau TRANSFER
    val isLoading: Boolean = false,
    val photoPath: String? = null,
    val inventoryStock: Map<String, Double> = emptyMap() // Map of MaterialName -> Stock
) {
    val totalWeight: Double get() = cartItems.sumOf { it.weight }
    val totalPrice: Long get() = cartItems.sumOf { it.subtotal }
}

@HiltViewModel
class NewTransactionViewModel @Inject constructor(
    private val createTransactionUseCase: CreateTransactionUseCase,
    private val supplierRepository: SupplierRepository,
    private val materialPriceRepository: MaterialPriceRepository,
    private val scrapItemRepository: com.scrapmetal.pro.domain.repository.ScrapItemRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewTransactionUiState())
    val uiState: StateFlow<NewTransactionUiState> = _uiState

    private val _events = MutableSharedFlow<TransactionEvent>(extraBufferCapacity = 16, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    val events = _events.asSharedFlow()

    private val prefilledItems = savedStateHandle.get<Array<String>>("prefilledItems")
    private var hasProcessedPrefilled = false

    private var lastCreatedReceiptNumber: String = ""
    private var lastCreatedTransactionId: String = ""

    init {
        loadSuppliers()
        loadMaterialsAndInventory()
    }

    private fun loadMaterialsAndInventory() {
        viewModelScope.launch {
            combine(
                materialPriceRepository.getAllMaterialsWithHistory(),
                scrapItemRepository.getAllItems("warehouse_main_01")
            ) { materialsResult, scrapResult ->
                if (materialsResult is Resource.Success && scrapResult is Resource.Success) {
                    val materials = materialsResult.data?.map { it.material } ?: emptyList()
                    val scrapItems = scrapResult.data ?: emptyList()
                    
                    val map = scrapItems.associate { it.name.trim().lowercase() to it.stockKg }
                    _uiState.update { it.copy(materials = materials, inventoryStock = map) }
                    
                    if (!hasProcessedPrefilled && prefilledItems != null && materials.isNotEmpty()) {
                        processPrefilledItems(materials)
                        hasProcessedPrefilled = true
                    }
                }
            }.collect()
        }
    }

    private fun loadSuppliers() {
        viewModelScope.launch {
            supplierRepository.getAllSuppliers().collectLatest { result ->
                if (result is Resource.Success) {
                    _uiState.update { it.copy(suppliers = result.data ?: emptyList()) }
                }
            }
        }
    }

    private fun processPrefilledItems(materials: List<MaterialPriceEntity>) {
        if (prefilledItems == null) return

        val newCartItems = mutableListOf<CartItem>()
        for (itemStr in prefilledItems) {
            val parts = itemStr.split(",")
            if (parts.size == 2) {
                val materialId = parts[0]
                val weight = parts[1].toDoubleOrNull() ?: continue
                val material = materials.find { it.id == materialId } ?: continue
                newCartItems.add(
                    CartItem(
                        material = material,
                        weight = weight,
                        pricePerKg = material.currentPrice,
                        subtotal = (weight * material.currentPrice).toLong()
                    )
                )
            }
        }

        if (newCartItems.isNotEmpty()) {
            _uiState.update { it.copy(cartItems = it.cartItems + newCartItems) }
        }
    }

    fun selectSupplier(id: String, name: String) {
        _uiState.update { it.copy(selectedSupplierId = id, selectedSupplierName = name) }
    }

    fun addCartItem(material: MaterialPriceEntity, weightInput: String, customPrice: Long? = null) {
        val weight = weightInput.toDoubleOrNull()
        if (weight == null || weight <= 0) {
            viewModelScope.launch {
                _events.emit(TransactionEvent.ShowError("Berat harus lebih dari 0"))
            }
            return
        }

        // Validasi stok untuk transaksi SALE (Jual ke Pabrik)
        val state = _uiState.value
        if (state.transactionType == "SALE") {
            val materialName = material.name.trim()
            val materialKey = materialName.lowercase()
            val availableStock = state.inventoryStock[materialKey] ?: 0.0
            // Hitung berat yang sudah ada di keranjang untuk material yang sama
            val alreadyInCart = state.cartItems
                .filter { it.material.name.trim().equals(materialName, ignoreCase = true) && !it.isCustom }
                .sumOf { it.weight }
            val remainingStock = availableStock - alreadyInCart
            if (weight > remainingStock) {
                val stokStr = String.format("%.2f", availableStock).trimEnd('0').trimEnd('.')
                val sisaStr = String.format("%.2f", maxOf(0.0, remainingStock)).trimEnd('0').trimEnd('.')
                viewModelScope.launch {
                    _events.emit(TransactionEvent.ShowError(
                        "Stok $materialName tidak mencukupi!\n\nStok tersedia: $stokStr kg\nSudah di keranjang: ${String.format("%.2f", alreadyInCart).trimEnd('0').trimEnd('.')} kg\nSisa stok: $sisaStr kg\n\nMaksimal yang bisa dijual: $sisaStr kg"
                    ))
                }
                return
            }
        }

        val actualPrice = customPrice ?: material.currentPrice
        val cartItem = CartItem(
            material = material,
            weight = weight,
            pricePerKg = actualPrice,
            subtotal = (weight * actualPrice).toLong()
        )
        _uiState.update { s ->
            s.copy(cartItems = s.cartItems + cartItem)
        }
    }

    fun addCustomMaterial(material: MaterialPriceEntity, weightInput: String) {
        viewModelScope.launch {
            // JANGAN simpan ke material_prices di sini
            // Material custom hanya disimpan saat user pilih opsi di dialog
            
            val weight = weightInput.toDoubleOrNull()
            if (weight == null || weight <= 0) {
                _events.emit(TransactionEvent.ShowError("Berat harus lebih dari 0"))
                return@launch
            }
            val cartItem = CartItem(
                material = material,
                weight = weight,
                pricePerKg = material.currentPrice,
                subtotal = (weight * material.currentPrice).toLong(),
                isCustom = true
            )
            _uiState.update { state ->
                state.copy(cartItems = state.cartItems + cartItem)
            }
        }
    }

    fun removeCartItem(index: Int) {
        _uiState.update { state ->
            val mutable = state.cartItems.toMutableList()
            if (index in mutable.indices) mutable.removeAt(index)
            state.copy(cartItems = mutable)
        }
    }

    fun updateNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun setTransactionType(type: String) {
        _uiState.update { it.copy(transactionType = type) }
    }

    fun selectPaymentMethod(method: String) {
        _uiState.update { it.copy(paymentMethod = method) }
    }

    fun onSaveClicked(typedSupplierName: String) {
        if (_uiState.value.isLoading) return
        
        val state = _uiState.value
        
        var currentId = state.selectedSupplierId
        var currentName = state.selectedSupplierName

        if (typedSupplierName.isNotBlank() && typedSupplierName != currentName) {
            val existing = state.suppliers.find { it.name.equals(typedSupplierName, ignoreCase = true) }
            if (existing != null) {
                currentId = existing.id
                currentName = existing.name
            } else {
                currentId = ""
                currentName = typedSupplierName
            }
        } else if (typedSupplierName.isBlank()) {
            currentId = ""
            currentName = ""
        }

        // Simpan ke state agar saveTransaction bisa menggunakannya
        _uiState.update { it.copy(selectedSupplierId = currentId, selectedSupplierName = currentName) }

        if (currentName.isBlank()) {
            viewModelScope.launch { _events.emit(TransactionEvent.ShowError("Nama penjual wajib diisi")) }
            return
        }
        if (state.cartItems.isEmpty()) {
            viewModelScope.launch { _events.emit(TransactionEvent.ShowError("Tambahkan minimal 1 item besi")) }
            return
        }

        // Material custom "Lainnya" tidak masuk inventori/stok
        // Validasi stok untuk transaksi SALE sebelum simpan
        if (state.transactionType == "SALE") {
            val nonCustomItems = state.cartItems.filter { !it.isCustom }
            val groupedByMaterial = nonCustomItems.groupBy { it.material.name.trim().lowercase() }
            for ((materialKey, items) in groupedByMaterial) {
                val materialName = items.first().material.name.trim()
                val totalWeight = items.sumOf { it.weight }
                val availableStock = state.inventoryStock[materialKey] ?: 0.0
                if (totalWeight > availableStock) {
                    val stokStr = String.format("%.2f", availableStock).trimEnd('0').trimEnd('.')
                    val totalStr = String.format("%.2f", totalWeight).trimEnd('0').trimEnd('.')
                    viewModelScope.launch {
                        _events.emit(TransactionEvent.ShowError(
                            "Stok $materialName tidak mencukupi!\n\nStok tersedia: $stokStr kg\nTotal di keranjang: $totalStr kg\n\nKurangi jumlah atau hapus item dari keranjang."
                        ))
                    }
                    return
                }
            }
        }

        // Konfirmasi jika total > Rp 1.000.000
        if (state.totalPrice > 1_000_000L) {
            viewModelScope.launch { _events.emit(TransactionEvent.ShowConfirmationDialog(state.totalPrice)) }
            return
        }

        saveTransaction()
    }

    fun setPhotoPath(path: String?) {
        _uiState.update { it.copy(photoPath = path) }
    }

    fun saveTransaction() {
        if (_uiState.value.isLoading) return
        
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            try {
                // Material custom SELALU disimpan ke material_prices
                // Agar foreign key TransactionItemEntity.materialId valid
                // TAPI tidak masuk inventori/scrap_items
                state.cartItems.filter { it.isCustom }.forEach { cart ->
                    val materialPrice = com.scrapmetal.pro.data.local.entity.MaterialPriceEntity(
                        id = cart.material.id,
                        name = cart.material.name,
                        unit = "kg",
                        currentPrice = cart.pricePerKg,
                        updatedAt = System.currentTimeMillis(),
                        isActive = false
                    )
                    materialPriceRepository.insertMaterialPrice(materialPrice)
                }

                var finalSupplierId = state.selectedSupplierId
                if (finalSupplierId.isBlank() && state.selectedSupplierName.isNotBlank()) {
                    val newSupplier = SupplierEntity(name = state.selectedSupplierName, phone = "", address = "", createdAt = System.currentTimeMillis())
                    supplierRepository.insertSupplier(newSupplier)
                    finalSupplierId = newSupplier.id
                }

                val items = state.cartItems.map { cart ->
                    TransactionItemEntity(
                        transactionId = "",
                        materialId = cart.material.id,
                        weight = cart.weight,
                        pricePerKg = cart.pricePerKg,
                        subtotal = cart.subtotal
                    )
                }

                val result = createTransactionUseCase(
                    supplierId = finalSupplierId,
                    type = state.transactionType,
                    items = items,
                    notes = state.notes.ifBlank { null },
                    paymentMethod = state.paymentMethod,
                    photoPath = state.photoPath
                )

                when (result) {
                    is Resource.Success -> {
                        val tx = result.data
                        val txId = tx?.id ?: "TX-${System.currentTimeMillis()}"
                        val receiptNo = tx?.receiptNumber ?: "SCR-${System.currentTimeMillis()}"

                        val formattedItems = state.cartItems.mapIndexed { index, cart ->
                            val weightStr = String.format("%.2f", cart.weight).trimEnd('0').trimEnd('.')
                            "${index + 1}. ${cart.material.name}\n   $weightStr kg × ${cart.pricePerKg.toRupiah()}/kg\nSubtotal: ${cart.subtotal.toRupiah()}"
                        }.toTypedArray()

                        _uiState.update { it.copy(isLoading = false) }

                        _events.emit(
                            TransactionEvent.NavigateToReceipt(
                                transactionId = txId,
                                receiptNumber = receiptNo,
                                supplierName = state.selectedSupplierName,
                                totalWeight = state.totalWeight.toFloat(),
                                totalPrice = state.totalPrice,
                                itemLabels = formattedItems,
                                paymentMethod = state.paymentMethod,
                                transactionType = state.transactionType
                            )
                        )
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false) }
                        _events.emit(TransactionEvent.ShowError(result.message ?: "Gagal menyimpan transaksi"))
                    }
                    else -> {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
            } catch (e: Throwable) {
                _uiState.update { it.copy(isLoading = false) }
                _events.emit(TransactionEvent.ShowError(e.message ?: "Terjadi kesalahan fatal"))
            }
        }
    }
}
