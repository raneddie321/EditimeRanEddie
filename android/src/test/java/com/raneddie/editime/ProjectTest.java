package com.raneddie.editime;

import static org.junit.Assert.*;

import com.google.gson.Gson;
import java.util.*;
import org.junit.Test;

public class ProjectTest {
  Project p = new Project();

  public ProjectTest() {
    p.add(new Project.Clip("local", "clip", 10500));
  }

  @Test
  public void roundTrip() {
    p.apply(Project.command("trim first 2s and mute and split at 3s", 0));
    assertEquals(8500, p.duration());
    assertEquals(5000, p.clips.get(1).start);
    assertTrue(p.clips.get(1).mute);
    Gson g = new Gson();
    p = g.fromJson(g.toJson(p), Project.class);
    p.undo(false);
    assertEquals(10500, p.duration());
    assertFalse(p.clips.get(0).mute);
    p.undo(true);
    assertEquals(2, p.clips.size());
    p.undo(false);
    p.apply(Project.command("rotate", 0));
    assertTrue(p.future.isEmpty());
  }

  @Test
  public void rollback() {
    for (String bad :
        List.of("mute and trim last 11s", "rotate and split at 0s", "left", "run code")) {
      assertThrows(RuntimeException.class, () -> p.apply(Project.command(bad, 0)));
      assertFalse(p.clips.get(0).mute);
      assertEquals(0, p.clips.get(0).rotation);
    }
  }

  @Test
  public void independent() {
    p.apply(Project.command("duplicate", 0));
    p.apply(Project.command("caption שלום", 1));
    assertEquals("", p.clips.get(0).caption);
    assertEquals("שלום", p.clips.get(1).caption);
  }

  @Test
  public void pauseRemoval() {
    var scan = new Pauses();
    for (int i = 0; i < 10500; i++)
      scan.sample(i, (short) ((i >= 2000 && i < 4000) || (i >= 7000 && i < 7300) ? 0 : 6000));
    scan.finish(10500);
    assertEquals(1, scan.cuts.size());
    p.commit(scan.ripple(p, 0));
    assertEquals(8820, p.duration());
    assertEquals(2160, p.clips.get(0).end);
    assertEquals(3840, p.clips.get(1).start);
    p.undo(false);
    assertEquals(10500, p.duration());
  }
}
