package app.subwaysurf.patches.backport

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.subwaysurf.patches.shared.NativeSite
import app.subwaysurf.patches.shared.applyNativeSites
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/*
 * Stage selector, 3.42.2 only. The Settings "Country" row (the Top Run leaderboard country, unused offline) opens the
 * boombox list in a stage mode instead of the country picker:
 *  - stage entries are boombox entries with the key "stage:<city id>", added to general.json availableMusic below;
 *    the boombox hides them and the stage list shows only them (ChangeMusicSlice.RefreshList);
 *  - picking one saves the key in PlayerPrefs and loads that city right away, through the game's own
 *    TestLabAbstractScenario.TravelToCity (ThemeSystem.LoadCityAsync + RouteSystem.GenerateRoute); when the list
 *    was opened during a run (pause menu settings) the stage is only saved and loads on the next start;
 *  - on start, the scene setup (SceneLoadingDefault.Load, BaseRunnerSceneInfo.GetOrCreateFromScene and
 *    MainRunnerSceneContext.GetThemeInfoToLoad) takes the saved city instead of the featured one;
 *  - the Country row shows the saved stage's name.
 * Guard picker: the main menu's free Token Box button (its FTUE token box view no longer works) opens the same list
 * in a guard mode, with "guard:<city id>" entries. The picked city's theme config is loaded next to the current
 * stage's (ThemeLoading..ctor registers it in the same loader group, with this stage as its fallback), and
 * ChaserBehaviour.PrepareChasers takes the chaser prefab, meshes and material from it.
 * The code lives in a cave over TestingMetricsBuilder.MeasureRendering (only used by SYBO's test lab). Its source
 * is native/subwaysurf/stage-selector.s in this repository; the hex below is that file assembled for 3.42.2.
 */
