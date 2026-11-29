package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.stringOption
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/*
 * Playable officer, 3.42.2 only. The officer (the guard who chases you) is not a character, so a new surfer
 * "officer" is added as a copy of a stand-in surfer (gamedata entry, product and Addressables keys pointing at the
 * stand-in's outfit). In the game, whenever the player's surfer is "officer":
 *  - CharacterGraphicsController.ReloadCharacter notes it, and after the outfit is applied (OnAssetsLoaded) and
 *    after every stage load (HandleThemeLoadSuccess) the stage's chaser prefab (or the one picked with Stage
 *    Selector's guard picker) is instantiated on the player's model, without the dog, and the stand-in is hidden;
 *  - CharacterGraphics.SetRenderersEnabled keeps the stand-in hidden while the officer model is there;
 *  - every Animator.Set{Trigger,Bool,Integer,Float}/ResetTrigger call on the player's animator is repeated on the
 *    officer's. Player and chaser animators share their parameter names (jump, lane changes, rolling, landing...),
 *    so the officer plays his own chase animations for them; parameters his animator lacks are ignored.
 * The real chaser is untouched and still chases you. The character screen shows the stand-in surfer.
 * The code lives in a cave over TestingMetricsBuilder.MeasureMemory (test-lab only); its source is
 * native/subwaysurf/playable-officer.s. It calls into Stage Selector's cave, so it needs that patch.
 */
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite(
            "code cave (TestingMetricsBuilder.MeasureMemory, test-lab only)",
            "e80f1afcfe6f01a9fa6702a9f85f03a9f65704a9f44f05a9741a01d0760301d0f50201d0889e6339",
            0,
            "c0035fd6290040f90a008052890200b42c1140b99f1d0071210200542d4141f8ee0d80d2ce0ca0f2ce0cc0f22e0de0f2bf010eeb410100542dc141b86e0c8052ae0ca072bf010e6ba10000542d414079bfc90171410000542a008052691a01d02a9d2339fe0f1df889ad0814fd7bbea9f30b00f9f30300aa200301b0006443f90fdef297280301b0086543f9010140f9e00313aae2031faabede6f94f30300aaa00000b4e1031faa46ba6f941f00007160129f9af30b40f9fd7bc2a8c0035fd6fd7bbfa9c80201f0089141f9000140f909e040b9a90000353adef297c80201f0089141f9000140f9085c40f9000140f9400000b4001c40f9fd7bc1a8c0035fd6fd7bbda9f35301a9f55b02a9f30300aa4c020094200300b4f40300aae9ffff97c00200b4f50300aab61240f9760200b4a11640f9e00314aae2031faa20b54894c0010035e0020190000043f9dcddf297e8020190080143f9020140f9e00316aae10314aa73751794800000b4081840f9480000b4f30300aae00313aaf55b42a9f35341a9fd7bc3a8c0035fd6fd7bbca9f35301a9f55b02a9f76303a9f30300aaf40301aa170080d2754e40f9f50900b4e00315aae1031faa759e6f94600900b4f60300aaaaffff97c00000b4e1031faa7e9e6f94e1031faa25bd6f94370080d2691a01d0299d6339e9000035f70700b4e00315aa21008052e2031faaa8a308943a000014b40000b5aeffff97e00600b4140c40f9b40600b4e00314aab9ffff97f40300aa981a40f9180600b4c00201f000f846f9a2ddf297c80201f008f946f9020140f9e00318aae10316aae2751494c00400b4f80300aa280301b0086543f9010140f9e2031faa5eba6f94e00318aae10314aa27b7f697003b40f9c00000b400e4002f01e4002f02e4002fe1031faa4dcf6f94001740f9800000b421008052e2031faa2bec6e94002740f9c00000b4e1031faa459e6f9401008052e2031faa44aa6f94004740f9800000b401008052e2031faa45da0894e00315aa01008052e2031faa6ea30894f76343a9f55b42a9f35341a9fd7bc4a8c0035fd6fd7bbfa931ad0894e00313aae1031faaa0ffff97fd7bc1a8c0035fd6fd7bbfa9e00314aae10313aa9affff97fd7bc1a8806640f9c0035fd6fd7bbea9e02301a9f303012a53010034691a01d0299d6339e9000034e1031faa0e9e6f94800000b444ffff97400000b413008052e02341a9fd7bc2a8c0035fd6fd7bbea9f35301a9f30300aae1031faa029e6f94800200b4f40300aa37ffff97e00000b5e00314aae1031faa33d26f94a00100b431ffff97600100b4f40300aae00313aa6d395094e10300aae00314aa02008052e3031faa919e6f941f0013eb41000054e0031faaf35341a9fd7bc2a8c0035fd6691a01d0299d633909020034fd7bbca9e00701a9e20f02a9e01b00fddcffff97c00000b4e10f40f9e21340f9e31740f9e01b40fdee606e94e00741a9e20f42a9e01b40fdfd7bc4a8fe57bea9e9606e14691a01d0299d633909020034fd7bbca9e00701a9e20f02a9e01b00fdc8ffff97c00000b4e10f40f9e21340f9e31740f9e01b40fd1e616e94e00741a9e20f42a9e01b40fdfd7bc4a8fe57bea919616e14691a01d0299d633909020034fd7bbca9e00701a9e20f02a9e01b00fdb4ffff97c00000b4e10f40f9e21340f9e31740f9e01b40fde65f6e94e00741a9e20f42a9e01b40fdfd7bc4a8fe0f1df8e15f6e14691a01d0299d633909020034fd7bbca9e00701a9e20f02a9e01b00fda0ffff97c00000b4e10f40f9e21340f9e31740f9e01b40fd6a606e94e00741a9e20f42a9e01b40fdfd7bc4a8fe0f1df865606e14691a01d0299d633909020034fd7bbca9e00701a9e20f02a9e01b00fd8cffff97c00000b4e10f40f9e21340f9e31740f9e01b40fdf05e6e94e00741a9e20f42a9e01b40fdfd7bc4a8e80f1dfceb5e6e14",
        ),
        NativeSite(
            "CharacterGraphicsController.ReloadCharacter: is it the officer",
            "fe0f1df8f65701a9f44f02a908a040f9",
            0,
            "5f52f717",
        ),
        NativeSite(
            "CharacterGraphicsController.OnAssetsLoaded: put the officer on",
            "2400009468c24539c802003468f100f0",
            0,
            "f252f797",
        ),
        NativeSite(
            "CharacterGraphicsController.HandleThemeLoadSuccess: new stage, new officer",
            "806640f9a00000b4e10313aaf44f41a9",
            0,
            "7250f797",
        ),
        NativeSite(
            "CharacterGraphics.SetRenderersEnabled: keep the stand-in hidden",
            "f303012af40300aae8010037a0f200b0",
            0,
            "a15cf797",
        ),
        NativeSite(
            "Animator.SetTriggerID: mirror to the officer",
            "fe57bea9f44f01a9153e00b0a2ee45f9f303012af40300aac20000b5e090feb000502991227c8497",
            0,
            "059f9117",
        ),
        NativeSite(
            "Animator.ResetTriggerID: mirror to the officer",
            "fe57bea9f44f01a9153e00b0a2f645f9f303012af40300aac20000b5c091fef000540391de7b8497",
            0,
            "d59e9117",
        ),
        NativeSite(
            "Animator.SetBoolID: mirror to the officer",
            "fe0f1df8f65701a9f44f02a9163e00b0c3ce45f9f403022af303012af50300aac30000b50091feb000103691007d8497",
            0,
            "0da09117",
        ),
        NativeSite(
            "Animator.SetIntegerID: mirror to the officer",
            "fe0f1df8f65701a9f44f02a9163e00b0c3de45f9f303022af403012af50300aac30000b5a091fed000683191687c8497",
            0,
            "899f9117",
        ),
        NativeSite(
            "Animator.SetFloatID: mirror to the officer",
            "e80f1dfcfe5701a9f44f02a9153e00b0a2be45f9081ca04ef303012af40300aac20000b54091fef0001c3d91ce7d8497",
            0,
            "03a19117",
        ),
    ),
)

