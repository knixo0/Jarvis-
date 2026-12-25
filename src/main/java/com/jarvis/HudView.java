package com.jarvis;

import android.content.Context;
import android.graphics.*;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// Glowing rings that spin, change colour and pulse with what Jarvis is doing.
public class HudView extends View {
    private static final int BLUE = 0xFF29B6FF;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private long lastFrame = SystemClock.uptimeMillis();
    private long lastCheck = 0;
    private int mode = JarvisService.OFF;
    private float turn = 0;
    private float power = 0;

    public HudView(Context context) {
        super(context);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float step = Math.min(now - lastFrame, 100) / 1000f;
        lastFrame = now;
        if (now - lastCheck > 100) {
            lastCheck = now;
            mode = JarvisService.mode();
        }

        boolean voice = mode == JarvisService.SPEAKING
                || (mode != JarvisService.OFF
                && SystemClock.elapsedRealtime() - JarvisService.heardAt < 400);
        float wanted = voice ? 1f : mode == JarvisService.LISTENING ? 0.4f : 0f;
        power += (wanted - power) * Math.min(1f, step * 8);

        float speed = mode == JarvisService.OFF ? 8
                : mode == JarvisService.THINKING || mode == JarvisService.STARTING ? 160
                : 30 + 90 * power;
        turn = (turn + speed * step) % 360;

        int color = mode == JarvisService.OFF ? 0xFF3A5A78
                : mode == JarvisService.LISTENING ? 0xFF6CF6FF
                : mode == JarvisService.THINKING ? 0xFF8C7BFF
                : BLUE;

        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        float r = Math.min(x, y) * 0.84f;
        float beat = 1 + power * 0.12f * (float) Math.abs(Math.sin(now / 110.0));

        // Soft glow and solid core.
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(x, y, r * 0.55f * beat,
                (color & 0x00FFFFFF) | 0xAA000000, color & 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, r * 0.55f * beat, paint);
        paint.setShader(null);
        paint.setColor(color);
        canvas.drawCircle(x, y, r * 0.13f * beat, paint);

        paint.setStyle(Paint.Style.STROKE);
        ring(canvas, x, y, r * 0.27f * beat, r * 0.015f, color, -turn * 1.5f, 3, 80);
        ring(canvas, x, y, r * 0.45f * beat, r * 0.07f, color, turn, 3, 70);
        ring(canvas, x, y, r * 0.62f, r * 0.012f, color, -turn * 0.7f, 2, 140);
        ring(canvas, x, y, r * 0.76f, r * 0.04f, color, turn * 0.5f, 4, 40);
        ring(canvas, x, y, r * 0.98f, r * 0.008f, color, -turn * 0.3f, 6, 45);

        // Tick marks around the dial.
        paint.setColor(color);
        paint.setStrokeWidth(r * 0.012f);
        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6 + turn * 0.2f);
            float inner = r * (0.84f - (i % 5 == 0 ? 0.04f : 0));
            float outer = r * (0.89f + power * 0.05f
                    * (float) Math.abs(Math.sin(now / 90.0 + i)));
            paint.setAlpha(i % 5 == 0 ? 255 : 110);
            canvas.drawLine(x + inner * (float) Math.cos(a), y + inner * (float) Math.sin(a),
                    x + outer * (float) Math.cos(a), y + outer * (float) Math.sin(a), paint);
        }
        // Clock, date and battery in the corners.
        float unit = getResources().getDisplayMetrics().density;
        Date date = new Date();
        int level = getContext().getSystemService(BatteryManager.class)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextSize(16 * unit);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(new SimpleDateFormat("h:mm a", Locale.US).format(date),
                0, 18 * unit, paint);
        canvas.drawText(new SimpleDateFormat("EEE, d MMM", Locale.US).format(date),
                0, getHeight() - 4 * unit, paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("PWR " + level + "%", getWidth(), 18 * unit, paint);
        postInvalidateDelayed(33);
    }

    private void ring(Canvas canvas, float x, float y, float radius, float width,
                      int color, float start, int parts, float sweep) {
        paint.setColor(color);
        paint.setStrokeWidth(width);
        box.set(x - radius, y - radius, x + radius, y + radius);
        for (int i = 0; i < parts; i++) {
            canvas.drawArc(box, start + i * 360f / parts, sweep, false, paint);
        }
    }
}
