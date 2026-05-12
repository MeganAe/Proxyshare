package com.fatkey.proxyshare;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.List;

public class WifiUtils {
    public static String getLocalIpAddress() {
        String fallback = null;
        try {
            List<NetworkInterface> ifaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface iface : ifaces) {
                if (!iface.isUp()) continue;
                for (InetAddress addr : Collections.list(iface.getInetAddresses())) {
                    if (addr.isLoopbackAddress()) continue;
                    String ip = addr.getHostAddress();
                    if (ip != null && !ip.contains(":")) {
                        if (ip.startsWith("192.168.43.")) return ip;
                        if (ip.startsWith("192.168.")) fallback = ip;
                        else if (fallback == null) fallback = ip;
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return fallback != null ? fallback : "Introuvable";
    }
}
