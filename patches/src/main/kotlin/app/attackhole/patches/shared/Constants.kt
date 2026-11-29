package app.attackhole.patches.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    val COMPATIBILITY_ATTACK_HOLE = Compatibility(
        name = "Attack Hole",
        packageName = "com.redlinegames.attackhole",
        appIconColor = 0x7B1FA2,
        targets = listOf(
            AppTarget(version = "1.0.20"),
        )
    )
}
