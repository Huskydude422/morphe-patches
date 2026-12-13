package app.morphe.extension.pinterest;

import android.view.View;

/**
 * Chiude il foglio di condivisione interno di Pinterest appena compare, per la patch
 * "Disable in-app share sheet".
 *
 * <p><b>Dove si aggancia.</b> Allo stesso costruttore di
 * {@code com.pinterest.feature.sharesheet.view.SharesheetModalAppListView} usato da
 * {@link SystemShareSheet}: la striscia di icone di app dentro il foglio interno, un nome di
 * risorsa che R8 non tocca. Il lavoro è rimandato con {@link View#post} perché subito dopo
 * {@code super()} la view è appena nata (campi vuoti, genitori non ancora collegati) e non si
 * potrebbe risalire al foglio da chiudere.
 *
 * <p><b>Cosa fa.</b> Se l'interruttore è acceso, riusa {@link SystemShareSheet#dismissInAppShareSheet(View)}
 * — la stessa chiusura collaudata del foglio di sistema — per nascondere il foglio e chiuderne il
 * fragment. Niente foglio di sistema, nessuna condivisione: la schermata sparisce e basta.
 */
public final class ShareSheetHider {

    private ShareSheetHider() {}

    /**
     * Chiamata dal bytecode subito dopo il costruttore della superclasse di
     * {@code SharesheetModalAppListView}.
     *
     * @param appListView la striscia di icone di app ({@code this} del costruttore agganciato).
     */
    public static void hookShareSheet(final Object appListView) {
        MorpheLog.hookFired(MorpheLog.SHARE_SHEET, "SharesheetModalAppListView built (hider), view = "
                + (appListView == null ? "null" : appListView.getClass().getName()));

        if (!MorpheSettingsStore.isShareSheetDisabled()) {
            return;
        }

        if (!(appListView instanceof View)) {
            MorpheLog.w(MorpheLog.SHARE_SHEET, "hider received "
                    + (appListView == null ? "null" : appListView.getClass().getName())
                    + " instead of a View: keeping Pinterest's own share sheet");
            return;
        }

        final View list = (View) appListView;
        list.post(new Runnable() {
            @Override
            public void run() {
                try {
                    SystemShareSheet.dismissInAppShareSheet(list);
                    MorpheLog.ok(MorpheLog.SHARE_SHEET, "in-app share sheet dismissed (disable switch)");
                } catch (Throwable t) {
                    // Se la chiusura fallisce, il foglio interno resta ma l'app non si rompe.
                    MorpheLog.w(MorpheLog.SHARE_SHEET, "could not dismiss the in-app share sheet", t);
                }
            }
        });
    }
}
