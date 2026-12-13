package app.morphe.extension.pinterest;

/**
 * Interruttore runtime per la patch "Disable save sounds".
 *
 * <p>Il bytecode del lettore di suoni ({@code run()V} offuscato) chiama {@link #isEnabled()} in
 * testa: se l'utente ha acceso l'interruttore, il {@code run()} esce subito e nessun effetto
 * sonoro viene creato o suonato.
 */
public final class SaveSounds {

    private SaveSounds() {}

    /** @return true se l'utente vuole zittire i suoni di salvataggio/azione. */
    public static boolean isEnabled() {
        return MorpheSettingsStore.isSaveSoundsDisabled();
    }
}
