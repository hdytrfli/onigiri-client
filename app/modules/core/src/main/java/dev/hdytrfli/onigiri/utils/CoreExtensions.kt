package dev.hdytrfli.onigiri.utils

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.res.Resources
import dev.hdytrfli.onigiri.models.CollectionType
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.View
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemDto

fun BaseItemDto.toView(items: List<FindroidItem>): View {
    return View(
        id = id,
        name = name ?: "",
        items = items,
        type = CollectionType.fromString(collectionType?.serialName),
    )
}

fun Resources.dip(px: Int) = (px * displayMetrics.density).toInt()

fun Activity.restart() {
    val intent = Intent(this, this::class.java)
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    startActivity(intent)
}

fun BroadcastReceiver.launchAsync(
    coroutineScope: CoroutineScope,
    block: suspend CoroutineScope.() -> Unit,
) {
    val pendingResult = goAsync()
    coroutineScope.launch(block = block).invokeOnCompletion { pendingResult.finish() }
}
