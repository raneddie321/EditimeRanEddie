package com.raneddie.editime;

import static org.junit.Assert.*;

import android.graphics.*;
import android.view.*;
import android.widget.TextView;
import java.io.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "en-rUS-w390dp-h844dp-port-xhdpi")
public class ScreenTest {
  private void capture(MainActivity a, String name) throws Exception {
    View v = a.root;
    int w = a.getResources().getDisplayMetrics().widthPixels;
    int h = a.getResources().getDisplayMetrics().heightPixels;
    v.measure(
        View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
    v.layout(0, 0, w, h);
    Bitmap pixels = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(pixels));
    File dir = new File("build/screens");
    dir.mkdirs();
    try (var stream = new FileOutputStream(new File(dir, name + ".png"))) {
      assertTrue(pixels.compress(Bitmap.CompressFormat.PNG, 100, stream));
    }
  }

  private boolean click(View v, String title) {
    if (v instanceof TextView t && title.contentEquals(t.getText())) return t.performClick();
    if (v instanceof ViewGroup b)
      for (int i = 0; i < b.getChildCount(); i++) if (click(b.getChildAt(i), title)) return true;
    return false;
  }

  private void check(String size) throws Exception {
    try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
      var a = controller.get();
      assertNull(a.owner);
      capture(a, size + "-welcome");
      assertTrue(click(a.body, "Continue offline"));
      assertEquals("local", a.owner);
      var p = new Project();
      p.name = "First light";
      var clip = new Project.Clip("content://test/video", "Clip 1", 5000);
      p.media.add(clip);
      p.add(clip);
      a.open(p);
      capture(a, size + "-before");
      assertTrue(click(a.body, "trim first 1s and mute"));
      capture(a, size + "-prompt");
      assertTrue(click(a.root, "Apply"));
      assertEquals(4000, p.duration());
      assertTrue(p.clips.get(0).mute);
      assertTrue(a.projects().contains(p.id));
      capture(a, size + "-chat");
      a.tab = 3;
      a.draw();
      capture(a, size + "-settings");
      a.tab = 0;
      a.he = true;
      a.dark = true;
      a.draw();
      assertEquals(View.LAYOUT_DIRECTION_RTL, a.root.getLayoutDirection());
      capture(a, size + "-rtl");
    }
  }

  @Test
  public void phone() throws Exception {
    check("phone");
  }

  @Test
  @Config(qualifiers = "en-rUS-w1200dp-h800dp-land-xhdpi")
  public void tablet() throws Exception {
    check("tablet");
  }
}
