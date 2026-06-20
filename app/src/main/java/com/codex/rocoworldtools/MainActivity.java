package com.codex.rocoworldtools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String PREFS = "roco_tools_prefs";
    private static final String PREF_DATA_JSON = "data_json";
    private static final String PREF_DATA_URL = "data_url";
    private static final String PREF_LAST_UPDATE = "last_update";
    private static final String PREF_FAVORITES = "favorites";
    private static final String PREF_RECENT = "recent";
    private static final String PREF_MERCHANT_JSON = "merchant_feed_json";
    private static final String PREF_MERCHANT_URL = "merchant_feed_url";
    private static final String PREF_MERCHANT_ETAG = "merchant_feed_etag";
    private static final String PREF_MERCHANT_LAST_CHECK = "merchant_feed_last_check";
    private static final String PREF_MERCHANT_LAST_SUCCESS = "merchant_feed_last_success";
    private static final String PREF_MERCHANT_SOURCE = "merchant_source";
    private static final String PREF_ROCOM_BASE_URL = "rocom_base_url";
    private static final String PREF_SHINY_TARGET = "shiny_target";
    private static final String PREF_SHINY_ATTEMPTS = "shiny_attempts";
    private static final String PREF_SHINY_CAPTURES = "shiny_captures";
    private static final String PREF_MAP_NOTES = "map_notes";
    private static final String PREF_PVP_NOTES = "pvp_notes";
    private static final String PREF_DIAGNOSTICS = "diagnostics";
    private static final String LOG_TAG = "RocoWorldTools";
    private static final long MERCHANT_REFRESH_WINDOW_MS = 2L * 60L * 60L * 1000L;
    private static final String DEFAULT_MERCHANT_URL = "https://cdn.jsdelivr.net/gh/<GitHub用户名>/roco-world-data@main/merchant-feed.json";
    private static final String DEFAULT_ROCOM_BASE_URL = "https://wegame.shallow.ink";
    private static final String MERCHANT_SOURCE_ROCOM = "rocom";
    private static final String MERCHANT_SOURCE_JSON = "json";

    private final int yellow = Color.rgb(239, 204, 82);
    private final int yellowDeep = Color.rgb(222, 181, 48);
    private final int ink = Color.rgb(21, 22, 26);
    private final int muted = Color.rgb(104, 104, 104);
    private final int cardStroke = Color.rgb(245, 245, 245);
    private final int iconGray = Color.rgb(74, 74, 70);
    private final int softLine = Color.rgb(228, 228, 228);
    private final int navBlack = Color.rgb(10, 11, 15);
    private final int pink = Color.rgb(255, 208, 225);

    private SharedPreferences prefs;
    private DataBundle data;
    private MerchantFeed merchantFeed;
    private FrameLayout root;
    private LinearLayout content;
    private LinearLayout merchantResults;
    private LinearLayout homeSearchResults;
    private EditText searchBox;
    private String page = "home";
    private String selectedAttackType = "";
    private String selectedDefenseType = "";
    private String merchantQuery = "";
    private String homeQuery = "";
    private String pageQuery = "";
    private String merchantRecommendationFilter = "\u5168\u90e8\u5efa\u8bae";
    private boolean merchantRefreshInFlight;
    private String eggLookupText = "";
    private boolean eggLookupInFlight;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable merchantClockRunnable = new Runnable() {
        @Override public void run() {
            if ("merchants".equals(page) && merchantResults != null) {
                renderMerchantResults();
                mainHandler.postDelayed(this, 60000L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        data = loadDataBundle();
        merchantFeed = loadMerchantFeed();
        buildShell();
    }

    @Override
    public void onBackPressed() {
        if (!"home".equals(page)) {
            openPage("home");
        } else {
            super.onBackPressed();
        }
    }

    private void buildShell() {
        root = new FrameLayout(this);
        setContentView(root);
        root.addView(new PatternView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(18), dp(8), dp(18), 0);
        root.addView(main, new FrameLayout.LayoutParams(-1, -1));

        TextView title = text(titleForPage(), "home".equals(page) ? 38 : 31, ink, true);
        title.setIncludeFontPadding(false);
        title.setPadding(0, dp(4), 0, dp(16));
        main.addView(title, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroller = new ScrollView(this);
        scroller.setClipToPadding(false);
        scroller.setPadding(0, 0, 0, dp(112));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroller.addView(content);
        main.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1));

        renderContent();
        addBottomNav();
    }

    private void renderContent() {
        content.removeAllViews();
        if ("home".equals(page)) renderToolGrid();
        else if ("types".equals(page)) renderTypeChart();
        else if ("merchants".equals(page)) renderMerchants();
        else if ("groups".equals(page)) renderGroups();
        else if ("spirits".equals(page)) renderSpirits();
        else if ("settings".equals(page)) renderSettings();
        else if ("records".equals(page)) renderRecords();
        else if ("map".equals(page)) renderMapNotes();
        else if ("pvp".equals(page)) renderPvpNotes();
        else renderStubPage();
    }

    private void renderToolGrid() {
        addHomeSearchBox();
        homeSearchResults = new LinearLayout(this);
        homeSearchResults.setOrientation(LinearLayout.VERTICAL);
        content.addView(homeSearchResults, new LinearLayout.LayoutParams(-1, -2));
        renderHomeSearchResults();
        addToolRow(
                tool("\\u5f02\\u8272\\u8bb0\\u5f55", "\\u5237\\u5ba0\\u4f1a\\u8bdd\\u4e0e\\u6355\\u6349\\u7edf\\u8ba1", "record", "records", false),
                tool("\\u5c5e\\u6027\\u514b\\u5236\\u8868", "\\u67e5\\u76f8\\u751f\\u76f8\\u514b\\u4e0e\\u500d\\u7387\\u7ed3\\u7b97", "shield", "types", false));
        addToolRow(
                tool("\\u5b75\\u86cb\\u67e5\\u8be2", "\\u6839\\u636e\\u4f53\\u91cd\\u548c\\u8eab\\u9ad8\\u8fdb\\u884c\\u67e5\\u8be2", "egg", "groups", false),
                tool("\\u8fdc\\u884c\\u5546\\u4eba", "\\u67e5\\u770b\\u5f53\\u524d\\u8f6e\\u6b21\\u5546\\u54c1", "merchant", "merchants", false));
        addToolRow(
                tool("\\u5df4\\u5df4\\u535a\\u5f08", "PVP\\u6a21\\u62df\\u5668", "duel", "baba", true),
                tool("\\u5730\\u56fe\\u5e7f\\u573a", "\\u8def\\u7ebf / \\u8d44\\u6e90\\u70b9", "map", "map", false));
        addToolRow(
                tool("PVP\\u9635\\u5bb9", "\\u67e5\\u770b\\u73a9\\u5bb6\\u5206\\u4eab\\u7684\\u9635\\u5bb9\\u63a8\\u8350", "flag", "pvp", false),
                tool("\\u914d\\u79cd\\u6a21\\u62df\\u5668", "\\u7cbe\\u7075\\u86cb\\u7ec4\\u914d\\u79cd\\u4e0e\\u540e\\u4ee3\\u9884\\u89c8", "incubator", "groups", false));
    }

    private void addHomeSearchBox() {
        searchBox = new EditText(this);
        searchBox.setHint(ui("\\u641c\\u7d22\\u7cbe\\u7075\\u3001\\u5546\\u54c1\\u3001\\u86cb\\u7ec4\\u6216\\u6750\\u6599"));
        searchBox.setSingleLine(true);
        searchBox.setText(homeQuery);
        searchBox.setTextSize(15);
        searchBox.setTextColor(ink);
        searchBox.setHintTextColor(muted);
        searchBox.setPadding(dp(14), 0, dp(14), 0);
        searchBox.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, 0, 0, dp(12));
        content.addView(searchBox, params);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                homeQuery = s.toString().trim();
                renderHomeSearchResults();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void renderHomeSearchResults() {
        if (homeSearchResults == null) return;
        homeSearchResults.removeAllViews();
        if (homeQuery.length() == 0) return;
        List<SearchResult> results = globalSearchResults(homeQuery);
        TextView label = text("\\u641c\\u7d22\\u7ed3\\u679c", 17, ink, true);
        label.setPadding(0, dp(2), 0, dp(8));
        homeSearchResults.addView(label, new LinearLayout.LayoutParams(-1, -2));
        if (results.isEmpty()) {
            TextView empty = text("\\u6ca1\\u6709\\u627e\\u5230\\u5339\\u914d\\u8d44\\u6599", 14, muted, false);
            empty.setPadding(dp(14), dp(14), dp(14), dp(14));
            empty.setBackground(roundRect(Color.WHITE, cardStroke, 12));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, 0, 0, dp(12));
            homeSearchResults.addView(empty, params);
            return;
        }
        for (final SearchResult result : results) {
            LinearLayout card = makeRecordCard(result.title, result.subtitle + "\n" + result.body,
                    result.favoriteKey, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            addRecent(result.favoriteKey);
                            openDetail(result.favoriteKey, result.title, result.body);
                        }
                    });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, 0, 0, dp(10));
            homeSearchResults.addView(card, params);
        }
    }

    private List<SearchResult> globalSearchResults(String keyword) {
        List<SearchResult> results = new ArrayList<SearchResult>();
        for (Spirit spirit : data.spirits) {
            if (matchesSpirit(spirit, keyword)) {
                results.add(new SearchResult("spirit:" + spirit.id, spirit.name,
                        "\\u7cbe\\u7075 - " + join(spirit.types, " / "),
                        spirit.location + "\n\\u6280\\u80fd\\uff1a" + join(spirit.skills, "\\u3001")));
            }
        }
        for (CultivationGroup group : data.groups) {
            if (matchesGroup(group, keyword)) {
                results.add(new SearchResult("group:" + group.id, group.name, "\\u57f9\\u517b\\u5206\\u7ec4",
                        group.rules + "\n\\u7cbe\\u7075\\uff1a" + join(group.spirits, "\\u3001")));
            }
        }
        if (merchantFeed != null) {
            addMerchantRotationSearchResult(results, merchantFeed.current, keyword);
            for (MerchantRotation rotation : merchantFeed.history) addMerchantRotationSearchResult(results, rotation, keyword);
        }
        if (results.size() > 20) return new ArrayList<SearchResult>(results.subList(0, 20));
        return results;
    }

    private void addMerchantRotationSearchResult(List<SearchResult> results, MerchantRotation rotation, String keyword) {
        if (rotation == null || rotation.isNoCurrent() || !matchesMerchantRotation(rotation, keyword)) return;
        results.add(new SearchResult("merchant_rotation:" + rotation.id, rotation.name,
                "\\u5546\\u4eba - " + rotation.location, merchantRotationBodyForSearch(rotation)));
    }

    private boolean matchesMerchantRotation(MerchantRotation rotation, String keyword) {
        StringBuilder text = new StringBuilder();
        text.append(rotation.name).append(' ').append(rotation.location).append(' ')
                .append(rotation.refresh).append(' ').append(rotation.note);
        for (MerchantItem item : rotation.items) {
            text.append(' ').append(item.name).append(' ').append(item.price).append(' ')
                    .append(item.category).append(' ').append(item.recommendation).append(' ').append(item.note);
        }
        return contains(text.toString(), keyword);
    }

    private String merchantRotationBodyForSearch(MerchantRotation rotation) {
        StringBuilder body = new StringBuilder();
        body.append("\\u72b6\\u6001\\uff1a").append(rotationStatus(rotation))
                .append("\n\\u7ed3\\u675f\\uff1a").append(rotation.endsAt);
        for (MerchantItem item : rotation.items) {
            body.append("\n- [").append(item.recommendation).append("] ").append(item.name)
                    .append(" | ").append(item.price);
        }
        return body.toString();
    }

    private ToolDef tool(String title, String subtitle, String icon, String target, boolean disabled) {
        ToolDef def = new ToolDef();
        def.title = title;
        def.subtitle = subtitle;
        def.icon = icon;
        def.target = target;
        def.disabled = disabled;
        return def;
    }

    private void addToolRow(ToolDef left, ToolDef right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(toolCard(left), cellParams(true));
        row.addView(toolCard(right), cellParams(false));
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout.LayoutParams cellParams(boolean left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(154), 1);
        params.setMargins(left ? 0 : dp(8), 0, left ? dp(8) : 0, dp(14));
        return params;
    }

    private View toolCard(final ToolDef def) {
        FrameLayout card = new FrameLayout(this);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(roundRect(def.disabled ? Color.rgb(255, 244, 188) : Color.WHITE, cardStroke, 12));
        card.setAlpha(def.disabled ? 0.68f : 1f);
        card.setElevation(dp(1));
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (def.disabled) {
                    toast("\\u8fd9\\u4e2a\\u5de5\\u5177\\u5148\\u7559\\u4e2a\\u4f4d\\uff0c\\u540e\\u9762\\u53ef\\u4ee5\\u7ee7\\u7eed\\u505a");
                } else {
                    openPage(def.target);
                }
            }
        });

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(0, dp(2), 0, 0);
        TextView title = text(def.title, 21, ink, true);
        title.setIncludeFontPadding(false);
        title.setMaxLines(1);
        copy.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView subtitle = text(def.subtitle, 13, muted, false);
        subtitle.setPadding(0, dp(12), 0, 0);
        subtitle.setMaxLines(2);
        copy.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));
        card.addView(copy, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        TextView arrow = text("\\u2197", 24, yellowDeep, true);
        arrow.setGravity(Gravity.CENTER);
        arrow.setBackground(oval(Color.TRANSPARENT, softLine));
        FrameLayout.LayoutParams arrowParams = new FrameLayout.LayoutParams(dp(50), dp(50), Gravity.LEFT | Gravity.BOTTOM);
        arrowParams.leftMargin = dp(4);
        arrowParams.bottomMargin = dp(2);
        card.addView(arrow, arrowParams);

        IconView icon = new IconView(this, def.icon);
        icon.setAlpha(def.disabled ? 0.5f : 0.88f);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(dp(82), dp(72), Gravity.RIGHT | Gravity.BOTTOM);
        iconParams.rightMargin = dp(2);
        iconParams.bottomMargin = dp(2);
        card.addView(icon, iconParams);
        return card;
    }

    private void renderRecords() {
        addPageIntro("\\u8bb0\\u4e0b\\u6bcf\\u6b21\\u5237\\u5ba0\\u7684\\u9047\\u89c1\\u4e0e\\u6355\\u83b7\\uff0c\\u6570\\u636e\\u53ea\\u4fdd\\u5b58\\u5728\\u672c\\u673a\\u3002");
        String target = prefs.getString(PREF_SHINY_TARGET, "\\u672a\\u8bbe\\u7f6e\\u76ee\\u6807");
        long attempts = prefs.getLong(PREF_SHINY_ATTEMPTS, 0L);
        long captures = prefs.getLong(PREF_SHINY_CAPTURES, 0L);
        addBigResult(target, "\\u9047\\u89c1\\uff1a" + attempts + "\\u6b21\n\\u6355\\u83b7\\uff1a" + captures + "\\u53ea");
        addButton("+1 \\u9047\\u89c1", yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().putLong(PREF_SHINY_ATTEMPTS, prefs.getLong(PREF_SHINY_ATTEMPTS, 0L) + 1L).apply();
                renderContent();
            }
        });
        addButton("+1 \\u6355\\u83b7", yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().putLong(PREF_SHINY_CAPTURES, prefs.getLong(PREF_SHINY_CAPTURES, 0L) + 1L).apply();
                renderContent();
            }
        });
        addButton("\\u8bbe\\u7f6e\\u672c\\u6b21\\u76ee\\u6807", ink, new View.OnClickListener() {
            @Override public void onClick(View v) {
                showShinyTargetDialog();
            }
        });
        if (attempts > 0 || captures > 0 || prefs.contains(PREF_SHINY_TARGET)) {
            addButton("\\u91cd\\u7f6e\\u672c\\u6b21\\u8bb0\\u5f55", Color.rgb(133, 76, 67), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    confirmResetShinyRecord();
                }
            });
        }

        addSection("\\u6536\\u85cf");
        List<SearchResult> favorites = favoritesAsResults();
        if (favorites.isEmpty()) addEmpty("\\u8fd8\\u6ca1\\u6709\\u6536\\u85cf\\u3002");
        else for (SearchResult result : favorites) addSearchCard(result);
        addSection("\\u6700\\u8fd1\\u67e5\\u770b");
        List<SearchResult> recent = recentAsResults();
        if (recent.isEmpty()) addEmpty("\\u6700\\u8fd1\\u67e5\\u770b\\u4f1a\\u663e\\u793a\\u5728\\u8fd9\\u91cc\\u3002");
        else for (SearchResult result : recent) addSearchCard(result);
    }

    private void showShinyTargetDialog() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(ui("\\u4f8b\\uff1a\\u60f3\\u8bb0\\u5f55\\u7684\\u7cbe\\u7075\\u6216\\u76ee\\u6807"));
        input.setText(prefs.getString(PREF_SHINY_TARGET, ""));
        input.setPadding(dp(18), 0, dp(18), 0);
        new AlertDialog.Builder(this)
                .setTitle(ui("\\u672c\\u6b21\\u5f02\\u8272\\u76ee\\u6807"))
                .setView(input)
                .setNegativeButton(ui("\\u53d6\\u6d88"), null)
                .setPositiveButton(ui("\\u4fdd\\u5b58"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String value = input.getText().toString().trim();
                        if (value.length() == 0) {
                            prefs.edit().remove(PREF_SHINY_TARGET).apply();
                        } else {
                            prefs.edit().putString(PREF_SHINY_TARGET, value).apply();
                        }
                        renderContent();
                    }
                }).show();
    }

    private void confirmResetShinyRecord() {
        new AlertDialog.Builder(this)
                .setTitle(ui("\\u91cd\\u7f6e\\u5f02\\u8272\\u8bb0\\u5f55"))
                .setMessage(ui("\\u5c06\\u6e05\\u9664\\u672c\\u6b21\\u76ee\\u6807\\u3001\\u9047\\u89c1\\u6b21\\u6570\\u548c\\u6355\\u83b7\\u6b21\\u6570\\u3002"))
                .setNegativeButton(ui("\\u53d6\\u6d88"), null)
                .setPositiveButton(ui("\\u91cd\\u7f6e"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        prefs.edit().remove(PREF_SHINY_TARGET).remove(PREF_SHINY_ATTEMPTS).remove(PREF_SHINY_CAPTURES).apply();
                        renderContent();
                    }
                }).show();
    }

    private void renderMapNotes() {
        renderNotesBoard(PREF_MAP_NOTES, "\\u8bb0\\u4e0b\\u8def\\u7ebf\\u3001\\u91c7\\u96c6\\u70b9\\u6216\\u5730\\u56fe\\u6807\\u8bb0\\uff0c\\u4e0d\\u4f9d\\u8d56\\u5b9e\\u65f6\\u6e38\\u620f\\u6570\\u636e\\u3002",
                "\\u6dfb\\u52a0\\u5730\\u56fe\\u70b9", "\\u5730\\u70b9\\u540d\\u79f0", "\\u8def\\u7ebf\\u3001\\u5750\\u6807\\u6216\\u8d44\\u6e90\\u8bf4\\u660e");
    }

    private void renderPvpNotes() {
        renderNotesBoard(PREF_PVP_NOTES, "\\u8bb0\\u5f55\\u81ea\\u5df1\\u6d4b\\u8bd5\\u8fc7\\u7684\\u9635\\u5bb9\\u601d\\u8def\\u4e0e\\u5bf9\\u5c40\\u5907\\u6ce8\\uff0c\\u4e0d\\u5192\\u5145\\u793e\\u533a\\u6392\\u884c\\u6216\\u5b98\\u65b9\\u653b\\u7565\\u3002",
                "\\u6dfb\\u52a0\\u9635\\u5bb9\\u7b14\\u8bb0", "\\u9635\\u5bb9\\u540d\\u79f0", "\\u7cbe\\u7075\\u3001\\u601d\\u8def\\u3001\\u514b\\u5236\\u5173\\u7cfb\\u6216\\u5bf9\\u5c40\\u5907\\u6ce8");
    }

    private void renderNotesBoard(final String preferenceKey, String intro, final String addLabel,
                                  final String titleHint, final String bodyHint) {
        addPageIntro(intro);
        addButton(addLabel, yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                showCreateNoteDialog(preferenceKey, addLabel, titleHint, bodyHint);
            }
        });
        List<NoteEntry> entries = loadNoteEntries(preferenceKey);
        if (entries.isEmpty()) {
            addEmpty("\\u8fd8\\u6ca1\\u6709\\u672c\\u5730\\u7b14\\u8bb0\\u3002");
            return;
        }
        for (int i = entries.size() - 1; i >= 0; i--) {
            final int index = i;
            final NoteEntry entry = entries.get(i);
            addRecordCard(entry.title, entry.body, null, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showNoteDetailDialog(preferenceKey, index, entry);
                }
            });
        }
    }

    private void showCreateNoteDialog(final String preferenceKey, String title, final String titleHint, final String bodyHint) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), 0, dp(18), 0);
        final EditText titleInput = new EditText(this);
        titleInput.setSingleLine(true);
        titleInput.setHint(ui(titleHint));
        form.addView(titleInput, new LinearLayout.LayoutParams(-1, -2));
        final EditText bodyInput = new EditText(this);
        bodyInput.setHint(ui(bodyHint));
        bodyInput.setGravity(Gravity.TOP | Gravity.LEFT);
        bodyInput.setMinLines(3);
        form.addView(bodyInput, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this)
                .setTitle(ui(title))
                .setView(form)
                .setNegativeButton(ui("\\u53d6\\u6d88"), null)
                .setPositiveButton(ui("\\u4fdd\\u5b58"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String noteTitle = titleInput.getText().toString().trim();
                        String noteBody = bodyInput.getText().toString().trim();
                        if (noteTitle.length() == 0 || noteBody.length() == 0) {
                            toast("\\u8bf7\\u586b\\u5199\\u540d\\u79f0\\u548c\\u5907\\u6ce8");
                            return;
                        }
                        List<NoteEntry> entries = loadNoteEntries(preferenceKey);
                        entries.add(new NoteEntry(noteTitle, noteBody));
                        while (entries.size() > 30) entries.remove(0);
                        saveNoteEntries(preferenceKey, entries);
                        renderContent();
                    }
                }).show();
    }

    private void showNoteDetailDialog(final String preferenceKey, final int index, final NoteEntry entry) {
        new AlertDialog.Builder(this)
                .setTitle(entry.title)
                .setMessage(entry.body)
                .setPositiveButton(ui("\\u5173\\u95ed"), null)
                .setNeutralButton(ui("\\u5220\\u9664"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        List<NoteEntry> entries = loadNoteEntries(preferenceKey);
                        if (index >= 0 && index < entries.size()) {
                            entries.remove(index);
                            saveNoteEntries(preferenceKey, entries);
                            renderContent();
                        }
                    }
                }).show();
    }

    private List<NoteEntry> loadNoteEntries(String preferenceKey) {
        List<NoteEntry> entries = new ArrayList<NoteEntry>();
        String raw = prefs.getString(preferenceKey, "");
        if (raw.length() == 0) return entries;
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) continue;
                String title = object.optString("title", "").trim();
                String body = object.optString("body", "").trim();
                if (title.length() > 0 && body.length() > 0) entries.add(new NoteEntry(title, body));
            }
        } catch (JSONException ignored) {
        }
        return entries;
    }

    private void saveNoteEntries(String preferenceKey, List<NoteEntry> entries) {
        JSONArray array = new JSONArray();
        for (NoteEntry entry : entries) {
            JSONObject object = new JSONObject();
            try {
                object.put("title", entry.title);
                object.put("body", entry.body);
                array.put(object);
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(preferenceKey, array.toString()).apply();
    }

    private void renderSpirits() {
        addSearchBox("\\u641c\\u7d22\\u7cbe\\u7075\\u3001\\u5c5e\\u6027\\u6216\\u6280\\u80fd");
        int count = 0;
        for (final Spirit spirit : data.spirits) {
            if (!matchesSpirit(spirit, query())) continue;
            count++;
            final String body = "\\u5c5e\\u6027\\uff1a" + join(spirit.types, " / ")
                    + "\n\\u6765\\u6e90\\uff1a" + spirit.location
                    + "\n\\u6280\\u80fd\\uff1a" + join(spirit.skills, "\\u3001")
                    + "\n\\u5907\\u6ce8\\uff1a" + spirit.note;
            addRecordCard(spirit.name, body, "spirit:" + spirit.id, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    openDetail("spirit:" + spirit.id, spirit.name, body);
                }
            });
        }
        if (count == 0) addEmpty("\\u6ca1\\u6709\\u627e\\u5230\\u7cbe\\u7075\\u8d44\\u6599\\u3002");
    }

    private void renderTypeChart() {
        addPageIntro("\\u9009\\u62e9\\u653b\\u51fb\\u548c\\u9632\\u5fa1\\u5c5e\\u6027\\uff0c\\u5373\\u65f6\\u67e5\\u770b\\u500d\\u7387\\u3002");
        final List<String> types = allTypes();
        if (types.isEmpty()) {
            addEmpty("\\u5f53\\u524d\\u6570\\u636e\\u5305\\u6ca1\\u6709\\u5c5e\\u6027\\u514b\\u5236\\u8868\\u3002");
            return;
        }
        if (selectedAttackType.length() == 0 || !types.contains(selectedAttackType)) selectedAttackType = types.get(0);
        if (selectedDefenseType.length() == 0 || !types.contains(selectedDefenseType)) selectedDefenseType = types.get(0);
        addSpinner("\\u653b\\u51fb\\u5c5e\\u6027", types, selectedAttackType, new TypePickListener() {
            @Override public void onPick(String value) {
                selectedAttackType = value;
                renderContent();
            }
        });
        addSpinner("\\u9632\\u5fa1\\u5c5e\\u6027", types, selectedDefenseType, new TypePickListener() {
            @Override public void onPick(String value) {
                selectedDefenseType = value;
                renderContent();
            }
        });
        double value = multiplier(selectedAttackType, selectedDefenseType);
        String hint = "\\u666e\\u901a\\u6548\\u679c\\uff0c\\u6ca1\\u6709\\u989d\\u5916\\u514b\\u5236\\u3002";
        if (value > 1.0) hint = "\\u6548\\u679c\\u62d4\\u7fa4\\uff0c\\u9002\\u5408\\u4f18\\u5148\\u8003\\u8651\\u3002";
        else if (value < 1.0) hint = "\\u6548\\u679c\\u8f83\\u5f31\\uff0c\\u5efa\\u8bae\\u6362\\u5c5e\\u6027\\u6216\\u6280\\u80fd\\u3002";
        addBigResult(selectedAttackType + " -> " + selectedDefenseType,
                String.format(Locale.US, "\\u500d\\u7387\\uff1a%.1fx\n%s", value, hint));
    }

    private void renderMerchants() {
        addPageIntro("\\u9ed8\\u8ba4\\u4f7f\\u7528\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API \\u7684\\u516c\\u5f00\\u8d44\\u6599\\uff0c\\u66f4\\u65b0\\u5931\\u8d25\\u65f6\\u4fdd\\u7559\\u4e0a\\u6b21\\u7f13\\u5b58\\u3002");
        MerchantRotation current = merchantFeed == null ? null : merchantFeed.current;
        addBigResult(currentRotationTitle(current), currentRotationSummary(current));

        addButton("\\u624b\\u52a8\\u5237\\u65b0\\u5546\\u4eba\\u8d44\\u6599", yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                refreshMerchant(true);
            }
        });

        addMerchantSearchBox();
        final List<String> filters = new ArrayList<String>();
        filters.add("\\u5168\\u90e8\\u5efa\\u8bae");
        filters.add("\\u5fc5\\u4e70");
        filters.add("\\u63a8\\u8350");
        filters.add("\\u6309\\u9700");
        filters.add("\\u8df3\\u8fc7");
        addSpinner("\\u8d2d\\u4e70\\u5efa\\u8bae", filters, merchantRecommendationFilter, new TypePickListener() {
            @Override public void onPick(String value) {
                merchantRecommendationFilter = value;
                renderMerchantResults();
            }
        });

        addSection("\\u5f53\\u524d\\u8f6e\\u6b21\\u4e0e\\u5f80\\u671f\\u8bb0\\u5f55");
        merchantResults = new LinearLayout(this);
        merchantResults.setOrientation(LinearLayout.VERTICAL);
        content.addView(merchantResults, new LinearLayout.LayoutParams(-1, -2));
        renderMerchantResults();

        addSection("\\u6570\\u636e\\u72b6\\u6001");
        addInfo("\\u8d44\\u6599\\u6765\\u6e90\\uff1a" + merchantFeed.sourceName);
        addInfo("\\u8d44\\u6599\\u66f4\\u65b0\\uff1a" + merchantFeed.updatedAt);
        addInfo("\\u4e0a\\u6b21\\u68c0\\u67e5\\uff1a" + merchantCheckStatus());
        addInfo("\\u7f13\\u5b58\\uff1a" + (prefs.contains(PREF_MERCHANT_JSON) ? "\\u672c\\u5730\\u6709\\u6548\\u7f13\\u5b58" : "\\u5185\\u7f6e\\u6838\\u9a8c\\u8d44\\u6599"));

        mainHandler.removeCallbacks(merchantClockRunnable);
        if (hasLiveCountdown(current)) mainHandler.postDelayed(merchantClockRunnable, 60000L);
        maybeRefreshMerchantOnOpen();
    }

    private void renderMerchantResults() {
        if (merchantResults == null) return;
        merchantResults.removeAllViews();
        if (merchantFeed == null) {
            addMerchantEmpty("\\u5546\\u4eba\\u8d44\\u6599\\u6682\\u65f6\\u4e0d\\u53ef\\u7528\\u3002");
            return;
        }

        int count = 0;
        MerchantRotation current = merchantFeed.current;
        if (current != null && current.items.size() > 0 && hasVisibleMerchantItems(current)) {
            addMerchantRotationCard("\\u5f53\\u524d\\u8f6e\\u6b21", current);
            count++;
        }

        if (!merchantFeed.history.isEmpty()) {
            TextView historyLabel = text("\\u5f80\\u671f\\u8f6e\\u6b21", 16, ink, true);
            historyLabel.setPadding(0, dp(8), 0, dp(8));
            merchantResults.addView(historyLabel, new LinearLayout.LayoutParams(-1, -2));
            for (MerchantRotation rotation : merchantFeed.history) {
                if (!hasVisibleMerchantItems(rotation)) continue;
                addMerchantRotationCard("\\u5df2\\u8fc7\\u5f80\\u671f", rotation);
                count++;
            }
        }
        if (count == 0) addMerchantEmpty("\\u6ca1\\u6709\\u5339\\u914d\\u7684\\u5546\\u54c1\\u6216\\u8f6e\\u6b21\\u8d44\\u6599\\u3002");
    }

    private void addMerchantRotationCard(String label, final MerchantRotation rotation) {
        final String title = label + " | " + rotation.name;
        final String body = merchantRotationBody(rotation);
        LinearLayout card = makeRecordCard(title, body, null, new View.OnClickListener() {
            @Override public void onClick(View v) {
                openDetail(null, rotation.name, body);
            }
        });
        if (rotation.sourceUrl.length() > 0) {
            Button sourceButton = new Button(this);
            sourceButton.setText(ui("\\u67e5\\u770b\\u6838\\u9a8c\\u6765\\u6e90"));
            sourceButton.setTextSize(12);
            sourceButton.setAllCaps(false);
            sourceButton.setTextColor(yellowDeep);
            sourceButton.setPadding(dp(6), 0, dp(6), 0);
            sourceButton.setBackground(roundRect(Color.WHITE, yellowDeep, 16));
            sourceButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    openExternalUrl(rotation.sourceUrl);
                }
            });
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-2, dp(34));
            buttonParams.topMargin = dp(10);
            card.addView(sourceButton, buttonParams);
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(10));
        merchantResults.addView(card, params);
    }

    private void addMerchantEmpty(String value) {
        TextView view = text(value, 14, muted, false);
        view.setPadding(dp(14), dp(14), dp(14), dp(14));
        view.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(10));
        merchantResults.addView(view, params);
    }

    private String currentRotationTitle(MerchantRotation rotation) {
        if (rotation == null || rotation.isNoCurrent()) return "\\u6682\\u65e0\\u5df2\\u6838\\u9a8c\\u8f6e\\u6b21";
        return rotationStatus(rotation) + " | " + rotation.name;
    }

    private String currentRotationSummary(MerchantRotation rotation) {
        if (rotation == null || rotation.isNoCurrent()) {
            String note = rotation == null ? "\\u6682\\u65e0\\u8d44\\u6599" : rotation.note;
            return "\\u4f1a\\u5728\\u6709\\u53ef\\u8ffd\\u6eaf\\u6765\\u6e90\\u540e\\u663e\\u793a\\u5f53\\u524d\\u8f6e\\u6b21\\u3002\n" + note;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("\\u5730\\u70b9\\uff1a").append(rotation.location)
                .append("\n\\u5237\\u65b0\\uff1a").append(rotation.refresh)
                .append("\n\\u7ed3\\u675f\\uff1a").append(rotation.endsAt.length() == 0 ? "\\u6682\\u672a\\u516c\\u5e03" : rotation.endsAt);
        if (hasLiveCountdown(rotation)) builder.append("\n\\u5269\\u4f59\\uff1a").append(remainingTime(rotation.endsAt));
        builder.append("\n\\u6838\\u9a8c\\uff1a").append(rotation.verifiedAt);
        return builder.toString();
    }

    private String merchantRotationBody(MerchantRotation rotation) {
        StringBuilder builder = new StringBuilder();
        builder.append("\\u72b6\\u6001\\uff1a").append(rotationStatus(rotation))
                .append("\n\\u5730\\u70b9\\uff1a").append(rotation.location)
                .append("\n\\u51fa\\u73b0\\uff1a").append(rotation.startsAt.length() == 0 ? "\\u6682\\u672a\\u516c\\u5e03" : rotation.startsAt)
                .append("\n\\u7ed3\\u675f\\uff1a").append(rotation.endsAt.length() == 0 ? "\\u6682\\u672a\\u516c\\u5e03" : rotation.endsAt)
                .append("\n\\u5237\\u65b0\\uff1a").append(rotation.refresh)
                .append("\n\\u6838\\u9a8c\\uff1a").append(rotation.verifiedAt);
        if (rotation.note.length() > 0) builder.append("\n\\u5907\\u6ce8\\uff1a").append(rotation.note);
        builder.append("\n\\u5546\\u54c1\\uff1a");
        for (MerchantItem item : rotation.items) {
            if (!matchesMerchantItem(rotation, item)) continue;
            builder.append("\n- [").append(item.recommendation).append("] ")
                    .append(item.name).append(" | ").append(item.price)
                    .append(" | ").append(item.category);
            if (item.note.length() > 0) builder.append(" | ").append(item.note);
        }
        builder.append("\n\\u6765\\u6e90\\uff1a").append(rotation.sourceUrl);
        return builder.toString();
    }

    private boolean hasVisibleMerchantItems(MerchantRotation rotation) {
        if (rotation == null) return false;
        for (MerchantItem item : rotation.items) {
            if (matchesMerchantItem(rotation, item)) return true;
        }
        return false;
    }

    private boolean matchesMerchantItem(MerchantRotation rotation, MerchantItem item) {
        if (!"\\u5168\\u90e8\\u5efa\\u8bae".equals(merchantRecommendationFilter)
                && !merchantRecommendationFilter.equals(item.recommendation)) return false;
        if (merchantQuery.length() == 0) return true;
        String all = rotation.name + " " + rotation.location + " " + rotation.refresh + " " + rotation.note
                + " " + item.name + " " + item.price + " " + item.category + " " + item.recommendation + " " + item.note;
        return contains(all, merchantQuery);
    }

    private String rotationStatus(MerchantRotation rotation) {
        if (rotation == null || rotation.isNoCurrent()) return "\\u6682\\u65e0\\u5df2\\u6838\\u9a8c\\u8f6e\\u6b21";
        long now = System.currentTimeMillis();
        long start = merchantMillis(rotation.startsAt);
        long end = merchantMillis(rotation.endsAt);
        if (start > now) return "\\u5373\\u5c06\\u51fa\\u73b0";
        if (end > 0 && end <= now) return "\\u8be5\\u8f6e\\u6b21\\u5df2\\u7ed3\\u675f";
        return "\\u51fa\\u73b0\\u4e2d";
    }

    private boolean hasLiveCountdown(MerchantRotation rotation) {
        return rotation != null && "\\u51fa\\u73b0\\u4e2d".equals(rotationStatus(rotation))
                && merchantMillis(rotation.endsAt) > System.currentTimeMillis();
    }

    private String remainingTime(String endValue) {
        long remaining = merchantMillis(endValue) - System.currentTimeMillis();
        if (remaining <= 0) return "0\\u5206\\u949f";
        long minutes = (remaining + 59999L) / 60000L;
        long days = minutes / 1440L;
        long hours = (minutes % 1440L) / 60L;
        long mins = minutes % 60L;
        if (days > 0) return days + "\\u5929" + hours + "\\u5c0f\\u65f6";
        if (hours > 0) return hours + "\\u5c0f\\u65f6" + mins + "\\u5206\\u949f";
        return mins + "\\u5206\\u949f";
    }

    private void renderGroups() {
        addPageIntro("\\u53ef\\u7528\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API \\u6309\\u8eab\\u9ad8\\u4e0e\\u4f53\\u91cd\\u53cd\\u67e5\\u7cbe\\u7075\\u86cb\\u3002\\u4e0d\\u9700\\u767b\\u5f55\\u6e38\\u620f\\u8d26\\u53f7\\u3002");
        final EditText heightInput = createNumberInput("\\u8eab\\u9ad8 (m)\\uff0c\\u4f8b\\uff1a0.18");
        content.addView(heightInput, fullWidthParams(dp(50), dp(8)));
        final EditText weightInput = createNumberInput("\\u4f53\\u91cd (kg)\\uff0c\\u4f8b\\uff1a1.5");
        content.addView(weightInput, fullWidthParams(dp(50), dp(10)));
        addButton("\\u5728\\u7ebf\\u5c3a\\u5bf8\\u53cd\\u67e5", yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    double height = Double.parseDouble(heightInput.getText().toString().trim());
                    double weight = Double.parseDouble(weightInput.getText().toString().trim());
                    if (height <= 0 || weight <= 0) throw new NumberFormatException();
                    lookupEggBySize(height, weight);
                } catch (NumberFormatException error) {
                    toast("\\u8bf7\\u8f93\\u5165\\u6709\\u6548\\u7684\\u8eab\\u9ad8\\u548c\\u4f53\\u91cd");
                }
            }
        });
        if (eggLookupText.length() > 0) addBigResult("\\u5728\\u7ebf\\u53cd\\u67e5\\u7ed3\\u679c", eggLookupText);
        addSection("\\u672c\\u5730\\u86cb\\u7ec4\\u8d44\\u6599");
        addSearchBox("\\u641c\\u7d22\\u86cb\\u7ec4\\u3001\\u57f9\\u517b\\u5206\\u7ec4\\u6216\\u7cbe\\u7075");
        int count = 0;
        for (final CultivationGroup group : data.groups) {
            if (!matchesGroup(group, query())) continue;
            count++;
            final String body = "\\u89c4\\u5219\\uff1a" + group.rules
                    + "\n\\u7cbe\\u7075\\uff1a" + join(group.spirits, "\\u3001")
                    + "\n\\u5907\\u6ce8\\uff1a" + join(group.notes, "\\uff1b");
            addRecordCard(group.name, body, "group:" + group.id, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    openDetail("group:" + group.id, group.name, body);
                }
            });
        }
        if (count == 0) addEmpty("\\u6ca1\\u6709\\u627e\\u5230\\u57f9\\u517b\\u5206\\u7ec4\\u3002");
    }

    private void renderSettings() {
        addPageIntro("\\u5546\\u4eba\\u8d44\\u6599\\u548c\\u6574\\u5305\\u8d44\\u6599\\u5206\\u5f00\\u66f4\\u65b0\\uff1b\\u5931\\u8d25\\u65f6\\u90fd\\u4f1a\\u4fdd\\u7559\\u65e7\\u7f13\\u5b58\\u3002");
        addSection("\\u8fdc\\u884c\\u5546\\u4eba\\u8d44\\u6599");
        final List<String> merchantSources = new ArrayList<String>();
        merchantSources.add("\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API");
        merchantSources.add("\\u81ea\\u5b9a\\u4e49 JSON");
        addSpinner("\\u6570\\u636e\\u6765\\u6e90", merchantSources,
                merchantUsesRocom() ? "\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API" : "\\u81ea\\u5b9a\\u4e49 JSON", new TypePickListener() {
                    @Override public void onPick(String value) {
                        prefs.edit().putString(PREF_MERCHANT_SOURCE,
                                "\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API".equals(value) ? MERCHANT_SOURCE_ROCOM : MERCHANT_SOURCE_JSON).apply();
                        renderContent();
                    }
                });
        if (merchantUsesRocom()) {
            final EditText baseInput = new EditText(this);
            baseInput.setHint("https://wegame.shallow.ink");
            baseInput.setSingleLine(true);
            baseInput.setText(rocomBaseUrl());
            baseInput.setTextSize(13);
            baseInput.setTextColor(ink);
            baseInput.setHintTextColor(muted);
            baseInput.setPadding(dp(14), 0, dp(14), 0);
            baseInput.setBackground(roundRect(Color.WHITE, cardStroke, 12));
            content.addView(baseInput, fullWidthParams(dp(50), dp(10)));
            addButton("\\u66f4\\u65b0\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66\\u5546\\u4eba\\u8d44\\u6599", yellowDeep, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String baseUrl = baseInput.getText().toString().trim();
                    if (!isValidBaseUrl(baseUrl)) {
                        toast("\\u8bf7\\u586b\\u5199\\u6709\\u6548\\u7684 HTTPS API \\u5730\\u5740");
                        return;
                    }
                    prefs.edit().putString(PREF_ROCOM_BASE_URL, baseUrl).apply();
                    updateMerchantFromRocom(baseUrl, true);
                }
            });
            addButton("\\u6062\\u590d\\u9ed8\\u8ba4 API \\u5730\\u5740", ink, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().remove(PREF_ROCOM_BASE_URL).apply();
                    renderContent();
                }
            });
            addInfo("\\u63a5\\u53e3\\uff1a" + rocomBaseUrl() + "/api/v1/games/rocom/merchant/info");
            addInfo("\\u8bf4\\u660e\\uff1a\\u53ea\\u8bf7\\u6c42\\u516c\\u5f00\\u5546\\u4eba\\u8d44\\u6599\\uff0c\\u4e0d\\u8bf7\\u6c42\\u8d26\\u53f7\\u6216 WeGame \\u51ed\\u8bc1\\u3002");
        } else {
            final EditText merchantUrlInput = new EditText(this);
            merchantUrlInput.setHint("https://cdn.jsdelivr.net/gh/<owner>/roco-world-data@main/merchant-feed.json");
            merchantUrlInput.setSingleLine(true);
            merchantUrlInput.setText(merchantSourceUrl());
            merchantUrlInput.setTextSize(12);
            merchantUrlInput.setTextColor(ink);
            merchantUrlInput.setHintTextColor(muted);
            merchantUrlInput.setPadding(dp(14), 0, dp(14), 0);
            merchantUrlInput.setBackground(roundRect(Color.WHITE, cardStroke, 12));
            content.addView(merchantUrlInput, fullWidthParams(dp(50), dp(10)));
            addButton("\\u66f4\\u65b0\\u81ea\\u5b9a\\u4e49 JSON", yellowDeep, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String url = merchantUrlInput.getText().toString().trim();
                    if (!isValidMerchantUrl(url)) {
                        toast("\\u8bf7\\u5148\\u586b\\u5199\\u6709\\u6548\\u7684 JSON \\u5730\\u5740");
                        return;
                    }
                    prefs.edit().putString(PREF_MERCHANT_URL, url).apply();
                    updateMerchantFromUrl(url, true);
                }
            });
            addButton("\\u6062\\u590d\\u9ed8\\u8ba4 JSON \\u6765\\u6e90", ink, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().remove(PREF_MERCHANT_URL).apply();
                    renderContent();
                }
            });
            addInfo("\\u5f53\\u524d\\u6765\\u6e90\\uff1a" + merchantSourceUrl());
        }
        addInfo("\\u4e0a\\u6b21\\u68c0\\u67e5\\uff1a" + merchantCheckStatus());
        addInfo("\\u4e0a\\u6b21\\u6210\\u529f\\uff1a" + prefs.getString(PREF_MERCHANT_LAST_SUCCESS, "\\u6682\\u65e0"));

        addSection("\\u5b8c\\u6574\\u8d44\\u6599\\u5305");
        final EditText urlInput = new EditText(this);
        urlInput.setHint("https://example.com/roco-world-data.json");
        urlInput.setSingleLine(true);
        urlInput.setText(prefs.getString(PREF_DATA_URL, ""));
        urlInput.setTextSize(14);
        urlInput.setTextColor(ink);
        urlInput.setHintTextColor(muted);
        urlInput.setPadding(dp(14), 0, dp(14), 0);
        urlInput.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, dp(50));
        inputParams.setMargins(0, 0, 0, dp(10));
        content.addView(urlInput, inputParams);
        addButton("\\u624b\\u52a8\\u66f4\\u65b0", yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String url = urlInput.getText().toString().trim();
                if (url.length() == 0) {
                    toast("\\u8bf7\\u5148\\u586b\\u5199 JSON \\u5730\\u5740");
                    return;
                }
                prefs.edit().putString(PREF_DATA_URL, url).apply();
                updateFromUrl(url);
            }
        });
        addButton("\\u6062\\u590d\\u5185\\u7f6e\\u6570\\u636e", ink, new View.OnClickListener() {
            @Override public void onClick(View v) {
                restoreDefaultData();
            }
        });
        addSection("\\u5f53\\u524d\\u6570\\u636e");
        addInfo("\\u7248\\u672c\\uff1a" + data.version);
        addInfo("\\u66f4\\u65b0\\u65f6\\u95f4\\uff1a" + data.updatedAt);
        addInfo("\\u672c\\u673a\\u66f4\\u65b0\\u8bb0\\u5f55\\uff1a" + prefs.getString(PREF_LAST_UPDATE, "\\u672a\\u8054\\u7f51\\u66f4\\u65b0"));
        addSection("\\u8fd0\\u884c\\u8bca\\u65ad");
        addInfo("\\u4ec5\\u8bb0\\u5f55\\u529f\\u80fd\\u540d\\u3001\\u65f6\\u95f4\\u548c\\u9519\\u8bef\\u6458\\u8981\\uff0c\\u4e0d\\u4fdd\\u5b58 API Key\\u3001\\u8d26\\u53f7\\u6216\\u51ed\\u8bc1\\u3002");
        List<DiagnosticEntry> diagnostics = loadDiagnostics();
        if (diagnostics.isEmpty()) {
            addInfo("\\u6682\\u65e0\\u8bb0\\u5f55\\u7684\\u9519\\u8bef\\u3002");
        } else {
            for (int i = diagnostics.size() - 1; i >= 0 && i >= diagnostics.size() - 3; i--) {
                DiagnosticEntry entry = diagnostics.get(i);
                addInfo(entry.time + " | " + entry.scope + " | " + entry.message);
            }
        }
        addButton("\\u590d\\u5236\\u8bca\\u65ad\\u62a5\\u544a", yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                copyDiagnosticReport();
            }
        });
        addButton("\\u6e05\\u7a7a\\u8bca\\u65ad\\u8bb0\\u5f55", ink, new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().remove(PREF_DIAGNOSTICS).apply();
                renderContent();
            }
        });
    }

    private void renderStubPage() {
        addPageIntro("\\u8fd9\\u4e2a\\u5165\\u53e3\\u5148\\u505a\\u4e86\\u754c\\u9762\\u4f4d\\uff0c\\u540e\\u7eed\\u53ef\\u4ee5\\u7ee7\\u7eed\\u8865\\u8d44\\u6599\\u548c\\u8ba1\\u7b97\\u903b\\u8f91\\u3002");
        addButton("\\u56de\\u5230\\u5de5\\u5177", yellowDeep, new View.OnClickListener() {
            @Override public void onClick(View v) {
                openPage("home");
            }
        });
    }

    private void addBottomNav() {
        FrameLayout nav = new FrameLayout(this);
        FrameLayout.LayoutParams navParams = new FrameLayout.LayoutParams(-1, dp(92), Gravity.BOTTOM);
        root.addView(nav, navParams);

        View bar = new View(this);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(navBlack);
        barBg.setCornerRadii(new float[]{dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0});
        bar.setBackground(barBg);
        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(-1, dp(62), Gravity.BOTTOM);
        nav.addView(bar, barParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(22), 0, dp(22), 0);
        nav.addView(row, new FrameLayout.LayoutParams(-1, dp(86), Gravity.BOTTOM));
        addNavItem(row, "ball", "home", "home".equals(page));
        addNavItem(row, "mushroom", "spirits", "spirits".equals(page));
        addNavItem(row, "card", "settings", "settings".equals(page));
        addNavItem(row, "book", "records", "records".equals(page));
    }

    private void addNavItem(LinearLayout row, final String icon, final String target, boolean selected) {
        FrameLayout holder = new FrameLayout(this);
        LinearLayout.LayoutParams holderParams = new LinearLayout.LayoutParams(0, dp(78), 1);
        row.addView(holder, holderParams);

        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(oval(selected ? Color.WHITE : Color.rgb(28, 29, 34), selected ? pink : Color.rgb(28, 29, 34)));
        circle.setPadding(dp(12), dp(12), dp(12), dp(12));
        circle.setElevation(dp(5));
        FrameLayout.LayoutParams circleParams = new FrameLayout.LayoutParams(selected ? dp(70) : dp(62), selected ? dp(70) : dp(62), Gravity.CENTER);
        holder.addView(circle, circleParams);
        IconView view = new IconView(this, icon);
        view.setUseAccent(true);
        circle.addView(view, new FrameLayout.LayoutParams(-1, -1));
        holder.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openPage(target);
            }
        });
    }

    private void addSearchBox(String hint) {
        searchBox = new EditText(this);
        searchBox.setHint(ui(hint));
        searchBox.setSingleLine(true);
        searchBox.setText(pageQuery);
        searchBox.setSelection(searchBox.length());
        searchBox.setTextSize(15);
        searchBox.setTextColor(ink);
        searchBox.setHintTextColor(muted);
        searchBox.setPadding(dp(14), 0, dp(14), 0);
        searchBox.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, 0, 0, dp(14));
        content.addView(searchBox, params);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                pageQuery = s.toString().trim();
                renderContent();
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (searchBox != null) {
                            searchBox.requestFocus();
                            searchBox.setSelection(searchBox.length());
                        }
                    }
                });
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void addMerchantSearchBox() {
        searchBox = new EditText(this);
        searchBox.setHint(ui("\\u641c\\u7d22\\u5546\\u54c1\\u3001\\u6750\\u6599\\u3001\\u5730\\u70b9"));
        searchBox.setSingleLine(true);
        searchBox.setText(merchantQuery);
        searchBox.setSelectAllOnFocus(false);
        searchBox.setTextSize(15);
        searchBox.setTextColor(ink);
        searchBox.setHintTextColor(muted);
        searchBox.setPadding(dp(14), 0, dp(14), 0);
        searchBox.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, 0, 0, dp(14));
        content.addView(searchBox, params);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                merchantQuery = s.toString().trim();
                renderMerchantResults();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void addPageIntro(String value) {
        TextView view = text(value, 15, Color.rgb(88, 80, 56), false);
        view.setLineSpacing(dp(2), 1.08f);
        view.setPadding(dp(2), 0, dp(2), dp(16));
        content.addView(view, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addSearchCard(final SearchResult result) {
        addRecordCard(result.title, result.subtitle + "\n" + result.body, result.favoriteKey, new View.OnClickListener() {
            @Override public void onClick(View v) {
                addRecent(result.favoriteKey);
                openDetail(result.favoriteKey, result.title, result.body);
            }
        });
    }

    private void addRecordCard(String title, String body, final String favoriteKey, View.OnClickListener click) {
        LinearLayout card = makeRecordCard(title, body, favoriteKey, click);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(10));
        content.addView(card, params);
    }

    private LinearLayout makeRecordCard(String title, String body, final String favoriteKey, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        card.setElevation(dp(1));
        if (click != null) card.setOnClickListener(click);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = text(title, 18, ink, true);
        row.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));
        if (favoriteKey != null) {
            Button favorite = new Button(this);
            boolean saved = isFavorite(favoriteKey);
            favorite.setText(ui(saved ? "\\u5df2\\u6536\\u85cf" : "\\u6536\\u85cf"));
            favorite.setTextSize(12);
            favorite.setTextColor(saved ? Color.WHITE : yellowDeep);
            favorite.setAllCaps(false);
            favorite.setPadding(dp(8), 0, dp(8), 0);
            favorite.setBackground(roundRect(saved ? yellowDeep : Color.WHITE, yellowDeep, 18));
            favorite.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    toggleFavorite(favoriteKey);
                }
            });
            row.addView(favorite, new LinearLayout.LayoutParams(-2, dp(34)));
        }
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        TextView bodyView = text(body, 13, muted, false);
        bodyView.setLineSpacing(dp(2), 1.08f);
        bodyView.setPadding(0, dp(8), 0, 0);
        card.addView(bodyView, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    private void addBigResult(String title, String body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setGravity(Gravity.CENTER);
        card.setBackground(roundRect(Color.WHITE, cardStroke, 14));
        TextView titleView = text(title, 24, ink, true);
        titleView.setGravity(Gravity.CENTER);
        card.addView(titleView, new LinearLayout.LayoutParams(-1, -2));
        TextView bodyView = text(body, 16, muted, false);
        bodyView.setGravity(Gravity.CENTER);
        bodyView.setPadding(0, dp(10), 0, 0);
        card.addView(bodyView, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(12), 0, dp(12));
        content.addView(card, params);
    }

    private void addSection(String label) {
        TextView view = text(label, 19, ink, true);
        view.setPadding(0, dp(10), 0, dp(8));
        content.addView(view, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addInfo(String value) {
        TextView view = text(value, 14, Color.rgb(88, 80, 56), false);
        view.setPadding(0, 0, 0, dp(6));
        content.addView(view, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addEmpty(String value) {
        TextView view = text(value, 14, muted, false);
        view.setPadding(dp(14), dp(14), dp(14), dp(14));
        view.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(10));
        content.addView(view, params);
    }

    private void addButton(String label, int color, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(ui(label));
        button.setTextColor(Color.WHITE);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(roundRect(color, color, 14));
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.setMargins(0, 0, 0, dp(10));
        content.addView(button, params);
    }

    private EditText createNumberInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(ui(hint));
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setTextSize(15);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setPadding(dp(14), 0, dp(14), 0);
        input.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        return input;
    }

    private LinearLayout.LayoutParams fullWidthParams(int height, int bottomMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, height);
        params.setMargins(0, 0, 0, bottomMargin);
        return params;
    }

    private void addSpinner(String label, List<String> values, String selected, final TypePickListener listener) {
        TextView labelView = text(label, 14, Color.rgb(88, 80, 56), true);
        labelView.setPadding(0, dp(8), 0, dp(5));
        content.addView(labelView, new LinearLayout.LayoutParams(-1, -2));
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        int index = values.indexOf(selected);
        if (index >= 0) spinner.setSelection(index, false);
        spinner.setBackground(roundRect(Color.WHITE, cardStroke, 12));
        spinner.setPadding(dp(8), 0, dp(8), 0);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean first = true;
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (first) {
                    first = false;
                    return;
                }
                listener.onPick(parent.getItemAtPosition(position).toString());
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, 0, 0, dp(8));
        content.addView(spinner, params);
    }

    private void openDetail(final String favoriteKey, String title, String body) {
        if (favoriteKey != null) addRecent(favoriteKey);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(ui(title))
                .setMessage(ui(body))
                .setPositiveButton(ui("\\u5173\\u95ed"), null);
        if (favoriteKey != null) {
            builder.setNeutralButton(ui(isFavorite(favoriteKey) ? "\\u53d6\\u6d88\\u6536\\u85cf" : "\\u6536\\u85cf"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    toggleFavorite(favoriteKey);
                }
            });
        }
        builder.show();
    }

    private void openPage(String target) {
        hideKeyboard();
        mainHandler.removeCallbacks(merchantClockRunnable);
        if (!target.equals(page)) pageQuery = "";
        page = target;
        searchBox = null;
        if (!"merchants".equals(target)) merchantResults = null;
        if (!"home".equals(target)) homeSearchResults = null;
        buildShell();
    }

    private String titleForPage() {
        if ("home".equals(page)) return "\\u5de5\\u5177";
        if ("records".equals(page)) return "\\u5f02\\u8272\\u8bb0\\u5f55";
        if ("types".equals(page)) return "\\u5c5e\\u6027\\u514b\\u5236\\u8868";
        if ("merchants".equals(page)) return "\\u8fdc\\u884c\\u5546\\u4eba";
        if ("groups".equals(page)) return "\\u5b75\\u86cb\\u67e5\\u8be2";
        if ("spirits".equals(page)) return "\\u7cbe\\u7075\\u56fe\\u9274";
        if ("settings".equals(page)) return "\\u6570\\u636e\\u8bbe\\u7f6e";
        if ("map".equals(page)) return "\\u5730\\u56fe\\u5e7f\\u573a";
        if ("pvp".equals(page)) return "PVP\\u9635\\u5bb9";
        return "\\u5de5\\u5177";
    }

    private void maybeRefreshMerchantOnOpen() {
        if (merchantRefreshInFlight || (merchantUsesRocom() && !isValidBaseUrl(rocomBaseUrl()))
                || (!merchantUsesRocom() && !merchantSourceConfigured())) return;
        long lastCheck = prefs.getLong(PREF_MERCHANT_LAST_CHECK, 0L);
        if (System.currentTimeMillis() - lastCheck < MERCHANT_REFRESH_WINDOW_MS) return;
        refreshMerchant(false);
    }

    private void refreshMerchant(boolean userRequested) {
        if (merchantUsesRocom()) updateMerchantFromRocom(rocomBaseUrl(), userRequested);
        else updateMerchantFromUrl(merchantSourceUrl(), userRequested);
    }

    private boolean merchantUsesRocom() {
        return MERCHANT_SOURCE_ROCOM.equals(prefs.getString(PREF_MERCHANT_SOURCE, MERCHANT_SOURCE_ROCOM));
    }

    private String rocomBaseUrl() {
        return prefs.getString(PREF_ROCOM_BASE_URL, DEFAULT_ROCOM_BASE_URL).trim().replaceAll("/+$", "");
    }

    private void updateMerchantFromRocom(final String baseUrl, final boolean userRequested) {
        if (merchantRefreshInFlight) {
            if (userRequested) toast("\\u5546\\u4eba\\u8d44\\u6599\\u6b63\\u5728\\u66f4\\u65b0");
            return;
        }
        if (!isValidBaseUrl(baseUrl)) {
            if (userRequested) toast("\\u8bf7\\u5148\\u586b\\u5199\\u6709\\u6548\\u7684 API \\u5730\\u5740");
            return;
        }
        merchantRefreshInFlight = true;
        prefs.edit().putLong(PREF_MERCHANT_LAST_CHECK, System.currentTimeMillis()).apply();
        if (userRequested) toast("\\u6b63\\u5728\\u540c\\u6b65\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66\\u5546\\u4eba\\u8d44\\u6599");
        executor.execute(new Runnable() {
            @Override public void run() {
                try {
                    String payload = downloadRocom(baseUrl, "/api/v1/games/rocom/merchant/info?refresh=false&random_goods=all");
                    final MerchantFeed parsed = parseRocomMerchantFeed(payload, baseUrl);
                    prefs.edit()
                            .putString(PREF_MERCHANT_JSON, merchantFeedToJson(parsed))
                            .remove(PREF_MERCHANT_ETAG)
                            .putString(PREF_MERCHANT_LAST_SUCCESS, formatLocalTime(System.currentTimeMillis()))
                            .apply();
                    merchantFeed = parsed;
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            merchantRefreshInFlight = false;
                            if (userRequested) toast("\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66\\u5546\\u4eba\\u8d44\\u6599\\u5df2\\u66f4\\u65b0");
                            if ("merchants".equals(page) || "settings".equals(page)) renderContent();
                        }
                    });
                } catch (final Exception error) {
                    recordDiagnostic("\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66\\u5546\\u4eba\\u540c\\u6b65", error);
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            merchantRefreshInFlight = false;
                            if (userRequested) toast("\\u5546\\u4eba\\u66f4\\u65b0\\u5931\\u8d25\\uff0c\\u5df2\\u4fdd\\u7559\\u65e7\\u7f13\\u5b58\\uff1a" + safeError(error));
                            if ("merchants".equals(page) || "settings".equals(page)) renderContent();
                        }
                    });
                }
            }
        });
    }

    private void updateMerchantFromUrl(final String urlText, final boolean userRequested) {
        if (merchantRefreshInFlight) {
            if (userRequested) toast("\\u5546\\u4eba\\u8d44\\u6599\\u6b63\\u5728\\u66f4\\u65b0");
            return;
        }
        if (!isValidMerchantUrl(urlText)) {
            if (userRequested) toast("\\u8bf7\\u5148\\u914d\\u7f6e\\u4f60\\u7684 GitHub \\u8d44\\u6599\\u5730\\u5740");
            return;
        }
        merchantRefreshInFlight = true;
        prefs.edit().putLong(PREF_MERCHANT_LAST_CHECK, System.currentTimeMillis()).apply();
        if (userRequested) toast("\\u5f00\\u59cb\\u66f4\\u65b0\\u5546\\u4eba\\u8d44\\u6599");
        executor.execute(new Runnable() {
            @Override public void run() {
                try {
                    MerchantDownload download = downloadMerchantFeed(urlText);
                    if (!download.notModified) {
                        final MerchantFeed parsed = parseMerchantFeed(download.json);
                        SharedPreferences.Editor editor = prefs.edit().putString(PREF_MERCHANT_JSON, download.json);
                        if (download.etag.length() > 0) editor.putString(PREF_MERCHANT_ETAG, download.etag);
                        editor.putString(PREF_MERCHANT_LAST_SUCCESS, formatLocalTime(System.currentTimeMillis())).apply();
                        merchantFeed = parsed;
                    } else {
                        prefs.edit().putString(PREF_MERCHANT_LAST_SUCCESS, formatLocalTime(System.currentTimeMillis())).apply();
                    }
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            merchantRefreshInFlight = false;
                            if (userRequested) toast("\\u5546\\u4eba\\u8d44\\u6599\\u5df2\\u66f4\\u65b0");
                            if ("merchants".equals(page) || "settings".equals(page)) renderContent();
                        }
                    });
                } catch (final Exception error) {
                    recordDiagnostic("\\u81ea\\u5b9a\\u4e49 JSON \\u5546\\u4eba\\u540c\\u6b65", error);
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            merchantRefreshInFlight = false;
                            if (userRequested) {
                                toast("\\u5546\\u4eba\\u66f4\\u65b0\\u5931\\u8d25\\uff0c\\u5df2\\u4fdd\\u7559\\u65e7\\u7f13\\u5b58\\uff1a" + safeError(error));
                            }
                            if ("merchants".equals(page) || "settings".equals(page)) renderContent();
                        }
                    });
                }
            }
        });
    }

    private MerchantDownload downloadMerchantFeed(String urlText) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(12000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Cache-Control", "no-cache");
        String etag = prefs.getString(PREF_MERCHANT_ETAG, "");
        if (etag.length() > 0) connection.setRequestProperty("If-None-Match", etag);
        int code = connection.getResponseCode();
        if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
            connection.disconnect();
            return new MerchantDownload("", etag, true);
        }
        if (code < 200 || code >= 300) {
            connection.disconnect();
            throw new IOException("HTTP " + code);
        }
        try {
            return new MerchantDownload(readAll(connection.getInputStream()), connection.getHeaderField("ETag"), false);
        } finally {
            connection.disconnect();
        }
    }

    private String downloadRocom(String baseUrl, String pathAndQuery) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(baseUrl.replaceAll("/+$", "") + pathAndQuery).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/json");
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) {
            connection.disconnect();
            throw new IOException("HTTP " + code);
        }
        try {
            return readAll(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private MerchantFeed parseRocomMerchantFeed(String json, String baseUrl) throws JSONException {
        JSONObject envelope = new JSONObject(json);
        if (envelope.has("code") && envelope.optInt("code", 0) != 0) {
            throw new JSONException(envelope.optString("message", "rocom api error"));
        }
        JSONObject root = envelope.optJSONObject("data");
        if (root == null) root = envelope;

        MerchantFeed feed = new MerchantFeed();
        feed.version = "rocom-api";
        feed.updatedAt = merchantTime(System.currentTimeMillis());
        feed.sourceName = "\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API";
        feed.sourceUrl = baseUrl.replaceAll("/+$", "") + "/api/v1/games/rocom/merchant/info";

        JSONObject activity = firstObject(firstArray(root, "merchantActivities", "merchant_activities"));
        if (activity == null) activity = root;
        Map<String, String> priceMap = new LinkedHashMap<String, String>();
        Map<String, String> limitMap = new LinkedHashMap<String, String>();
        JSONArray randomGoods = firstArray(root, "random_goods", "randomGoods");
        for (int i = 0; i < randomGoods.length(); i++) {
            JSONObject good = randomGoods.optJSONObject(i);
            if (good == null) continue;
            String name = firstString(good, "goods_name", "name");
            if (name.length() == 0) continue;
            String price = firstString(good, "price");
            String limit = firstString(good, "buy_limit_num", "buyLimitNum");
            if (price.length() > 0) priceMap.put(name, price);
            if (limit.length() > 0) limitMap.put(name, limit);
        }

        List<JSONObject> products = new ArrayList<JSONObject>();
        LinkedHashSet<String> productKeys = new LinkedHashSet<String>();
        for (String key : new String[]{"products", "product_list", "get_props", "get_extra_props", "get_pets"}) {
            JSONArray list = activity.optJSONArray(key);
            if (list == null) continue;
            for (int i = 0; i < list.length(); i++) {
                JSONObject product = list.optJSONObject(i);
                if (product == null) continue;
                String unique = firstString(product, "id", "goods_id", "name", "goods_name") + "|"
                        + firstString(product, "start_time", "startTime") + "|" + firstString(product, "end_time", "endTime");
                if (productKeys.add(unique)) products.add(product);
            }
        }

        MerchantRotation current = new MerchantRotation();
        current.id = "rocom-" + formatLocalTime(System.currentTimeMillis());
        current.status = "active";
        current.name = "\\u8fdc\\u884c\\u5546\\u4eba";
        current.location = "\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66\\u5546\\u4eba\\u7f13\\u5b58";
        current.refresh = "\\u6253\\u5f00\\u9875\\u9762\\u540e\\u6bcf 2 \\u5c0f\\u65f6\\u68c0\\u67e5\\u4e00\\u6b21\\uff0c\\u4e5f\\u53ef\\u624b\\u52a8\\u5237\\u65b0";
        current.verifiedAt = feed.updatedAt;
        current.sourceUrl = feed.sourceUrl;
        current.note = "\\u5546\\u54c1\\u4e0e\\u4ef7\\u683c\\u6765\\u81ea\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API\\uff1b\\u8d2d\\u4e70\\u5efa\\u8bae\\u9ed8\\u8ba4\\u4e3a\\u6309\\u9700\\u3002";
        long now = System.currentTimeMillis();
        long earliestStart = Long.MAX_VALUE;
        long earliestEnd = Long.MAX_VALUE;
        for (JSONObject product : products) {
            long start = rocomTimestamp(product, "start_time", "startTime");
            long end = rocomTimestamp(product, "end_time", "endTime");
            if (start <= 0 || end <= start || now < start || now >= end) continue;
            String name = firstString(product, "name", "goods_name");
            if (name.length() == 0) continue;
            MerchantItem item = new MerchantItem();
            item.name = name;
            item.price = priceMap.containsKey(name) ? priceMap.get(name) : "--";
            item.category = rocomProductCategory(start, end);
            item.recommendation = "\\u6309\\u9700";
            String limit = limitMap.get(name);
            item.note = limit == null || limit.length() == 0 ? "\\u4ee5\\u6e38\\u620f\\u5185\\u9650\\u8d2d\\u4e3a\\u51c6" : "\\u9650\\u8d2d " + limit + " \\u4e2a";
            current.items.add(item);
            if (start < earliestStart) earliestStart = start;
            if (end < earliestEnd) earliestEnd = end;
        }

        if (current.items.isEmpty() || earliestStart == Long.MAX_VALUE || earliestEnd == Long.MAX_VALUE) {
            feed.current = MerchantRotation.noCurrent("\\u672a\\u627e\\u5230\\u5f53\\u524d\\u6709\\u6548\\u65f6\\u95f4\\u7684\\u5546\\u54c1\\u8d44\\u6599\\uff0c\\u8bf7\\u7a0d\\u540e\\u5237\\u65b0\\u3002");
            feed.current.verifiedAt = feed.updatedAt;
            feed.current.sourceUrl = feed.sourceUrl;
        } else {
            current.id = "rocom-" + earliestStart + "-" + earliestEnd;
            current.startsAt = merchantTime(earliestStart);
            current.endsAt = merchantTime(earliestEnd);
            feed.current = current;
        }

        if (merchantFeed != null) {
            for (MerchantRotation rotation : merchantFeed.history) feed.history.add(rotation);
            MerchantRotation previous = merchantFeed.current;
            if (previous != null && !previous.isNoCurrent() && !previous.id.equals(feed.current.id)) {
                previous.status = "ended";
                feed.history.add(0, previous);
            }
            while (feed.history.size() > 12) feed.history.remove(feed.history.size() - 1);
        }
        return feed;
    }

    private JSONArray firstArray(JSONObject object, String... names) {
        for (String name : names) {
            JSONArray value = object.optJSONArray(name);
            if (value != null) return value;
        }
        return new JSONArray();
    }

    private JSONObject firstObject(JSONArray array) {
        return array.length() == 0 ? null : array.optJSONObject(0);
    }

    private String firstString(JSONObject object, String... names) {
        for (String name : names) {
            Object value = object.opt(name);
            if (value != null && value != JSONObject.NULL) {
                String text = String.valueOf(value).trim();
                if (text.length() > 0) return text;
            }
        }
        return "";
    }

    private long rocomTimestamp(JSONObject object, String... names) {
        String value = firstString(object, names);
        if (value.length() == 0) return -1L;
        try {
            double number = Double.parseDouble(value);
            long timestamp = (long) number;
            return timestamp < 100000000000L ? timestamp * 1000L : timestamp;
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    private String rocomProductCategory(long start, long end) {
        long duration = end - start;
        if (duration >= 2L * 24L * 60L * 60L * 1000L) return "\\u5468\\u672b\\u9650\\u5b9a";
        if (duration >= 20L * 60L * 60L * 1000L) return "\\u5e38\\u89c4\\u5546\\u54c1";
        return "\\u8f6e\\u6b21\\u5546\\u54c1";
    }

    private String merchantTime(long timestamp) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return format.format(new Date(timestamp));
    }

    private String merchantFeedToJson(MerchantFeed feed) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("version", feed.version);
        root.put("updatedAt", feed.updatedAt);
        root.put("sourceName", feed.sourceName);
        root.put("sourceUrl", feed.sourceUrl);
        root.put("current", merchantRotationToJson(feed.current));
        JSONArray history = new JSONArray();
        for (MerchantRotation rotation : feed.history) history.put(merchantRotationToJson(rotation));
        root.put("history", history);
        return root.toString();
    }

    private JSONObject merchantRotationToJson(MerchantRotation rotation) throws JSONException {
        JSONObject object = new JSONObject();
        object.put("id", rotation.id);
        object.put("status", rotation.status);
        object.put("name", rotation.name);
        object.put("verifiedAt", rotation.verifiedAt);
        object.put("sourceUrl", rotation.sourceUrl);
        object.put("note", rotation.note);
        if (!rotation.isNoCurrent()) {
            object.put("location", rotation.location);
            object.put("refresh", rotation.refresh);
            object.put("startsAt", rotation.startsAt);
            object.put("endsAt", rotation.endsAt);
            JSONArray items = new JSONArray();
            for (MerchantItem item : rotation.items) {
                JSONObject value = new JSONObject();
                value.put("name", item.name);
                value.put("price", item.price);
                value.put("category", item.category);
                value.put("recommendation", item.recommendation);
                value.put("note", item.note);
                items.put(value);
            }
            object.put("items", items);
        }
        return object;
    }

    private MerchantFeed loadMerchantFeed() {
        String saved = prefs.getString(PREF_MERCHANT_JSON, null);
        if (saved != null) {
            try {
                return parseMerchantFeed(saved);
            } catch (Exception ignored) {
                prefs.edit().remove(PREF_MERCHANT_JSON).remove(PREF_MERCHANT_ETAG).apply();
            }
        }
        try {
            return parseMerchantFeed(readAsset("merchant_feed.json"));
        } catch (Exception error) {
            MerchantFeed fallback = new MerchantFeed();
            fallback.version = "empty";
            fallback.updatedAt = "unknown";
            fallback.sourceName = "\\u5185\\u7f6e\\u8d44\\u6599";
            fallback.sourceUrl = "";
            fallback.current = MerchantRotation.noCurrent("\\u5185\\u7f6e\\u5546\\u4eba\\u8d44\\u6599\\u8f7d\\u5165\\u5931\\u8d25");
            return fallback;
        }
    }

    private MerchantFeed parseMerchantFeed(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        MerchantFeed feed = new MerchantFeed();
        feed.version = requiredString(root, "version");
        feed.updatedAt = requiredString(root, "updatedAt");
        if (merchantMillis(feed.updatedAt) <= 0) throw new JSONException("invalid updatedAt");
        feed.sourceName = requiredString(root, "sourceName");
        feed.sourceUrl = requiredString(root, "sourceUrl");
        if (!isValidMerchantUrl(feed.sourceUrl)) throw new JSONException("invalid sourceUrl");
        feed.current = parseMerchantRotation(root.optJSONObject("current"), "current");
        JSONArray history = root.optJSONArray("history");
        if (history == null) throw new JSONException("missing history");
        for (int i = 0; i < history.length(); i++) {
            feed.history.add(parseMerchantRotation(history.optJSONObject(i), "history[" + i + "]"));
        }
        return feed;
    }

    private MerchantRotation parseMerchantRotation(JSONObject object, String label) throws JSONException {
        if (object == null) throw new JSONException("missing " + label);
        MerchantRotation rotation = new MerchantRotation();
        rotation.status = requiredString(object, "status");
        rotation.verifiedAt = requiredString(object, "verifiedAt");
        rotation.sourceUrl = requiredString(object, "sourceUrl");
        if (merchantMillis(rotation.verifiedAt) <= 0 || !isValidMerchantUrl(rotation.sourceUrl)) {
            throw new JSONException("invalid verification in " + label);
        }
        rotation.note = object.optString("note", "").trim();
        if ("no_current".equals(rotation.status)) {
            rotation.id = object.optString("id", "no-current");
            rotation.name = object.optString("name", "\\u6682\\u65e0\\u5df2\\u6838\\u9a8c\\u8f6e\\u6b21");
            rotation.location = "";
            rotation.refresh = "";
            rotation.startsAt = "";
            rotation.endsAt = "";
            return rotation;
        }
        if (!"active".equals(rotation.status) && !"upcoming".equals(rotation.status) && !"ended".equals(rotation.status)) {
            throw new JSONException("invalid status in " + label);
        }
        rotation.id = requiredString(object, "id");
        rotation.name = requiredString(object, "name");
        rotation.location = requiredString(object, "location");
        rotation.refresh = requiredString(object, "refresh");
        rotation.startsAt = requiredString(object, "startsAt");
        rotation.endsAt = requiredString(object, "endsAt");
        long start = merchantMillis(rotation.startsAt);
        long end = merchantMillis(rotation.endsAt);
        if (start <= 0 || end <= start) throw new JSONException("invalid period in " + label);
        JSONArray items = object.optJSONArray("items");
        if (items == null || items.length() == 0) throw new JSONException("missing items in " + label);
        for (int i = 0; i < items.length(); i++) {
            JSONObject itemObject = items.optJSONObject(i);
            if (itemObject == null) throw new JSONException("invalid item in " + label);
            MerchantItem item = new MerchantItem();
            item.name = requiredString(itemObject, "name");
            item.price = requiredString(itemObject, "price");
            item.category = requiredString(itemObject, "category");
            item.recommendation = requiredString(itemObject, "recommendation");
            item.note = requiredString(itemObject, "note");
            if (!"\\u5fc5\\u4e70".equals(item.recommendation) && !"\\u63a8\\u8350".equals(item.recommendation)
                    && !"\\u6309\\u9700".equals(item.recommendation) && !"\\u8df3\\u8fc7".equals(item.recommendation)) {
                throw new JSONException("invalid recommendation in " + label);
            }
            rotation.items.add(item);
        }
        return rotation;
    }

    private String requiredString(JSONObject object, String field) throws JSONException {
        if (!object.has(field)) throw new JSONException("missing " + field);
        String value = object.optString(field, "").trim();
        if (value.length() == 0) throw new JSONException("empty " + field);
        return value;
    }

    private long merchantMillis(String value) {
        if (value == null || value.length() == 0) return -1L;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US);
        format.setLenient(false);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        try {
            Date date = format.parse(value);
            return date == null ? -1L : date.getTime();
        } catch (ParseException ignored) {
            return -1L;
        }
    }

    private String merchantSourceUrl() {
        return prefs.getString(PREF_MERCHANT_URL, DEFAULT_MERCHANT_URL).trim();
    }

    private boolean merchantSourceConfigured() {
        return isValidMerchantUrl(merchantSourceUrl());
    }

    private boolean isValidMerchantUrl(String value) {
        if (value == null || value.length() == 0 || value.contains("<") || value.contains(">")) return false;
        try {
            URL url = new URL(value);
            return "https".equalsIgnoreCase(url.getProtocol()) && url.getHost().length() > 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean isValidBaseUrl(String value) {
        if (!isValidMerchantUrl(value)) return false;
        try {
            URL url = new URL(value);
            return url.getQuery() == null && url.getRef() == null;
        } catch (Exception ignored) {
            return false;
        }
    }

    private String merchantCheckStatus() {
        long value = prefs.getLong(PREF_MERCHANT_LAST_CHECK, 0L);
        return value == 0L ? "\\u672a\\u68c0\\u67e5" : formatLocalTime(value);
    }

    private String formatLocalTime(long value) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return format.format(new Date(value));
    }

    private String safeError(Exception error) {
        String message = error.getMessage();
        return message == null || message.length() == 0 ? error.getClass().getSimpleName() : message;
    }

    private void recordDiagnostic(String scope, Exception error) {
        String message = sanitizeDiagnostic(safeError(error));
        Log.e(LOG_TAG, ui(scope) + ": " + message, error);
        List<DiagnosticEntry> entries = loadDiagnostics();
        entries.add(new DiagnosticEntry(formatLocalTime(System.currentTimeMillis()), ui(scope), message));
        while (entries.size() > 20) entries.remove(0);
        saveDiagnostics(entries);
    }

    private List<DiagnosticEntry> loadDiagnostics() {
        List<DiagnosticEntry> entries = new ArrayList<DiagnosticEntry>();
        String raw = prefs.getString(PREF_DIAGNOSTICS, "");
        if (raw.length() == 0) return entries;
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) continue;
                String time = object.optString("time", "").trim();
                String scope = object.optString("scope", "").trim();
                String message = object.optString("message", "").trim();
                if (time.length() > 0 && scope.length() > 0 && message.length() > 0) {
                    entries.add(new DiagnosticEntry(time, scope, message));
                }
            }
        } catch (JSONException ignored) {
        }
        return entries;
    }

    private void saveDiagnostics(List<DiagnosticEntry> entries) {
        JSONArray array = new JSONArray();
        for (DiagnosticEntry entry : entries) {
            JSONObject object = new JSONObject();
            try {
                object.put("time", entry.time);
                object.put("scope", entry.scope);
                object.put("message", entry.message);
                array.put(object);
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(PREF_DIAGNOSTICS, array.toString()).apply();
    }

    private String sanitizeDiagnostic(String value) {
        String text = value == null ? "" : value;
        text = text.replaceAll("(?i)(api[_-]?key|authorization|token|ticket|password)\\s*[:=]\\s*[^\\s,;&]+", "$1=[redacted]");
        text = text.replaceAll("(?i)(api[_-]?key|authorization|token|ticket|password)=([^&\\s]+)", "$1=[redacted]");
        text = text.replaceAll("\\s+", " ").trim();
        return text.length() > 180 ? text.substring(0, 177) + "..." : text;
    }

    private void copyDiagnosticReport() {
        StringBuilder report = new StringBuilder();
        report.append("\\u6d1b\\u514b\\u4e16\\u754c\\u901f\\u67e5 \\u8bca\\u65ad\\u62a5\\u544a\\n")
                .append("\\u5546\\u4eba\\u6765\\u6e90\\uff1a").append(merchantUsesRocom() ? "\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66 API" : "\\u81ea\\u5b9a\\u4e49 JSON").append('\n')
                .append("\\u5546\\u4eba\\u4e0a\\u6b21\\u68c0\\u67e5\\uff1a").append(merchantCheckStatus()).append('\n')
                .append("\\u5546\\u4eba\\u8d44\\u6599\\u7248\\u672c\\uff1a").append(merchantFeed == null ? "unknown" : merchantFeed.version).append('\n')
                .append("\\u8bb0\\u5f55\\uff1a");
        List<DiagnosticEntry> entries = loadDiagnostics();
        if (entries.isEmpty()) {
            report.append("\\u6682\\u65e0\\n");
        } else {
            for (DiagnosticEntry entry : entries) {
                report.append('\n').append(entry.time).append(" | ").append(entry.scope).append(" | ").append(entry.message);
            }
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("Roco diagnostic", report.toString()));
        toast("\\u8bca\\u65ad\\u62a5\\u544a\\u5df2\\u590d\\u5236");
    }

    private void openExternalUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception error) {
            toast("\\u65e0\\u6cd5\\u6253\\u5f00\\u6765\\u6e90\\u94fe\\u63a5");
        }
    }

    private void lookupEggBySize(final double height, final double weight) {
        if (eggLookupInFlight) {
            toast("\\u5c3a\\u5bf8\\u53cd\\u67e5\\u6b63\\u5728\\u8fdb\\u884c");
            return;
        }
        final String baseUrl = rocomBaseUrl();
        if (!isValidBaseUrl(baseUrl)) {
            toast("\\u8bf7\\u5148\\u5728\\u8bbe\\u7f6e\\u914d\\u7f6e\\u6709\\u6548\\u7684 API \\u5730\\u5740");
            return;
        }
        eggLookupInFlight = true;
        toast("\\u6b63\\u5728\\u8fdb\\u884c\\u5c3a\\u5bf8\\u53cd\\u67e5");
        executor.execute(new Runnable() {
            @Override public void run() {
                try {
                    String path = String.format(Locale.US,
                            "/api/v1/games/rocom/egg/search?height=%.4f&weight=%.4f&page_no=1&page_size=20", height, weight);
                    final String result = parseRocomEggSearch(downloadRocom(baseUrl, path));
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            eggLookupInFlight = false;
                            eggLookupText = result;
                            if ("groups".equals(page)) renderContent();
                        }
                    });
                } catch (final Exception error) {
                    recordDiagnostic("\\u6d1b\\u514b\\u9b54\\u6cd5\\u4e66\\u5c3a\\u5bf8\\u53cd\\u67e5", error);
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            eggLookupInFlight = false;
                            toast("\\u5c3a\\u5bf8\\u53cd\\u67e5\\u5931\\u8d25\\uff1a" + safeError(error));
                        }
                    });
                }
            }
        });
    }

    private String parseRocomEggSearch(String json) throws JSONException {
        JSONObject envelope = new JSONObject(json);
        if (envelope.has("code") && envelope.optInt("code", 0) != 0) {
            throw new JSONException(envelope.optString("message", "rocom api error"));
        }
        JSONObject dataObject = envelope.optJSONObject("data");
        if (dataObject == null) dataObject = envelope;
        JSONArray items = firstArray(dataObject, "items", "candidates", "exactResults", "exact_results");
        if (items.length() == 0) return "\\u6682\\u672a\\u627e\\u5230\\u5339\\u914d\\u7684\\u7cbe\\u7075\\u86cb\\u3002";
        StringBuilder builder = new StringBuilder();
        builder.append("\\u627e\\u5230 ").append(items.length()).append(" \\u6761\\u5019\\u9009\\uff1a");
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String name = firstString(item, "name", "pet_name", "petName");
            if (name.length() == 0) name = "\\u672a\\u547d\\u540d\\u7cbe\\u7075";
            String heightRange = firstString(item, "height_range_m", "heightRangeM", "height_range");
            String weightRange = firstString(item, "weight_range_kg", "weightRangeKg", "weight_range");
            JSONArray groups = firstArray(item, "egg_groups", "eggGroups", "groups");
            builder.append("\n- ").append(name);
            if (heightRange.length() > 0 || weightRange.length() > 0) {
                builder.append(" | ").append(heightRange.length() == 0 ? "--" : heightRange).append("m")
                        .append(" / ").append(weightRange.length() == 0 ? "--" : weightRange).append("kg");
            }
            String groupText = jsonArrayNames(groups);
            if (groupText.length() > 0) builder.append(" | \\u86cb\\u7ec4\\uff1a").append(groupText);
        }
        return builder.toString();
    }

    private String jsonArrayNames(JSONArray values) {
        List<String> names = new ArrayList<String>();
        for (int i = 0; i < values.length(); i++) {
            Object value = values.opt(i);
            if (value instanceof JSONObject) {
                String name = firstString((JSONObject) value, "name", "group_name", "label", "id");
                if (name.length() > 0) names.add(name);
            } else if (value != null && value != JSONObject.NULL) {
                String name = String.valueOf(value).trim();
                if (name.length() > 0) names.add(name);
            }
        }
        return names.isEmpty() ? "" : join(names, "\\u3001");
    }

    private void updateFromUrl(final String urlText) {
        toast("\\u5f00\\u59cb\\u66f4\\u65b0\\u6570\\u636e");
        executor.execute(new Runnable() {
            @Override public void run() {
                try {
                    String json = download(urlText);
                    final DataBundle parsed = parseData(json);
                    prefs.edit()
                            .putString(PREF_DATA_JSON, json)
                            .putString(PREF_LAST_UPDATE, "\\u6210\\u529f\\uff1a" + parsed.updatedAt)
                            .apply();
                    data = parsed;
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            toast("\\u6570\\u636e\\u66f4\\u65b0\\u5b8c\\u6210");
                            renderContent();
                        }
                    });
                } catch (final Exception error) {
                    recordDiagnostic("\\u5b8c\\u6574\\u8d44\\u6599\\u5305\\u66f4\\u65b0", error);
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            toast("\\u66f4\\u65b0\\u5931\\u8d25\\uff0c\\u5df2\\u4fdd\\u7559\\u5f53\\u524d\\u6570\\u636e\\uff1a" + error.getMessage());
                        }
                    });
                }
            }
        });
    }

    private String download(String urlText) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(12000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/json");
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
        try {
            return readAll(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private void restoreDefaultData() {
        try {
            String json = readAsset("default_data.json");
            data = parseData(json);
            prefs.edit().remove(PREF_DATA_JSON).putString(PREF_LAST_UPDATE, "\\u5df2\\u6062\\u590d\\u5185\\u7f6e\\u6570\\u636e").apply();
            toast("\\u5df2\\u6062\\u590d\\u5185\\u7f6e\\u6570\\u636e");
            renderContent();
        } catch (Exception error) {
            toast("\\u6062\\u590d\\u5931\\u8d25\\uff1a" + error.getMessage());
        }
    }

    private DataBundle loadDataBundle() {
        String saved = prefs.getString(PREF_DATA_JSON, null);
        if (saved != null) {
            try {
                return parseData(saved);
            } catch (Exception ignored) {
                prefs.edit().remove(PREF_DATA_JSON).apply();
            }
        }
        try {
            return parseData(readAsset("default_data.json"));
        } catch (Exception error) {
            DataBundle fallback = new DataBundle();
            fallback.version = "empty";
            fallback.updatedAt = "unknown";
            fallback.notice = "\\u6570\\u636e\\u52a0\\u8f7d\\u5931\\u8d25\\uff1a" + error.getMessage();
            return fallback;
        }
    }

    private DataBundle parseData(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        DataBundle bundle = new DataBundle();
        bundle.version = root.optString("version", "unknown");
        bundle.updatedAt = root.optString("updatedAt", "unknown");
        bundle.notice = root.optString("notice", "");

        JSONArray spirits = root.optJSONArray("spirits");
        if (spirits == null) throw new JSONException("missing spirits");
        for (int i = 0; i < spirits.length(); i++) {
            JSONObject obj = spirits.getJSONObject(i);
            Spirit spirit = new Spirit();
            spirit.id = obj.optString("id", "spirit-" + i);
            spirit.name = obj.optString("name", "\\u672a\\u547d\\u540d\\u7cbe\\u7075");
            spirit.types = stringList(obj.optJSONArray("types"));
            spirit.location = obj.optString("location", "\\u672a\\u586b\\u5199");
            spirit.skills = stringList(obj.optJSONArray("skills"));
            spirit.note = obj.optString("note", "");
            bundle.spirits.add(spirit);
        }

        JSONObject chart = root.optJSONObject("typeChart");
        if (chart == null) throw new JSONException("missing typeChart");
        Iterator<String> attackKeys = chart.keys();
        while (attackKeys.hasNext()) {
            String attack = attackKeys.next();
            JSONObject row = chart.optJSONObject(attack);
            if (row == null) continue;
            Map<String, Double> values = new LinkedHashMap<String, Double>();
            Iterator<String> defenseKeys = row.keys();
            while (defenseKeys.hasNext()) {
                String defense = defenseKeys.next();
                values.put(defense, row.optDouble(defense, 1.0));
            }
            bundle.typeChart.put(attack, values);
        }

        JSONArray merchants = root.optJSONArray("merchants");
        if (merchants == null) throw new JSONException("missing merchants");
        for (int i = 0; i < merchants.length(); i++) {
            JSONObject obj = merchants.getJSONObject(i);
            Merchant merchant = new Merchant();
            merchant.id = obj.optString("id", "merchant-" + i);
            merchant.name = obj.optString("name", "\\u672a\\u547d\\u540d\\u5546\\u4eba");
            merchant.location = obj.optString("location", "\\u672a\\u586b\\u5199");
            merchant.refresh = obj.optString("refresh", "\\u672a\\u586b\\u5199");
            merchant.priority = obj.optString("priority", "\\u672a\\u586b\\u5199");
            JSONArray goods = obj.optJSONArray("items");
            if (goods != null) {
                for (int j = 0; j < goods.length(); j++) {
                    JSONObject good = goods.getJSONObject(j);
                    Item item = new Item();
                    item.name = good.optString("name", "\\u672a\\u547d\\u540d\\u5546\\u54c1");
                    item.price = good.optString("price", "\\u672a\\u586b\\u5199");
                    item.note = good.optString("note", "");
                    merchant.items.add(item);
                }
            }
            bundle.merchants.add(merchant);
        }

        JSONArray groups = root.optJSONArray("cultivationGroups");
        if (groups == null) throw new JSONException("missing cultivationGroups");
        for (int i = 0; i < groups.length(); i++) {
            JSONObject obj = groups.getJSONObject(i);
            CultivationGroup group = new CultivationGroup();
            group.id = obj.optString("id", "group-" + i);
            group.name = obj.optString("name", "\\u672a\\u547d\\u540d\\u5206\\u7ec4");
            group.rules = obj.optString("rules", "\\u672a\\u586b\\u5199");
            group.spirits = stringList(obj.optJSONArray("spirits"));
            group.notes = stringList(obj.optJSONArray("notes"));
            bundle.groups.add(group);
        }
        return bundle;
    }

    private List<SearchResult> favoritesAsResults() {
        List<SearchResult> results = new ArrayList<SearchResult>();
        for (String key : favoriteSet()) {
            SearchResult result = resultForKey(key);
            if (result != null) results.add(result);
        }
        return results;
    }

    private List<SearchResult> recentAsResults() {
        List<SearchResult> results = new ArrayList<SearchResult>();
        String raw = prefs.getString(PREF_RECENT, "");
        if (raw.length() == 0) return results;
        String[] keys = raw.split("\\n");
        for (String key : keys) {
            SearchResult result = resultForKey(key);
            if (result != null) results.add(result);
        }
        return results;
    }

    private SearchResult resultForKey(String key) {
        for (Spirit spirit : data.spirits) {
            if (("spirit:" + spirit.id).equals(key)) {
                return new SearchResult(key, spirit.name, "\\u7cbe\\u7075 - " + join(spirit.types, " / "),
                        spirit.location + "\n\\u6280\\u80fd\\uff1a" + join(spirit.skills, "\\u3001"));
            }
        }
        for (Merchant merchant : data.merchants) {
            if (("merchant:" + merchant.id).equals(key)) {
                return new SearchResult(key, merchant.name, "\\u5546\\u4eba - " + merchant.location,
                        "\\u5237\\u65b0\\uff1a" + merchant.refresh + "\n\\u4f18\\u5148\\u7ea7\\uff1a" + merchant.priority);
            }
        }
        if (key.startsWith("merchant_rotation:") && merchantFeed != null) {
            String id = key.substring("merchant_rotation:".length());
            MerchantRotation current = merchantFeed.current;
            if (current != null && current.id.equals(id)) {
                return new SearchResult(key, current.name, "\\u5546\\u4eba - " + current.location,
                        merchantRotationBodyForSearch(current));
            }
            for (MerchantRotation rotation : merchantFeed.history) {
                if (rotation.id.equals(id)) {
                    return new SearchResult(key, rotation.name, "\\u5546\\u4eba - " + rotation.location,
                            merchantRotationBodyForSearch(rotation));
                }
            }
        }
        for (CultivationGroup group : data.groups) {
            if (("group:" + group.id).equals(key)) {
                return new SearchResult(key, group.name, "\\u57f9\\u517b\\u5206\\u7ec4",
                        group.rules + "\n\\u7cbe\\u7075\\uff1a" + join(group.spirits, "\\u3001"));
            }
        }
        return null;
    }

    private boolean matchesSpirit(Spirit spirit, String q) {
        if (q.length() == 0) return true;
        return contains(spirit.name + " " + join(spirit.types, " ") + " " + spirit.location + " " + join(spirit.skills, " ") + " " + spirit.note, q);
    }

    private boolean matchesMerchant(Merchant merchant, String q) {
        if (q.length() == 0) return true;
        StringBuilder builder = new StringBuilder();
        builder.append(merchant.name).append(' ').append(merchant.location).append(' ').append(merchant.refresh).append(' ').append(merchant.priority);
        for (Item item : merchant.items) builder.append(' ').append(item.name).append(' ').append(item.price).append(' ').append(item.note);
        return contains(builder.toString(), q);
    }

    private boolean matchesGroup(CultivationGroup group, String q) {
        if (q.length() == 0) return true;
        return contains(group.name + " " + group.rules + " " + join(group.spirits, " ") + " " + join(group.notes, " "), q);
    }

    private boolean contains(String haystack, String needle) {
        return haystack.toLowerCase(Locale.ROOT).contains(needle.toLowerCase(Locale.ROOT));
    }

    private double multiplier(String attack, String defense) {
        Map<String, Double> row = data.typeChart.get(attack);
        if (row == null) return 1.0;
        Double value = row.get(defense);
        return value == null ? 1.0 : value;
    }

    private List<String> allTypes() {
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        set.addAll(data.typeChart.keySet());
        for (Map<String, Double> row : data.typeChart.values()) set.addAll(row.keySet());
        for (Spirit spirit : data.spirits) set.addAll(spirit.types);
        return new ArrayList<String>(set);
    }

    private void toggleFavorite(String key) {
        LinkedHashSet<String> set = new LinkedHashSet<String>(favoriteSet());
        if (set.contains(key)) {
            set.remove(key);
            toast("\\u5df2\\u53d6\\u6d88\\u6536\\u85cf");
        } else {
            set.add(key);
            toast("\\u5df2\\u6536\\u85cf");
        }
        prefs.edit().putStringSet(PREF_FAVORITES, set).apply();
        renderContent();
    }

    private boolean isFavorite(String key) {
        return favoriteSet().contains(key);
    }

    private Set<String> favoriteSet() {
        return new LinkedHashSet<String>(prefs.getStringSet(PREF_FAVORITES, Collections.<String>emptySet()));
    }

    private void addRecent(String key) {
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        set.add(key);
        String old = prefs.getString(PREF_RECENT, "");
        if (old.length() > 0) {
            String[] keys = old.split("\\n");
            for (String item : keys) {
                if (item.length() > 0) set.add(item);
                if (set.size() >= 8) break;
            }
        }
        StringBuilder builder = new StringBuilder();
        for (String item : set) {
            if (builder.length() > 0) builder.append('\n');
            builder.append(item);
        }
        prefs.edit().putString(PREF_RECENT, builder.toString()).apply();
    }

    private String readAsset(String name) throws IOException {
        InputStream input = getAssets().open(name);
        try {
            return readAll(input);
        } finally {
            input.close();
        }
    }

    private String readAll(InputStream input) throws IOException {
        StringBuilder builder = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = reader.readLine()) != null) builder.append(line).append('\n');
        } finally {
            reader.close();
        }
        return builder.toString();
    }

    private List<String> stringList(JSONArray array) {
        List<String> values = new ArrayList<String>();
        if (array == null) return values;
        for (int i = 0; i < array.length(); i++) values.add(array.optString(i));
        return values;
    }

    private String query() {
        return pageQuery;
    }

    private String join(List<String> values, String separator) {
        if (values == null || values.isEmpty()) return "\\u672a\\u586b\\u5199";
        StringBuilder builder = new StringBuilder();
        for (String value : values) {
            if (value == null || value.length() == 0) continue;
            if (builder.length() > 0) builder.append(separator);
            builder.append(value);
        }
        return builder.length() == 0 ? "\\u672a\\u586b\\u5199" : builder.toString();
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(ui(value));
        view.setTextColor(color);
        view.setTextSize(size);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private String ui(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            if (i + 5 < value.length() && value.charAt(i) == '\\' && value.charAt(i + 1) == 'u') {
                String hex = value.substring(i + 2, i + 6);
                try {
                    out.append((char) Integer.parseInt(hex, 16));
                    i += 5;
                    continue;
                } catch (NumberFormatException ignored) {
                }
            }
            out.append(value.charAt(i));
        }
        return out.toString();
    }

    private GradientDrawable roundRect(int fill, int stroke, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private GradientDrawable oval(int fill, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(fill);
        drawable.setStroke(dp(2), stroke);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void toast(String value) {
        Toast.makeText(this, ui(value), Toast.LENGTH_SHORT).show();
    }

    private void hideKeyboard() {
        try {
            InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            View view = getCurrentFocus();
            if (manager != null && view != null) manager.hideSoftInputFromWindow(view.getWindowToken(), 0);
        } catch (Exception ignored) {
        }
    }

    private interface TypePickListener {
        void onPick(String value);
    }

    private static class ToolDef {
        String title;
        String subtitle;
        String icon;
        String target;
        boolean disabled;
    }

    private static class DataBundle {
        String version = "unknown";
        String updatedAt = "unknown";
        String notice = "";
        final List<Spirit> spirits = new ArrayList<Spirit>();
        final Map<String, Map<String, Double>> typeChart = new LinkedHashMap<String, Map<String, Double>>();
        final List<Merchant> merchants = new ArrayList<Merchant>();
        final List<CultivationGroup> groups = new ArrayList<CultivationGroup>();
    }

    private static class MerchantFeed {
        String version = "unknown";
        String updatedAt = "unknown";
        String sourceName = "\\u793e\\u533a\\u7ef4\\u62a4\\u8d44\\u6599";
        String sourceUrl = "";
        MerchantRotation current;
        final List<MerchantRotation> history = new ArrayList<MerchantRotation>();
    }

    private static class MerchantRotation {
        String id = "";
        String status = "no_current";
        String name = "";
        String location = "";
        String refresh = "";
        String startsAt = "";
        String endsAt = "";
        String verifiedAt = "";
        String sourceUrl = "";
        String note = "";
        final List<MerchantItem> items = new ArrayList<MerchantItem>();

        boolean isNoCurrent() {
            return "no_current".equals(status);
        }

        static MerchantRotation noCurrent(String note) {
            MerchantRotation rotation = new MerchantRotation();
            rotation.note = note;
            return rotation;
        }
    }

    private static class MerchantItem {
        String name;
        String price;
        String category;
        String recommendation;
        String note;
    }

    private static class MerchantDownload {
        final String json;
        final String etag;
        final boolean notModified;

        MerchantDownload(String json, String etag, boolean notModified) {
            this.json = json;
            this.etag = etag == null ? "" : etag;
            this.notModified = notModified;
        }
    }

    private static class Spirit {
        String id;
        String name;
        List<String> types;
        String location;
        List<String> skills;
        String note;
    }

    private static class Merchant {
        String id;
        String name;
        String location;
        String refresh;
        String priority;
        final List<Item> items = new ArrayList<Item>();
    }

    private static class Item {
        String name;
        String price;
        String note;
    }

    private static class CultivationGroup {
        String id;
        String name;
        String rules;
        List<String> spirits;
        List<String> notes;
    }

    private static class NoteEntry {
        final String title;
        final String body;

        NoteEntry(String title, String body) {
            this.title = title;
            this.body = body;
        }
    }

    private static class DiagnosticEntry {
        final String time;
        final String scope;
        final String message;

        DiagnosticEntry(String time, String scope, String message) {
            this.time = time;
            this.scope = scope;
            this.message = message;
        }
    }

    private static class SearchResult {
        final String favoriteKey;
        final String title;
        final String subtitle;
        final String body;

        SearchResult(String favoriteKey, String title, String subtitle, String body) {
            this.favoriteKey = favoriteKey;
            this.title = title;
            this.subtitle = subtitle;
            this.body = body;
        }
    }

    private class PatternView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        PatternView(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(yellow);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setColor(Color.argb(28, 160, 126, 31));
            int step = dp(136);
            for (int y = -step; y < getHeight() + step; y += step) {
                for (int x = -step; x < getWidth() + step; x += step) {
                    canvas.drawCircle(x + dp(62), y + dp(64), dp(42), paint);
                    Path path = new Path();
                    path.moveTo(x + dp(36), y + dp(24));
                    path.lineTo(x + dp(74), y + dp(56));
                    path.lineTo(x + dp(112), y + dp(24));
                    canvas.drawPath(path, paint);
                }
            }
        }
    }

    private class IconView extends View {
        private final String kind;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean accent;

        IconView(Context context, String kind) {
            super(context);
            this.kind = kind;
        }

        void setUseAccent(boolean value) {
            accent = value;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(Math.max(3f, w * 0.045f));
            paint.setColor(accent ? Color.rgb(226, 62, 54) : iconGray);
            paint.setStyle(Paint.Style.STROKE);
            if ("record".equals(kind) || "ball".equals(kind)) drawBall(canvas, w, h);
            else if ("shield".equals(kind)) drawShield(canvas, w, h);
            else if ("egg".equals(kind)) drawEgg(canvas, w, h);
            else if ("merchant".equals(kind)) drawMerchant(canvas, w, h);
            else if ("duel".equals(kind)) drawDuel(canvas, w, h);
            else if ("map".equals(kind)) drawMap(canvas, w, h);
            else if ("flag".equals(kind)) drawFlag(canvas, w, h);
            else if ("incubator".equals(kind)) drawIncubator(canvas, w, h);
            else if ("mushroom".equals(kind)) drawMushroom(canvas, w, h);
            else if ("card".equals(kind)) drawCard(canvas, w, h);
            else if ("book".equals(kind)) drawBook(canvas, w, h);
        }

        private void drawBall(Canvas c, float w, float h) {
            float r = Math.min(w, h) * 0.38f;
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(accent ? Color.rgb(226, 62, 54) : iconGray);
            c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 180, 180, true, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(iconGray);
            c.drawCircle(cx, cy, r, paint);
            c.drawLine(cx - r, cy, cx + r, cy, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy, r * 0.25f, paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(cx, cy, r * 0.14f, paint);
        }

        private void drawShield(Canvas c, float w, float h) {
            Path p = new Path();
            p.moveTo(w * 0.5f, h * 0.12f);
            p.lineTo(w * 0.84f, h * 0.25f);
            p.lineTo(w * 0.78f, h * 0.65f);
            p.lineTo(w * 0.5f, h * 0.88f);
            p.lineTo(w * 0.22f, h * 0.65f);
            p.lineTo(w * 0.16f, h * 0.25f);
            p.close();
            c.drawPath(p, paint);
            c.drawLine(w * 0.35f, h * 0.65f, w * 0.65f, h * 0.35f, paint);
            c.drawLine(w * 0.64f, h * 0.35f, w * 0.64f, h * 0.52f, paint);
            c.drawLine(w * 0.64f, h * 0.35f, w * 0.48f, h * 0.35f, paint);
        }

        private void drawEgg(Canvas c, float w, float h) {
            RectF egg = new RectF(w * 0.26f, h * 0.12f, w * 0.66f, h * 0.82f);
            c.drawOval(egg, paint);
            Path crack = new Path();
            crack.moveTo(w * 0.28f, h * 0.45f);
            crack.lineTo(w * 0.40f, h * 0.55f);
            crack.lineTo(w * 0.50f, h * 0.43f);
            crack.lineTo(w * 0.64f, h * 0.52f);
            c.drawPath(crack, paint);
            c.drawCircle(w * 0.68f, h * 0.62f, w * 0.15f, paint);
            c.drawLine(w * 0.78f, h * 0.73f, w * 0.92f, h * 0.88f, paint);
        }

        private void drawMerchant(Canvas c, float w, float h) {
            RectF bag = new RectF(w * 0.26f, h * 0.28f, w * 0.74f, h * 0.86f);
            c.drawRoundRect(bag, w * 0.12f, w * 0.12f, paint);
            c.drawArc(new RectF(w * 0.36f, h * 0.10f, w * 0.64f, h * 0.42f), 190, 160, false, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(w * 0.40f, h * 0.52f, w * 0.05f, paint);
            c.drawCircle(w * 0.60f, h * 0.52f, w * 0.05f, paint);
            paint.setStyle(Paint.Style.STROKE);
            c.drawLine(w * 0.38f, h * 0.68f, w * 0.62f, h * 0.68f, paint);
            c.drawLine(w * 0.80f, h * 0.24f, w * 0.88f, h * 0.10f, paint);
            c.drawLine(w * 0.88f, h * 0.24f, w * 0.80f, h * 0.10f, paint);
        }

        private void drawDuel(Canvas c, float w, float h) {
            Path left = new Path();
            left.moveTo(w * 0.18f, h * 0.72f);
            left.lineTo(w * 0.36f, h * 0.22f);
            left.lineTo(w * 0.48f, h * 0.72f);
            left.close();
            c.drawPath(left, paint);
            Path right = new Path();
            right.moveTo(w * 0.52f, h * 0.72f);
            right.lineTo(w * 0.66f, h * 0.22f);
            right.lineTo(w * 0.84f, h * 0.72f);
            right.close();
            c.drawPath(right, paint);
            c.drawLine(w * 0.47f, h * 0.34f, w * 0.56f, h * 0.50f, paint);
            c.drawLine(w * 0.56f, h * 0.50f, w * 0.48f, h * 0.50f, paint);
            c.drawLine(w * 0.48f, h * 0.50f, w * 0.56f, h * 0.68f, paint);
        }

        private void drawMap(Canvas c, float w, float h) {
            Path p = new Path();
            p.moveTo(w * 0.16f, h * 0.20f);
            p.lineTo(w * 0.38f, h * 0.12f);
            p.lineTo(w * 0.62f, h * 0.22f);
            p.lineTo(w * 0.84f, h * 0.14f);
            p.lineTo(w * 0.84f, h * 0.78f);
            p.lineTo(w * 0.62f, h * 0.86f);
            p.lineTo(w * 0.38f, h * 0.76f);
            p.lineTo(w * 0.16f, h * 0.84f);
            p.close();
            c.drawPath(p, paint);
            c.drawLine(w * 0.38f, h * 0.12f, w * 0.38f, h * 0.76f, paint);
            c.drawLine(w * 0.62f, h * 0.22f, w * 0.62f, h * 0.86f, paint);
            c.drawRect(w * 0.46f, h * 0.52f, w * 0.58f, h * 0.68f, paint);
            c.drawCircle(w * 0.74f, h * 0.40f, w * 0.07f, paint);
        }

        private void drawFlag(Canvas c, float w, float h) {
            c.drawLine(w * 0.25f, h * 0.18f, w * 0.25f, h * 0.86f, paint);
            Path flag = new Path();
            flag.moveTo(w * 0.25f, h * 0.20f);
            flag.lineTo(w * 0.74f, h * 0.25f);
            flag.lineTo(w * 0.60f, h * 0.46f);
            flag.lineTo(w * 0.25f, h * 0.42f);
            flag.close();
            c.drawPath(flag, paint);
            c.drawCircle(w * 0.45f, h * 0.78f, w * 0.08f, paint);
            c.drawCircle(w * 0.62f, h * 0.78f, w * 0.08f, paint);
            c.drawCircle(w * 0.54f, h * 0.64f, w * 0.08f, paint);
        }

        private void drawIncubator(Canvas c, float w, float h) {
            RectF jar = new RectF(w * 0.26f, h * 0.16f, w * 0.74f, h * 0.82f);
            c.drawRoundRect(jar, w * 0.10f, w * 0.10f, paint);
            c.drawOval(new RectF(w * 0.28f, h * 0.10f, w * 0.72f, h * 0.25f), paint);
            c.drawOval(new RectF(w * 0.40f, h * 0.38f, w * 0.60f, h * 0.68f), paint);
            c.drawLine(w * 0.34f, h * 0.86f, w * 0.66f, h * 0.86f, paint);
            c.drawCircle(w * 0.40f, h * 0.74f, w * 0.03f, paint);
            c.drawCircle(w * 0.50f, h * 0.74f, w * 0.03f, paint);
            c.drawCircle(w * 0.60f, h * 0.74f, w * 0.03f, paint);
        }

        private void drawMushroom(Canvas c, float w, float h) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(198, 54, 59));
            c.drawArc(new RectF(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.70f), 180, 180, true, paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(w * 0.35f, h * 0.34f, w * 0.07f, paint);
            c.drawCircle(w * 0.62f, h * 0.32f, w * 0.06f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(iconGray);
            c.drawArc(new RectF(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.70f), 180, 180, false, paint);
            c.drawRoundRect(new RectF(w * 0.36f, h * 0.48f, w * 0.64f, h * 0.84f), w * 0.08f, w * 0.08f, paint);
        }

        private void drawCard(Canvas c, float w, float h) {
            paint.setColor(Color.rgb(208, 78, 54));
            paint.setStyle(Paint.Style.FILL);
            c.drawRoundRect(new RectF(w * 0.18f, h * 0.22f, w * 0.82f, h * 0.74f), w * 0.06f, w * 0.06f, paint);
            paint.setColor(iconGray);
            paint.setStyle(Paint.Style.STROKE);
            c.drawRoundRect(new RectF(w * 0.18f, h * 0.22f, w * 0.82f, h * 0.74f), w * 0.06f, w * 0.06f, paint);
            c.drawLine(w * 0.66f, h * 0.22f, w * 0.66f, h * 0.74f, paint);
            c.drawCircle(w * 0.74f, h * 0.38f, w * 0.04f, paint);
        }

        private void drawBook(Canvas c, float w, float h) {
            c.drawPath(bookPath(w, h, true), paint);
            c.drawPath(bookPath(w, h, false), paint);
            c.drawLine(w * 0.50f, h * 0.26f, w * 0.50f, h * 0.78f, paint);
            c.drawLine(w * 0.25f, h * 0.46f, w * 0.42f, h * 0.42f, paint);
            c.drawLine(w * 0.58f, h * 0.42f, w * 0.76f, h * 0.46f, paint);
        }

        private Path bookPath(float w, float h, boolean left) {
            Path p = new Path();
            if (left) {
                p.moveTo(w * 0.18f, h * 0.28f);
                p.quadTo(w * 0.34f, h * 0.20f, w * 0.50f, h * 0.30f);
                p.lineTo(w * 0.50f, h * 0.80f);
                p.quadTo(w * 0.34f, h * 0.70f, w * 0.18f, h * 0.78f);
            } else {
                p.moveTo(w * 0.50f, h * 0.30f);
                p.quadTo(w * 0.66f, h * 0.20f, w * 0.82f, h * 0.28f);
                p.lineTo(w * 0.82f, h * 0.78f);
                p.quadTo(w * 0.66f, h * 0.70f, w * 0.50f, h * 0.80f);
            }
            return p;
        }
    }
}
