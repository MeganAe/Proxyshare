package com.fatkey.proxyshare;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {

    private Handler handler = new Handler(Looper.getMainLooper());
    private TextView tvMatrix, tvLogo, tvTagline, tvCredit;
    private MatrixRainView matrixView;
    private int bootStep = 0;

    // Séquence de boot style terminal
    private String[] bootLines = {
        "> INITIALIZING PROXY ENGINE...",
        "> SCANNING NETWORK INTERFACES...",
        "> BINDING SOCKET LAYER...",
        "> ENCRYPTING TUNNEL PROTOCOL...",
        "> SYSTEM READY."
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        tvMatrix  = findViewById(R.id.tvBootLog);
        tvLogo    = findViewById(R.id.tvSplashLogo);
        tvTagline = findViewById(R.id.tvSplashTagline);
        tvCredit  = findViewById(R.id.tvSplashCredit);
        matrixView = findViewById(R.id.matrixRain);

        // Clignotement du logo
        startLogoBlink();

        // Séquence de boot
        typeBootSequence(0);
    }

    private void startLogoBlink() {
        AlphaAnimation blink = new AlphaAnimation(1.0f, 0.3f);
        blink.setDuration(600);
        blink.setRepeatMode(Animation.REVERSE);
        blink.setRepeatCount(3);
        blink.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) {}
            @Override public void onAnimationRepeat(Animation a) {}
            @Override public void onAnimationEnd(Animation a) {
                tvLogo.setAlpha(1.0f);
            }
        });
        tvLogo.startAnimation(blink);
    }

    private void typeBootSequence(int index) {
        if (index >= bootLines.length) {
            // Boot terminé → lancer MainActivity après 800ms
            handler.postDelayed(() -> {
                fadeOutAndLaunch();
            }, 800);
            return;
        }

        // Afficher la ligne une lettre à la fois
        typeText(tvMatrix, bootLines[index], 30, () -> {
            handler.postDelayed(() -> {
                // Accumuler les lignes
                String current = tvMatrix.getText().toString();
                if (index + 1 < bootLines.length) {
                    tvMatrix.setText(current + "\n" + "");
                }
                typeBootSequence(index + 1);
            }, 200);
        });
    }

    private void typeText(TextView tv, String text, int delayMs, Runnable onDone) {
        String existing = tv.getText().toString();
        // Retirer la dernière ligne vide pour la remplacer
        int lastNewline = existing.lastIndexOf('\n');
        String prefix = lastNewline >= 0 ? existing.substring(0, lastNewline + 1) : "";

        final char[] chars = text.toCharArray();
        final int[] i = {0};

        Runnable r = new Runnable() {
            @Override public void run() {
                if (i[0] < chars.length) {
                    tv.setText(prefix + text.substring(0, i[0] + 1));
                    i[0]++;
                    handler.postDelayed(this, delayMs);
                } else {
                    if (onDone != null) onDone.run();
                }
            }
        };
        handler.post(r);
    }

    private void fadeOutAndLaunch() {
        View root = findViewById(R.id.splashRoot);
        AlphaAnimation fadeOut = new AlphaAnimation(1f, 0f);
        fadeOut.setDuration(500);
        fadeOut.setFillAfter(true);
        fadeOut.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) {}
            @Override public void onAnimationRepeat(Animation a) {}
            @Override public void onAnimationEnd(Animation a) {
                startActivity(new Intent(SplashActivity.this, MainActivity.class));
                finish();
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        });
        root.startAnimation(fadeOut);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (matrixView != null) matrixView.stop();
    }
}
