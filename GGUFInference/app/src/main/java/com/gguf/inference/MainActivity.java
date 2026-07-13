package com.gguf.inference;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.method.ScrollingMovementMethod;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private EditText etModelPath;
    private Button btnBrowse;
    private RadioButton radioCpu;
    private RadioButton radioGpu;
    private Button btnLoad;
    private EditText etInput;
    private Button btnGenerate;
    private TextView tvOutput;
    private TextView tvStatus;

    private boolean modelLoaded = false;
    private long nativePtr = 0;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etModelPath = findViewById(R.id.et_model_path);
        btnBrowse = findViewById(R.id.btn_browse);
        radioCpu = findViewById(R.id.radio_cpu);
        radioGpu = findViewById(R.id.radio_gpu);
        btnLoad = findViewById(R.id.btn_load);
        etInput = findViewById(R.id.et_input);
        btnGenerate = findViewById(R.id.btn_generate);
        tvOutput = findViewById(R.id.tv_output);
        tvStatus = findViewById(R.id.tv_status);

        tvOutput.setMovementMethod(new ScrollingMovementMethod());

        btnBrowse.setOnClickListener(v -> browseFile());
        btnLoad.setOnClickListener(v -> loadModel());
        btnGenerate.setOnClickListener(v -> generateText());

        requestStoragePermission();
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        }
    }

    private void browseFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, 200);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 200 && resultCode == Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                etModelPath.setText(uri.toString());
            }
        }
    }

    private void loadModel() {
        String path = etModelPath.getText().toString().trim();
        if (path.isEmpty()) {
            Toast.makeText(this, "请输入模型路径", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean useGpu = radioGpu.isChecked();
        tvStatus.setText("正在加载模型...");
        btnLoad.setEnabled(false);
        btnGenerate.setEnabled(false);

        executor.execute(() -> {
            try {
                nativePtr = NativeLib.loadModel(path, useGpu);
                handler.post(() -> {
                    modelLoaded = true;
                    tvStatus.setText("模型加载成功!");
                    btnLoad.setText("已加载");
                    btnGenerate.setEnabled(true);
                });
            } catch (Exception e) {
                handler.post(() -> {
                    tvStatus.setText("加载失败: " + e.getMessage());
                    btnLoad.setEnabled(true);
                });
            }
        });
    }

    private void generateText() {
        if (!modelLoaded) {
            Toast.makeText(this, "请先加载模型", Toast.LENGTH_SHORT).show();
            return;
        }
        String prompt = etInput.getText().toString().trim();
        if (prompt.isEmpty()) {
            Toast.makeText(this, "请输入提示词", Toast.LENGTH_SHORT).show();
            return;
        }
        tvOutput.setText("");
        tvStatus.setText("推理中...");
        btnGenerate.setEnabled(false);

        executor.execute(() -> {
            try {
                String result = NativeLib.generate(nativePtr, prompt);
                handler.post(() -> {
                    tvOutput.setText(result);
                    tvStatus.setText("推理完成");
                    btnGenerate.setEnabled(true);
                });
            } catch (Exception e) {
                handler.post(() -> {
                    tvStatus.setText("推理失败: " + e.getMessage());
                    btnGenerate.setEnabled(true);
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (nativePtr != 0L) {
            NativeLib.freeModel(nativePtr);
        }
        executor.shutdown();
    }
}