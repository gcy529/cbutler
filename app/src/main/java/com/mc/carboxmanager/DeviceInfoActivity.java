package com.mc.carboxmanager;

import android.app.ActivityManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.mc.carboxmanager.apps.LocalAdb;
import com.mc.carboxmanager.net.NetworkUtils;
import com.mc.carboxmanager.util.FileUtils;
import com.mc.carboxmanager.util.StorageUtils;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DeviceInfoActivity extends AppCompatActivity {

    private TextView textView;
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        executor = Executors.newSingleThreadExecutor();

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.bg));

        TextView title = new TextView(this);
        title.setText("设备信息");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(ContextCompat.getColor(this, R.color.text));

        textView = new TextView(this);
        textView.setTextSize(12);
        textView.setTypeface(Typeface.MONOSPACE);
        textView.setTextColor(ContextCompat.getColor(this, R.color.text));
        textView.setTextIsSelectable(true);
        textView.setPadding(0, dp(10), 0, 0);

        root.addView(title);
        root.addView(textView);
        scroll.addView(root);
        setContentView(scroll);

        final String info = buildInfo();
        textView.setText(info + "\n本地 ADB: 检测中...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final boolean adb = LocalAdb.isAvailable();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        textView.setText(info + "\n本地 ADB: " + (adb ? "可用" : "不可用"));
                    }
                });
            }
        });
    }

    private String buildInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("厂商: ").append(Build.MANUFACTURER).append('\n');
        sb.append("型号: ").append(Build.MODEL).append('\n');
        sb.append("品牌: ").append(Build.BRAND).append('\n');
        sb.append("设备: ").append(Build.DEVICE).append('\n');
        sb.append("产品: ").append(Build.PRODUCT).append('\n');
        sb.append("硬件: ").append(Build.HARDWARE).append('\n');
        sb.append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("版本: ").append(Build.DISPLAY).append('\n');
        sb.append("指纹: ").append(Build.FINGERPRINT).append('\n');
        if (Build.VERSION.SDK_INT >= 23) {
            sb.append("安全补丁: ").append(Build.VERSION.SECURITY_PATCH).append('\n');
        }
        String[] abis;
        if (Build.VERSION.SDK_INT >= 21) {
            abis = Build.SUPPORTED_ABIS;
        } else {
            abis = new String[]{Build.CPU_ABI, Build.CPU_ABI2};
        }
        sb.append("ABI: ").append(TextUtils.join(", ", abis)).append('\n');
        sb.append("CPU 核心: ").append(Runtime.getRuntime().availableProcessors()).append('\n');

        StorageUtils.Info data = StorageUtils.data();
        StorageUtils.Info ext = StorageUtils.external();
        sb.append("\n存储\n");
        sb.append("  内部: ").append(FileUtils.humanSize(data.used())).append(" / ")
                .append(FileUtils.humanSize(data.total)).append("（").append(data.percent()).append("%）\n");
        sb.append("  外部: ").append(FileUtils.humanSize(ext.used())).append(" / ")
                .append(FileUtils.humanSize(ext.total)).append("（").append(ext.percent()).append("%）\n");

        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            sb.append("\n内存\n");
            sb.append("  可用: ").append(FileUtils.humanSize(mi.availMem)).append('\n');
            if (Build.VERSION.SDK_INT >= 16) {
                sb.append("  总计: ").append(FileUtils.humanSize(mi.totalMem)).append('\n');
            } else {
                sb.append("  总计: -\n");
            }
            sb.append("  memoryClass: ").append(am.getMemoryClass()).append(" MB\n");
        } catch (Exception ignored) {
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        sb.append("\n屏幕\n");
        sb.append("  分辨率: ").append(dm.widthPixels).append(" x ").append(dm.heightPixels).append('\n');
        sb.append("  密度: ").append(dm.densityDpi).append(" dpi\n");

        sb.append("\n网络\n");
        sb.append("  WiFi: ").append(NetworkUtils.getWifiSsid(this)).append('\n');
        sb.append("  本机 IP: ").append(NetworkUtils.getLocalIpv4()).append('\n');
        sb.append("  网关: ").append(NetworkUtils.getGateway()).append('\n');
        List<String> dns = NetworkUtils.getDnsServers(this);
        sb.append("  DNS: ").append(dns.isEmpty() ? "-" : TextUtils.join(", ", dns)).append('\n');
        sb.append("  网络状态: ").append(NetworkUtils.isNetworkAvailable(this) ? "已连接" : "未连接").append('\n');

        long uptime = SystemClock.elapsedRealtime() / 1000L;
        sb.append("\n运行时间: ").append(uptime / 86400).append(" 天 ")
                .append((uptime % 86400) / 3600).append(" 小时 ")
                .append((uptime % 3600) / 60).append(" 分\n");
        return sb.toString();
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
