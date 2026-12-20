package com.zero.qqmod;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * 主面板与参数弹窗。
 *
 * 不用 Dialog —— 直接把遮罩层加到宿主 Activity 的 DecorView 上，
 * 和设置页入口走同一套已验证可行的机制，避开 Dialog 在定制 ROM 上的兼容问题。
 */
public final class Panel {

    private static final float ELEVATION_PAGE_DP = 100f;
    private static final float ELEVATION_SHEET_DP = 500f;
    private static final float ELEVATION_DIALOG_DP = 800f;

    private static final String TAG_PANEL = "zero_panel_view";
    private static final String TAG_PARAM = "zero_param_view";
    private static final String TAG_FULLSCREEN = "zero_fullscreen_view";
    private static final String TAG_ASSIGN = "zero_assign_view";
    private static final String TAG_REPEAT_SETTINGS = "zero_repeat_settings";
    private static final String TAG_LOCAL_TEXT_EDITOR = "zero_local_text_editor";
    private static final String TAG_AUTO_FIRE = "zero_auto_fire_settings";
    private static final String TAG_AUTO_GROUP_CLOCK = "zero_auto_group_clock";
    private static final String TAG_CONFIRM_CLEAR = "zero_confirm_clear_menu";
    private static final String TAG_GROUP_SHORTCUT = "zero_group_shortcut";
    private static final String TAG_TRANSLATOR = "zero_translator_settings";
    private static final String TAG_DICE = "zero_dice_selector";
    private static final String TAG_BUBBLE_REDIRECT = "zero_bubble_redirect";
    private static final String TAG_BUBBLE_REDIRECT_INPUT = "zero_bubble_redirect_input";
    private static final String TAG_BUBBLE_FAVORITES = "zero_bubble_favorites";
    private static final String TAG_BUBBLE_FAVORITE_ADD = "zero_bubble_favorite_add";
    private static final String TAG_BUBBLE_FAVORITE_PREVIEW = "zero_bubble_favorite_preview";
    private static final String TAG_HOST_GALLERY = "zero_host_gallery";
    private static final String TAG_AUTO_PLAY_VIDEO = "zero_auto_play_video";
    private static final String TAG_TUWEN_ARK = "zero_tuwen_ark";
    private static final String TAG_TUWEN_APP_ID = "zero_tuwen_app_id";
    private static final String TAG_QUOTE_CARD = "zero_quote_card";
    private static final String TAG_ARK_BUILDER = "zero_ark_builder";
    private static final String TAG_CARD_PARSER = "zero_card_parser";
    private static final String TAG_ARK_TEMPLATES = "zero_ark_templates";
    private static final String TAG_ARK_PREVIEW = "zero_ark_preview";
    private static final String TAG_ARK_ADD = "zero_ark_add";
    private static final String TAG_ARK_BUSINESS = "zero_ark_business";
    private static final String TAG_JSON_SENDER = "zero_json_sender";
    private static final String TAG_PB_BUILDER = "zero_pb_builder";
    private static final String TAG_PB_SENDER = "zero_pb_sender";
    private static java.lang.ref.WeakReference<TextView> enabledSummary =
            new java.lang.ref.WeakReference<TextView>(null);

    private static final String[][] TUWEN_APP_IDS = {
            {"普通发送", "100446242"}, {"群作业", "101846357"},
            {"王者荣耀世界", "1112067243"}, {"一起听歌", "101831532"},
            {"QQ音乐", "100497308"}, {"QQ音视频", "101900283"},
            {"哔哩哔哩未验证", "100951776"}, {"万象棋局", "1111527373"},
            {"91com.tencent.xsj.publish", "100446242"}, {"QQ", "35055"},
            {"王者荣耀", "1104466820"}, {"合金街机", "1107922114"},
            {"视频卡", "1105198412"}, {"群公告", "1101236949"},
            {"无tag", "1106320564"}, {"龙息", "1112362048"},
            {"微信", "1103188687"}, {"原神", "1110976923"},
            {"英雄联盟", "1106040804"}, {"同义", "1112331916"},
            {"这啥", "1105602870"}, {"测试", "102799100"},
            {"应用 A", "102632510"}, {"应用 B", "102815789"},
            {"假作业", "1112408473"}, {"腾讯", "1106096458"},
            {"你画我猜", "100877366"}, {"新壳速购", "1104671433"},
            {"黑域之壳", "102798161"}, {"嘿在", "102456219"},
            {"歪壳", "1106132634"}, {"白壳", "102603043"},
            {"罚壳", "102802758"}, {"浅夏", "102817275"},
            {"酷安", "100336226"}, {"腾讯闪电鹅加速体验版", "101579489"},
            {"腾讯追梦计划", "101584694"}, {"粉壳", "102660117"},
            {"地牢实验室", "101628809"}, {"群精华消息", "101890901"},
            {"嘿壳", "102567675"}, {"萨斯给", "100951779"},
            {"亲密关系", "101579449"}, {"m", "101516811"},
            {"mt管理器", "101492915"}, {"熊出没之机甲熊大", "1105469128"},
            {"群主一定是人机", "1112384067"}, {"QQ机器人", "101979740"},
            {"国家反诈中心", "101934507"}, {"大奉打更人", "1112291235"},
            {"小屁孩高清壁纸", "100911789"}, {"总裁别耍", "100978568"},
            {"豪门钱妻", "100978569"}, {"当文人雍正", "100955522"},
            {"红包", "101530391"}, {"前夫", "100961901"},
            {"腾讯充值网站", "101502376"}, {"91yue", "101509231"},
            {"不知名", "1106576735"}, {"情侣空间", "101579449"},
            {"机器人企业", "102855472"}, {"QQ空间", "1103584836"},
            {"QQ空间2.0", "100422659"}, {"装扮", "102861393"},
            {"脑壳", "102016562"}, {"嘿壳欢乐斗腾讯", "102849408"},
            {"嘿壳mod的appid", "1112460946"}, {"情侣空间", "360"},
            {"九州缥缈录", "101515734"}, {"拼多多", "1104790111"}
    };

    public interface RandomFaceChoice { void choose(int index); }

