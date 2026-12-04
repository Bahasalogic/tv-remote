package com.irul.tvremote.phone;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String PREF_KEY = "tv_prefs";
    private static final String PREF_IP  = "tv_ip";

    private EditText   etIpAddress;
    private TextView   tvStatus;
    private View       statusDot;
    private String     tvIp = "";
    private boolean    connected = false;
    private Handler    mainHandler;
    private Vibrator   vibrator;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mainHandler = new Handler(Looper.getMainLooper());
        vibrator    = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        prefs       = getSharedPreferences(PREF_KEY, MODE_PRIVATE);

        initViews();
        loadSavedIp();
    }

    private void initViews() {
        etIpAddress = findViewById(R.id.etIpAddress);
        tvStatus    = findViewById(R.id.tvStatus);
        statusDot   = findViewById(R.id.statusDot);

        // ── Tombol koneksi ──
        findViewById(R.id.btnConnect).setOnClickListener(v -> connect());
        findViewById(R.id.btnDiscover).setOnClickListener(v -> discoverTv());

        // ── Power & utility ──
        setKey(R.id.btnPower,  KeyEvent.KEYCODE_POWER);
        setKey(R.id.btnMute,   KeyEvent.KEYCODE_VOLUME_MUTE);
        setKey(R.id.btnSleep,  KeyEvent.KEYCODE_SLEEP);

        // ── Navigasi ──
        setKey(R.id.btnUp,     KeyEvent.KEYCODE_DPAD_UP);
        setKey(R.id.btnDown,   KeyEvent.KEYCODE_DPAD_DOWN);
        setKey(R.id.btnLeft,   KeyEvent.KEYCODE_DPAD_LEFT);
        setKey(R.id.btnRight,  KeyEvent.KEYCODE_DPAD_RIGHT);
        setKey(R.id.btnOk,     KeyEvent.KEYCODE_DPAD_CENTER);
        setKey(R.id.btnBack,   KeyEvent.KEYCODE_BACK);
        setKey(R.id.btnHome,   KeyEvent.KEYCODE_HOME);
        setKey(R.id.btnMenu,   KeyEvent.KEYCODE_MENU);

        // ── Volume ──
        setKey(R.id.btnVolUp,  KeyEvent.KEYCODE_VOLUME_UP);
        setKey(R.id.btnVolDown,KeyEvent.KEYCODE_VOLUME_DOWN);

        // ── Channel ──
        setKey(R.id.btnChUp,   KeyEvent.KEYCODE_CHANNEL_UP);
        setKey(R.id.btnChDown, KeyEvent.KEYCODE_CHANNEL_DOWN);

        // ── Apps ──
        setLaunch(R.id.btnYoutube, "com.google.android.youtube.tv");
        setLaunch(R.id.btnNetflix, "com.netflix.ninja");
        setLaunch(R.id.btnSpotify, "com.spotify.tv.android");
        setLaunch(R.id.btnSettings,"com.android.tv.settings");

        // ── Input teks ──
        findViewById(R.id.btnSendText).setOnClickListener(v -> sendText());
    }

    // ── CONNECT ──────────────────────────────────────────────────────────────
    private void connect() {
        String ip = etIpAddress.getText().toString().trim();
        if (ip.isEmpty()) { toast("Masukkan IP TV"); return; }

        tvIp = ip;
        setStatus("Menghubungkan...", "#f59e0b", false);

        TvConnection.ping(ip, new TvConnection.Callback() {
            @Override public void onSuccess(String response) {
                mainHandler.post(() -> {
                    connected = true;
                    prefs.edit().putString(PREF_IP, ip).apply();
                    setStatus("Terhubung ke " + ip, "#22c55e", true);
                    toast("✅ Berhasil terhubung!");
                });
            }
            @Override public void onError(String error) {
                mainHandler.post(() -> {
                    connected = false;
                    setStatus("Gagal konek — cek IP & server TV", "#ef4444", false);
                    toast("❌ Tidak bisa terhubung");
                });
            }
        });
    }

    // ── DISCOVERY ────────────────────────────────────────────────────────────
    private void discoverTv() {
        setStatus("Mencari TV di jaringan...", "#f59e0b", false);
        toast("Mencari TV...");

        TvConnection.discover(new TvConnection.DiscoveryCallback() {
            @Override public void onFound(List<TvConnection.TvDevice> devices) {
                mainHandler.post(() -> {
                    if (devices.isEmpty()) {
                        setStatus("TV tidak ditemukan", "#ef4444", false);
                        toast("TV tidak ditemukan. Pastikan server TV aktif.");
                        return;
                    }
                    if (devices.size() == 1) {
                        // Langsung konek jika hanya satu TV
                        etIpAddress.setText(devices.get(0).ip);
                        connect();
                    } else {
                        // Tampilkan pilihan jika lebih dari satu
                        String[] items = new String[devices.size()];
                        for (int i = 0; i < devices.size(); i++) {
                            items[i] = devices.get(i).toString();
                        }
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Pilih TV")
                                .setItems(items, (dialog, which) -> {
                                    etIpAddress.setText(devices.get(which).ip);
                                    connect();
                                })
                                .show();
                    }
                });
            }
            @Override public void onError(String error) {
                mainHandler.post(() -> {
                    setStatus("Error discovery: " + error, "#ef4444", false);
                });
            }
        });
    }

    // ── SEND KEY ─────────────────────────────────────────────────────────────
    private void setKey(int btnId, int keyCode) {
        View btn = findViewById(btnId);
        if (btn == null) return;
        btn.setOnClickListener(v -> {
            if (!checkConnected()) return;
            vibrate();
            TvConnection.sendKey(tvIp, keyCode, new TvConnection.Callback() {
                @Override public void onSuccess(String r) {}
                @Override public void onError(String e) {
                    mainHandler.post(() -> toast("Gagal: " + e));
                }
            });
        });
    }

    // ── LAUNCH APP ───────────────────────────────────────────────────────────
    private void setLaunch(int btnId, String pkg) {
        View btn = findViewById(btnId);
        if (btn == null) return;
        btn.setOnClickListener(v -> {
            if (!checkConnected()) return;
            vibrate();
            TvConnection.launchApp(tvIp, pkg, new TvConnection.Callback() {
                @Override public void onSuccess(String r) {
                    mainHandler.post(() -> toast("Membuka aplikasi..."));
                }
                @Override public void onError(String e) {
                    mainHandler.post(() -> toast("Gagal buka app"));
                }
            });
        });
    }

    // ── SEND TEXT ────────────────────────────────────────────────────────────
    private void sendText() {
        if (!checkConnected()) return;
        EditText et = findViewById(R.id.etTextInput);
        String text = et.getText().toString().trim();
        if (text.isEmpty()) return;
        vibrate();
        TvConnection.sendText(tvIp, text, new TvConnection.Callback() {
            @Override public void onSuccess(String r) {
                mainHandler.post(() -> {
                    et.setText("");
                    toast("Teks terkirim!");
                });
            }
            @Override public void onError(String e) {
                mainHandler.post(() -> toast("Gagal kirim teks"));
            }
        });
    }

    // ── HELPERS ──────────────────────────────────────────────────────────────
    private boolean checkConnected() {
        if (!connected) { toast("Hubungkan ke TV dulu"); return false; }
        return true;
    }

    private void setStatus(String msg, String colorHex, boolean isConnected) {
        tvStatus.setText(msg);
        statusDot.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(
                android.graphics.Color.parseColor(colorHex)));
    }

    private void vibrate() {
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(30,
                    VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void loadSavedIp() {
        String savedIp = prefs.getString(PREF_IP, "");
        if (!savedIp.isEmpty()) {
            etIpAddress.setText(savedIp);
        }
    }
}
