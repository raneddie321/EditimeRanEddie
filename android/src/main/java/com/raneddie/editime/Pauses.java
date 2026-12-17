package com.raneddie.editime;

import java.util.ArrayList;

// Analyse 20 ms PCM windows. Retain speech padding on both sides of each cut.
final class Pauses {
  final ArrayList<long[]> cuts = new ArrayList<>();
  long quiet = -1, window = -1, energy;
  int count;

  void sample(long ms, short pcm) {
    long bucket = ms / 20;
    if (window != bucket) {
      if (count > 0) {
        if (energy / count < 320L * 320) {
          if (quiet < 0) quiet = window * 20;
        } else finish(window * 20);
      }
      count = 0;
      energy = 0;
      window = bucket;
    }
    count++;
    energy += (long) pcm * pcm;
  }

  void finish(long time) {
    if (quiet >= 0 && time - quiet >= 800) cuts.add(new long[] {quiet + 160, time - 160});
    quiet = -1;
  }

  ArrayList<Project.Clip> ripple(Project p, int index) {
    var original = p.clips.get(index);
    var next = new ArrayList<>(p.clips);
    next.remove(index);
    long from = original.start;
    for (long[] cut : cuts) {
      if (cut[0] <= from || cut[1] >= original.end || cut[1] <= cut[0])
        throw new IllegalArgumentException();
      var segment = original.copy();
      segment.start = from;
      segment.end = cut[0];
      next.add(index++, segment);
      from = cut[1];
    }
    var tail = original.copy();
    tail.start = from;
    next.add(index, tail);
    return next;
  }
}
