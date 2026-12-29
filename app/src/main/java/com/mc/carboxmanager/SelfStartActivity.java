package com.mc.carboxmanager;

import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.mc.carboxmanager.apps.AdbHelper;
import com.mc.carboxmanager.apps.AppAdapter;
import com.mc.carboxmanager.apps.AppRepository;
import com.mc.carboxmanager.apps.LocalAdb;
import com.mc.carboxmanager.model.AppEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SelfStartActivity extends AppCompatActivity {

    private ListView listView;
    private TextView tvStatus;
    private Button btnRefresh;
    private AppAdapter adapter;
    private ExecutorService executor;
    private boolean adbAvailable;
    private boolean gkuiInstalled;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        executor = Executors.newSingleThreadExecutor();
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) {
            load();
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.bg));

        TextView title = new TextView(this);
        title.setText("自启动管理");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(ContextCompat.getColor(this, R.color.text));

        TextView note = new TextView(this);
        note.setText("列出声明 BOOT_COMPLETED 的应用。禁用只关闭该应用的开机广播组件，不会停用整个应用；需要车机本地 ADB。");
        note.setTextSize(12);
        note.setTextColor(ContextCompat.getColor(this, R.color.muted));
        note.setPadding(0, dp(4), 0, dp(6));

        tvStatus = new TextView(this);
        tvStatus.setTextSize(12);
        tvStatus.setTextColor(ContextCompat.getColor(this, R.color.muted));
        tvStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AdbHelper.showDialog(SelfStartActivity.this, new Runnable() {
                    @Override
                    public void run() {
                        load();
                    }
                });
            }
        });

        btnRefresh = new Button(this);
        btnRefresh.setText(R.string.refresh);
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });

        listView = new ListView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0);
        lp.weight = 1;
        listView.setLayoutParams(lp);
        adapter = new AppAdapter(this);
        listView.setAdapter(adapter);

        listView.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                AppRepository.openAppInfo(SelfStartActivity.this, adapter.getItem(position).packageName);
            }
        });
        listView.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                showActions(adapter.getItem(position));
                return true;
            }
        });

        root.addView(title);
        root.addView(note);
        root.addView(tvStatus);
        root.addView(btnRefresh);
        root.addView(listView);
        setContentView(root);
    }

    private void load() {
        btnRefresh.setEnabled(false);
        tvStatus.setText("加载中...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> apps = new ArrayList<>(AppRepository.bootApps(SelfStartActivity.this));
                final boolean adb = LocalAdb.isConnected();
                final boolean gkui = AdbHelper.isGkuiInstalled(SelfStartActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        adbAvailable = adb;
                        gkuiInstalled = gkui;
                        adapter.setItems(apps);
                        tvStatus.setText("发现 " + apps.size() + " 个 · ADB: "
                                + (adb ? "已连接" : "未连接")
                                + " · 助手: " + (gkuiInstalled ? "已安装" : "未安装")
                                + "（点状态栏配置）");
                        btnRefresh.setEnabled(true);
                    }
                });
            }
        });
    }

    private List<String> bootComponents(final AppEntry entry) {
        List<String> comps = new ArrayList<>();
        try {
            PackageManager pm = getPackageManager();
            List<ResolveInfo> list = pm.queryBroadcastReceivers(
                    new Intent(Intent.ACTION_BOOT_COMPLETED),
                    PackageManager.GET_DISABLED_COMPONENTS);
            if (list != null) {
                for (ResolveInfo ri : list) {
                    if (ri.activityInfo != null
                            && entry.packageName.equals(ri.activityInfo.packageName)) {
                        comps.add(entry.packageName + "/" + ri.activityInfo.name);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return comps;
    }

    private void showActions(final AppEntry entry) {
        if (AppRepository.isProtectedDesktop(this, entry.packageName)) {
            new AlertDialog.Builder(this)
                    .setTitle(entry.name)
                    .setMessage("这是当前默认桌面/桌面包，禁用开机广播组件可能影响开机进桌面，只建议用应用信息查看。")
                    .setPositiveButton("应用信息", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            AppRepository.openAppInfo(SelfStartActivity.this, entry.packageName);
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        if (!adbAvailable) {
            new AlertDialog.Builder(this)
                    .setTitle(entry.name)
                    .setMessage("没有检测到可用的本地 ADB。普通应用无法关闭其他应用的自启动；可以打开系统应用信息手动处理，或先用 gkuitoolspro 开启 ADB。")
                    .setNegativeButton("关闭", null)
                    .setNeutralButton("ADB 助手", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            AdbHelper.showDialog(SelfStartActivity.this, null);
                        }
                    })
                    .setPositiveButton("应用信息", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            AppRepository.openAppInfo(SelfStartActivity.this, entry.packageName);
                        }
                    })
                    .show();
            return;
        }
        String[] items = {"应用信息", "禁用开机自启（ADB）", "启用开机自启（ADB）"};
        new AlertDialog.Builder(this)
                .setTitle(entry.name)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            AppRepository.openAppInfo(SelfStartActivity.this, entry.packageName);
                        } else if (which == 1) {
                            confirm(entry, true);
                        } else {
                            confirm(entry, false);
                        }
                    }
                })
                .show();
    }

    private void confirm(final AppEntry entry, final boolean disable) {
        final List<String> comps = bootComponents(entry);
        if (comps.isEmpty()) {
            Toast.makeText(this, "没有找到开机广播组件", Toast.LENGTH_LONG).show();
            return;
        }
        String title = disable ? "禁用开机自启" : "启用开机自启";
        String message = disable
                ? "将只禁用 " + entry.name + " 的开机广播组件（" + comps.size()
                        + " 个），不影响应用本身和其他功能，仅开机时不再自动启动。确认？"
                : "恢复 " + entry.name + " 的开机广播组件（" + comps.size() + " 个）？";
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton(disable ? "禁用" : "启用", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (disable) {
                            new AlertDialog.Builder(SelfStartActivity.this)
                                    .setTitle("再次确认")
                                    .setMessage("确认禁用 " + entry.name + " 的开机自动启动？"
                                            + "如它负责开机进桌面/导航，开机后需手动打开一次。")
                                    .setNegativeButton("取消", null)
                                    .setPositiveButton("确定禁用", new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog2, int which2) {
                                            applyComponents(entry, comps, true);
                                        }
                                    })
                                    .show();
                        } else {
                            applyComponents(entry, comps, false);
                        }
                    }
                })
                .show();
    }

    private void applyComponents(final AppEntry entry, final List<String> comps, final boolean disable) {
        tvStatus.setText("执行中...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                StringBuilder sb = new StringBuilder();
                for (String comp : comps) {
                    String out = disable
                            ? LocalAdb.disableComponent(comp)
                            : LocalAdb.enableComponent(comp);
                    sb.append(comp).append(": ").append(out.trim()).append('\n');
                }
                final String out = sb.toString();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(SelfStartActivity.this, out, Toast.LENGTH_LONG).show();
                        load();
                    }
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }
}
