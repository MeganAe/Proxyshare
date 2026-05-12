package com.fatkey.proxyshare;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;

public class MainActivity extends AppCompatActivity {

    private DrawerLayout drawerLayout;
    private TextView tvIp, tvPort, tvStatus, tvConnectionCount;
    private View btnToggle, cardProxy;
    private TextView btnToggleText;
    private View statusDot;

    private ProxyService proxyService;
    private boolean bound = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ValueAnimator pulseAnim;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            proxyService = ((ProxyService.LocalBinder) b).getService();
            bound = true;
            updateUI();
        }
        @Override public void onServiceDisconnected(ComponentName n) { bound = false; }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        drawerLayout       = findViewById(R.id.drawerLayout);
        tvIp               = findViewById(R.id.tvIp);
        tvPort             = findViewById(R.id.tvPort);
        tvStatus           = findViewById(R.id.tvStatus);
        tvConnectionCount  = findViewById(R.id.tvConnectionCount);
        btnToggle          = findViewById(R.id.btnToggle);
        btnToggleText      = findViewById(R.id.btnToggleText);
        cardProxy          = findViewById(R.id.cardProxy);
        statusDot          = findViewById(R.id.statusDot);

        // Hamburger menu
        findViewById(R.id.btnMenu).setOnClickListener(v ->
            drawerLayout.openDrawer(Gravity.LEFT));

        // Bouton ON/OFF
        btnToggle.setOnClickListener(v -> {
            if (bound && proxyService.isProxyRunning()) stopProxy();
            else startProxy();
        });

        // Bouton copier IP
        findViewById(R.id.btnCopyIp).setOnClickListener(v -> copyIp());

        // === MENU GAUCHE ===
        // Nous contacter
        findViewById(R.id.menuContact).setOnClickListener(v -> {
            drawerLayout.closeDrawers();
            String url = "https://wa.me/243808313601";
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        });

        // Partager l'app
        findViewById(R.id.menuShare).setOnClickListener(v -> {
            drawerLayout.closeDrawers();
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT,
                "ProxyShare — Partage ton VPN via hotspot\nTélécharge : https://kreyacomm.me");
            startActivity(Intent.createChooser(share, "Partager ProxyShare"));
        });

        // Quitter
        findViewById(R.id.menuExit).setOnClickListener(v -> {
            drawerLayout.closeDrawers();
            if (bound && proxyService != null && proxyService.isProxyRunning()) {
                proxyService.stopProxy();
                stopService(new Intent(this, ProxyService.class));
            }
            finishAffinity();
            System.exit(0);
        });

        tvPort.setText(":" + ProxyService.DEFAULT_PORT);
        refreshIp();
    }

    @Override protected void onStart() {
        super.onStart();
        bindService(new Intent(this, ProxyService.class), conn, Context.BIND_AUTO_CREATE);
    }

    @Override protected void onStop() {
        super.onStop();
        if (bound) { unbindService(conn); bound = false; }
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (pulseAnim != null) pulseAnim.cancel();
        super.onDestroy();
    }

    private void startProxy() {
        Intent i = new Intent(this, ProxyService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i);
        else startService(i);
        if (!bound) bindService(i, conn, Context.BIND_AUTO_CREATE);
        handler.postDelayed(this::updateUI, 300);
        refreshIp();
    }

    private void stopProxy() {
        if (bound && proxyService != null) proxyService.stopProxy();
        stopService(new Intent(this, ProxyService.class));
        updateUI();
    }

    private void updateUI() {
        boolean on = bound && proxyService != null && proxyService.isProxyRunning();
        if (on) {
            btnToggleText.setText("STOPPER");
            btnToggleText.setTextColor(Color.parseColor("#FFFFFF"));
            btnToggle.setBackgroundResource(R.drawable.bg_btn_kill);
            tvStatus.setText("STATUS: ONLINE");
            tvStatus.setTextColor(Color.parseColor("#39FF14"));
            statusDot.setBackgroundResource(R.drawable.dot_green);
            tvConnectionCount.setVisibility(View.VISIBLE);
            cardProxy.setVisibility(View.VISIBLE);
            startPulse();
        } else {
            btnToggleText.setText("COMMENCER");
            btnToggleText.setTextColor(Color.parseColor("#000000"));
            btnToggle.setBackgroundResource(R.drawable.bg_btn_deploy);
            tvStatus.setText("STATUS: OFFLINE");
            tvStatus.setTextColor(Color.parseColor("#FF4444"));
            statusDot.setBackgroundResource(R.drawable.dot_red);
            tvConnectionCount.setVisibility(View.GONE);
            cardProxy.setVisibility(View.GONE);
            stopPulse();
        }
    }

    private void startPulse() {
        if (pulseAnim != null) pulseAnim.cancel();
        pulseAnim = ValueAnimator.ofFloat(1f, 1.06f);
        pulseAnim.setDuration(900);
        pulseAnim.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.addUpdateListener(a -> {
            float v = (float) a.getAnimatedValue();
            btnToggle.setScaleX(v);
            btnToggle.setScaleY(v);
        });
        pulseAnim.start();
    }

    private void stopPulse() {
        if (pulseAnim != null) { pulseAnim.cancel(); pulseAnim = null; }
        btnToggle.setScaleX(1f);
        btnToggle.setScaleY(1f);
    }

    private void refreshIp() {
        tvIp.setText(WifiUtils.getLocalIpAddress());
        handler.postDelayed(this::refreshIp, 3000);
    }

    private void copyIp() {
        String txt = tvIp.getText() + ":" + ProxyService.DEFAULT_PORT;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("proxy", txt));
        Toast.makeText(this, "> Copié dans le presse-papiers", Toast.LENGTH_SHORT).show();
    }
}
