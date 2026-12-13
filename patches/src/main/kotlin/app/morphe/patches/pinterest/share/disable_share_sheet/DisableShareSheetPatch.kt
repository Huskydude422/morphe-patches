package app.morphe.patches.pinterest.share.disable_share_sheet

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.pinterest.share.system_share_sheet.SharesheetAppListConstructorFingerprint
import app.morphe.patches.shared.Constants.COMPATIBILITY_PINTEREST
import app.morphe.patches.shared.PatchLog
import app.morphe.patches.shared.addInstructionsAfterSuperConstructor

private const val EXTENSION_CLASS = "Lapp/morphe/extension/pinterest/ShareSheetHider;"

private const val PATCH_NAME = "Disable in-app share sheet"

/**
 * Chiude il foglio di condivisione interno di Pinterest appena compare — quello che si apre, fra
 * l'altro, dopo aver scaricato un'immagine.
 *
 * L'hook è **sempre** iniettato (`default = true`), ma l'interruttore della schermata Morphe è
 * **spento** per default: la patch toglie una schermata dell'app, quindi chi non la accende non
 * nota nulla.
 *
 * ### Dove ci si aggancia, e perché lì
 *
 * Allo stesso costruttore usato da "Use the system share sheet":
 * {@code com.pinterest.feature.sharesheet.view.SharesheetModalAppListView}, la striscia di icone
 * di app dentro il foglio interno. È inflatata dagli XML di layout, quindi R8 non ne accorcia il
 * nome — l'ancora più stabile per il foglio, il cui contenitore cambia nome a ogni versione. Dopo
 * il costruttore della superclasse (quando l'oggetto è inizializzato e ancora in `p0`) si passa la
 * view a {@code ShareSheetHider}, che con `View.post` aspetta che il foglio sia montato e poi lo
 * chiude riusando la stessa logica collaudata di {@code SystemShareSheet}.
 *
 * ### Rapporto con "Use the system share sheet"
 *
 * Le due patch si agganciano allo stesso punto ma non litigano: quando questo interruttore è
 * acceso, {@code SystemShareSheet} si fa da parte (non apre il foglio di sistema) e lascia che sia
 * {@code ShareSheetHider} a chiudere il foglio — così non si rischia una doppia chiusura.
 */
@Suppress("unused")
val disableShareSheetPatch = bytecodePatch(
    name = PATCH_NAME,
    description = "Closes Pinterest's in-app share sheet as soon as it appears (for example the " +
        "one that opens after you download an image), when the matching Morphe setting is enabled.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PINTEREST)
    extendWith("extensions/extension.mpe")

    execute {
        val matches = SharesheetAppListConstructorFingerprint.matchAllOrNull()
        if (matches.isNullOrEmpty()) {
            PatchLog.warn(
                PATCH_NAME,
                "SharesheetModalAppListView not found: the in-app share sheet is NOT disabled.",
            )
            return@execute
        }

        var hooked = 0
        for (match in matches) {
            val method = match.method
            try {
                method.addInstructionsAfterSuperConstructor(
                    "invoke-static/range { p0 .. p0 }, " +
                        "$EXTENSION_CLASS->hookShareSheet(Ljava/lang/Object;)V",
                )
                hooked++
                PatchLog.hooked(PATCH_NAME, method, "share sheet app list, after super()")
            } catch (e: IllegalStateException) {
                // Un costruttore che delega a un altro dello stesso oggetto non chiama super().
                PatchLog.info(
                    PATCH_NAME,
                    "${method.definingClass}-><init> has no super() call: skipped",
                )
            }
        }
        PatchLog.info(PATCH_NAME, "hooked $hooked share sheet constructor(s)")
    }
}
