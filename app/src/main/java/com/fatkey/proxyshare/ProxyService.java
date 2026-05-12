package com.fatkey.proxyshare;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

public class ProxyService extends Service {
    private static final String TAG = "ProxyService";
    private static final String CHANNEL_ID = "proxy_ch";
    private static final int NOTIF_ID = 1;
    public static final String ACTION_STOP = "com.fatkey.proxyshare.STOP";
    static final int DEFAULT_PORT = 8080;

    private ProxyServer proxyServer;
    private final IBinder binder = new LocalBinder();

    public class LocalBinder extends Binder {
        ProxyService getService() { return ProxyService.this; }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopProxy(); stopSelf(); return START_NOT_STICKY;
        }
        startForeground(NOTIF_ID, buildNotif("Proxy actif…", 0));
        startProxy();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return binder; }

    @Override
    public void onDestroy() { stopProxy(); super.onDestroy(); }

    public void startProxy() {
        if (proxyServer != null && proxyServer.isRunning()) return;
        proxyServer = new ProxyServer(DEFAULT_PORT);
        proxyServer.setCallback(new ProxyServer.ProxyCallback() {
            @Override public void onConnectionCountChanged(int count) {
                updateNotif("Proxy actif · " + count + " conn.", count);
            }
            @Override public void onError(String msg) { Log.e(TAG, msg); }
        });
        try { proxyServer.start(); }
        catch (Exception e) { Log.e(TAG, "Start failed: " + e.getMessage()); }
    }

    public void stopProxy() {
        if (proxyServer != null) { proxyServer.stop(); proxyServer = null; }
    }

    public boolean isProxyRunning() {
        return proxyServer != null && proxyServer.isRunning();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "ProxyShare", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
    }

    private Notification buildNotif(String text, int count) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(this, ProxyService.class); stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 0, stop, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        android.app.Notification.Builder b = new android.app.Notification.Builder(this)
                .setContentTitle("ProxyShare")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_share)
                .setContentIntent(openPi)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_delete, "Arrêter", stopPi);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) b.setChannelId(CHANNEL_ID);
        return b.build();
    }

    private void updateNotif(String text, int count) {
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(NOTIF_ID, buildNotif(text, count));
    }
}
