package com.scrapmetal.pro.utils

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/**
 * SingleLiveEvent: LiveData yang hanya emit sekali ke observer aktif.
 * Berguna untuk one-shot events seperti navigasi, snackbar, atau dialog.
 */
open class SingleLiveEvent<T> : MutableLiveData<T>() {

    private val pending = java.util.concurrent.atomic.AtomicBoolean(false)

    override fun observe(owner: LifecycleOwner, observer: androidx.lifecycle.Observer<in T>) {
        super.observe(owner) { value ->
            if (pending.compareAndSet(true, false)) {
                observer.onChanged(value)
            }
        }
    }

    override fun setValue(value: T?) {
        pending.set(true)
        super.setValue(value)
    }

    fun call() {
        postValue(null)
    }
}
