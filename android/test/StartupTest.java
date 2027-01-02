package app.spgp;

import android.content.ClipboardManager;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={26, 28, 35}, manifest=Config.NONE, qualifiers="w360dp-h640dp-xhdpi")
public class StartupTest {
    private TextView find(View view, String name) {
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            if (name.contentEquals(text.getText()) || name.equals(text.getHint())) return text;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView child = find(group.getChildAt(i), name);
                if (child != null) return child;
            }
        }
        return null;
    }

    @Test public void launchAndGenerate() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app = controller.get();
            View root = app.findViewById(android.R.id.content);
            assertTrue(find(root, "SuperGenPass").isShown());
            assertNotNull(find(root, "Length   10"));
            find(root, "Master password").setText("synthetic");
            find(root, "Domain").setText("example.test");
            find(root, "Secret (optional)").setText("🔑");
            assertNull(find(root, "Generate"));
            assertTrue(find(root, "Reveal").isShown());
            find(root, "Reveal").performClick();
            assertTrue(find(root, "Hide").isShown());
            find(root, "Hide").performClick();
            find(root, "Copy").performClick();
            ClipboardManager clipboard = app.getSystemService(ClipboardManager.class);
            assertTrue(Spgp.generate("synthetic","example.test",10,"🔑",true,false)
                    .contentEquals(clipboard.getPrimaryClip().getItemAt(0).getText()));
            find(root, "Special characters   " + Spgp.SYMBOLS).performClick();
            assertNotNull(find(root, Spgp.generate("synthetic","example.test",10,"🔑",true,true)));
            find(root, "Dark").performClick();
            find(root, "Light").performClick();
            find(root, "Remove").performClick();
            assertFalse(find(root, "Remove").isEnabled());
            controller.pause().stop();
            assertEquals(0,find(root, "Master password").length());
            assertEquals(0,find(root, "Secret (optional)").length());
        }
    }

    @Test public void typingUpdatesWithoutSavingOrStealingFocus() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app = controller.get();
            View root = app.findViewById(android.R.id.content);
            EditText master = (EditText) find(root, "Master password");
            EditText domain = (EditText) find(root, "Domain");
            EditText secret = (EditText) find(root, "Secret (optional)");
            master.setText("demo");
            assertFalse(find(root, "Reveal").isShown());
            domain.requestFocus();
            String host = "a.example.test";
            for (int i = 1; i <= host.length(); i++) {
                domain.append(host.substring(i - 1, i));
                assertNotNull(find(root, Spgp.generate("demo",host.substring(0,i),10,"",true,false)));
                assertTrue(domain.hasFocus());
            }
            find(root, "Reveal").performClick();
            master.append("1");
            assertTrue(find(root, "Hide").isShown());
            assertNotNull(find(root, Spgp.generate("demo1",host,10,"",true,false)));
            secret.append("密");
            assertNotNull(find(root, Spgp.generate("demo1",host,10,"密",true,false)));
            find(root, "Trim subdomains (last 2 labels)").performClick();
            assertNotNull(find(root, Spgp.generate("demo1",host,10,"密",false,false)));
            LinearLayout form = (LinearLayout) master.getParent();
            for (int i = 0; i < form.getChildCount(); i++) {
                View child = form.getChildAt(i);
                if (child instanceof SeekBar) ((SeekBar) child).setProgress(20);
            }
            assertNotNull(find(root, Spgp.generate("demo1",host,24,"密",false,false)));
            android.content.SharedPreferences prefs = app.getSharedPreferences("local", 0);
            assertFalse(prefs.contains("domains"));
            find(root, "Copy").performClick();
            assertEquals(new org.json.JSONArray().put(host).toString(), prefs.getString("domains", ""));
            domain.setText("");
            assertFalse(find(root, "Copy").isShown());
            domain.setText(host);
            assertTrue(find(root, "Reveal").isShown());
            master.setText("");
            assertFalse(find(root, "Copy").isShown());
        }
    }

    @Test public void shareAndPrefill() {
        Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "https://www.example.test/page");
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class,share).setup()) {
            View root = controller.get().findViewById(android.R.id.content);
            assertTrue("example.test".contentEquals(find(root,"Domain").getText()));
        }
    }
}
