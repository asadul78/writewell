package com.writewell.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.Spannable;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {

    // ---- colours ----
    static final int INK = 0xFF101418;
    static final int MUTE = 0xFF5B6670;
    static final int LINE = 0xFFE3E7EB;
    static final int CARD = 0xFFF6F8FA;
    static final int YELLOW = 0xFFFFD84A;
    static final int RED = 0xFFE5484D;
    static final int ORANGE = 0xFFF76B15;
    static final int TEAL = 0xFF12A594;
    static final int BLUE = 0xFF3E63DD;

    static final String[] LANG_CODES = {"en-US", "en-GB"};
    static final String[] LANG_NAMES = {"English (US)", "English (UK)"};
    static final String DEMO = "Their are many reason why students should learn to write good. "
            + "When you writes clearly, people understands your ideas more faster. "
            + "Me and my freind was working on a assignment last week, and we realised that we dont proof read enough.";

    static class Issue {
        int off, len;
        String orig, cat, msg;
        List<String> reps = new ArrayList<>();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoRun = this::check;

    private List<Issue> issues = new ArrayList<>();
    private boolean checked = false;
    private boolean applying = false;
    private int reqId = 0;
    private String filter = "all";

    private EditText editor;
    private Spinner lang;
    private Button checkBtn, allBtn, returnBtn;
    private CheckBox autoBox;
    private TextView status, stats, scoreNum, scoreLabel, scoreSub;
    private LinearLayout chips, cards;

    private boolean processText = false;

    // ------------------------------------------------------------------ setup

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(YELLOW);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.WHITE);

        // header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(YELLOW);
        header.setPadding(dp(16), dp(10), dp(8), dp(10));
        TextView title = text("Writewell", 22, INK, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        lang = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, LANG_NAMES);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        lang.setAdapter(ad);
        header.addView(lang);
        outer.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(16), dp(16), dp(32));
        scroll.addView(col);
        outer.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // editor
        editor = new EditText(this);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editor.setMinLines(8);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        editor.setTextColor(INK);
        editor.setHint("Type or paste your text here…");
        editor.setLineSpacing(0, 1.25f);
        editor.setPadding(dp(14), dp(14), dp(14), dp(14));
        editor.setBackground(box(Color.WHITE, LINE, 14));
        col.addView(editor, matchWrap());

        // buttons
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        checkBtn = button("Check", INK, YELLOW, INK);
        Button copyBtn = button("Copy", Color.WHITE, INK, LINE);
        Button clearBtn = button("Clear", Color.WHITE, INK, LINE);
        row.addView(checkBtn, weighted(1.4f));
        row.addView(copyBtn, weighted(1));
        row.addView(clearBtn, weighted(1));
        col.addView(row, matchWrap());

        returnBtn = button("Done — put text back", INK, Color.WHITE, INK);
        returnBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams rp = matchWrap();
        rp.topMargin = dp(8);
        col.addView(returnBtn, rp);

        autoBox = new CheckBox(this);
        autoBox.setText("Check as I type");
        autoBox.setTextColor(MUTE);
        autoBox.setChecked(true);
        col.addView(autoBox, matchWrap());

        status = text("", 14, MUTE, false);
        col.addView(status, matchWrap());

        stats = text("", 14, MUTE, false);
        stats.setPadding(dp(12), dp(10), dp(12), dp(10));
        stats.setBackground(box(CARD, CARD, 10));
        LinearLayout.LayoutParams sp = matchWrap();
        sp.topMargin = dp(8);
        col.addView(stats, sp);

        // score card
        LinearLayout score = new LinearLayout(this);
        score.setOrientation(LinearLayout.HORIZONTAL);
        score.setGravity(Gravity.CENTER_VERTICAL);
        score.setPadding(dp(16), dp(12), dp(16), dp(12));
        score.setBackground(box(YELLOW, YELLOW, 14));
        scoreNum = text("–", 48, INK, true);
        scoreNum.setPadding(0, 0, dp(16), 0);
        score.addView(scoreNum);
        LinearLayout sl = new LinearLayout(this);
        sl.setOrientation(LinearLayout.VERTICAL);
        scoreLabel = text("Writing score", 18, INK, true);
        scoreSub = text("Check your text to get a score.", 14, INK, false);
        sl.addView(scoreLabel);
        sl.addView(scoreSub);
        score.addView(sl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams scp = matchWrap();
        scp.topMargin = dp(16);
        col.addView(score, scp);

        // filter chips
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(12), 0, dp(4));
        hs.addView(chips);
        col.addView(hs, matchWrap());

        cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.VERTICAL);
        col.addView(cards, matchWrap());

        allBtn = button("Accept all suggestions", Color.WHITE, INK, INK);
        LinearLayout.LayoutParams ap = matchWrap();
        ap.topMargin = dp(10);
        col.addView(allBtn, ap);

        setContentView(outer);

        // ---- events ----
        checkBtn.setOnClickListener(v -> check());
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Writewell", editor.getText().toString()));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        });
        clearBtn.setOnClickListener(v -> {
            reqId++;
            issues.clear();
            checked = false;
            editor.setText("");
            setStatus("");
            render();
        });
        allBtn.setOnClickListener(v -> acceptAll());
        returnBtn.setOnClickListener(v -> {
            Intent out = new Intent();
            out.putExtra(Intent.EXTRA_PROCESS_TEXT, editor.getText().toString());
            setResult(RESULT_OK, out);
            finish();
        });
        lang.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (first) { first = false; return; }
                if (checked) check();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });

        // ---- starting text ----
        Intent in = getIntent();
        CharSequence incoming = null;
        if (in != null && Intent.ACTION_PROCESS_TEXT.equals(in.getAction())) {
            incoming = in.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            processText = !in.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false);
        } else if (in != null && Intent.ACTION_SEND.equals(in.getAction())) {
            incoming = in.getCharSequenceExtra(Intent.EXTRA_TEXT);
        }
        if (processText) returnBtn.setVisibility(View.VISIBLE);

        if (incoming != null) {
            editor.setText(incoming.toString());
        } else {
            editor.setText(prefs().getString("text", DEMO));
        }

        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (!applying) revalidate();
                render();
                handler.removeCallbacks(autoRun);
                if (autoBox.isChecked()) handler.postDelayed(autoRun, 1500);
            }
        });

        render();
        check();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!processText) prefs().edit().putString("text", editor.getText().toString()).apply();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("writewell", MODE_PRIVATE);
    }

    // ------------------------------------------------------------------ checking

    private void check() {
        handler.removeCallbacks(autoRun);
        final String txt = editor.getText().toString();
        if (txt.trim().isEmpty()) {
            reqId++;
            issues.clear();
            checked = false;
            setStatus("");
            render();
            return;
        }
        if (txt.length() > 19000) {
            setStatus("The free checker handles up to about 3,000 words at a time.");
            return;
        }
        final int id = ++reqId;
        final String code = LANG_CODES[Math.max(0, lang.getSelectedItemPosition())];
        checkBtn.setEnabled(false);
        checkBtn.setText("Checking…");
        new Thread(() -> {
            try {
                final List<Issue> res = callLanguageTool(txt, code);
                runOnUiThread(() -> {
                    if (id != reqId) return;
                    resetCheckButton();
                    if (!editor.getText().toString().equals(txt)) {
                        if (!autoBox.isChecked()) setStatus("Text changed. Tap Check again.");
                        return;
                    }
                    issues = res;
                    checked = true;
                    setStatus(res.isEmpty() ? "No issues found. Nice work!" : "");
                    render();
                });
            } catch (Exception e) {
                final String m = errorMessage(e);
                runOnUiThread(() -> {
                    if (id != reqId) return;
                    resetCheckButton();
                    setStatus(m);
                });
            }
        }).start();
    }

    private void resetCheckButton() {
        checkBtn.setEnabled(true);
        checkBtn.setText("Check");
    }

    private static String errorMessage(Exception e) {
        if (e instanceof UnknownHostException || e instanceof SocketTimeoutException
                || e instanceof java.net.ConnectException) {
            return "Couldn't reach the checker. Check your internet connection.";
        }
        String m = e.getMessage();
        return (m == null || m.isEmpty()) ? "Something went wrong. Try again." : m;
    }

    private static List<Issue> callLanguageTool(String txt, String code) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.languagetool.org/v2/check").openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
        c.setRequestProperty("Accept", "application/json");
        String body = "text=" + URLEncoder.encode(txt, "UTF-8") + "&language=" + URLEncoder.encode(code, "UTF-8");
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        int status = c.getResponseCode();
        if (status == 429) throw new IOException("Too many checks in a minute. Wait a moment and try again.");
        if (status != 200) throw new IOException("Checker error (" + status + "). Try again.");

        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        } finally {
            c.disconnect();
        }

        List<Issue> out = new ArrayList<>();
        JSONArray matches = new JSONObject(sb.toString()).getJSONArray("matches");
        int lastEnd = -1;
        for (int i = 0; i < matches.length(); i++) {
            JSONObject m = matches.getJSONObject(i);
            Issue x = new Issue();
            x.off = m.getInt("offset");
            x.len = m.getInt("length");
            if (x.off < 0 || x.len <= 0 || x.off + x.len > txt.length() || x.off < lastEnd) continue;
            x.orig = txt.substring(x.off, x.off + x.len);
            JSONObject rule = m.optJSONObject("rule");
            String type = rule == null ? "" : rule.optString("issueType", "");
            JSONObject catObj = rule == null ? null : rule.optJSONObject("category");
            String catId = catObj == null ? "" : catObj.optString("id", "");
            x.cat = mapCategory(type, catId);
            String shortMsg = m.optString("shortMessage", "");
            x.msg = shortMsg.isEmpty() ? m.optString("message", "Suggested change") : shortMsg;
            JSONArray reps = m.optJSONArray("replacements");
            if (reps != null) {
                for (int k = 0; k < reps.length() && x.reps.size() < 3; k++) {
                    String v = reps.getJSONObject(k).optString("value", null);
                    if (v != null) x.reps.add(v);
                }
            }
            out.add(x);
            lastEnd = x.off + x.len;
        }
        return out;
    }

    private static String mapCategory(String type, String cat) {
        if (type.equals("misspelling") || cat.equals("TYPOS")) return "spelling";
        if (type.equals("typographical") || cat.equals("PUNCTUATION") || cat.equals("TYPOGRAPHY")
                || cat.equals("CASING")) return "punctuation";
        if (type.equals("style") || type.equals("locale-violation") || type.equals("register")
                || cat.contains("STYLE") || cat.contains("REDUNDANCY") || cat.contains("PLAIN_ENGLISH")
                || cat.contains("COLLOQUIALISMS")) return "style";
        if (type.equals("grammar") || cat.equals("GRAMMAR") || cat.equals("CONFUSED_WORDS")) return "grammar";
        return "style";
    }

    // ------------------------------------------------------------------ editing

    /** After the user types, keep suggestions whose text is still there (possibly moved). */
    private void revalidate() {
        String t = editor.getText().toString();
        List<Issue> keep = new ArrayList<>();
        for (Issue x : issues) {
            if (x.off + x.len <= t.length() && t.startsWith(x.orig, x.off)) {
                keep.add(x);
                continue;
            }
            int i = t.indexOf(x.orig, Math.max(0, x.off - 60));
            if (i >= 0 && i < x.off + 120) {
                x.off = i;
                keep.add(x);
            }
        }
        Collections.sort(keep, (a, b) -> Integer.compare(a.off, b.off));
        issues = keep;
    }

    private void apply(Issue x, String rep) {
        Editable ed = editor.getText();
        String t = ed.toString();
        if (!issues.contains(x) || x.off + x.len > t.length() || !t.startsWith(x.orig, x.off)) return;
        int start = x.off, end = x.off + x.len, delta = rep.length() - x.len;
        List<Issue> keep = new ArrayList<>();
        for (Issue y : issues) {
            if (y == x) continue;
            if (y.off >= end) { y.off += delta; keep.add(y); }
            else if (y.off + y.len <= start) keep.add(y);
        }
        issues = keep;
        applying = true;
        ed.replace(start, end, rep);
        applying = false;
    }

    private void acceptAll() {
        List<Issue> snap = new ArrayList<>(issues);
        Collections.reverse(snap);
        for (Issue x : snap) {
            if (!x.reps.isEmpty()) apply(x, x.reps.get(0));
        }
        render();
    }

    // ------------------------------------------------------------------ drawing

    private void render() {
        Editable ed = editor.getText();
        for (BackgroundColorSpan s : ed.getSpans(0, ed.length(), BackgroundColorSpan.class)) ed.removeSpan(s);
        for (Issue x : issues) {
            if (x.off + x.len <= ed.length()) {
                int c = colorOf(x.cat);
                int tint = Color.argb(70, Color.red(c), Color.green(c), Color.blue(c));
                ed.setSpan(new BackgroundColorSpan(tint), x.off, x.off + x.len, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        int words = renderStats(ed.toString());
        renderScore(words);
        renderChips();
        renderCards();
    }

    private int renderStats(String t) {
        String s = t.trim();
        List<String> words = new ArrayList<>();
        if (!s.isEmpty()) {
            for (String w : s.split("\\s+")) if (w.matches(".*[A-Za-z0-9].*")) words.add(w);
        }
        int sentences = 0;
        if (!s.isEmpty()) {
            for (String part : s.split("[.!?]+")) if (part.matches("(?s).*[A-Za-z0-9].*")) sentences++;
            sentences = Math.max(1, sentences);
        }
        int n = words.size();
        int minutes = n == 0 ? 0 : Math.max(1, Math.round(n / 230f));
        String read = "–";
        if (n >= 5) {
            int syl = 0;
            for (String w : words) syl += syllables(w);
            double f = 206.835 - 1.015 * ((double) n / sentences) - 84.6 * ((double) syl / n);
            read = f >= 70 ? "Easy" : f >= 50 ? "Standard" : f >= 30 ? "Hard" : "Very hard";
        }
        stats.setText(n + " words  ·  " + sentences + " sentences  ·  " + minutes + " min read  ·  Readability: " + read);
        return n;
    }

    private static int syllables(String word) {
        String w = word.toLowerCase().replaceAll("[^a-z]", "");
        if (w.length() <= 3) return 1;
        w = w.replaceAll("(?:[^laeiouy]es|ed|[^laeiouy]e)$", "").replaceAll("^y", "");
        int count = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[aeiouy]{1,2}").matcher(w);
        while (m.find()) count++;
        return Math.max(1, count);
    }

    private void renderScore(int words) {
        if (!checked) {
            scoreNum.setText("–");
            scoreLabel.setText("Writing score");
            scoreSub.setText("Check your text to get a score.");
            return;
        }
        double pen = 0;
        for (Issue x : issues) pen += (x.cat.equals("spelling") || x.cat.equals("grammar")) ? 4 : x.cat.equals("punctuation") ? 2 : 1.5;
        int sc = (int) Math.round(100 - pen * 120 / Math.max(words, 30));
        sc = Math.max(0, Math.min(100, sc));
        scoreNum.setText(String.valueOf(sc));
        scoreLabel.setText(sc >= 90 ? "Excellent" : sc >= 75 ? "Good — a few fixes" : sc >= 50 ? "Needs work" : "Many issues");
        scoreSub.setText(issues.isEmpty() ? "No issues found." : issues.size() + (issues.size() == 1 ? " suggestion left" : " suggestions left"));
    }

    private void renderChips() {
        chips.removeAllViews();
        String[] cats = {"all", "spelling", "grammar", "punctuation", "style"};
        for (String c : cats) {
            int n = 0;
            for (Issue x : issues) if (c.equals("all") || x.cat.equals(c)) n++;
            TextView chip = text(cap(c) + "  " + n, 14, INK, true);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setBackground(box(Color.WHITE, c.equals(filter) ? INK : LINE, 99));
            if (!c.equals("all")) {
                chip.setCompoundDrawablesRelativeWithIntrinsicBounds(dot(colorOf(c)), null, null, null);
                chip.setCompoundDrawablePadding(dp(6));
            }
            final String f = c;
            chip.setOnClickListener(v -> { filter = f; renderChips(); renderCards(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            chips.addView(chip, lp);
        }
    }

    private void renderCards() {
        cards.removeAllViews();
        boolean any = false;
        boolean anyFix = false;
        for (final Issue x : issues) {
            if (!x.reps.isEmpty()) anyFix = true;
            if (!filter.equals("all") && !x.cat.equals(filter)) continue;
            any = true;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(10));
            card.setBackground(box(Color.WHITE, LINE, 12));

            TextView head = text(cap(x.cat), 13, MUTE, true);
            head.setCompoundDrawablesRelativeWithIntrinsicBounds(dot(colorOf(x.cat)), null, null, null);
            head.setCompoundDrawablePadding(dp(6));
            card.addView(head);

            TextView msg = text(x.msg, 15, INK, false);
            msg.setPadding(0, dp(4), 0, dp(8));
            card.addView(msg);

            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout fx = new LinearLayout(this);
            fx.setOrientation(LinearLayout.HORIZONTAL);
            fx.setGravity(Gravity.CENTER_VERTICAL);
            if (!x.reps.isEmpty()) {
                TextView old = text(x.orig, 15, RED, false);
                old.setPaintFlags(old.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                fx.addView(old);
                fx.addView(text("  →  ", 15, MUTE, false));
                for (final String r : x.reps) {
                    Button b = button(r.isEmpty() ? "(remove)" : r, INK, Color.WHITE, INK);
                    b.setOnClickListener(v -> { apply(x, r); render(); });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
                    lp.rightMargin = dp(6);
                    fx.addView(b, lp);
                }
            }
            TextView dismiss = text("Dismiss", 14, MUTE, false);
            dismiss.setPadding(dp(10), dp(12), dp(10), dp(12));
            dismiss.setOnClickListener(v -> { issues.remove(x); render(); });
            fx.addView(dismiss);
            hs.addView(fx);
            card.addView(hs);

            card.setOnClickListener(v -> {
                if (x.off + x.len <= editor.length()) {
                    editor.requestFocus();
                    editor.setSelection(x.off, x.off + x.len);
                }
            });

            LinearLayout.LayoutParams lp = matchWrap();
            lp.topMargin = dp(8);
            cards.addView(card, lp);
        }
        if (!any) {
            TextView empty = text(checked ? "Nothing to fix here. Nice work!" : "Suggestions will appear here.", 15, MUTE, false);
            empty.setPadding(dp(2), dp(10), 0, 0);
            cards.addView(empty);
        }
        allBtn.setVisibility(anyFix ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ helpers

    private void setStatus(String s) {
        status.setText(s);
        status.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static int colorOf(String cat) {
        switch (cat) {
            case "spelling": return RED;
            case "grammar": return ORANGE;
            case "punctuation": return TEAL;
            default: return BLUE;
        }
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String label, int bg, int fg, int border) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(box(bg, border, 10));
        b.setStateListAnimator(null);
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        return b;
    }

    private GradientDrawable box(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(2), stroke);
        return g;
    }

    private GradientDrawable dot(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setSize(dp(10), dp(10));
        return g;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weighted(float w) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), w);
        lp.rightMargin = dp(8);
        return lp;
    }
}
