package app.attackhole.patches.unlock

import app.attackhole.patches.shared.Constants.COMPATIBILITY_ATTACK_HOLE
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites

// Every hole skin and weapon skin is owned on new and existing saves: ShopManager.FetchOrCreateData and
// WeaponsShop.FetchOrCreateData set isUnlocked on each item's data before returning it (via a small code cave in
// the unused EasyMobile demo method GameServicesDemo_Multiplayer_TurnbasedKitchenSink.InitButtons), and
// WeaponSkinSet.InitSetForLevel always builds its set as unlocked.
private val SITES = linkedMapOf(
    "1.0.20" to listOf(
        NativeSite("code cave (unused EasyMobile demo InitButtons)", "f60f1df8f55301a9f37b02a934cb00b088d67639f30300aaa80b0037e0bd0090006c45f9676cee9720bd00b0", 0, "c0035fd6750000b428008052a8520039e00315aa12523614750000b428008052a8520039e00315aa805e3614"),
        NativeSite("ShopManager.FetchOrCreateData: unlock", "e00315aafd7b49a9f44f48a9f65747a9f85f46a9fa6745a9fc6f44a9ff830291c0035fd6961ab897", 0, "ebadc917"),
        NativeSite("WeaponsShop.FetchOrCreateData: unlock", "e00315aafd7b49a9f44f48a9f65747a9f85f46a9fa6745a9fc6f44a9ff830291c0035fd6230eb897", 0, "7da1c917"),
        NativeSite("WeaponSkinSet.InitSetForLevel: unlocked", "f303012af40300aa35000012c8000037c05000f0", 0, "33008052"),
        NativeSite("WeaponSkinSet.InitSetForLevel: unlocked flag", "35000012c8000037c05000f000e841f9", 0, "35008052"),
    ),
)

@Suppress("unused")
val attackHoleUnlockAll = rawResourcePatch(
    name = "Attack Hole Unlock All Items",
    description = "Owns every hole skin and weapon skin, on new and existing saves. Meant for this offline build.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_ATTACK_HOLE)

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }
}
