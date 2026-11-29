package com.smwport.mario;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import org.libsdl.app.SDLActivity;

import java.util.HashMap;
import java.util.Map;

/**
 * Botones táctiles: solo los que usa SMW (cruceta, A, B, X, Y, L, R, SEL, START y RUN).
 * Cada botón envía la misma tecla que smw.ini:
 * Controls = Up, Down, Left, Right, Right Shift, Return, x, z, s, a, c, v
 * RUN mantiene Y pulsada hasta volver a tocarlo.
 */
final class TouchPad extends View {
    private static final int A = 0, B = 1, X = 2, Y = 3, L = 4, R = 5,
            SELECT = 6, START = 7, RUN = 8, COUNT = 9;
    private static final String[] LABEL = {"A", "B", "X", "Y", "L", "R", "SEL", "START", "RUN"};
    private static final int[] KEY = {
            KeyEvent.KEYCODE_X,           // A  -> x
            KeyEvent.KEYCODE_Z,           // B  -> z
            KeyEvent.KEYCODE_S,           // X  -> s
            KeyEvent.KEYCODE_A,           // Y  -> a
            KeyEvent.KEYCODE_C,           // L  -> c
            KeyEvent.KEYCODE_V,           // R  -> v
            KeyEvent.KEYCODE_SHIFT_RIGHT, // SELECT -> Right Shift
            KeyEvent.KEYCODE_ENTER,       // START  -> Return
            KeyEvent.KEYCODE_A            // RUN mantiene Y (a)
    };
    private static final int[] DIR_KEY = {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT
    };

    private static final int DPAD = 100;   // dueño de un toque: la cruceta
    private static final int IGNORE = -1;  // toque fuera de cualquier botón

    private final int[] held = new int[COUNT];
    private final boolean[] dirOn = new boolean[4];
    private final Map<Integer, Integer> keyCount = new HashMap<>();
    private final Map<Integer, Integer> owner = new HashMap<>();   // pointerId -> botón
    private boolean runOn = false;

    private final float[] bx = new float[COUNT], by = new float[COUNT], br = new float[COUNT];
    private final RectF[] box = new RectF[COUNT];
    private final boolean[] round = new boolean[COUNT];
    private float dx, dy, dr;

    private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint onP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowP = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TouchPad(Context ctx) {
        super(ctx);
        float density = ctx.getResources().getDisplayMetrics().density;
        fillP.setColor(Color.argb(46, 255, 255, 255));
        onP.setColor(Color.argb(120, 255, 255, 255));
        strokeP.setStyle(Paint.Style.STROKE);
        strokeP.setStrokeWidth(2 * density);
        strokeP.setColor(Color.argb(115, 255, 255, 255));
        textP.setColor(Color.argb(220, 255, 255, 255));
        textP.setTextAlign(Paint.Align.CENTER);
        textP.setFakeBoldText(true);
        arrowP.setStyle(Paint.Style.FILL);
    }

