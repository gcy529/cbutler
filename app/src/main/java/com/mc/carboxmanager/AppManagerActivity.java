package com.mc.carboxmanager;

import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.mc.carboxmanager.apps.AdbHelper;
import com.mc.carboxmanager.apps.AppAdapter;
import com.mc.carboxmanager.apps.AppRepository;
import com.mc.carboxmanager.apps.LocalAdb;
import com.mc.carboxmanager.model.AppEntry;
import com.mc.carboxmanager.util.FileUtils;
import com.mc.carboxmanager.util.PermissionUtils;
import com.mc.carboxmanager.util.Prefs;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppManagerActivity extends AppCompatActivity {

    private EditText etSearch;
    private Button btnRefresh;
    private Button btnResidue;
    private CheckBox cbSystem;
    private TextView tvAppStatus;
    private ListView lvApps;
    private AppAdapter adapter;
    private ExecutorService executor;
    private List<AppEntry> all = new ArrayList<>();
    private boolean adbAvailable;
    private boolean gkuiInstalled;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_manager);
        executor = Executors.newSingleThreadExecutor();

        etSearch = (EditText) findViewById(R.id.etSearch);
        btnRefresh = (Button) findViewById(R.id.btnRefresh);
        btnResidue = (Button) findViewById(R.id.btnResidue);
        cbSystem = (CheckBox) findViewById(R.id.cbSystem);
        tvAppStatus = (TextView) findViewById(R.id.tvAppStatus);
        lvApps = (ListView) findViewById(R.id.lvApps);

        adapter = new AppAdapter(this);
        lvApps.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });
        cbSystem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });
        btnResidue.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                residue();
            }
        });
        tvAppStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AdbHelper.showDialog(AppManagerActivity.this, new Runnable() {
                    @Override
                    public void run() {
                        load();
                    }
                });
            }
        });
        lvApps.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                showActions(adapter.getItem(position));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) {
            load();
        }
    }

    private void load() {
        btnRefresh.setEnabled(false);
        tvAppStatus.setText("加载中...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<AppEntry> list = AppRepository.load(AppManagerActivity.this, cbSystem.isChecked());
                    final boolean adb = LocalAdb.isConnected();
                    final boolean gkui = AdbHelper.isGkuiInstalled(AppManagerActivity.this);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            all = list;
                            adbAvailable = adb;
                            gkuiInstalled = gkui;
                            filter();
                            btnRefresh.setEnabled(true);
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvAppStatus.setText("加载失败: " + e.getMessage());
                            btnRefresh.setEnabled(true);
                        }
                    });
                }
            }
        });
    }

    private void filter() {
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.US);
        List<AppEntry> filtered = new ArrayList<>();
        for (AppEntry entry : all) {
            if (q.isEmpty()
                    || entry.name.toLowerCase(Locale.US).contains(q)
                    || entry.packageName.toLowerCase(Locale.US).contains(q)) {
                filtered.add(entry);
            }
        }
        adapter.setItems(filtered);
        tvAppStatus.setText("显示 " + filtered.size() + " / 共 " + all.size()
                + " · ADB: " + (adbAvailable ? "已连接" : "未连接")
                + " · 助手: " + (gkuiInstalled ? "已安装" : "未安装")
                + "（点状态栏配置）");
    }

    private void showActions(final AppEntry entry) {
        if (AppRepository.isProtectedDesktop(this, entry.packageName)) {
            new AlertDialog.Builder(this)
                    .setTitle(entry.name + "\n" + entry.packageName)
                    .setMessage("这是当前默认桌面/桌面包。禁用或强停会导致桌面黑屏，导航、电话、蓝牙、音乐等入口全部失效，所以只保留应用信息。")
                    .setPositiveButton("打开应用信息", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            AppRepository.openAppInfo(AppManagerActivity.this, entry.packageName);
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        final List<String> labels = new ArrayList<>();
        final List<Integer> codes = new ArrayList<>();
        labels.add("应用信息");
        codes.add(0);
        labels.add("强行停止");
        codes.add(1);
        if (!entry.system) {
            labels.add("卸载");
            codes.add(2);
        }
        if (adbAvailable) {
            labels.add("禁用（ADB）");
            codes.add(3);
            labels.add("启用（ADB）");
            codes.add(4);
            labels.add("清除数据（ADB，危险）");
            codes.add(5);
        }
        new AlertDialog.Builder(this)
                .setTitle(entry.name + "\n" + entry.packageName)
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int code = codes.get(which);
                        if (code == 0) {
                            AppRepository.openAppInfo(AppManagerActivity.this, entry.packageName);
                        } else if (code == 1) {
                            UnlockGate.require(AppManagerActivity.this, "强行停止", new UnlockGate.Action() {
                                @Override
                                public void run() {
                                    confirmForceStop(entry);
                                }
                            });
                        } else if (code == 2) {
                            UnlockGate.require(AppManagerActivity.this, "卸载应用", new UnlockGate.Action() {
                                @Override
                                public void run() {
                                    AppRepository.uninstall(AppManagerActivity.this, entry.packageName);
                                }
                            });
                        } else if (code == 3) {
                            UnlockGate.require(AppManagerActivity.this, "禁用应用", new UnlockGate.Action() {
                                @Override
                                public void run() {
                                    confirmAdb(entry, true);
                                }
                            });
                        } else if (code == 4) {
                            UnlockGate.require(AppManagerActivity.this, "启用应用", new UnlockGate.Action() {
                                @Override
                                public void run() {
                                    confirmAdb(entry, false);
                                }
                            });
                        } else if (code == 5) {
                            UnlockGate.require(AppManagerActivity.this, "清除应用数据", new UnlockGate.Action() {
                                @Override
                                public void run() {
                                    confirmClear(entry);
                                }
                            });
                        }
                    }
                })
                .show();
    }

    private void confirmForceStop(final AppEntry entry) {
        new AlertDialog.Builder(this)
                .setTitle("强行停止")
                .setMessage("强停 " + entry.name
                        + " 会立即关闭它：正在运行的导航会中断，电话/蓝牙/音乐播放会停止，行车录像可能丢掉当前片段。仍要强停？")
                .setNegativeButton("取消", null)
                .setPositiveButton("仍要强停", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        AppRepository.forceStop(AppManagerActivity.this, entry.packageName);
                        Toast.makeText(AppManagerActivity.this, "已请求停止", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void confirmAdb(final AppEntry entry, final boolean disable) {
        String action = disable ? "禁用" : "启用";
        String message = disable
                ? "禁用 " + entry.name + "（" + entry.packageName
                        + "）后它会完全无法打开，受影响的通常是导航、电话、蓝牙、语音助手、输入法等随车应用，只能通过 ADB 或系统应用信息恢复。确认禁用？"
                : "重新启用 " + entry.name + "？";
        new AlertDialog.Builder(this)
                .setTitle(action + "应用")
                .setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton(action, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (!disable) {
                            doAdb(entry, false);
                            return;
                        }
                        new AlertDialog.Builder(AppManagerActivity.this)
                                .setTitle("再次确认")
                                .setMessage("禁用后应用会黑屏/无法打开，桌面和相关功能可能全部失效。确定禁用 "
                                        + entry.name + "？")
                                .setNegativeButton("取消", null)
                                .setPositiveButton("确定禁用", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog2, int which2) {
                                        doAdb(entry, true);
                                    }
                                })
                                .show();
                    }
                })
                .show();
    }

    private void doAdb(final AppEntry entry, final boolean disable) {
        tvAppStatus.setText("执行中...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final String out = disable
                        ? LocalAdb.disable(entry.packageName)
                        : LocalAdb.enable(entry.packageName);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(AppManagerActivity.this,
                                "完成: " + out, Toast.LENGTH_LONG).show();
                        load();
                    }
                });
            }
        });
    }

    private void confirmClear(final AppEntry entry) {
        new AlertDialog.Builder(this)
                .setTitle("清除数据")
                .setMessage("将删除 " + entry.name + " 的全部数据（登录、设置、缓存），不可恢复。继续？")
                .setNegativeButton("取消", null)
                .setPositiveButton("继续", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        new AlertDialog.Builder(AppManagerActivity.this)
                                .setTitle("再次确认")
                                .setMessage("真的要清除 " + entry.packageName + " 的数据吗？")
                                .setNegativeButton("取消", null)
                                .setPositiveButton("清除", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog2, int which2) {
                                        executor.execute(new Runnable() {
                                            @Override
                                            public void run() {
                                                final String out = LocalAdb.clear(entry.packageName);
                                                runOnUiThread(new Runnable() {
                                                    @Override
                                                    public void run() {
                                                        Toast.makeText(AppManagerActivity.this,
                                                                "完成: " + out, Toast.LENGTH_LONG).show();
                                                        load();
                                                    }
                                                });
                                            }
                                        });
                                    }
                                })
                                .show();
                    }
                })
                .show();
    }

    private void residue() {
        if (!PermissionUtils.ensureStorage(this, 102)) {
            return;
        }
        tvAppStatus.setText("扫描卸载残留...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final List<File> residue = AppRepository.findResidue(AppManagerActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        showResidue(residue);
                    }
                });
            }
        });
    }

    private void showResidue(final List<File> residue) {
        filter();
        if (residue.isEmpty()) {
            Toast.makeText(this, "没有发现卸载残留", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        int limit = 30;
        int i = 0;
        for (File file : residue) {
            if (i++ >= limit) {
                sb.append("... 还有 ").append(residue.size() - limit).append(" 项\n");
                break;
            }
            sb.append(file.getAbsolutePath())
                    .append("\n    ").append(FileUtils.humanSize(FileUtils.sizeOf(file))).append("\n");
        }
        new AlertDialog.Builder(this)
                .setTitle("卸载残留（" + residue.size() + "）")
                .setMessage(sb.toString())
                .setNegativeButton("关闭", null)
                .setPositiveButton("清理全部", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        deleteResidue(residue);
                    }
                })
                .show();
    }

    private void deleteResidue(final List<File> residue) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                List<File> allowed = new ArrayList<>();
                File ext = Environment.getExternalStorageDirectory();
                if (ext != null) {
                    allowed.add(ext);
                }
                List<String> whitelist = Prefs.getWhitelist(AppManagerActivity.this);
                long freed = 0;
                for (File file : residue) {
                    freed += FileUtils.delete(file, whitelist, allowed);
                }
                final long total = freed;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(AppManagerActivity.this,
                                "清理残留，释放 " + FileUtils.humanSize(total), Toast.LENGTH_LONG).show();
                        load();
                    }
                });
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 102 && PermissionUtils.hasStorage(this)) {
            residue();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
