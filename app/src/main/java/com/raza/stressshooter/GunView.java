package com.raza.stressshooter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The whole game scene drawn on a Canvas: a pistol (side view), a paper target,
 * muzzle flash, smoke, ejected shell casings and bullet holes.
 * Tap anywhere to fire, hold to auto-fire.
 */
public class GunView extends View {

    public interface Listener {
        void onShot();

        void onSoundToggled(boolean on);

        void onVibrateToggled(boolean on);
    }

    private static final long AUTO_FIRE_DELAY_MS = 350;
    private static final long AUTO_FIRE_INTERVAL_MS = 140;
    private static final long FLASH_MS = 55;
    private static final int MAX_HOLES = 60;

    // Gun geometry in local units (gun faces right, origin at top of grip).
    private static final float GUN_LENGTH = 280f;
    private static final float GUN_HEIGHT = 200f;
    private static final float MUZZLE_X = 222f;
    private static final float MUZZLE_Y = -42f;
    private static final float PORT_X = 112f;
    private static final float PORT_Y = -56f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Matrix gunMatrix = new Matrix();
    private final float[] point = new float[2];
    private final Random random = new Random();

    private final List<Smoke> smokes = new ArrayList<>();
    private final List<Casing> casings = new ArrayList<>();
    private final List<float[]> holes = new ArrayList<>(); // {dx, dy} as fraction of target radius

    private final RectF clearButton = new RectF();
    private final RectF soundButton = new RectF();
    private final RectF vibrateButton = new RectF();

    private Listener listener;
    private Shader backgroundShader;
    private Shader floorShader;

    private float width;
    private float height;
    private float gunX;
    private float gunY;
    private float gunScale;
    private float targetX;
    private float targetY;
    private float targetR;
    private float floorY;

    private long lastShotAt = -100_000L;
    private long lastFrameAt;
    private int shots;
    private int sessionShots;
    private boolean holding;
    private boolean soundOn = true;
    private boolean vibrateOn = true;

    private final Runnable autoFire = new Runnable() {
        @Override
        public void run() {
            if (!holding) {
                return;
            }
            fire();
            postDelayed(this, AUTO_FIRE_INTERVAL_MS);
        }
    };

