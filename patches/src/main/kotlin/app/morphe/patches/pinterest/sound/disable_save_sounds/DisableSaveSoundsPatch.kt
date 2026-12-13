package app.morphe.patches.pinterest.sound.disable_save_sounds

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.Constants.COMPATIBILITY_PINTEREST
import app.morphe.patches.shared.PatchLog
import app.morphe.patches.shared.returnVoidWhen

private const val EXTENSION_CLASS = "Lapp/morphe/extension/pinterest/SaveSounds;"

private const val PATCH_NAME = "Disable save sounds"

/**
 * Silenzia gli effetti sonori che Pinterest suona quando si salva un pin su una bacheca o si
 * compie un'azione simile.
 *
 * L'hook è **sempre** iniettato (`default = true`), ma l'interruttore della schermata Morphe è
 * **spento** per default: la patch toglie un suono dell'app, non cambia la strada con cui ci si
 * arriva, quindi chi non la accende non sente alcuna differenza.
 *
 * ### Dove ci si aggancia, e perché lì
 *
 * Il lettore di suoni è un `run()V` che crea un `MediaPlayer` da una risorsa `raw` e lo fa
 * partire (vedi {@link SaveSoundPlayerFingerprint}). Ci si mette un'uscita anticipata in testa:
 * quando l'interruttore è acceso, il `run()` esce prima di toccare `MediaPlayer`, così nessun
 * effetto viene né creato né suonato. Non si tocca il gestore che lo mette in coda, perché il
 * resto di quel codice (logica, telemetria) non c'entra con il suono e va lasciato correre.
 *
 * `returnVoidWhen` controlla che il frame abbia un registro libero oltre ai parametri prima di
 * iniettare; un `run()` senza locali liberi (improbabile qui) viene saltato con un avviso invece
 * di sovrascrivere un registro vivo.
 */
@Suppress("unused")
val disableSaveSoundsPatch = bytecodePatch(
    name = PATCH_NAME,
    description = "Silences the sound effects Pinterest plays when you save a Pin to a board or " +
        "perform a similar action, when the matching Morphe setting is enabled.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PINTEREST)
    extendWith("extensions/extension.mpe")

    execute {
        val matches = SaveSoundPlayerFingerprint.matchAllOrNull()
        if (matches.isNullOrEmpty()) {
            PatchLog.warn(
                PATCH_NAME,
                "no sound player found (a run() that calls MediaPlayer.create + start): " +
                    "save sounds are NOT silenced.",
            )
            return@execute
        }

        var hooked = 0
        for (match in matches) {
            val method = match.method
            val injected = method.returnVoidWhen(
                "invoke-static { }, $EXTENSION_CLASS->isEnabled()Z",
            )
            if (injected) {
                hooked++
                PatchLog.hooked(PATCH_NAME, method, "sound player run()")
            } else {
                PatchLog.warn(
                    PATCH_NAME,
                    "${method.definingClass}->${method.name} has no free local register: skipped.",
                )
            }
        }

        if (hooked == 0) {
            PatchLog.warn(PATCH_NAME, "a sound player was found but none could be hooked.")
        } else {
            PatchLog.info(PATCH_NAME, "hooked $hooked sound player(s)")
        }
    }
}
