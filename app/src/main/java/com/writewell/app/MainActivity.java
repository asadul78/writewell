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

    // AI mode
    private TextView engineTag;
    private EditText keyField;
    private LinearLayout toneRow;
    static final String GEMINI_MODEL = "gemini-flash-latest";
    static final String CLAUDE_MODEL = "claude-sonnet-5-5";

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

        engineTag = text("", 13, MUTE, true);
        col.addView(engineTag, matchWrap());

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

        // ---- AI mode section ----
        LinearLayout ai = new LinearLayout(this);
        ai.setOrientation(LinearLayout.VERTICAL);
        ai.setPadding(dp(14), dp(14), dp(14), dp(14));
        ai.setBackground(box(CARD, LINE, 14));
        ai.addView(text("AI mode — Grammarly-level accuracy", 17, INK, true));
        TextView aiHelp = text("Paste a free Google Gemini API key (or a Claude API key) to check with AI. "
                + "It understands whole sentences, so it catches far more than the standard checker. "
                + "Get a free Gemini key at https://aistudio.google.com/apikey", 14, MUTE, false);
        aiHelp.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
        aiHelp.setText(aiHelp.getText());
        aiHelp.setPadding(0, dp(4), 0, dp(8));
        ai.addView(aiHelp);
        keyField = new EditText(this);
        keyField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyField.setHint("Paste API key here");
        keyField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        keyField.setSingleLine(true);
        keyField.setPadding(dp(12), dp(10), dp(12), dp(10));
        keyField.setBackground(box(Color.WHITE, LINE, 10));
        keyField.setText(prefs().getString("key", ""));
        ai.addView(keyField, matchWrap());
        LinearLayout keyRow = new LinearLayout(this);
        keyRow.setPadding(0, dp(8), 0, 0);
        Button saveKey = button("Save key", INK, YELLOW, INK);
        Button removeKey = button("Remove", Color.WHITE, INK, LINE);
        keyRow.addView(saveKey, weighted(1));
        keyRow.addView(removeKey, weighted(1));
        ai.addView(keyRow, matchWrap());

        toneRow = new LinearLayout(this);
        toneRow.setOrientation(LinearLayout.VERTICAL);
        toneRow.setPadding(0, dp(12), 0, 0);
        toneRow.addView(text("Rewrite the whole text", 15, INK, true));
        String[][] tones = {{"More formal", "more formal and professional"},
                {"Friendlier", "warmer and friendlier"},
                {"Shorter", "about 40% shorter while keeping every key point"},
                {"Clearer", "clearer and easier to read, with simpler sentences"}};
        LinearLayout tr1 = new LinearLayout(this), tr2 = new LinearLayout(this);
        tr1.setPadding(0, dp(6), 0, 0);
        tr2.setPadding(0, dp(6), 0, 0);
        for (int i = 0; i < tones.length; i++) {
            final String how = tones[i][1];
            Button tb = button(tones[i][0], Color.WHITE, INK, LINE);
            tb.setOnClickListener(v -> rewrite(how));
            (i < 2 ? tr1 : tr2).addView(tb, weighted(1));
        }
        toneRow.addView(tr1, matchWrap());
        toneRow.addView(tr2, matchWrap());
        ai.addView(toneRow, matchWrap());

        LinearLayout.LayoutParams aip = matchWrap();
        aip.topMargin = dp(22);
        col.addView(ai, aip);

        saveKey.setOnClickListener(v -> {
            prefs().edit().putString("key", keyField.getText().toString().trim()).apply();
            updateEngine();
            Toast.makeText(this, apiKey().isEmpty() ? "No key entered" : "Saved. AI mode is on.", Toast.LENGTH_SHORT).show();
            if (!apiKey().isEmpty()) check();
        });
        removeKey.setOnClickListener(v -> {
            keyField.setText("");
            prefs().edit().remove("key").apply();
            updateEngine();
            check();
        });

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
                if (autoBox.isChecked()) handler.postDelayed(autoRun, apiKey().isEmpty() ? 1500 : 3000);
            }
        });

        updateEngine();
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
        final String key = apiKey();
        if (key.isEmpty() && txt.length() > 19000) {
            setStatus("The free checker handles up to about 3,000 words at a time.");
            return;
        }
        final int id = ++reqId;
        final String code = LANG_CODES[Math.max(0, lang.getSelectedItemPosition())];
        checkBtn.setEnabled(false);
        checkBtn.setText("Checking…");
        new Thread(() -> {
            try {
                List<Issue> got;
                String note = "";
                if (!key.isEmpty()) {
                    try {
                        got = callAI(txt, code, key);
                    } catch (Exception ae) {
                        got = callLanguageTool(txt, code);
                        note = "AI check failed: " + errorMessage(ae) + " Showing standard results instead.";
                    }
                } else {
                    got = callLanguageTool(txt, code);
                }
                final List<Issue> res = got;
                final String fnote = note;
                runOnUiThread(() -> {
                    if (id != reqId) return;
                    resetCheckButton();
                    if (!editor.getText().toString().equals(txt)) {
                        if (!autoBox.isChecked()) setStatus("Text changed. Tap Check again.");
                        return;
                    }
                    issues = res;
                    checked = true;
                    setStatus(!fnote.isEmpty() ? fnote : res.isEmpty() ? "No issues found. Nice work!" : "");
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
        String body = "text=" + URLEncoder.encode(txt, "UTF-8") + "&language=" + URLEncoder.encode(code, "UTF-8")
                + "&level=picky";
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

    // ------------------------------------------------------------------ AI mode

    private String apiKey() {
        return prefs().getString("key", "").trim();
    }

    private void updateEngine() {
        String k = apiKey();
        if (k.isEmpty()) {
            engineTag.setText("Checker: Standard (free). Add an AI key below for better accuracy.");
            toneRow.setVisibility(View.GONE);
        } else {
            engineTag.setText(k.startsWith("sk-ant-") ? "Checker: AI (Claude)" : "Checker: AI (Gemini)");
            toneRow.setVisibility(View.VISIBLE);
        }
    }

    /** Sends a prompt to Gemini or Claude, depending on the key, and returns the text answer. */
    private static String askAI(String prompt, String key, boolean json) throws Exception {
        if (key.startsWith("sk-ant-")) {
            JSONObject msg = new JSONObject().put("role", "user").put("content", prompt);
            JSONObject body = new JSONObject()
                    .put("model", CLAUDE_MODEL)
                    .put("max_tokens", 4096)
                    .put("messages", new JSONArray().put(msg));
            String res = postJson("https://api.anthropic.com/v1/messages", body.toString(),
                    new String[][]{{"x-api-key", key}, {"anthropic-version", "2023-06-01"}});
            JSONArray content = new JSONObject(res).getJSONArray("content");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < content.length(); i++) {
                JSONObject part = content.getJSONObject(i);
                if ("text".equals(part.optString("type"))) sb.append(part.optString("text"));
            }
            return sb.toString();
        } else {
            JSONObject gen = new JSONObject().put("temperature", 0);
            if (json) gen.put("responseMimeType", "application/json");
            JSONObject body = new JSONObject()
                    .put("contents", new JSONArray().put(new JSONObject()
                            .put("role", "user")
                            .put("parts", new JSONArray().put(new JSONObject().put("text", prompt)))))
                    .put("generationConfig", gen);
            String res = postJson("https://generativelanguage.googleapis.com/v1beta/models/" + GEMINI_MODEL + ":generateContent",
                    body.toString(), new String[][]{{"x-goog-api-key", key}});
            JSONArray cands = new JSONObject(res).optJSONArray("candidates");
            if (cands == null || cands.length() == 0) throw new IOException("The AI gave no answer. Try again.");
            JSONObject content = cands.getJSONObject(0).optJSONObject("content");
            JSONArray parts = content == null ? null : content.optJSONArray("parts");
            if (parts == null) throw new IOException("The AI gave no answer. Try again.");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject p = parts.getJSONObject(i);
                if (!p.optBoolean("thought", false)) sb.append(p.optString("text"));
            }
            return sb.toString();
        }
    }

    private static String postJson(String url, String json, String[][] headers) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(90000);
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        for (String[] h : headers) c.setRequestProperty(h[0], h[1]);
        try (OutputStream os = c.getOutputStream()) {
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            }
        }
        c.disconnect();
        if (code == 200) return sb.toString();
        String body = sb.toString();
        if (code == 429) throw new IOException("AI usage limit reached for now. Wait a minute and try again.");
        if (code == 401 || code == 403 || body.contains("API_KEY_INVALID") || body.contains("authentication_error"))
            throw new IOException("Your API key isn't valid. Check it and save it again.");
        String detail = "";
        try {
            JSONObject err = new JSONObject(body).optJSONObject("error");
            if (err != null) detail = " " + err.optString("message", "");
        } catch (Exception ignored) { }
        throw new IOException("AI error (" + code + ")." + (detail.length() > 160 ? detail.substring(0, 160) : detail));
    }

    private static List<Issue> callAI(String txt, String code, String key) throws Exception {
        String variety = code.equals("en-GB") ? "British" : "American";
        String prompt = "You are a meticulous " + variety + " English proofreader, as accurate as Grammarly Premium. "
                + "Find every spelling, grammar, punctuation, word-choice, style and clarity problem in the TEXT below. "
                + "Use " + variety + " spelling.\n"
                + "Return ONLY JSON, no markdown: {\"issues\":[{\"original\":\"exact substring copied character-for-character from TEXT, "
                + "as short as possible but including a neighbouring word if it would otherwise appear more than once\","
                + "\"replacements\":[\"best corrected version of that substring\",\"optional second option\"],"
                + "\"category\":\"spelling|grammar|punctuation|style|clarity\","
                + "\"message\":\"plain explanation, at most 14 words\"}]}\n"
                + "Rules: list issues in the order they appear; never flag text that is already correct; issues must not overlap; "
                + "keep each original short (a word or a short phrase, not a whole sentence, unless the sentence must be restructured); "
                + "at most 60 issues.\n\nTEXT:\n<<<\n" + txt + "\n>>>";
        String ans = askAI(prompt, key, true);
        int a = ans.indexOf('{'), b = ans.lastIndexOf('}');
        if (a < 0 || b <= a) throw new IOException("The AI answer could not be read. Try again.");
        JSONArray arr = new JSONObject(ans.substring(a, b + 1)).optJSONArray("issues");
        List<Issue> out = new ArrayList<>();
        if (arr == null) return out;
        int cur = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject it = arr.optJSONObject(i);
            if (it == null) continue;
            String o = it.optString("original", "");
            if (o.isEmpty()) continue;
            int at = txt.indexOf(o, cur);
            if (at < 0) at = txt.indexOf(o);
            if (at < 0) continue;
            boolean overlap = false;
            for (Issue y : out) if (at < y.off + y.len && y.off < at + o.length()) { overlap = true; break; }
            if (overlap) continue;
            Issue x = new Issue();
            x.off = at;
            x.len = o.length();
            x.orig = o;
            String c = it.optString("category", "style");
            x.cat = c.equals("spelling") || c.equals("grammar") || c.equals("punctuation") ? c : "style";
            x.msg = it.optString("message", "Suggested change");
            JSONArray reps = it.optJSONArray("replacements");
            if (reps != null) {
                for (int k = 0; k < reps.length() && x.reps.size() < 3; k++) {
                    String r = reps.optString(k, null);
                    if (r != null && !r.equals(o)) x.reps.add(r);
                }
            }
            out.add(x);
            cur = at + o.length();
        }
        Collections.sort(out, (p, q) -> Integer.compare(p.off, q.off));
        return out;
    }

    private void rewrite(String how) {
        final String txt = editor.getText().toString().trim();
        final String key = apiKey();
        if (txt.isEmpty() || key.isEmpty()) return;
        setStatus("Rewriting…");
        new Thread(() -> {
            String result, err = null;
            try {
                result = askAI("Rewrite the TEXT below to be " + how + ". Fix all spelling and grammar. "
                        + "Keep the same meaning, language and point of view. Reply with only the rewritten text, "
                        + "no preface, no quotes, no markdown.\n\nTEXT:\n" + txt, key, false).trim();
            } catch (Exception e) {
                result = null;
                err = errorMessage(e);
            }
            final String fr = result, fe = err;
            runOnUiThread(() -> {
                if (fe != null || fr == null || fr.isEmpty()) {
                    setStatus(fe != null ? fe : "The AI gave no answer. Try again.");
                    return;
                }
                setStatus("");
                showRewrite(fr);
            });
        }).start();
    }

    private void showRewrite(final String result) {
        ScrollView sv = new ScrollView(this);
        TextView tv = text(result, 16, INK, false);
        tv.setTextIsSelectable(true);
        tv.setPadding(dp(20), dp(12), dp(20), dp(12));
        sv.addView(tv);
        new android.app.AlertDialog.Builder(this)
                .setTitle("Rewritten text")
                .setView(sv)
                .setPositiveButton("Use this", (d, w) -> {
                    issues.clear();
                    editor.setText(result);
                    check();
                })
                .setNeutralButton("Copy", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("Writewell", result));
                    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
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
