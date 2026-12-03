package com.irul.tvremote.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Service yang berjalan di background TV sebagai server.
 * - UDP port 9998 : menerima broadcast "DISCOVER_TV" dari HP, balas dengan nama & IP
 * - TCP port 9999  : menerima perintah dari HP (keyevent, launch app, text input)
 */
public class RemoteServerService extends Service {

    private static final String TAG        = "TVRemoteServer";
    public  static final int    TCP_PORT   = 9999;
    public  static final int    UDP_PORT   = 9998;
    private static final String CHANNEL_ID = "tv_remote_channel";

    private Thread tcpThread;
    private Thread udpThread;
    private volatile boolean running = false;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundNotification();
        startServers();
        return START_STICKY; // restart otomatis jika dimatikan sistem
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    // ── FOREGROUND NOTIFICATION ──────────────────────────────────────────────
    private void startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "TV Remote Server", NotificationManager.IMPORTANCE_LOW);
            NotificationManager mgr =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (mgr != null) mgr.createNotificationChannel(channel);
        }

        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("TV Remote Server")
                .setContentText("Menunggu koneksi dari HP...")
                .setSmallIcon(android.R.drawable.ic_menu_share)
                .build();

        startForeground(1, notification);
    }

    // ── START SERVERS ────────────────────────────────────────────────────────
    private void startServers() {
        running = true;

        // Thread TCP — terima & eksekusi perintah
        tcpThread = new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(TCP_PORT)) {
                Log.d(TAG, "TCP server listening on port " + TCP_PORT);
                while (running) {
                    Socket client = serverSocket.accept();
                    new Thread(() -> handleClient(client)).start();
                }
            } catch (Exception e) {
                Log.e(TAG, "TCP server error: " + e.getMessage());
            }
        });
        tcpThread.setDaemon(true);
        tcpThread.start();

        // Thread UDP — discovery broadcast
        udpThread = new Thread(() -> {
            try (DatagramSocket udpSocket = new DatagramSocket(UDP_PORT)) {
                udpSocket.setBroadcast(true);
                Log.d(TAG, "UDP discovery listening on port " + UDP_PORT);
                byte[] buf = new byte[256];
                while (running) {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    udpSocket.receive(packet);
                    String msg = new String(packet.getData(), 0, packet.getLength()).trim();
                    Log.d(TAG, "UDP received: " + msg + " from " + packet.getAddress());

                    if (msg.equals("DISCOVER_TV")) {
                        // Balas dengan info TV
                        String localIp = MainActivity.getLocalIpAddress();
                        String reply   = "TV_HERE|" + Build.MODEL + "|" + localIp;
                        byte[] replyBytes = reply.getBytes();
                        DatagramPacket replyPkt = new DatagramPacket(
                                replyBytes, replyBytes.length,
                                packet.getAddress(), packet.getPort());
                        udpSocket.send(replyPkt);
                        Log.d(TAG, "UDP replied: " + reply);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "UDP server error: " + e.getMessage());
            }
        });
        udpThread.setDaemon(true);
        udpThread.start();
    }

    // ── HANDLE PERINTAH DARI HP ──────────────────────────────────────────────
    private void handleClient(Socket client) {
        try (
            BufferedReader in  = new BufferedReader(new InputStreamReader(client.getInputStream()));
            PrintWriter    out = new PrintWriter(client.getOutputStream(), true)
        ) {
            Log.d(TAG, "Client connected: " + client.getInetAddress());
            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                Log.d(TAG, "Command: " + line);
                String response = processCommand(line);
                out.println(response);
            }
        } catch (Exception e) {
            Log.e(TAG, "Client error: " + e.getMessage());
        } finally {
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    private String processCommand(String cmd) {
        if (cmd == null || cmd.isEmpty()) return "ERROR:empty";

        try {
            // ── KEY:<keycode_int> ──
            if (cmd.startsWith("KEY:")) {
                int keyCode = Integer.parseInt(cmd.substring(4));
                injectKey(keyCode);
                return "OK:KEY:" + keyCode;
            }

            // ── LAUNCH:<package> ──
            if (cmd.startsWith("LAUNCH:")) {
                String pkg = cmd.substring(7);
                launchApp(pkg);
                return "OK:LAUNCH:" + pkg;
            }

            // ── TEXT:<string> ──
            if (cmd.startsWith("TEXT:")) {
                String text = cmd.substring(5);
                typeText(text);
                return "OK:TEXT";
            }

            // ── PING ──
            if (cmd.equals("PING")) {
                return "PONG:" + Build.MODEL;
            }

            return "ERROR:unknown_command";
        } catch (Exception e) {
            return "ERROR:" + e.getMessage();
        }
    }

    // ── INJECT KEYEVENT ──────────────────────────────────────────────────────
    private void injectKey(final int keyCode) {
        // Gunakan instrumentation untuk inject key
        new Thread(() -> {
            try {
                Runtime.getRuntime().exec(new String[]{
                        "input", "keyevent", String.valueOf(keyCode)
                });
            } catch (Exception e) {
                // Fallback: broadcast intent (beberapa TV support)
                Log.w(TAG, "injectKey fallback: " + e.getMessage());
                try {
                    Runtime.getRuntime().exec(
                        "am broadcast -a android.intent.action.MEDIA_BUTTON " +
                        "--ei android.intent.extra.KEY_EVENT " + keyCode
                    );
                } catch (Exception ignored) {}
            }
        }).start();
    }

    // ── LAUNCH APP ───────────────────────────────────────────────────────────
    private void launchApp(String packageName) {
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launchIntent);
        } else {
            // Fallback lewat shell
            new Thread(() -> {
                try {
                    Runtime.getRuntime().exec(new String[]{
                        "monkey", "-p", packageName,
                        "-c", "android.intent.category.LAUNCHER", "1"
                    });
                } catch (Exception e) {
                    Log.e(TAG, "Launch failed: " + e.getMessage());
                }
            }).start();
        }
    }

    // ── KETIK TEKS ───────────────────────────────────────────────────────────
    private void typeText(String text) {
        // Ganti spasi dengan %s untuk input shell
        final String escaped = text.replace(" ", "%s")
                                   .replace("'", "\\'")
                                   .replace("\"", "\\\"");
        new Thread(() -> {
            try {
                Runtime.getRuntime().exec(new String[]{"input", "text", escaped});
            } catch (Exception e) {
                Log.e(TAG, "typeText error: " + e.getMessage());
            }
        }).start();
    }

    @Override
    public void onDestroy() {
        running = false;
        if (tcpThread != null) tcpThread.interrupt();
        if (udpThread != null) udpThread.interrupt();
        super.onDestroy();
    }
}
