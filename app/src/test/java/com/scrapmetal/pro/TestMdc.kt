package com.scrapmetal.pro

import com.google.android.material.color.DynamicColorsOptions
import com.google.android.material.color.DynamicColors

fun test() {
    val builder = DynamicColorsOptions.Builder()
    // Test if setSeedColor exists
    val methods = builder::class.java.methods
    methods.forEach { println(it.name) }
}
