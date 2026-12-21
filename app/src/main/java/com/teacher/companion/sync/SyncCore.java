package com.teacher.companion.sync;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Three-way merge of two copies of the teacher's data (this device and the shared file),
 * using the copy saved at the last successful sync as the common starting point ("base").
 * Everything is a flat map key -> text, so the same code runs on the tablet and on the PC.
 */
public final class SyncCore {
    private SyncCore() { }

    /** One value that was changed differently on both sides since the last sync. */
    public static final class Conflict {
        public final String key;
        public final String local;    // value on this device (null = not present / deleted)
        public final String remote;   // value in the shared file (null = not present / deleted)
        public final String base;     // value at the last sync (null = did not exist)
        public Conflict(String key, String local, String remote, String base) {
            this.key = key; this.local = local; this.remote = remote; this.base = base;
        }
    }

    public static final class Result {
        public final Map<String, String> forLocal = new LinkedHashMap<>();   // what this device should now hold
        public final Map<String, String> forRemote = new LinkedHashMap<>();  // what the shared file should now hold
        public final Map<String, String> newBase = new LinkedHashMap<>();    // starting point for the next sync
        public final List<Conflict> conflicts = new ArrayList<>();
        public int pulled;   // values taken from the shared file
        public int pushed;   // values sent to the shared file
    }

    /** Turns a key into words for the conflict report. */
    public interface Labeler {
        String learner(String key);   // "Name — 4PS A", or "General" for settings
        String section(String key);   // "Marks notebook · Term 2"
        String item(String key);      // "Oral"
        String show(String key, String value);   // value in words ("Boy", "Reading"...)
    }

    private static boolean eq(String a, String b) { return a == null ? b == null : a.equals(b); }

    public static Result merge(Map<String, String> local, Map<String, String> remote, Map<String, String> base) {
        Result res = new Result();
        TreeSet<String> keys = new TreeSet<>();
        keys.addAll(local.keySet());
        keys.addAll(remote.keySet());
        keys.addAll(base.keySet());
        for (String k : keys) {
            String l = local.get(k), r = remote.get(k), b = base.get(k);
            if (eq(l, r)) {                       // same on both sides
                put(res.forLocal, k, l); put(res.forRemote, k, l); put(res.newBase, k, l);
            } else if (eq(l, b)) {                // only the shared file changed: take its value
                put(res.forLocal, k, r); put(res.forRemote, k, r); put(res.newBase, k, r);
                res.pulled++;
            } else if (eq(r, b)) {                // only this device changed: send it
                put(res.forLocal, k, l); put(res.forRemote, k, l); put(res.newBase, k, l);
                res.pushed++;
            } else {                              // both changed it, differently: keep both, ask the teacher
                put(res.forLocal, k, l); put(res.forRemote, k, r); put(res.newBase, k, b);
                res.conflicts.add(new Conflict(k, l, r, b));
            }
        }
        return res;
    }

    private static void put(Map<String, String> m, String k, String v) { if (v != null) m.put(k, v); }

    // ---------------------------------------------------------------- conflict report (HTML)

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String shown(Labeler lab, String key, String v) {
        return v == null ? "<i>(nothing)</i>" : esc(lab.show(key, v));
    }

    public static String reportHtml(List<Conflict> conflicts, Labeler lab, String thisDevice, String otherDevice,
                                    String otherSavedAt, String createdAt) {
        List<Conflict> sorted = new ArrayList<>(conflicts);
        sorted.sort(Comparator.comparing((Conflict c) -> lab.learner(c.key))
                .thenComparing(c -> lab.section(c.key)).thenComparing(c -> lab.item(c.key)));
        StringBuilder o = new StringBuilder();
        o.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>Sync conflicts</title><style>")
         .append("body{font-family:Segoe UI,Arial,sans-serif;margin:24px;color:#1c1b1f;max-width:1000px}")
         .append("h1{font-size:22px}h2{font-size:16px;margin:22px 0 6px;border-bottom:2px solid #ccc;padding-bottom:4px}")
         .append("table{border-collapse:collapse;width:100%}th,td{border:1px solid #bbb;padding:6px 8px;text-align:left;font-size:14px}")
         .append("th{background:#e8eaf6}td.a{background:#e3f2fd}td.b{background:#fff3e0}td.c{color:#666}")
         .append(".note{background:#fffde7;border:1px solid #e6d96a;padding:10px;border-radius:6px}")
         .append("</style></head><body>");
        o.append("<h1>Teaching Companion — sync conflicts</h1>");
        o.append("<p>Created ").append(esc(createdAt)).append(". This device: <b>").append(esc(thisDevice))
         .append("</b>. Shared file last saved by: <b>").append(esc(otherDevice)).append("</b>");
        if (otherSavedAt != null && !otherSavedAt.isEmpty()) o.append(" at ").append(esc(otherSavedAt));
        o.append(".</p>");
        o.append("<p class=\"note\"><b>").append(sorted.size()).append(" value(s)</b> were changed differently on both sides since the last sync. ")
         .append("<b>Nothing was overwritten</b>: each side still holds its own value. Everything else was merged automatically. ")
         .append("To decide, open the app on either device: menu &rarr; Sync &rarr; Resolve conflicts, and choose which value to keep for each line. ")
         .append("Then sync again.</p>");
        String lastLearner = null, lastSection = null;
        boolean open = false;
        for (Conflict c : sorted) {
            String lr = lab.learner(c.key);
            if (!lr.equals(lastLearner)) {
                if (open) o.append("</table>");
                o.append("<h2>").append(esc(lr)).append("</h2><table><tr><th>Where</th><th>Item</th><th>This device</th><th>Other device</th><th>At last sync</th></tr>");
                open = true; lastLearner = lr; lastSection = null;
            }
            String sec = lab.section(c.key);
            o.append("<tr><td>").append(sec.equals(lastSection) ? "" : esc(sec)).append("</td><td>").append(esc(lab.item(c.key))).append("</td>")
             .append("<td class=\"a\">").append(shown(lab, c.key, c.local)).append("</td>")
             .append("<td class=\"b\">").append(shown(lab, c.key, c.remote)).append("</td>")
             .append("<td class=\"c\">").append(shown(lab, c.key, c.base)).append("</td></tr>");
            lastSection = sec;
        }
        if (open) o.append("</table>");
        o.append("</body></html>");
        return o.toString();
    }
}
