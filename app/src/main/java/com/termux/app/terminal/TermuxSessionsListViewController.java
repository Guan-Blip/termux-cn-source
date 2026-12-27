package com.termux.app.terminal;

import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.CnTheme;
import com.termux.app.TermuxActivity;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.util.List;

/**
 * 中文优化版：自绘会话列表（多窗口）样式。
 * 卡片式行、序号徽标、当前会话高亮、运行状态、重命名与关闭按钮，配色跟随主题。
 */
public class TermuxSessionsListViewController extends ArrayAdapter<TermuxSession>
    implements AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener {

    final TermuxActivity mActivity;
    private final float mDensity;

    public TermuxSessionsListViewController(TermuxActivity activity, List<TermuxSession> sessionList) {
        super(activity, R.layout.item_terminal_sessions_list, sessionList);
        this.mActivity = activity;
        this.mDensity = activity.getResources().getDisplayMetrics().density;
    }

    private int dp(int value) {
        return Math.round(value * mDensity);
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        View itemView = convertView;
        if (itemView == null) {
            itemView = LayoutInflater.from(mActivity).inflate(R.layout.item_terminal_sessions_list, parent, false);
        }

        View row = itemView.findViewById(R.id.session_row);
        TextView indexView = itemView.findViewById(R.id.session_index);
        TextView titleView = itemView.findViewById(R.id.session_title);
        TextView subView = itemView.findViewById(R.id.session_sub);
        View renameView = itemView.findViewById(R.id.session_rename);
        View closeView = itemView.findViewById(R.id.session_close);

        TermuxSession termuxSession = getItem(position);
        TerminalSession session = termuxSession == null ? null : termuxSession.getTerminalSession();
        if (session == null) {
            titleView.setText(R.string.cn_drawer_empty_session);
            subView.setText("");
            return itemView;
        }

        final CnTheme.Theme theme = CnTheme.get(mActivity);
        final boolean selected = session == mActivity.getCurrentSession();
        final boolean running = session.isRunning();
        final int exitStatus = session.getExitStatus();

        // 序号徽标
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(selected ? theme.accent : 0x26FFFFFF);
        if (!selected) badge.setStroke(Math.max(1, dp(1)), 0x33FFFFFF);
        indexView.setBackground(badge);
        indexView.setText(String.valueOf(position + 1));
        double lum = (0.299 * android.graphics.Color.red(theme.accent)
            + 0.587 * android.graphics.Color.green(theme.accent)
            + 0.114 * android.graphics.Color.blue(theme.accent)) / 255.0;
        indexView.setTextColor(selected ? (lum > 0.55 ? 0xFF0B1220 : 0xFFFFFFFF) : 0xFFD5E0F2);

        // 行卡片背景：当前会话用主题色描边 + 淡色填充，其余用主题卡片色
        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setCornerRadius(dp(12));
        if (selected) {
            rowBg.setColor((theme.accent & 0x00FFFFFF) | 0x33000000);
            rowBg.setStroke(Math.max(1, dp(1)), theme.accent);
        } else {
            rowBg.setColor((theme.card & 0x00FFFFFF) | 0x99000000);
            rowBg.setStroke(Math.max(1, dp(1)), 0x22FFFFFF);
        }
        row.setBackground(rowBg);

        // 主标题：自定义名称优先，否则“会话 N”
        String name = session.mSessionName;
        String displayTitle = TextUtils.isEmpty(name)
            ? mActivity.getString(R.string.cn_drawer_session_default, position + 1)
            : name;
        titleView.setText(displayTitle);
        titleView.setPaintFlags(running
            ? (titleView.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG)
            : (titleView.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG));
        if (!running && exitStatus != 0) {
            titleView.setTextColor(0xFFFF8E8E);
        } else {
            titleView.setTextColor(selected ? 0xFFFFFFFF : 0xFFF0F5FF);
        }

        // 副标题：运行状态 / 终端标题
        String terminalTitle = session.getTitle();
        String subText;
        if (!running) {
            subText = mActivity.getString(R.string.cn_drawer_exited, exitStatus);
        } else if (!TextUtils.isEmpty(terminalTitle)) {
            subText = terminalTitle;
        } else {
            subText = mActivity.getString(R.string.cn_drawer_running);
        }
        subView.setText(subText);
        subView.setTextColor(selected ? 0xFFDCE8FF : 0xFF8EA0BD);

        // 行尾操作：无底色小图标，降低视觉干扰
        renameView.setBackground(null);
        closeView.setBackground(null);
        ((TextView) renameView).setTextColor(selected ? 0xFFE6EEFF : 0xFF7F94B4);
        ((TextView) closeView).setTextColor(selected ? 0xFFC9D6EC : 0xFF7F94B4);

        renameView.setOnClickListener(v -> {
            if (mActivity.getTermuxTerminalSessionClient() != null) {
                mActivity.getTermuxTerminalSessionClient().renameSession(session);
            }
        });
        closeView.setOnClickListener(v -> {
            if (session.isRunning()) {
                // 先中断前台任务再让 shell 正常退出，触发标准会话结束流程
                byte[] bytes = "\u0003exit\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                session.write(bytes, 0, bytes.length);
            } else if (mActivity.getTermuxTerminalSessionClient() != null) {
                mActivity.getTermuxTerminalSessionClient().removeFinishedSession(session);
            }
        });

        return itemView;
    }

    private GradientDrawable ovalBg(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    @Override
    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
        TermuxSession clickedSession = getItem(position);
        if (clickedSession == null) return;
        mActivity.getTermuxTerminalSessionClient().setCurrentSession(clickedSession.getTerminalSession());
        mActivity.getDrawer().closeDrawers();
    }

    @Override
    public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
        final TermuxSession selectedSession = getItem(position);
        if (selectedSession == null) return true;
        mActivity.getTermuxTerminalSessionClient().renameSession(selectedSession.getTerminalSession());
        return true;
    }
}
