package com.raneddie.editime;

import static com.raneddie.editime.Cloud.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import androidx.media3.common.MimeTypes;
import androidx.media3.transformer.*;
import androidx.media3.ui.PlayerView;
import com.google.gson.Gson;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends Activity {
  final Gson gson = new Gson();
  final ExecutorService io = Executors.newSingleThreadExecutor();
  SharedPreferences prefs, store;
  LinearLayout root, body;
  Project p, restoring;
  String owner, token, verifier, state, query = "", draft = "";
  int tab, selected, ink, paper, soft, blue = 0xff1645ff;
  boolean dark, he;
  long position;
  CompositionPlayer player;
  Transformer job;
  File temp;
  AlertDialog busy;

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  String t(String en, String iw) {
    return he ? iw : en;
  }

  void note(String s) {
    Toast.makeText(this, s, Toast.LENGTH_LONG).show();
  }

  LinearLayout box(LinearLayout parent, boolean row) {
    var b = new LinearLayout(this);
    b.setOrientation(row ? 0 : 1);
    b.setGravity(row ? Gravity.CENTER_VERTICAL : Gravity.START);
    if (parent != null) parent.addView(b, -1, -2);
    return b;
  }

  void fill(View v) {
    var parent = (LinearLayout) v.getParent();
    v.setLayoutParams(
        parent.getOrientation() == 0
            ? new LinearLayout.LayoutParams(0, -2, 1)
            : new LinearLayout.LayoutParams(-1, 0, 1));
  }

  void surface(View v, int color) {
    var d = new GradientDrawable();
    d.setCornerRadius(dp(14));
    d.setColor(color);
    v.setBackground(d);
  }

  TextView label(LinearLayout b, String s, int size) {
    var v = new TextView(this);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(ink);
    v.setPadding(dp(8), dp(9), dp(8), dp(9));
    if (size >= 19) v.setTypeface(Typeface.DEFAULT_BOLD);
    b.addView(v);
    return v;
  }

  TextView button(LinearLayout b, String s, boolean primary, Runnable f) {
    var v = label(b, s, 15);
    v.setGravity(Gravity.CENTER);
    v.setMinHeight(dp(48));
    v.setMinWidth(dp(48));
    v.setTypeface(Typeface.DEFAULT_BOLD);
    surface(v, primary ? blue : soft);
    v.setTextColor(primary ? Color.WHITE : ink);
    v.setFocusable(true);
    v.setOnClickListener(w -> f.run());
    var lp = (LinearLayout.LayoutParams) v.getLayoutParams();
    lp.setMargins(dp(2), dp(3), dp(2), dp(3));
    if (b.getOrientation() == 1) lp.width = -1;
    return v;
  }

  EditText field(LinearLayout b, String hint, String value) {
    var e = new EditText(this);
    e.setText(value);
    e.setHint(hint);
    e.setTextColor(ink);
    e.setHintTextColor(dark ? 0xffb0b3bb : 0xff62646b);
    e.setTextSize(16);
    e.setPadding(dp(12), dp(14), dp(12), dp(14));
    surface(e, soft);
    b.addView(e, -1, -2);
    return e;
  }

  void ask(String title, String value, java.util.function.Consumer<String> result) {
    var e = new EditText(this);
    e.setText(value);
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setView(e)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok, (d, i) -> result.accept(e.getText().toString().trim()))
        .show();
  }

  void confirm(String message, Runnable f) {
    new AlertDialog.Builder(this)
        .setMessage(message)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(android.R.string.ok, (d, i) -> f.run())
        .show();
  }

  void browse(String url) {
    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
  }

  public void onCreate(Bundle saved) {
    super.onCreate(saved);
    prefs = getSharedPreferences("ui", 0);
    dark = prefs.getBoolean("dark", (getResources().getConfiguration().uiMode & 48) == 32);
    he = prefs.getBoolean("he", Locale.getDefault().getLanguage().matches("he|iw"));
    try {
      String session = vault(this, null);
      if (session != null) {
        var obj = new JSONObject(session);
        token = obj.getString("token");
        owner = obj.getString("owner");
      }
    } catch (Exception ex) {
      note(t("Please sign in again", "יש להתחבר מחדש"));
    }
    if (owner == null && prefs.getBoolean("guest", false)) owner = "local";
    if (saved != null && Objects.equals(owner, saved.getString("owner")) && owner != null) {
      String key = saved.getString("project", "");
      p = gson.fromJson(projects().getString(key, "null"), Project.class);
      tab = saved.getInt("tab");
      selected = saved.getInt("clip");
      position = saved.getLong("position");
      draft = saved.getString("draft", "");
    }
    draw();
  }

  SharedPreferences projects() {
    return getSharedPreferences("projects_" + owner, 0);
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("owner", owner);
    if (p != null) b.putString("project", p.id);
    b.putInt("tab", tab);
    b.putInt("clip", selected);
    b.putLong("position", player == null ? position : player.getCurrentPosition());
    b.putString("draft", draft);
  }

  void login() {
    try {
      state = nonce();
      verifier = nonce();
      browse(ID + "/connect?game=editime&state=" + state + "&ch=" + challenge(verifier));
    } catch (Exception e) {
      note(t("Cannot start sign-in", "לא ניתן להתחבר"));
    }
  }

  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    Uri u = intent.getData();
    if (u == null
        || !"editime".equals(u.getScheme())
        || !"raneddie".equals(u.getHost())
        || state == null
        || !state.equals(u.getQueryParameter("state"))) return;
    String v = verifier, code = u.getQueryParameter("code");
    state = verifier = null;
    if (code == null) return;
    async(
        () -> {
          String key =
              call(
                      ID + "/api/game/token",
                      null,
                      new JSONObject().put("verifier", v).put("code", code))
                  .getString("token");
          String id = call(ID + "/api/game/me", key, null).getString("id");
          vault(this, new JSONObject().put("owner", id).put("token", key).toString());
          return () -> {
            token = key;
            owner = id;
            open(null);
          };
        });
  }

  void async(Callable<Runnable> task) {
    if (busy != null) return;
    busy = new AlertDialog.Builder(this).setView(new ProgressBar(this)).setCancelable(false).show();
    io.execute(
        () -> {
          try {
            Runnable finish = task.call();
            runOnUiThread(
                () -> {
                  if (!isDestroyed()) {
                    busy.dismiss();
                    busy = null;
                    finish.run();
                  }
                });
          } catch (Exception e) {
            runOnUiThread(
                () -> {
                  if (isDestroyed()) return;
                  busy.dismiss();
                  busy = null;
                  note(
                      e instanceof SecurityException
                          ? t("Access denied. Reconnect your account or media.", "הגישה נדחתה")
                          : t(
                                  "Could not complete. Check media, account or connection. ",
                                  "הפעולה נכשלה. ")
                              + (e instanceof IOException
                                      && String.valueOf(e.getMessage()).startsWith("HTTP")
                                  ? e.getMessage()
                                  : ""));
                });
          }
        });
  }

  void save() {
    p.updated = System.currentTimeMillis();
    store.edit().putString(p.id, gson.toJson(p)).apply();
  }

  void open(Project project) {
    p = project;
    selected = tab = 0;
    release();
    position = 0;
    draft = "";
    draw();
  }

  void release() {
    if (player != null) {
      position = player.getCurrentPosition();
      player.release();
      player = null;
    }
  }

  protected void onStop() {
    if (player != null) player.pause();
    super.onStop();
  }

  protected void onDestroy() {
    release();
    if (job != null) {
      job.cancel();
      temp.delete();
    }
    if (busy != null) busy.dismiss();
    io.shutdownNow();
    super.onDestroy();
  }

  public void onBackPressed() {
    if (p != null) open(null);
    else super.onBackPressed();
  }

  void draw() {
    release();
    ink = dark ? 0xfff6f7fa : 0xff111217;
    paper = dark ? 0xff111217 : 0xfffafafa;
    soft = dark ? 0xff272930 : 0xffeceef3;
    root = box(null, false);
    root.setBackgroundColor(paper);
    root.setPadding(dp(16), dp(12), dp(16), dp(12));
    root.setLayoutDirection(he ? 1 : 0);
    root.setOnApplyWindowInsetsListener(
        (v, in) -> {
          v.setPadding(
              dp(16) + in.getSystemWindowInsetLeft(),
              in.getSystemWindowInsetTop() + dp(8),
              dp(16) + in.getSystemWindowInsetRight(),
              in.getSystemWindowInsetBottom() + dp(8));
          return in;
        });
    setContentView(root);
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    var top = box(root, true);
    if (p == null) {
      var mark = new ImageView(this);
      mark.setImageResource(R.drawable.mark);
      top.addView(mark, dp(40), dp(40));
      fill(label(top, "Editime", 24));
      button(
          top,
          he ? "EN" : "עב",
          false,
          () -> {
            prefs.edit().putBoolean("he", he = !he).apply();
            draw();
          });
      button(
              top,
              dark ? "☀" : "☾",
              false,
              () -> {
                prefs.edit().putBoolean("dark", dark = !dark).apply();
                draw();
              })
          .setContentDescription(t("Theme", "מראה"));
    } else {
      button(top, "☰", false, this::library).setContentDescription(t("Media", "מדיה"));
      var title = label(top, p.name, 19);
      title.setSingleLine();
      fill(title);
      button(top, t("Export", "ייצוא"), true, this::export);
      var tabs = box(root, true);
      surface(tabs, soft);
      tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
      String[] names = {
        t("Chat", "שיחה"), t("Video", "וידאו"), t("Edit", "עריכה"), t("More", "עוד")
      };
      for (int i = 0; i < 4; i++) {
        int n = i;
        var item =
            button(
                tabs,
                names[i],
                false,
                () -> {
                  tab = n;
                  draw();
                });
        fill(item);
        if (tab == i) {
          surface(item, dark ? 0xff494c55 : Color.WHITE);
          item.setTextColor(dark ? Color.WHITE : blue);
        }
      }
    }
    var frame = box(root, true);
    fill(frame);
    if (p != null && getResources().getConfiguration().screenWidthDp >= 760) {
      var side = new ScrollView(this);
      frame.addView(side, dp(236), -1);
      var panel = box(null, false);
      side.addView(panel);
      media(panel, null);
    }
    var scroll = new ScrollView(this);
    frame.addView(scroll, new LinearLayout.LayoutParams(0, -1, 1));
    body = box(null, false);
    scroll.addView(body);
    if (owner == null) {
      var hero = new ImageView(this);
      hero.setImageResource(R.drawable.wave);
      hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
      var wide = getResources().getConfiguration().screenWidthDp >= 760;
      body.setPadding(dp(4), dp(wide ? 64 : 28), dp(4), dp(24));
      var panel = body;
      if (wide) {
        var row = box(body, true);
        panel = box(row, false);
        row.addView(hero);
        fill(panel);
        fill(hero);
        panel.setPadding(dp(16), dp(24), dp(36), dp(24));
        hero.getLayoutParams().height = dp(424);
      } else body.addView(hero, -1, dp(275));
      surface(hero, soft);
      hero.setClipToOutline(true);
      label(panel, t("Make the cut.", "זמן לערוך."), wide ? 44 : 36).setPadding(0, dp(32), 0, 0);
      label(panel, t("Edit video on your device.", "עריכת וידאו במכשיר שלך."), 19)
          .setPadding(0, dp(6), 0, dp(34));
      var login =
          button(
              panel, t("Continue with RanEddie ID   →", "המשך עם RanEddie ID"), true, this::login);
      surface(login, ink);
      login.setTextColor(paper);
      label(
          panel,
          t(
              "Account access awaits registration by RanEddie ID.",
              "החיבור ממתין לרישום בשירות החשבון."),
          14);
      button(
          panel,
          t("Continue offline", "המשך ללא חיבור"),
          false,
          () -> {
            owner = "local";
            prefs.edit().putBoolean("guest", true).apply();
            draw();
          });
      return;
    }
    store = projects();
    if (p == null) {
      home();
      return;
    }
    selected = Math.max(0, Math.min(selected, p.clips.size() - 1));
    if (tab == 3) {
      more();
      return;
    }
    if (p.clips.isEmpty()) {
      button(body, t("+ Import video", "+ ייבוא וידאו"), true, this::pick);
      return;
    }
    if (tab == 0) chat();
    else video();
  }

  void home() {
    label(body, t("Projects", "פרויקטים"), 30);
    button(
        body,
        t("+ New project", "+ פרויקט חדש"),
        true,
        () ->
            ask(
                t("Name", "שם"),
                "",
                s -> {
                  if (!s.isEmpty()) {
                    p = new Project();
                    p.name = s;
                    save();
                    open(p);
                  }
                }));
    var search = field(body, t("Search and press enter", "חיפוש"), query);
    search.setSingleLine();
    search.setOnEditorActionListener(
        (v, id, e) -> {
          query = v.getText().toString();
          draw();
          return true;
        });
    var all = new ArrayList<Project>();
    for (Object data : store.getAll().values()) {
      try {
        Project a = gson.fromJson((String) data, Project.class);
        if (a.name.toLowerCase().contains(query.toLowerCase())) all.add(a);
      } catch (Exception e) {
        note(t("Unreadable project", "פרויקט פגום"));
      }
    }
    all.sort(Comparator.comparingLong((Project a) -> a.updated).reversed());
    for (Project a : all)
      button(
          body,
          a.name + "   ·   " + android.text.format.DateUtils.getRelativeTimeSpanString(a.updated),
          false,
          () -> open(a));
    if (token != null) {
      button(
          body,
          t("Credit balance", "יתרת נקודות"),
          false,
          () ->
              async(
                  () -> {
                    int balance = call(API + "credits", token, null).getInt("balance");
                    return () -> note(t("Credits remaining ", "יתרה ") + balance);
                  }));
      button(body, "RanEddie ID", false, () -> browse(ID + "/account"));
      button(body, t("Cloud projects", "פרויקטים בענן"), false, this::remote);
    }
    button(
        body,
        token == null ? "RanEddie ID" : t("Sign out", "יציאה"),
        false,
        () -> {
          prefs.edit().remove("guest").apply();
          getSharedPreferences("session", 0).edit().clear().apply();
          owner = token = null;
          draw();
        });
  }

  void more() {
    label(body, t("Output height", "גובה פלט"), 19);
    var row = box(body, true);
    for (int h : new int[] {480, 720, 1080, 1440, 2160})
      fill(
          button(
              row,
              "" + h,
              p.height == h,
              () -> {
                p.height = h;
                save();
                draw();
              }));
    if (!p.past.isEmpty())
      button(
          body,
          t("Undo last change", "ביטול שינוי אחרון"),
          false,
          () -> {
            p.undo(false);
            save();
            draw();
          });
    if (!p.future.isEmpty())
      button(
          body,
          t("Redo last change", "שחזור שינוי"),
          false,
          () -> {
            p.undo(true);
            save();
            draw();
          });
    button(
        body,
        t("Rename", "שינוי שם"),
        false,
        () ->
            ask(
                t("Name", "שם"),
                p.name,
                s -> {
                  if (!s.isEmpty()) {
                    p.name = s;
                    save();
                    draw();
                  }
                }));
    button(
        body,
        t("Duplicate project", "שכפול פרויקט"),
        false,
        () -> {
          p.id = UUID.randomUUID().toString();
          p.remote = 0;
          p.name += " (2)";
          save();
          draw();
        });
    if (token != null && p.remote > 0)
      button(
          body,
          t("Delete cloud snapshot", "מחיקת עותק מהענן"),
          false,
          () ->
              confirm(
                  t("Delete the synced snapshot?", "למחוק את העותק בענן?"),
                  () ->
                      async(
                          () -> {
                            call(
                                API + "projects",
                                token,
                                new JSONObject().put("id", p.id).put("remote", p.remote),
                                "DELETE");
                            return () -> {
                              p.remote = 0;
                              save();
                              draw();
                            };
                          })));
    if (token != null) button(body, t("Sync snapshot", "שמירת עותק בענן"), false, this::sync);
    button(
        body,
        t("Delete local project", "מחיקה מקומית"),
        false,
        () ->
            confirm(
                p.name + "?",
                () -> {
                  store.edit().remove(p.id).apply();
                  open(null);
                }));
    button(body, t("All projects", "כל הפרויקטים"), false, () -> open(null));
  }

  void library() {
    var d = new Dialog(this);
    var sc = new ScrollView(this);
    sc.setBackgroundColor(paper);
    var content = box(null, false);
    sc.addView(content);
    d.setContentView(sc);
    media(content, d);
    d.show();
    d.getWindow().setGravity(Gravity.START);
    d.getWindow().setLayout(dp(292), -1);
  }

  void media(LinearLayout b, Dialog d) {
    Runnable close =
        () -> {
          if (d != null) d.dismiss();
        };
    button(
        b,
        t("All projects", "כל הפרויקטים"),
        false,
        () -> {
          close.run();
          open(null);
        });
    label(b, t("Media", "מדיה"), 21);
    button(
        b,
        t("+ Import video", "+ ייבוא וידאו"),
        true,
        () -> {
          close.run();
          pick();
        });
    for (var c : p.media)
      button(
          b,
          "+ " + c.label,
          false,
          () -> {
            close.run();
            p.add(c);
            selected = p.clips.size() - 1;
            save();
            draw();
          });
  }

  void pick() {
    startActivityForResult(
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("video/*")
            .addCategory(Intent.CATEGORY_OPENABLE),
        1);
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request == 2) {
      if (result != RESULT_OK || data == null || restoring == null) {
        restoring = null;
        return;
      }
      Uri source = data.getData();
      var target = restoring.media.stream().filter(c -> c.uri == null).findFirst().orElse(null);
      if (target == null) return;
      async(
          () -> {
            getContentResolver()
                .takePersistableUriPermission(source, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            var check = new MediaMetadataRetriever();
            try {
              check.setDataSource(this, source);
              if (check.extractMetadata(17) == null
                  || target.source != Long.parseLong(check.extractMetadata(9)))
                return () -> {
                  note(t("Duration mismatch. Select the original.", "משך שונה. בחרו במקור."));
                  relink();
                };
              return () -> {
                target.uri = source.toString();
                relink();
              };
            } finally {
              check.release();
            }
          });
      return;
    }
    if (result != RESULT_OK || data == null || p == null) return;
    Uri uri = data.getData();
    async(
        () -> {
          getContentResolver()
              .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
          var m = new MediaMetadataRetriever();
          try {
            m.setDataSource(this, uri);
            long duration = Long.parseLong(m.extractMetadata(9));
            if (duration <= 0 || m.extractMetadata(17) == null) throw new IOException();
            String name = t("Clip ", "קטע ") + (p.media.size() + 1);
            var clip = new Project.Clip(uri.toString(), name, duration);
            return () -> {
              p.media.add(clip);
              p.add(clip);
              selected = p.clips.size() - 1;
              save();
              draw();
            };
          } finally {
            m.release();
          }
        });
  }

  void edit(String action, long ms, String text) {
    try {
      p.apply(List.of(new Project.Op(action, selected, ms, text)));
      save();
      draw();
    } catch (RuntimeException e) {
      note(t("Choose a point inside the clip", "יש לבחור נקודה בתוך הקטע"));
    }
  }

  long start(int index) {
    long n = 0;
    for (int i = 0; i < index; i++) n += p.clips.get(i).length();
    return n;
  }

  void video() {
    var view = new PlayerView(this);
    body.addView(view, -1, dp(getResources().getConfiguration().orientation == 2 ? 195 : 256));
    try {
      player = new CompositionPlayer.Builder(this).build();
      view.setPlayer(player);
      player.setComposition(Engine.compose(p, true));
      player.addListener(
          new androidx.media3.common.Player.Listener() {
            public void onPlayerError(androidx.media3.common.PlaybackException e) {
              note(t("Check source access and codecs", "בדקו גישה לקובץ ותמיכה בפורמט"));
            }
          });
      player.prepare();
      player.seekTo(Math.min(position, p.duration() - 1));
    } catch (Exception e) {
      note(t("Preview unavailable", "התצוגה אינה זמינה"));
    }
    var scroll = new HorizontalScrollView(this);
    body.addView(scroll, -1, -2);
    var row = box(null, true);
    scroll.addView(row);
    for (int i = 0; i < p.clips.size(); i++) {
      int n = i;
      var c = p.clips.get(n);
      var v =
          button(
              row,
              c.label + "\n" + String.format(Locale.getDefault(), "%.2fs", c.length() / 1000d),
              selected == i,
              () -> {
                selected = n;
                release();
                position = start(n);
                draw();
              });
      v.setMinWidth(dp((int) Math.min(280, 84 + c.length() / 200)));
      if (n == selected) scroll.post(() -> scroll.scrollTo(v.getLeft(), 0));
    }
    if (tab != 2) {
      button(
          body,
          t("Edit timeline", "עריכת ציר זמן"),
          false,
          () -> {
            tab = 2;
            draw();
          });
      return;
    }
    var c = p.clips.get(selected);
    label(
        body,
        c.label + "   " + c.start + " – " + c.end + " ms   " + c.rotation + "°   " + c.caption,
        15);
    row = box(body, true);
    for (boolean redo : new boolean[] {false, true}) {
      var b =
          button(
              row,
              redo ? t("Redo", "שוב") : t("Undo", "ביטול"),
              false,
              () -> {
                p.undo(redo);
                save();
                draw();
              });
      fill(b);
      if ((redo ? p.future : p.past).isEmpty()) {
        b.setEnabled(false);
        b.setAlpha(.45f);
      }
    }
    fill(
        button(
            row,
            t("Split", "פיצול"),
            true,
            () -> {
              if (player != null) edit("split", player.getCurrentPosition() - start(selected), "");
            }));
    row = box(body, true);
    for (boolean first : new boolean[] {true, false})
      fill(
          button(
              row,
              first ? t("Trim start", "קיצור התחלה") : t("Trim end", "קיצור סוף"),
              false,
              () ->
                  ask(
                      t("Remove milliseconds", "מילישניות להסרה"),
                      "",
                      s -> {
                        try {
                          edit(first ? "trimStart" : "trimEnd", Long.parseLong(s), "");
                        } catch (Exception e) {
                          note("ms?");
                        }
                      })));
    String[] actions = {
      "left",
      "right",
      c.mute ? "unmute" : "mute",
      c.mono ? "color" : "mono",
      "rotate",
      "duplicate",
      "caption",
      "delete"
    };
    String[] names = {
      "←",
      "→",
      c.mute ? t("Unmute", "קול") : t("Mute", "השתקה"),
      c.mono ? t("Color", "צבע") : t("Mono", "שחור לבן"),
      t("Rotate", "סיבוב"),
      t("Duplicate", "שכפול"),
      t("Caption", "כיתוב"),
      t("Delete", "הסרה")
    };
    for (int i = 0; i < names.length; i++) {
      if (i % 4 == 0) row = box(body, true);
      String a = actions[i];
      fill(
          button(
              row,
              names[i],
              false,
              () -> {
                if (a.equals("caption")) ask(t("Caption", "כיתוב"), c.caption, s -> edit(a, 0, s));
                else edit(a, 0, "");
              }));
    }
  }

  void chat() {
    int inset = dp(Math.max(0, (getResources().getConfiguration().screenWidthDp - 920) / 2));
    body.setPadding(inset, dp(20), inset, dp(12));
    label(body, t("Editing ", "עריכת ") + p.clips.get(selected).label, 22);
    if (p.chat.isEmpty()) {
      label(body, t("Try an offline command", "נסו פקודה מקומית"), 16);
      for (String example :
          List.of("trim first 1s and mute", "split at 3s", "remove pauses", "caption שלום")) {
        var entry =
            button(
                body,
                example,
                false,
                () -> {
                  draft = example;
                  draw();
                });
        entry.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      }
    }
    for (String line : p.chat) {
      String[] parts = line.split("\n✓ ", 2);
      var request = label(body, parts[0], 16);
      surface(request, soft);
      request.setPadding(dp(16), dp(12), dp(16), dp(12));
      var layout = (LinearLayout.LayoutParams) request.getLayoutParams();
      layout.gravity = Gravity.END;
      layout.setMargins(dp(12), dp(18), dp(4), dp(8));
      if (parts.length == 2) {
        var executed =
            label(
                body,
                "✓  " + parts[1].replace("trimStart", "Trim start").replace("trimEnd", "Trim end"),
                16);
        executed.setPadding(dp(4), dp(14), dp(4), dp(18));
      }
    }
    button(
        body,
        t("Preview", "תצוגה") + "  ·  " + p.duration() / 1000d + "s  ▶",
        false,
        () -> {
          tab = 1;
          draw();
        });
    if (token != null)
      button(
          body,
          p.model,
          false,
          () ->
              async(
                  () -> {
                    var models = call(API + "models", token, null).getJSONArray("models");
                    String[] names = new String[models.length() + 2];
                    names[0] = "auto";
                    names[1] = "team";
                    for (int i = 0; i < models.length(); i++)
                      names[i + 2] = models.getJSONObject(i).getString("id");
                    return () ->
                        new AlertDialog.Builder(this)
                            .setItems(
                                names,
                                (d, i) -> {
                                  p.model = names[i];
                                  save();
                                  draw();
                                })
                            .show();
                  }));
    var composer = box(root, true);
    surface(composer, soft);
    composer.setPadding(dp(4), dp(4), dp(4), dp(4));
    var input = field(composer, t("Describe an edit", "תיאור העריכה"), draft);
    fill(input);
    input.setMaxLines(4);
    input.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {
            draft = s.toString();
          }

          public void afterTextChanged(android.text.Editable e) {}
        });
    button(
        composer,
        t("Apply", "ביצוע"),
        true,
        () -> {
          draft = input.getText().toString().trim();
          if (draft.isEmpty()) return;
          if (draft.equalsIgnoreCase("remove pauses") || draft.equals("הסרת הפסקות")) {
            var target = p.clips.get(selected);
            async(
                () -> {
                  var analysis = AudioScan.analyze(this, target);
                  return () -> {
                    if (analysis.cuts.isEmpty()) {
                      note(t("No pauses above 800 ms", "לא נמצאו הפסקות"));
                      return;
                    }
                    var next = analysis.ripple(p, selected);
                    long removed =
                        p.duration() - next.stream().mapToLong(Project.Clip::length).sum();
                    confirm(
                        t("Remove pauses? ", "להסיר הפסקות? ")
                            + analysis.cuts.size()
                            + "  ·  "
                            + removed / 1000d
                            + "s",
                        () -> {
                          p.commit(next);
                          p.chat.add(draft + "\n✓ −" + removed + " ms");
                          draft = "";
                          save();
                          draw();
                        });
                  };
                });
            return;
          }
          var local = Project.command(draft, selected);
          if (!local.isEmpty()) {
            applyPlan(local);
            return;
          }
          if (token == null) {
            note(
                t(
                    "Unknown command. Cloud planning requires sign-in.",
                    "פקודה לא מוכרת. יש להתחבר לתכנון בענן."));
            return;
          }
          confirm(
              t(
                      "Send prompt, clip timings and effects to OpenRouter? Uses ",
                      "לשלוח פקודה ותזמון לענן? עלות ")
                  + (p.model.equals("team") ? 2 : 1)
                  + t(" credits.", " נקודות."),
              () ->
                  async(
                      () -> {
                        JSONArray clips = new JSONArray();
                        for (var c : p.clips)
                          clips.put(
                              new JSONObject()
                                  .put("duration", c.length())
                                  .put("mute", c.mute)
                                  .put("mono", c.mono)
                                  .put("rotation", c.rotation));
                        var req =
                            new JSONObject()
                                .put("task", UUID.randomUUID().toString())
                                .put("model", p.model)
                                .put("prompt", draft)
                                .put("selected", selected)
                                .put("clips", clips);
                        var ops = call(API + "plan", token, req).getJSONArray("ops");
                        var plan = Arrays.asList(gson.fromJson(ops.toString(), Project.Op[].class));
                        return () -> confirm(ops.toString(), () -> applyPlan(plan));
                      }));
        });
  }

  void applyPlan(List<Project.Op> plan) {
    try {
      p.apply(plan);
      p.chat.add(
          draft
              + "\n✓ "
              + plan.stream()
                  .map(Project.Op::action)
                  .collect(java.util.stream.Collectors.joining(" · ")));
      draft = "";
      save();
      draw();
    } catch (Exception ex) {
      note(t("Invalid edit. No changes applied.", "פעולה לא חוקית. אין שינוי."));
    }
  }

  JSONObject snapshot() throws Exception {
    var json = new JSONObject(gson.toJson(p));
    json.remove("past");
    json.remove("future");
    json.remove("chat");
    for (String list : List.of("media", "clips")) {
      var array = json.getJSONArray(list);
      for (int i = 0; i < array.length(); i++) array.getJSONObject(i).remove("uri");
    }
    return json;
  }

  void sync() {
    confirm(
        t("Upload timeline, name and captions only?", "להעלות שם, ציר זמן וכיתובים בלבד?"),
        () ->
            async(
                () -> {
                  int rev = call(API + "projects", token, snapshot()).getInt("revision");
                  return () -> {
                    p.remote = rev;
                    save();
                    draw();
                    note(t("Synced", "סונכרן"));
                  };
                }));
  }

  void remote() {
    async(
        () -> {
          var rows = call(API + "projects", token, null).getJSONArray("projects");
          String[] names = new String[rows.length()];
          Project[] copies = new Project[rows.length()];
          for (int i = 0; i < names.length; i++) {
            var row = rows.getJSONObject(i);
            var copy = gson.fromJson(row.getJSONObject("data").toString(), Project.class);
            names[i] = copy.name;
            copies[i] = copy;
          }
          return () ->
              new AlertDialog.Builder(this)
                  .setTitle(t("Restore a copy", "שחזור עותק"))
                  .setItems(
                      names,
                      (d, i) -> {
                        Project a = copies[i],
                            local = gson.fromJson(store.getString(a.id, "null"), Project.class);
                        restoring = a;
                        for (var c : a.media) {
                          c.uri = null;
                          if (local != null)
                            for (var orig : local.media)
                              if (orig.label.equals(c.label) && orig.source == c.source)
                                c.uri = orig.uri;
                        }
                        relink();
                      })
                  .show();
        });
  }

  void relink() {
    Project a = restoring;
    for (var c : a.media)
      if (c.uri == null) {
        confirm(
            t("Locate the original file for ", "בחרו בקובץ המקורי של ")
                + c.label
                + " · "
                + c.source
                + " ms",
            () ->
                startActivityForResult(
                    new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .setType("video/*")
                        .addCategory(Intent.CATEGORY_OPENABLE),
                    2));
        return;
      }
    for (var c : a.clips) {
      c.uri = null;
      for (var orig : a.media)
        if (orig.label.equals(c.label) && orig.source == c.source) c.uri = orig.uri;
      if (c.uri == null) {
        note(t("Missing media", "מדיה חסרה"));
        return;
      }
    }
    restoring = null;
    a.id = UUID.randomUUID().toString();
    a.remote = 0;
    p = a;
    save();
    open(a);
  }

  void export() {
    if (p.clips.isEmpty()) {
      pick();
      return;
    }
    var progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    progress.setIndeterminate(true);
    var dialog =
        new AlertDialog.Builder(this)
            .setTitle("MP4 · H.264 · " + p.height + "p")
            .setView(progress)
            .setCancelable(false)
            .setNegativeButton(
                android.R.string.cancel,
                (d, i) -> {
                  if (job != null) {
                    job.cancel();
                    job = null;
                    temp.delete();
                  }
                })
            .show();
    Runnable fail =
        () -> {
          job = null;
          dialog.dismiss();
          if (temp != null) temp.delete();
          note(
              t(
                  "Export failed. Check storage, source and resolution.",
                  "הייצוא נכשל. בדקו נפח אחסון ורזולוציה."));
        };
    try {
      temp = File.createTempFile("render", ".mp4", getCacheDir());
      temp.delete();
      job =
          new Transformer.Builder(this)
              .setVideoMimeType(MimeTypes.VIDEO_H264)
              .setAudioMimeType(MimeTypes.AUDIO_AAC)
              .addListener(
                  new Transformer.Listener() {
                    public void onError(Composition c, ExportResult result, ExportException error) {
                      fail.run();
                    }

                    public void onCompleted(Composition c, ExportResult result) {
                      job = null;
                      dialog.dismiss();
                      File file = temp;
                      async(
                          () -> {
                            Uri uri = null;
                            var resolver = getContentResolver();
                            try {
                              var check = new MediaMetadataRetriever();
                              try {
                                check.setDataSource(file.getPath());
                                if (check.extractMetadata(17) == null
                                    || Long.parseLong(check.extractMetadata(9)) < 1)
                                  throw new IOException();
                              } finally {
                                check.release();
                              }
                              var values = new ContentValues();
                              values.put(
                                  "_display_name",
                                  "Editime-" + System.currentTimeMillis() + ".mp4");
                              values.put("mime_type", "video/mp4");
                              values.put("is_pending", 1);
                              uri =
                                  resolver.insert(
                                      MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
                              try (var in = new FileInputStream(file);
                                  var out = resolver.openOutputStream(uri)) {
                                byte[] buffer = new byte[65536];
                                for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
                              }
                              values.clear();
                              values.put("is_pending", 0);
                              if (resolver.update(uri, values, null, null) != 1)
                                throw new IOException();
                              Uri saved = uri;
                              return () ->
                                  confirm(
                                      t("Saved. Share video?", "נשמר. לשתף?"),
                                      () ->
                                          startActivity(
                                              Intent.createChooser(
                                                  new Intent(Intent.ACTION_SEND)
                                                      .setType("video/mp4")
                                                      .putExtra(Intent.EXTRA_STREAM, saved)
                                                      .addFlags(1),
                                                  "Editime")));
                            } catch (Exception e) {
                              if (uri != null) resolver.delete(uri, null, null);
                              throw e;
                            } finally {
                              file.delete();
                            }
                          });
                    }
                  })
              .build();
      job.start(Engine.compose(p, false), temp.getPath());
      progress.post(
          new Runnable() {
            public void run() {
              if (job == null) return;
              var holder = new ProgressHolder();
              if (job.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                progress.setIndeterminate(false);
                progress.setProgress(holder.progress);
              }
              progress.postDelayed(this, 350);
            }
          });
    } catch (Exception e) {
      fail.run();
    }
  }
}
