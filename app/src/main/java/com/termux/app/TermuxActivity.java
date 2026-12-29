package com.termux.app;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.view.ContextMenu;
import android.view.ContextMenu.ContextMenuInfo;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.Toast;

import com.termux.R;
import com.termux.app.api.file.FileReceiverActivity;
import com.termux.app.terminal.TermuxActivityRootView;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.app.terminal.io.TermuxTerminalExtraKeys;
import com.termux.shared.activities.ReportActivity;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.data.IntentUtils;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.data.DataUtils;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY;
import com.termux.app.activities.HelpActivity;
import com.termux.shared.termux.crash.TermuxCrashUtils;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.app.terminal.TermuxSessionsListViewController;
import com.termux.app.terminal.io.TerminalToolbarViewPager;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.shared.termux.extrakeys.ExtraKeysView;
import com.termux.shared.termux.interact.TextInputDialogUtils;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxUtils;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
import com.termux.shared.termux.settings.properties.TermuxPropertyConstants;
import com.termux.shared.termux.theme.TermuxThemeUtils;
import com.termux.shared.theme.NightMode;
import com.termux.shared.view.ViewUtils;
import com.termux.terminal.TerminalColors;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.viewpager.widget.ViewPager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Properties;

/**
 * A terminal emulator activity.
 * <p/>
 * See
 * <ul>
 * <li>http://www.mongrel-phones.com.au/default/how_to_make_a_local_service_and_bind_to_it_in_android</li>
 * <li>https://code.google.com/p/android/issues/detail?id=6426</li>
 * </ul>
 * about memory leaks.
 */
public final class TermuxActivity extends AppCompatActivity implements ServiceConnection {

    /**
     * The connection to the {@link TermuxService}. Requested in {@link #onCreate(Bundle)} with a call to
     * {@link #bindService(Intent, ServiceConnection, int)}, and obtained and stored in
     * {@link #onServiceConnected(ComponentName, IBinder)}.
     */
    TermuxService mTermuxService;

    /**
     * The {@link TerminalView} shown in  {@link TermuxActivity} that displays the terminal.
     */
    TerminalView mTerminalView;

    /**
     *  The {@link TerminalViewClient} interface implementation to allow for communication between
     *  {@link TerminalView} and {@link TermuxActivity}.
     */
    TermuxTerminalViewClient mTermuxTerminalViewClient;

    /**
     *  The {@link TerminalSessionClient} interface implementation to allow for communication between
     *  {@link TerminalSession} and {@link TermuxActivity}.
     */
    TermuxTerminalSessionActivityClient mTermuxTerminalSessionActivityClient;

    /**
     * Termux app shared preferences manager.
     */
    private TermuxAppSharedPreferences mPreferences;

    /**
     * Termux app SharedProperties loaded from termux.properties
     */
    private TermuxAppSharedProperties mProperties;

    /**
     * The root view of the {@link TermuxActivity}.
     */
    TermuxActivityRootView mTermuxActivityRootView;

    /**
     * The space at the bottom of {@link @mTermuxActivityRootView} of the {@link TermuxActivity}.
     */
    View mTermuxActivityBottomSpaceView;

    /**
     * The terminal extra keys view.
     */
    ExtraKeysView mExtraKeysView;

    /**
     * The client for the {@link #mExtraKeysView}.
     */
    TermuxTerminalExtraKeys mTermuxTerminalExtraKeys;

    /**
     * The termux sessions list controller.
     */
    TermuxSessionsListViewController mTermuxSessionListViewController;

    /**
     * The {@link TermuxActivity} broadcast receiver for various things like terminal style configuration changes.
     */
    private final BroadcastReceiver mTermuxActivityBroadcastReceiver = new TermuxActivityBroadcastReceiver();

    /**
     * The last toast shown, used cancel current toast before showing new in {@link #showToast(String, boolean)}.
     */
    Toast mLastToast;

    /**
     * If between onResume() and onStop(). Note that only one session is in the foreground of the terminal view at the
     * time, so if the session causing a change is not in the foreground it should probably be treated as background.
     */
    private boolean mIsVisible;

    /**
     * If onResume() was called after onCreate().
     */
    private boolean mIsOnResumeAfterOnCreate = false;

    /**
     * If activity was restarted like due to call to {@link #recreate()} after receiving
     * {@link TERMUX_ACTIVITY#ACTION_RELOAD_STYLE}, system dark night mode was changed or activity
     * was killed by android.
     */
    private boolean mIsActivityRecreated = false;

    /**
     * The {@link TermuxActivity} is in an invalid state and must not be run.
     */
    private boolean mIsInvalidState;

    private int mNavBarHeight;

    private float mTerminalToolbarDefaultHeight;


    private static final int CONTEXT_MENU_SELECT_URL_ID = 0;
    private static final int CONTEXT_MENU_SHARE_TRANSCRIPT_ID = 1;
    private static final int CONTEXT_MENU_SHARE_SELECTED_TEXT = 10;
    private static final int CONTEXT_MENU_AUTOFILL_USERNAME = 11;
    private static final int CONTEXT_MENU_AUTOFILL_PASSWORD = 2;
    private static final int CONTEXT_MENU_RESET_TERMINAL_ID = 3;
    private static final int CONTEXT_MENU_KILL_PROCESS_ID = 4;
    private static final int CONTEXT_MENU_STYLING_ID = 5;
    private static final int CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON = 6;
    private static final int CONTEXT_MENU_HELP_ID = 7;
    private static final int CONTEXT_MENU_SETTINGS_ID = 8;
    private static final int CONTEXT_MENU_REPORT_ID = 9;

    private static final String ARG_TERMINAL_TOOLBAR_TEXT_INPUT = "terminal_toolbar_text_input";
    private static final String ARG_ACTIVITY_RECREATED = "activity_recreated";

    /** 中文优化版: 换源/测速快捷指令携带的 extra 标记。 */
    private static final String EXTRA_RUN_SPEEDTEST = "com.termux.app.run_speedtest";

    private static final String LOG_TAG = "TermuxActivity";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Logger.logDebug(LOG_TAG, "onCreate");
        mIsOnResumeAfterOnCreate = true;

        if (savedInstanceState != null)
            mIsActivityRecreated = savedInstanceState.getBoolean(ARG_ACTIVITY_RECREATED, false);

        // Delete ReportInfo serialized object files from cache older than 14 days
        ReportActivity.deleteReportInfoFilesOlderThanXDays(this, 14, false);

        // 中文优化版: 加载属性前先清理旧版中文按键配置并关闭响铃震动，确保立即生效
        TermuxCNSetup.cleanupLegacyProperties();

        // Load Termux app SharedProperties from disk
        mProperties = TermuxAppSharedProperties.getProperties();
        reloadProperties();

