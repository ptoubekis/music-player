@file:JvmName("LiveDataUtils")

package com.ptoubekis.musicplayer.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Mirrors [flow] into a LiveData for the lifetime of [viewModel]. Unlike asLiveData(), it keeps
 * collecting while there are no observers, so LiveData.getValue() is always up to date. Null
 * values are skipped, so observers are not notified before there is a value.
 *
 * When [flow] is a StateFlow or a SharedFlow with a replay cache and it is called on the main
 * thread, the LiveData has the current value when this function returns.
 */
fun <T : Any> mirrorAsLiveData(viewModel: ViewModel, flow: Flow<T?>): LiveData<T> {
    val liveData = MutableLiveData<T>()
    viewModel.viewModelScope.launch {
        flow.filterNotNull().collect { liveData.value = it }
    }
    return liveData
}

/**
 * Like [mirrorAsLiveData], but null values are not skipped: every value emitted by [flow],
 * including null, is set on the LiveData and observers are notified of it.
 *
 * When [flow] is a StateFlow or a SharedFlow with a replay cache and it is called on the main
 * thread, the LiveData has the current value when this function returns.
 */
fun <T> mirrorAsLiveDataWithNulls(viewModel: ViewModel, flow: Flow<T>): LiveData<T> {
    val liveData = MutableLiveData<T>()
    viewModel.viewModelScope.launch {
        flow.collect { liveData.value = it }
    }
    return liveData
}