private val SITES = linkedMapOf(
    "3.42.2" to listOf(
        NativeSite(
            "code cave (TestingMetricsBuilder.MeasureRendering, test-lab only)",
            "e80f1afcfe6f01a9fa6702a9f85f03a9f65704a9f44f05a9741a01d0760301d0f50201d088a26339",
            0,
            "c0035fd6fd7bbfa9200301b0006443f9dbdbf297280301b0086543f9000140f9fd7bc1a8c0035fd6c00300b40c1040b99f1900716b0300540d4041f80cc041b8ae0c80524e07a0729f010e6b210100546e0e80d28e0ea0f22e0cc0f2ee0ce0f2bf010eebe101005420008052c0035fd68e0c80524e07a0729f010e6b21010054ee0c80d2ae0ea0f22e0cc0f24e0ee0f2bf010eeb6100005440008052c0035fd600008052c0035fd6fd7bbea9f30b00f9f30300aa600240f9b1dbf297680240f9000140f9e1031faa14926f94f30b40f9fd7bc2a8c0035fd6fd7bbfa9200301b000401b91f1ffff97e80300aacfffff971f08007100019f9afd7bc1a8c0035fd6fd7bbea9f30b00f9f4ffff97a00100b4c1008052e2031faab7f24894f30300aa54000094e00000b4e10313aae2031faaa3b20194600000b4e1031faac5400694f30b40f9fd7bc2a8c0035fd6fd7bbfa9adffff97e1031faaf0916f94e80300aab2ffff971f04007100019f9afd7bc1a8c0035fd6691a01d03fa12339fe0f1ef82ca2fb17fd7bbea9f30b00f9f30300aac00201f0002845f979dbf2972a008052600e41f9400100b4c80201f0082945f9010140f9d43135942a008052800000b408404039480000344a008052691a01d02aa12339e00313aaf30b40f9fd7bc2a8fe0f1ef8f5a1fb17691a01d06a0080522aa12339fe0f1ef805d2fa17691a01d029a1633969000035082440f9c0035fd6fd7bbfa93f0d007160000054ccffff9702000014adffff97e80300aafd7bc1a8c0035fd6fd7bbfa9308afb9760010034e00a40f979ffff97691a01d029a163393f010071ea079f1a3f0d00714a158a1a1f000a6be0179f1afd7bc1a8c0035fd6fd7bbfa9e002019000c843f940dbf297e002019000ec42f93ddbf297e802019008c943f9000140f909e040b9a900003578dbf297e802019008c943f9000140f9085c40f9000140f9a00000b4e802019008ed42f9010140f98f313594fd7bc1a8c0035fd6691a01d029a1633969000035fe57bea9428afb17fd7bbda9f35301a9f55b02a9f30300aaf40301aae00301aa4affff97691a01d029a163393f0d0071200400541f04007101070054e00314aac1008052e2031faa33f24894f50300aad0ffff97200600b4e10315aae2031faa1fb20194a00500b4f60300aa748e00f92dffff97e10314aae2031faa3a916f94e0031faa97916f94691a01d029a163393f050071a1000054e0031faae10316aae2031faa60edff97e00313aa1889fb971a0000141f08007101030054748e00f9200301b0006843f9f5daf297280301b0086943f9000140f9e10314aae2031faa21916f94e0031faa7e916f94a9ffff97000100b4e1031faa74b10194a00000b4e10300aae0031faae2031faa46edff97e00313aafe88fb97f55b42a9f35341a9fd7bc3a8c0035fd6fd7bbea9f35301a9f30300aa4effff97600100b4c1008052e2031faaf4f14894e10300aae00313aae2031faae2b10194600000b4600a00f904000014e00313aae1031faa61b10194f35341a9fd7bc2a8c0035fd6fd7bbea9f35701a9d40a40f939ffff97800100b4c1008052e2031faadff14894f30300aa7cffff97c00000b4e10313aae2031faacbb10194400000b4f40300aaf35741a9fd7bc2a8c0035fd6fd7bbda9f35301a9f55b02a9f30300aaf40301aaf50302aad77217940fffff97800200b4f60300aae10314aae2031faae9b14894e0010035e00313aae10316aae20315aacc721794c00201f000e442f9a1daf297c80201f008e542f9030140f9e00313aae10316aae20314aafc721794f55b42a9f35341a9fd7bc3a8c0035fd6fd7bbda9f35701a9f76302a9f3feff97800400b4f70300aac80201d0089141f9000140f909e040b9a9000035cbdaf297c80201d0089141f9000140f9085c40f9000140f9e00200b4151c40f9b50200b4b81240f9780200b4a11640f9e00317aae2031faabcb14894c0010035c00201f0000043f978daf297c80201f0080143f9020140f9e00318aae10317aa0f721794800000b4081840f9480000b4f40300aaf76342a9f35741a9fd7bc3a8c00240f9c0035fd6fd7bbda9f55b01a9f76302a9f50300aaf60301aad7feff97000200b4f70300aac00201f0008c45f95edaf297602241f9400100b4c80201f0088d45f9010140f9ba303594a00000b4e10317aae2031faa1a450694a00000b5e00315aae10316aae2031faac4b0f797f76342a9f55b41a9fd7bc3a8c0035fd6",
        ),
        NativeSite(
            "SettingsSlice.HandleOnClickJukebox: music list",
            "fe0f1ef8f44f01a933230190940b01b068aa6b39",
            0,
            "d25d0414",
        ),
        NativeSite(
            "SettingsSlice.HandleOnClickCountry: stage list",
            "fe0f1ef8f44f01a933230190940b01b068a66b39",
            0,
            "f45d0414",
        ),
        NativeSite(
            "SettingsSlice.HandleOnClickCountry: init the boombox view name",
            "006443f96639f7972800805268a62b39",
            0,
            "006843f9",
        ),
        NativeSite(
            "SettingsSlice.HandleOnClickCountry: open the boombox view",
            "086543f9f44f41a9e2031faae3031faa",
            0,
            "086943f9",
        ),
        NativeSite(
            "ChangeMusicSlice.OnPrepare: highlight the saved stage",
            "082440f9e00313aa688e00f9f44f41a9",
            0,
            "8b760494",
        ),
        NativeSite(
            "ChangeMusicSlice.RefreshList: music or stage entries",
            "59000094c0070036fd0a40f9080c0190",
            0,
            "28760494",
        ),
        NativeSite(
            "ChangeMusicSlice.HandleOnSelectMusic: travel to the stage",
            "fe57bea9f44f01a9552301d0a8ca6a39",
            0,
            "bb750414",
        ),
        NativeSite(
            "SceneLoadingDefault.Load: start in the saved stage",
            "26ae0a94c80240f9085d40f9080540f9",
            0,
            "b4fc0894",
        ),
        NativeSite(
            "BaseRunnerSceneInfo.GetOrCreateFromScene: start in the saved stage",
            "288c0a94880240f9f50300aae00308aa",
            0,
            "b6da0894",
        ),
        NativeSite(
            "MainRunnerSceneContext.GetThemeInfoToLoad: start in the saved stage",
            "e6880a94881401b0087d42f9f40300aa",
            0,
            "74d70894",
        ),
        NativeSite(
            "MainRunnerSceneContext.GetThemeInfoToLoad: saved stage over the scene info",
            "d40a40f9d71240f9c86200910e000014",
            0,
            "95d70894",
        ),
        NativeSite(
            "FreeTokenBoxPromotionMenuButton.HandleClickActionButton: guard list",
            "fe0f1ef8f44f01a9d3240190340d01b0",
            0,
            "f82d0514",
        ),
        NativeSite(
            "FreeTokenBoxPromotionMenuButton: init the boombox view name",
            "600d01f0007c41f95109f89728008052",
            0,
            "800d0190006843f9",
        ),
        NativeSite(
            "FreeTokenBoxPromotionMenuButton: open the boombox view",
            "680d01f0087d41f9f44f41a9e2031faa",
            0,
            "880d0190086943f9",
        ),
        NativeSite(
            "ThemeLoading..ctor: also load the picked guard",
            "1f77201480dffb97fe0f1df8f65701a9",
            0,
            "42040914",
        ),
        NativeSite(
            "ChaserBehaviour.PrepareChasers: use the picked guard",
            "c00240f9753a40f908e040b948000035",
            0,
            "2d4c0994",
        ),
        NativeSite(
            "SettingsSlice.OnPrepare: show the stage in the country row",
            "b415fc97d42b00b4220340f9e10300aa",
            0,
            "d7640494",
        ),
    ),
)

