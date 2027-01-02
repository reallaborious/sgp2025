package app.spgp;

import android.view.View;

// Kept outside the activity so its unguarded calls can be checked against API 26.
final class Privacy {
    static void exclude(View root) {
        root.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
    }
}
