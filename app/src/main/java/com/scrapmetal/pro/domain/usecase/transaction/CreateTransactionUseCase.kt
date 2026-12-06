package com.scrapmetal.pro.domain.usecase.transaction

import com.scrapmetal.pro.data.local.entity.TransactionEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class CreateTransactionUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    suspend operator fun invoke(
        supplierId: String,
        type: String = "PURCHASE",
        items: List<TransactionItemEntity>,
        notes: String?,
        paymentMethod: String = "TUNAI",
        photoPath: String? = null
    ): Resource<TransactionEntity> {
        if (supplierId.isBlank()) {
            return Resource.Error("Pemasok tidak boleh kosong")
        }
        if (items.isEmpty()) {
            return Resource.Error("Barang tidak boleh kosong")
        }

        val totalWeight = items.sumOf { it.weight }
        val totalPrice = items.sumOf { it.subtotal }
        
        if (totalWeight <= 0) {
            return Resource.Error("Total berat harus lebih dari 0")
        }

        val currentTime = System.currentTimeMillis()
        val receiptNumber = generateReceiptNumber(currentTime)

        val transaction = TransactionEntity(
            supplierId = supplierId,
            type = type,
            receiptNumber = receiptNumber,
            date = currentTime,
            totalWeight = totalWeight,
            totalPrice = totalPrice,
            notes = notes,
            paymentMethod = paymentMethod,
            createdAt = currentTime,
            photoPath = photoPath
        )

        val updatedItems = items.map { it.copy(transactionId = transaction.id) }

        val dbResult = repository.createTransaction(transaction, updatedItems)
        return when (dbResult) {
            is Resource.Success -> Resource.Success(transaction)
            is Resource.Error -> Resource.Error(dbResult.message)
            is Resource.Loading -> Resource.Loading
        }
    }

    private fun generateReceiptNumber(time: Long): String {
        val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val dateStr = dateFormat.format(Date(time))
        val randomSuffix = (1000..9999).random()
        return "SCR-$dateStr-$randomSuffix"
    }
}