        setActivityTheme();

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_termux);

        // Load termux shared preferences
        // This will also fail if TermuxConstants.TERMUX_PACKAGE_NAME does not equal applicationId
        mPreferences = TermuxAppSharedPreferences.build(this, true);
        if (mPreferences == null) {
            // An AlertDialog should have shown to kill the app, so we don't continue running activity code
            mIsInvalidState = true;
            return;
        }

        setMargins();

        mTermuxActivityRootView = findViewById(R.id.activity_termux_root_view);
        mTermuxActivityRootView.setActivity(this);
        mTermuxActivityBottomSpaceView = findViewById(R.id.activity_termux_bottom_space_view);
        mTermuxActivityRootView.setOnApplyWindowInsetsListener(new TermuxActivityRootView.WindowInsetsListener());

        View content = findViewById(android.R.id.content);
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            mNavBarHeight = insets.getSystemWindowInsetBottom();
            return insets;
        });

        if (mProperties.isUsingFullScreen()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }

        setTermuxTerminalViewAndClients();

        setTerminalToolbarView(savedInstanceState);

        setSettingsButtonView();

        setNewSessionButtonView();

        setToggleKeyboardView();

        setupCnFab();

        // 中文优化版: 让主题同时作用于终端背景、状态栏、附加按键栏与侧栏会话页
        applyCnTerminalTheme();
        applyCnDrawerTheme();

        registerForContextMenu(mTerminalView);

        FileReceiverActivity.updateFileReceiverActivityComponentsState(this);

        try {
            // Start the {@link TermuxService} and make it run regardless of who is bound to it
            Intent serviceIntent = new Intent(this, TermuxService.class);
            startService(serviceIntent);

            // Attempt to bind to the service, this will call the {@link #onServiceConnected(ComponentName, IBinder)}
            // callback if it succeeds.
            if (!bindService(serviceIntent, this, 0))
                throw new RuntimeException("bindService() failed");
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG,"TermuxActivity failed to start TermuxService", e);
            Logger.showToast(this,
                getString(e.getMessage() != null && e.getMessage().contains("app is in background") ?
                    R.string.error_termux_service_start_failed_bg : R.string.error_termux_service_start_failed_general),
                true);
            mIsInvalidState = true;
            return;
        }

        // Send the {@link TermuxConstants#BROADCAST_TERMUX_OPENED} broadcast to notify apps that Termux
        // app has been opened.
        TermuxUtils.sendTermuxOpenedBroadcast(this);
    }

    @Override
    public void onStart() {
        super.onStart();

        Logger.logDebug(LOG_TAG, "onStart");

        if (mIsInvalidState) return;

        mIsVisible = true;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStart();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onStart();

        if (mPreferences.isTerminalMarginAdjustmentEnabled())
            addTermuxActivityRootViewGlobalLayoutListener();

        registerTermuxActivityBroadcastReceiver();
    }

    @Override
    public void onResume() {
        super.onResume();

        Logger.logVerbose(LOG_TAG, "onResume");

        if (mIsInvalidState) return;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onResume();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onResume();

        // Check if a crash happened on last run of the app or if a plugin crashed and show a
        // notification with the crash details if it did
        TermuxCrashUtils.notifyAppCrashFromCrashLogFile(this, LOG_TAG);

        // 中文优化版: 引导用户关闭电池优化以提高会话保活能力 (仅首次提示一次)
        requestKeepAliveIfNeeded();

        mIsOnResumeAfterOnCreate = false;
    }

    /**
     * 中文优化版会话保活: 若电池优化仍开启且尚未提示过，则引导用户关闭。
     * 使用 SharedPreferences 标记确保只提示一次，避免反复打扰。
     */
    private void requestKeepAliveIfNeeded() {
        try {
            android.content.SharedPreferences prefs = getSharedPreferences("cn_keepalive", MODE_PRIVATE);
            boolean alreadyAsked = prefs.getBoolean("battery_asked", false);
            if (alreadyAsked) return;

            if (!PermissionUtils.checkIfBatteryOptimizationsDisabled(this)) {
                // 标记为已提示，避免重复弹出
                prefs.edit().putBoolean("battery_asked", true).apply();
                Logger.logInfo(LOG_TAG, "Requesting battery optimization exemption for session keep-alive.");
                PermissionUtils.requestDisableBatteryOptimizations(this);
            }
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to request keep-alive setup", e);
        }
    }

    /**
     * 中文优化版: 若当前 intent 来自“换源/测速”快捷指令，则在会话就绪后
     * 向终端自动写入 termux-cn-speedtest 命令，让用户直观看到测速与切换结果。
     */
    private void runSpeedTestIfRequested(Intent intent) {
        if (intent == null) return;
        if (!intent.getBooleanExtra(EXTRA_RUN_SPEEDTEST, false)) return;

        Logger.logInfo(LOG_TAG, "Speed test shortcut triggered.");
        runCommandInCurrentSession("termux-cn-speedtest");
    }

    private void runCommandInCurrentSession(String command) {
        runCommandInCurrentSession(command, true);
    }

    /**
     * 中文优化版: 在当前会话中执行命令；若会话尚未就绪则每 800ms 重试一次，最多约 10 秒。
     * pressEnter 为 false 时只把命令填入输入行（如 pkg install ），等待用户补全参数。
     */
    private void runCommandInCurrentSession(String command, boolean pressEnter) {
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        final int[] attempts = {0};
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    TerminalSession session = getCurrentSession();
                    if (session != null && session.isRunning()) {
                        String cmd = pressEnter ? command + "\n" : command;
                        byte[] bytes = cmd.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        session.write(bytes, 0, bytes.length);
                        return;
                    }
                } catch (Exception e) {
                    Logger.logStackTraceWithMessage(LOG_TAG, "Failed to run command: " + command, e);
                    return;
                }
                if (++attempts[0] < 12) handler.postDelayed(this, 800);
            }
        }, 600);
    }

    /** 中文优化版: 从快捷指令/面板发送命令，没有会话时先新建一个。 */
    private void sendCnCommand(String command, boolean pressEnter) {
        if (getCurrentSession() == null && mTermuxTerminalSessionActivityClient != null) {
            mTermuxTerminalSessionActivityClient.addNewSession(false, null);
        }
        runCommandInCurrentSession(command, pressEnter);
    }

    /** 中文优化版: 右侧可拖动悬浮球，平时几乎透明不挡视线，点一下弹出菜单。 */
    private View mCnFab;

    private int cnDp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private boolean mCnFabPosReady;

    private void setupCnFab() {
        if (mCnFab != null) return;
        final int size = cnDp(42);
        final TextView ball = new TextView(this);
        ball.setText("≡");
        ball.setTextColor(0xFFFFFFFF);
        ball.setTextSize(17f);
        ball.setGravity(Gravity.CENTER);
        ball.setAlpha(0.45f);
        ball.setElevation(cnDp(6));
        ball.setContentDescription("菜单");
        mCnFab = ball;
        CnSheets.setAnchor(ball);
        applyCnFabTheme();
        boolean fabVisible = getSharedPreferences(PREFS_CN_FAB, MODE_PRIVATE)
            .getBoolean(KEY_FAB_VISIBLE, true);
        ball.setVisibility(fabVisible ? View.VISIBLE : View.GONE);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size,
            Gravity.TOP | Gravity.START);
        lp.leftMargin = 0;
        lp.topMargin = 0;
        try {
            addContentView(ball, lp);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to add floating menu button", e);
            return;
        }

        ball.setOnTouchListener(new View.OnTouchListener() {
            float downRawX, downRawY, startX, startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downRawX = e.getRawX();
                        downRawY = e.getRawY();
                        startX = v.getX();
                        startY = v.getY();
                        moved = false;
                        v.animate().cancel();
                        v.setAlpha(0.95f);
                        if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - downRawX;
                        float dy = e.getRawY() - downRawY;
                        if (Math.abs(dx) > cnDp(4) || Math.abs(dy) > cnDp(4)) moved = true;
                        if (moved) moveCnFab(v, startX + dx, startY + dy);
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                        v.setAlpha(0.45f);
                        if (!moved) {
                            showCnMainMenu();
                        } else {
                            snapCnFab(v);
                        }
                        return true;
                }
                return false;
            }
        });

        // 等父容器完成布局后恢复上次拖动位置；之后键盘变化时防止球被顶出屏幕
        final View parent = (View) ball.getParent();
        if (parent != null) {
            parent.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (!mCnFabPosReady) {
                    if (v.getWidth() <= 0 || v.getHeight() <= 0) return;
                    mCnFabPosReady = true;
                    restoreCnFabPosition(ball);
                } else {
                    clampCnFab(ball);
                }
            });
        }
        ball.post(() -> {
            if (mCnFabPosReady) return;
            View p = (View) ball.getParent();
            if (p != null && p.getWidth() > 0 && p.getHeight() > 0) {
                mCnFabPosReady = true;
                restoreCnFabPosition(ball);
            }
        });
    }

    private void applyCnFabTheme() {
        if (mCnFab == null) return;
        CnTheme.Theme t = CnTheme.get(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        if (t.hasGradient()) {
            g.setOrientation(GradientDrawable.Orientation.TL_BR);
            g.setColors(new int[]{
                (t.gradStart & 0x00FFFFFF) | 0xE6000000,
                (t.gradEnd & 0x00FFFFFF) | 0xE6000000});
        } else {
            g.setColor((t.accent & 0x00FFFFFF) | 0xE6000000);
        }
        g.setStroke(cnDp(1), 0x66FFFFFF);
        mCnFab.setBackground(g);
    }

    /** 中文优化版: 音量加显示悬浮球，音量减隐藏悬浮球（同时保留系统音量调节）。 */
    private static final String PREFS_CN_FAB = "cn_fab";
    private static final String KEY_FAB_VISIBLE = "visible";

    private void setCnFabVisible(boolean visible) {
        if (mCnFab == null) return;
        boolean currentlyVisible = mCnFab.getVisibility() == View.VISIBLE;
        getSharedPreferences(PREFS_CN_FAB, MODE_PRIVATE)
            .edit().putBoolean(KEY_FAB_VISIBLE, visible).apply();
        if (visible == currentlyVisible) return;
        if (visible) {
            mCnFab.animate().cancel();
            mCnFab.setVisibility(View.VISIBLE);
            mCnFab.setAlpha(0f);
            mCnFab.animate().alpha(0.45f).setDuration(150).start();
        } else {
            CnSheets.dismissPanel();
            mCnFab.animate().cancel();
            mCnFab.animate().alpha(0f).setDuration(120).withEndAction(() -> {
                if (mCnFab != null) mCnFab.setVisibility(View.GONE);
            }).start();
        }
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (event != null && event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == android.view.KeyEvent.KEYCODE_VOLUME_UP) {
                setCnFabVisible(true);
            } else if (code == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) {
                setCnFabVisible(false);
            }
        }
        return super.dispatchKeyEvent(event);
    }

    /**
     * 中文优化版: 把当前主题的底色应用到终端本身（colors.properties），
     * 同时同步状态栏、窗口底色、附加按键栏，避免只有菜单变色、终端仍是纯黑。
     */
    private void applyCnTerminalTheme() {
        try {
            CnBackground.Palette pal = CnBackground.palette(this, CnBackground.getIndex(this));
            int bg = pal.background;
            int fg = pal.foreground;
            int cursor = pal.cursor;

            File colorsFile = TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE;
            File parent = colorsFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();

            Properties props = new Properties();
            if (colorsFile.isFile()) {
                try (InputStream in = new FileInputStream(colorsFile)) {
                    props.load(in);
                } catch (Exception ignored) {
                }
            }
            props.setProperty("background", String.format("#%06X", 0xFFFFFF & bg));
            props.setProperty("foreground", String.format("#%06X", 0xFFFFFF & fg));
            props.setProperty("cursor", String.format("#%06X", 0xFFFFFF & cursor));
            // 背景专属 16 色 ANSI，让 ls/git/提示符等彩色输出与场景协调
            for (int i = 0; i < 16 && i < pal.ansi.length; i++) {
                props.setProperty("color" + i, String.format("#%06X", 0xFFFFFF & pal.ansi[i]));
            }
            try (OutputStream out = new FileOutputStream(colorsFile)) {
                props.store(out, "Termux CN theme");
            }

            TerminalColors.COLOR_SCHEME.updateWith(props);
            TerminalSession session = getCurrentSession();
            if (session != null && session.getEmulator() != null) {
                session.getEmulator().mColors.reset();
            }

            getWindow().setBackgroundDrawable(new ColorDrawable(bg));
            getWindow().getDecorView().setBackgroundColor(bg);
            getWindow().setStatusBarColor(bg);
            getWindow().setNavigationBarColor(bg);

            View toolbarPager = findViewById(R.id.terminal_toolbar_view_pager);
            if (toolbarPager != null) toolbarPager.setBackgroundColor(bg);
            applyCnTerminalBackground();
            applyCnExtraKeysColors();
            if (getTerminalView() != null) getTerminalView().invalidate();
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to apply cn terminal theme", e);
        }
    }

    private static int cnLighten(int color, float amount) {
        int r = (int) (android.graphics.Color.red(color) + (255 - android.graphics.Color.red(color)) * amount);
        int g = (int) (android.graphics.Color.green(color) + (255 - android.graphics.Color.green(color)) * amount);
        int b = (int) (android.graphics.Color.blue(color) + (255 - android.graphics.Color.blue(color)) * amount);
        return android.graphics.Color.rgb(r, g, b);
    }

    /** 中文优化版: 让附加按键栏跟随主题/背景配色，避免点击后残留黑块或文字看不清。 */
    private void applyCnExtraKeysColors() {
        if (mExtraKeysView == null) return;
        CnBackground.Palette pal = CnBackground.palette(this, CnBackground.getIndex(this));
        int activeBg = (cnLighten(pal.accent, 0.12f) & 0x00FFFFFF) | 0x66000000;
        mExtraKeysView.setButtonColors(pal.foreground, 0xFFFFFFFF, 0x00000000, activeBg);
        mExtraKeysView.refreshButtonColors();
    }

    /** 中文优化版: 应用自定义终端背景；默认时跟随主题纯色。 */
    private void applyCnTerminalBackground() {
        TerminalView tv = getTerminalView();
        if (tv == null) return;
        int idx = CnBackground.getIndex(this);
        if (idx == 0) {
            tv.setBackground(null);
        } else {
            int w = tv.getWidth() > 0 ? tv.getWidth() : getResources().getDisplayMetrics().widthPixels;
            int h = tv.getHeight() > 0 ? tv.getHeight() : getResources().getDisplayMetrics().heightPixels;
            tv.setBackground(CnBackground.drawable(this, idx, Math.max(w, 360), Math.max(h, 640)));
        }
        tv.invalidate();
    }

    private static final String KEY_FAB_X = "x_ratio";
    private static final String KEY_FAB_Y = "y_dp";

    private void moveCnFab(View v, float x, float y) {
        View parent = (View) v.getParent();
        if (parent == null) return;
        float maxX = Math.max(0, parent.getWidth() - v.getWidth());
        float maxY = Math.max(0, parent.getHeight() - v.getHeight());
        v.setX(Math.max(0f, Math.min(x, maxX)));
        v.setY(Math.max(0f, Math.min(y, maxY)));
    }

    private void clampCnFab(View v) {
        moveCnFab(v, v.getX(), v.getY());
    }

    private void snapCnFab(final View v) {
        View parent = (View) v.getParent();
        if (parent == null) return;
        int size = v.getWidth() > 0 ? v.getWidth() : cnDp(42);
        float maxX = Math.max(0, parent.getWidth() - size);
        boolean toLeft = v.getX() < maxX / 2f;
        v.animate().x(toLeft ? 0f : maxX).setDuration(160)
            .withEndAction(() -> saveCnFabPosition(v)).start();
    }

    private void restoreCnFabPosition(View v) {
        View parent = (View) v.getParent();
        if (parent == null) return;
        int pw = parent.getWidth(), ph = parent.getHeight();
        if (pw <= 0 || ph <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        android.content.SharedPreferences sp = getSharedPreferences(PREFS_CN_FAB, MODE_PRIVATE);
        float x = sp.contains(KEY_FAB_X)
            ? sp.getFloat(KEY_FAB_X, 1f) * pw
            : pw - v.getWidth() - cnDp(2);
        float y = sp.getFloat(KEY_FAB_Y, 170f) * density;
        moveCnFab(v, x, y);
    }

    private void saveCnFabPosition(View v) {
        View parent = (View) v.getParent();
        if (parent == null || parent.getWidth() <= 0) return;
        float ratio = Math.max(0f, Math.min(1f, v.getX() / parent.getWidth()));
        float yDp = v.getY() / getResources().getDisplayMetrics().density;
        getSharedPreferences(PREFS_CN_FAB, MODE_PRIVATE).edit()
            .putFloat(KEY_FAB_X, ratio)
            .putFloat(KEY_FAB_Y, yDp)
            .apply();
    }

    /** 中文优化版: 自绘深色主菜单（替代系统默认菜单）。 */
    private void showCnMainMenu() {
        try {
            java.util.List<CnSheets.MenuItem> items = new java.util.ArrayList<>();

            items.add(new CnSheets.MenuItem("＋", getString(R.string.cn_menu_new_session),
                null, 0xFF2A6DD9,
                () -> mTermuxTerminalSessionActivityClient.addNewSession(false, null)));

            items.add(new CnSheets.MenuItem("☰", getString(R.string.cn_menu_sessions),
                null, 0xFF1B8A72,
                () -> {
                    try {
                        getDrawer().openDrawer(Gravity.LEFT);
                    } catch (Exception e) {
                        Logger.logStackTraceWithMessage(LOG_TAG, "Failed to open drawer", e);
                    }
                }));

            items.add(new CnSheets.MenuItem("🏠", getString(R.string.cn_menu_home),
                null, 0xFF2A6DD9,
                () -> sendCnCommand("cd ~ && pwd", true)));

            items.add(new CnSheets.MenuItem("📁", getString(R.string.cn_menu_storage),
                null, 0xFF1B8A72,
                () -> sendCnCommand("[ -r /storage/emulated/0 ] && cd /storage/emulated/0 && pwd || termux-setup-storage", true)));

            items.add(new CnSheets.MenuItem("⚡", getString(R.string.cn_menu_quick),
                null, 0xFFB0741B,
                this::showCnQuickSheet));

            items.add(new CnSheets.MenuItem("📦", getString(R.string.cn_menu_packages),
                null, 0xFFC0392B,
                this::showCnPackagesSheet));

            items.add(new CnSheets.MenuItem("🌐", getString(R.string.cn_menu_mirror),
                null, 0xFF6A4BB8,
                this::showCnMirrorMenu));

            items.add(new CnSheets.MenuItem("⌨", getString(R.string.cn_menu_keyboard),
                null, 0xFF46587A,
                () -> {
                    if (mTermuxTerminalViewClient != null)
                        mTermuxTerminalViewClient.onToggleSoftKeyboardRequest();
                }));

            items.add(new CnSheets.MenuItem("⚙", getString(R.string.cn_menu_settings),
                null, 0xFF3A4A66,
                this::showCnSettingsSheet));

            CnSheets.showPopupMenu(this, items, mCnFab);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show main menu", e);
        }
    }

    /** 中文优化版: 快捷指令面板（输入框 + 自定义指令 + 常用指令 + 推荐软件包入口）。 */
    private void showCnQuickSheet() {
        try {
            java.util.List<CnSheets.MenuItem> items = new java.util.ArrayList<>();

            items.add(new CnSheets.MenuItem("⇄", getString(R.string.cn_quick_prev_session),
                "switch session", 0xFF3A4A66,
                () -> mTermuxTerminalSessionActivityClient.switchToSession(false)));
            items.add(new CnSheets.MenuItem("⇄", getString(R.string.cn_quick_next_session),
                "switch session", 0xFF3A4A66,
                () -> mTermuxTerminalSessionActivityClient.switchToSession(true)));
            items.add(new CnSheets.MenuItem("🧽", getString(R.string.cn_quick_clear),
                "clear", 0xFF46587A, () -> sendCnCommand("clear", true)));
            items.add(new CnSheets.MenuItem("🏠", getString(R.string.cn_quick_home),
                "cd ~", 0xFF2A6DD9, () -> sendCnCommand("cd ~ && pwd", true)));
            items.add(new CnSheets.MenuItem("📁", getString(R.string.cn_quick_storage),
                "/storage/emulated/0", 0xFF1B8A72,
                () -> sendCnCommand("[ -r /storage/emulated/0 ] && cd /storage/emulated/0 && pwd || termux-setup-storage", true)));
            items.add(new CnSheets.MenuItem("📦", getString(R.string.cn_pkg_title),
                getString(R.string.cn_quick_packages_sub), 0xFFC0392B, this::showCnPackagesSheet));
            items.add(new CnSheets.MenuItem("⟳", getString(R.string.cn_quick_update),
                "pkg update", 0xFF2A6DD9, () -> sendCnCommand("pkg update", true)));
            items.add(new CnSheets.MenuItem("↑", getString(R.string.cn_quick_upgrade),
                "pkg upgrade", 0xFF1B8A72, () -> sendCnCommand("pkg upgrade", true)));
            items.add(new CnSheets.MenuItem("🛠", getString(R.string.cn_quick_repair),
                "termux-cn-repair", 0xFFC0392B,
                () -> sendCnCommand("termux-cn-repair", true)));
            items.add(new CnSheets.MenuItem("＋", getString(R.string.cn_quick_install),
                "pkg install <包名>", 0xFFB0741B, () -> sendCnCommand("pkg install ", false)));
            items.add(new CnSheets.MenuItem("🔍", getString(R.string.cn_quick_search),
                "pkg search <关键字>", 0xFF2A6DD9, () -> sendCnCommand("pkg search ", false)));
            items.add(new CnSheets.MenuItem("🧹", getString(R.string.cn_quick_clean),
                "pkg clean -y", 0xFF46587A, () -> sendCnCommand("pkg clean -y", true)));
            items.add(new CnSheets.MenuItem("📁", getString(R.string.cn_quick_ls),
                "ls -la", 0xFF1B8A72, () -> sendCnCommand("ls -la", true)));
            items.add(new CnSheets.MenuItem("💾", getString(R.string.cn_quick_df),
                "df -h", 0xFF6A4BB8, () -> sendCnCommand("df -h", true)));
            items.add(new CnSheets.MenuItem("🌐", getString(R.string.cn_quick_sources),
                "termux-cn-source", 0xFF3A4A66, () -> sendCnCommand("termux-cn-source", true)));
            items.add(new CnSheets.MenuItem("⚡", getString(R.string.cn_quick_speedtest),
                "termux-cn-speedtest", 0xFFC0392B, () -> sendCnCommand("termux-cn-speedtest", true)));

            CnSheets.showQuickSheet(this, this::sendCnCommand, items);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show quick sheet", e);
        }
    }

    /** 中文优化版: 国内源面板（实时延迟 + 点击立即切换）。 */
    private void showCnMirrorMenu() {
        try {
            CnSheets.showMirrorSheet(this, CnSheets.defaultMirrors(), getCurrentMirrorUrl(),
                this::switchMirrorTo);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show mirror sheet", e);
        }
    }

    /** 中文优化版: 推荐软件包清单。 */
    private void showCnPackagesSheet() {
        try {
            CnSheets.showPackagesSheet(this, CnSheets.defaultPackageSections(this), this::sendCnCommand);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show packages sheet", e);
        }
    }

    /** 中文优化版: 导入自定义包名（保存到推荐列表或直接安装）。 */
    private void showCnImportPackagesSheet() {
        try {
            CnSheets.showImportPackagesSheet(this, this::sendCnCommand);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show import packages sheet", e);
        }
    }

    /** 读取当前国内源：优先 sources.list.d/main.sources (deb822)，其次旧版 sources.list。 */
    private String getCurrentMirrorUrl() {
        try {
            java.io.File mainSources = new java.io.File(TermuxConstants.TERMUX_PREFIX_DIR_PATH
                + "/etc/apt/sources.list.d/main.sources");
            String uri = readDeb822Uri(mainSources);
            if (uri != null) return uri;

            java.io.File f = new java.io.File(TermuxConstants.TERMUX_PREFIX_DIR_PATH + "/etc/apt/sources.list");
            if (!f.exists()) return null;
            try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(f), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("deb ")) {
                        String[] parts = line.split("\\s+");
                        if (parts.length >= 2) return parts[1].replaceAll("/+$", "");
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String readDeb822Uri(java.io.File f) {
        if (f == null || !f.exists()) return null;
        try (java.io.BufferedReader br = new java.io.BufferedReader(
            new java.io.InputStreamReader(new java.io.FileInputStream(f), java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("URIs:")) {
                    String v = line.substring(5).trim();
                    int sp = v.indexOf(' ');
                    if (sp > 0) v = v.substring(0, sp);
                    if (!v.isEmpty()) return v.replaceAll("/+$", "");
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * 切换到指定国内源。
     * 关键：新版 pkg 使用 sources.list.d/main.sources，必须同时改它并删掉旧 sources.list，
     * 否则 apt 仍会去官方海外源拉取，表现为“换了国内源还是慢”。
     */
    private void switchMirrorTo(CnSheets.Mirror mirror) {
        try {
            String prefix = TermuxConstants.TERMUX_PREFIX_DIR_PATH;
            java.io.File etcApt = new java.io.File(prefix, "etc/apt");
            java.io.File listDir = new java.io.File(etcApt, "sources.list.d");
            java.io.File termuxDir = new java.io.File(prefix, "etc/termux");
            if (!etcApt.exists()) etcApt.mkdirs();
            if (!listDir.exists()) listDir.mkdirs();
            if (!termuxDir.exists()) termuxDir.mkdirs();

            String host = mirror.url.replaceFirst("^https?://", "").split("/")[0];
            java.io.File mirrorFile = new java.io.File(prefix
                + "/etc/termux/mirrors/chinese_mainland/" + host);
            if (!mirrorFile.exists()) {
                // 新增源（北大/浙大等）可能还没有官方镜像描述文件，按标准路径自动补全
                java.io.File mirrorParent = mirrorFile.getParentFile();
                if (mirrorParent != null && !mirrorParent.exists()) mirrorParent.mkdirs();
                String suffix = "termux-main";
                String baseUrl = mirror.url.endsWith(suffix)
                    ? mirror.url.substring(0, mirror.url.length() - suffix.length()) : mirror.url + "/";
                writeTextFile(mirrorFile,
                    "MAIN=\"" + mirror.url + "\"\n"
                    + "ROOT=\"" + baseUrl + "termux-root\"\n"
                    + "X11=\"" + baseUrl + "termux-x11\"\n"
                    + "WEIGHT=\"1\"\n");
            }

            String mainUrl = readMirrorValue(mirrorFile, "MAIN");
            if (mainUrl == null || mainUrl.isEmpty()) mainUrl = mirror.url;
            String rootUrl = readMirrorValue(mirrorFile, "ROOT");
            String x11Url = readMirrorValue(mirrorFile, "X11");

            java.io.File mainSources = new java.io.File(listDir, "main.sources");
            if (mainSources.exists()) {
                replaceDeb822Uri(mainSources, mainUrl);
                // 旧的 sources.list 会导致同一个主源被 apt 读取两次，删掉
                java.io.File legacySources = new java.io.File(etcApt, "sources.list");
                if (legacySources.exists()) legacySources.delete();
            } else {
                writeTextFile(new java.io.File(etcApt, "sources.list"),
                    "deb " + mainUrl + " stable main\n");
            }

            // 已安装的 x11 / root 仓库也切到同一镜像
            replaceDeb822UriIfExists(new java.io.File(listDir, "root.sources"), rootUrl);
            replaceDeb822UriIfExists(new java.io.File(listDir, "x11.sources"), x11Url);
            java.io.File rootList = new java.io.File(listDir, "root.list");
            if (rootList.exists() && rootUrl != null && !rootUrl.isEmpty())
                writeTextFile(rootList, "deb " + rootUrl + " root stable\n");
            java.io.File x11List = new java.io.File(listDir, "x11.list");
            if (x11List.exists() && x11Url != null && !x11Url.isEmpty())
                writeTextFile(x11List, "deb " + x11Url + " x11 main\n");

            // 删除旧版遗留的独立 list 文件
            java.io.File legacy = new java.io.File(listDir, "termux-cn-fastest.list");
            if (legacy.exists()) legacy.delete();

            setChosenMirror(mirrorFile);
            clearAptIndexCache(prefix);
            Toast.makeText(this, getString(R.string.cn_mirror_switched, mirror.name), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to switch mirror", e);
            Toast.makeText(this, "切换失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** 从镜像描述文件里读取 MAIN / ROOT / X11 等字段（格式：KEY="https://..."）。 */
    private static String readMirrorValue(java.io.File file, String key) {
        if (file == null || !file.exists()) return null;
        try (java.io.BufferedReader br = new java.io.BufferedReader(
            new java.io.InputStreamReader(new java.io.FileInputStream(file), java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("#") || !line.startsWith(key + "=")) continue;
                String v = line.substring(key.length() + 1).trim();
                if (v.length() >= 2 && ((v.startsWith("\"") && v.endsWith("\""))
                    || (v.startsWith("'") && v.endsWith("'")))) {
                    v = v.substring(1, v.length() - 1);
                }
                return v;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void replaceDeb822UriIfExists(java.io.File f, String url) {
        if (f != null && f.exists() && url != null && !url.isEmpty()) {
            replaceDeb822Uri(f, url);
        }
    }

    /** 替换 deb822 文件里的 URIs 行；找不到则补一行。 */
    private static void replaceDeb822Uri(java.io.File file, String url) {
        try {
            java.util.List<String> lines = new java.util.ArrayList<>();
            boolean replaced = false;
            try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(file), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (!replaced && line.trim().startsWith("URIs:")) {
                        lines.add("URIs: " + url);
                        replaced = true;
                    } else {
                        lines.add(line);
                    }
                }
            }
            if (!replaced) lines.add("URIs: " + url);
            StringBuilder sb = new StringBuilder();
            for (String l : lines) sb.append(l).append('\n');
            writeTextFile(file, sb.toString());
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to update deb822 source: " + file, e);
        }
    }

    private static void writeTextFile(java.io.File file, String content) throws Exception {
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(file, false)) {
            fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /** 设置 pkg 的 chosen_mirrors，避免 pkg 报 "No mirror or mirror group selected" 并乱选源。 */
    private void setChosenMirror(java.io.File mirrorFile) {
        try {
            if (mirrorFile == null || !mirrorFile.exists()) return;
            java.io.File termuxDir = new java.io.File(TermuxConstants.TERMUX_PREFIX_DIR_PATH + "/etc/termux");
            if (!termuxDir.exists()) termuxDir.mkdirs();
            java.io.File chosen = new java.io.File(termuxDir, "chosen_mirrors");
            if (chosen.exists()) chosen.delete();
            try {
                android.system.Os.symlink(mirrorFile.getAbsolutePath(), chosen.getAbsolutePath());
            } catch (Exception e) {
                java.io.FileInputStream in = new java.io.FileInputStream(mirrorFile);
                java.io.FileOutputStream out = new java.io.FileOutputStream(chosen);
                try {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                } finally {
                    in.close();
                    out.close();
                }
            }
        } catch (Exception ignored) {
        }
    }

    /** 清掉旧源留下的 apt 索引和 pkg 缓存，避免继续读取官方源的旧索引。 */
    private static void clearAptIndexCache(String prefix) {
        try {
            java.io.File listsDir = new java.io.File(prefix, "var/lib/apt/lists");
            java.io.File[] children = listsDir.listFiles();
            if (children != null) {
                for (java.io.File c : children) {
                    if ("lock".equals(c.getName())) continue;
                    if (c.isDirectory()) clearDirectoryContents(c);
                    else c.delete();
                }
            }
            java.io.File pkgCache = new java.io.File(
                TermuxConstants.TERMUX_INTERNAL_PRIVATE_APP_DATA_DIR_PATH + "/cache/apt/pkgcache.bin");
            if (pkgCache.exists()) pkgCache.delete();
        } catch (Exception ignored) {
        }
    }

    private static void clearDirectoryContents(java.io.File dir) {
        java.io.File[] children = dir.listFiles();
        if (children == null) return;
        for (java.io.File c : children) {
            if (c.isDirectory()) clearDirectoryContents(c);
            else c.delete();
        }
    }

    /** 中文优化版: 自研设置中心（分组卡片 + 右侧当前值，紧凑不挡眼）。 */
    private void showCnSettingsSheet() {
        try {
            java.util.List<CnSheets.SettingGroup> groups = new java.util.ArrayList<>();

            // 外观
            java.util.List<CnSheets.SettingRow> appearance = new java.util.ArrayList<>();
            int bgIdx = CnBackground.getIndex(this);
            String colorValue = CnTheme.get(this).name
                + (bgIdx == 0 ? "" : " · " + CnBackground.name(this, bgIdx));
            appearance.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_theme), getString(R.string.cn_settings_theme_sub),
                colorValue, this::showCnThemeSheet, "🎨", 0xFFB58CFF));
            appearance.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_display), getString(R.string.cn_settings_display_sub),
                getString(CnDisplay.modeNameRes(CnDisplay.getMode(this))),
                this::showCnDisplayMenu, "✦", 0xFF8B5CF6));
            appearance.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_welcome), getString(R.string.cn_settings_welcome_sub),
                getString(CnDisplay.welcomeNameRes(CnDisplay.getWelcomeStyle(this))),
                this::showCnWelcomeMenu, "❝", 0xFFE08A5C));
            groups.add(new CnSheets.SettingGroup(getString(R.string.cn_settings_appearance), appearance));

            // 终端
            java.util.List<CnSheets.SettingRow> terminal = new java.util.ArrayList<>();
            int font = getPreferences().getFontSize();
            terminal.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_font), null,
                getString(R.string.cn_settings_font_value, font), this::showCnFontSizeMenu, "Aa", 0xFF3B82F6));
            boolean bellOn = mProperties != null && mProperties.getBellBehaviour()
                == TermuxPropertyConstants.IVALUE_BELL_BEHAVIOUR_VIBRATE;
            terminal.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_bell), null,
                getString(bellOn ? R.string.cn_settings_bell_value_on : R.string.cn_settings_bell_value_off),
                this::toggleCnBell, "♪", 0xFFCF8A1E));
            terminal.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_timer), getString(R.string.cn_settings_timer_sub),
                getString(CnDisplay.timerNameRes(CnDisplay.getTimerMode(this))),
                this::showCnTimerMenu, "◷", 0xFF0EA5A5));
            groups.add(new CnSheets.SettingGroup(getString(R.string.cn_settings_terminal), terminal));

            // 系统
            java.util.List<CnSheets.SettingRow> system = new java.util.ArrayList<>();
            boolean batteryOk = false;
            try {
                batteryOk = PermissionUtils.checkIfBatteryOptimizationsDisabled(this);
            } catch (Exception ignored) {
            }
            final boolean batteryAllowed = batteryOk;
            system.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_battery), null,
                getString(batteryAllowed ? R.string.cn_settings_battery_allowed : R.string.cn_settings_battery_denied),
                () -> {
                    try {
                        if (!PermissionUtils.checkIfBatteryOptimizationsDisabled(this))
                            PermissionUtils.requestDisableBatteryOptimizations(this);
                    } catch (Exception ignored) {
                    }
                }, "⚡", 0xFF2FA35F));
            system.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_mirror), null,
                getString(R.string.cn_settings_mirror_value), this::showCnMirrorMenu, "🌐", 0xFF7C5CE0));
            int pkgCount = 0;
            for (CnSheets.PackageSection section : CnSheets.defaultPackageSections(this))
                pkgCount += section.packages.size();
            system.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_packages), null,
                getString(R.string.cn_settings_packages_value, pkgCount), this::showCnPackagesSheet, "📦", 0xFFD2507A));
            int importedCount = CnSheets.loadImportedPackages(this).size();
            system.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_import), getString(R.string.cn_settings_import_sub),
                getString(R.string.cn_settings_import_value, importedCount),
                this::showCnImportPackagesSheet, "＋", 0xFF16A085));
            groups.add(new CnSheets.SettingGroup(getString(R.string.cn_settings_system), system));

            // 关于
            java.util.List<CnSheets.SettingRow> about = new java.util.ArrayList<>();
            about.add(new CnSheets.SettingRow(
                getString(R.string.cn_settings_about), getString(R.string.cn_about_author_value),
                getString(R.string.cn_settings_about_value), this::showCnAbout, "ⓘ", 0xFF5B8DEF));
            groups.add(new CnSheets.SettingGroup(getString(R.string.cn_settings_about_group), about));

            CnSheets.showSettingsSheet(this, groups, getString(R.string.cn_settings_footer));
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show settings sheet", e);
        }
    }

    /** 中文优化版: 配色与背景（选配色即默认背景跟随配色；场景背景为次级入口）。 */
    private void showCnThemeSheet() {
        try {
            CnSheets.showThemeSheet(this, CnTheme.getIndex(this), CnBackground.getIndex(this),
                idx -> {
                    CnTheme.setIndex(this, idx);
                    // 选择配色时回到默认背景，让背景直接跟随配色，避免配色与场景背景互相打架
                    CnBackground.setIndex(this, 0);
                    applyCnFabTheme();
                    applyCnTerminalTheme();
                    applyCnDrawerTheme();
                    Toast.makeText(this, getString(R.string.cn_theme_applied, CnTheme.at(idx).name),
                        Toast.LENGTH_SHORT).show();
                }, this::showCnBackgroundSheet);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show theme sheet", e);
        }
    }

    /** 中文优化版: 终端背景选择（默认跟随主题，或全新自绘场景背景）。 */
    private void showCnBackgroundSheet() {
        try {
            final int current = CnBackground.getIndex(this);
            CnSheets.showBackgroundSheet(this, current, idx -> {
                CnBackground.setIndex(this, idx);
                applyCnTerminalTheme();
                Toast.makeText(this, getString(R.string.cn_bg_applied, CnBackground.name(this, idx)),
                    Toast.LENGTH_SHORT).show();
            });
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show background sheet", e);
        }
    }

    /** 中文优化版: 终端显示风格（优化版 / 经典中文版 / 原生 Termux）。 */
    private void showCnDisplayMenu() {
        try {
            final int cur = CnDisplay.getMode(this);
            java.util.List<CnSheets.MenuItem> items = new java.util.ArrayList<>();
            items.add(new CnSheets.MenuItem("◆", getString(R.string.cn_display_classic),
                cur == CnDisplay.MODE_CLASSIC ? getString(R.string.cn_mirror_current) : "",
                0xFFD88A3C, () -> applyCnDisplayMode(CnDisplay.MODE_CLASSIC)));
            items.add(new CnSheets.MenuItem("✦", getString(R.string.cn_display_opt),
                cur == CnDisplay.MODE_OPTIMIZED ? getString(R.string.cn_mirror_current) : "",
                0xFFB58CFF, () -> applyCnDisplayMode(CnDisplay.MODE_OPTIMIZED)));
            items.add(new CnSheets.MenuItem("▢", getString(R.string.cn_display_native),
                cur == CnDisplay.MODE_NATIVE ? getString(R.string.cn_mirror_current) : "",
                0xFF5B8DEF, () -> applyCnDisplayMode(CnDisplay.MODE_NATIVE)));
            CnSheets.showList(this, getString(R.string.cn_display_title),
                getString(R.string.cn_display_sub), items);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show display menu", e);
        }
    }

    private void applyCnDisplayMode(int mode) {
        CnDisplay.setMode(this, mode);
        Toast.makeText(this, getString(R.string.cn_display_switched,
            getString(CnDisplay.modeNameRes(mode))), Toast.LENGTH_LONG).show();
        if (mode != CnDisplay.MODE_NATIVE) previewCnWelcome();
    }

    /** 中文优化版: 启动欢迎（开启 / 关闭，切换后即时预览）。 */
    private void showCnWelcomeMenu() {
        try {
            final int cur = CnDisplay.getWelcomeStyle(this);
            java.util.List<CnSheets.MenuItem> items = new java.util.ArrayList<>();
            items.add(new CnSheets.MenuItem("✦", getString(R.string.cn_welcome_on),
                cur == CnDisplay.WELCOME_ON ? getString(R.string.cn_mirror_current) : "",
                0xFF2FB7C9, () -> applyCnWelcomeStyle(CnDisplay.WELCOME_ON)));
            items.add(new CnSheets.MenuItem("○", getString(R.string.cn_welcome_off),
                cur == CnDisplay.WELCOME_OFF ? getString(R.string.cn_mirror_current) : "",
                0xFF64748B, () -> applyCnWelcomeStyle(CnDisplay.WELCOME_OFF)));
            CnSheets.showList(this, getString(R.string.cn_welcome_title),
                getString(R.string.cn_welcome_sub), items);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show welcome menu", e);
        }
    }

    private void applyCnWelcomeStyle(int style) {
        CnDisplay.setWelcomeStyle(this, style);
        Toast.makeText(this, getString(R.string.cn_welcome_switched,
            getString(CnDisplay.welcomeNameRes(style))), Toast.LENGTH_SHORT).show();
        previewCnWelcome();
    }

    /** 在当前终端会话里重载初始化脚本并即时打印一次欢迎，便于挑选风格。 */
    private void previewCnWelcome() {
        try {
            sendCnCommand("clear; . \"$PREFIX/etc/termux-cn/shell_init.sh\"; termux-cn-welcome", true);
        } catch (Exception ignored) {
        }
    }

    /** 中文优化版: 命令计时（每条命令 / 仅慢命令 / 关闭）。 */
    private void showCnTimerMenu() {
        try {
            final int cur = CnDisplay.getTimerMode(this);
            java.util.List<CnSheets.MenuItem> items = new java.util.ArrayList<>();
            items.add(new CnSheets.MenuItem("◷", getString(R.string.cn_timer_all),
                cur == CnDisplay.TIMER_ALL ? getString(R.string.cn_mirror_current) : "",
                0xFF2FB7C9, () -> applyCnTimerMode(CnDisplay.TIMER_ALL)));
            items.add(new CnSheets.MenuItem("◑", getString(R.string.cn_timer_slow),
                cur == CnDisplay.TIMER_SLOW ? getString(R.string.cn_mirror_current) : "",
                0xFFD88A3C, () -> applyCnTimerMode(CnDisplay.TIMER_SLOW)));
            items.add(new CnSheets.MenuItem("○", getString(R.string.cn_timer_off),
                cur == CnDisplay.TIMER_OFF ? getString(R.string.cn_mirror_current) : "",
                0xFF64748B, () -> applyCnTimerMode(CnDisplay.TIMER_OFF)));
            CnSheets.showList(this, getString(R.string.cn_timer_title),
                getString(R.string.cn_timer_sub), items);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show timer menu", e);
        }
    }

    private void applyCnTimerMode(int mode) {
        CnDisplay.setTimerMode(this, mode);
        Toast.makeText(this, getString(R.string.cn_timer_switched,
            getString(CnDisplay.timerNameRes(mode))), Toast.LENGTH_SHORT).show();
    }

    /** 中文优化版: 字体大小选择（立即生效）。 */
    private void showCnFontSizeMenu() {
        try {
            final int current = getPreferences().getFontSize();
            int[] sizes = {10, 12, 14, 16, 18, 20, 22, 24};
            java.util.List<CnSheets.MenuItem> items = new java.util.ArrayList<>();
            for (int size : sizes) {
                final int s = size;
                items.add(new CnSheets.MenuItem("A", size + " sp",
                    size == current ? getString(R.string.cn_mirror_current) : "",
                    0xFF2A6DD9, () -> {
                        getPreferences().setFontSize(s);
                        if (getTerminalView() != null) getTerminalView().setTextSize(s);
                        Toast.makeText(this, s + " sp", Toast.LENGTH_SHORT).show();
                    }));
            }
            CnSheets.showList(this, getString(R.string.cn_settings_font_title),
                getString(R.string.cn_settings_font_sub2), items);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show font size menu", e);
        }
    }

    /** 中文优化版: 切换终端响铃震动。 */
    private void toggleCnBell() {
        boolean bellOn = mProperties != null && mProperties.getBellBehaviour()
            == TermuxPropertyConstants.IVALUE_BELL_BEHAVIOUR_VIBRATE;
        String value = bellOn ? "ignore" : "vibrate";
        setBellCharacterProperty(value);
        Toast.makeText(this, bellOn ? R.string.cn_settings_bell_off : R.string.cn_settings_bell_on,
            Toast.LENGTH_SHORT).show();
    }

    /** 写入 termux.properties 的 bell-character 并重新加载属性。 */
    private void setBellCharacterProperty(String value) {
        try {
            java.io.File propFile = new java.io.File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".termux/termux.properties");
            java.io.File parent = propFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            java.util.List<String> lines = new java.util.ArrayList<>();
            boolean replaced = false;
            if (propFile.exists()) {
                java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream(propFile), java.nio.charset.StandardCharsets.UTF_8));
                String line;
                try {
                    while ((line = br.readLine()) != null) {
                        if (line.trim().startsWith("bell-character")) {
                            if (!replaced) {
                                lines.add("bell-character = " + value);
                                replaced = true;
                            }
                            continue;
                        }
                        lines.add(line);
                    }
                } finally {
                    br.close();
                }
            }
            if (!replaced) lines.add("bell-character = " + value);
            StringBuilder sb = new StringBuilder();
            for (String l : lines) sb.append(l).append('\n');
            java.io.FileOutputStream fos = new java.io.FileOutputStream(propFile, false);
            try {
                fos.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } finally {
                fos.close();
            }
            reloadProperties();
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to set bell-character", e);
        }
    }

    /** 中文优化版: 关于（保留原作者署名与 GPLv3 协议）。 */
    private void showCnAbout() {
        String version = "";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        try {
            CnSheets.showAboutSheet(this, version);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to show about sheet", e);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Logger.logDebug(LOG_TAG, "onNewIntent");

        if (intent == null) return;
        // 中文优化版: 应用已在运行时点击“换源/测速”快捷指令，走 onNewIntent 而不是 onServiceConnected
        if (intent.getBooleanExtra(EXTRA_RUN_SPEEDTEST, false)) {
            if (getCurrentSession() != null) {
                runSpeedTestIfRequested(intent);
            } else {
                if (mTermuxTerminalSessionActivityClient != null)
                    mTermuxTerminalSessionActivityClient.addNewSession(false, null);
                runSpeedTestIfRequested(intent);
            }
            setIntent(null);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();

        Logger.logDebug(LOG_TAG, "onStop");

        if (mIsInvalidState) return;

        mIsVisible = false;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStop();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onStop();

        removeTermuxActivityRootViewGlobalLayoutListener();

        unregisterTermuxActivityBroadcastReceiver();
        getDrawer().closeDrawers();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        Logger.logDebug(LOG_TAG, "onDestroy");

        if (mIsInvalidState) return;

        if (mTermuxService != null) {
            // Do not leave service and session clients with references to activity.
            mTermuxService.unsetTermuxTerminalSessionClient();
            mTermuxService = null;
        }

        try {
            unbindService(this);
        } catch (Exception e) {
            // ignore.
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle savedInstanceState) {
        Logger.logVerbose(LOG_TAG, "onSaveInstanceState");

        super.onSaveInstanceState(savedInstanceState);
        saveTerminalToolbarTextInput(savedInstanceState);
        savedInstanceState.putBoolean(ARG_ACTIVITY_RECREATED, true);
    }





    /**
     * Part of the {@link ServiceConnection} interface. The service is bound with
     * {@link #bindService(Intent, ServiceConnection, int)} in {@link #onCreate(Bundle)} which will cause a call to this
     * callback method.
     */
    @Override
    public void onServiceConnected(ComponentName componentName, IBinder service) {
        Logger.logDebug(LOG_TAG, "onServiceConnected");

        mTermuxService = ((TermuxService.LocalBinder) service).service;

        setTermuxSessionsListView();

        final Intent intent = getIntent();
        setIntent(null);

        if (mTermuxService.isTermuxSessionsEmpty()) {
            if (mIsVisible) {
                    TermuxInstaller.setupBootstrapIfNeeded(TermuxActivity.this, () -> {
                    if (mTermuxService == null) return; // Activity might have been destroyed.
                    // 中文优化版: 首次启动时配置国内源、中文欢迎语、快捷命令
                    // (仅写欢迎语是同步的小文件写入，其余脚本在后台执行，不阻塞界面)
                    TermuxCNSetup.setupIfNeeded(TermuxActivity.this);
                    try {
                        boolean launchFailsafe = false;
                        if (intent != null && intent.getExtras() != null) {
                            launchFailsafe = intent.getExtras().getBoolean(TERMUX_ACTIVITY.EXTRA_FAILSAFE_SESSION, false);
                        }
                        mTermuxTerminalSessionActivityClient.addNewSession(launchFailsafe, null);
                        // 中文优化版: 若来自换源/测速快捷指令，则自动执行测速命令
                        runSpeedTestIfRequested(intent);
                    } catch (WindowManager.BadTokenException e) {
                        // Activity finished - ignore.
                    }
                });
            } else {
                // The service connected while not in foreground - just bail out.
                finishActivityIfNotFinishing();
            }
        } else {
            // 中文优化版: 已有 prefix 时也需要确保初始化完成 (如升级安装场景)
            TermuxCNSetup.setupIfNeeded(TermuxActivity.this);
            // If termux was started from launcher "New session" shortcut and activity is recreated,
            // then the original intent will be re-delivered, resulting in a new session being re-added
            // each time.
            if (!mIsActivityRecreated && intent != null && Intent.ACTION_RUN.equals(intent.getAction())) {
                // Android 7.1 app shortcut from res/xml/shortcuts.xml.
                boolean isFailSafe = intent.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_FAILSAFE_SESSION, false);
                mTermuxTerminalSessionActivityClient.addNewSession(isFailSafe, null);
                // 中文优化版: 若来自换源/测速快捷指令，则自动执行测速命令
                runSpeedTestIfRequested(intent);
            } else {
                mTermuxTerminalSessionActivityClient.setCurrentSession(mTermuxTerminalSessionActivityClient.getCurrentStoredSessionOrLast());
            }
        }

        // Update the {@link TerminalSession} and {@link TerminalEmulator} clients.
        mTermuxService.setTermuxTerminalSessionClient(mTermuxTerminalSessionActivityClient);
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        Logger.logDebug(LOG_TAG, "onServiceDisconnected");

        // Respect being stopped from the {@link TermuxService} notification action.
        finishActivityIfNotFinishing();
    }






    private void reloadProperties() {
        mProperties.loadTermuxPropertiesFromDisk();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onReloadProperties();
    }



    private void setActivityTheme() {
        // Update NightMode.APP_NIGHT_MODE
        TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());

        // Set activity night mode. If NightMode.SYSTEM is set, then android will automatically
        // trigger recreation of activity when uiMode/dark mode configuration is changed so that
        // day or night theme takes affect.
        AppCompatActivityUtils.setNightMode(this, NightMode.getAppNightMode().getName(), true);
    }

    private void setMargins() {
        RelativeLayout relativeLayout = findViewById(R.id.activity_termux_root_relative_layout);
        int marginHorizontal = mProperties.getTerminalMarginHorizontal();
        int marginVertical = mProperties.getTerminalMarginVertical();
        ViewUtils.setLayoutMarginsInDp(relativeLayout, marginHorizontal, marginVertical, marginHorizontal, marginVertical);
    }



    public void addTermuxActivityRootViewGlobalLayoutListener() {
        getTermuxActivityRootView().getViewTreeObserver().addOnGlobalLayoutListener(getTermuxActivityRootView());
    }

    public void removeTermuxActivityRootViewGlobalLayoutListener() {
        if (getTermuxActivityRootView() != null)
            getTermuxActivityRootView().getViewTreeObserver().removeOnGlobalLayoutListener(getTermuxActivityRootView());
    }



    private void setTermuxTerminalViewAndClients() {
        // Set termux terminal view and session clients
        mTermuxTerminalSessionActivityClient = new TermuxTerminalSessionActivityClient(this);
        mTermuxTerminalViewClient = new TermuxTerminalViewClient(this, mTermuxTerminalSessionActivityClient);

        // Set termux terminal view
        mTerminalView = findViewById(R.id.terminal_view);
        mTerminalView.setTerminalViewClient(mTermuxTerminalViewClient);

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onCreate();

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onCreate();
    }

    private void setTermuxSessionsListView() {
        ListView termuxSessionsListView = findViewById(R.id.terminal_sessions_list);
        mTermuxSessionListViewController = new TermuxSessionsListViewController(this, mTermuxService.getTermuxSessions());
        termuxSessionsListView.setAdapter(mTermuxSessionListViewController);
        termuxSessionsListView.setOnItemClickListener(mTermuxSessionListViewController);
        termuxSessionsListView.setOnItemLongClickListener(mTermuxSessionListViewController);
        updateCnDrawerHeader();
    }



    private void setTerminalToolbarView(Bundle savedInstanceState) {
        mTermuxTerminalExtraKeys = new TermuxTerminalExtraKeys(this, mTerminalView,
            mTermuxTerminalViewClient, mTermuxTerminalSessionActivityClient);

        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (mPreferences.shouldShowTerminalToolbar()) terminalToolbarViewPager.setVisibility(View.VISIBLE);

        ViewGroup.LayoutParams layoutParams = terminalToolbarViewPager.getLayoutParams();
        mTerminalToolbarDefaultHeight = layoutParams.height;

        setTerminalToolbarHeight();

        String savedTextInput = null;
        if (savedInstanceState != null)
            savedTextInput = savedInstanceState.getString(ARG_TERMINAL_TOOLBAR_TEXT_INPUT);

        terminalToolbarViewPager.setAdapter(new TerminalToolbarViewPager.PageAdapter(this, savedTextInput));
        terminalToolbarViewPager.addOnPageChangeListener(new TerminalToolbarViewPager.OnPageChangeListener(this, terminalToolbarViewPager));
    }

    private void setTerminalToolbarHeight() {
        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (terminalToolbarViewPager == null) return;

        ViewGroup.LayoutParams layoutParams = terminalToolbarViewPager.getLayoutParams();
        layoutParams.height = Math.round(mTerminalToolbarDefaultHeight *
            (mTermuxTerminalExtraKeys.getExtraKeysInfo() == null ? 0 : mTermuxTerminalExtraKeys.getExtraKeysInfo().getMatrix().length) *
            mProperties.getTerminalToolbarHeightScaleFactor());
        terminalToolbarViewPager.setLayoutParams(layoutParams);
    }

    public void toggleTerminalToolbar() {
        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (terminalToolbarViewPager == null) return;

        final boolean showNow = mPreferences.toogleShowTerminalToolbar();
        Logger.showToast(this, (showNow ? getString(R.string.msg_enabling_terminal_toolbar) : getString(R.string.msg_disabling_terminal_toolbar)), true);
        terminalToolbarViewPager.setVisibility(showNow ? View.VISIBLE : View.GONE);
        if (showNow && isTerminalToolbarTextInputViewSelected()) {
            // Focus the text input view if just revealed.
            findViewById(R.id.terminal_toolbar_text_input).requestFocus();
        }
    }

    private void saveTerminalToolbarTextInput(Bundle savedInstanceState) {
        if (savedInstanceState == null) return;

        final EditText textInputView = findViewById(R.id.terminal_toolbar_text_input);
        if (textInputView != null) {
            String textInput = textInputView.getText().toString();
            if (!textInput.isEmpty()) savedInstanceState.putString(ARG_TERMINAL_TOOLBAR_TEXT_INPUT, textInput);
        }
    }



    private void setSettingsButtonView() {
        // 中文优化版: 侧栏只保留收起按钮，设置入口统一放在悬浮球菜单里
        View closeButton = findViewById(R.id.cn_drawer_close);
        if (closeButton != null) {
            closeButton.setOnClickListener(v -> getDrawer().closeDrawers());
        }
    }

    private void setNewSessionButtonView() {
        View newSessionButton = findViewById(R.id.new_session_button);
        newSessionButton.setOnClickListener(v -> mTermuxTerminalSessionActivityClient.addNewSession(false, null));
        newSessionButton.setOnLongClickListener(v -> {
            TextInputDialogUtils.textInput(TermuxActivity.this, R.string.title_create_named_session, null,
                R.string.action_create_named_session_confirm, text -> mTermuxTerminalSessionActivityClient.addNewSession(false, text),
                R.string.action_new_session_failsafe, text -> mTermuxTerminalSessionActivityClient.addNewSession(true, text),
                -1, null, null);
            return true;
        });
    }

    private void setToggleKeyboardView() {
        findViewById(R.id.toggle_keyboard_button).setOnClickListener(v -> {
            mTermuxTerminalViewClient.onToggleSoftKeyboardRequest();
            getDrawer().closeDrawers();
        });

        findViewById(R.id.toggle_keyboard_button).setOnLongClickListener(v -> {
            toggleTerminalToolbar();
            return true;
        });
    }





    @SuppressLint("RtlHardcoded")
    @Override
    public void onBackPressed() {
        if (getDrawer().isDrawerOpen(Gravity.LEFT)) {
            getDrawer().closeDrawers();
        } else {
            finishActivityIfNotFinishing();
        }
    }

    public void finishActivityIfNotFinishing() {
        // prevent duplicate calls to finish() if called from multiple places
        if (!TermuxActivity.this.isFinishing()) {
            finish();
        }
    }

    /** Show a toast and dismiss the last one if still visible. */
    public void showToast(String text, boolean longDuration) {
        if (text == null || text.isEmpty()) return;
        if (mLastToast != null) mLastToast.cancel();
        mLastToast = Toast.makeText(TermuxActivity.this, text, longDuration ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
        mLastToast.setGravity(Gravity.TOP, 0, 0);
        mLastToast.show();
    }



    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenuInfo menuInfo) {
        TerminalSession currentSession = getCurrentSession();
        if (currentSession == null) return;

        boolean autoFillEnabled = mTerminalView.isAutoFillEnabled();

        menu.add(Menu.NONE, CONTEXT_MENU_SELECT_URL_ID, Menu.NONE, R.string.action_select_url);
        menu.add(Menu.NONE, CONTEXT_MENU_SHARE_TRANSCRIPT_ID, Menu.NONE, R.string.action_share_transcript);
        if (!DataUtils.isNullOrEmpty(mTerminalView.getStoredSelectedText()))
            menu.add(Menu.NONE, CONTEXT_MENU_SHARE_SELECTED_TEXT, Menu.NONE, R.string.action_share_selected_text);
        if (autoFillEnabled)
            menu.add(Menu.NONE, CONTEXT_MENU_AUTOFILL_USERNAME, Menu.NONE, R.string.action_autofill_username);
        if (autoFillEnabled)
            menu.add(Menu.NONE, CONTEXT_MENU_AUTOFILL_PASSWORD, Menu.NONE, R.string.action_autofill_password);
        menu.add(Menu.NONE, CONTEXT_MENU_RESET_TERMINAL_ID, Menu.NONE, R.string.action_reset_terminal);
        menu.add(Menu.NONE, CONTEXT_MENU_KILL_PROCESS_ID, Menu.NONE, getResources().getString(R.string.action_kill_process, getCurrentSession().getPid())).setEnabled(currentSession.isRunning());
        menu.add(Menu.NONE, CONTEXT_MENU_STYLING_ID, Menu.NONE, R.string.action_style_terminal);
        menu.add(Menu.NONE, CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON, Menu.NONE, R.string.action_toggle_keep_screen_on).setCheckable(true).setChecked(mPreferences.shouldKeepScreenOn());
        menu.add(Menu.NONE, CONTEXT_MENU_HELP_ID, Menu.NONE, R.string.action_open_help);
        menu.add(Menu.NONE, CONTEXT_MENU_SETTINGS_ID, Menu.NONE, R.string.action_open_settings);
        menu.add(Menu.NONE, CONTEXT_MENU_REPORT_ID, Menu.NONE, R.string.action_report_issue);
    }

    /** Hook system menu to show context menu instead. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        mTerminalView.showContextMenu();
        return false;
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        TerminalSession session = getCurrentSession();

        switch (item.getItemId()) {
            case CONTEXT_MENU_SELECT_URL_ID:
                mTermuxTerminalViewClient.showUrlSelection();
                return true;
            case CONTEXT_MENU_SHARE_TRANSCRIPT_ID:
                mTermuxTerminalViewClient.shareSessionTranscript();
                return true;
            case CONTEXT_MENU_SHARE_SELECTED_TEXT:
                mTermuxTerminalViewClient.shareSelectedText();
                return true;
            case CONTEXT_MENU_AUTOFILL_USERNAME:
                mTerminalView.requestAutoFillUsername();
                return true;
            case CONTEXT_MENU_AUTOFILL_PASSWORD:
                mTerminalView.requestAutoFillPassword();
                return true;
            case CONTEXT_MENU_RESET_TERMINAL_ID:
                onResetTerminalSession(session);
                return true;
            case CONTEXT_MENU_KILL_PROCESS_ID:
                showKillSessionDialog(session);
                return true;
            case CONTEXT_MENU_STYLING_ID:
                showStylingDialog();
                return true;
            case CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON:
                toggleKeepScreenOn();
                return true;
            case CONTEXT_MENU_HELP_ID:
                ActivityUtils.startActivity(this, new Intent(this, HelpActivity.class));
                return true;
            case CONTEXT_MENU_SETTINGS_ID:
                showCnSettingsSheet();
                return true;
            case CONTEXT_MENU_REPORT_ID:
                mTermuxTerminalViewClient.reportIssueFromTranscript();
                return true;
            default:
                return super.onContextItemSelected(item);
        }
    }

    @Override
    public void onContextMenuClosed(Menu menu) {
        super.onContextMenuClosed(menu);
        // onContextMenuClosed() is triggered twice if back button is pressed to dismiss instead of tap for some reason
        mTerminalView.onContextMenuClosed(menu);
    }

    private void showKillSessionDialog(TerminalSession session) {
        if (session == null) return;

        final AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setIcon(android.R.drawable.ic_dialog_alert);
        b.setMessage(R.string.title_confirm_kill_process);
        b.setPositiveButton(android.R.string.yes, (dialog, id) -> {
            dialog.dismiss();
            session.finishIfRunning();
        });
        b.setNegativeButton(android.R.string.no, null);
        b.show();
    }

    private void onResetTerminalSession(TerminalSession session) {
        if (session != null) {
            session.reset();
            showToast(getResources().getString(R.string.msg_terminal_reset), true);

            if (mTermuxTerminalSessionActivityClient != null)
                mTermuxTerminalSessionActivityClient.onResetTerminalSession();
        }
    }

    private void showStylingDialog() {
        Intent stylingIntent = new Intent();
        stylingIntent.setClassName(TermuxConstants.TERMUX_STYLING_PACKAGE_NAME, TermuxConstants.TERMUX_STYLING_APP.TERMUX_STYLING_ACTIVITY_NAME);
        try {
            startActivity(stylingIntent);
        } catch (ActivityNotFoundException | IllegalArgumentException e) {
            // The startActivity() call is not documented to throw IllegalArgumentException.
            // However, crash reporting shows that it sometimes does, so catch it here.
            new AlertDialog.Builder(this).setMessage(getString(R.string.error_styling_not_installed))
                .setPositiveButton(R.string.action_styling_install,
                    (dialog, which) -> ActivityUtils.startActivity(this, new Intent(Intent.ACTION_VIEW, Uri.parse(TermuxConstants.TERMUX_STYLING_FDROID_PACKAGE_URL))))
                .setNegativeButton(android.R.string.cancel, null).show();
        }
    }
    private void toggleKeepScreenOn() {
        if (mTerminalView.getKeepScreenOn()) {
            mTerminalView.setKeepScreenOn(false);
            mPreferences.setKeepScreenOn(false);
        } else {
            mTerminalView.setKeepScreenOn(true);
            mPreferences.setKeepScreenOn(true);
        }
    }



    /**
     * For processes to access primary external storage (/sdcard, /storage/emulated/0, ~/storage/shared),
     * termux needs to be granted legacy WRITE_EXTERNAL_STORAGE or MANAGE_EXTERNAL_STORAGE permissions
     * if targeting targetSdkVersion 30 (android 11) and running on sdk 30 (android 11) and higher.
     */
    public void requestStoragePermission(boolean isPermissionCallback) {
        new Thread() {
            @Override
            public void run() {
                // Do not ask for permission again
                int requestCode = isPermissionCallback ? -1 : PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION;

                // If permission is granted, then also setup storage symlinks.
                if(PermissionUtils.checkAndRequestLegacyOrManageExternalStoragePermission(
                    TermuxActivity.this, requestCode, !isPermissionCallback)) {
                    if (isPermissionCallback)
                        Logger.logInfoAndShowToast(TermuxActivity.this, LOG_TAG,
                            getString(com.termux.shared.R.string.msg_storage_permission_granted_on_request));

                    TermuxInstaller.setupStorageSymlinks(TermuxActivity.this);
                } else {
                    if (isPermissionCallback)
                        Logger.logInfoAndShowToast(TermuxActivity.this, LOG_TAG,
                            getString(com.termux.shared.R.string.msg_storage_permission_not_granted_on_request));
                }
            }
        }.start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Logger.logVerbose(LOG_TAG, "onActivityResult: requestCode: " + requestCode + ", resultCode: "  + resultCode + ", data: "  + IntentUtils.getIntentString(data));
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) {
            requestStoragePermission(true);
        } else if (requestCode == CnSheets.REQUEST_IMPORT_PACKAGES_FILE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                CnSheets.handleImportFileResult(this, data.getData());
            }
        } else if (requestCode == CnSheets.REQUEST_EXPORT_PACKAGES_FILE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                CnSheets.handleExportFileResult(this, data.getData());
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        Logger.logVerbose(LOG_TAG, "onRequestPermissionsResult: requestCode: " + requestCode + ", permissions: "  + Arrays.toString(permissions) + ", grantResults: "  + Arrays.toString(grantResults));
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) {
            requestStoragePermission(true);
        }
    }



    public int getNavBarHeight() {
        return mNavBarHeight;
    }

    public TermuxActivityRootView getTermuxActivityRootView() {
        return mTermuxActivityRootView;
    }

    public View getTermuxActivityBottomSpaceView() {
        return mTermuxActivityBottomSpaceView;
    }

    public ExtraKeysView getExtraKeysView() {
        return mExtraKeysView;
    }

    public TermuxTerminalExtraKeys getTermuxTerminalExtraKeys() {
        return mTermuxTerminalExtraKeys;
    }

    public void setExtraKeysView(ExtraKeysView extraKeysView) {
        mExtraKeysView = extraKeysView;
        applyCnExtraKeysColors();
    }

    public DrawerLayout getDrawer() {
        return (DrawerLayout) findViewById(R.id.drawer_layout);
    }


    public ViewPager getTerminalToolbarViewPager() {
        return (ViewPager) findViewById(R.id.terminal_toolbar_view_pager);
    }

    public float getTerminalToolbarDefaultHeight() {
        return mTerminalToolbarDefaultHeight;
    }

    public boolean isTerminalViewSelected() {
        return getTerminalToolbarViewPager().getCurrentItem() == 0;
    }

    public boolean isTerminalToolbarTextInputViewSelected() {
        return getTerminalToolbarViewPager().getCurrentItem() == 1;
    }


    public void termuxSessionListNotifyUpdated() {
        if (mTermuxSessionListViewController != null)
            mTermuxSessionListViewController.notifyDataSetChanged();
        updateCnDrawerHeader();
    }

    /** 中文优化版: 更新侧栏会话数量。 */
    private void updateCnDrawerHeader() {
        TextView count = findViewById(R.id.cn_drawer_count);
        if (count == null) return;
        int n = (mTermuxService == null) ? 0 : mTermuxService.getTermuxSessionsSize();
        count.setText(getString(R.string.cn_drawer_count, n));
    }

    private static boolean cnIsLightColor(int color) {
        double lum = (0.299 * android.graphics.Color.red(color)
            + 0.587 * android.graphics.Color.green(color)
            + 0.114 * android.graphics.Color.blue(color)) / 255.0;
        return lum > 0.55;
    }

    private GradientDrawable cnCircleBg(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        if (stroke != 0) g.setStroke(Math.max(1, cnDp(1)), stroke);
        return g;
    }

    /** 中文优化版: 侧栏（多会话页）自绘主题配色。 */
    private void applyCnDrawerTheme() {
        View drawer = findViewById(R.id.left_drawer);
        if (drawer == null) return;
        CnTheme.Theme t = CnTheme.get(this);
        int top = (t.sheetMid & 0x00FFFFFF) | 0xFF000000;
        int bottom = (t.topBar & 0x00FFFFFF) | 0xFF000000;
        GradientDrawable bg = new GradientDrawable(
            t.hasGradient() ? GradientDrawable.Orientation.TR_BL : GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{top, bottom});
        drawer.setBackground(bg);

        View divider = findViewById(R.id.cn_drawer_divider);
        if (divider != null) divider.setBackgroundColor(0x1FFFFFFF);

        View closeButton = findViewById(R.id.cn_drawer_close);
        if (closeButton != null) {
            closeButton.setBackground(null);
            if (closeButton instanceof TextView)
                ((TextView) closeButton).setTextColor(0xFF9FB2CE);
        }

        View keyboardButton = findViewById(R.id.toggle_keyboard_button);
        if (keyboardButton != null) {
            GradientDrawable kb = new GradientDrawable();
            kb.setCornerRadius(cnDp(12));
            kb.setColor(0x1FFFFFFF);
            kb.setStroke(Math.max(1, cnDp(1)), 0x33FFFFFF);
            keyboardButton.setBackground(kb);
            if (keyboardButton instanceof TextView)
                ((TextView) keyboardButton).setTextColor(0xFFEAF1FF);
        }

        View newSessionButton = findViewById(R.id.new_session_button);
        if (newSessionButton != null) {
            GradientDrawable ns = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{t.accent, t.dot});
            ns.setCornerRadius(cnDp(12));
            newSessionButton.setBackground(ns);
            if (newSessionButton instanceof TextView)
                ((TextView) newSessionButton).setTextColor(cnIsLightColor(t.accent) ? 0xFF101622 : 0xFFFFFFFF);
        }

        if (mTermuxSessionListViewController != null)
            mTermuxSessionListViewController.notifyDataSetChanged();
        updateCnDrawerHeader();
    }

    public boolean isVisible() {
        return mIsVisible;
    }

    public boolean isOnResumeAfterOnCreate() {
        return mIsOnResumeAfterOnCreate;
    }

    public boolean isActivityRecreated() {
        return mIsActivityRecreated;
    }



    public TermuxService getTermuxService() {
        return mTermuxService;
    }

    public TerminalView getTerminalView() {
        return mTerminalView;
    }

    public TermuxTerminalViewClient getTermuxTerminalViewClient() {
        return mTermuxTerminalViewClient;
    }

    public TermuxTerminalSessionActivityClient getTermuxTerminalSessionClient() {
        return mTermuxTerminalSessionActivityClient;
    }

    @Nullable
    public TerminalSession getCurrentSession() {
        if (mTerminalView != null)
            return mTerminalView.getCurrentSession();
        else
            return null;
    }

    public TermuxAppSharedPreferences getPreferences() {
        return mPreferences;
    }

    public TermuxAppSharedProperties getProperties() {
        return mProperties;
    }




    public static void updateTermuxActivityStyling(Context context, boolean recreateActivity) {
        // Make sure that terminal styling is always applied.
        Intent stylingIntent = new Intent(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        stylingIntent.putExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, recreateActivity);
        context.sendBroadcast(stylingIntent);
    }

    private void registerTermuxActivityBroadcastReceiver() {
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH);
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);

        registerReceiver(mTermuxActivityBroadcastReceiver, intentFilter);
    }

    private void unregisterTermuxActivityBroadcastReceiver() {
        unregisterReceiver(mTermuxActivityBroadcastReceiver);
    }

    private void fixTermuxActivityBroadcastReceiverIntent(Intent intent) {
        if (intent == null) return;

        String extraReloadStyle = intent.getStringExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE);
        if ("storage".equals(extraReloadStyle)) {
            intent.removeExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE);
            intent.setAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);
        }
    }

    class TermuxActivityBroadcastReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;

            if (mIsVisible) {
                fixTermuxActivityBroadcastReceiverIntent(intent);

                switch (intent.getAction()) {
                    case TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH:
                        Logger.logDebug(LOG_TAG, "Received intent to notify app crash");
                        TermuxCrashUtils.notifyAppCrashFromCrashLogFile(context, LOG_TAG);
                        return;
                    case TERMUX_ACTIVITY.ACTION_RELOAD_STYLE:
                        Logger.logDebug(LOG_TAG, "Received intent to reload styling");
                        reloadActivityStyling(intent.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, true));
                        return;
                    case TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS:
                        Logger.logDebug(LOG_TAG, "Received intent to request storage permissions");
                        requestStoragePermission(false);
                        return;
                    default:
                }
            }
        }
    }

    private void reloadActivityStyling(boolean recreateActivity) {
        if (mProperties != null) {
            reloadProperties();

            if (mExtraKeysView != null) {
                mExtraKeysView.setButtonTextAllCaps(mProperties.shouldExtraKeysTextBeAllCaps());
                mExtraKeysView.reload(mTermuxTerminalExtraKeys.getExtraKeysInfo(), mTerminalToolbarDefaultHeight);
            }

            // Update NightMode.APP_NIGHT_MODE
            TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());
        }

        setMargins();
        setTerminalToolbarHeight();

        FileReceiverActivity.updateFileReceiverActivityComponentsState(this);

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onReloadActivityStyling();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onReloadActivityStyling();

        // To change the activity and drawer theme, activity needs to be recreated.
        // It will destroy the activity, including all stored variables and views, and onCreate()
        // will be called again. Extra keys input text, terminal sessions and transcripts will be preserved.
        if (recreateActivity) {
            Logger.logDebug(LOG_TAG, "Recreating activity");
            TermuxActivity.this.recreate();
        }
    }



    public static void startTermuxActivity(@NonNull final Context context) {
        ActivityUtils.startActivity(context, newInstance(context));
    }

    public static Intent newInstance(@NonNull final Context context) {
        Intent intent = new Intent(context, TermuxActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

}
