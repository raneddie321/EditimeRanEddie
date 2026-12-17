package com.raneddie.editime;

import static org.junit.Assert.*;

import android.media.MediaMetadataRetriever;
import android.net.Uri;
import androidx.media3.common.MimeTypes;
import androidx.media3.transformer.*;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.util.concurrent.*;
import org.junit.Test;

public class RenderTest {
  @Test
  public void trimmedExport() throws Exception {
    var inst = InstrumentationRegistry.getInstrumentation();
    var ctx = inst.getTargetContext();
    var source = new File(ctx.getCacheDir(), "bars.mp4");
    var target = new File(ctx.getCacheDir(), "test-export.mp4");
    target.delete();
    try (var in = inst.getContext().getAssets().open("bars.mp4");
        var out = new FileOutputStream(source)) {
      byte[] bytes = new byte[8192];
      for (int n; (n = in.read(bytes)) != -1; ) out.write(bytes, 0, n);
    }
    var p = new Project();
    p.height = 480;
    p.add(new Project.Clip(Uri.fromFile(source).toString(), "Test", 5000));
    p.apply(Project.command("trim first 1s and mono and caption שלום", 0));
    var result = new CompletableFuture<ExportResult>();
    inst.runOnMainSync(
        () ->
            new Transformer.Builder(ctx)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(
                    new Transformer.Listener() {
                      public void onCompleted(Composition c, ExportResult r) {
                        result.complete(r);
                      }

                      public void onError(Composition c, ExportResult r, ExportException e) {
                        result.completeExceptionally(e);
                      }
                    })
                .build()
                .start(Engine.compose(p, false), target.getPath()));
    assertTrue(result.get(300, TimeUnit.SECONDS).videoFrameCount > 0);
    var check = new MediaMetadataRetriever();
    try {
      check.setDataSource(target.getPath());
      assertEquals("480", check.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
      assertNotNull(check.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));
      assertEquals(
          4000,
          Long.parseLong(check.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)),
          180);
    } finally {
      check.release();
      source.delete();
      target.delete();
    }
  }
}
