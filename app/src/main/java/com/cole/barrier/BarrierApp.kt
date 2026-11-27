package com.cole.barrier

import android.app.Application
import com.cole.barrier.data.BlockingRepository
import com.cole.barrier.trigger.TriggerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Created once when the app process starts, before any Activity or Service.
 * It holds app-wide singletons so every component shares the same instances.
 *
 * (In a bigger app you'd use a dependency-injection library like Hilt for this;
 * a hand-rolled holder is plenty for now.)
 */
class BarrierApp : Application() {

    /**
     * A coroutine scope that lives as long as the process. Used for work that
     * must finish even after the screen that started it closes — e.g. the NFC
     * activity finishes instantly, but its toggle still needs to be saved.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val repository by lazy { BlockingRepository(this) }

    val triggers by lazy { TriggerHandler(this, repository) }
}
