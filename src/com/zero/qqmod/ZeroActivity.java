package com.zero.qqmod;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

/** Proxy 独立全屏设置页，由 QQ 设置里的原生模块行启动。 */
public class ZeroActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Cfg.init(this);
        boolean fromLauncher = android.content.Intent.ACTION_MAIN.equals(getIntent().getAction())
                && getIntent().hasCategory(android.content.Intent.CATEGORY_LAUNCHER);
        // Zero 设置页属于模块自己的进程，和 QQ 并不共享 SharedPreferences。
        // 每次从 QQ 打开时，以 QQ 随 Intent 传来的快照作为唯一真值。
        if (!fromLauncher) Cfg.applySnapshot(getIntent());
        configureWindow();
        setContentView(fromLauncher ? buildAboutPage() : buildPage());
    }

    private void configureWindow() {
        Window window = getWindow();
        window.setStatusBarColor(Ui.BG);
        window.setNavigationBarColor(Ui.BG);
        if (android.os.Build.VERSION.SDK_INT >= 23) window.getDecorView().setSystemUiVisibility(
                "1".equals(Cfg.value("ui_light_theme","0"))
                        ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
    }

    private View buildPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(bar, this, 8, 8, 16, 8);

        TextView back = Ui.text(this, "‹", 36, Ui.TEXT_1, false);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("返回");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));

        TextView title = Ui.text(this, "Proxy", 19, Ui.TEXT_1, true);
        title.setGravity(Gravity.CENTER);
        bar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        final ThemeModeView theme=new ThemeModeView(this,"1".equals(Cfg.value("ui_light_theme","0")));
        theme.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){boolean light=!"1".equals(Cfg.value("ui_light_theme","0"));Cfg.setValue("ui_light_theme",light?"1":"0");Ui.applyTheme(light);recreate();}});
        bar.addView(theme,new LinearLayout.LayoutParams(Ui.dp(this,52),Ui.dp(this,52)));
        page.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 68)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(content, this, 16, 12, 16, 28);

        LinearLayout intro = new LinearLayout(this);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setBackground(Ui.round(Ui.SURFACE, 14, Ui.LINE_DIM, 1f, this));
        Ui.pad(intro, this, 16, 15, 16, 15);
        TextView brand = Ui.mono(this, "PROXY", 21, Ui.TEXT_1);
        brand.setLetterSpacing(0.14f);
        intro.addView(brand);
        TextView summary = Ui.text(this,
                "QQ 模块 · 已启用 " + Cfg.enabledCount() + " 项 · 已收藏 " + Cfg.pinnedCount() + " 项",
                12, Ui.TEXT_3, false);
        summary.setPadding(0, Ui.dp(this, 5), 0, 0);
        intro.addView(summary);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        introLp.bottomMargin = Ui.dp(this, 20);
        content.addView(intro, introLp);

        final android.widget.EditText search = new android.widget.EditText(this);
        search.setSingleLine(true);
        search.setHint("搜索功能");
        search.setTextColor(Ui.TEXT_1);
        search.setHintTextColor(Ui.TEXT_3);
        search.setTextSize(13);
        search.setBackground(Ui.interactive(Ui.SURFACE_2, 15, Ui.LINE, this));
        search.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 48));
        searchLp.bottomMargin = Ui.dp(this, 16);
        content.addView(search, searchLp);

        final java.util.ArrayList<View> rows = new java.util.ArrayList<View>();
        final java.util.ArrayList<View> headings = new java.util.ArrayList<View>();
        final java.util.ArrayList<String> headingNames = new java.util.ArrayList<String>();
        final int[] activeTab = {0};
        final String[] query = {""};
        String lastCategory = null;
        for (int i = 0; i < Features.ALL.size(); i++) {
            Feature feature = Features.ALL.get(i);
            if (!feature.category.equals(lastCategory)) {
                TextView heading = Ui.text(this, feature.category, 13, Ui.ACCENT, true);
                heading.setPadding(Ui.dp(this, 2), lastCategory == null ? 0 : Ui.dp(this, 14),
                        0, Ui.dp(this, 8));
                content.addView(heading);
                headings.add(heading);
                headingNames.add(feature.category);
                lastCategory = feature.category;
            }
            View row = Panel.buildRow(this, feature, i + 1);
            rows.add(row);
            content.addView(row);
        }

        final Runnable refresh = new Runnable() {
            @Override public void run() {
                for (int i = 0; i < rows.size(); i++) {
                    Feature feature = Features.ALL.get(i);
                    boolean visible = inTab(feature, activeTab[0])
                            && (query[0].length() == 0
                            || feature.name.toLowerCase(java.util.Locale.ROOT).contains(query[0]));
                    rows.get(i).setVisibility(visible ? View.VISIBLE : View.GONE);
                }
                for (int i = 0; i < headings.size(); i++) {
                    String name = headingNames.get(i);
                    boolean visible = false;
                    for (Feature feature : Features.ALL) {
                        if (name.equals(feature.category) && inTab(feature, activeTab[0])
                                && (query[0].length() == 0
                                || feature.name.toLowerCase(java.util.Locale.ROOT).contains(query[0]))) {
                            visible = true;
                            break;
                        }
                    }
                    headings.get(i).setVisibility(visible ? View.VISIBLE : View.GONE);
                }
            }
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                query[0] = s.toString().trim().toLowerCase(java.util.Locale.ROOT);
                refresh.run();
            }
        });

        TextView hint = Ui.text(this, "点击带参数的功能可继续调整；设置会立即同步到 QQ。",
                11, Ui.TEXT_3, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 12), 0, 0);
        content.addView(hint);

        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return page;
    }

    private static boolean inTab(Feature feature, int tab) {
        if (tab == 0) return true;
        if (tab == 1) return "消息增强".equals(feature.category)
                || "语音与媒体".equals(feature.category);
        if (tab == 2) return "群聊与互动".equals(feature.category);
        if (tab == 3) return "联系人管理".equals(feature.category)
                || "界面精简".equals(feature.category)
                || "开发工具".equals(feature.category);
        return "隐私与限制".equals(feature.category);
    }

    /** 桌面图标入口只承担模块介绍；功能管理入口仍在 QQ 设置页。 */
    private View buildAboutPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        Ui.pad(content, this, 22, 42, 22, 30);

        ImageView logo = new ImageView(this);
        int logoRes = getResources().getIdentifier("proxy_icon", "drawable", getPackageName());
        if (logoRes != 0) logo.setImageResource(logoRes);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        content.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 88), Ui.dp(this, 88)));

        TextView name = Ui.text(this, "Proxy", 28, Ui.TEXT_1, true);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(-1, -2);
        nameLp.topMargin = Ui.dp(this, 18);
        content.addView(name, nameLp);

        String version = "1.11.10";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignored) {}
        TextView versionView = Ui.mono(this, "QQ 增强模块  ·  v" + version, 12, Ui.TEXT_3);
        versionView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams versionLp = new LinearLayout.LayoutParams(-1, -2);
        versionLp.topMargin = Ui.dp(this, 6);
        versionLp.bottomMargin = Ui.dp(this, 28);
        content.addView(versionView, versionLp);

        content.addView(aboutCard("关于 Proxy",
                "为 QQ 9.3.15 制作的界面与消息增强模块。功能设置直接嵌入 QQ 设置页，使用时无需在这个应用里重复配置。"));
        content.addView(aboutCard("如何使用",
                "在 FPA 中启用 Proxy 并勾选 QQ 作用域，重启 QQ 后进入：设置 → 账号与安全下方 → Proxy。"));
        content.addView(aboutCard("当前状态",
                "模块已安装。是否成功注入、各项功能是否开启，请以 QQ 设置页内的 Proxy 页面为准。"));

        TextView foot = Ui.mono(this, "PROXY / MADE FOR QQ", 10, Ui.TEXT_3);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(-1, -2);
        footLp.topMargin = Ui.dp(this, 20);
        content.addView(foot, footLp);

        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        return page;
    }

    private View aboutCard(String title, String body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 16, Ui.LINE_DIM, 1f, this));
        Ui.pad(card, this, 18, 17, 18, 17);
        TextView heading = Ui.text(this, title, 15, Ui.TEXT_1, true);
        card.addView(heading);
        TextView text = Ui.text(this, body, 13, Ui.TEXT_2, false);
        text.setLineSpacing(0, 1.25f);
        text.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 12);
        card.setLayoutParams(lp);
        return card;
    }
}
