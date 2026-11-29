package app.subwaysurfcity.patches.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    val COMPATIBILITY_SUBWAYSURF_CITY = Compatibility(
        name = "Subway Surfers City",
        packageName = "com.sybogames.subway.surfers.game",
        appIconColor = 0xF9A825,
        targets = listOf(AppTarget(version = "2.2.1")),
    )

    const val LIB = "lib/arm64-v8a/libil2cpp.so"
}
