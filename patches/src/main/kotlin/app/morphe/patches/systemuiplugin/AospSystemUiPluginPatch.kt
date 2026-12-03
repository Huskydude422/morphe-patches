package app.morphe.patches.systemuiplugin

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element
import org.w3c.dom.Node

/*
 * How the "System UI Plug-in" (com.aosp.mod) restores AOSP parts on HyperOS
 * -------------------------------------------------------------------------
 * The app is an old copy of Xiaomi's own SystemUI plug-in (miui.systemui.plugin) renamed to
 * com.aosp.mod. None of its code runs. SystemUI finds plug-ins with
 * PackageManager.queryIntentServices(<plugin action>) and, for every plug-in slot that only
 * takes one plug-in, gives up when more than one app answers:
 *
 *     if (result.size() > 1 && !mAllowMultiple) { Log.w(TAG, "Multiple plugins found for " ...); return; }
 *     (com.android.systemui.shared.plugins.PluginActionManager.handleQueryPlugins)
 *
 * With both Xiaomi's plug-in and com.aosp.mod answering, neither is loaded and SystemUI falls
 * back to its built-in AOSP implementation. That is why the volume panel and power menu turn
 * AOSP.
 *
 * The old app blocked every slot it had a service for, including
 * PLUGIN_NOTIFICATION_ASSISTANT, the focus-notification plug-in that turns apps'
 * "miui.focus.param" notifications into HyperIsland / focus notifications. With that slot
 * blocked, those apps lose their island. It also exported copies of Xiaomi's plug-in
 * activities (volume safety warning, MiPlay, wireless charging...), so the system could pick
 * the old, broken copy for those intents.
 *
 * This patch turns the app into a clean blocker: only the slots you choose are blocked,
 * every other service, activity and provider is removed, and by default it installs as a
 * normal app. A blocker does not need to be loaded or signed by Xiaomi, only to be found.
 */

private data class PluginSlot(
    val key: String,
    val action: String,
    val title: String,
    val description: String,
    val blockByDefault: Boolean,
)

private val PLUGIN_SLOTS = listOf(
    PluginSlot(
        "blockVolume", "com.android.systemui.action.PLUGIN_VOLUME",
        "AOSP volume panel",
        "Block Xiaomi's volume dialog plug-in so SystemUI shows the AOSP volume panel.",
        true,
    ),
    PluginSlot(
        "blockPowerMenu", "com.android.systemui.action.PLUGIN_GLOBAL_ACTIONS",
        "AOSP power menu",
        "Block Xiaomi's power menu plug-in so SystemUI shows the AOSP power menu.",
        true,
    ),
    PluginSlot(
        "blockControlCenter", "com.android.systemui.action.PLUGIN_MIUI_CONTROL_CENTER",
        "Block the control center plug-in (experimental)",
        "The old app blocked this. HyperOS then uses whatever control center or quick " +
            "settings fallback is built into SystemUI. It may change nothing, or it may break " +
            "the control center.",
        false,
    ),
    PluginSlot(
        "blockQsTiles", "com.android.systemui.action.PLUGIN_MIUI_QS_TILE",
        "Block Xiaomi's extra quick settings tiles",
        "The old app blocked this, which removes Xiaomi-only tiles (e.g. wireless charging, " +
            "hearing assist).",
        false,
    ),
    PluginSlot(
        "blockMiPlay", "com.android.systemui.action.PLUGIN_MIPLAY",
        "Block MiPlay media output",
        "The old app blocked this, which removes Xiaomi's MiPlay / media output panel.",
        false,
    ),
    PluginSlot(
        "blockFocusNotifications", "com.android.systemui.action.PLUGIN_NOTIFICATION_ASSISTANT",
        "Block focus notifications (breaks HyperIsland)",
        "The old app blocked this. That is what breaks HyperIsland / focus notifications for " +
            "apps that use them. Leave off.",
        false,
    ),
    PluginSlot(
        "blockUnimportantNotifications", "miui.notification.action.PLUGIN_SDK_UNIMPORTANT",
        "Block the unimportant-notification filter",
        "The old app blocked this.",
        false,
    ),
    PluginSlot(
        "blockNotificationStats", "miui.notification.action.PLUGIN_NOTIFICATION_STAT",
        "Block notification statistics",
        "The old app blocked this. Only affects Xiaomi's notification analytics.",
        false,
    ),
)

private const val PACKAGE = "com.aosp.mod"

private val AOSP_SYSTEMUI_PLUGIN_COMPATIBILITY = Compatibility(
    name = "System UI Plug-in (AOSP mod)",
    packageName = PACKAGE,
    apkFileType = ApkFileType.APK,
    appIconColor = 0x3DDC84,
    targets = listOf(AppTarget(version = "1.0", versionCode = 10)),
)

private const val ANDROID_NAME = "android:name"

