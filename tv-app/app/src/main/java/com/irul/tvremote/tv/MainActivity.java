package com.irul.tvremote.tv;

import android.app.Activity;
import android.content.Intent;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.widget.TextView;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {

    private TextView tvStatus;
    private TextView tvIpAddress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus    = findViewById(R.id.tvStatus);
        tvIpAddress = findViewById(R.id.tvIpAddress);

        // Tampilkan IP
        String ip = getLocalIpAddress();
        tvIpAddress.setText("IP TV ini: " + ip);

        // Start server service
        Intent serviceIntent = new Intent(this, RemoteServerService.class);
        startService(serviceIntent);

        tvStatus.setText("✅ Server aktif — menunggu koneksi dari HP");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Jangan stop service saat activity ditutup
    }

    public static String getLocalIpAddress() {
        try {
            List<NetworkInterface> interfaces =
                    Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface iface : interfaces) {
                List<InetAddress> addrs = Collections.list(iface.getInetAddresses());
                for (InetAddress addr : addrs) {
                    if (!addr.isLoopbackAddress()) {
                        String sAddr = addr.getHostAddress();
                        if (sAddr != null && sAddr.contains(".")) { // IPv4
                            return sAddr;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return "Tidak diketahui";
    }
}
