package dev.livetap.helper;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.livetap.helper.Ui.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.IntConsumer;

public final class MainActivity extends Activity {
    private Ui ui;
    private TextView status, hint, action, disable, help;
    private final Runnable refresh = this::refreshStatus;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new Ui(this);
        TapOptions options = new TapOptions(this);
        ScrollView scroll = new ScrollView(this);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            scroll.setOnApplyWindowInsetsListener((v, windowInsets) -> {
                Insets safe = windowInsets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return windowInsets;
            });
        }
        LinearLayout body = ui.box(LinearLayout.VERTICAL);
        int gutter = Math.max(ui.dp(18),
                (getResources().getDisplayMetrics().widthPixels - ui.dp(550)) / 2);
        body.setPadding(gutter, ui.dp(24), gutter, ui.dp(28));
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);
        setContentView(scroll);

        LinearLayout header = ui.box(LinearLayout.HORIZONTAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_heart);
        header.addView(icon, ui.dp(46), ui.dp(46));
        LinearLayout title = ui.box(LinearLayout.VERTICAL);
        title.setPadding(ui.dp(12), 0, 0, 0);
        add(title, ui.text("轻点助手", 23, INK, true), 0);
        add(title, ui.text("小红书直播连点", 13, SOFT, false), 3);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        status = ui.text("", 12, INK, true);
        status.setPadding(ui.dp(11), ui.dp(7), ui.dp(11), ui.dp(7));
        header.addView(status);
        add(body, header, 0);

        LinearLayout start = card(body, 20);
        hint = ui.text("", 14, INK, false);
        hint.setLineSpacing(ui.dp(5), 1);
        add(start, hint, 0);
        action = ui.button("", 16, WHITE, ACCENT, 15);
        action.setMinHeight(ui.dp(52));
        action.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        action.setOnClickListener(v -> openTargetOrSettings());
        add(start, action, 15);

        LinearLayout settings = card(body, 14);
        add(settings, ui.text("点击间隔", 16, INK, true), 0);
        add(settings, choices(TapOptions.paceLabels(), options.paceIndex(), options::savePace), 10);
        add(settings, ui.text("0.05 秒为测试档，实际速度取决于设备。", 12, SOFT, false), 8);
        add(settings, ui.text("持续时间", 16, INK, true), 20);
        add(settings, choices(new String[]{"手动停", "1 分钟", "5 分钟", "15 分钟"},
                options.limitIndex(), options::saveLimit), 10);

        LinearLayout guide = card(body, 14);
        add(guide, ui.text("进入直播间后", 16, INK, true), 0);
        instruction(guide, "1", "把靶心拖到轻触能点赞的画面空白处。");
        instruction(guide, "2", "点「试点」确认位置，再点「开始」。");
        instruction(guide, "3", "点「暂停」停止，点 × 收起悬浮条。");
        TextView warning = ui.text("工具无法识别直播是否结束。请避开礼物和购买按钮，换页面前先暂停。", 13, SOFT, false);
        warning.setLineSpacing(ui.dp(3), 1);
        add(guide, warning, 14);

        help = ui.button("找不到服务或提示设置受限？", 14, SOFT, 0, 12);
        help.setMinHeight(ui.dp(48));
        help.setOnClickListener(v -> showHelp());
        add(body, help, 8);
        disable = ui.button("关闭无障碍服务", 14, SOFT, 0, 12);
        disable.setMinHeight(ui.dp(48));
        disable.setOnClickListener(v -> {
            TapService service = TapService.connected();
            if (service != null) service.turnOff();
            refreshStatus();
            action.postDelayed(refresh, 500);
        });
        add(body, disable, 8);
    }

    private void instruction(LinearLayout parent, String step, String label) {
        LinearLayout row = ui.box(LinearLayout.HORIZONTAL);
        TextView number = ui.text(step, 13, ACCENT, true);
        number.setBackground(ui.round(BLUSH, 12));
        number.setGravity(Gravity.CENTER);
        row.addView(number, ui.dp(24), ui.dp(24));
        TextView line = ui.text(label, 14, INK, false);
        line.setPadding(ui.dp(10), 0, 0, 0);
        row.addView(line);
        add(parent, row, 12);
    }

    private LinearLayout card(LinearLayout body, int topMargin) {
        LinearLayout card = ui.box(LinearLayout.VERTICAL);
        card.setBackground(ui.round(WHITE, 21));
        int pad = ui.dp(18);
        card.setPadding(pad, pad, pad, pad);
        add(body, card, topMargin);
        return card;
    }

    private void add(LinearLayout parent, View child, int marginTop) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        p.topMargin = ui.dp(marginTop);
        parent.addView(child, p);
    }

    private View choices(String[] labels, int initial, IntConsumer save) {
        LinearLayout row = ui.box(LinearLayout.HORIZONTAL);
        row.setBackground(ui.round(GREY, 14));
        int pad = ui.dp(4);
        row.setPadding(pad, pad, pad, pad);
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            TextView choice = ui.button(labels[i], 14, INK, GREY, 11);
            choice.setMinHeight(ui.dp(42));
            choice.setOnClickListener(v -> {
                save.accept(index);
                select(row, index);
            });
            row.addView(choice, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        }
        select(row, initial);
        return row;
    }

    private void select(LinearLayout row, int selected) {
        for (int i = 0; i < row.getChildCount(); i++) {
            TextView option = (TextView) row.getChildAt(i);
            boolean on = i == selected;
            option.setSelected(on);
            option.setTextColor(on ? ACCENT : SOFT);
            ui.buttonColor(option, on ? WHITE : GREY, 11);
            option.setElevation(on ? ui.dp(1) : 0);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
        action.postDelayed(refresh, 700);
    }

    @Override protected void onPause() {
        action.removeCallbacks(refresh);
        super.onPause();
    }

    private void refreshStatus() {
        boolean ready = TapService.connected() != null;
        status.setText(ready ? "服务已开启" : "服务未开启");
        status.setTextColor(ready ? 0xff107353 : SOFT);
        status.setBackground(ui.round(ready ? 0xffdcf5ec : 0xffeae9ef, 16));
        hint.setText(ready
                ? "只在小红书前台显示悬浮条。切换应用、锁屏或旋转屏幕会暂停，返回后需手动开始。"
                : "在系统无障碍设置中开启「轻点助手」，再返回这里。服务用窗口信息判断前台应用，并在你指定的位置模拟轻触。无需联网。");
        action.setText(ready ? "打开小红书并显示悬浮条" : "前往无障碍设置");
        disable.setVisibility(ready ? View.VISIBLE : View.GONE);
        help.setVisibility(ready ? View.GONE : View.VISIBLE);
    }

    private void openTargetOrSettings() {
        TapService service = TapService.connected();
        if (service == null) {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (ActivityNotFoundException e) {
                showHelp();
            }
            return;
        }
        Intent target = getPackageManager().getLaunchIntentForPackage(TapOptions.TARGET);
        if (target == null) {
            Toast.makeText(this, "请先在当前用户下安装小红书安卓版", Toast.LENGTH_LONG).show();
            return;
        }
        service.arm();
        try {
            startActivity(target);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "请手动切换到小红书", Toast.LENGTH_LONG).show();
        }
    }

    private void showHelp() {
        new AlertDialog.Builder(this)
                .setTitle("开启轻点助手")
                .setMessage("在系统设置里搜索「无障碍」，在「已安装的服务」或「已下载的应用」里找「轻点助手」。\n\n无障碍权限可读取屏幕信息并代你操作，请仅在信任安装包时授权。若系统提示受限，可在应用信息页右上角菜单查看「允许受限设置」。部分机型的选项会不同。")
                .setPositiveButton("知道了", null)
                .setNeutralButton("应用信息", (d, i) -> {
                    Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                    if (info.resolveActivity(getPackageManager()) != null) startActivity(info);
                }).show();
    }
}
