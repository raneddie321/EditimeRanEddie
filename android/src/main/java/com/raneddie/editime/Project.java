package com.raneddie.editime;

import java.util.*;
import java.util.regex.*;

final class Project {
  String id = UUID.randomUUID().toString(), name = "Untitled", model = "auto";
  int schema = 1, height = 720, remote;
  long updated = System.currentTimeMillis();
  ArrayList<Clip> clips = new ArrayList<>(), media = new ArrayList<>();
  ArrayList<ArrayList<Clip>> past = new ArrayList<>(), future = new ArrayList<>();
  ArrayList<String> chat = new ArrayList<>();

  static final class Clip {
    String uri, label, caption = "";
    long start, end, source;
    boolean mute, mono;
    int rotation;

    Clip(String uri, String name, long length) {
      this.uri = uri;
      label = name;
      end = source = length;
    }

    Clip copy() {
      Clip c = new Clip(uri, label, end);
      c.source = source;
      c.start = start;
      c.mute = mute;
      c.mono = mono;
      c.rotation = rotation;
      c.caption = caption;
      return c;
    }

    long length() {
      return end - start;
    }
  }

  record Op(String action, int index, long ms, String text) {}

  long duration() {
    return clips.stream().mapToLong(Clip::length).sum();
  }

  void commit(ArrayList<Clip> next) {
    past.add(clips);
    if (past.size() > 50) past.remove(0);
    future.clear();
    clips = next;
  }

  void undo(boolean redo) {
    var from = redo ? future : past;
    if (from.isEmpty()) return;
    (redo ? past : future).add(clips);
    clips = from.remove(from.size() - 1);
  }

  void add(Clip c) {
    var next = new ArrayList<>(clips);
    next.add(c.copy());
    commit(next);
  }

  void apply(List<Op> ops) {
    if (ops == null || ops.isEmpty() || ops.size() > 40) throw new IllegalArgumentException();
    var next = new ArrayList<>(clips);
    for (Op op : ops) {
      int i = op.index();
      Clip c = next.get(i).copy();
      next.set(i, c);
      long t = op.ms();
      switch (op.action()) {
        case "split", "trimStart", "trimEnd" -> {
          if (t < 1 || t >= c.length()) throw new IllegalArgumentException();
          if (op.action().equals("split")) {
            Clip tail = c.copy();
            tail.start += t;
            c.end = tail.start;
            next.add(i + 1, tail);
          } else if (op.action().equals("trimStart")) c.start += t;
          else c.end -= t;
        }
        case "delete" -> next.remove(i);
        case "duplicate" -> next.add(i + 1, c.copy());
        case "left" -> Collections.swap(next, i, i - 1);
        case "right" -> Collections.swap(next, i, i + 1);
        case "mute" -> c.mute = true;
        case "unmute" -> c.mute = false;
        case "mono" -> c.mono = true;
        case "color" -> c.mono = false;
        case "rotate" -> c.rotation = (c.rotation + 90) % 360;
        case "caption" -> {
          if (op.text() == null || op.text().length() > 160) throw new IllegalArgumentException();
          c.caption = op.text();
        }
        default -> throw new IllegalArgumentException();
      }
    }
    commit(next);
  }

  static List<Op> command(String request, int index) {
    ArrayList<Op> plan = new ArrayList<>();
    for (String s : request.replace("black and white", "mono").trim().split("(?i) and |, ")) {
      Matcher m =
          Pattern.compile("(?i)(trim first|trim last|split at) (\\d{1,7})(?:s| seconds)?")
              .matcher(s);
      if (m.matches()) {
        String verb = m.group(1).toLowerCase(Locale.ROOT);
        plan.add(
            new Op(
                verb.equals("trim first")
                    ? "trimStart"
                    : verb.equals("trim last") ? "trimEnd" : "split",
                index,
                1000L * Integer.parseInt(m.group(2)),
                ""));
      } else if (s.startsWith("caption ")) plan.add(new Op("caption", index, 0, s.substring(8)));
      else {
        String a = s.toLowerCase(Locale.ROOT).replace("black and white", "mono");
        if (!List.of("mute", "unmute", "mono", "color", "rotate", "duplicate", "left", "right")
            .contains(a)) return List.of();
        plan.add(new Op(a, index, 0, ""));
      }
    }
    return plan;
  }
}
