package app.subwaysurf.patches.backport

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.io.File

/**
 * Copies hoverboards and profile items (portraits, frames, backgrounds) from a newer build of the game into an
 * older one, the same way [CharacterBackporter] copies characters.
 *
 * Boards, in 3.42.2:
 *  - tower/gamedata/boards.json   boards.<id> = { id, priority, defaultVariation{ referenceId "<id>.default",
 *                                 unlockProduct }, upgrades[{ id, variation{ referenceId "<id>.<upgrade>", ... } }] }
 *  - tower/gamedata/products.json products of type Hoverboard
 *  - bundles boards-(builtin|remote)_assets_board_<id>_menu|run|thumbnail, ..._<id>_common, ..._upgrade_<id>_<upgrade>
 *    and boardspreviews-..._<id>_<variation>_preview_big
 * Profile items:
 *  - tower/gamedata/playerprofile.json profilePortraits / profileFrames / profileBackgrounds.<id> = { id, priority }
 *  - products of type ProfilePortrait / ProfileFrame
 *  - bundles playerprofile-(builtin|remote)_assets_<id> (portraits) and ..._<id>_config (frames)
 */
internal class ItemBackporter(
    private val target: ApkFiles,
    private val donor: ApkFiles,
    private val log: (String) -> Unit,
    private val remoteBundles: File? = null,
    private val updateLocalization: Boolean = true,
    /** Also add upgrades the donor has for boards this version already has (the board switches to the donor's bundles). */
    private val addNewUpgrades: Boolean = true,
    /** List new boards in the board screen (the shop's "boards" group). */
    private val showInBoardScreen: Boolean = true,
) {
    class Result(val boards: List<String>, val upgrades: List<String>, val profileItems: List<String>, val skipped: List<String>)

    private lateinit var importer: AddressablesImporter
    private val skipped = mutableListOf<String>()

    /** [boards]: board ids, "all", or "none". */
    fun run(boards: List<String>, profileItems: Boolean): Result {
        val tGame = TowerGamedata(target)
        val dGame = TowerGamedata(donor)
        log("Target gamedata ${tGame.version}, donor gamedata ${dGame.version}")
        importer = AddressablesImporter(target, donor, log, remoteBundles)

        val tProductsFile = tGame.read("products")
        val tProducts = tProductsFile.getAsJsonObject("products")
        val dProducts = dGame.read("products").getAsJsonObject("products")
        val forced = HashSet<Int>()
        val replacing = HashSet<Int>()
        val productIds = LinkedHashSet<String>()
        val references = HashSet<String>()

        // ---- boards ----
        val tBoardsFile = tGame.read("boards")
        val tBoards = tBoardsFile.getAsJsonObject("boards")
        val dBoards = dGame.read("boards").getAsJsonObject("boards")
        val newBoards = mutableListOf<String>()
        val newUpgrades = mutableListOf<String>() // "<id>.<upgrade>"
        val skipBoards = boards.any { it.equals("none", true) }
        if (!skipBoards) {
            val wanted = if (boards.isEmpty() || boards.any { it.equals("all", true) }) {
                dBoards.keySet().filter { !tBoards.has(it) || (addNewUpgrades && missingUpgrades(tBoards, dBoards, it).isNotEmpty()) }
            } else {
                boards.map { name ->
                    dBoards.keySet().firstOrNull { it.equals(name, ignoreCase = true) }
                        ?: error("Board '$name' is not in the donor's boards.json")
                }
            }
            for (id in wanted) {
                val bundles = boardBundles(id)
                val isNew = !tBoards.has(id)
                val adds = if (isNew) emptyList() else missingUpgrades(tBoards, dBoards, id)
                if (!isNew && (!addNewUpgrades || adds.isEmpty())) { log("Skipping board $id: already in this version"); continue }
                val missing = importer.missingFor(bundles)
                if (missing.isNotEmpty()) { skip("board $id", missing); continue }
                forced += bundles
                val board = dBoards.getAsJsonObject(id)
                if (isNew) {
                    tBoards.add(id, board.deepCopy())
                    newBoards += id
                    variations(board).forEach { (ref, product) -> references += ref; product?.let(productIds::add) }
                } else {
                    // New upgrades live in the donor's <id>_common bundle, so the whole board switches to the
                    // donor's bundles (this version's copy can't be loaded next to it).
                    replacing += bundles
                    mergeUpgrades(tBoards.getAsJsonObject(id), board)
                    for (u in adds) {
                        val v = u.getAsJsonObject("variation")
                        val ref = v.get("referenceId")?.asString ?: "$id.${u.get("id").asString}"
                        references += ref; newUpgrades += ref
                        v.get("unlockProduct")?.asString?.let(productIds::add)
                    }
                }
            }
        }

        // ---- profile items ----
        val newProfileItems = mutableListOf<String>()
        val tProfileFile = if (profileItems) tGame.read("playerprofile") else null
        if (tProfileFile != null) {
            val dProfile = dGame.read("playerprofile")
            for (kind in PROFILE_KINDS) {
                val t = tProfileFile.getAsJsonObject(kind) ?: JsonObject().also { tProfileFile.add(kind, it) }
                val d = dProfile.getAsJsonObject(kind) ?: continue
                for ((id, item) in d.entrySet()) {
                    if (t.has(id)) continue
                    val bundles = importer.bundlesWhere { profileBundle(it, id) }
                    if (bundles.isEmpty()) { log("Skipping $id: the donor has no bundle for it"); skipped += id; continue }
                    val missing = importer.missingFor(bundles)
                    if (missing.isNotEmpty()) { skip(id, missing); continue }
                    forced += bundles
                    t.add(id, item.deepCopy())
                    newProfileItems += id
                    references += id
                    if (dProducts.has(id)) productIds += id
                }
            }
        }

        if (skipped.isNotEmpty()) log("Skipped ${skipped.size} (bundles missing from the donor): ${skipped.joinToString()}")
        if (newBoards.isEmpty() && newUpgrades.isEmpty() && newProfileItems.isEmpty()) {
            log("Nothing to backport")
            return Result(emptyList(), emptyList(), emptyList(), skipped)
        }

        // Products: the unlock products above, and any product whose items include one of the new things.
        for ((pid, product) in dProducts.entrySet()) {
            val items = product.asJsonObject.getAsJsonArray("items") ?: continue
            if (items.any { it.asJsonObject.get("id")?.asString in references }) productIds += pid
        }
        var addedProducts = 0
        for (pid in productIds) {
            val product = dProducts.get(pid)
            if (product == null) log("Warning: donor has no product '$pid'")
            else if (!tProducts.has(pid)) { tProducts.add(pid, product.deepCopy()); addedProducts++ }
        }
        log("Adding ${newBoards.size} boards, ${newUpgrades.size} board upgrades, ${newProfileItems.size} profile items, $addedProducts products")

        // 3.42.2's board screen lists only the shop's "boards" group, owned boards and boards on sale.
        val tShopFile = if (showInBoardScreen && newBoards.isNotEmpty()) tGame.read("shop") else null
        tShopFile?.getAsJsonArray("groups")?.map { it.asJsonObject }?.firstOrNull { it.get("id")?.asString == "boards" }
            ?.getAsJsonArray("products")?.let { group ->
                val present = group.map { it.asString }.toMutableSet()
                var listed = 0
                for (id in newBoards) {
                    val product = dBoards.getAsJsonObject(id).getAsJsonObject("defaultVariation")?.get("unlockProduct")?.asString ?: continue
                    if (tProducts.has(product) && present.add(product)) { group.add(product); listed++ }
                }
                log("Listed $listed new boards in the board screen")
            }

        log("Donor bundles for the selection: ${forced.size} (${replacing.size} replacing this version's)")
        log("Imported ${importer.import(forced, replacing)} addressable assets")
        if (updateLocalization) importer.replaceLocalization()

        if (!skipBoards) tGame.write("boards", tBoardsFile)
        if (tProfileFile != null) tGame.write("playerprofile", tProfileFile)
        tGame.write("products", tProductsFile)
        if (tShopFile != null) tGame.write("shop", tShopFile)
        tGame.save()
        importer.save()
        log("Copied ${importer.copied} bundles into the APK, ${importer.remote} left to download from SYBO's CDN")
        return Result(newBoards, newUpgrades, newProfileItems, skipped)
    }

    private fun skip(what: String, missing: Collection<String>) {
        skipped += what
        log("Skipping $what: the donor lacks ${missing.size} built-in bundle(s), e.g. ${missing.first()}")
    }

    /** The donor bundles of a board: its models, upgrades and previews. */
    private fun boardBundles(id: String): Set<Int> {
        val b = id.lowercase()
        return importer.bundlesWhere { name ->
            val m = BOARD_BUNDLE.find(name) ?: return@bundlesWhere false
            val rest = m.groupValues[2]
            rest.startsWith("board_${b}_") || rest.startsWith("upgrade_${b}_") || rest.startsWith("${b}_")
        }
    }

    private fun profileBundle(name: String, id: String): Boolean {
        val m = PROFILE_BUNDLE.find(name) ?: return false
        val rest = m.groupValues[1]
        return rest.equals(id, true) || rest.equals("${id}_config", true)
    }

    /** (referenceId, unlockProduct) of a board's default variation and upgrades. */
    private fun variations(board: JsonObject): List<Pair<String, String?>> {
        val id = board.get("id").asString
        val out = mutableListOf<Pair<String, String?>>()
        board.getAsJsonObject("defaultVariation")?.let {
            out += (it.get("referenceId")?.asString ?: "$id.default") to it.get("unlockProduct")?.asString
        }
        board.getAsJsonArray("upgrades")?.forEach { u ->
            val v = u.asJsonObject.getAsJsonObject("variation") ?: return@forEach
            out += (v.get("referenceId")?.asString ?: "$id.${u.asJsonObject.get("id").asString}") to v.get("unlockProduct")?.asString
        }
        return out
    }

    private fun missingUpgrades(t: JsonObject, d: JsonObject, id: String): List<JsonObject> {
        val have = t.getAsJsonObject(id)?.getAsJsonArray("upgrades")?.map { it.asJsonObject.get("id").asString }?.toSet()
            ?: return emptyList()
        return d.getAsJsonObject(id).getAsJsonArray("upgrades")?.map { it.asJsonObject }?.filter { it.get("id").asString !in have }
            ?: emptyList()
    }

    /** Adds the donor's upgrades to [target], in the donor's order; upgrades only this version has stay after them. */
    private fun mergeUpgrades(target: JsonObject, donor: JsonObject) {
        val have = target.getAsJsonArray("upgrades")?.map { it.asJsonObject } ?: emptyList()
        val haveIds = have.map { it.get("id").asString }.toSet()
        val donorList = donor.getAsJsonArray("upgrades")?.map { it.asJsonObject } ?: emptyList()
        val order = donorList.map { it.get("id").asString }
        val merged = (have + donorList.filter { it.get("id").asString !in haveIds }.map { it.deepCopy() })
            .sortedBy { u -> order.indexOf(u.get("id").asString).let { if (it < 0) Int.MAX_VALUE else it } }
        target.add("upgrades", JsonArray().apply { merged.forEach { add(it) } })
    }

    companion object {
        val PROFILE_KINDS = listOf("profilePortraits", "profileFrames", "profileBackgrounds")
        private val BOARD_BUNDLE = Regex("^(boards|boardspreviews|boardicons)-(?:builtin|remote)_assets_(.+)$")
        private val PROFILE_BUNDLE = Regex("^playerprofile-(?:builtin|remote)_assets_(.+)_[0-9a-f]{32}\\.bundle$")
    }
}