@Suppress("unused")
val aospSystemUiPluginPatch = resourcePatch(
    name = "AOSP SystemUI plug-in blocker",
    description = "Turns the old \"System UI Plug-in\" into a clean blocker: pick which HyperOS " +
        "SystemUI plug-ins to block so SystemUI falls back to AOSP (volume panel and power menu " +
        "by default). Focus notifications are no longer blocked, which fixes HyperIsland.",
    default = true,
) {
    compatibleWith(AOSP_SYSTEMUI_PLUGIN_COMPATIBILITY)

    val slotOptions = PLUGIN_SLOTS.associateWith { slot ->
        booleanOption(
            key = slot.key,
            default = slot.blockByDefault,
            title = slot.title,
            description = slot.description,
            required = false,
        )
    }

    val installAsNormalApp = booleanOption(
        key = "installAsNormalApp",
        default = true,
        title = "Install as a normal app",
        description = "Drop android.uid.system and the platform permissions the old app " +
            "re-declared, so the blocker installs without a signature-check bypass. A blocker " +
            "only has to be found, not loaded. Turn off only if your ROM hides normal apps' " +
            "services from SystemUI.",
        required = false,
    )

    execute {
        val blocked = slotOptions.filter { (_, option) -> option.value == true }.keys.map { it.action }.toSet()
        if (blocked.isEmpty()) throw PatchException("Choose at least one SystemUI plug-in to block")

        var keptServices = 0
        var removedComponents = 0
        document("AndroidManifest.xml").use { document ->
            val manifest = document.documentElement
            val application = document.getElementsByTagName("application").item(0) as Element

            application.childElements().forEach { component ->
                when (component.tagName) {
                    "service" -> {
                        val actions = component.intentActions()
                        // Keep a service only for actions we block; trim the rest of its filters.
                        val keep = actions.any { it in blocked }
                        if (!keep) {
                            application.removeChild(component)
                            removedComponents++
                            return@forEach
                        }
                        component.trimIntentFilters(blocked)
                        component.setAttribute("android:exported", "true")
                        component.setAttribute("android:enabled", "true")
                        keptServices++
                    }
                    // Copies of Xiaomi's plug-in activities, the bug-report provider and androidx
                    // startup: none are needed to block a slot, and the activities shadow the
                    // real plug-in's ones.
                    "activity", "activity-alias", "provider", "receiver" -> {
                        application.removeChild(component)
                        removedComponents++
                    }
                }
            }

            // Every blocked slot must be answered, even ones the old app had no service for.
            val answered = application.childElements()
                .filter { it.tagName == "service" }
                .flatMap { it.intentActions() }
                .toSet()
            (blocked - answered).forEach { action ->
                application.appendChild(document.blockerService(action))
                keptServices++
            }

            if (installAsNormalApp.value != false) {
                manifest.removeAttribute("android:sharedUserId")
                manifest.childElements()
                    .filter { it.tagName == "permission" }
                    .filter { !it.getAttribute(ANDROID_NAME).startsWith("$PACKAGE.") }
                    .forEach {
                        manifest.removeChild(it)
                        removedComponents++
                    }
            }
        }

        if (keptServices == 0) throw PatchException("No blocker services were written")
        println(
            "[AOSP SystemUI] blocking ${blocked.size} slot(s): " +
                blocked.joinToString { it.substringAfterLast('.') } +
                "; removed $removedComponents component(s)",
        )
    }
}

private fun Element.childElements(): List<Element> {
    val out = mutableListOf<Element>()
    val nodes = childNodes
    for (i in 0 until nodes.length) {
        val node = nodes.item(i)
        if (node.nodeType == Node.ELEMENT_NODE) out += node as Element
    }
    return out
}

private fun Element.intentActions(): List<String> =
    childElements()
        .filter { it.tagName == "intent-filter" }
        .flatMap { filter -> filter.childElements().filter { it.tagName == "action" } }
        .map { it.getAttribute(ANDROID_NAME) }

private fun Element.trimIntentFilters(blocked: Set<String>) {
    childElements().filter { it.tagName == "intent-filter" }.forEach { filter ->
        filter.childElements()
            .filter { it.tagName == "action" && it.getAttribute(ANDROID_NAME) !in blocked }
            .forEach { filter.removeChild(it) }
        if (filter.childElements().none { it.tagName == "action" }) removeChild(filter)
    }
}

/** A plug-in service only has to exist for the slot's action; this class never runs. */
private fun org.w3c.dom.Document.blockerService(action: String): Element =
    createElement("service").apply {
        // Unique, never-started class name: Android only resolves it if the service is started.
        setAttribute(ANDROID_NAME, "$PACKAGE.Blocker_" + action.substringAfterLast('.'))
        setAttribute("android:exported", "true")
        setAttribute("android:enabled", "true")
        appendChild(
            createElement("intent-filter").apply {
                appendChild(createElement("action").apply { setAttribute(ANDROID_NAME, action) })
            },
        )
    }
