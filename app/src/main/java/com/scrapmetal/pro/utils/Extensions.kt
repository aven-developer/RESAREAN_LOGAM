package com.scrapmetal.pro.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import java.text.DecimalFormat
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ============================================================
// VIEW EXTENSIONS
// ============================================================

fun View.visible() { visibility = View.VISIBLE }
fun View.gone() { visibility = View.GONE }
fun View.invisible() { visibility = View.INVISIBLE }

fun View.isVisible(show: Boolean) {
    visibility = if (show) View.VISIBLE else View.GONE
}

fun View.showSnackbar(
    message: String,
    duration: Int = Snackbar.LENGTH_SHORT,
    actionText: String? = null,
    action: (() -> Unit)? = null
) {
    val snackbar = Snackbar.make(this, message, duration)
    if (actionText != null && action != null) {
        snackbar.setAction(actionText) { action() }
    }
    snackbar.show()
}

// ============================================================
// FRAGMENT EXTENSIONS
// ============================================================

fun Fragment.toast(message: String, duration: Int = Toast.LENGTH_SHORT) {
    Toast.makeText(requireContext(), message, duration).show()
}

fun Fragment.isNetworkAvailable(): Boolean =
    requireContext().isNetworkAvailable()

// ============================================================
// CONTEXT EXTENSIONS
// ============================================================

fun Context.isNetworkAvailable(): Boolean {
    val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

// ============================================================
// NUMBER FORMATTING
// ============================================================

/**
 * Format angka ke format Rupiah: Rp 1.500.000
 */
fun Double.toRupiah(): String {
    val format = NumberFormat.getNumberInstance(Locale("id", "ID"))
    return "Rp ${format.format(this)}"
}

/**
 * Format Long ke format Rupiah: Rp 1.500.000
 */
fun Long.toRupiah(): String {
    val format = NumberFormat.getNumberInstance(Locale("id", "ID"))
    return "Rp ${format.format(this)}"
}

/**
 * Format berat: 1.500 kg
 */
fun Double.toWeightString(): String {
    val df = DecimalFormat("#,##0.##")
    return "${df.format(this)} kg"
}

/**
 * Format angka dengan pemisah ribuan
 */
fun Double.formatNumber(): String {
    val df = DecimalFormat("#,##0.##")
    return df.format(this)
}

fun Int.formatNumber(): String {
    val df = DecimalFormat("#,##0")
    return df.format(this)
}

// ============================================================
// DATE FORMATTING
// ============================================================

private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("id", "ID"))
private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale("id", "ID"))
private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale("id", "ID"))

fun LocalDate.toDisplayString(): String = format(dateFormatter)
fun LocalDateTime.toDisplayString(): String = format(dateTimeFormatter)
fun LocalDate.toShortString(): String = format(shortDateFormatter)

// ============================================================
// STRING EXTENSIONS
// ============================================================

fun String.toInitials(): String {
    return split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
}

fun String?.orDash(): String = if (isNullOrBlank()) "-" else this

// ============================================================
// RESOURCE EXTENSIONS
// ============================================================

fun <T> Resource<T>.toUiState(): UiState<T> = when (this) {
    is Resource.Loading -> UiState.Loading
    is Resource.Success -> UiState.Success(data)
    is Resource.Error -> UiState.Error(message)
}