/** Event, mode and duplicate cities that make no sense as a normal stage. */
private val NOT_STAGES = setOf(
    "subwaycityfloorislava", "subwaycityplantinvasion", "brawlstars_race", "subwaypvp", "sanfrancisco_challenge",
    "hauntedhood_trick_or_treat",
)

internal const val STAGE_KEY_PREFIX = "stage:"
internal const val GUARD_KEY_PREFIX = "guard:"

@Suppress("unused")
val subwayStageSelectorPatch = rawResourcePatch(
    name = "Subway Surfers Stage Selector",
    description = "Turns the Country row in Settings into a stage picker: it opens a list of every stage (city) " +
        "the game can load, including backported ones, and the chosen stage loads right away and stays selected " +
        "after a restart. The main menu's free Token Box button becomes a guard picker: the guard (and dog) of the " +
        "chosen stage chases you on every stage. Stages that are not built into the APK download from SYBO's CDN " +
        "when first picked.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_SUBWAYSURF_3_42_2)
    dependsOn(subwayBuiltinGamedataOnlyPatch)

    val builtinOnly by booleanOption(
        key = "builtinOnly",
        default = false,
        title = "Only built-in stages",
        description = "List only the stages whose theme is inside the APK, so every entry works offline.",
    )

    execute {
        applyNativeSites(get("lib/arm64-v8a/libil2cpp.so", true), SITES)
    }

    // After the backport patches, so their stages are listed too.
    finalize {
        val files = PatchedApkFiles { path -> get(path, true) }
        val game = TowerGamedata(files)
        val catalog = AddressablesCatalog(files.read(AddressablesImporter.CATALOG) ?: error("catalog.json not found"))
        val cities = game.read("cities").getAsJsonObject("cities")

        fun themeBundles(key: String): List<Int>? {
            val k = catalog.keyOf(key) ?: return null
            return catalog.buckets[k].filter { !catalog.isBundle(it) }.flatMap { catalog.dependencies(it) }
                .filter { catalog.fileName(it).startsWith("themes-") }
        }

        class Stage(val id: String, val name: String, val builtin: Boolean)
        val seen = HashSet<String>()
        val stages = mutableListOf<Stage>()
        for (id in cities.keySet().sorted()) {
            if (id in NOT_STAGES) continue
            val city = cities.getAsJsonObject(id)
            val key = city.get("addressablesKey")?.asString ?: "${id}_config"
            val themes = themeBundles(key)?.takeIf { it.isNotEmpty() } ?: continue
            if (!seen.add(key)) continue
            val builtin = themes.all { catalog.internalId(it).startsWith(AddressablesCatalog.RUNTIME_PATH) }
            if (builtinOnly == true && !builtin) continue
            val name = city.get("name")?.takeIf { !it.isJsonNull }?.asString ?: "cities.$id.name"
            stages += Stage(id, name, builtin)
        }
        // Built-in stages first, then the ones that download.
        val ordered = stages.filter { it.builtin } + stages.filter { !it.builtin }

        val general = game.read("general")
        val old = general.getAsJsonArray("availableMusic") ?: JsonArray()
        val music = JsonArray()
        old.forEach { e ->
            val key = e.asJsonObject.get("key")?.takeIf { !it.isJsonNull }?.asString
            if (key == null || !(key.startsWith(STAGE_KEY_PREFIX) || key.startsWith(GUARD_KEY_PREFIX))) music.add(e)
        }
        fun entry(key: String, name: String) =
            JsonObject().apply { addProperty("active", true); addProperty("key", key); addProperty("name", name) }
        ordered.forEach { s -> music.add(entry(STAGE_KEY_PREFIX + s.id, s.name)) }
        // "guard:default" matches no city, so each stage keeps its own guard.
        music.add(entry(GUARD_KEY_PREFIX + "default", "ui.songTitles.default"))
        ordered.forEach { s -> music.add(entry(GUARD_KEY_PREFIX + s.id, s.name)) }
        general.add("availableMusic", music)
        game.write("general", general)
        game.save()
        println("[stage-selector] ${ordered.size} stages (${ordered.count { it.builtin }} built in): ${ordered.joinToString { it.id }}")
    }
}
