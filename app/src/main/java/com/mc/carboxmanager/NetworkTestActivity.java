package com.mc.carboxmanager;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.mc.carboxmanager.net.NetworkUtils;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NetworkTestActivity extends AppCompatActivity {

    private TextView tvResult;
    private Button btnTest;
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        executor = Executors.newSingleThreadExecutor();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.bg));

        TextView title = new TextView(this);
        title.setText("网络测试");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(ContextCompat.getColor(this, R.color.text));

        TextView note = new TextView(this);
        note.setText("车机没网时，先开热点或连接 WiFi。测试 Ping 223.5.5.5 和 HTTPS 百度。");
        note.setTextSize(12);
        note.setTextColor(ContextCompat.getColor(this, R.color.muted));
        note.setPadding(0, dp(4), 0, dp(6));

        btnTest = new Button(this);
        btnTest.setText("开始测试");
        btnTest.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                runTest();
            }
        });

        tvResult = new TextView(this);
        tvResult.setTextSize(12);
        tvResult.setTypeface(Typeface.MONOSPACE);
        tvResult.setTextIsSelectable(true);
        tvResult.setTextColor(ContextCompat.getColor(this, R.color.text));
        tvResult.setPadding(0, dp(10), 0, 0);

        root.addView(title);
        root.addView(note);
        root.addView(btnTest);
        root.addView(tvResult);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        runTest();
    }

    private void runTest() {
        btnTest.setEnabled(false);
        tvResult.setText("测试中...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final StringBuilder sb = new StringBuilder();
                sb.append("WiFi: ").append(NetworkUtils.getWifiSsid(NetworkTestActivity.this)).append('\n');
                sb.append("本机 IP: ").append(NetworkUtils.getLocalIpv4()).append('\n');
                sb.append("网关: ").append(NetworkUtils.getGateway()).append('\n');
                List<String> dns = NetworkUtils.getDnsServers(NetworkTestActivity.this);
                sb.append("DNS: ").append(dns.isEmpty() ? "-" : TextUtils.join(", ", dns)).append('\n');
                sb.append("网络状态: ").append(NetworkUtils.isNetworkAvailable(NetworkTestActivity.this)
                        ? "已连接" : "未连接").append("\n\n");
                sb.append("Ping 223.5.5.5:\n").append(NetworkUtils.ping("223.5.5.5")).append('\n');
                sb.append("HTTP https://www.baidu.com:\n")
                        .append(NetworkUtils.httpTest("https://www.baidu.com")).append('\n');
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tvResult.setText(sb.toString());
                        btnTest.setEnabled(true);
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