    /** 发言记录生成后的 Zero 风格预览、保存与分享。 */
    public static void showQuoteCard(final Activity a, final android.graphics.Bitmap bitmap) {
        if (a == null || a.isFinishing() || bitmap == null) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_QUOTE_CARD);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_QUOTE_CARD);
        overlay.setBackgroundColor(0xD0000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 14, 12, 14, 14);
        card.setClickable(true);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "发言记录", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38)));
        card.addView(head);
        android.widget.ImageView preview = new android.widget.ImageView(a);
        preview.setImageBitmap(bitmap);
        preview.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        preview.setBackground(Ui.round(Ui.BG_DEEP, 12, Ui.LINE_DIM, 1f, a));
        LinearLayout.LayoutParams imageLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 190));
        imageLp.topMargin = Ui.dp(a, 8);
        card.addView(preview, imageLp);
        LinearLayout actions = new LinearLayout(a);
        actions.setGravity(Gravity.CENTER);
        TextView save = localTextAction(a, "保存图片", false);
        TextView share = localTextAction(a, "分享图片", true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                android.net.Uri uri = saveQuoteBitmap(a, bitmap);
                android.widget.Toast.makeText(a, uri == null ? "保存失败" : "已保存到相册",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (shareQuoteToQq(a, bitmap)) removeOverlay(decor, overlay);
                else android.widget.Toast.makeText(a, "打开 QQ 分享失败",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        actions.addView(save, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        LinearLayout.LayoutParams shareLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f);
        shareLp.leftMargin = Ui.dp(a, 9);
        actions.addView(share, shareLp);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
        actionsLp.topMargin = Ui.dp(a, 10);
        card.addView(actions, actionsLp);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 356), -2);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    /** Gilbert Curve 解混淆结果预览与本地保存。 */
    public static void showDeobfuscatedImage(final Activity a, final android.graphics.Bitmap bitmap) {
        if (a == null || a.isFinishing() || bitmap == null) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag("zero_deobfuscated_image"); overlay.setBackgroundColor(0xD0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a)); Ui.pad(card,a,14,12,14,14);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a,"解混淆结果",17,Ui.TEXT_1,true),new LinearLayout.LayoutParams(0,-2,1f));
        TextView close=Ui.text(a,"×",22,Ui.TEXT_2,false);close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});
        head.addView(close,new LinearLayout.LayoutParams(Ui.dp(a,38),Ui.dp(a,38)));card.addView(head);
        ImageView image=new ImageView(a);image.setImageBitmap(bitmap);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setBackground(Ui.round(Ui.BG_DEEP,12,Ui.LINE_DIM,1f,a));
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,Ui.dp(a,430));ip.topMargin=Ui.dp(a,8);card.addView(image,ip);
        TextView save=localTextAction(a,"保存到相册",true);save.setGravity(Gravity.CENTER);
        save.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){
            android.net.Uri uri=saveBitmap(a,bitmap,"Zero_解混淆_"+System.currentTimeMillis()+".jpg","image/jpeg",false);
            android.widget.Toast.makeText(a,uri==null?"保存失败":"已保存到相册",android.widget.Toast.LENGTH_SHORT).show();
        }});LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,Ui.dp(a,44));sp.topMargin=Ui.dp(a,10);card.addView(save,sp);
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(Math.min(Ui.dp(a,370),a.getResources().getDisplayMetrics().widthPixels-Ui.dp(a,24)),
                Math.min(Ui.dp(a,570),a.getResources().getDisplayMetrics().heightPixels-Ui.dp(a,96)));cp.gravity=Gravity.CENTER;overlay.addView(card,cp);
        overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});
        decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));registerGestureBack(a,overlay);raiseOverlay(overlay,a,ELEVATION_DIALOG_DP);
    }

    private static android.net.Uri saveBitmap(Activity a, android.graphics.Bitmap bitmap, String name,
                                               String mime, boolean png) {
        try { android.content.ContentValues values=new android.content.ContentValues();
            values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,name);
            values.put(android.provider.MediaStore.Images.Media.MIME_TYPE,mime);
            if(android.os.Build.VERSION.SDK_INT>=29)values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,android.os.Environment.DIRECTORY_PICTURES+"/Zero");
            android.net.Uri uri=a.getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
            if(uri==null)return null;java.io.OutputStream out=a.getContentResolver().openOutputStream(uri);if(out==null)return null;
            bitmap.compress(png?android.graphics.Bitmap.CompressFormat.PNG:android.graphics.Bitmap.CompressFormat.JPEG,png?100:95,out);out.close();return uri;
        }catch(Throwable t){return null;}
    }

    private static android.net.Uri saveQuoteBitmap(Activity a, android.graphics.Bitmap bitmap) {
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            String name = "Zero_发言记录_" + System.currentTimeMillis() + ".png";
            values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (android.os.Build.VERSION.SDK_INT >= 29)
                values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_PICTURES + "/Zero");
            android.net.Uri uri = a.getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return null;
            java.io.OutputStream out = a.getContentResolver().openOutputStream(uri);
            if (out == null) return null;
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            return uri;
        } catch (Throwable t) { return null; }
    }

    /** 使用 QQ 9.3.15 自己的图片转发入口，只显示 QQ 好友与群选择页。 */
    private static boolean shareQuoteToQq(Activity a, android.graphics.Bitmap bitmap) {
        try {
            java.io.File dir = new java.io.File(a.getCacheDir(), "zero_quote");
            if (!dir.exists() && !dir.mkdirs()) return false;
            java.io.File image = new java.io.File(dir,
                    "Zero_发言记录_" + System.currentTimeMillis() + ".png");
            java.io.FileOutputStream out = new java.io.FileOutputStream(image);
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            out.flush(); out.close();
            String path = image.getAbsolutePath();
            android.content.Intent intent = new android.content.Intent();
            intent.putExtra("forward_type", 1);
            intent.putExtra("forward_filepath", path);
            intent.putExtra("forward_thumb", path);
            intent.putExtra("forward_urldrawable_big_url", path);
            intent.putExtra("forward_extra", path);
            intent.putExtra("key_help_forward_pic", true);
            ClassLoader cl = a.getClassLoader();
            Class<?> option = cl.loadClass("com.tencent.mobileqq.forward.ForwardBaseOption");
            java.lang.reflect.Method start = option.getMethod("startForwardActivityForResult",
                    Activity.class, android.content.Intent.class, int.class);
            start.invoke(null, a, intent, 21);
            return true;
        } catch (Throwable t) {
            Hooks.dbg("发言记录打开 QQ 分享失败: " + t);
            return false;
        }
    }

    /** 骰子、猜拳、投篮共用的 Zero UI 结果选择框。 */
    public static void showRandomFaceSelector(final Activity a, String title,
                                              final String[] choices,
                                              final RandomFaceChoice callback) {
        if (a == null || a.isFinishing() || choices == null || choices.length == 0) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_DICE);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_DICE);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 15, 18, 17);
        card.setClickable(true);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, title, 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        card.addView(head);
        TextView sub = Ui.text(a, "选择本次发送的结果", 11, Ui.TEXT_3, false);
        sub.setPadding(0, 0, 0, Ui.dp(a, 9));
        card.addView(sub);

        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int start = 0; start < choices.length; start += 2) {
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 2; col++) {
                final int index = start + col;
                if (index >= choices.length) {
                    line.addView(new View(a), new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f));
                    continue;
                }
                TextView item = Ui.text(a, choices[index], 13,
                        index == 0 ? Ui.ACCENT : Ui.TEXT_1, true);
                item.setGravity(Gravity.CENTER);
                item.setBackground(Ui.round(index == 0 ? Ui.ACCENT_SOFT : Ui.BG_DEEP,
                        10, index == 0 ? Ui.ACCENT : Ui.LINE_DIM, 1f, a));
                item.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        removeOverlay(decor, overlay);
                        if (callback != null) callback.choose(index);
                    }
                });
                LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                        0, Ui.dp(a, 42), 1f);
                if (col > 0) itemLp.leftMargin = Ui.dp(a, 8);
                line.addView(item, itemLp);
            }
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 42));
            if (start > 0) lineLp.topMargin = Ui.dp(a, 8);
            grid.addView(line, lineLp);
        }
        card.addView(grid);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 330), -2);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }
    private static final java.util.WeakHashMap<View, Object> backCallbacks =
            new java.util.WeakHashMap<View, Object>();
    private static final java.util.WeakHashMap<View, Activity> backActivities =
            new java.util.WeakHashMap<View, Activity>();
    private static java.lang.ref.WeakReference<AssignSwipeLayout> openAssignSwipe =
            new java.lang.ref.WeakReference<AssignSwipeLayout>(null);

    /**
     * 在 QQ 当前 Activity 内显示全尺寸设置页。它不启动外部 Activity，
     * 因此不会触发系统的“即将离开 QQ”确认。
     */
    public static void showFullScreen(final Activity a) {
        Cfg.init(a);
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_FULLSCREEN) != null) return;
        final android.view.Window window = a.getWindow();
        final int oldStatusColor = window.getStatusBarColor();
        final int oldNavigationColor = window.getNavigationBarColor();
        final int oldSystemUi = decor.getSystemUiVisibility();
        window.setStatusBarColor(Ui.BG_DEEP);
        window.setNavigationBarColor(Ui.BG_DEEP);
        boolean lightTheme="1".equals(Cfg.value("ui_light_theme","0"));
        decor.setSystemUiVisibility(lightTheme
                ? oldSystemUi|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                : oldSystemUi&~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR&~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        final LinearLayout page = new CloseSwipeLinearLayout(a);
        page.setTag(TAG_FULLSCREEN);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Ui.BG);
        page.setClickable(true);
        page.setFocusableInTouchMode(true);

        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(bar, a, 8, 4, 16, 4);

        TextView back = Ui.text(a, "‹", 36, Ui.TEXT_1, false);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("返回");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                closeFullScreen(window, decor, page, oldStatusColor,
                        oldNavigationColor, oldSystemUi);
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));

        TextView title = Ui.text(a, "Proxy", 19, Ui.TEXT_1, true);
        title.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(title, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        final ThemeModeView theme=new ThemeModeView(a,"1".equals(Cfg.value("ui_light_theme","0")));
        theme.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){boolean light=!"1".equals(Cfg.value("ui_light_theme","0"));Cfg.setValue("ui_light_theme",light?"1":"0");Ui.applyTheme(light);closeFullScreen(window,decor,page,oldStatusColor,oldNavigationColor,oldSystemUi);decor.post(new Runnable(){@Override public void run(){showFullScreen(a);}});}});
        bar.addView(theme,new LinearLayout.LayoutParams(Ui.dp(a,48),Ui.dp(a,48)));
        page.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 56)));

        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(content, a, 16, 12, 16, 28);

        LinearLayout intro = new LinearLayout(a);
        intro.setGravity(Gravity.CENTER_VERTICAL);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setBackground(Ui.interactive(Ui.SURFACE, 18, Ui.LINE, a));
        Ui.pad(intro, a, 17, 17, 17, 17);
        LinearLayout introTop = new LinearLayout(a);
        introTop.setGravity(Gravity.CENTER_VERTICAL);
        introTop.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout introText = new LinearLayout(a);
        introText.setOrientation(LinearLayout.VERTICAL);
        TextView brand = Ui.text(a, "Proxy", 22, Ui.TEXT_1, true);
        introText.addView(brand);
        TextView summary = Ui.text(a, "已启用 " + Cfg.enabledCount() + " 项",
                12, Ui.TEXT_3, false);
        enabledSummary = new java.lang.ref.WeakReference<TextView>(summary);
        summary.setPadding(0, Ui.dp(a, 5), 0, 0);
        introText.addView(summary);
        introTop.addView(introText, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        introTop.addView(buildMenuMaster(a, "悬浮球", Cfg.ballEnabled(), true));
        introTop.addView(buildMenuMaster(a, "泡泡", Cfg.bubbleEnabled(), false));
        intro.addView(introTop);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        introLp.bottomMargin = Ui.dp(a, 20);
        content.addView(intro, introLp);

        final android.widget.EditText search = new android.widget.EditText(a);
        search.setSingleLine(true);
        search.setHint("⌕  搜索功能");
        search.setTextColor(Ui.TEXT_1);
        search.setHintTextColor(Ui.TEXT_3);
        search.setTextSize(13);
        search.setBackground(Ui.interactive(Ui.SURFACE_2, 15, Ui.LINE, a));
        search.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 14), 0);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 48));
        searchLp.bottomMargin = Ui.dp(a, 20);
        content.addView(search, searchLp);

        final java.util.ArrayList<View> featureRows = new java.util.ArrayList<View>();
        final java.util.ArrayList<View> categoryRows = new java.util.ArrayList<View>();
        final java.util.ArrayList<String> categoryNames = new java.util.ArrayList<String>();
        final int[] activeTab = {0};
        final String[] queryText = {""};
        String lastCategory = null;
        for (int i = 0; i < Features.ALL.size(); i++) {
            Feature feature = Features.ALL.get(i);
            if (!feature.category.equals(lastCategory)) {
                TextView category = Ui.text(a, "◆  " + feature.category, 13,
                        categoryAccent(feature.category), true);
                category.setPadding(Ui.dp(a, 2), i == 0 ? 0 : Ui.dp(a, 15),
                        0, Ui.dp(a, 9));
                content.addView(category);
                categoryRows.add(category);
                categoryNames.add(feature.category);
                lastCategory = feature.category;
            }
            View row = buildRow(a, feature, i + 1);
            featureRows.add(row);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = Ui.dp(a, 8);
            content.addView(row, rowLp);
        }
        final Runnable refreshVisible = new Runnable(){@Override public void run(){
            for(int i=0;i<featureRows.size();i++){Feature f=Features.ALL.get(i);boolean match=(queryText[0].length()==0||f.name.toLowerCase(java.util.Locale.ROOT).contains(queryText[0]))&&featureInTab(f,activeTab[0]);featureRows.get(i).setVisibility(match?View.VISIBLE:View.GONE);}
            for(int c=0;c<categoryRows.size();c++){boolean visible=false;String category=categoryNames.get(c);for(Feature f:Features.ALL)if(category.equals(f.category)&&featureInTab(f,activeTab[0])&&(queryText[0].length()==0||f.name.toLowerCase(java.util.Locale.ROOT).contains(queryText[0]))){visible=true;break;}categoryRows.get(c).setVisibility(visible?View.VISIBLE:View.GONE);}
        }};
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a2) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable editable) {
                queryText[0]=editable.toString().trim().toLowerCase(java.util.Locale.ROOT);refreshVisible.run();
            }
        });
        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        page.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, android.view.KeyEvent event) {
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                        && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                    closeFullScreen(window, decor, page, oldStatusColor,
                            oldNavigationColor, oldSystemUi);
                    return true;
                }
                return false;
            }
        });
        decor.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // DecorView 采用沉浸式布局，覆盖层会延伸到系统栏下方。根据真实 Insets
        // 给页面留出安全区，适配刘海、挖孔和不同高度的导航栏。
        page.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(
                    View v, android.view.WindowInsets insets) {
                v.setPadding(0, insets.getSystemWindowInsetTop(), 0,
                        insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        page.requestApplyInsets();
        page.bringToFront();
        raiseOverlay(page, a, ELEVATION_PAGE_DP);
        page.requestFocus();
        registerGestureBack(a, page);
    }

    private static void closeFullScreen(android.view.Window window, ViewGroup decor, View page,
                                        int statusColor, int navigationColor, int systemUi) {
        removeOverlay(decor, page);
        window.setStatusBarColor(statusColor);
        window.setNavigationBarColor(navigationColor);
        decor.setSystemUiVisibility(systemUi);
    }

    public static void showMain(final Activity a) {
        Cfg.init(a);
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_PANEL) != null) return;

        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_PANEL);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 14, 14, 14, 12);
        card.setClickable(true);

        // 标题行
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView brand = Ui.mono(a, "ZERO", 18, Ui.TEXT_1);
        brand.setLetterSpacing(0.18f);
        head.addView(brand);

        TextView count = Ui.mono(a, "入板 " + Cfg.pinnedCount() + " · 已开 " + Cfg.enabledCount(),
                10, Ui.TEXT_3);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        countLp.leftMargin = Ui.dp(a, 10);
        head.addView(count, countLp);

        TextView close = Ui.text(a, "×", 20, Ui.TEXT_2, false);
        close.setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 4), Ui.dp(a, 2));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeOverlay(decor, overlay);
            }
        });
        head.addView(close);

        card.addView(head, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        View divider = new View(a);
        divider.setBackgroundColor(Ui.LINE_DIM);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 1));
        divLp.topMargin = Ui.dp(a, 10);
        divLp.bottomMargin = Ui.dp(a, 8);
        card.addView(divider, divLp);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);

        for (int i = 0; i < Features.ALL.size(); i++) {
            list.addView(buildRow(a, Features.ALL.get(i), i + 1));
        }

        int maxH = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.66f);
        card.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, maxH));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.BOTTOM;
        cardLp.leftMargin = Ui.dp(a, 8);
        cardLp.rightMargin = Ui.dp(a, 8);
        cardLp.bottomMargin = Ui.dp(a, 8);
        overlay.addView(card, cardLp);

        // 点遮罩空白处关闭
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeOverlay(decor, overlay);
            }
        });

        decor.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        overlay.bringToFront();
        raiseOverlay(overlay, a, ELEVATION_SHEET_DP);
        registerGestureBack(a, overlay);
    }

    private static void removeOverlay(ViewGroup decor, View overlay) {
        unregisterGestureBack(overlay);
        try {
            decor.removeView(overlay);
        } catch (Throwable ignored) {
        }
    }

    private static void raiseOverlay(View view, Context context, float elevationDp) {
        view.bringToFront();
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            view.setElevation(Ui.dp(context, elevationDp));
            view.setTranslationZ(Ui.dp(context, 1));
        }
        view.requestFocus();
        view.setAlpha(0f);
        view.setTranslationY(Ui.dp(context, 12));
        view.animate().alpha(1f).translationY(0f).setDuration(210)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    private static void registerGestureBack(final Activity activity, final View overlay) {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        final String tag = String.valueOf(overlay.getTag());
        try {
            android.window.OnBackInvokedCallback callback =
                    new android.window.OnBackInvokedCallback() {
                @Override public void onBackInvoked() {
                    Hooks.dbg("手势返回命中: tag=" + tag);
                    try {
                        // 多层弹窗时始终关闭最上层，不能由较早注册的回调越级
                        // 删除底层页面。
                        closeTopOverlay(activity);
                    } catch (Throwable t) {
                        Hooks.dbg("手势返回关闭失败: " + t);
                    }
                }
            };
            activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback);
            backCallbacks.put(overlay, callback);
            backActivities.put(overlay, activity);
            Hooks.dbg("手势返回已注册: tag=" + tag + ", activity="
                    + activity.getClass().getName());
        } catch (Throwable t) {
            Hooks.dbg("手势返回注册失败: tag=" + tag + " -> " + t);
        }
    }

    private static void unregisterGestureBack(View overlay) {
        if (android.os.Build.VERSION.SDK_INT < 33 || overlay == null) return;
        try {
            Object callback = backCallbacks.remove(overlay);
            Activity activity = backActivities.remove(overlay);
            if (callback instanceof android.window.OnBackInvokedCallback && activity != null) {
                activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                        (android.window.OnBackInvokedCallback) callback);
            }
        } catch (Throwable ignored) { }
    }

    private static void hideKeyboard(Activity activity) {
        try {
            View focus = activity.getCurrentFocus();
            if (focus != null) {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager) activity.getSystemService(
                                Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
                focus.clearFocus();
            }
        } catch (Throwable ignored) { }
    }

    /** 系统返回键调用：只关闭当前最上层 Zero 页面，未命中时交还 QQ。 */
    public static boolean closeTopOverlay(Activity activity) {
        if (activity == null) return false;
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        String[] tags = {TAG_PB_SENDER, TAG_PB_BUILDER, TAG_JSON_SENDER, TAG_AUTO_GROUP_CLOCK, TAG_TUWEN_APP_ID, TAG_TUWEN_ARK, TAG_AUTO_PLAY_VIDEO, TAG_ARK_PREVIEW, TAG_ARK_TEMPLATES, TAG_CARD_PARSER, TAG_ARK_BUILDER, TAG_AUTO_FIRE, TAG_REPEAT_SETTINGS, TAG_LOCAL_TEXT_EDITOR,
                TAG_PARAM, TAG_ASSIGN, TAG_PANEL, TAG_FULLSCREEN};
        for (String tag : tags) {
            View view = decor.findViewWithTag(tag);
            if (view == null) continue;
            unregisterGestureBack(view);
            decor.removeView(view);
            // 全屏页面改过系统栏样式；返回 QQ 时使用当前主题常见的浅色系统栏。
            if (TAG_FULLSCREEN.equals(tag)) {
                decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                        | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
            return true;
        }
        return false;
    }

    static boolean hasOverlay(Activity activity) {
        if (activity == null || activity.getWindow() == null) return false;
        View decor = activity.getWindow().getDecorView();
        if (!(decor instanceof ViewGroup)) return false;
        String[] tags = {TAG_PB_SENDER, TAG_PB_BUILDER, TAG_JSON_SENDER, TAG_AUTO_GROUP_CLOCK, TAG_TUWEN_APP_ID, TAG_TUWEN_ARK, TAG_AUTO_PLAY_VIDEO, TAG_ARK_PREVIEW, TAG_ARK_TEMPLATES, TAG_CARD_PARSER, TAG_ARK_BUILDER, TAG_AUTO_FIRE, TAG_REPEAT_SETTINGS, TAG_LOCAL_TEXT_EDITOR,
                TAG_PARAM, TAG_ASSIGN, TAG_PANEL, TAG_FULLSCREEN};
        for (String tag : tags) if (decor.findViewWithTag(tag) != null) return true;
        return false;
    }

    private static View buildMenuMaster(final Activity a, String label,
                                        boolean checked, final boolean ball) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        TextView text = Ui.text(a, label, 10, Ui.TEXT_3, false);
        text.setGravity(Gravity.CENTER);
        box.addView(text);
        final ToggleView toggle = new ToggleView(a);
        toggle.setOn(checked);
        toggle.setOnChange(new ToggleView.OnChange() {
            @Override public void onChange(boolean on) {
                if (ball) {
                    Cfg.setBallEnabled(on);
                    if (on) BallView.attach(a); else BallView.detach();
                } else {
                    Cfg.setBubbleEnabled(on);
                }
            }
        });
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(
                Ui.dp(a, 38), Ui.dp(a, 22));
        toggleLp.topMargin = Ui.dp(a, 5);
        box.addView(toggle, toggleLp);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                Ui.dp(a, 58), LinearLayout.LayoutParams.WRAP_CONTENT);
        boxLp.leftMargin = Ui.dp(a, 5);
        box.setLayoutParams(boxLp);
        return box;
    }

    static View buildRow(final Activity a, final Feature f, int index) {
        final AssignSwipeLayout[] holder = new AssignSwipeLayout[1];
        TextView arrow = Ui.text(a, "›", 23, Ui.TEXT_2, false);
        arrow.setGravity(Gravity.CENTER);
        arrow.setContentDescription("展开菜单分配");
        View front = buildCoreRow(a, f, index, arrow);
        AssignSwipeLayout wrapper = buildAssignSwipeRow(a, f, front);
        holder[0] = wrapper;
        arrow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].toggle();
            }
        });
        return wrapper;
    }

    private static int categoryAccent(String category){
        if("消息增强".equals(category))return Ui.ACCENT;
        if("语音与媒体".equals(category))return 0xFF8A82D2;
        if("群聊与互动".equals(category))return 0xFF58A99A;
        if("联系人管理".equals(category))return 0xFFCC8B72;
        if("界面精简".equals(category))return 0xFF65A2BD;
        if("开发工具".equals(category))return 0xFFA58AC7;
        return 0xFFB17D91;
    }
    private static boolean featureInTab(Feature f,int tab){
        if(tab==0)return true;
        if(tab==1)return "消息增强".equals(f.category)||"语音与媒体".equals(f.category);
        if(tab==2)return "群聊与互动".equals(f.category);
        if(tab==3)return "联系人管理".equals(f.category)||"界面精简".equals(f.category)||"开发工具".equals(f.category);
        return "隐私与限制".equals(f.category);
    }
    private static int categorySoft(String category){return (categoryAccent(category)&0x00FFFFFF)|0x18000000;}
    private static String featureGlyph(Feature f){
        String c=f.category;
        if("消息增强".equals(c))return "✦";
        if("语音与媒体".equals(c))return "◉";
        if("群聊与互动".equals(c))return "◆";
        if("隐私与限制".equals(c))return "◇";
        if("开发工具".equals(c))return "</>";
        return "●";
    }

    private static View buildCoreRow(final Activity a, final Feature f, int index) {
        return buildCoreRow(a, f, index, null);
    }

    private static View buildCoreRow(final Activity a, final Feature f, int index,
                                     View trailingAction) {
        final boolean compact = trailingAction != null;
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(row, a, compact ? 8 : 11, compact ? 9 : 11,
                compact ? 7 : 11, compact ? 9 : 11);
        row.setBackground(Ui.interactive(Ui.SURFACE, 14, Ui.LINE_DIM, a));
        Ui.pressMotion(row);
        row.setClickable(true);
        row.setMinimumHeight(Ui.dp(a, 64));

        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView idx = Ui.mono(a, featureGlyph(f), compact ? 13 : 15,
                categoryAccent(f.category));
        idx.setGravity(Gravity.CENTER);
        idx.setBackground(Ui.round(categorySoft(f.category), 11, 0, 0, a));
        row.addView(idx,new LinearLayout.LayoutParams(Ui.dp(a,compact ? 32 : 38),
                Ui.dp(a,compact ? 32 : 38)));

        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        bodyLp.leftMargin = Ui.dp(a, compact ? 7 : 10);
        bodyLp.rightMargin = Ui.dp(a, compact ? 3 : 8);

        body.addView(Ui.text(a, f.name, compact ? 12.5f : 14, Ui.TEXT_1, true));

        if (f.desc != null && f.desc.contains("需重启QQ")) {
            TextView desc = Ui.text(a, "需重启QQ", 11.5f, Ui.TEXT_2, false);
            desc.setPadding(0, Ui.dp(a, 2), 0, 0);
            body.addView(desc);
        }
        row.addView(body, bodyLp);

        // 群快捷栏是点击执行的工具，不是常驻 Hook，因此不显示
        // 一个无作用的功能开关。
        if (!"group_shortcut".equals(f.id) && !"ark_builder".equals(f.id) && !"pb_builder".equals(f.id) && !"compat_center".equals(f.id)
                && !"tuwen_ark".equals(f.id)
                && !"auto_play_video".equals(f.id)) {
            LinearLayout.LayoutParams togLp = new LinearLayout.LayoutParams(
                    Ui.dp(a, compact ? 34 : 40), Ui.dp(a, compact ? 20 : 23));
            togLp.leftMargin = Ui.dp(a, compact ? 2 : 6);
            final ToggleView tog = new ToggleView(a);
            tog.setOn(Cfg.on(f.id));
            tog.setOnChange(new ToggleView.OnChange() {
                @Override
                public void onChange(boolean on) {
                    Cfg.setOn(f.id, on);
                    TextView summary = enabledSummary.get();
                    if (summary != null) summary.setText("已启用 " + Cfg.enabledCount() + " 项");
                }
            });
            row.addView(tog, togLp);
        }
        if (trailingAction != null) {
            LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                    Ui.dp(a, compact ? 27 : 34), Ui.dp(a, compact ? 27 : 34));
            actionLp.leftMargin = Ui.dp(a, compact ? 2 : 5);
            row.addView(trailingAction, actionLp);
        }

        if ("repeat".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showRepeatSettings(a);
                }
            });
        } else if ("image_controller".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showImageControllerSettings(a); }
            });
        } else if ("auto_fire".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showAutoFireSettings(a); }
            });
        } else if ("auto_group_clock".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showAutoGroupClockSettings(a); }
            });
        } else if ("group_shortcut".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showGroupShortcut(a, ""); }
            });
        } else if ("ark_builder".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showArkBuilder(a);
                }
            });
        } else if ("pb_builder".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){showPbBuilder(a);}});
        } else if ("compat_center".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){showCompatibility(a);}});
        } else if ("tuwen_ark".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.widget.Toast.makeText(a, "仅可在聊天页内通过泡泡或悬浮菜单使用",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        } else if ("auto_play_video".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.widget.Toast.makeText(a, "请在聊天页通过泡泡或悬浮菜单使用",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        } else if ("translator".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showTranslatorSettings(a); }
            });
        } else if ("bubble_redirect".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showBubbleRedirectSettings(a); }
            });
        } else if ("friend_multi_delete".equals(f.id)) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showFriendManager(a); }
            });
        } else if (f.hasParam()) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showParams(a, f);
                }
            });
        }
        return row;
    }

    private static void showCompatibility(final Activity a){
        final ViewGroup decor=(ViewGroup)a.getWindow().getDecorView();
        final FrameLayout overlay=new FrameLayout(a);overlay.setBackgroundColor(0xD0000000);overlay.setClickable(true);
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setClickable(true);card.setBackground(Ui.round(Ui.SURFACE,18,Ui.LINE,1f,a));Ui.pad(card,a,16,14,16,15);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);head.addView(Ui.text(a,"兼容性与安全",17,Ui.TEXT_1,true),new LinearLayout.LayoutParams(0,Ui.dp(a,38),1f));TextView close=Ui.text(a,"×",22,Ui.TEXT_2,false);close.setGravity(Gravity.CENTER);close.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});head.addView(close,new LinearLayout.LayoutParams(Ui.dp(a,38),Ui.dp(a,38)));card.addView(head);
        final boolean safeNow=Compatibility.safeRequestedOrActive();
        TextView version=Ui.text(a,"当前环境\n"+Compatibility.fingerprint(a)+"\n运行模式："+(safeNow?"安全模式":"普通模式")+"\n完整支持：QQ 9.3.15；其他版本为实验性兼容",12,Ui.TEXT_2,false);version.setBackground(Ui.round(Ui.SURFACE_2,12,Ui.LINE_DIM,1f,a));Ui.pad(version,a,12,10,12,10);card.addView(version);
        TextView report=Ui.mono(a,Compatibility.report(),10.5f,Ui.TEXT_1);report.setTextIsSelectable(true);report.setGravity(Gravity.TOP|Gravity.LEFT);report.setBackground(Ui.round(Ui.BG_DEEP,12,Ui.LINE_DIM,1f,a));Ui.pad(report,a,11,10,11,10);ScrollView scroll=new ScrollView(a);scroll.addView(report);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,Ui.dp(a,300));rp.topMargin=Ui.dp(a,9);card.addView(scroll,rp);
        TextView safe=localTextAction(a,safeNow?"退出安全模式":"下次启动使用安全模式",false);safe.setGravity(Gravity.CENTER);safe.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){if(safeNow){Compatibility.exitSafeMode();android.widget.Toast.makeText(a,"已退出安全模式，请完整重启 QQ 恢复功能 Hook",android.widget.Toast.LENGTH_LONG).show();}else{Compatibility.requestSafeMode();android.widget.Toast.makeText(a,"已设置。下次启动 QQ 将跳过功能 Hook，设置入口仍可使用",android.widget.Toast.LENGTH_LONG).show();}}});LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,Ui.dp(a,43));sp.topMargin=Ui.dp(a,9);card.addView(safe,sp);
        TextView scan=localTextAction(a,"重新检测兼容方法",true);scan.setGravity(Gravity.CENTER);scan.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){Compatibility.requestRescan();android.widget.Toast.makeText(a,"已清除旧兼容记录，请重启 QQ 开始检测",android.widget.Toast.LENGTH_LONG).show();}});LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,Ui.dp(a,43));cp.topMargin=Ui.dp(a,8);card.addView(scan,cp);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Ui.dp(a,350),-2);lp.gravity=Gravity.CENTER;overlay.addView(card,lp);overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));registerGestureBack(a,overlay);raiseOverlay(overlay,a,ELEVATION_DIALOG_DP+80f);
    }

    private static void showFriendManager(final Activity a) {
        final ViewGroup decor=(ViewGroup)a.getWindow().getDecorView();
        View menu=decor.findViewWithTag(TAG_PANEL);if(menu!=null)removeOverlay(decor,menu);
        final FrameLayout overlay=new FrameLayout(a);
        overlay.setBackgroundColor(0xF0000000);overlay.setClickable(true);
        final LinearLayout page=new LinearLayout(a);page.setOrientation(LinearLayout.VERTICAL);page.setClickable(true);
        page.setBackgroundColor(Ui.BG);int status=0;int statusId=a.getResources().getIdentifier("status_bar_height","dimen","android");if(statusId>0)status=a.getResources().getDimensionPixelSize(statusId);page.setPadding(Ui.dp(a,16),status+Ui.dp(a,8),Ui.dp(a,16),Ui.dp(a,16));
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);
        TextView back=Ui.text(a,"‹",34,Ui.TEXT_1,false);back.setGravity(Gravity.CENTER);back.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});
        head.addView(back,new LinearLayout.LayoutParams(Ui.dp(a,44),Ui.dp(a,48)));head.addView(Ui.text(a,"好友多选删除",18,Ui.TEXT_1,true),new LinearLayout.LayoutParams(0,-2,1f));
        final TextView all=localTextAction(a,"全选",false);head.addView(all,new LinearLayout.LayoutParams(Ui.dp(a,64),Ui.dp(a,36)));page.addView(head);
        final TextView sort=localTextAction(a,"排序：原顺序  ›",false);sort.setGravity(Gravity.CENTER_VERTICAL);LinearLayout.LayoutParams sortLp=new LinearLayout.LayoutParams(-1,Ui.dp(a,38));sortLp.bottomMargin=Ui.dp(a,8);page.addView(sort,sortLp);
        final EditText search=new EditText(a);search.setSingleLine(true);search.setHint("搜索 QQ、昵称或备注");search.setTextColor(Ui.TEXT_1);search.setHintTextColor(Ui.TEXT_3);search.setBackground(Ui.round(Ui.SURFACE,12,Ui.LINE_DIM,1f,a));Ui.pad(search,a,12,0,12,0);
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,Ui.dp(a,44));slp.bottomMargin=Ui.dp(a,9);page.addView(search,slp);
        final LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);ScrollView scroll=new ScrollView(a);scroll.addView(list);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        final TextView remove=localTextAction(a,"删除已选好友",true);remove.setGravity(Gravity.CENTER);page.addView(remove,new LinearLayout.LayoutParams(-1,Ui.dp(a,44)));
        overlay.addView(page,new FrameLayout.LayoutParams(-1,-1));decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));registerGestureBack(a,overlay);raiseOverlay(overlay,a,ELEVATION_DIALOG_DP+500f);
        final java.util.List<FriendManager.Item>[] data=new java.util.List[]{new java.util.ArrayList<FriendManager.Item>()};
        final int[] sortMode={0};
        final Runnable render=new Runnable(){@Override public void run(){list.removeAllViews();String q=search.getText().toString().trim().toLowerCase();int selected=0;java.util.ArrayList<FriendManager.Item> shown=new java.util.ArrayList<FriendManager.Item>(data[0]);if(sortMode[0]!=0)java.util.Collections.sort(shown,new java.util.Comparator<FriendManager.Item>(){@Override public int compare(FriendManager.Item x,FriendManager.Item y){int c=x.name().compareToIgnoreCase(y.name());return sortMode[0]==1?c:-c;}});for(final FriendManager.Item item:shown){if(item.selected)selected++;String hay=(item.uin+" "+item.nick+" "+item.remark).toLowerCase();if(q.length()>0&&!hay.contains(q))continue;
            final LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(Ui.round(Ui.SURFACE,10,Ui.LINE_DIM,1f,a));Ui.pad(row,a,9,6,10,6);final ImageView avatar=new ImageView(a);avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);avatar.setBackground(Ui.round(Ui.SURFACE_2,20,Ui.LINE_DIM,1f,a));loadFriendAvatar(avatar,item.uin);row.addView(avatar,new LinearLayout.LayoutParams(Ui.dp(a,38),Ui.dp(a,38)));LinearLayout labels=new LinearLayout(a);labels.setOrientation(LinearLayout.VERTICAL);labels.setPadding(Ui.dp(a,10),0,0,0);labels.addView(Ui.text(a,item.name(),13,Ui.TEXT_1,true));labels.addView(Ui.text(a,item.uin,10.5f,Ui.TEXT_3,false));row.addView(labels,new LinearLayout.LayoutParams(0,-2,1f));TextView check=Ui.text(a,item.selected?"●":"○",22,item.selected?Ui.ACCENT:Ui.TEXT_3,false);check.setGravity(Gravity.CENTER);row.addView(check,new LinearLayout.LayoutParams(Ui.dp(a,36),Ui.dp(a,36)));row.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){item.selected=!item.selected;run();}});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Ui.dp(a,54));lp.bottomMargin=Ui.dp(a,6);list.addView(row,lp);}remove.setText("删除已选好友（"+selected+"）");}};
        sort.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){sortMode[0]=(sortMode[0]+1)%3;sort.setText(sortMode[0]==0?"排序：原顺序  ›":sortMode[0]==1?"排序：A–Z  ›":"排序：Z–A  ›");render.run();}});
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int af){}public void onTextChanged(CharSequence s,int st,int b,int c){render.run();}public void afterTextChanged(android.text.Editable e){}});
        all.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){boolean any=false;for(FriendManager.Item i:data[0])if(!i.selected){any=true;break;}for(FriendManager.Item i:data[0])i.selected=any;render.run();}});
        remove.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){final java.util.ArrayList<FriendManager.Item> targets=new java.util.ArrayList<FriendManager.Item>();for(FriendManager.Item i:data[0])if(i.selected)targets.add(i);if(targets.isEmpty())return;remove.setEnabled(false);remove.setText("正在删除…");FriendManager.delete(Hooks.hostClassLoader(),targets,new FriendManager.Deleted(){@Override public void done(int ok,int failed){android.widget.Toast.makeText(a,"已删除 "+ok+" 位好友"+(failed>0?"，失败 "+failed+" 位":""),android.widget.Toast.LENGTH_SHORT).show();data[0].removeAll(targets);remove.setEnabled(true);render.run();}});}});
        list.addView(Ui.text(a,"正在读取好友列表…",13,Ui.TEXT_3,false));FriendManager.load(Hooks.hostClassLoader(),new FriendManager.Loaded(){@Override public void done(java.util.List<FriendManager.Item> items,String error){data[0]=items;if(error!=null&&items.isEmpty())android.widget.Toast.makeText(a,"好友列表读取失败",android.widget.Toast.LENGTH_SHORT).show();render.run();}});
    }

    private static void loadFriendAvatar(final ImageView target,final String uin){
        new Thread(new Runnable(){@Override public void run(){try{java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://q1.qlogo.cn/g?b=qq&nk="+uin+"&s=100").openConnection();c.setConnectTimeout(5000);c.setReadTimeout(5000);final android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeStream(c.getInputStream());c.disconnect();if(bitmap!=null)target.post(new Runnable(){@Override public void run(){target.setImageBitmap(bitmap);}});}catch(Throwable ignored){}}},"Zero-FriendAvatar").start();
    }

    private static AssignSwipeLayout buildAssignSwipeRow(
            final Activity a, final Feature f, View front) {
        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setBackground(Ui.round(Ui.SURFACE_2, 8, Ui.LINE_DIM, 1f, a));
        actions.addView(buildSwipeAssignAction(a, "悬浮菜单", Cfg.inBall(f.id),
                new ToggleView.OnChange() {
                    @Override public void onChange(boolean on) { Cfg.setInBall(f.id, on); }
                }));
        actions.addView(buildSwipeAssignAction(a, "泡泡菜单", Cfg.inBubble(f.id),
                new ToggleView.OnChange() {
                    @Override public void onChange(boolean on) { Cfg.setInBubble(f.id, on); }
                }));
        AssignSwipeLayout wrapper = new AssignSwipeLayout(a, actions, front);
        wrapper.setMinimumHeight(Ui.dp(a, 64));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(a, 7);
        wrapper.setLayoutParams(lp);
        return wrapper;
    }

    private static View buildSwipeAssignAction(Activity a, String label, boolean checked,
                                               ToggleView.OnChange listener) {
        LinearLayout action = new LinearLayout(a);
        action.setOrientation(LinearLayout.VERTICAL);
        action.setGravity(Gravity.CENTER);
        action.addView(Ui.text(a, label, 10, Ui.TEXT_2, true));
        ToggleView toggle = new ToggleView(a);
        toggle.setOn(checked);
        toggle.setOnChange(listener);
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(
                Ui.dp(a, 40), Ui.dp(a, 23));
        toggleLp.topMargin = Ui.dp(a, 5);
        action.addView(toggle, toggleLp);
        action.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 86), -1));
        return action;
    }

    private static void showAssignment(final Activity a, final Feature f,
                                       final Runnable assignmentChanged) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_ASSIGN) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_ASSIGN);
        overlay.setBackgroundColor(0xA8000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 16, Ui.LINE, 1f, a));
        Ui.pad(card, a, 18, 16, 18, 16);
        card.setClickable(true);
        card.addView(Ui.text(a, f.name, 17, Ui.TEXT_1, true));
        TextView hint = Ui.text(a, "选择这个功能出现在哪些快捷菜单中", 11, Ui.TEXT_3, false);
        hint.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 12));
        card.addView(hint);

        card.addView(buildAssignLine(a, "悬浮球菜单", Cfg.inBall(f.id), new ToggleView.OnChange() {
            @Override public void onChange(boolean on) {
                Cfg.setInBall(f.id, on);
                if (assignmentChanged != null) assignmentChanged.run();
            }
        }));
        card.addView(buildAssignLine(a, "泡泡菜单", Cfg.inBubble(f.id), new ToggleView.OnChange() {
            @Override public void onChange(boolean on) {
                Cfg.setInBubble(f.id, on);
                if (assignmentChanged != null) assignmentChanged.run();
            }
        }));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Ui.dp(a, 320), FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static View buildAssignLine(Activity a, String label, boolean checked,
                                        ToggleView.OnChange listener) {
        LinearLayout line = new LinearLayout(a);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
        line.addView(Ui.text(a, label, 14, Ui.TEXT_1, false), new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ToggleView toggle = new ToggleView(a);
        toggle.setOn(checked);
        toggle.setOnChange(listener);
        line.addView(toggle, new LinearLayout.LayoutParams(Ui.dp(a, 42), Ui.dp(a, 24)));
        return line;
    }

    public static void showFeatureMenu(final Activity a, final boolean bubble) {
        hideKeyboard(a);
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_PANEL) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_PANEL);
        overlay.setBackgroundColor(0xA8000000);
        overlay.setClickable(true);
        LinearLayout sheet = new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(Ui.round(Ui.SURFACE, 26, Ui.LINE, 1f, a));
        Ui.pad(sheet, a, 14, 9, 14, 12);
        sheet.setClickable(true);
        View handle=new View(a);handle.setBackground(Ui.round(Ui.TEXT_3,3,a));
        LinearLayout.LayoutParams handleLp=new LinearLayout.LayoutParams(Ui.dp(a,38),Ui.dp(a,4));
        handleLp.gravity=Gravity.CENTER_HORIZONTAL;handleLp.bottomMargin=Ui.dp(a,8);sheet.addView(handle,handleLp);
        LinearLayout titleBar = new LinearLayout(a);
        titleBar.setOrientation(LinearLayout.HORIZONTAL);
        titleBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView menuGlyph=Ui.text(a,bubble?"◉":"✦",18,Ui.ACCENT,true);menuGlyph.setGravity(Gravity.CENTER);menuGlyph.setBackground(Ui.round(Ui.ACCENT_SOFT,16,a));
        titleBar.addView(menuGlyph, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));
        TextView title = Ui.text(a, bubble ? "泡泡快捷菜单" : "悬浮快捷菜单", 18, Ui.TEXT_1, true);
        title.setGravity(Gravity.CENTER_VERTICAL);title.setPadding(Ui.dp(a,10),0,0,0);
        titleBar.addView(title, new LinearLayout.LayoutParams(0, Ui.dp(a, 40), 1f));
        TextView close = Ui.text(a, "×", 25, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("关闭菜单");
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        titleBar.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));
        sheet.addView(titleBar);
        ScrollView scroll = new ScrollView(a);
        final LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        final TextView empty = Ui.text(a, "还没有分配功能", 14, Ui.TEXT_2, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, Ui.dp(a, 36), 0, Ui.dp(a, 36));
        LinearLayout menuActions = new LinearLayout(a);
        menuActions.setGravity(Gravity.CENTER_VERTICAL);
        TextView subtitle = Ui.text(a, "点击执行 · × 可移除", 11, Ui.TEXT_3, false);
        menuActions.addView(subtitle, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView clearAll = Ui.text(a, "全部移除", 12, Ui.ACCENT, true);
        clearAll.setGravity(Gravity.CENTER);
        clearAll.setBackground(Ui.round(Ui.ACCENT_SOFT, 10, Ui.LINE_DIM, 1f, a));
        clearAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showClearMenuConfirm(a, bubble, list, empty);
            }
        });
        LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(
                Ui.dp(a, 82), Ui.dp(a, 34));
        clearLp.topMargin = Ui.dp(a, 8);
        clearLp.bottomMargin = Ui.dp(a, 8);
        menuActions.addView(clearAll, clearLp);
        sheet.addView(menuActions);
        int shown = 0;String menuCategory=null;
        for (int i = 0; i < Features.ALL.size(); i++) {
            final Feature f = Features.ALL.get(i);
            if (bubble ? Cfg.inBubble(f.id) : Cfg.inBall(f.id)) {
                if(!f.category.equals(menuCategory)){
                    TextView section=Ui.text(a,"◆  "+f.category,12,categoryAccent(f.category),true);
                    section.setTag("zero_menu_heading|"+f.category);
                    section.setPadding(Ui.dp(a,2),Ui.dp(a,12),0,Ui.dp(a,7));list.addView(section);
                    menuCategory=f.category;
                }
                final View[] rowRef = new View[1];
                Runnable changed = new Runnable() {
                    @Override public void run() {
                        boolean remains = bubble ? Cfg.inBubble(f.id) : Cfg.inBall(f.id);
                        if (!remains && rowRef[0] != null) {
                            rowRef[0].animate().alpha(0f).scaleX(.92f).scaleY(.92f).setDuration(150)
                                    .withEndAction(new Runnable(){@Override public void run(){rowRef[0].setVisibility(View.GONE);android.view.ViewParent p=rowRef[0].getParent();if(p instanceof ViewGroup){ViewGroup g=(ViewGroup)p;boolean visible=false;for(int j=0;j<g.getChildCount();j++)if(g.getChildAt(j).getVisibility()==View.VISIBLE)visible=true;if(!visible)g.setVisibility(View.GONE);}}}).start();
                        }
                        boolean anyVisible = hasVisibleMenuFeature(list);
                        empty.setVisibility(anyVisible ? View.GONE : View.VISIBLE);
                    }
                };
                rowRef[0] = buildRemoveSwipeRow(a, f, i + 1, bubble, changed);
                rowRef[0].setTag("zero_menu_feature|"+f.category);
                LinearLayout.LayoutParams tileLp=new LinearLayout.LayoutParams(-1,Ui.dp(a,62));tileLp.bottomMargin=Ui.dp(a,8);
                list.addView(rowRef[0],tileLp);
                shown++;
            }
        }
        empty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
        list.addView(empty);
        scroll.addView(list);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1,
                (int) (a.getResources().getDisplayMetrics().heightPixels * 0.62f)));

        final int[] activeMenuTab={0};
        LinearLayout menuNav=new LinearLayout(a);menuNav.setGravity(Gravity.CENTER);
        menuNav.setBackground(Ui.round(Ui.BG_DEEP,14,a));Ui.pad(menuNav,a,5,5,5,5);
        final String[] menuTabs={"全部","消息","群组","工具","隐私"};
        final TextView[] menuTabViews=new TextView[menuTabs.length];
        final Runnable filterMenu=new Runnable(){@Override public void run(){
            java.util.HashSet<String> shownCategories=new java.util.HashSet<String>();boolean any=false;
            for(int j=0;j<list.getChildCount();j++){View child=list.getChildAt(j);Object raw=child.getTag();String tag=raw==null?"":String.valueOf(raw);
                if(tag.startsWith("zero_menu_feature|")){String category=tag.substring(tag.indexOf('|')+1);boolean visible=featureCategoryInTab(category,activeMenuTab[0]);child.setVisibility(visible?View.VISIBLE:View.GONE);if(visible){shownCategories.add(category);any=true;}}
            }
            for(int j=0;j<list.getChildCount();j++){View child=list.getChildAt(j);Object raw=child.getTag();String tag=raw==null?"":String.valueOf(raw);if(tag.startsWith("zero_menu_heading|")){String category=tag.substring(tag.indexOf('|')+1);child.setVisibility(shownCategories.contains(category)?View.VISIBLE:View.GONE);}}
            empty.setVisibility(any?View.GONE:View.VISIBLE);scroll.smoothScrollTo(0,0);
        }};
        for(int i=0;i<menuTabs.length;i++){final int tab=i;TextView item=Ui.text(a,menuTabs[i],11.5f,i==0?Ui.ACCENT_INK:Ui.TEXT_3,true);item.setGravity(Gravity.CENTER);item.setBackground(Ui.round(i==0?Ui.ACCENT:0x00000000,10,a));item.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){activeMenuTab[0]=tab;for(int n=0;n<menuTabViews.length;n++){menuTabViews[n].setTextColor(n==tab?Ui.ACCENT_INK:Ui.TEXT_3);menuTabViews[n].setBackground(Ui.round(n==tab?Ui.ACCENT:0x00000000,10,a));}filterMenu.run();}});menuTabViews[i]=item;LinearLayout.LayoutParams tabLp=new LinearLayout.LayoutParams(0,Ui.dp(a,38),1f);if(i>0)tabLp.leftMargin=Ui.dp(a,2);menuNav.addView(item,tabLp);}
        LinearLayout.LayoutParams menuNavLp=new LinearLayout.LayoutParams(-1,Ui.dp(a,48));menuNavLp.topMargin=Ui.dp(a,8);sheet.addView(menuNav,menuNavLp);

        // 两个快捷菜单（泡泡、悬浮球）底部都给一条回到 Zero 主页的去路，
        // 不必再绕回 QQ 设置页找模块行。
        View home = buildHomeEntry(a, new View.OnClickListener() {
            @Override public void onClick(View v) {
                removeOverlay(decor, overlay);
                showFullScreen(a);
            }
        });
        LinearLayout.LayoutParams homeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 46));
        homeLp.topMargin = Ui.dp(a, 10);
        sheet.addView(home, homeLp);

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(-1, -2);
        sheetLp.gravity = Gravity.BOTTOM;
        overlay.addView(sheet, sheetLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_SHEET_DP);
    }

    private static boolean hasVisibleMenuFeature(View view){
        if(view==null||view.getVisibility()!=View.VISIBLE)return false;
        if(view.getTag()!=null&&String.valueOf(view.getTag()).startsWith("zero_menu_feature|"))return true;
        if(view instanceof ViewGroup){ViewGroup g=(ViewGroup)view;for(int i=0;i<g.getChildCount();i++)if(hasVisibleMenuFeature(g.getChildAt(i)))return true;}
        return false;
    }

    private static boolean featureCategoryInTab(String category,int tab){
        if(tab==0)return true;
        if(tab==1)return "消息增强".equals(category)||"语音与媒体".equals(category);
        if(tab==2)return "群聊与互动".equals(category);
        if(tab==3)return "联系人管理".equals(category)||"界面精简".equals(category)||"开发工具".equals(category);
        return "隐私与限制".equals(category);
    }

    private static void installKeyboardAwareHeight(final FrameLayout overlay,final View card,
                                                   final Activity a,final int normalEditorDp){
        final int[] lastHeight={0};
        overlay.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener(){
            @Override public void onGlobalLayout(){
                android.graphics.Rect visible=new android.graphics.Rect();overlay.getWindowVisibleDisplayFrame(visible);
                int height=visible.height();if(height<=0||height==lastHeight[0])return;lastHeight[0]=height;
                boolean keyboard=height<a.getResources().getDisplayMetrics().heightPixels*0.72f;
                ViewGroup.LayoutParams raw=card.getLayoutParams();
                if(raw instanceof FrameLayout.LayoutParams){FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)raw;lp.height=keyboard?Math.max(Ui.dp(a,280),height-Ui.dp(a,24)):FrameLayout.LayoutParams.WRAP_CONTENT;lp.gravity=keyboard?Gravity.TOP|Gravity.CENTER_HORIZONTAL:Gravity.CENTER;lp.topMargin=keyboard?Math.max(visible.top+Ui.dp(a,10),Ui.dp(a,10)):0;card.setLayoutParams(lp);}
                resizeMultilineEditors(card,a,keyboard?Math.max(120,Math.min(210,(height-Ui.dp(a,180))/a.getResources().getDisplayMetrics().density)):normalEditorDp);
                View focus=a.getCurrentFocus();if(focus!=null)focus.postDelayed(new Runnable(){@Override public void run(){focus.requestRectangleOnScreen(new android.graphics.Rect(0,0,focus.getWidth(),focus.getHeight()),true);}},60);
            }});
    }

    private static void resizeMultilineEditors(View view,Context context,float heightDp){
        if(view instanceof EditText&&((EditText)view).getMaxLines()!=1){ViewGroup.LayoutParams lp=view.getLayoutParams();if(lp!=null){lp.height=Ui.dp(context,heightDp);view.setLayoutParams(lp);}return;}
        if(view instanceof ViewGroup){ViewGroup g=(ViewGroup)view;for(int i=0;i<g.getChildCount();i++)resizeMultilineEditors(g.getChildAt(i),context,heightDp);}
    }

    private static View buildRemoveSwipeRow(Activity a, Feature f, int index,
                                            boolean bubble, Runnable changed) {
        final Feature item = f;
        final boolean bubbleMenu = bubble;
        final Runnable onChanged = changed;
        TextView remove = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        remove.setGravity(Gravity.CENTER);
        remove.setContentDescription("从当前菜单移除");
        remove.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (bubbleMenu) Cfg.setInBubble(item.id, false);
                else Cfg.setInBall(item.id, false);
                if (onChanged != null) onChanged.run();
            }
        });
        View row = buildCoreRow(a, f, index, remove);
        if ("group_shortcut".equals(f.id)) {
            final Activity activity = a;
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showGroupShortcut(activity, Hooks.currentGroupUin());
                }
            });
        } else if ("ark_builder".equals(f.id)) {
            final Activity activity = a;
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (Hooks.hasCurrentChat()) showArkBuilder(activity);
                    else android.widget.Toast.makeText(activity, "请先进入聊天页面",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        } else if ("tuwen_ark".equals(f.id)) {
            final Activity activity = a;
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (Hooks.hasCurrentChat()) showTuwenArk(activity);
                    else android.widget.Toast.makeText(activity, "请先进入聊天页面",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        } else if ("auto_play_video".equals(f.id)) {
            final Activity activity = a;
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (Hooks.hasCurrentChat()) showAutoPlayVideo(activity);
                    else android.widget.Toast.makeText(activity, "请先进入聊天页面",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        }
        return row;
    }

    /** 社区实现 获取图文卡：服务端按 AppID 与五项参数生成可见 Ark。 */
    private static void showTuwenArk(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_TUWEN_ARK) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_TUWEN_ARK); overlay.setBackgroundColor(0xC0000000); overlay.setClickable(true);
        final LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 15, 18, 17);
        LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "发送图文卡片", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false); close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38))); card.addView(head);
        TextView note = Ui.text(a, "由 QQ 服务端生成。App ID 决定卡片业务外壳，其余内容按需填写。",
                11, Ui.TEXT_2, false); note.setPadding(0, 0, 0, Ui.dp(a, 8)); card.addView(note);
        final EditText appId = shortcutInput(a, card, "App ID", "100446242", "点击选择预设", false);
        appId.setFocusable(false); appId.setClickable(true);
        appId.setCompoundDrawablesWithIntrinsicBounds(0, 0, android.R.drawable.arrow_down_float, 0);
        appId.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTuwenAppIdSelector(a, appId); }
        });
        final EditText title = shortcutInput(a, card, "标题", "", "卡片主标题，可留空", false);
        final EditText desc = shortcutInput(a, card, "简介", "", "副标题，可留空", false);
        final EditText prompt = shortcutInput(a, card, "卡片外显", "", "聊天列表中的摘要，可留空", false);
        final EditText jump = shortcutInput(a, card, "跳转链接", "", "HTTPS 链接，可留空", false);
        final EditText preview = shortcutInput(a, card, "预览图直链", "", "公网 HTTPS 图片，可留空", false);
        final TextView send = localTextAction(a, "发送图文卡片", true); send.setGravity(Gravity.CENTER);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final int id; try { id = Integer.parseInt(appId.getText().toString().trim()); }
                catch (Throwable t) { android.widget.Toast.makeText(a, "App ID 必须是有效数字", android.widget.Toast.LENGTH_SHORT).show(); return; }
                send.setEnabled(false); send.setText("正在提交…");
                TuwenArk.send(id, title.getText().toString(), desc.getText().toString(),
                        prompt.getText().toString(), jump.getText().toString(), preview.getText().toString(),
                        new TuwenArk.Callback() { @Override public void done(boolean ok, String message) {
                            android.widget.Toast.makeText(a, message, android.widget.Toast.LENGTH_SHORT).show();
                            if (ok) removeOverlay(decor, overlay);
                            else { send.setEnabled(true); send.setText("发送图文卡片"); }
                        }});
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 43)); sp.topMargin = Ui.dp(a, 10); card.addView(send, sp);
        ScrollView scroll = new ScrollView(a); scroll.setFillViewport(false); scroll.setClipToPadding(false); scroll.addView(card);
        int maxHeight = a.getResources().getDisplayMetrics().heightPixels - Ui.dp(a, 88);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(Ui.dp(a, 370),
                Math.min(Ui.dp(a, 650), maxHeight));
        cp.gravity = Gravity.CENTER; overlay.addView(scroll, cp);
        overlay.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { removeOverlay(decor, overlay); }});
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1)); registerGestureBack(a, overlay); raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static void showTuwenAppIdSelector(final Activity a, final EditText target) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View previous = decor.findViewWithTag(TAG_TUWEN_APP_ID);
        if (previous != null) removeOverlay(decor, previous);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_TUWEN_APP_ID); overlay.setBackgroundColor(0xD0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a)); Ui.pad(card, a, 16, 14, 16, 14);
        LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "选择 App ID", 17, Ui.TEXT_1, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false); close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { removeOverlay(decor, overlay); }});
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38))); card.addView(head);
        final LinearLayout list = new LinearLayout(a); list.setOrientation(LinearLayout.VERTICAL);
        for (final String[] preset : TUWEN_APP_IDS) {
            LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.round(Ui.SURFACE_2, 10, Ui.LINE_DIM, 1f, a)); Ui.pad(row, a, 12, 9, 12, 9);
            LinearLayout labels = new LinearLayout(a); labels.setOrientation(LinearLayout.VERTICAL);
            labels.addView(Ui.text(a, preset[0], 13, Ui.TEXT_1, true));
            labels.addView(Ui.mono(a, preset[1], 10, Ui.TEXT_3)); row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(Ui.text(a, "›", 20, Ui.TEXT_2, false));
            row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                target.setText(preset[1]); target.setTag(preset[0]); removeOverlay(decor, overlay);
            }});
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.bottomMargin = Ui.dp(a, 6); list.addView(row, rp);
        }
        ScrollView scroll = new ScrollView(a); scroll.addView(list); card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 350), -1); lp.gravity = Gravity.CENTER; lp.topMargin = Ui.dp(a, 54); lp.bottomMargin = Ui.dp(a, 54);
        overlay.addView(card, lp); overlay.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { removeOverlay(decor, overlay); }});
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1)); registerGestureBack(a, overlay); raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 80f);
    }

    /** 社区实现 自动播放视频卡片：链接解析与协议发送均在后台执行。 */
    private static void showAutoPlayVideo(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_AUTO_PLAY_VIDEO) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_AUTO_PLAY_VIDEO);
        overlay.setBackgroundColor(0xC0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 15, 18, 17);
        LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "发送自动播放视频卡片", 16, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false); close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38)));
        card.addView(head);
        TextView note = Ui.text(a,
                "支持 BV 号、B站长短链、抖音公开分享链和公网视频直链。抖音页面受风控时可能无法解析；本地视频需先上传到可公开访问的直链。卡片转发后不可见。",
                11.5f, Ui.TEXT_2, false);
        note.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 10)); card.addView(note);
        final EditText link = shortcutInput(a, card, "视频链接", "",
                "例如 BV...、b23.tv/... 或 https://...mp4", false);
        LinearLayout sizes = new LinearLayout(a); sizes.setOrientation(LinearLayout.HORIZONTAL);
        final EditText width = new EditText(a); final EditText height = new EditText(a);
        styleVideoSizeInput(a, width, "宽度（可空）"); styleVideoSizeInput(a, height, "高度（可空）");
        sizes.addView(width, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f);
        hp.leftMargin = Ui.dp(a, 8); sizes.addView(height, hp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2); slp.topMargin = Ui.dp(a, 8);
        card.addView(sizes, slp);
        final TextView send = localTextAction(a, "解析并发送", true); send.setGravity(Gravity.CENTER);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String value = link.getText().toString().trim();
                if (value.length() == 0) {
                    android.widget.Toast.makeText(a, "请输入视频链接", android.widget.Toast.LENGTH_SHORT).show(); return;
                }
                String w = width.getText().toString().trim(), h = height.getText().toString().trim();
                if ((w.length() == 0) != (h.length() == 0)) {
                    android.widget.Toast.makeText(a, "宽度和高度需要同时填写或同时留空", android.widget.Toast.LENGTH_SHORT).show(); return;
                }
                int wi = 0, he = 0;
                try { if (w.length() > 0) { wi = Integer.parseInt(w); he = Integer.parseInt(h); } }
                catch (Throwable error) { android.widget.Toast.makeText(a, "宽高必须是正整数", android.widget.Toast.LENGTH_SHORT).show(); return; }
                if ((wi < 0 || he < 0) || (w.length() > 0 && (wi == 0 || he == 0))) {
                    android.widget.Toast.makeText(a, "宽高必须是正整数", android.widget.Toast.LENGTH_SHORT).show(); return;
                }
                send.setEnabled(false); send.setText("正在解析…");
                AutoPlayVideo.send(value, wi, he, new AutoPlayVideo.Callback() {
                    @Override public void done(boolean ok, String message) {
                        android.widget.Toast.makeText(a, message, android.widget.Toast.LENGTH_SHORT).show();
                        if (ok) removeOverlay(decor, overlay);
                        else { send.setEnabled(true); send.setText("解析并发送"); }
                    }
                });
            }
        });
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 43));
        sendLp.topMargin = Ui.dp(a, 10); card.addView(send, sendLp);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 354), -2);
        cardLp.gravity = Gravity.CENTER; overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay); raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static void styleVideoSizeInput(Activity a, EditText input, String hint) {
        input.setHint(hint); input.setSingleLine(true); input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextSize(12); input.setTextColor(Ui.TEXT_1); input.setHintTextColor(Ui.TEXT_3);
        input.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE_DIM, 1f, a));
        Ui.pad(input, a, 10, 8, 10, 8);
    }

    /** 完整 Ark JSON 编辑器。分享仍由 QQ 原生选择页与发送链路完成。 */
    private static void showArkBuilder(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_ARK_BUILDER) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_ARK_BUILDER);
        overlay.setBackgroundColor(0xC0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a)); Ui.pad(card, a, 18, 15, 18, 16);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "构造 Ark 卡片", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        card.addView(head);

        LinearLayout senderRow = new LinearLayout(a); senderRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView jsonSenderLabel=Ui.text(a,"JSON 发送器",14,Ui.TEXT_1,true);
        jsonSenderLabel.setGravity(Gravity.CENTER_VERTICAL);
        senderRow.addView(jsonSenderLabel, new LinearLayout.LayoutParams(0, Ui.dp(a, 56), 1f));
        TextView senderArrow=Ui.text(a, "›", 22, Ui.TEXT_2, false);
        senderArrow.setGravity(Gravity.CENTER);
        senderRow.addView(senderArrow,new LinearLayout.LayoutParams(Ui.dp(a,28),Ui.dp(a,56)));
        senderRow.setBackground(Ui.round(Ui.SURFACE_2, 12, Ui.LINE_DIM, 1f, a));
        Ui.pad(senderRow, a, 14, 0, 12, 0);
        senderRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showJsonSender(a); }
        });
        card.addView(senderRow,new LinearLayout.LayoutParams(-1,Ui.dp(a,56)));
        LinearLayout category = new LinearLayout(a); category.setGravity(Gravity.CENTER_VERTICAL);
        category.setBackground(Ui.round(Ui.SURFACE_2, 12, Ui.LINE_DIM, 1f, a)); Ui.pad(category, a, 14, 13, 12, 13);
        LinearLayout text = new LinearLayout(a); text.setOrientation(LinearLayout.VERTICAL);
        text.addView(Ui.text(a, "图文卡片", 15, Ui.TEXT_1, true));
        category.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        category.addView(Ui.text(a, "›", 22, Ui.TEXT_2, false));
        category.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            showTuwenArk(a); removeOverlay(decor, overlay);
        }});
        LinearLayout.LayoutParams categoryLp = new LinearLayout.LayoutParams(-1, -2);
        categoryLp.topMargin = Ui.dp(a, 8);
        card.addView(category, categoryLp);

        LinearLayout videoCategory = new LinearLayout(a); videoCategory.setGravity(Gravity.CENTER_VERTICAL);
        videoCategory.setBackground(Ui.round(Ui.SURFACE_2, 12, Ui.LINE_DIM, 1f, a));
        Ui.pad(videoCategory, a, 14, 13, 12, 13);
        LinearLayout videoText = new LinearLayout(a); videoText.setOrientation(LinearLayout.VERTICAL);
        videoText.addView(Ui.text(a, "自动播放视频卡片", 15, Ui.TEXT_1, true));
        videoCategory.addView(videoText, new LinearLayout.LayoutParams(0, -2, 1f));
        videoCategory.addView(Ui.text(a, "›", 22, Ui.TEXT_2, false));
        videoCategory.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            showAutoPlayVideo(a); removeOverlay(decor, overlay);
        }});
        LinearLayout.LayoutParams videoLp = new LinearLayout.LayoutParams(-1, -2);
        videoLp.topMargin = Ui.dp(a, 8); card.addView(videoCategory, videoLp);

        for (final String[] type : ArkBusinessCards.TYPES) {
            LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.round(Ui.SURFACE_2, 12, Ui.LINE_DIM, 1f, a));
            Ui.pad(row, a, 14, 12, 12, 12);
            row.addView(Ui.text(a, type[0], 14, Ui.TEXT_1, true),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(Ui.text(a, "›", 22, Ui.TEXT_2, false));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showArkBusinessCard(a, type[0], type[1]); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Ui.dp(a, 8); card.addView(row, lp);
        }

        ScrollView arkScroll = new ScrollView(a);
        arkScroll.addView(card, new ScrollView.LayoutParams(-1, -2));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 350),
                (int) (a.getResources().getDisplayMetrics().heightPixels * 0.78f));
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(arkScroll, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static void showArkTemplates(final Activity a, final EditText editor) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_ARK_TEMPLATES);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_ARK_TEMPLATES);
        overlay.setBackgroundColor(0xD0000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 15, 13, 15, 14);
        card.setClickable(true);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "Ark 模板", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        card.addView(head);
        TextView tip = Ui.text(a, "仅保留 QQ 原生网页分享结构；标题、描述、链接和预览图可直接修改",
                10.5f, Ui.TEXT_3, false);
        tip.setPadding(0, 0, 0, Ui.dp(a, 8));
        card.addView(tip);
        TextView addTemplate = localTextAction(a, "+ 添加模板", true);
        addTemplate.setGravity(Gravity.CENTER);
        addTemplate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAddArkTemplate(a, editor); }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 40));
        addLp.bottomMargin = Ui.dp(a, 9);
        card.addView(addTemplate, addLp);
        ScrollView scroll = new ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        try {
            final org.json.JSONArray templates = ArkTemplates.load(a);
            for (int i = 0; i < templates.length(); i++) {
                final org.json.JSONObject item = templates.getJSONObject(i);
                LinearLayout row = new LinearLayout(a);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE_DIM, 1f, a));
                Ui.pad(row, a, 10, 8, 8, 8);
                TextView name = Ui.text(a, item.optString("name"), 12, Ui.TEXT_1, true);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView json = localTextAction(a, "查看 JSON", false);
                json.setGravity(Gravity.CENTER);
                json.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showArkJsonPreview(a, editor, item.optString("name"), item.optString("json"));
                    }
                });
                TextView image = localTextAction(a, "示例图", false);
                image.setGravity(Gravity.CENTER);
                image.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        org.json.JSONArray images = item.optJSONArray("images");
                        showArkImagePreview(a, item.optString("name"),
                                images == null || images.length() == 0 ? "" : images.optString(0));
                    }
                });
                LinearLayout.LayoutParams buttonLp = new LinearLayout.LayoutParams(Ui.dp(a, 76), Ui.dp(a, 34));
                buttonLp.leftMargin = Ui.dp(a, 6);
                row.addView(json, buttonLp);
                LinearLayout.LayoutParams imageLp = new LinearLayout.LayoutParams(Ui.dp(a, 60), Ui.dp(a, 34));
                imageLp.leftMargin = Ui.dp(a, 5);
                row.addView(image, imageLp);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
                rowLp.bottomMargin = Ui.dp(a, 7);
                list.addView(row, rowLp);
            }
        } catch (Throwable error) {
            list.addView(Ui.text(a, "模板读取失败：" + error.getMessage(), 12, Ui.TEXT_2, false));
        }
        scroll.addView(list);
        card.addView(scroll, new LinearLayout.LayoutParams(-1,
                (int) (a.getResources().getDisplayMetrics().heightPixels * 0.68f)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 365), -2);
        lp.gravity = Gravity.CENTER;
        overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 50f);
    }

    /** 构造页顶部的通用 JSON 发送入口。 */
    private static void showJsonSender(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_JSON_SENDER); overlay.setBackgroundColor(0xD0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a)); Ui.pad(card, a, 16, 14, 16, 15);
        TextView senderTitle=Ui.text(a, "JSON 发送器", 17, Ui.TEXT_1, true);
        senderTitle.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(senderTitle,new LinearLayout.LayoutParams(-1,Ui.dp(a,38)));
        final EditText editor = arkTemplateInput(a, "Ark JSON", true);
        editor.setText(Cfg.value("json_sender_draft", ""));
        editor.setSelection(editor.length());
        final android.os.Handler draftHandler=new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] saveDraft={null};
        editor.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a2){}
            public void onTextChanged(CharSequence s,int st,int b,int c){}
            public void afterTextChanged(android.text.Editable e){if(saveDraft[0]!=null)draftHandler.removeCallbacks(saveDraft[0]);final String text=e.toString();saveDraft[0]=new Runnable(){@Override public void run(){Cfg.setValue("json_sender_draft",text);}};draftHandler.postDelayed(saveDraft[0],350);}
        });
        LinearLayout.LayoutParams editorLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 330));
        editorLp.topMargin = Ui.dp(a, 10); card.addView(editor, editorLp);
        LinearLayout actions=new LinearLayout(a);actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView clear=localTextAction(a,"清空",false);clear.setGravity(Gravity.CENTER);
        clear.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){editor.setText("");editor.requestFocus();}});
        TextView send = localTextAction(a, "发送", true); send.setGravity(Gravity.CENTER);
        send.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            try {
                org.json.JSONObject object = new org.json.JSONObject(editor.getText().toString().trim());
                if (!object.has("app") || !object.has("view") || !object.has("meta"))
                    throw new org.json.JSONException("缺少 Ark 字段");
                ArkBuilder.sendCurrent(a, object.toString());
                android.widget.Toast.makeText(a, "Ark 卡片已发送", android.widget.Toast.LENGTH_SHORT).show();
                removeOverlay(decor, overlay);
            } catch (Throwable e) {
                android.widget.Toast.makeText(a, "JSON 代码错误", android.widget.Toast.LENGTH_SHORT).show();
            }
        }});
        actions.addView(clear,new LinearLayout.LayoutParams(0,Ui.dp(a,43),1f));
        LinearLayout.LayoutParams sendLp=new LinearLayout.LayoutParams(0,Ui.dp(a,43),1f);sendLp.leftMargin=Ui.dp(a,9);actions.addView(send,sendLp);
        LinearLayout.LayoutParams actionsLp=new LinearLayout.LayoutParams(-1,Ui.dp(a,43));actionsLp.topMargin=Ui.dp(a,10);card.addView(actions,actionsLp);
        ScrollView cardScroll = new ScrollView(a);
        cardScroll.setFillViewport(false); cardScroll.setClipToPadding(false);
        cardScroll.setClickable(true); cardScroll.addView(card);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 350), -2); lp.gravity = Gravity.CENTER;
        overlay.addView(cardScroll, lp); installKeyboardAwareHeight(overlay,cardScroll,a,330); overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay); raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 30f);
    }

    private static final String PB_GIFT_TEMPLATE="{\"53\":{\"1\":41,\"2\":{\"1\":0,\"2\":\"示例礼物\",\"3\":10001,\"4\":\"示例用户\",\"5\":10001,\"6\":\"示例用户\",\"7\":18888,\"8\":{},\"10\":999999,\"11\":5,\"12\":\"30\",\"13\":{\"1\":{\"2\":114514},\"2\":9,\"4\":114514}}}}";

    private static void showPbBuilder(final Activity a){
        if(a==null||a.isFinishing())return;final ViewGroup decor=(ViewGroup)a.getWindow().getDecorView();final FrameLayout overlay=new FrameLayout(a);overlay.setTag(TAG_PB_BUILDER);overlay.setBackgroundColor(0xD0000000);overlay.setClickable(true);
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setClickable(true);card.setBackground(Ui.round(Ui.SURFACE,18,Ui.LINE,1f,a));Ui.pad(card,a,16,14,16,15);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);head.addView(Ui.text(a,"构造 PB 卡片",17,Ui.TEXT_1,true),new LinearLayout.LayoutParams(0,Ui.dp(a,38),1f));TextView close=Ui.text(a,"×",22,Ui.TEXT_2,false);close.setGravity(Gravity.CENTER);close.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});head.addView(close,new LinearLayout.LayoutParams(Ui.dp(a,38),Ui.dp(a,38)));card.addView(head);
        LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        addPbTemplateRow(a,list,"PB 发送器","独立草稿",null,false,null);
        addPbTemplateRow(a,list,"礼物卡片","内置模板",PB_GIFT_TEMPLATE,false,null);
        try{org.json.JSONArray saved=new org.json.JSONArray(Cfg.value("pb_custom_templates","[]"));for(int i=0;i<saved.length();i++){org.json.JSONObject item=saved.optJSONObject(i);if(item!=null)addPbTemplateRow(a,list,item.optString("name","未命名模板"),"自定义模板",item.optString("json",""),true,item.optString("id",""));}}catch(Throwable ignored){}
        ScrollView scroll=new ScrollView(a);scroll.addView(list);card.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        TextView add=localTextAction(a,"＋ 新增模板",false);add.setGravity(Gravity.CENTER);add.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){showPbTemplateAdd(a,overlay);}});LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,Ui.dp(a,43));ap.topMargin=Ui.dp(a,9);card.addView(add,ap);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Ui.dp(a,350),Math.min(Ui.dp(a,620),a.getResources().getDisplayMetrics().heightPixels-Ui.dp(a,100)));lp.gravity=Gravity.CENTER;overlay.addView(card,lp);overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));registerGestureBack(a,overlay);raiseOverlay(overlay,a,ELEVATION_DIALOG_DP);
    }

    private static void addPbTemplateRow(final Activity a,LinearLayout list,String title,String subtitle,final String json,boolean removable,final String id){
        LinearLayout line=new LinearLayout(a);line.setGravity(Gravity.CENTER_VERTICAL);View entry=pbBuilderEntry(a,title,subtitle,new View.OnClickListener(){@Override public void onClick(View v){showPbSender(a,json);}});line.addView(entry,new LinearLayout.LayoutParams(0,Ui.dp(a,58),1f));
        if(removable){TextView remove=Ui.text(a,"×",21,Ui.TEXT_3,false);remove.setGravity(Gravity.CENTER);remove.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){deletePbTemplate(id);ViewGroup parent=(ViewGroup)v.getParent();if(parent!=null)parent.setVisibility(View.GONE);}});line.addView(remove,new LinearLayout.LayoutParams(Ui.dp(a,38),Ui.dp(a,58)));}
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Ui.dp(a,58));lp.bottomMargin=Ui.dp(a,7);list.addView(line,lp);
    }

    private static void showPbTemplateAdd(final Activity a,final View parentOverlay){final ViewGroup decor=(ViewGroup)a.getWindow().getDecorView();final FrameLayout overlay=new FrameLayout(a);overlay.setBackgroundColor(0xD8000000);overlay.setClickable(true);LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setClickable(true);card.setBackground(Ui.round(Ui.SURFACE,18,Ui.LINE,1f,a));Ui.pad(card,a,16,14,16,15);card.addView(Ui.text(a,"新增 PB 模板",17,Ui.TEXT_1,true));final EditText name=arkTemplateInput(a,"模板名称",false);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,Ui.dp(a,44));np.topMargin=Ui.dp(a,9);card.addView(name,np);final EditText code=arkTemplateInput(a,"PB JSON",true);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,Ui.dp(a,260));cp.topMargin=Ui.dp(a,8);card.addView(code,cp);TextView save=localTextAction(a,"保存模板",true);save.setGravity(Gravity.CENTER);save.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){String n=name.getText().toString().trim();if(n.length()==0){android.widget.Toast.makeText(a,"请输入模板名称",android.widget.Toast.LENGTH_SHORT).show();return;}try{String fixed=normalizePbInput(code.getText().toString());org.json.JSONObject parsed=new org.json.JSONObject(fixed);code.setText(parsed.toString(2));savePbTemplate(n,parsed.toString());removeOverlay(decor,overlay);removeOverlay(decor,parentOverlay);showPbBuilder(a);}catch(Throwable e){android.widget.Toast.makeText(a,"PB JSON 格式错误，请检查引号、逗号和括号",android.widget.Toast.LENGTH_LONG).show();}}});LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,Ui.dp(a,43));sp.topMargin=Ui.dp(a,9);card.addView(save,sp);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Ui.dp(a,350),-2);lp.gravity=Gravity.CENTER;overlay.addView(card,lp);overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));raiseOverlay(overlay,a,ELEVATION_DIALOG_DP+80f);}

    private static String normalizePbInput(String raw){
        if(raw==null)return "";String s=raw.replace("﻿","").replace("​","").replace("‌","").replace("‍","").replace(' ',' ').trim();int first=s.indexOf('{');if(first>0)s=s.substring(first);StringBuilder stack=new StringBuilder();boolean quoted=false,escaped=false;for(int i=0;i<s.length();i++){char c=s.charAt(i);if(quoted){if(escaped)escaped=false;else if(c=='\\')escaped=true;else if(c=='"')quoted=false;continue;}if(c=='"'){quoted=true;continue;}if(c=='{'||c=='[')stack.append(c);else if(c=='}'||c==']'){if(stack.length()>0)stack.setLength(stack.length()-1);}}if(!quoted)for(int i=stack.length()-1;i>=0;i--)s+=stack.charAt(i)=='{'?"}":"]";return s;
    }

    private static void savePbTemplate(String name,String json)throws Throwable{org.json.JSONArray list;try{list=new org.json.JSONArray(Cfg.value("pb_custom_templates","[]"));}catch(Throwable e){list=new org.json.JSONArray();}org.json.JSONObject item=new org.json.JSONObject();item.put("id",String.valueOf(System.currentTimeMillis()));item.put("name",name);item.put("json",new org.json.JSONObject(json).toString());list.put(item);Cfg.setValue("pb_custom_templates",list.toString());}
    private static void deletePbTemplate(String id){try{org.json.JSONArray old=new org.json.JSONArray(Cfg.value("pb_custom_templates","[]")),next=new org.json.JSONArray();for(int i=0;i<old.length();i++){org.json.JSONObject item=old.optJSONObject(i);if(item!=null&&!id.equals(item.optString("id")))next.put(item);}Cfg.setValue("pb_custom_templates",next.toString());}catch(Throwable ignored){}}

    private static View pbBuilderEntry(Activity a,String title,String subtitle,View.OnClickListener click){LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(Ui.interactive(Ui.SURFACE_2,13,Ui.LINE_DIM,a));Ui.pad(row,a,13,7,11,7);LinearLayout words=new LinearLayout(a);words.setOrientation(LinearLayout.VERTICAL);words.addView(Ui.text(a,title,14,Ui.TEXT_1,true));words.addView(Ui.text(a,subtitle,10.5f,Ui.TEXT_3,false));row.addView(words,new LinearLayout.LayoutParams(0,-2,1f));TextView arrow=Ui.text(a,"›",22,Ui.TEXT_2,false);arrow.setGravity(Gravity.CENTER);row.addView(arrow,new LinearLayout.LayoutParams(Ui.dp(a,28),-1));row.setOnClickListener(click);Ui.pressMotion(row);return row;}

    private static void showPbSender(final Activity a){showPbSender(a,null);}
    private static void showPbSender(final Activity a,String template){
        if(a==null||a.isFinishing())return;final ViewGroup decor=(ViewGroup)a.getWindow().getDecorView();
        final FrameLayout overlay=new FrameLayout(a);overlay.setTag(TAG_PB_SENDER);overlay.setBackgroundColor(0xD0000000);overlay.setClickable(true);
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setClickable(true);card.setBackground(Ui.round(Ui.SURFACE,18,Ui.LINE,1.2f,a));Ui.pad(card,a,16,14,16,15);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);head.addView(Ui.text(a,"PB 卡片构造器",17,Ui.TEXT_1,true),new LinearLayout.LayoutParams(0,Ui.dp(a,38),1f));TextView close=Ui.text(a,"×",22,Ui.TEXT_2,false);close.setGravity(Gravity.CENTER);close.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});head.addView(close,new LinearLayout.LayoutParams(Ui.dp(a,38),Ui.dp(a,38)));card.addView(head);
        final EditText editor=arkTemplateInput(a,"例如：{\"53\":{...}}",true);editor.setText(prettyPbJson(template==null?Cfg.value("pb_sender_draft",""):template));editor.setSelection(editor.length());
        final boolean keepDraft=template==null;final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());final Runnable[] pending={null};editor.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a2){}public void onTextChanged(CharSequence s,int st,int b,int c){}public void afterTextChanged(android.text.Editable e){if(!keepDraft)return;if(pending[0]!=null)handler.removeCallbacks(pending[0]);final String value=e.toString();pending[0]=new Runnable(){@Override public void run(){Cfg.setValue("pb_sender_draft",value);}};handler.postDelayed(pending[0],350);}});card.addView(editor,new LinearLayout.LayoutParams(-1,Ui.dp(a,330)));
        LinearLayout actions=new LinearLayout(a);TextView clear=localTextAction(a,"清空",false);clear.setGravity(Gravity.CENTER);clear.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){editor.setText("");}});TextView send=localTextAction(a,"发送 PB",true);send.setGravity(Gravity.CENTER);send.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){try{Hooks.sendPbElementCurrent(editor.getText().toString().trim());android.widget.Toast.makeText(a,"PB 消息已提交",android.widget.Toast.LENGTH_SHORT).show();removeOverlay(decor,overlay);}catch(Throwable e){android.widget.Toast.makeText(a,e.getMessage()==null?"PB 代码错误":e.getMessage(),android.widget.Toast.LENGTH_SHORT).show();}}});actions.addView(clear,new LinearLayout.LayoutParams(0,Ui.dp(a,43),1f));LinearLayout.LayoutParams sendLp=new LinearLayout.LayoutParams(0,Ui.dp(a,43),1f);sendLp.leftMargin=Ui.dp(a,9);actions.addView(send,sendLp);LinearLayout.LayoutParams actionsLp=new LinearLayout.LayoutParams(-1,Ui.dp(a,43));actionsLp.topMargin=Ui.dp(a,10);card.addView(actions,actionsLp);
        ScrollView scroll=new ScrollView(a);scroll.setClickable(true);scroll.addView(card);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Ui.dp(a,350),-2);lp.gravity=Gravity.CENTER;overlay.addView(scroll,lp);installKeyboardAwareHeight(overlay,scroll,a,330);overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));registerGestureBack(a,overlay);raiseOverlay(overlay,a,ELEVATION_DIALOG_DP+30f);
    }

    private static String prettyPbJson(String value){
        if(value==null||value.trim().length()==0)return "";
        try{return new org.json.JSONObject(value).toString(2);}catch(Throwable ignored){return value;}
    }

    /** 穿越火线/大众点评/地下城/卡噗/王者荣耀的统一 JSON 编辑构造页。 */
    private static void showArkBusinessCard(final Activity a, String name, final String type) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_ARK_BUSINESS); overlay.setBackgroundColor(0xD0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a)); Ui.pad(card, a, 16, 13, 16, 15);
        LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, name, 17, Ui.TEXT_1, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false); close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {@Override public void onClick(View v){removeOverlay(decor,overlay);}});
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36))); card.addView(head);
        final EditText editor = arkTemplateInput(a, "Ark JSON", true);
        final String[] presets = ArkBusinessCards.presetNames(type);
        TextView preset = localTextAction(a, presets.length > 1 ? "选择预设 ▾" : "使用默认预设", false);
        preset.setGravity(Gravity.CENTER);
        preset.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            if (presets.length == 1) { editor.setText(readableArkJson(ArkBusinessCards.preset(type, 0))); return; }
            showArkPresetChooser(a, editor, type, presets);
        }});
        card.addView(preset, new LinearLayout.LayoutParams(-1, Ui.dp(a, 40)));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, Ui.dp(a, 390)); ep.topMargin=Ui.dp(a,8);
        card.addView(editor, ep);
        LinearLayout actions = new LinearLayout(a); actions.setGravity(Gravity.CENTER);
        TextView clear = localTextAction(a, "清空", false); clear.setGravity(Gravity.CENTER);
        clear.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){editor.setText("");}});
        TextView send = localTextAction(a, "发送", true); send.setGravity(Gravity.CENTER);
        send.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){
            try { new org.json.JSONObject(editor.getText().toString()); }
            catch(Throwable e){android.widget.Toast.makeText(a,"JSON 代码错误",android.widget.Toast.LENGTH_SHORT).show();return;}
            ArkBusinessCards.send(type, editor.getText().toString(), new TuwenArk.Callback(){
                @Override public void done(boolean ok,String message){android.widget.Toast.makeText(a,message,android.widget.Toast.LENGTH_SHORT).show();if(ok)removeOverlay(decor,overlay);}
            });
        }});
        LinearLayout.LayoutParams buttonLp = new LinearLayout.LayoutParams(0,Ui.dp(a,43),1f);
        actions.addView(clear, buttonLp);
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(0,Ui.dp(a,43),1f); sendLp.leftMargin=Ui.dp(a,8);
        actions.addView(send,sendLp);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1,Ui.dp(a,43));sp.topMargin=Ui.dp(a,9);card.addView(actions,sp);
        ScrollView cardScroll=new ScrollView(a);cardScroll.setFillViewport(false);
        cardScroll.setClipToPadding(false);cardScroll.setClickable(true);cardScroll.addView(card);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Ui.dp(a,360),-2);lp.gravity=Gravity.CENTER;
        overlay.addView(cardScroll,lp);installKeyboardAwareHeight(overlay,cardScroll,a,390);overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});
        decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));registerGestureBack(a,overlay);raiseOverlay(overlay,a,ELEVATION_DIALOG_DP+20f);
    }

    private static void showArkPresetChooser(final Activity a, final EditText editor,
                                             final String type, String[] names) {
        final ViewGroup decor=(ViewGroup)a.getWindow().getDecorView();final FrameLayout overlay=new FrameLayout(a);
        overlay.setBackgroundColor(0xD8000000);overlay.setClickable(true);LinearLayout card=new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);card.setClickable(true);card.setBackground(Ui.round(Ui.SURFACE,18,Ui.LINE,1.2f,a));Ui.pad(card,a,16,14,16,14);
        card.addView(Ui.text(a,"选择预设",16,Ui.TEXT_1,true));
        for(int i=0;i<names.length;i++){final int index=i;TextView row=localTextAction(a,names[i],false);row.setGravity(Gravity.CENTER_VERTICAL);row.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){editor.setText(readableArkJson(ArkBusinessCards.preset(type,index)));removeOverlay(decor,overlay);}});LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,Ui.dp(a,42));rp.topMargin=Ui.dp(a,7);card.addView(row,rp);}
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Ui.dp(a,330),-2);lp.gravity=Gravity.CENTER;overlay.addView(card,lp);
        overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));raiseOverlay(overlay,a,ELEVATION_DIALOG_DP+60f);
    }

    private static void showArkJsonPreview(final Activity a, final EditText editor,
                                           String name, final String json) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_ARK_PREVIEW);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_ARK_PREVIEW);
        overlay.setBackgroundColor(0xD8000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 16, 14, 16, 15);
        card.setClickable(true);
        card.addView(Ui.text(a, name, 16, Ui.TEXT_1, true));
        final String clean = readableArkJson(json);
        TextView content = Ui.mono(a, clean.length() == 0 ? "暂无数据" : clean, 10.5f,
                clean.length() == 0 ? Ui.TEXT_3 : Ui.TEXT_1);
        content.setTextIsSelectable(true);
        content.setBackground(Ui.round(Ui.BG_DEEP, 11, Ui.LINE_DIM, 1f, a));
        Ui.pad(content, a, 11, 9, 11, 9);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(content);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 360));
        scrollLp.topMargin = Ui.dp(a, 9);
        card.addView(scroll, scrollLp);
        TextView action = localTextAction(a, clean.length() == 0 ? "关闭" : "使用此模板", true);
        action.setGravity(Gravity.CENTER);
        action.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (clean.length() > 0) editor.setText(clean);
                removeOverlay(decor, overlay);
                View templates = decor.findViewWithTag(TAG_ARK_TEMPLATES);
                if (templates != null) removeOverlay(decor, templates);
            }
        });
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 43));
        actionLp.topMargin = Ui.dp(a, 10);
        card.addView(action, actionLp);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 350), -2);
        lp.gravity = Gravity.CENTER;
        overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 100f);
    }

    private static void showArkImagePreview(final Activity a, String name, String assetName) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_ARK_PREVIEW);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_ARK_PREVIEW);
        overlay.setBackgroundColor(0xD8000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 16, 14, 16, 15);
        card.setClickable(true);
        card.addView(Ui.text(a, name + " · 示例图", 16, Ui.TEXT_1, true));
        if (assetName == null || assetName.length() == 0) {
            TextView empty = Ui.text(a, "暂无数据", 14, Ui.TEXT_3, false);
            empty.setGravity(Gravity.CENTER);
            card.addView(empty, new LinearLayout.LayoutParams(-1, Ui.dp(a, 280)));
        } else {
            android.widget.ImageView image = new android.widget.ImageView(a);
            try {
                if (assetName.startsWith("cfg:")) {
                    String encoded = Cfg.value(assetName.substring(4), "");
                    byte[] bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT);
                    image.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                } else {
                    java.io.InputStream stream = ArkTemplates.openImage(a, assetName);
                    image.setImageBitmap(android.graphics.BitmapFactory.decodeStream(stream));
                    stream.close();
                }
            } catch (Throwable ignored) { }
            image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            image.setBackground(Ui.round(Ui.BG_DEEP, 11, Ui.LINE_DIM, 1f, a));
            LinearLayout.LayoutParams imageLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 410));
            imageLp.topMargin = Ui.dp(a, 9);
            card.addView(image, imageLp);
        }
        TextView close = localTextAction(a, "关闭", true);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 43));
        closeLp.topMargin = Ui.dp(a, 10);
        card.addView(close, closeLp);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 350), -2);
        lp.gravity = Gravity.CENTER;
        overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 100f);
    }

    /** 新增用户模板。名称与 JSON 必填，示例图通过轻量代理 Activity 选择。 */
    private static void showAddArkTemplate(final Activity a, final EditText builderEditor) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_ARK_ADD);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_ARK_ADD);
        overlay.setBackgroundColor(0xD8000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 16, 14, 16, 15);
        card.setClickable(true);
        card.addView(Ui.text(a, "添加 Ark 模板", 17, Ui.TEXT_1, true));

        final EditText name = arkTemplateInput(a, "模板名称（必填）", false);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 46));
        nameLp.topMargin = Ui.dp(a, 10);
        card.addView(name, nameLp);
        final EditText json = arkTemplateInput(a, "JSON 代码（必填）", true);
        final boolean[] normalizing = new boolean[]{false};
        json.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(android.text.Editable value) {
                if (normalizing[0] || value == null || value.toString().indexOf("\\/") < 0) return;
                String clean = normalizeArkJson(value.toString());
                int cursor = json.getSelectionStart();
                normalizing[0] = true;
                json.setText(clean);
                json.setSelection(Math.max(0, Math.min(clean.length(), cursor)));
                normalizing[0] = false;
            }
        });
        LinearLayout.LayoutParams jsonLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 245));
        jsonLp.topMargin = Ui.dp(a, 8);
        card.addView(json, jsonLp);

        final String imageKey = "ark_template_image_" + System.currentTimeMillis();
        TextView chooseImage = localTextAction(a, "选择示例图（选填）", false);
        chooseImage.setGravity(Gravity.CENTER);
        chooseImage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    HostImagePicker.pick(a, imageKey);
                } catch (Throwable error) {
                    android.widget.Toast.makeText(a, "无法打开图片选择器", android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams imageLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 40));
        imageLp.topMargin = Ui.dp(a, 8);
        card.addView(chooseImage, imageLp);

        LinearLayout actions = new LinearLayout(a);
        TextView cancel = localTextAction(a, "取消", false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        TextView save = localTextAction(a, "保存模板", true);
        save.setGravity(Gravity.CENTER);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String title = name.getText().toString().trim();
                String code = normalizeArkJson(json.getText().toString()).trim();
                if (title.length() == 0 || code.length() == 0) {
                    android.widget.Toast.makeText(a, "名称和 JSON 代码不能为空", android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    new org.json.JSONObject(code);
                    org.json.JSONArray custom;
                    try { custom = new org.json.JSONArray(Cfg.value("ark_custom_templates", "[]")); }
                    catch (Throwable ignored) { custom = new org.json.JSONArray(); }
                    org.json.JSONObject item = new org.json.JSONObject();
                    item.put("name", title);
                    item.put("json", code);
                    org.json.JSONArray images = new org.json.JSONArray();
                    if (Cfg.value(imageKey, "").length() > 0) images.put("cfg:" + imageKey);
                    item.put("images", images);
                    custom.put(item);
                    Cfg.setValue("ark_custom_templates", custom.toString());
                    removeOverlay(decor, overlay);
                    View templates = decor.findViewWithTag(TAG_ARK_TEMPLATES);
                    if (templates != null) removeOverlay(decor, templates);
                    showArkTemplates(a, builderEditor);
                    android.widget.Toast.makeText(a, "模板已添加", android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable error) {
                    android.widget.Toast.makeText(a, "JSON 无效：" + error.getMessage(), android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 43), 0.4f);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 43), 0.6f);
        saveLp.leftMargin = Ui.dp(a, 8);
        actions.addView(cancel, cancelLp);
        actions.addView(save, saveLp);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
        actionsLp.topMargin = Ui.dp(a, 10);
        card.addView(actions, actionsLp);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 350), -2);
        lp.gravity = Gravity.CENTER;
        overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 150f);
    }

    private static EditText arkTemplateInput(Context context, String hint, boolean multiline) {
        EditText input = new EditText(context);
        input.setHint(hint);
        input.setHintTextColor(Ui.TEXT_3);
        input.setTextColor(Ui.TEXT_1);
        input.setTextSize(multiline ? 11 : 13);
        input.setGravity(multiline ? Gravity.TOP | Gravity.LEFT : Gravity.CENTER_VERTICAL);
        input.setSingleLine(!multiline);
        input.setInputType(InputType.TYPE_CLASS_TEXT | (multiline
                ? InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS : 0));
        if (multiline) input.setTypeface(android.graphics.Typeface.MONOSPACE);
        input.setBackground(Ui.round(Ui.BG_DEEP, 11, Ui.LINE_DIM, 1f, context));
        Ui.pad(input, context, 11, 8, 11, 8);
        return input;
    }

    /** Ark 长按菜单的 Zero UI 解析页。 */
    public static void showCardParser(final Activity a, final Object record, String rawJson) {
        showCardParser(a,record,rawJson,"Ark");
    }

    public static void showCardParser(final Activity a, final Object record, String rawJson, final String cardType) {
        if (a == null || a.isFinishing() || rawJson == null) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_CARD_PARSER);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_CARD_PARSER);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);
        final boolean pb="PB".equals(cardType);
        final String raw = pb?rawJson:normalizeArkJson(rawJson);
        final String pretty = pb?prettyPbJson(raw):readableArkJson(raw);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 15, 18, 16);
        card.setClickable(true);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "卡片解析", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        card.addView(head);
        TextView hint = Ui.text(a, "卡片类型："+cardType+(pb?"":" · Ark JSON"),
                11, Ui.TEXT_3, false);
        hint.setPadding(0, 0, 0, Ui.dp(a, 8));
        card.addView(hint);
        TextView content = Ui.mono(a, pretty, 11, Ui.TEXT_1);
        content.setTextIsSelectable(true);
        content.setGravity(Gravity.TOP | Gravity.LEFT);
        content.setBackground(Ui.round(Ui.BG_DEEP, 12, Ui.LINE_DIM, 1f, a));
        Ui.pad(content, a, 12, 10, 12, 10);
        ScrollView jsonScroll = new ScrollView(a);
        jsonScroll.addView(content);
        card.addView(jsonScroll, new LinearLayout.LayoutParams(-1, Ui.dp(a, 290)));

        LinearLayout actions = new LinearLayout(a);
        TextView copy = localTextAction(a, "复制 JSON", false);
        copy.setGravity(Gravity.CENTER);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        a.getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText(cardType+" JSON", pretty));
                android.widget.Toast.makeText(a, "已复制", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        TextView send = localTextAction(a, "发送到当前会话", true);
        send.setGravity(Gravity.CENTER);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    if(pb)Hooks.sendPbElementCurrent(raw);else ArkBuilder.send(a, raw, ArkBuilder.chatType(record),
                            ArkBuilder.peerUid(record), ArkBuilder.guildId(record));
                    removeOverlay(decor, overlay);
                    android.widget.Toast.makeText(a, "已交给 QQ 发送，请以对方实际收到为准",
                            android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable error) {
                    android.widget.Toast.makeText(a, "发送失败：" + error.getMessage(),
                            android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 0.4f);
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 0.6f);
        sendLp.leftMargin = Ui.dp(a, 8);
        actions.addView(copy, copyLp);
        actions.addView(send, sendLp);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
        actionsLp.topMargin = Ui.dp(a, 12);
        card.addView(actions, actionsLp);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 350), -2);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static String normalizeArkJson(String source) {
        if (source == null || source.length() == 0) return "";
        StringBuilder clean = new StringBuilder(source.length());
        for (int i = 0; i < source.length(); i++) {
            char current = source.charAt(i);
            if (current != '\\') {
                clean.append(current);
                continue;
            }
            int end = i;
            while (end < source.length() && source.charAt(end) == '\\') end++;
            if (end < source.length() && source.charAt(end) == '/') {
                clean.append('/');
                i = end;
            } else {
                while (i < end) {
                    clean.append('\\');
                    i++;
                }
                i--;
            }
        }
        return clean.toString();
    }

    /** 展示/复制专用：清理斜杠转义，并展开字符串中再次嵌套的 JSON。 */
    private static String readableArkJson(String source) {
        String clean = normalizeArkJson(source).trim();
        if (clean.length() == 0) return "";
        try {
            Object root = clean.charAt(0) == '['
                    ? new org.json.JSONArray(clean) : new org.json.JSONObject(clean);
            expandNestedJson(root);
            String formatted = root instanceof org.json.JSONArray
                    ? ((org.json.JSONArray) root).toString(2)
                    : ((org.json.JSONObject) root).toString(2);
            // JSONObject 会把字符串字段中残留的反斜杠再次编码；格式化完成后
            // 再清理一次，保证界面选择复制和“复制 JSON”按钮得到的都是普通 /。
            return normalizeArkJson(formatted);
        } catch (Throwable ignored) {
            return clean;
        }
    }

    private static void expandNestedJson(Object value) throws Throwable {
        if (value instanceof org.json.JSONObject) {
            org.json.JSONObject object = (org.json.JSONObject) value;
            java.util.Iterator<String> keys = object.keys();
            java.util.ArrayList<String> names = new java.util.ArrayList<String>();
            while (keys.hasNext()) names.add(keys.next());
            for (String key : names) {
                Object child = object.opt(key);
                Object expanded = expandJsonString(child);
                if (expanded != child) object.put(key, expanded);
                expandNestedJson(expanded);
            }
        } else if (value instanceof org.json.JSONArray) {
            org.json.JSONArray array = (org.json.JSONArray) value;
            for (int i = 0; i < array.length(); i++) {
                Object child = array.opt(i);
                Object expanded = expandJsonString(child);
                if (expanded != child) array.put(i, expanded);
                expandNestedJson(expanded);
            }
        }
    }

    private static Object expandJsonString(Object value) {
        if (!(value instanceof String)) return value;
        String text = normalizeArkJson((String) value).trim();
        try {
            if (text.startsWith("{") && text.endsWith("}")) return new org.json.JSONObject(text);
            if (text.startsWith("[") && text.endsWith("]")) return new org.json.JSONArray(text);
        } catch (Throwable ignored) { }
        return normalizeArkJson((String) value);
    }

    private static int countEscapedSlashes(String source) {
        int count = 0;
        if (source == null) return 0;
        for (int i = 0; i < source.length(); i++) {
            if (source.charAt(i) != '\\') continue;
            int start = i;
            while (i < source.length() && source.charAt(i) == '\\') i++;
            if (i < source.length() && source.charAt(i) == '/') count += i - start;
        }
        return count;
    }

    /** 群快捷栏脚本的 Zero UI 内置版；设置页入口不记忆群号，群内入口带当前群号。 */
    private static void showTranslatorSettings(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_TRANSLATOR) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_TRANSLATOR);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 15, 18, 16);
        card.setClickable(true);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "翻译机参数", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        card.addView(head);
        TextView sub = Ui.text(a, "输入“标记 + 内容”后发送；仅匹配开头，不影响普通消息",
                11, Ui.TEXT_3, false);
        sub.setPadding(0, 0, 0, Ui.dp(a, 7));
        card.addView(sub);

        final EditText marker = shortcutInput(a, card, "前缀标记",
                Cfg.value("translator_marker", "fy"), "例如 fy、#、￥、eng、abc", false);
        TextView languageLabel = Ui.text(a, "目标语言", 11, Ui.TEXT_2, true);
        languageLabel.setPadding(Ui.dp(a, 2), Ui.dp(a, 12), 0, Ui.dp(a, 6));
        card.addView(languageLabel);
        final LinearLayout choices = new LinearLayout(a);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        final String[] codes = new String[]{"ja", "en", "ru"};
        final String[] labels = new String[]{"日语", "英语", "俄罗斯语"};
        final TextView[] optionViews = new TextView[codes.length];
        final String[] selected = new String[]{Cfg.value("translator_language", "en")};
        for (int i = 0; i < codes.length; i++) {
            final int index = i;
            TextView option = Ui.text(a, labels[i], 12, Ui.TEXT_2, true);
            option.setGravity(Gravity.CENTER);
            option.setBackground(Ui.round(codes[i].equals(selected[0]) ? Ui.ACCENT_SOFT : Ui.BG_DEEP,
                    9, codes[i].equals(selected[0]) ? Ui.ACCENT : Ui.LINE_DIM, 1f, a));
            option.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selected[0] = codes[index];
                    for (int j = 0; j < optionViews.length; j++) if (optionViews[j] != null)
                        optionViews[j].setBackground(Ui.round(j == index ? Ui.ACCENT_SOFT : Ui.BG_DEEP,
                                9, j == index ? Ui.ACCENT : Ui.LINE_DIM, 1f, a));
                }
            });
            optionViews[i] = option;
            LinearLayout.LayoutParams optionLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 40), 1f);
            if (i > 0) optionLp.leftMargin = Ui.dp(a, 7);
            choices.addView(option, optionLp);
        }
        card.addView(choices);

        TextView example = Ui.text(a, "示例：标记为 fy、语言为英语时，发送 fy你好 → Hello",
                11, Ui.TEXT_3, false);
        example.setPadding(Ui.dp(a, 2), Ui.dp(a, 11), 0, 0);
        card.addView(example);
        TextView provider = Ui.text(a, "腾讯、百度和备用线路并发请求，自动采用首个有效结果",
                10.5f, Ui.TEXT_3, false);
        provider.setPadding(Ui.dp(a, 2), Ui.dp(a, 4), 0, 0);
        card.addView(provider);

        TextView save = localTextAction(a, "保存参数", true);
        save.setGravity(Gravity.CENTER);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String value = marker.getText().toString();
                if (value.length() == 0) {
                    android.widget.Toast.makeText(a, "前缀标记不能为空",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                Cfg.setValue("translator_marker", value);
                Cfg.setValue("translator_language", selected[0]);
                android.widget.Toast.makeText(a, "翻译机参数已保存",
                        android.widget.Toast.LENGTH_SHORT).show();
                removeOverlay(decor, overlay);
            }
        });
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 44));
        saveLp.topMargin = Ui.dp(a, 15);
        card.addView(save, saveLp);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 342), -2);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    public static void showGroupShortcut(final Activity a, String contextualGroup) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_GROUP_SHORTCUT) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_GROUP_SHORTCUT);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 15, 18, 16);
        card.setClickable(true);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "群快捷栏自定义", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        card.addView(head);
        TextView sub = Ui.text(a, "保存后实时刷新群底部快捷栏；需要群主或管理员权限",
                11, Ui.TEXT_3, false);
        sub.setPadding(0, 0, 0, Ui.dp(a, 8));
        card.addView(sub);

        final EditText group = shortcutInput(a, card, "目标群号",
                contextualGroup == null ? "" : contextualGroup, "填写 QQ 群号", true);
        final EditText title = shortcutInput(a, card, "按钮名称", "哔哩哔哩",
                "快捷栏显示的文字", false);
        final EditText icon = shortcutInput(a, card, "图标图片直链 (URL)",
                "https://miniapp.gtimg.cn/public/appicon/51f90239b78a2e4994c11215f4c4ba15_200.jpg",
                "填入可公开访问的 png/jpg/webp 直链", false);
        final EditText jump = shortcutInput(a, card, "跳转链接 (Scheme/URL)",
                "mqqapi://microapp/open?url=https://m.q.qq.com/a/p/1109937557",
                "支持 mqqapi:// 或 https://", false);
        TextView advanced = Ui.text(a,
                "图标由图片 URL 决定；AppID 只是快捷入口的唯一标识，用于覆盖和去重，"
                        + "不决定图标，也不要求注册小程序。简介供 QQ 管理页/服务端识别，"
                        + "9.3.15 聊天底栏不显示。",
                10.5f, Ui.TEXT_3, false);
        advanced.setPadding(Ui.dp(a, 2), Ui.dp(a, 10), 0, 0);
        card.addView(advanced);
        final EditText desc = shortcutInput(a, card, "简介描述 (选填)", "快捷入口",
                "不在聊天底栏显示", false);
        final EditText appId = shortcutInput(a, card, "AppID (新建时可留空)",
                Cfg.value("group_shortcut_last_appid", ""),
                "保存后自动记住；覆盖修改时保持不变", false);

        final TextView submit = localTextAction(a, "保存并生效", true);
        submit.setGravity(Gravity.CENTER);
        submit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String groupText = group.getText().toString().trim();
                final String titleText = title.getText().toString().trim();
                final String iconText = icon.getText().toString().trim();
                final String jumpText = jump.getText().toString().trim();
                final String descText = desc.getText().toString().trim();
                String idText = appId.getText().toString().trim();
                if (groupText.length() == 0 || titleText.length() == 0
                        || iconText.length() == 0 || jumpText.length() == 0) {
                    android.widget.Toast.makeText(a, "基础参数请填写完整",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                final long groupCode;
                try { groupCode = Long.parseLong(groupText); }
                catch (Throwable e) {
                    android.widget.Toast.makeText(a, "群号格式不正确",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                if (idText.length() == 0) idText = String.valueOf(System.currentTimeMillis())
                        + (100 + new java.util.Random().nextInt(900));
                appId.setText(idText);
                Cfg.setValue("group_shortcut_last_appid", idText);
                submit.setEnabled(false);
                submit.setText("正在保存…");
                final String finalId = idText;
                GroupShortcut.save(groupCode, finalId, titleText, iconText, jumpText, descText,
                        new GroupShortcut.Callback() {
                            @Override public void done(final boolean ok, final String message) {
                                a.runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        submit.setEnabled(true);
                                        submit.setText("保存并生效");
                                        android.widget.Toast.makeText(a, message,
                                                android.widget.Toast.LENGTH_SHORT).show();
                                        if (ok) removeOverlay(decor, overlay);
                                    }
                                });
                            }
                        });
            }
        });
        LinearLayout.LayoutParams submitLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 44));
        submitLp.topMargin = Ui.dp(a, 15);
        card.addView(submit, submitLp);

        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.addView(card);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 342),
                (int) (a.getResources().getDisplayMetrics().heightPixels * 0.82f));
        lp.gravity = Gravity.CENTER;
        overlay.addView(scroll, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static EditText shortcutInput(Activity a, LinearLayout parent, String label,
                                          String value, String hint, boolean number) {
        TextView labelView = Ui.text(a, label, 11, Ui.TEXT_2, true);
        labelView.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), 0, Ui.dp(a, 5));
        parent.addView(labelView);
        EditText input = new EditText(a);
        input.setText(value);
        input.setHint(hint);
        input.setTextColor(Ui.TEXT_1);
        input.setHintTextColor(Ui.TEXT_3);
        input.setTextSize(12);
        input.setSingleLine(true);
        input.setInputType(number ? InputType.TYPE_CLASS_NUMBER
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setBackground(Ui.round(Ui.BG_DEEP, 9, Ui.LINE_DIM, 1f, a));
        input.setPadding(Ui.dp(a, 11), Ui.dp(a, 8), Ui.dp(a, 11), Ui.dp(a, 8));
        parent.addView(input, new LinearLayout.LayoutParams(-1, Ui.dp(a, 42)));
        return input;
    }

    private static void showClearMenuConfirm(final Activity a, final boolean bubble,
                                             final LinearLayout list, final TextView empty) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_CONFIRM_CLEAR) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_CONFIRM_CLEAR);
        overlay.setBackgroundColor(0xA8000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 16, Ui.LINE, 1f, a));
        Ui.pad(card, a, 18, 17, 18, 16);
        card.setClickable(true);
        card.addView(Ui.text(a, "全部移除", 17, Ui.TEXT_1, true));
        TextView message = Ui.text(a, "确认移除当前菜单里的全部功能？功能本身不会被关闭。",
                12, Ui.TEXT_2, false);
        message.setPadding(0, Ui.dp(a, 7), 0, Ui.dp(a, 16));
        card.addView(message);
        LinearLayout buttons = new LinearLayout(a);
        buttons.setGravity(Gravity.END);
        TextView cancel = confirmAction(a, "取消", false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        buttons.addView(cancel);
        TextView confirm = confirmAction(a, "确认移除", true);
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Cfg.clearMenu(bubble);
                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);
                    if (child != empty) child.setVisibility(View.GONE);
                }
                empty.setVisibility(View.VISIBLE);
                removeOverlay(decor, overlay);
            }
        });
        LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(-2, Ui.dp(a, 38));
        confirmLp.leftMargin = Ui.dp(a, 8);
        buttons.addView(confirm, confirmLp);
        card.addView(buttons);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 330), -2);
        lp.gravity = Gravity.CENTER;
        overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static TextView confirmAction(Activity a, String text, boolean accent) {
        TextView view = Ui.text(a, text, 13, accent ? Color.WHITE : Ui.TEXT_2, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(Ui.dp(a, 15), 0, Ui.dp(a, 15), 0);
        view.setBackground(Ui.round(accent ? Ui.ACCENT : Ui.SURFACE_2, 10,
                accent ? Ui.ACCENT : Ui.LINE_DIM, 1f, a));
        return view;
    }

    /** 快捷菜单底部的归口行：进设置页里那张完整的 Zero 主页。 */
    private static View buildHomeEntry(final Activity a, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.round(Ui.SURFACE_2, 12, Ui.LINE, 1f, a));
        Ui.pad(row, a, 14, 0, 12, 0);
        TextView label = Ui.text(a, "进入 Proxy 主页", 14, Ui.TEXT_1, true);
        label.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        TextView arrow = Ui.text(a, "›", 20, Ui.TEXT_3, false);
        arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(a, 24),
                LinearLayout.LayoutParams.MATCH_PARENT));
        row.setOnClickListener(click);
        return row;
    }

    /** Zero 主题的复读参数弹层，替代系统 AlertDialog。 */
    public static void showRepeatSettings(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_REPEAT_SETTINGS) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_REPEAT_SETTINGS);
        overlay.setBackgroundColor(0xB8000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 16, Ui.LINE, 1f, a));
        Ui.pad(card, a, 18, 16, 18, 16);
        card.setClickable(true);
        card.addView(Ui.text(a, "复读方式", 17, Ui.TEXT_1, true));
        LinearLayout modes = new LinearLayout(a);
        TextView buttonMode = localTextAction(a, "按钮方式",
                !"menu".equals(Cfg.value("repeat_trigger", "button")));
        TextView menuMode = localTextAction(a, "长按方式",
                "menu".equals(Cfg.value("repeat_trigger", "button")));
        buttonMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Cfg.setValue("repeat_trigger", "button");
                Hooks.refreshRepeatComponents();
                removeOverlay(decor, overlay);
            }
        });
        menuMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Cfg.setValue("repeat_trigger", "menu");
                Hooks.refreshRepeatComponents();
                removeOverlay(decor, overlay);
            }
        });
        modes.addView(buttonMode, new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f));
        LinearLayout.LayoutParams menuModeLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f);
        menuModeLp.leftMargin = Ui.dp(a, 8);
        modes.addView(menuMode, menuModeLp);
        card.addView(modes);

        TextView iconTitle = Ui.text(a, "按钮图标", 13, Ui.TEXT_2, true);
        iconTitle.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 8));
        card.addView(iconTitle);

        View useDefault = repeatSettingAction(a, defaultRepeatIcon(a),
                "默认模块 Logo", "使用 Zero 默认图标");
        useDefault.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Cfg.setValue("repeat_icon_b64", "");
                Hooks.refreshRepeatIcons();
                removeOverlay(decor, overlay);
            }
        });
        card.addView(useDefault);

        View choose = repeatSettingAction(a, customRepeatIcon(),
                "用户选择的图片", "从相册选择并裁成圆形");
        choose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.Intent intent = new android.content.Intent();
                    intent.setClassName("com.zero.qqmod",
                            "com.zero.qqmod.RepeatIconActivity");
                    a.startActivity(intent);
                    removeOverlay(decor, overlay);
                } catch (Throwable t) {
                    android.widget.Toast.makeText(a, "无法打开图片选择器",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams chooseLp = new LinearLayout.LayoutParams(-1, -2);
        chooseLp.topMargin = Ui.dp(a, 8);
        card.addView(choose, chooseLp);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                Ui.dp(a, 320), FrameLayout.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    /** Zero 主题的本地消息文本编辑层。 */
    public static void showLocalTextEditor(final Activity a, final Object record) {
        if (a == null || a.isFinishing() || record == null) return;
        final java.util.LinkedHashMap<Integer, String> texts = Hooks.collectEditableTexts(record);
        if (texts.isEmpty()) return;
        final long msgId;
        try { msgId = Hooks.msgIdOf(record); }
        catch (Throwable t) { return; }
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_LOCAL_TEXT_EDITOR) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_LOCAL_TEXT_EDITOR);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 16, 18, 16);
        card.setClickable(true);
        card.addView(Ui.text(a, "修改本地文本", 17, Ui.TEXT_1, true));
        TextView hint = Ui.text(a, "只改变本机显示，滑动消息或重新进入聊天后刷新",
                11, Ui.TEXT_3, false);
        hint.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 14));
        card.addView(hint);

        final java.util.LinkedHashMap<Integer, EditText> inputs =
                new java.util.LinkedHashMap<Integer, EditText>();
        int number = 1;
        for (java.util.Map.Entry<Integer, String> entry : texts.entrySet()) {
            TextView label = Ui.text(a, "文本 " + number, 11, Ui.TEXT_3, false);
            label.setPadding(0, number == 1 ? 0 : Ui.dp(a, 10), 0, Ui.dp(a, 5));
            card.addView(label);
            EditText input = new EditText(a);
            input.setText(entry.getValue());
            input.setTextColor(Ui.TEXT_1);
            input.setHintTextColor(Ui.TEXT_3);
            input.setTextSize(13);
            input.setMinLines(1);
            input.setMaxLines(4);
            input.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE_DIM, 1.2f, a));
            input.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
            card.addView(input, new LinearLayout.LayoutParams(-1, -2));
            inputs.put(entry.getKey(), input);
            number++;
        }

        LinearLayout actions = new LinearLayout(a);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, Ui.dp(a, 16), 0, 0);
        TextView cancel = localTextAction(a, "取消", false);
        TextView save = localTextAction(a, "保存", true);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                java.util.LinkedHashMap<Integer, String> changed =
                        new java.util.LinkedHashMap<Integer, String>();
                for (java.util.Map.Entry<Integer, EditText> input : inputs.entrySet()) {
                    changed.put(input.getKey(), input.getValue().getText().toString());
                }
                Hooks.saveLocalTextChanges(msgId, changed);
                removeOverlay(decor, overlay);
                android.widget.Toast.makeText(a, "已更改，重进聊天刷新",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        actions.addView(cancel, new LinearLayout.LayoutParams(Ui.dp(a, 72), Ui.dp(a, 40)));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                Ui.dp(a, 72), Ui.dp(a, 40));
        saveLp.leftMargin = Ui.dp(a, 8);
        actions.addView(save, saveLp);
        card.addView(actions);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                Ui.dp(a, 332), FrameLayout.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static TextView localTextAction(Activity a, String label, boolean primary) {
        TextView action = Ui.text(a, label, 13, primary ? Ui.ACCENT_INK : Ui.TEXT_2, true);
        action.setGravity(Gravity.CENTER);
        action.setBackground(Ui.round(primary ? Ui.ACCENT : Ui.SURFACE_2,
                10, primary ? Ui.ACCENT : Ui.LINE, 1f, a));
        return action;
    }

    private static View repeatSettingAction(Activity a, android.graphics.drawable.Drawable icon,
                                            String title, String subtitle) {
        LinearLayout action = new LinearLayout(a);
        action.setOrientation(LinearLayout.HORIZONTAL);
        action.setGravity(Gravity.CENTER_VERTICAL);
        action.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        action.setBackground(Ui.round(Ui.SURFACE_2, 10, Ui.LINE, 1f, a));
        android.widget.ImageView preview = new android.widget.ImageView(a);
        preview.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        preview.setImageDrawable(icon);
        preview.setClipToOutline(true);
        preview.setBackground(Ui.round(Ui.SURFACE, 22, Ui.LINE, 1f, a));
        action.addView(preview, new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44)));
        LinearLayout words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(Ui.dp(a, 12), 0, 0, 0);
        words.addView(Ui.text(a, title, 14, Ui.TEXT_1, true));
        TextView sub = Ui.text(a, subtitle, 11, Ui.TEXT_3, false);
        sub.setPadding(0, Ui.dp(a, 3), 0, 0);
        words.addView(sub);
        action.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        return action;
    }

    private static android.graphics.drawable.Drawable defaultRepeatIcon(Activity a) {
        try {
            Context module = a.createPackageContext("com.zero.qqmod",
                    Context.CONTEXT_IGNORE_SECURITY);
            android.content.pm.ApplicationInfo info = module.getApplicationInfo();
            return module.getResources().getDrawable(info.icon, module.getTheme());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static android.graphics.drawable.Drawable customRepeatIcon() {
        try {
            String encoded = Cfg.value("repeat_icon_b64", "");
            if (encoded == null || encoded.length() == 0) return null;
            byte[] bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT);
            android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(
                    bytes, 0, bytes.length);
            return bitmap == null ? null : new android.graphics.drawable.BitmapDrawable(
                    Cfg.ctx().getResources(), bitmap);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void showImageControllerSettings(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        final String tag = "zero_image_controller_settings";
        if (decor.findViewWithTag(tag) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(tag);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 16, 18, 16);
        card.setClickable(true);
        card.addView(Ui.text(a, "图片控制器", 17, Ui.TEXT_1, true));

        LinearLayout fixedRow = new LinearLayout(a);
        fixedRow.setGravity(Gravity.CENTER_VERTICAL);
        fixedRow.addView(Ui.text(a, "固定选图尺寸", 14, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f));
        final ToggleView fixedToggle = new ToggleView(a);
        fixedToggle.setOn("1".equals(Cfg.value("image_controller_fixed", "0")));
        fixedRow.addView(fixedToggle, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 23)));
        card.addView(fixedRow);

        LinearLayout directRow = new LinearLayout(a);
        directRow.setGravity(Gravity.CENTER_VERTICAL);
        directRow.addView(Ui.text(a, "直接发送", 14, Ui.TEXT_1, true), new LinearLayout.LayoutParams(0, Ui.dp(a, 48), 1f));
        final ToggleView directToggle = new ToggleView(a);
        directToggle.setOn(fixedToggle.isOn()
                && "1".equals(Cfg.value("image_controller_direct", "0")));
        directRow.addView(directToggle, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 23)));
        card.addView(directRow);
        fixedToggle.setOnChange(new ToggleView.OnChange() {
            @Override public void onChange(boolean on) {
                Cfg.setValue("image_controller_fixed", on ? "1" : "0");
                if (!on) {
                    directToggle.setOn(false);
                    Cfg.setValue("image_controller_direct", "0");
                }
            }
        });
        directToggle.setOnChange(new ToggleView.OnChange() {
            @Override public void onChange(boolean on) {
                if (on && !fixedToggle.isOn()) {
                    directToggle.setOn(false);
                    android.widget.Toast.makeText(a, "请先开启固定选图尺寸",
                            android.widget.Toast.LENGTH_SHORT).show();
                    Cfg.setValue("image_controller_direct", "0");
                    return;
                }
                Cfg.setValue("image_controller_direct", on ? "1" : "0");
            }
        });

        final EditText px = new EditText(a);
        px.setText(String.valueOf(Cfg.valueInt("image_controller_px", 240)));
        px.setHint("固定最长边 px，例如 240");
        px.setTextSize(13);
        px.setTextColor(Ui.TEXT_1);
        px.setHintTextColor(Ui.TEXT_3);
        px.setSingleLine(true);
        px.setInputType(InputType.TYPE_CLASS_NUMBER);
        px.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE_DIM, 1.2f, a));
        Ui.pad(px, a, 12, 10, 12, 10);
        card.addView(px, new LinearLayout.LayoutParams(-1, Ui.dp(a, 46)));

        TextView save = localTextAction(a, "保存", true);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 43));
        saveLp.topMargin = Ui.dp(a, 10);
        card.addView(save, saveLp);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int value;
                try { value = Integer.parseInt(px.getText().toString().trim()); }
                catch (Throwable ignored) { value = 240; }
                value = Math.max(16, Math.min(4096, value));
                Cfg.setValue("image_controller_px", String.valueOf(value));
                Cfg.setValue("image_controller_fixed", fixedToggle.isOn() ? "1" : "0");
                Cfg.setValue("image_controller_direct",
                        fixedToggle.isOn() && directToggle.isOn() ? "1" : "0");
                removeOverlay(decor, overlay);
            }
        });
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 342), -2);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    /** 气泡重定向：手填 Item ID、收藏夹和恢复默认。 */
    private static void showBubbleRedirectSettings(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_BUBBLE_REDIRECT) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_BUBBLE_REDIRECT);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 18, 15, 18, 17);
        card.setClickable(true);

        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "气泡重定向", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38)));
        card.addView(head);

        TextView note = Ui.text(a,
                "填入一个 Item ID，或用空格分隔多个 ID。多个 ID 会逐条随机轮播，并避免连续使用同一个。Android QQ 可见，iOS 不支持。",
                11.5f, Ui.TEXT_2, false);
        note.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 12));
        card.addView(note);

        final EditText input = new EditText(a);
        input.setTag(TAG_BUBBLE_REDIRECT_INPUT);
        input.setText(BubbleRedirect.currentId());
        input.setHint("多个气泡 ID 用空格分隔");
        input.setTextSize(13);
        input.setTextColor(Ui.TEXT_1);
        input.setHintTextColor(Ui.TEXT_3);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE_DIM, 1.2f, a));
        Ui.pad(input, a, 12, 10, 12, 10);
        card.addView(input, new LinearLayout.LayoutParams(-1, Ui.dp(a, 46)));

        LinearLayout actions = new LinearLayout(a);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView restore = localTextAction(a, "恢复默认", false);
        TextView save = localTextAction(a, "保存并启用", true);
        TextView favorite = localTextAction(a, "收藏夹", false);
        favorite.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showBubbleFavorites(a); }
        });
        restore.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BubbleRedirect.restore();
                android.widget.Toast.makeText(a, "已恢复默认，重启 QQ 生效",
                        android.widget.Toast.LENGTH_SHORT).show();
                removeOverlay(decor, overlay);
            }
        });
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    String id = input.getText().toString().trim();
                    BubbleRedirect.apply(id);
                    Cfg.setOn("bubble_redirect", true);
                    android.widget.Toast.makeText(a, "已保存气泡 " + id + "，重启 QQ 生效",
                            android.widget.Toast.LENGTH_SHORT).show();
                    removeOverlay(decor, overlay);
                } catch (Throwable t) {
                    android.widget.Toast.makeText(a, t.getMessage() == null
                                    ? "Item ID 保存失败" : t.getMessage(),
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
        actions.addView(favorite, new LinearLayout.LayoutParams(0, Ui.dp(a, 43), 1f));
        LinearLayout.LayoutParams restoreLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 43), 1f);
        restoreLp.leftMargin = Ui.dp(a, 7);
        actions.addView(restore, restoreLp);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 43), 1f);
        saveLp.leftMargin = Ui.dp(a, 7);
        actions.addView(save, saveLp);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
        actionsLp.topMargin = Ui.dp(a, 9);
        card.addView(actions, actionsLp);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 342), -2);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    private static void showBubbleFavorites(final Activity a) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_BUBBLE_FAVORITES);
        if (old != null) removeOverlay(decor, old);
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_BUBBLE_FAVORITES);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(page, a, 16, 12, 16, 16);
        page.setClickable(true);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "气泡收藏夹", 17, Ui.TEXT_1, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView add = Ui.text(a, "+ 添加", 12, Ui.ACCENT_INK, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(Ui.round(Ui.ACCENT, 10, Ui.ACCENT, 1f, a));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showBubbleFavoriteAdd(a); }
        });
        head.addView(add, new LinearLayout.LayoutParams(Ui.dp(a, 66), Ui.dp(a, 34)));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38)));
        page.addView(head);

        ScrollView scroll = new ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        renderBubbleFavorites(a, list);
        scroll.addView(list);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, 0, 1f);
        scrollLp.topMargin = Ui.dp(a, 9);
        page.addView(scroll, scrollLp);
        FrameLayout.LayoutParams pageLp = new FrameLayout.LayoutParams(
                Math.min(Ui.dp(a, 370), a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 22)),
                Math.min(Ui.dp(a, 610), a.getResources().getDisplayMetrics().heightPixels - Ui.dp(a, 100)));
        pageLp.gravity = Gravity.CENTER;
        overlay.addView(page, pageLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 20f);
    }

    private static void renderBubbleFavorites(final Activity a, final LinearLayout list) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        list.removeAllViews();
        final org.json.JSONArray items = bubbleFavorites();
        if (items.length() == 0) {
            TextView empty = Ui.text(a, "暂无收藏气泡\n点击右上角添加名称、ID 和预览图",
                    12, Ui.TEXT_3, false);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, new LinearLayout.LayoutParams(-1, Ui.dp(a, 180)));
            return;
        }
        for (int i = 0; i < items.length(); i++) {
            final int index = i;
            final org.json.JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            final String name = item.optString("name", "未命名气泡");
            final String id = item.optString("id", "");
            final String imageKey = item.optString("image", "");
            LinearLayout card = new LinearLayout(a);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(Ui.round(Ui.SURFACE_2, 14, Ui.LINE_DIM, 1f, a));
            Ui.pad(card, a, 11, 10, 11, 10);
            LinearLayout top = new LinearLayout(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            ImageView image = new ImageView(a);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            android.graphics.Bitmap bitmap = bubbleFavoriteBitmap(imageKey);
            if (bitmap != null) image.setImageBitmap(bitmap);
            else image.setImageDrawable(Ui.round(Ui.BG_DEEP, 10, Ui.LINE_DIM, 1f, a));
            image.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showBubbleFavoritePreview(a, name, imageKey); }
            });
            top.addView(image, new LinearLayout.LayoutParams(Ui.dp(a, 118), Ui.dp(a, 68)));
            LinearLayout info = new LinearLayout(a);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(Ui.dp(a, 10), 0, 0, 0);
            info.addView(Ui.text(a, name, 14, Ui.TEXT_1, true));
            TextView idText = Ui.text(a, "Item ID  ·  " + id, 11, Ui.TEXT_3, false);
            idText.setPadding(0, Ui.dp(a, 5), 0, 0);
            info.addView(idText);
            top.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));
            card.addView(top);
            LinearLayout actions = new LinearLayout(a);
            actions.setGravity(Gravity.END);
            actions.setPadding(0, Ui.dp(a, 9), 0, 0);
            TextView preview = localTextAction(a, "查看预览", false);
            preview.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showBubbleFavoritePreview(a, name, imageKey); }
            });
            TextView remove = localTextAction(a, "移出收藏", false);
            remove.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    org.json.JSONArray current = bubbleFavorites();
                    current.remove(index);
                    Cfg.setValue("bubble_favorites", current.toString());
                    if (imageKey.startsWith("file:")) deleteBubblePreviewFile(imageKey.substring(5));
                    else if (imageKey.length() > 0) Cfg.setValue(imageKey, "");
                    renderBubbleFavorites(a, list);
                }
            });
            TextView apply = localTextAction(a, "立即应用", true);
            apply.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        BubbleRedirect.apply(id);
                        Cfg.setOn("bubble_redirect", true);
                        View redirect = decor.findViewWithTag(TAG_BUBBLE_REDIRECT);
                        if (redirect instanceof ViewGroup) {
                            View input = redirect.findViewWithTag(TAG_BUBBLE_REDIRECT_INPUT);
                            if (input instanceof EditText) ((EditText) input).setText(id);
                        }
                        android.widget.Toast.makeText(a, "已应用 " + name,
                                android.widget.Toast.LENGTH_SHORT).show();
                        View favorites = decor.findViewWithTag(TAG_BUBBLE_FAVORITES);
                        if (favorites != null) removeOverlay(decor, favorites);
                        if (redirect != null) removeOverlay(decor, redirect);
                    } catch (Throwable error) {
                        android.widget.Toast.makeText(a, "应用失败",
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
            });
            actions.addView(preview, new LinearLayout.LayoutParams(0, Ui.dp(a, 37), 1f));
            LinearLayout.LayoutParams removeLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 37), 1f);
            removeLp.leftMargin = Ui.dp(a, 6); actions.addView(remove, removeLp);
            LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 37), 1f);
            applyLp.leftMargin = Ui.dp(a, 6); actions.addView(apply, applyLp);
            card.addView(actions);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
            cardLp.bottomMargin = Ui.dp(a, 9);
            list.addView(card, cardLp);
        }
    }

    private static void showBubbleFavoriteAdd(final Activity a) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_BUBBLE_FAVORITE_ADD);
        if (old != null) removeOverlay(decor, old);
        final String imageKey = "bubble_favorite_image_" + System.currentTimeMillis();
        final String[] chosenImage = new String[]{""};
        final boolean[] pickingImage = new boolean[]{false};
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_BUBBLE_FAVORITE_ADD);
        overlay.setBackgroundColor(0xC0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 18, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 17, 14, 17, 16); card.setClickable(true);
        card.addView(Ui.text(a, "添加收藏气泡", 17, Ui.TEXT_1, true));
        final EditText name = shortcutInput(a, card, "收藏名称", "", "例如：蓝色星河", false);
        final EditText id = shortcutInput(a, card, "气泡 Item ID", "", "仅填写数字", true);
        TextView choose = localTextAction(a, "选择预览图（选填）", false);
        final ImageView selectedPreview = new ImageView(a);
        selectedPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        selectedPreview.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE_DIM, 1f, a));
        selectedPreview.setVisibility(View.GONE);
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 118));
        previewLp.topMargin = Ui.dp(a, 9); card.addView(selectedPreview, previewLp);
        choose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pickingImage[0]) return;
                pickingImage[0] = true; choose.setEnabled(false); choose.setText("正在读取图片…");
                ImagePickBridge.pickFile(a, imageKey, new ImagePickBridge.Done() {
                    @Override public void done(boolean ok, String value) {
                        pickingImage[0] = false; choose.setEnabled(true);
                        if (!ok || value == null || value.length() == 0) {
                            choose.setText(chosenImage[0].length() > 0 ? "已选择预览图 · 点击更换" : "选择预览图（选填）"); return;
                        }
                        if (chosenImage[0].length() > 0) deleteBubblePreviewFile(chosenImage[0]);
                        chosenImage[0] = value;
                        android.graphics.Bitmap preview = bubbleFavoriteBitmap("file:" + value);
                        if (preview != null) { selectedPreview.setImageBitmap(preview); selectedPreview.setVisibility(View.VISIBLE); }
                        choose.setText("已选择预览图 · 点击更换");
                    }
                });
            }
        });
        LinearLayout.LayoutParams chooseLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 42));
        chooseLp.topMargin = Ui.dp(a, 9); card.addView(choose, chooseLp);
        LinearLayout buttons = new LinearLayout(a);
        TextView cancel = localTextAction(a, "取消", false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (chosenImage[0].length() > 0) deleteBubblePreviewFile(chosenImage[0]);
                removeOverlay(decor, overlay);
            }
        });
        TextView save = localTextAction(a, "添加收藏", true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String title = name.getText().toString().trim();
                String itemId = id.getText().toString().trim();
                if (pickingImage[0]) {
                    android.widget.Toast.makeText(a, "预览图仍在读取，请稍候", android.widget.Toast.LENGTH_SHORT).show(); return;
                }
                if (title.length() == 0 || !itemId.matches("\\d+")) {
                    android.widget.Toast.makeText(a, "请填写名称和正确的数字 ID",
                            android.widget.Toast.LENGTH_SHORT).show(); return;
                }
                try {
                    org.json.JSONArray array = bubbleFavorites();
                    org.json.JSONObject item = new org.json.JSONObject();
                    item.put("name", title); item.put("id", itemId);
                    item.put("image", chosenImage[0].length() > 0 ? "file:" + chosenImage[0] : "");
                    array.put(item); Cfg.setValue("bubble_favorites", array.toString());
                    removeOverlay(decor, overlay);
                    showBubbleFavorites(a);
                } catch (Throwable error) {
                    android.widget.Toast.makeText(a, "收藏保存失败",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f);
        saveLp.leftMargin = Ui.dp(a, 8); buttons.addView(save, saveLp);
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(-1, -2);
        buttonsLp.topMargin = Ui.dp(a, 10); card.addView(buttons, buttonsLp);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(Ui.dp(a, 342), -2);
        cardLp.gravity = Gravity.CENTER; overlay.addView(card, cardLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay); raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 40f);
    }

    private static org.json.JSONArray bubbleFavorites() {
        try { return new org.json.JSONArray(Cfg.value("bubble_favorites", "[]")); }
        catch (Throwable ignored) { return new org.json.JSONArray(); }
    }

    private static android.graphics.Bitmap bubbleFavoriteBitmap(String key) {
        if (key == null || key.length() == 0) return null;
        if (key.startsWith("file:")) {
            try { return android.graphics.BitmapFactory.decodeFile(key.substring(5)); }
            catch (Throwable ignored) { return null; }
        }
        try {
            byte[] data = android.util.Base64.decode(Cfg.value(key, ""), android.util.Base64.DEFAULT);
            return android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length);
        } catch (Throwable ignored) { return null; }
    }

    private static void deleteBubblePreviewFile(String path) {
        if (path == null || path.length() == 0) return;
        try {
            java.io.File dir = new java.io.File(Cfg.ctx().getFilesDir(), "zero_bubble_previews");
            java.io.File target = new java.io.File(path).getCanonicalFile();
            String base = dir.getCanonicalPath() + java.io.File.separator;
            if (target.getPath().startsWith(base) && target.isFile()) target.delete();
        } catch (Throwable ignored) { }
    }

    private static void showBubbleFavoritePreview(final Activity a, String name, String key) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewWithTag(TAG_BUBBLE_FAVORITE_PREVIEW);
        if (old != null) removeOverlay(decor, old);
        android.graphics.Bitmap bitmap = bubbleFavoriteBitmap(key);
        if (bitmap == null) {
            android.widget.Toast.makeText(a, "该收藏暂无预览图",
                    android.widget.Toast.LENGTH_SHORT).show(); return;
        }
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_BUBBLE_FAVORITE_PREVIEW);
        overlay.setBackgroundColor(0xE0000000); overlay.setClickable(true);
        LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 16, Ui.LINE, 1f, a)); Ui.pad(card, a, 10, 10, 10, 10);
        TextView title = Ui.text(a, name, 14, Ui.TEXT_1, true); title.setGravity(Gravity.CENTER);
        card.addView(title, new LinearLayout.LayoutParams(-1, Ui.dp(a, 38)));
        ImageView image = new ImageView(a); image.setImageBitmap(bitmap);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(image, new LinearLayout.LayoutParams(-1, 0, 1f));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 36),
                Math.min(Ui.dp(a, 600), a.getResources().getDisplayMetrics().heightPixels - Ui.dp(a, 120)));
        lp.gravity = Gravity.CENTER; overlay.addView(card, lp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay); raiseOverlay(overlay, a, ELEVATION_DIALOG_DP + 80f);
    }

    /** 参数弹窗：同样用 overlay，居中卡片。 */
    public static void showParams(final Activity a, final Feature f) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_PARAM) != null) return;

        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_PARAM);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 16, Ui.LINE, 1.2f, a));
        Ui.pad(card, a, 16, 14, 16, 16);
        card.setClickable(true);

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(a, f.name, 15, Ui.TEXT_1, true);
        head.addView(title, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView x = Ui.text(a, "×", 20, Ui.TEXT_2, false);
        x.setPadding(Ui.dp(a, 8), 0, 0, 0);
        x.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeOverlay(decor, overlay);
            }
        });
        head.addView(x);
        card.addView(head);

        TextView desc = Ui.text(a, f.desc, 12, Ui.TEXT_2, false);
        desc.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 12));
        card.addView(desc);

        String cur = Cfg.value(f.id, f.pDefault);

        if (f.pType == Feature.P_SLIDER) {
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);

            TextView label = Ui.text(a, f.pLabel, 12, Ui.TEXT_3, false);
            label.setWidth(Ui.dp(a, 64));
            line.addView(label);

            int val = parseInt(cur, parseInt(f.pDefault, 60));
            SeekBar sb = new SeekBar(a);
            sb.setMax(f.pMax - f.pMin);
            sb.setProgress(val - f.pMin);
            sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            line.addView(sb, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            final TextView valTv = Ui.mono(a, val + "", 11, Ui.TEXT_2);
            valTv.setWidth(Ui.dp(a, 44));
            valTv.setGravity(Gravity.END);
            line.addView(valTv);

            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    int v = p + f.pMin;
                    valTv.setText(String.valueOf(v));
                    Cfg.setValue(f.id, String.valueOf(v));
                }

                @Override public void onStartTrackingTouch(SeekBar s) { }

                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            card.addView(line);
        } else {
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);

            TextView label = Ui.text(a, f.pLabel, 12, Ui.TEXT_3, false);
            label.setWidth(Ui.dp(a, 64));
            line.addView(label);

            final EditText et = new EditText(a);
            et.setText(cur == null ? "" : cur);
            et.setTextColor(Ui.TEXT_1);
            et.setHintTextColor(Ui.TEXT_3);
            et.setTextSize(12);
            et.setSingleLine(true);
            et.setBackground(Ui.round(Ui.BG_DEEP, 6, Ui.LINE_DIM, 1.2f, a));
            et.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
            if (f.pType == Feature.P_NUMBER) et.setInputType(InputType.TYPE_CLASS_NUMBER);
            line.addView(et, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            et.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int st, int c, int a2) { }

                @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }

                @Override
                public void afterTextChanged(android.text.Editable s) {
                    Cfg.setValue(f.id, s.toString());
                }
            });
            card.addView(line);
        }

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                Ui.dp(a, 320), FrameLayout.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        overlay.addView(card, cardLp);

        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeOverlay(decor, overlay);
            }
        });

        decor.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    /** 自动续火专用配置：具体时间、搜索、按活跃度排序的群聊多选。 */
    private static void showAutoFireSettings(final Activity a) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(TAG_AUTO_FIRE) != null) return;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setTag(TAG_AUTO_FIRE);
        overlay.setBackgroundColor(0xB8000000);
        overlay.setClickable(true);

        final LinearLayout page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackground(Ui.round(Ui.SURFACE, 16, Ui.LINE, 1f, a));
        page.setClickable(true);

        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(bar, a, 16, 10, 12, 4);
        TextView title = Ui.text(a, "自动续火", 18, Ui.TEXT_1, true);
        title.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(title, new LinearLayout.LayoutParams(0, -1, 1f));
        TextView close = Ui.text(a, "×", 22, Ui.TEXT_2, false);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("关闭");
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        bar.addView(close, new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44)));
        page.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(a, 58)));

        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(content, a, 16, 2, 16, 14);

        LinearLayout timeCard = new LinearLayout(a);
        timeCard.setOrientation(LinearLayout.VERTICAL);
        timeCard.setBackground(Ui.round(Ui.SURFACE, 14, Ui.LINE, 1f, a));
        Ui.pad(timeCard, a, 16, 14, 16, 14);
        timeCard.addView(Ui.text(a, "每天发送时间", 15, Ui.TEXT_1, true));
        TextView timeHint = Ui.text(a, "QQ 进程运行时按此时间执行；群聊间随机间隔 5～30 秒，每群每天最多一次", 11, Ui.TEXT_3, false);
        timeHint.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 12));
        timeCard.addView(timeHint);

        final String[] time = AutoFire.time().split(":");
        final int[] hour = new int[]{parseInt(time[0], 23)};
        final int[] minute = new int[]{parseInt(time[1], 0)};
        LinearLayout timeRow = new LinearLayout(a);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER);
        final TextView hourValue = timeValue(a, hour[0]);
        final TextView minuteValue = timeValue(a, minute[0]);
        timeRow.addView(timeStepper(a, "小时", hourValue, hour, 24));
        TextView colon = Ui.text(a, ":", 24, Ui.TEXT_2, true);
        colon.setGravity(Gravity.CENTER);
        timeRow.addView(colon, new LinearLayout.LayoutParams(Ui.dp(a, 32), Ui.dp(a, 72)));
        timeRow.addView(timeStepper(a, "分钟", minuteValue, minute, 60));
        timeCard.addView(timeRow);

        TextView messageLabel = Ui.text(a, "续火内容", 12, Ui.TEXT_3, false);
        messageLabel.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 6));
        timeCard.addView(messageLabel);
        final EditText message = new EditText(a);
        message.setSingleLine(true);
        message.setText(Cfg.value("auto_fire_message", "续火"));
        message.setTextSize(13);
        message.setTextColor(Ui.TEXT_1);
        message.setHintTextColor(Ui.TEXT_3);
        message.setHint("输入每天自动发送的内容");
        message.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE, 1f, a));
        message.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), 0);
        message.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a2) { }
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) {
                Cfg.setValue("auto_fire_message", s.toString());
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        timeCard.addView(message, new LinearLayout.LayoutParams(-1, Ui.dp(a, 44)));
        content.addView(timeCard);

        LinearLayout selector = new LinearLayout(a);
        selector.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams selectorLp = new LinearLayout.LayoutParams(-1, 0, 1f);
        selectorLp.topMargin = Ui.dp(a, 14);
        content.addView(selector, selectorLp);

        final java.util.LinkedHashSet<String> selected = AutoFire.selected();
        LinearLayout sectionRow = new LinearLayout(a);
        sectionRow.setOrientation(LinearLayout.HORIZONTAL);
        sectionRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView section = Ui.text(a, "续火群聊 · 已选 " + selected.size() + " 个",
                14, Ui.TEXT_2, true);
        sectionRow.addView(section, new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView selectAll = Ui.text(a, "○", 25, Ui.TEXT_2, false);
        selectAll.setGravity(Gravity.CENTER);
        selectAll.setContentDescription("全选或全不选");
        sectionRow.addView(selectAll, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38)));
        selector.addView(sectionRow);

        final EditText search = new EditText(a);
        search.setSingleLine(true);
        search.setTextSize(13);
        search.setTextColor(Ui.TEXT_1);
        search.setHintTextColor(Ui.TEXT_3);
        search.setHint("搜索群名或群号");
        search.setBackground(Ui.round(Ui.SURFACE, 12, Ui.LINE, 1f, a));
        search.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 14), 0);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 46));
        searchLp.topMargin = Ui.dp(a, 9);
        selector.addView(search, searchLp);

        final ScrollView listScroll = new ScrollView(a);
        listScroll.setVerticalScrollBarEnabled(false);
        final LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(list);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(-1, 0, 1f);
        listLp.topMargin = Ui.dp(a, 8);
        selector.addView(listScroll, listLp);

        final java.util.List<AutoFire.Group> groups = AutoFire.groups();
        final Runnable[] render = new Runnable[1];
        render[0] = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                String query = search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
                int shown = 0;
                boolean allShownSelected = true;
                for (final AutoFire.Group group : groups) {
                    if (query.length() > 0 && !group.name.toLowerCase(java.util.Locale.ROOT).contains(query)
                            && !group.uin.contains(query)) continue;
                    shown++;
                    if (!selected.contains(group.uin)) allShownSelected = false;
                    final LinearLayout row = new LinearLayout(a);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    Ui.pad(row, a, 4, 11, 4, 11);
                    LinearLayout words = new LinearLayout(a);
                    words.setOrientation(LinearLayout.VERTICAL);
                    words.addView(Ui.text(a, group.name, 14, Ui.TEXT_1, true));
                    String meta = group.uin + (group.activeAt > 0 ? " · 最近发言" : "");
                    words.addView(Ui.text(a, meta, 11, Ui.TEXT_3, false));
                    row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
                    final ToggleView toggle = new ToggleView(a);
                    toggle.setOn(selected.contains(group.uin));
                    toggle.setOnChange(new ToggleView.OnChange() {
                        @Override public void onChange(boolean on) {
                            if (on) selected.add(group.uin); else selected.remove(group.uin);
                            AutoFire.setSelected(selected);
                            AutoFire.reschedule();
                            section.setText("续火群聊 · 已选 " + selected.size() + " 个");
                            render[0].run();
                        }
                    });
                    row.addView(toggle, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 23)));
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { toggle.performClick(); }
                    });
                    list.addView(row, new LinearLayout.LayoutParams(-1, -2));
                    View divider = new View(a);
                    divider.setBackgroundColor(Ui.LINE);
                    list.addView(divider, new LinearLayout.LayoutParams(-1, Ui.dp(a, 1)));
                }
                if (shown == 0) {
                    TextView empty = Ui.text(a, groups.isEmpty() ? "暂未读取到群聊" : "没有匹配的群聊",
                            13, Ui.TEXT_3, false);
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(0, Ui.dp(a, 44), 0, 0);
                    list.addView(empty);
                }
                selectAll.setText(shown > 0 && allShownSelected ? "●" : "○");
                selectAll.setTextColor(shown > 0 && allShownSelected ? Ui.ACCENT : Ui.TEXT_2);
            }
        };
        selectAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String query = search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
                java.util.ArrayList<AutoFire.Group> visible = new java.util.ArrayList<AutoFire.Group>();
                boolean allSelected = true;
                for (AutoFire.Group group : groups) {
                    if (query.length() > 0 && !group.name.toLowerCase(java.util.Locale.ROOT).contains(query)
                            && !group.uin.contains(query)) continue;
                    visible.add(group);
                    if (!selected.contains(group.uin)) allSelected = false;
                }
                for (AutoFire.Group group : visible) {
                    if (allSelected) selected.remove(group.uin); else selected.add(group.uin);
                }
                AutoFire.setSelected(selected);
                AutoFire.reschedule();
                section.setText("续火群聊 · 已选 " + selected.size() + " 个");
                render[0].run();
            }
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a2) { }
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) { render[0].run(); }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        render[0].run();

        page.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        FrameLayout.LayoutParams pageLp = new FrameLayout.LayoutParams(
                Math.min(Ui.dp(a, 420), a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 24)),
                Math.min(Ui.dp(a, 680), a.getResources().getDisplayMetrics().heightPixels - Ui.dp(a, 96)));
        pageLp.gravity = Gravity.CENTER;
        overlay.addView(page, pageLp);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { removeOverlay(decor, overlay); }
        });
        decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        registerGestureBack(a, overlay);
        raiseOverlay(overlay, a, ELEVATION_DIALOG_DP);
    }

    /** 自动群打卡：固定每天 00:00，按近期发言排序并支持搜索、多选。 */
    private static void showAutoGroupClockSettings(final Activity a) {
        final ViewGroup decor=(ViewGroup)a.getWindow().getDecorView();
        View old=decor.findViewWithTag(TAG_AUTO_GROUP_CLOCK);if(old!=null)removeOverlay(decor,old);
        final FrameLayout overlay=new FrameLayout(a);overlay.setTag(TAG_AUTO_GROUP_CLOCK);overlay.setBackgroundColor(0xB8000000);overlay.setClickable(true);
        final LinearLayout page=new LinearLayout(a);page.setOrientation(LinearLayout.VERTICAL);page.setClickable(true);page.setBackground(Ui.round(Ui.SURFACE,16,Ui.LINE,1f,a));Ui.pad(page,a,16,12,16,14);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);head.addView(Ui.text(a,"自动群打卡",18,Ui.TEXT_1,true),new LinearLayout.LayoutParams(0,-2,1f));TextView close=Ui.text(a,"×",22,Ui.TEXT_2,false);close.setGravity(Gravity.CENTER);close.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});head.addView(close,new LinearLayout.LayoutParams(Ui.dp(a,42),Ui.dp(a,42)));page.addView(head);
        TextView note=Ui.text(a,"每天 00:00 启动；首个群延迟 5～15 秒，之后随机间隔 5～30 秒。当天未完成时，启动 QQ 自动补签未成功的群。",11.5f,Ui.TEXT_2,false);note.setPadding(0,0,0,Ui.dp(a,8));page.addView(note);
        final java.util.LinkedHashSet<String> selected=AutoGroupClockIn.selected();final TextView summary=Ui.text(a,"已选择 "+selected.size()+" 个群",13,Ui.ACCENT,true);page.addView(summary);
        final EditText search=new EditText(a);search.setSingleLine(true);search.setHint("搜索群名或群号");search.setTextColor(Ui.TEXT_1);search.setHintTextColor(Ui.TEXT_3);search.setBackground(Ui.round(Ui.SURFACE_2,12,Ui.LINE,1f,a));Ui.pad(search,a,13,0,13,0);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,Ui.dp(a,44));sp.topMargin=Ui.dp(a,8);page.addView(search,sp);
        final LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);ScrollView scroll=new ScrollView(a);scroll.addView(list);LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,0,1f);slp.topMargin=Ui.dp(a,7);page.addView(scroll,slp);
        final java.util.List<AutoFire.Group> groups=AutoGroupClockIn.groups();final Runnable[] render=new Runnable[1];render[0]=new Runnable(){@Override public void run(){list.removeAllViews();String q=search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);for(final AutoFire.Group g:groups){if(q.length()>0&&!g.name.toLowerCase(java.util.Locale.ROOT).contains(q)&&!g.uin.contains(q))continue;LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);Ui.pad(row,a,4,10,4,10);LinearLayout labels=new LinearLayout(a);labels.setOrientation(LinearLayout.VERTICAL);labels.addView(Ui.text(a,g.name,14,Ui.TEXT_1,true));labels.addView(Ui.text(a,g.uin+(g.activeAt>0?" · 最近发言":""),11,Ui.TEXT_3,false));row.addView(labels,new LinearLayout.LayoutParams(0,-2,1f));final ToggleView toggle=new ToggleView(a);toggle.setOn(selected.contains(g.uin));toggle.setOnChange(new ToggleView.OnChange(){@Override public void onChange(boolean on){if(on)selected.add(g.uin);else selected.remove(g.uin);AutoGroupClockIn.setSelected(selected);summary.setText("已选择 "+selected.size()+" 个群");}});row.addView(toggle,new LinearLayout.LayoutParams(Ui.dp(a,40),Ui.dp(a,23)));row.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){toggle.performClick();}});list.addView(row,new LinearLayout.LayoutParams(-1,-2));View line=new View(a);line.setBackgroundColor(Ui.LINE);list.addView(line,new LinearLayout.LayoutParams(-1,Ui.dp(a,1)));}if(groups.isEmpty())list.addView(Ui.text(a,"暂未读取到群聊",13,Ui.TEXT_3,false));}};
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int af){}public void onTextChanged(CharSequence s,int st,int b,int c){render[0].run();}public void afterTextChanged(android.text.Editable e){}});render[0].run();
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.min(Ui.dp(a,420),a.getResources().getDisplayMetrics().widthPixels-Ui.dp(a,24)),Math.min(Ui.dp(a,650),a.getResources().getDisplayMetrics().heightPixels-Ui.dp(a,96)));lp.gravity=Gravity.CENTER;overlay.addView(page,lp);overlay.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){removeOverlay(decor,overlay);}});decor.addView(overlay,new FrameLayout.LayoutParams(-1,-1));registerGestureBack(a,overlay);raiseOverlay(overlay,a,ELEVATION_DIALOG_DP);
    }

    private static TextView timeValue(Context context, int value) {
        TextView view = Ui.mono(context, String.format(java.util.Locale.US, "%02d", value),
                22, Ui.TEXT_1);
        view.setTag("zero_auto_fire_time_value");
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private static View timeStepper(final Activity a, String label, final TextView value,
                                    final int[] number, final int modulo) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        TextView caption = Ui.text(a, label, 11, Ui.TEXT_3, false);
        caption.setGravity(Gravity.CENTER);
        box.addView(caption);
        LinearLayout controls = new LinearLayout(a);
        controls.setGravity(Gravity.CENTER);
        controls.setBackground(Ui.round(Ui.BG_DEEP, 10, Ui.LINE, 1f, a));
        TextView minus = Ui.text(a, "−", 22, Ui.TEXT_2, false);
        minus.setGravity(Gravity.CENTER);
        TextView plus = Ui.text(a, "+", 22, Ui.TEXT_2, false);
        plus.setGravity(Gravity.CENTER);
        View.OnClickListener save = new View.OnClickListener() {
            @Override public void onClick(View v) {
                number[0] = (number[0] + (v.getTag() instanceof Integer ? (Integer) v.getTag() : 0) + modulo) % modulo;
                value.setText(String.format(java.util.Locale.US, "%02d", number[0]));
                View root = (View) value.getParent().getParent().getParent();
                java.util.ArrayList<TextView> values = new java.util.ArrayList<TextView>();
                collectTimeValues(root, values);
                if (values.size() >= 2) {
                    AutoFire.setTime(parseInt(values.get(0).getText().toString(), 23),
                            parseInt(values.get(1).getText().toString(), 0));
                    AutoFire.reschedule();
                }
            }
        };
        minus.setTag(Integer.valueOf(-1));
        plus.setTag(Integer.valueOf(1));
        minus.setOnClickListener(save);
        plus.setOnClickListener(save);
        controls.addView(minus, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 44)));
        controls.addView(value, new LinearLayout.LayoutParams(Ui.dp(a, 58), Ui.dp(a, 44)));
        controls.addView(plus, new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 44)));
        LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(-2, -2);
        controlsLp.topMargin = Ui.dp(a, 5);
        box.addView(controls, controlsLp);
        return box;
    }

    private static void collectTimeValues(View root, java.util.List<TextView> out) {
        if (root instanceof TextView && "zero_auto_fire_time_value".equals(root.getTag()))
            out.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) collectTimeValues(group.getChildAt(i), out);
        }
    }

    /** 设置页里的入口行：仿 QQ 原生设置项（白底、全宽、左标题右箭头）。 */
    public static View buildSettingEntry(final Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(row, ctx, 16, 16, 16, 16);
        row.setBackgroundColor(0xFFFFFFFF);

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(Ui.text(ctx, "Proxy", 16, 0xFF111827, false));
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(body, bodyLp);

        row.addView(Ui.text(ctx, "›", 20, 0xFFB0B6C0, false));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    // View 的 Context 往往是 ContextImpl / Application，扒不到 Activity；
                    // 这里依次尝试：Context 链 → 已记录的最近 Activity。
                    Activity a = findActivity(v.getContext());
                    if (a == null) a = Hooks.lastActivity();
                    if (a == null) {
                        android.widget.Toast.makeText(ctx, "Zero：找不到 Activity",
                                android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    showFullScreen(a);
                } catch (Throwable t) {
                    android.widget.Toast.makeText(ctx, "Zero：打开面板失败 " + t,
                            android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        return row;
    }

    /** Context 常常是 ContextThemeWrapper，往上扒到 Activity。 */
    public static Activity findActivity(Context c) {
        Context cur = c;
        int i = 0;
        while (cur instanceof android.content.ContextWrapper && i++ < 10) {
            if (cur instanceof Activity) return (Activity) cur;
            cur = ((android.content.ContextWrapper) cur).getBaseContext();
        }
        return cur instanceof Activity ? (Activity) cur : null;
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (Throwable t) {
            return def;
        }
    }

    /** 页面接管空白点击：若某张功能卡已展开，点卡片外任意区域先把它收起。 */
    private static final class CloseSwipeLinearLayout extends LinearLayout {
        CloseSwipeLinearLayout(Context context) { super(context); }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                AssignSwipeLayout open = openAssignSwipe.get();
                if (open != null && open.isOpen() && !pointInside(open, event)) open.close();
            }
            return super.dispatchTouchEvent(event);
        }

        private boolean pointInside(View view, MotionEvent event) {
            int[] location = new int[2];
            view.getLocationOnScreen(location);
            float x = event.getRawX();
            float y = event.getRawY();
            return x >= location[0] && x <= location[0] + view.getWidth()
                    && y >= location[1] && y <= location[1] + view.getHeight();
        }
    }

    /** 主功能列表：左滑露出“悬浮菜单 / 泡泡菜单”两个分配开关。 */
    private static final class AssignSwipeLayout extends FrameLayout {
        private final View front;
        private final View actions;
        private final int actionWidth;

        AssignSwipeLayout(Context context, View actions, View frontView) {
            super(context);
            setClipChildren(true);
            actionWidth = Ui.dp(context, 172);
            FrameLayout.LayoutParams actionLp = new FrameLayout.LayoutParams(actionWidth, -1);
            actionLp.gravity = Gravity.RIGHT;
            this.actions = actions;
            actions.setVisibility(View.GONE);
            addView(actions, actionLp);
            front = frontView;
            addView(front, new FrameLayout.LayoutParams(-1, Ui.dp(context, 64)));
        }

        boolean isOpen() { return front.getTranslationX() < -1f; }

        void close() {
            front.animate().translationX(0f).setDuration(160L)
                    .withEndAction(new Runnable(){@Override public void run(){actions.setVisibility(View.GONE);}})
                    .start();
            if (openAssignSwipe.get() == this) openAssignSwipe.clear();
        }

        private void open() {
            AssignSwipeLayout previous = openAssignSwipe.get();
            if (previous != null && previous != this) previous.close();
            openAssignSwipe = new java.lang.ref.WeakReference<AssignSwipeLayout>(this);
            actions.setVisibility(View.VISIBLE);
            front.animate().translationX(-actionWidth).setDuration(160L).start();
        }

        void toggle() {
            if (isOpen()) close(); else open();
        }
    }

    private Panel() {
    }
}
