package app.morphe.extension.brave;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

import java.lang.ref.WeakReference;

/**
 * "Shields in menu": hides the Brave Shields (lion) button in the URL bar and
 * lets the app-menu entry that used to say "Make Brave default" open Shields.
 *
 * The toolbar keeps its hidden Shields button and click listener, so opening
 * Shields from the menu just clicks that button. Brave anchors the Shields
 * panel to the toolbar itself, not to the button, so it still appears in the
 * usual place.
 */
public final class ShieldsMenu {
    private static final String BUTTON_ID = "brave_shields_button";
    private static final String LAYOUT_ID = "brave_shields_button_layout";
    private static final String SHADOW_ID = "brave_shields_shadow";
    private static final String MENU_TITLE = "morphe_brave_shields_menu";

    private static WeakReference<View> shieldsButton = new WeakReference<>(null);

    private ShieldsMenu() {}

    /** Called at the start of the Brave toolbar's onFinishInflate (children already exist). */
    public static void onToolbarInflated(View toolbar) {
        try {
            if (toolbar == null) return;
            Context context = toolbar.getContext();
            Resources res = context.getResources();
            String pkg = context.getPackageName();

            View button = find(toolbar, res, pkg, BUTTON_ID);
            if (button != null) shieldsButton = new WeakReference<>(button);

            View layout = find(toolbar, res, pkg, LAYOUT_ID);
            if (layout == null && button != null && button.getParent() instanceof View) {
                layout = (View) button.getParent();
            }
            View shadow = find(toolbar, res, pkg, SHADOW_ID);

            keepHidden(toolbar, layout);
            keepHidden(toolbar, shadow);
        } catch (Throwable ignored) {
        }
    }

    /** Menu click handler for the repurposed "Make Brave default" entry. */
    public static void openShields() {
        try {
            View button = shieldsButton.get();
            if (button != null) button.callOnClick();
        } catch (Throwable ignored) {
        }
    }

    /** Title for the repurposed menu entry; falls back to the original string. */
    public static int titleId(int original) {
        try {
            Context app = currentApplication();
            if (app == null) return original;
            int id = app.getResources().getIdentifier(MENU_TITLE, "string", app.getPackageName());
            return id != 0 ? id : original;
        } catch (Throwable t) {
            return original;
        }
    }

    /** Icon for the repurposed menu entry: the toolbar's Shields icon, if available. */
    public static Drawable icon(Drawable original) {
        try {
            View button = shieldsButton.get();
            if (button instanceof ImageView) {
                Drawable drawable = ((ImageView) button).getDrawable();
                if (drawable != null && drawable.getConstantState() != null) {
                    return drawable.getConstantState().newDrawable().mutate();
                }
            }
        } catch (Throwable ignored) {
        }
        return original;
    }

    private static View find(View root, Resources res, String pkg, String name) {
        int id = res.getIdentifier(name, "id", pkg);
        return id != 0 ? root.findViewById(id) : null;
    }

    /**
     * Brave turns the Shields layout visible again once native init finishes, so
     * re-hide it right before any frame where it would show (no one-frame flicker).
     */
    private static void keepHidden(View toolbar, View target) {
        if (target == null) return;
        target.setVisibility(View.GONE);
        final WeakReference<View> ref = new WeakReference<>(target);
        toolbar.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                View view = ref.get();
                if (view != null && view.getVisibility() != View.GONE) {
                    view.setVisibility(View.GONE);
                    return false;
                }
                return true;
            }
        });
    }

    /** Hidden API; resolve reflectively so this class compiles against the public SDK. */
    private static Context currentApplication() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            return (Context) at.getDeclaredMethod("currentApplication").invoke(null);
        } catch (Throwable t) {
            return null;
        }
    }
}
