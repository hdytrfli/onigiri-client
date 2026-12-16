package dev.hdytrfli.onigiri.ui.preview

import dev.hdytrfli.onigiri.models.Server
import java.util.UUID

val dummyServer =
    Server(
        id = "",
        name = "Demo server",
        currentServerAddressId = UUID.fromString("6f048d8b-aab4-4c97-9b05-8e7de4e6d604"),
        currentUserId = UUID.randomUUID(),
    )
