package app.subwaysurf.patches.backport

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.io.File

/**
 * Copies characters (gamedata + Addressables content) from a newer build of the game into an older one.
 *
 * What a character is made of, in 3.42.2:
 *  - tower/gamedata/characters.json  characters.<id> = { id, priority, outfits[{ id, referenceId, unlockProduct, ... }] }
 *  - tower/gamedata/products.json    products.<unlockProduct> = price and items[{ id: "<id>.<outfit>", type: Character }]
 *  - aa/catalog.json                 addresses "<id>_<outfit>_outfit_config", "<id>_<outfit>_preview_big", ...
 *                                    loaded from bundles named characters|characterpreviews|characterposes-
 *                                    (builtin|remote)_assets_<id>_..., which in turn depend on shared bundles
 *                                    (monoscripts, shaders, common animations).
 *  - aa/Android/<name>.bundle          the built-in bundles; "remote" ones come from sybo:// (SYBO's CDN).
 */
internal class CharacterBackporter(
    private val target: ApkFiles,
    private val donor: ApkFiles,
    private val log: (String) -> Unit,
    /** Optional folder with already downloaded remote bundles (UnityCache "Shared" layout or flat files). */
    private val remoteBundles: File? = null,
    private val updateLocalization: Boolean = true,
    private val addNewOutfits: Boolean = false,
    /** List new characters in the character screen (the shop's "characters" group), like the core crew. */
    private val showInCharacterScreen: Boolean = true,
) {
    class Result(
        val characters: List<String>,
        val outfits: List<String>,
        val bundlesCopied: Int,
        val bundlesRemote: Int,
        val skipped: List<String> = emptyList(),
    )

    private lateinit var importer: AddressablesImporter

    fun run(requested: List<String>): Result {
        val tGame = TowerGamedata(target)
        val dGame = TowerGamedata(donor)
        log("Target gamedata ${tGame.version}, donor gamedata ${dGame.version}")

        val tCharsFile = tGame.read("characters")
        val dCharsFile = dGame.read("characters")
        val tChars = tCharsFile.getAsJsonObject("characters")
        val dChars = dCharsFile.getAsJsonObject("characters")

        val wanted: List<String> = if (requested.isEmpty() || requested.any { it.equals("all", true) }) {
            dChars.keySet().filter { id -> !tChars.has(id) || (addNewOutfits && missingOutfits(tChars, dChars, id).isNotEmpty()) }
        } else {
            requested.map { name ->
                dChars.keySet().firstOrNull { it.equals(name, ignoreCase = true) }
                    ?: error("Character '$name' is not in the donor's characters.json")
            }
        }

        importer = AddressablesImporter(target, donor, log, remoteBundles)
        characterBundles = importer.dCat.let { d ->
            importer.bundlesWhere { CHARACTER_BUNDLE.matches(it) }.map { it to CHARACTER_BUNDLE.find(d.fileName(it))!!.groupValues[1] }
        }

        // Decide what to add before changing anything, so a character with missing bundles is skipped whole.
        val newCharacters = mutableListOf<String>()
        val newOutfits = mutableListOf<String>() // "<id>.<outfit>"
        val outfitAdds = LinkedHashMap<String, List<JsonObject>>()
        for (id in wanted) {
            if (!tChars.has(id)) {
                val missing = missingBundlesFor(listOf(id.lowercase() + "_"))
                if (missing.isNotEmpty()) { skip(id, missing); continue }
                newCharacters += id
            } else if (addNewOutfits) {
                val add = missingOutfits(tChars, dChars, id)
                if (add.isEmpty()) continue
                // New outfits live in the donor's <id>_common bundle, which can't be loaded next to this
                // version's copy (same internal name), so the whole character switches to the donor's bundles.
                val missing = missingBundlesFor(listOf(id.lowercase() + "_"))
                if (missing.isNotEmpty()) { skip("$id outfits", missing); continue }
                run {
                    outfitAdds[id] = add
                    add.forEach { newOutfits += "$id.${it.get("id").asString}" }
                }
            } else {
                log("Skipping $id: already in this version")
            }
        }
        if (skipped.isNotEmpty()) log("Skipped ${skipped.size} (bundles missing from the donor): ${skipped.joinToString()}")
        if (newCharacters.isEmpty() && newOutfits.isEmpty()) {
            log("Nothing to backport")
            return Result(emptyList(), emptyList(), 0, 0, skipped)
        }

        for (id in newCharacters) tChars.add(id, dChars.get(id).deepCopy())
        for ((id, add) in outfitAdds) {
            val character = tChars.getAsJsonObject(id)
            val have = character.getAsJsonArray("outfits").map { it.asJsonObject }
            // Keep the donor's outfit order; outfits only this version has stay after them.
            val donorOrder = dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject.get("id").asString }
            val merged = (have + add.map { it.deepCopy() })
                .sortedBy { o -> donorOrder.indexOf(o.get("id").asString).let { if (it < 0) Int.MAX_VALUE else it } }
            character.add("outfits", JsonArray().apply { merged.forEach { add(it) } })
        }

        // Products that unlock the new characters/outfits.
        val tProductsFile = tGame.read("products")
        val dProducts = dGame.read("products").getAsJsonObject("products")
        val tProducts = tProductsFile.getAsJsonObject("products")
        val references = newCharacters.flatMap { id ->
            dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { "$id.${it.asJsonObject.get("id").asString}" }
        } + newOutfits
        val productIds = LinkedHashSet<String>()
        for ((pid, product) in dProducts.entrySet()) {
            val items = product.asJsonObject.getAsJsonArray("items") ?: continue
            if (items.any { it.asJsonObject.get("id")?.asString in references }) productIds += pid
        }
        for (ref in references) {
            val (id, outfit) = ref.split('.', limit = 2)
            dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject }
                .firstOrNull { it.get("id").asString == outfit }?.get("unlockProduct")?.asString?.let { productIds += it }
        }
        var addedProducts = 0
        for (pid in productIds) {
            val product = dProducts.get(pid)
            if (product == null) log("Warning: donor has no product '$pid'")
            else if (!tProducts.has(pid)) { tProducts.add(pid, product.deepCopy()); addedProducts++ }
        }
        log("Adding ${newCharacters.size} characters, ${newOutfits.size} outfits, $addedProducts products")

        // 3.42.2 lists only the shop's "characters" group, owned characters and whatever an event puts on sale,
        // so without this the new characters exist but never show up.
        var listed = 0
        val tShopFile = if (showInCharacterScreen) tGame.read("shop") else null
        tShopFile?.getAsJsonArray("groups")?.map { it.asJsonObject }?.firstOrNull { it.get("id")?.asString == "characters" }
            ?.getAsJsonArray("products")?.let { group ->
                val present = group.map { it.asString }.toMutableSet()
                for (id in newCharacters) {
                    val outfits = dChars.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject }
                    val product = (outfits.firstOrNull { it.get("id").asString == "default" } ?: outfits.firstOrNull())
                        ?.get("unlockProduct")?.asString ?: continue
                    if (tProducts.has(product) && present.add(product)) { group.add(product); listed++ }
                }
            }
        if (tShopFile != null) log("Listed $listed new characters in the character screen")

        // Addressables content.
        val replacedPrefixes = outfitAdds.keys.map { it.lowercase() + "_" }
        val prefixes = newCharacters.map { it.lowercase() + "_" } + replacedPrefixes
        val forced = bundlesFor(prefixes)
        val replacedBundles = bundlesFor(replacedPrefixes)
        log("Donor bundles for the selection: ${forced.size} (${replacedBundles.size} replacing this version's)")
        val assets = importer.import(forced, replacedBundles)
        log("Imported $assets addressable assets")

        if (updateLocalization) importer.replaceLocalization()

        // Write everything back.
        tGame.write("characters", tCharsFile)
        tGame.write("products", tProductsFile)
        if (tShopFile != null) tGame.write("shop", tShopFile)
        tGame.save()
        importer.save()
        log("Copied ${importer.copied} bundles into the APK, ${importer.remote} left to download from SYBO's CDN")
        return Result(newCharacters, newOutfits, importer.copied, importer.remote, skipped)
    }

    private val skipped = mutableListOf<String>()
    private fun skip(what: String, missing: Collection<String>) {
        skipped += what
        log("Skipping $what: the donor lacks ${missing.size} built-in bundle(s), e.g. ${missing.first()}")
    }

    /** Donor character bundles, by the part of their name after "_assets_". */
    private var characterBundles: List<Pair<Int, String>> = emptyList()

    private fun bundlesFor(prefixes: List<String>): Set<Int> =
        characterBundles.filter { (_, rest) -> prefixes.any { rest.startsWith(it) } }.mapTo(HashSet()) { it.first }

    /** Built-in donor bundles the selection would need that can be found neither in the donor nor in the target. */
    private fun missingBundlesFor(prefixes: List<String>): Set<String> = importer.missingFor(bundlesFor(prefixes))

    private fun missingOutfits(t: JsonObject, d: JsonObject, id: String): List<JsonObject> {
        val have = t.getAsJsonObject(id)?.getAsJsonArray("outfits")?.map { it.asJsonObject.get("id").asString }?.toSet()
            ?: return emptyList()
        return d.getAsJsonObject(id).getAsJsonArray("outfits").map { it.asJsonObject }.filter { it.get("id").asString !in have }
    }

    companion object {
        private val CHARACTER_BUNDLE = Regex("^(?:characters|characterpreviews|characterposes)-(?:builtin|remote)_assets_(.+)$")
    }
}
