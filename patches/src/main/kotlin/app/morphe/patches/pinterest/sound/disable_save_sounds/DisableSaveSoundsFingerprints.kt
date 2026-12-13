package app.morphe.patches.pinterest.sound.disable_save_sounds

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

// Il suono "pin salvato" (e gli altri effetti brevi: click, completato) è suonato da un piccolo
// Runnable offuscato. Su 14.47.0 è `Lxfe;->run()V`: costruisce uno o più `MediaPlayer` con
// `MediaPlayer.create(Context, int)` — l'int è l'id di una risorsa `raw` — e li fa partire con
// `start()`. Il gestore che lo mette in coda (`Lzfe;->e`/`->g`) e i suoi chiamanti cambiano nome a
// ogni build; il Runnable no, perché la coppia `create`+`start` di `MediaPlayer` è il suo mestiere.
//
// Non si vincola la classe (è offuscata) né si contano le chiamate (una versione potrebbe suonare
// un solo effetto): basta un `run()V` senza parametri che crei e faccia partire un `MediaPlayer`.
// Se un domani più Runnable combaciassero, `matchAllOrNull` li aggancia tutti e l'hook, essendo
// una semplice uscita anticipata, resta corretto su ciascuno.

/**
 * Il `run()V` che suona gli effetti sonori di Pinterest.
 *
 * <p>Ancorato al comportamento, non al nome: un `run()` senza argomenti che chiama sia
 * `MediaPlayer.create(Context, int)` sia `MediaPlayer.start()`. È la firma di un lettore di suoni
 * e nient'altro nell'app la condivide.
 */
internal object SaveSoundPlayerFingerprint : Fingerprint(
    name = "run",
    returnType = "V",
    parameters = emptyList(),
    custom = { method, _ ->
        var create = false
        var start = false
        method.implementation?.instructions?.forEach { instruction ->
            val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            if (reference != null && reference.definingClass == "Landroid/media/MediaPlayer;") {
                when (reference.name) {
                    "create" -> create = true
                    "start" -> start = true
                }
            }
        }
        create && start
    },
)