    /** Disposición en alturas de pantalla (cruz a la izquierda, ABXY a la derecha). */
    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float H = h, ar = w / (float) h;
        dx = 0.3f * H; dy = 0.6f * H; dr = 0.2f * H;
        float fx = (ar - 0.3f) * H, fy = 0.6f * H, fs = 0.15f * H, fr = 0.07f * H;
        setCircle(X, fx, fy - fs, fr);
        setCircle(A, fx + fs, fy, fr);
        setCircle(B, fx, fy + fs, fr);
        setCircle(Y, fx - fs, fy, fr);
        setBox(L, 0.2f * H, 0.13f * H, 0.22f * H, 0.10f * H);
        setBox(R, (ar - 0.2f) * H, 0.13f * H, 0.22f * H, 0.10f * H);
        setBox(SELECT, (ar / 2f - 0.11f) * H, 0.9f * H, 0.16f * H, 0.08f * H);
        setBox(START, (ar / 2f + 0.11f) * H, 0.9f * H, 0.16f * H, 0.08f * H);
        setBox(RUN, (ar / 2f + 0.3f) * H, 0.9f * H, 0.13f * H, 0.08f * H);
    }

    private void setCircle(int i, float cx, float cy, float r) {
        bx[i] = cx; by[i] = cy; br[i] = r; round[i] = true;
    }

    private void setBox(int i, float cx, float cy, float w, float h) {
        box[i] = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        round[i] = false;
    }

    // ---- Envío de teclas (con conteo, para que dos dedos en el mismo botón no se pisen) ----
    private void keyDown(int code) {
        int n = keyCount.containsKey(code) ? keyCount.get(code) : 0;
        keyCount.put(code, n + 1);
        if (n == 0) SDLActivity.onNativeKeyDown(code);
    }

    private void keyUp(int code) {
        Integer n = keyCount.get(code);
        if (n == null || n <= 0) return;
        if (n == 1) {
            keyCount.remove(code);
            SDLActivity.onNativeKeyUp(code);
        } else {
            keyCount.put(code, n - 1);
        }
    }

    private void setDirs(boolean[] want) {
        for (int i = 0; i < 4; i++) {
            if (want[i] && !dirOn[i]) {
                dirOn[i] = true;
                keyDown(DIR_KEY[i]);
            } else if (!want[i] && dirOn[i]) {
                dirOn[i] = false;
                keyUp(DIR_KEY[i]);
            }
        }
    }

    private void dpadTo(float x, float y) {
        float nx = (x - dx) / dr, ny = (y - dy) / dr, t = 0.3f;
        setDirs(new boolean[]{ny < -t, ny > t, nx < -t, nx > t});
    }

    private void setRun(boolean on) {
        if (on == runOn) return;
        runOn = on;
        if (on) keyDown(KEY[RUN]); else keyUp(KEY[RUN]);
    }

    private boolean inDpad(float x, float y) {
        float ddx = x - dx, ddy = y - dy;
        return ddx * ddx + ddy * ddy <= dr * dr * 1.2f;
    }

    private int hit(float x, float y) {
        for (int i = 0; i < COUNT; i++) {
            if (round[i]) {
                float ddx = x - bx[i], ddy = y - by[i];
                if (ddx * ddx + ddy * ddy <= br[i] * br[i] * 1.1f) return i;
            } else if (box[i] != null && box[i].contains(x, y)) {
                return i;
            }
        }
        return IGNORE;
    }

    private void pointerDown(int id, float x, float y) {
        if (inDpad(x, y)) {
            owner.put(id, DPAD);
            dpadTo(x, y);
            return;
        }
        int b = hit(x, y);
        if (b == IGNORE) {
            owner.put(id, IGNORE);
            return;
        }
        owner.put(id, b);
        if (b == RUN) {
            setRun(!runOn);
            return;
        }
        held[b]++;
        keyDown(KEY[b]);
    }

    private void pointerMove(int id, float x, float y) {
        Integer o = owner.get(id);
        if (o != null && o == DPAD) dpadTo(x, y);
    }

    private void pointerUp(int id) {
        Integer o = owner.remove(id);
        if (o == null) return;
        if (o == DPAD) {
            if (!owner.containsValue(DPAD)) setDirs(new boolean[4]);
        } else if (o >= 0 && o != RUN) {
            held[o]--;
            keyUp(KEY[o]);
        }
    }

    /** Suelta todo: se llama al pausar la app o si el sistema cancela el gesto. */
    void releaseAll() {
        owner.clear();
        setDirs(new boolean[4]);
        for (int b = 0; b < COUNT; b++) {
            if (b == RUN) continue;
            while (held[b] > 0) {
                held[b]--;
                keyUp(KEY[b]);
            }
        }
        setRun(false);
        invalidate();
    }

    // Esta capa cubre la pantalla y consume todos los toques: SMW no usa el táctil de SDL.
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        int idx = e.getActionIndex();
        switch (act) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                pointerDown(e.getPointerId(idx), e.getX(idx), e.getY(idx));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++)
                    pointerMove(e.getPointerId(i), e.getX(i), e.getY(i));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                pointerUp(e.getPointerId(idx));
                break;
            case MotionEvent.ACTION_CANCEL:
                releaseAll();
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    // ---- Dibujo ----
    @Override
    protected void onDraw(Canvas c) {
        for (int i = 0; i < COUNT; i++) {
            boolean on = (i == RUN) ? runOn : held[i] > 0;
            if (round[i]) {
                c.drawCircle(bx[i], by[i], br[i], on ? onP : fillP);
                c.drawCircle(bx[i], by[i], br[i], strokeP);
                textP.setTextSize(br[i] * 0.9f);
                drawLabel(c, LABEL[i], bx[i], by[i]);
            } else {
                float rr = box[i].height() * 0.3f;
                c.drawRoundRect(box[i], rr, rr, on ? onP : fillP);
                c.drawRoundRect(box[i], rr, rr, strokeP);
                textP.setTextSize(box[i].height() * 0.45f);
                drawLabel(c, LABEL[i], box[i].centerX(), box[i].centerY());
            }
        }

        boolean any = false;
        for (boolean d : dirOn) any |= d;
        c.drawCircle(dx, dy, dr, any ? onP : fillP);
        c.drawCircle(dx, dy, dr, strokeP);
        float s = dr * 0.22f, off = dr * 0.55f;
        drawArrow(c, dx, dy - off, 0, -1, s, dirOn[0]);
        drawArrow(c, dx, dy + off, 0, 1, s, dirOn[1]);
        drawArrow(c, dx - off, dy, -1, 0, s, dirOn[2]);
        drawArrow(c, dx + off, dy, 1, 0, s, dirOn[3]);
    }

    private void drawLabel(Canvas c, String s, float cx, float cy) {
        Paint.FontMetrics fm = textP.getFontMetrics();
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, textP);
    }

    private void drawArrow(Canvas c, float cx, float cy, float ux, float uy, float s, boolean on) {
        Path p = new Path();
        p.moveTo(cx + ux * s, cy + uy * s);
        p.lineTo(cx - uy * s * 0.8f - ux * s * 0.5f, cy + ux * s * 0.8f - uy * s * 0.5f);
        p.lineTo(cx + uy * s * 0.8f - ux * s * 0.5f, cy - ux * s * 0.8f - uy * s * 0.5f);
        p.close();
        arrowP.setColor(on ? Color.argb(230, 191, 232, 138) : Color.argb(130, 255, 255, 255));
        c.drawPath(p, arrowP);
    }
}