internal const val OFFICER_ID = "officer"

@Suppress("unused")
val subwayPlayableOfficerPatch = rawResourcePatch(
    name = "Subway Surfers Playable Officer",
    description = "Experimental. Adds the officer (the guard who chases you) as a surfer. In runs he takes the " +
        "place of a stand-in surfer's model, uses the guard look of the stage (or the one picked with the guard " +
        "picker) and plays his own chase animations when you jump, roll and change lanes, while another officer " +
        "still chases you. The character screen shows the stand-in.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch, subwayStageSelectorPatch)

    val standIn by stringOption(
        key = "standIn",
        default = "jake",
        title = "Stand-in surfer",
        description = "The surfer whose outfit the officer is built on: shown in the character screen and used for " +
            "the parts of a run that are not the officer's model.",
    )

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)

        val files = PatchedApkFiles { path -> get(path, true) }
        val base = standIn?.trim()?.takeIf { it.isNotEmpty() } ?: "jake"
        val game = TowerGamedata(files)

        val charactersFile = game.read("characters")
        val characters = charactersFile.getAsJsonObject("characters")
        val baseEntry = characters.getAsJsonObject(base) ?: error("Stand-in surfer '$base' is not in characters.json")
        val baseOutfit = baseEntry.getAsJsonArray("outfits").map { it.asJsonObject }
            .firstOrNull { it.get("id").asString == "default" } ?: error("'$base' has no default outfit")
        characters.add(OFFICER_ID, JsonObject().apply {
            addProperty("id", OFFICER_ID)
            add("outfits", JsonArray().apply {
                add(baseOutfit.deepCopy().apply {
                    addProperty("referenceId", "$OFFICER_ID.default")
                    addProperty("unlockProduct", OFFICER_ID)
                    remove("description")
                })
            })
            addProperty("priority", 0)
        })
        val defaults = charactersFile.getAsJsonObject("defaultCharacters") ?: JsonObject().also { charactersFile.add("defaultCharacters", it) }
        val starting = defaults.getAsJsonArray("startingCharacters") ?: JsonArray().also { defaults.add("startingCharacters", it) }
        if (starting.none { it.asString == OFFICER_ID }) starting.add(OFFICER_ID)
        game.write("characters", charactersFile)

        val productsFile = game.read("products")
        productsFile.getAsJsonObject("products").add(OFFICER_ID, JsonObject().apply {
            addProperty("canOnlyBeBoughtOnce", false)
            add("cost", JsonObject().apply { addProperty("currencyType", "None"); addProperty("iapType", "NonConsumable") })
            addProperty("id", OFFICER_ID)
            add("items", JsonArray().apply {
                add(JsonObject().apply { addProperty("id", "$OFFICER_ID.default"); addProperty("type", "Character"); addProperty("value", 1) })
            })
            addProperty("name", "Officer")
            addProperty("productType", "Character")
        })
        game.write("products", productsFile)

        val shopFile = game.read("shop")
        shopFile.getAsJsonArray("groups")?.map { it.asJsonObject }?.firstOrNull { it.get("id")?.asString == "characters" }
            ?.let { group ->
                val products = group.getAsJsonArray("products") ?: JsonArray()
                if (products.none { it.asString == OFFICER_ID }) {
                    // First in the character screen.
                    group.add("products", JsonArray().apply { add(OFFICER_ID); products.forEach { add(it) } })
                }
            }
        game.write("shop", shopFile)
        game.save()

        // Addressables: every "<stand-in>_default_..." key (outfit config, previews) also answers to "officer_default_...".
        val catalog = AddressablesCatalog(files.read(AddressablesImporter.CATALOG) ?: error("catalog.json not found"))
        val aliases = HashMap<String, String>()
        for (k in catalog.keys.indices) {
            val text = catalog.keys[k].text ?: continue
            val lower = text.lowercase()
            val prefix = base.lowercase() + "_default_"
            if (lower.startsWith(prefix)) aliases["${OFFICER_ID}_default_" + lower.removePrefix(prefix)] = text
            if (lower == base.lowercase() + "_portrait") aliases["${OFFICER_ID}_portrait"] = text
        }
        if (aliases.keys.none { it.endsWith("_outfit_config") }) error("No outfit config for '$base' in catalog.json")
        for ((alias, original) in aliases) {
            val from = catalog.keyOf(original) ?: continue
            val to = catalog.addKey(AddressablesCatalog.Key.ascii(alias))
            if (catalog.buckets[to].isEmpty()) catalog.buckets[to].addAll(catalog.buckets[from])
        }
        files.write(AddressablesImporter.CATALOG, catalog.toBytes())
        pinLocalCatalog(files)
        println("[playable-officer] Officer added on '$base' (${aliases.size} Addressables keys)")
    }
}
