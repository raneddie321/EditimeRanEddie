package com.raneddie.editime;

import android.text.SpannableString;
import android.text.style.*;
import androidx.media3.common.*;
import androidx.media3.effect.*;
import androidx.media3.transformer.*;
import java.util.*;

final class Engine {
  static Composition compose(Project p, boolean preview) {
    var seq = new EditedMediaItemSequence.Builder();
    for (var c : p.clips) {
      var item =
          new MediaItem.Builder()
              .setUri(c.uri)
              .setClippingConfiguration(
                  new MediaItem.ClippingConfiguration.Builder()
                      .setStartPositionMs(c.start)
                      .setEndPositionMs(c.end)
                      .build())
              .build();
      List<Effect> effects = new ArrayList<>();
      if (c.mono) effects.add(RgbFilter.createGrayscaleFilter());
      if (c.rotation != 0)
        effects.add(
            new ScaleAndRotateTransformation.Builder().setRotationDegrees(c.rotation).build());
      effects.add(Presentation.createForHeight(preview ? 480 : p.height));
      if (!c.caption.isEmpty()) {
        var text = new SpannableString(c.caption);
        text.setSpan(new ForegroundColorSpan(0xffffffff), 0, text.length(), 33);
        text.setSpan(new BackgroundColorSpan(0xaa000000), 0, text.length(), 33);
        var settings =
            new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0, -.7f).build();
        effects.add(
            new OverlayEffect(List.of(TextOverlay.createStaticTextOverlay(text, settings))));
      }
      seq.addItem(
          new EditedMediaItem.Builder(item)
              .setDurationUs(c.source * 1000)
              .setRemoveAudio(c.mute)
              .setEffects(new Effects(List.of(), effects))
              .build());
    }
    return new Composition.Builder(seq.build()).build();
  }
}