    public GunView(Context context) {
        super(context);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        setHapticFeedbackEnabled(false);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setShots(int shots) {
        this.shots = shots;
        invalidate();
    }

    public int getShots() {
        return shots;
    }

    public void setToggles(boolean soundOn, boolean vibrateOn) {
        this.soundOn = soundOn;
        this.vibrateOn = vibrateOn;
        invalidate();
    }

    public void stopAutoFire() {
        holding = false;
        removeCallbacks(autoFire);
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        width = w;
        height = h;
        floorY = h * 0.86f;

        gunScale = Math.min(w * 0.40f / GUN_LENGTH, h * 0.48f / GUN_HEIGHT);
        gunX = w * 0.15f;
        gunY = h * 0.52f;

        float unit = Math.min(w, h);
        float bh = unit * 0.11f;
        float pad = unit * 0.04f;

        targetR = Math.min(h * 0.24f, w * 0.15f);
        targetX = w * 0.77f;
        // Line the target up with the barrel, but keep it clear of the top buttons and the floor.
        float topLimit = pad + bh + pad + targetR * 1.15f;
        targetY = Math.min(Math.max(gunY + MUZZLE_Y * gunScale, topLimit), floorY - targetR * 1.25f);
        clearButton.set(pad, pad, pad + bh * 2.6f, pad + bh);
        vibrateButton.set(w - pad - bh * 2.6f, pad, w - pad, pad + bh);
        soundButton.set(vibrateButton.left - pad * 0.5f - bh * 2.6f, pad,
                vibrateButton.left - pad * 0.5f, pad + bh);

        backgroundShader = new LinearGradient(0, 0, 0, h,
                new int[]{0xFF0F2027, 0xFF203A43, 0xFF2C5364}, null, Shader.TileMode.CLAMP);
        floorShader = new LinearGradient(0, floorY, 0, h,
                0xFF16262C, 0xFF0B1418, Shader.TileMode.CLAMP);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (clearButton.contains(x, y)) {
                    holes.clear();
                    invalidate();
                    return true;
                }
                if (soundButton.contains(x, y)) {
                    soundOn = !soundOn;
                    if (listener != null) listener.onSoundToggled(soundOn);
                    invalidate();
                    return true;
                }
                if (vibrateButton.contains(x, y)) {
                    vibrateOn = !vibrateOn;
                    if (listener != null) listener.onVibrateToggled(vibrateOn);
                    invalidate();
                    return true;
                }
                holding = true;
                fire();
                removeCallbacks(autoFire);
                postDelayed(autoFire, AUTO_FIRE_DELAY_MS);
                return true;
            case MotionEvent.ACTION_UP:
                stopAutoFire();
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                stopAutoFire();
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAutoFire();
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ game logic

    private void fire() {
        long now = SystemClock.uptimeMillis();
        lastShotAt = now;
        shots++;
        sessionShots++;

        updateGunMatrix(now);

        // Smoke from the muzzle.
        mapLocal(MUZZLE_X, MUZZLE_Y);
        for (int i = 0; i < 5; i++) {
            Smoke s = new Smoke();
            s.x = point[0];
            s.y = point[1];
            s.vx = height * (0.05f + random.nextFloat() * 0.12f);
            s.vy = -height * (0.03f + random.nextFloat() * 0.08f);
            s.radius = height * (0.015f + random.nextFloat() * 0.02f);
            s.life = 1.1f + random.nextFloat() * 0.7f;
            smokes.add(s);
        }

        // Shell casing out of the ejection port.
        mapLocal(PORT_X, PORT_Y);
        Casing c = new Casing();
        c.x = point[0];
        c.y = point[1];
        c.vx = -height * (0.12f + random.nextFloat() * 0.25f);
        c.vy = -height * (0.75f + random.nextFloat() * 0.35f);
        c.rotation = random.nextFloat() * 360f;
        c.spin = 720f + random.nextFloat() * 900f;
        casings.add(c);

        // Bullet hole on the paper target (normal spread around the centre).
        float dx = (float) random.nextGaussian() * 0.28f;
        float dy = (float) random.nextGaussian() * 0.28f;
        float dist = (float) Math.hypot(dx, dy);
        if (dist > 0.92f) {
            dx *= 0.92f / dist;
            dy *= 0.92f / dist;
        }
        holes.add(new float[]{dx, dy});
        if (holes.size() > MAX_HOLES) {
            holes.remove(0);
        }

        if (listener != null) {
            listener.onShot();
        }
        lastFrameAt = 0;
        postInvalidateOnAnimation();
    }

    /** Recoil: quick kick back and up, then a soft spring back. Returns 0..1. */
    private float recoilAmount(long now) {
        float dt = now - lastShotAt;
        if (dt < 0) return 0f;
        if (dt < 18f) return dt / 18f;
        float k = (float) (Math.exp(-(dt - 18f) / 85f) * Math.cos((dt - 18f) / 70f));
        return Math.max(-0.15f, k);
    }

    private void updateGunMatrix(long now) {
        float r = recoilAmount(now);
        gunMatrix.reset();
        gunMatrix.postScale(gunScale, gunScale);
        gunMatrix.postRotate(-16f * r);
        gunMatrix.postTranslate(gunX - 20f * r * gunScale, gunY);
    }

    private void mapLocal(float x, float y) {
        point[0] = x;
        point[1] = y;
        gunMatrix.mapPoints(point);
    }

    private void step(float dt) {
        Iterator<Smoke> si = smokes.iterator();
        while (si.hasNext()) {
            Smoke s = si.next();
            s.age += dt;
            if (s.age >= s.life) {
                si.remove();
                continue;
            }
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vx *= 0.96f;
            s.vy -= height * 0.01f * dt;
            s.radius += height * 0.05f * dt;
        }

        float gravity = height * 2.6f;
        Iterator<Casing> ci = casings.iterator();
        while (ci.hasNext()) {
            Casing c = ci.next();
            c.age += dt;
            if (c.age > 2.2f || c.x < -50) {
                ci.remove();
                continue;
            }
            c.vy += gravity * dt;
            c.x += c.vx * dt;
            c.y += c.vy * dt;
            c.rotation += c.spin * dt;
            if (c.y > floorY - 4 && c.vy > 0) {
                c.y = floorY - 4;
                c.vy *= -0.35f;
                c.vx *= 0.6f;
                c.spin *= 0.5f;
                if (Math.abs(c.vy) < height * 0.05f) {
                    c.vy = 0;
                    c.spin = 0;
                }
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrameAt == 0 ? 0.016f : Math.min(0.05f, (now - lastFrameAt) / 1000f);
        lastFrameAt = now;
        step(dt);

        float shake = 0f;
        long sinceShot = now - lastShotAt;
        if (sinceShot < 90) {
            shake = (1f - sinceShot / 90f) * height * 0.006f;
        }
        canvas.save();
        canvas.translate((random.nextFloat() - 0.5f) * shake, (random.nextFloat() - 0.5f) * shake);

        drawBackground(canvas);
        drawTarget(canvas, sinceShot);
        drawSmoke(canvas);

        updateGunMatrix(now);
        canvas.save();
        canvas.concat(gunMatrix);
        drawGun(canvas, sinceShot);
        if (sinceShot < FLASH_MS) {
            drawMuzzleFlash(canvas, 1f - sinceShot / (float) FLASH_MS);
        }
        canvas.restore();

        drawCasings(canvas);
        canvas.restore();

        drawHud(canvas);

        boolean animating = sinceShot < 900 || !smokes.isEmpty() || !casings.isEmpty() || holding;
        if (animating) {
            postInvalidateOnAnimation();
        } else {
            lastFrameAt = 0;
        }
    }

    private void drawBackground(Canvas canvas) {
        paint.setShader(backgroundShader);
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(floorShader);
        canvas.drawRect(0, floorY, width, height, paint);
        paint.setShader(null);
        paint.setColor(0x33FFFFFF);
        paint.setStrokeWidth(2f);
        canvas.drawLine(0, floorY, width, floorY, paint);
    }

    private void drawTarget(Canvas canvas, long sinceShot) {
        float wobble = 0f;
        if (sinceShot < 400) {
            wobble = (float) (Math.sin(sinceShot / 30.0) * Math.exp(-sinceShot / 120.0)) * targetR * 0.03f;
        }
        float cx = targetX + wobble;
        float cy = targetY;

        // Stand.
        paint.setColor(0xFF5D4632);
        paint.setStrokeWidth(targetR * 0.07f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(targetX - targetR * 0.55f, floorY, targetX - targetR * 0.4f, cy + targetR, paint);
        canvas.drawLine(targetX + targetR * 0.55f, floorY, targetX + targetR * 0.4f, cy + targetR, paint);

        // Paper sheet.
        float half = targetR * 1.15f;
        rect.set(cx - half, cy - half, cx + half, cy + half);
        paint.setColor(0x40000000);
        canvas.drawRoundRect(rect.left + 6, rect.top + 8, rect.right + 6, rect.bottom + 8, 6, 6, paint);
        paint.setColor(0xFFF3EBD8);
        canvas.drawRoundRect(rect, 6, 6, paint);

        // Rings.
        paint.setStyle(Paint.Style.FILL);
        float[] radii = {1f, 0.8f, 0.6f, 0.4f, 0.2f};
        int[] colors = {0xFF263238, 0xFFF3EBD8, 0xFF263238, 0xFFF3EBD8, 0xFFFF8A3D};
        for (int i = 0; i < radii.length; i++) {
            paint.setColor(colors[i]);
            canvas.drawCircle(cx, cy, targetR * radii[i], paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(0x66263238);
        canvas.drawLine(cx - targetR, cy, cx + targetR, cy, paint);
        canvas.drawLine(cx, cy - targetR, cx, cy + targetR, paint);
        paint.setStyle(Paint.Style.FILL);

        // Bullet holes.
        float hr = targetR * 0.035f;
        for (float[] h : holes) {
            float hx = cx + h[0] * targetR;
            float hy = cy + h[1] * targetR;
            paint.setColor(0x99FFFFFF);
            canvas.drawCircle(hx, hy, hr * 1.5f, paint);
            paint.setColor(0xFF0A0A0A);
            canvas.drawCircle(hx, hy, hr, paint);
        }
    }

    private void drawGun(Canvas canvas, long sinceShot) {
        // Slide travels back on each shot, then returns.
        float slide = 0f;
        if (sinceShot < 70) {
            slide = (float) Math.sin(Math.PI * sinceShot / 70.0) * 34f;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeCap(Paint.Cap.ROUND);

        // Grip.
        path.reset();
        path.moveTo(-48, -12);
        path.lineTo(36, -12);
        path.lineTo(18, 124);
        path.quadTo(-20, 132, -64, 116);
        path.close();
        paint.setColor(0xFF1C1F24);
        canvas.drawPath(path, paint);
        paint.setColor(0xFF2A2E35);
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col < 4; col++) {
                float gx = -38 + col * 14 - row * 2.6f;
                float gy = 8 + row * 14;
                canvas.drawCircle(gx, gy, 3f, paint);
            }
        }

        // Trigger guard and trigger.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(7f);
        paint.setColor(0xFF23262C);
        path.reset();
        path.moveTo(112, -8);
        path.quadTo(112, 34, 80, 34);
        path.lineTo(44, 34);
        path.quadTo(36, 34, 36, 20);
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(5f);
        paint.setColor(0xFF3A3F47);
        path.reset();
        path.moveTo(72, -6);
        path.quadTo(80, 8, 72, 20);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);

        // Frame.
        paint.setColor(0xFF23262C);
        rect.set(-50, -26, 206, -6);
        canvas.drawRoundRect(rect, 6, 6, paint);

        // Barrel tip (fixed).
        paint.setColor(0xFF15171A);
        rect.set(196, -52, MUZZLE_X, -32);
        canvas.drawRoundRect(rect, 3, 3, paint);

        // Slide (moves).
        canvas.save();
        canvas.translate(-slide, 0);
        paint.setColor(0xFF2F343C);
        rect.set(-54, -66, 212, -24);
        canvas.drawRoundRect(rect, 8, 8, paint);
        paint.setColor(0x33FFFFFF);
        rect.set(-48, -64, 206, -60);
        canvas.drawRoundRect(rect, 2, 2, paint);
        // Serrations.
        paint.setColor(0xFF1E2227);
        paint.setStrokeWidth(3f);
        for (int i = 0; i < 6; i++) {
            float sx = -40 + i * 7;
            canvas.drawLine(sx, -58, sx, -30, paint);
        }
        // Ejection port.
        paint.setColor(0xFF16191D);
        rect.set(90, -60, 136, -44);
        canvas.drawRoundRect(rect, 3, 3, paint);
        // Sights.
        paint.setColor(0xFF2F343C);
        rect.set(194, -74, 202, -64);
        canvas.drawRect(rect, paint);
        rect.set(-48, -74, -30, -64);
        canvas.drawRect(rect, paint);
        canvas.restore();
    }

    private void drawMuzzleFlash(Canvas canvas, float strength) {
        float r = 46f * (0.6f + 0.4f * strength);
        paint.setShader(new RadialGradient(MUZZLE_X + r * 0.6f, MUZZLE_Y, r,
                new int[]{Color.argb((int) (255 * strength), 255, 250, 220),
                        Color.argb((int) (200 * strength), 255, 170, 60),
                        Color.argb(0, 255, 120, 0)},
                new float[]{0f, 0.4f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(MUZZLE_X + r * 0.6f, MUZZLE_Y, r, paint);
        paint.setShader(null);

        paint.setColor(Color.argb((int) (230 * strength), 255, 220, 140));
        path.reset();
        path.moveTo(MUZZLE_X, MUZZLE_Y - 8);
        path.lineTo(MUZZLE_X + r * 2.1f, MUZZLE_Y);
        path.lineTo(MUZZLE_X, MUZZLE_Y + 8);
        path.close();
        path.moveTo(MUZZLE_X + 4, MUZZLE_Y);
        path.lineTo(MUZZLE_X + r * 1.0f, MUZZLE_Y - r * 0.8f);
        path.lineTo(MUZZLE_X + 14, MUZZLE_Y);
        path.lineTo(MUZZLE_X + r * 1.0f, MUZZLE_Y + r * 0.8f);
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawSmoke(Canvas canvas) {
        for (Smoke s : smokes) {
            float t = s.age / s.life;
            int alpha = (int) (110 * (1f - t) * (1f - t));
            paint.setColor(Color.argb(alpha, 205, 210, 215));
            canvas.drawCircle(s.x, s.y, s.radius, paint);
        }
    }

    private void drawCasings(Canvas canvas) {
        float len = 22f * gunScale;
        float thick = 8f * gunScale;
        for (Casing c : casings) {
            int alpha = c.age > 1.7f ? (int) (255 * Math.max(0f, (2.2f - c.age) / 0.5f)) : 255;
            canvas.save();
            canvas.translate(c.x, c.y);
            canvas.rotate(c.rotation);
            rect.set(-len / 2, -thick / 2, len / 2, thick / 2);
            paint.setColor(Color.argb(alpha, 212, 160, 60));
            canvas.drawRoundRect(rect, thick / 3, thick / 3, paint);
            paint.setColor(Color.argb(alpha / 2, 255, 230, 160));
            rect.set(-len / 2, -thick / 2, len / 2, -thick / 6);
            canvas.drawRect(rect, paint);
            canvas.restore();
        }
    }

    private void drawHud(Canvas canvas) {
        float unit = Math.min(width, height);

        textPaint.setTextSize(unit * 0.075f);
        textPaint.setColor(Color.WHITE);
        canvas.drawText(String.valueOf(shots), width / 2f, unit * 0.12f, textPaint);
        textPaint.setTextSize(unit * 0.032f);
        textPaint.setColor(0xAAFFFFFF);
        canvas.drawText("TOTAL SHOTS  ·  this session " + sessionShots, width / 2f, unit * 0.17f, textPaint);

        drawButton(canvas, clearButton, "Clear target", true);
        drawButton(canvas, soundButton, soundOn ? "Sound on" : "Sound off", soundOn);
        drawButton(canvas, vibrateButton, vibrateOn ? "Vibrate on" : "Vibrate off", vibrateOn);

        textPaint.setTextSize(unit * 0.034f);
        textPaint.setColor(0x88FFFFFF);
        canvas.drawText("Tap anywhere to fire  ·  hold for auto  ·  breathe out",
                width / 2f, height - unit * 0.045f, textPaint);
    }

    private void drawButton(Canvas canvas, RectF r, String label, boolean active) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? 0x33FFFFFF : 0x18FFFFFF);
        float radius = r.height() / 2f;
        canvas.drawRoundRect(r, radius, radius, paint);
        textPaint.setTextSize(r.height() * 0.36f);
        textPaint.setColor(active ? Color.WHITE : 0x88FFFFFF);
        float baseline = r.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f;
        canvas.drawText(label, r.centerX(), baseline, textPaint);
    }

    // ------------------------------------------------------------------ particles

    private static final class Smoke {
        float x, y, vx, vy, radius, age, life;
    }

    private static final class Casing {
        float x, y, vx, vy, rotation, spin, age;
    }
}
