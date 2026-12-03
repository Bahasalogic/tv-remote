package com.irul.tvremote.phone;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;

/**
 * Mengelola koneksi HP → TV
 * - UDP broadcast untuk discovery TV otomatis
 * - TCP untuk kirim perintah
 */
public class TvConnection {

    public static final int TCP_PORT = 9999;
    public static final int UDP_PORT = 9998;

    public interface Callback {
        void onSuccess(String response);
        void onError(String error);
    }

    public interface DiscoveryCallback {
        void onFound(List<TvDevice> devices);
        void onError(String error);
    }

    public static class TvDevice {
        public String name;
        public String ip;
        public TvDevice(String name, String ip) {
            this.name = name;
            this.ip   = ip;
        }
        @Override public String toString() { return name + " (" + ip + ")"; }
    }

    // ── DISCOVERY via UDP broadcast ──────────────────────────────────────────
    public static void discover(DiscoveryCallback callback) {
        new Thread(() -> {
            List<TvDevice> found = new ArrayList<>();
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.setBroadcast(true);
                socket.setSoTimeout(2000); // tunggu 2 detik

                byte[] sendData = "DISCOVER_TV".getBytes();

                // Broadcast ke 255.255.255.255
                DatagramPacket sendPacket = new DatagramPacket(
                        sendData, sendData.length,
                        InetAddress.getByName("255.255.255.255"), UDP_PORT);
                socket.send(sendPacket);

                // Juga broadcast ke subnet umum
                try {
                    DatagramPacket sendPacket2 = new DatagramPacket(
                            sendData, sendData.length,
                            InetAddress.getByName("192.168.1.255"), UDP_PORT);
                    socket.send(sendPacket2);
                } catch (Exception ignored) {}

                // Tunggu balasan
                long deadline = System.currentTimeMillis() + 2000;
                while (System.currentTimeMillis() < deadline) {
                    try {
                        byte[] buf    = new byte[256];
                        DatagramPacket reply = new DatagramPacket(buf, buf.length);
                        socket.receive(reply);
                        String msg = new String(reply.getData(), 0, reply.getLength()).trim();
                        // Format: TV_HERE|ModelName|IP
                        if (msg.startsWith("TV_HERE|")) {
                            String[] parts = msg.split("\\|");
                            if (parts.length >= 3) {
                                found.add(new TvDevice(parts[1], parts[2]));
                            }
                        }
                    } catch (SocketTimeoutException e) {
                        break;
                    }
                }
                callback.onFound(found);
            } catch (Exception e) {
                callback.onError(e.getMessage());
            }
        }).start();
    }

    // ── KIRIM PERINTAH via TCP ───────────────────────────────────────────────
    public static void send(String ip, String command, Callback callback) {
        new Thread(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(
                    new java.net.InetSocketAddress(ip, TCP_PORT), 3000);
                socket.setSoTimeout(3000);

                PrintWriter    out = new PrintWriter(socket.getOutputStream(), true);
                BufferedReader in  = new BufferedReader(
                        new InputStreamReader(socket.getInputStream()));

                out.println(command);
                String response = in.readLine();
                callback.onSuccess(response != null ? response : "OK");
            } catch (Exception e) {
                callback.onError(e.getMessage());
            }
        }).start();
    }

    // ── PING (cek koneksi) ───────────────────────────────────────────────────
    public static void ping(String ip, Callback callback) {
        send(ip, "PING", callback);
    }

    // ── KEYEVENT ─────────────────────────────────────────────────────────────
    public static void sendKey(String ip, int keyCode, Callback callback) {
        send(ip, "KEY:" + keyCode, callback);
    }

    // ── LAUNCH APP ───────────────────────────────────────────────────────────
    public static void launchApp(String ip, String packageName, Callback callback) {
        send(ip, "LAUNCH:" + packageName, callback);
    }

    // ── TEKS INPUT ───────────────────────────────────────────────────────────
    public static void sendText(String ip, String text, Callback callback) {
        send(ip, "TEXT:" + text, callback);
    }
}
