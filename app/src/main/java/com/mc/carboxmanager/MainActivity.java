package com.mc.carboxmanager;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.mc.carboxmanager.apps.MemoryBooster;
import com.mc.carboxmanager.model.CleanCategory;
import com.mc.carboxmanager.storage.CleanupEngine;
import com.mc.carboxmanager.storage.StorageScanner;
import com.mc.carboxmanager.util.FileUtils;
import com.mc.carboxmanager.util.PermissionUtils;
import com.mc.carboxmanager.util.StorageUtils;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private TextView tvStorage;
    private ProgressBar pbStorage;
    private Button btnOneKey;
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        executor = Executors.newSingleThreadExecutor();
        tvStorage = (TextView) findViewById(R.id.tvStorage);
        pbStorage = (ProgressBar) findViewById(R.id.pbStorage);
        btnOneKey = (Button) findViewById(R.id.btnOneKey);

        TextView deviceHint = (TextView) findViewById(R.id.tvDeviceHint);
        deviceHint.setText(Build.MANUFACTURER + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE);

        TextView version = (TextView) findViewById(R.id.tvVersion);
        version.setText("C管家 " + BuildConfig.VERSION_NAME + " · 安全模式");

        findViewById(R.id.btnStorage).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, StorageCleanActivity.class));
            }
        });
        findViewById(R.id.btnApps).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AppManagerActivity.class));
            }
        });
        findViewById(R.id.btnSelfStart).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SelfStartActivity.class));
            }
        });
        findViewById(R.id.btnUpload).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, UploadActivity.class));
            }
        });
        findViewById(R.id.btnDevice).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, DeviceInfoActivity.class));
            }
        });
        findViewById(R.id.btnNetwork).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, NetworkTestActivity.class));
            }
        });
        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        findViewById(R.id.btnTutorial).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, TutorialActivity.class));
            }
        });

        findViewById(R.id.btnBoost).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MemoryBooster.run(MainActivity.this);
            }
        });

        btnOneKey.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                oneKeyClean();
            }
        });
        tvStorage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PermissionUtils.ensureStorage(MainActivity.this, 100);
            }
        });

        if (!PermissionUtils.hasStorage(this)) {
            PermissionUtils.ensureStorage(this, 100);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStorage();
    }

    private void updateStorage() {
        StorageUtils.Info info = StorageUtils.external();
        if (info.total <= 0) {
            info = StorageUtils.data();
        }
        if (info.total <= 0) {
            tvStorage.setText("无法读取存储信息");
            pbStorage.setProgress(0);
            return;
        }
        tvStorage.setText("已用 " + FileUtils.humanSize(info.used())
                + " / " + FileUtils.humanSize(info.total)
                + "（" + info.percent() + "%） · 可用 " + FileUtils.humanSize(info.free));
        pbStorage.setProgress(info.percent());
    }

    private void oneKeyClean() {
        if (!PermissionUtils.ensureStorage(this, 100)) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("一键清理")
                .setMessage("将清理缓存、日志、旧 APK。注意：应用的音乐/视频缓存和登录状态会被清除，需要重新登录；桌面包（com.c.launcher）的缓存会自动跳过。不会删除高德离线地图、大文件或系统文件。继续？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清理", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        doOneKeyClean();
                    }
                })
                .show();
    }

    private void doOneKeyClean() {
        btnOneKey.setEnabled(false);
        btnOneKey.setText("清理中...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                StorageScanner.scan(MainActivity.this, true, new StorageScanner.Callback() {
                    @Override
                    public void onProgress(String message) {
                    }

                    @Override
                    public void onDone(List<CleanCategory> categories) {
                        for (CleanCategory category : categories) {
                            category.selected = true;
                        }
                        final CleanupEngine.Result result = CleanupEngine.clean(MainActivity.this, categories);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnOneKey.setEnabled(true);
                                btnOneKey.setText(R.string.one_key_clean);
                                Toast.makeText(MainActivity.this,
                                        "清理完成，释放 " + FileUtils.humanSize(result.freed),
                                        Toast.LENGTH_LONG).show();
                                updateStorage();
                            }
                        });
                    }
                });
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100) {
            updateStorage();
            if (!PermissionUtils.hasStorage(this)) {
                Toast.makeText(this, "没有存储权限，部分功能不可用", Toast.LENGTH_LONG).show();
            }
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
