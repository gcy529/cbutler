package com.mc.carboxmanager;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.io.IOException;
import java.util.List;

/**
 * Minimal in-app QR scanner for API 15+. It uses the old Camera API because
 * camera libraries with a lower minSdk are awkward to keep AndroidX-compatible.
 */
@SuppressWarnings("deprecation")
public class QrScanActivity extends AppCompatActivity implements SurfaceHolder.Callback, Camera.PreviewCallback {

    public static final String EXTRA_RESULT = "qr_result";
    private static final int REQUEST_CAMERA = 10;

    private SurfaceView surfaceView;
    private TextView tvHint;
    private Camera camera;
    private int previewWidth;
    private int previewHeight;
    private boolean decoding;
    private boolean canOpenCamera;
    private final QRCodeReader reader = new QRCodeReader();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
        surfaceView.getHolder().addCallback(this);
        if (Build.VERSION.SDK_INT >= 23) {
            canOpenCamera = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
            if (!canOpenCamera) {
                requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA);
            }
        } else {
            canOpenCamera = true;
        }
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        surfaceView = new SurfaceView(this);
        root.addView(surfaceView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setGravity(Gravity.CENTER);
        bar.setBackgroundColor(0x99000000);
        bar.setPadding(dp(16), dp(12), dp(16), dp(12));

        tvHint = new TextView(this);
        tvHint.setText("把二维码放进画面，识别后自动激活");
        tvHint.setTextColor(Color.WHITE);
        tvHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvHint.setGravity(Gravity.CENTER);
        bar.addView(tvHint);

        Button cancel = new Button(this);
        cancel.setText("取消");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(cancel);

        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        root.addView(bar, barParams);
        return root;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                canOpenCamera = true;
                openCamera();
            } else {
                Toast.makeText(this, "没有相机权限，请返回手动输入", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (canOpenCamera) {
            openCamera();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (camera != null) {
            try {
                camera.startPreview();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        releaseCamera();
    }

    private void openCamera() {
        if (camera != null) {
            return;
        }
        try {
            if (Camera.getNumberOfCameras() <= 0) {
                fail("没有可用相机，请返回手动输入");
                return;
            }
            camera = Camera.open();
            Camera.Parameters params = camera.getParameters();
            List<Camera.Size> sizes = params.getSupportedPreviewSizes();
            if (sizes == null || sizes.isEmpty()) {
                fail("相机不支持预览，请手动输入");
                return;
            }
            Camera.Size best = null;
            for (Camera.Size size : sizes) {
                if (size.width >= 640 && size.height >= 480) {
                    if (best == null || size.width * size.height < best.width * best.height) {
                        best = size;
                    }
                }
            }
            if (best == null) {
                best = sizes.get(0);
            }
            previewWidth = best.width;
            previewHeight = best.height;
            params.setPreviewSize(best.width, best.height);
            List<String> focusModes = params.getSupportedFocusModes();
            if (focusModes != null && focusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(params);
            setDisplayOrientation();
            camera.setPreviewDisplay(surfaceView.getHolder());
            camera.setPreviewCallback(this);
            camera.startPreview();
        } catch (IOException e) {
            fail("相机预览失败，请手动输入");
        } catch (RuntimeException e) {
            fail("相机被占用或不可用，请手动输入");
        }
    }

    private void setDisplayOrientation() {
        try {
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(0, info);
            int rotation = getWindowManager().getDefaultDisplay().getRotation();
            int degrees = 0;
            if (rotation == android.view.Surface.ROTATION_90) {
                degrees = 90;
            } else if (rotation == android.view.Surface.ROTATION_180) {
                degrees = 180;
            } else if (rotation == android.view.Surface.ROTATION_270) {
                degrees = 270;
            }
            camera.setDisplayOrientation((info.orientation - degrees + 360) % 360);
        } catch (Exception ignored) {
        }
    }

    private void fail(String message) {
        releaseCamera();
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }

    @Override
    public void onPreviewFrame(byte[] data, Camera source) {
        if (decoding || data == null || previewWidth <= 0 || previewHeight <= 0) {
            return;
        }
        decoding = true;
        try {
            PlanarYUVLuminanceSource yuv = new PlanarYUVLuminanceSource(
                    data, previewWidth, previewHeight, 0, 0, previewWidth, previewHeight, false);
            Result result = reader.decode(new BinaryBitmap(new HybridBinarizer(yuv)));
            if (result != null && result.getText() != null) {
                final String text = result.getText();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Intent out = new Intent();
                        out.putExtra(EXTRA_RESULT, text);
                        setResult(RESULT_OK, out);
                        finish();
                    }
                });
            }
        } catch (ReaderException ignored) {
        } catch (RuntimeException ignored) {
        } finally {
            decoding = false;
        }
    }

    private void releaseCamera() {
        if (camera != null) {
            try {
                camera.setPreviewCallback(null);
                camera.stopPreview();
            } catch (Exception ignored) {
            }
            try {
                camera.release();
            } catch (Exception ignored) {
            }
            camera = null;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        releaseCamera();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (canOpenCamera && surfaceView.getHolder().getSurface() != null) {
            openCamera();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseCamera();
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }
}
