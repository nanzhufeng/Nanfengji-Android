package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import org.junit.Assert.*
import org.junit.Test

class PageReadLifecycleBindingTest {
    @Test fun backgroundStopsReadsWithoutWaitingForUiFramesAndDisposalRemovesObserver() {
        lateinit var registry: LifecycleRegistry
        val owner = object : LifecycleOwner { override val lifecycle: Lifecycle get() = registry }
        registry = LifecycleRegistry.createUnsafe(owner)
        val states = mutableListOf<Boolean>()
        val binding = PageReadLifecycleBinding(registry, states::add)
        assertFalse(states.last())
        registry.currentState = Lifecycle.State.STARTED
        assertTrue(states.last())
        registry.currentState = Lifecycle.State.CREATED
        assertFalse(states.last())
        registry.currentState = Lifecycle.State.STARTED
        assertTrue(states.last())
        binding.close()
        assertFalse(states.last())
        val count = states.size
        registry.currentState = Lifecycle.State.CREATED
        registry.currentState = Lifecycle.State.STARTED
        assertEquals(count, states.size)
    }
}
