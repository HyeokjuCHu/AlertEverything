package com.ieum.modualert

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Process-lifetime coroutine scope for background work launched from
 * non-suspend callbacks (NotificationListenerService.onNotificationPosted). */
object AppScope : CoroutineScope {
    override val coroutineContext = SupervisorJob() + Dispatchers.IO
}
