package com.smwport.mario;

import android.content.Context;
import android.content.SharedPreferences;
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
 * Botones táctiles de SMW, editables (arrastrar y cambiar tamaño).
 * Cada botón envía la misma tecla que smw.ini:
 * Controls = Up, Down, Left, Right, Right Shift, Return, x, z, s, a, c, v
 * RUN mantiene Y pulsada hasta volver a tocarlo.
 *
 * Posiciones: x en fracción del ancho, y en fracción del alto, tamaños en alturas de pantalla.
 * Así el diseño escala con cualquier pantalla.
 */
final class TouchPad extends View {
    // Botones 0..8 y cruceta (DPAD) como elemento 9.
    private static final int A = 0, B = 1, X = 2, Y = 3, L = 4, R = 5,
            SELECT = 6, START = 7, RUN = 8, DPAD = 9, N = 10;
    private static final int OWN_DPAD = 100, IGNORE = -1;
    private static final String[] LABEL = {"A", "B", "X", "Y", "L", "R", "SEL", "START", "RUN"};
    private static final int[] KEY = {
            KeyEvent.KEYCODE_X,           // A      -> x
            KeyEvent.KEYCODE_Z,           // B      -> z
            KeyEvent.KEYCODE_S,           // X      -> s
            KeyEvent.KEYCODE_A,           // Y      -> a
            KeyEvent.KEYCODE_C,           // L      -> c
            KeyEvent.KEYCODE_V,           // R      -> v
            KeyEvent.KEYCODE_SHIFT_RIGHT, // SELECT -> Right Shift
            KeyEvent.KEYCODE_ENTER,       // START  -> Return
            KeyEvent.KEYCODE_A            // RUN    -> a (Y)
    };
    private static final int[] DIR_KEY = {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT
    };

    private static final float MIN_SIZE = 0.07f, MAX_SIZE = 0.45f;   // alturas de pantalla
    private static final String PREFS = "smw_touch";
    private static final String PREF_LAYOUT = "layout_v1";

    private final SharedPreferences prefs;
    private final float dp;
    private float vw = 1, vh = 1;

    private final float[] fx = new float[N], fy = new float[N], fw = new float[N], fh = new float[N];
    private final boolean[] round = new boolean[N];

    private boolean editing = false;
    private final Map<Integer, Drag> drags = new HashMap<>();

    private static final class Drag {
        final int el;
        final boolean resize;
        final float x0, y0, fx0, fy0, fw0, fh0;

        Drag(int el, boolean resize, float x0, float y0, float fx0, float fy0, float fw0, float fh0) {
            this.el = el; this.resize = resize; this.x0 = x0; this.y0 = y0;
            this.fx0 = fx0; this.fy0 = fy0; this.fw0 = fw0; this.fh0 = fh0;
        }
    }

    private final int[] held = new int[N];
    private final boolean[] dirOn = new boolean[4];
    private final Map<Integer, Integer> keyCount = new HashMap<>();
    private final Map<Integer, Integer> owner = new HashMap<>();   // pointerId -> botón
    private boolean runOn = false;

    private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint onP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint editP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint panelP = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TouchPad(Context ctx) {
        super(ctx);
        dp = ctx.getResources().getDisplayMetrics().density;
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        round[X] = round[A] = round[B] = round[Y] = round[DPAD] = true;

        fillP.setColor(Color.argb(46, 255, 255, 255));
        onP.setColor(Color.argb(120, 255, 255, 255));
        strokeP.setStyle(Paint.Style.STROKE);
        strokeP.setStrokeWidth(2 * dp);
        strokeP.setColor(Color.argb(115, 255, 255, 255));
        textP.setColor(Color.argb(220, 255, 255, 255));
        textP.setTextAlign(Paint.Align.CENTER);
        textP.setFakeBoldText(true);
        arrowP.setStyle(Paint.Style.FILL);
        editP.setColor(Color.rgb(255, 213, 74));
        editP.setStrokeWidth(2 * dp);
        panelP.setColor(Color.argb(200, 0, 0, 0));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        vw = w;
        vh = h;
        if (!loadLayout()) setDefaults(vw, vh);
    }

    // ---- Disposición ----

    /** Disposición por defecto: cruz a la izquierda, ABXY a la derecha (como el mando SNES). */
    private void setDefaults(float w, float h) {
        float ar = w / h;
        def(DPAD, 0.3f / ar, 0.6f, 0.4f, 0.4f);
        def(X, (ar - 0.3f) / ar, 0.45f, 0.14f, 0.14f);
        def(A, (ar - 0.15f) / ar, 0.6f, 0.14f, 0.14f);
        def(B, (ar - 0.3f) / ar, 0.75f, 0.14f, 0.14f);
        def(Y, (ar - 0.45f) / ar, 0.6f, 0.14f, 0.14f);
        def(L, 0.2f / ar, 0.13f, 0.22f, 0.10f);
        def(R, (ar - 0.2f) / ar, 0.13f, 0.22f, 0.10f);
        def(SELECT, (ar / 2f - 0.11f) / ar, 0.9f, 0.16f, 0.08f);
        def(START, (ar / 2f + 0.11f) / ar, 0.9f, 0.16f, 0.08f);
        def(RUN, (ar / 2f + 0.3f) / ar, 0.9f, 0.13f, 0.08f);
    }

    private void def(int i, float cx, float cy, float w, float h) {
        fx[i] = cx; fy[i] = cy; fw[i] = w; fh[i] = round[i] ? w : h;
    }

    private boolean loadLayout() {
        String s = prefs.getString(PREF_LAYOUT, null);
        if (s == null) return false;
        String[] p = s.split(",");
        if (p.length != N * 4) return false;
        try {
            for (int i = 0; i < N; i++) {
                fx[i] = Float.parseFloat(p[4 * i]);
                fy[i] = Float.parseFloat(p[4 * i + 1]);
                fw[i] = Float.parseFloat(p[4 * i + 2]);
                fh[i] = Float.parseFloat(p[4 * i + 3]);
            }
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void saveLayout() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < N; i++) {
            if (i > 0) sb.append(',');
            sb.append(fx[i]).append(',').append(fy[i]).append(',').append(fw[i]).append(',').append(fh[i]);
        }
        prefs.edit().putString(PREF_LAYOUT, sb.toString()).apply();
    }

    // ---- Geometría en píxeles ----
    private float cxPx(int i) { return fx[i] * vw; }
    private float cyPx(int i) { return fy[i] * vh; }
    private float wPx(int i) { return fw[i] * vh; }
    private float hPx(int i) { return fh[i] * vh; }

    private RectF rectOf(int i) {
        float cx = cxPx(i), cy = cyPx(i), hw = wPx(i) / 2, hh = hPx(i) / 2;
        return new RectF(cx - hw, cy - hh, cx + hw, cy + hh);
    }

    private boolean contains(int i, float x, float y) {
        if (round[i]) {
            float ddx = x - cxPx(i), ddy = y - cyPx(i), r = wPx(i) / 2;
            return ddx * ddx + ddy * ddy <= r * r * 1.1f;
        }
        return rectOf(i).contains(x, y);
    }

    private int hit(float x, float y) {
        for (int i = 0; i < 9; i++) if (contains(i, x, y)) return i;
        return IGNORE;
    }

    private RectF gearRect() {
        return new RectF(vw / 2 - 40 * dp, vh - 40 * dp, vw / 2 + 40 * dp, vh - 8 * dp);
    }

    private RectF listoRect() {
        return new RectF(vw / 2 - 150 * dp, 8 * dp, vw / 2 - 8 * dp, 44 * dp);
    }

    private RectF resetRect() {
        return new RectF(vw / 2 + 8 * dp, 8 * dp, vw / 2 + 150 * dp, 44 * dp);
    }

    // ---- Envío de teclas (con conteo: dos dedos en el mismo botón no se pisan) ----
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
        float r = wPx(DPAD) / 2, nx = (x - cxPx(DPAD)) / r, ny = (y - cyPx(DPAD)) / r, t = 0.3f;
        setDirs(new boolean[]{ny < -t, ny > t, nx < -t, nx > t});
    }

    private void setRun(boolean on) {
        if (on == runOn) return;
        runOn = on;
        if (on) keyDown(KEY[RUN]); else keyUp(KEY[RUN]);
    }

    // ---- Modo normal: toques -> teclas ----
    private void pointerDown(int id, float x, float y) {
        if (editing) { editDown(id, x, y); return; }
        if (gearRect().contains(x, y)) { enterEdit(); return; }
        if (contains(DPAD, x, y)) {
            owner.put(id, OWN_DPAD);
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
        if (o != null && o == OWN_DPAD) dpadTo(x, y);
    }

    private void pointerUp(int id) {
        Integer o = owner.remove(id);
        if (o == null) return;
        if (o == OWN_DPAD) {
            if (!owner.containsValue(OWN_DPAD)) setDirs(new boolean[4]);
        } else if (o >= 0 && o != RUN) {
            held[o]--;
            keyUp(KEY[o]);
        }
    }

    /** Suelta todo: al pausar la app, al entrar a editar o si el sistema cancela el gesto. */
    void releaseAll() {
        owner.clear();
        setDirs(new boolean[4]);
        for (int b = 0; b < 9; b++) {
            if (b == RUN) continue;
            while (held[b] > 0) {
                held[b]--;
                keyUp(KEY[b]);
            }
        }
        setRun(false);
        invalidate();
    }

    private void enterEdit() {
        releaseAll();
        editing = true;
        invalidate();
    }

    // ---- Modo edición: arrastrar y cambiar tamaño ----
    private static final float MIN_PX_FACTOR = MIN_SIZE, MAX_PX_FACTOR = MAX_SIZE;

    private void editDown(int id, float x, float y) {
        if (listoRect().contains(x, y)) {
            saveLayout();
            editing = false;
            drags.clear();
            invalidate();
            return;
        }
        if (resetRect().contains(x, y)) {
            setDefaults(vw, vh);
            prefs.edit().remove(PREF_LAYOUT).apply();
            invalidate();
            return;
        }
        float grip = 24 * dp;
        for (int i = N - 1; i >= 0; i--) {
            RectF r = rectOf(i);
            if (!r.contains(x, y)) continue;
            boolean resize = x >= r.right - grip && y >= r.bottom - grip;
            drags.put(id, new Drag(i, resize, x, y, fx[i], fy[i], fw[i], fh[i]));
            invalidate();
            return;
        }
    }

    private void editMove(int id, float x, float y) {
        Drag d = drags.get(id);
        if (d == null) return;
        int i = d.el;
        float ddx = x - d.x0, ddy = y - d.y0;
        if (d.resize) {
            float nw = clamp(d.fw0 * vh + ddx, MIN_PX_FACTOR * vh, MAX_PX_FACTOR * vh) / vh;
            float nh = round[i] ? nw : clamp(d.fh0 * vh + ddy, MIN_PX_FACTOR * vh, MAX_PX_FACTOR * vh) / vh;
            fw[i] = nw;
            fh[i] = nh;
        } else {
            fx[i] = d.fx0 + ddx / vw;
            fy[i] = d.fy0 + ddy / vh;
        }
        clampInside(i);
        invalidate();
    }

    /** Mantiene el elemento completo dentro de la pantalla. */
    private void clampInside(int i) {
        float halfW = fw[i] * vh / (2 * vw), halfH = fh[i] / 2;
        fx[i] = clamp(fx[i], halfW, 1 - halfW);
        fy[i] = clamp(fy[i], halfH, 1 - halfH);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---- Toques ----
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
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int id = e.getPointerId(i);
                    if (editing) editMove(id, e.getX(i), e.getY(i));
                    else pointerMove(id, e.getX(i), e.getY(i));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (editing) drags.remove(e.getPointerId(idx));
                else pointerUp(e.getPointerId(idx));
                break;
            case MotionEvent.ACTION_CANCEL:
                drags.clear();
                releaseAll();
                break;
            default:
                break;
        }
        invalidate();
        return true;   // esta capa consume todos los toques: SMW no usa el táctil de SDL
    }

    // ---- Dibujo ----
    @Override
    protected void onDraw(Canvas c) {
        for (int i = 0; i < 9; i++) {
            boolean on = (i == RUN) ? runOn : held[i] > 0;
            drawElement(c, i, on, LABEL[i]);
        }
        boolean any = false;
        for (boolean d : dirOn) any |= d;
        drawElement(c, DPAD, any, null);
        drawArrows(c);

        if (editing) {
            drawEditToolbar(c);
        } else {
            drawGear(c);
        }
    }

    private void drawElement(Canvas c, int i, boolean on, String label) {
        RectF r = rectOf(i);
        if (round[i]) {
            float cx = cxPx(i), cy = cyPx(i), rad = wPx(i) / 2;
            c.drawCircle(cx, cy, rad, on ? onP : fillP);
            c.drawCircle(cx, cy, rad, strokeP);
            if (label != null) {
                textP.setTextSize(hPx(i) * 0.45f);
                drawLabel(c, label, cx, cy);
            }
        } else {
            float rr = r.height() * 0.3f;
            c.drawRoundRect(r, rr, rr, on ? onP : fillP);
            c.drawRoundRect(r, rr, rr, strokeP);
            textP.setTextSize(r.height() * 0.45f);
            drawLabel(c, label, r.centerX(), r.centerY());
        }
        if (editing) {
            c.drawRect(r, editP);
            editP.setStyle(Paint.Style.FILL);
            c.drawRect(r.right - 14 * dp, r.bottom - 14 * dp, r.right, r.bottom, editP);
            editP.setStyle(Paint.Style.STROKE);
        }
    }

    private void drawArrows(Canvas c) {
        float cx = cxPx(DPAD), cy = cyPx(DPAD), rad = wPx(DPAD) / 2;
        float s = rad * 0.22f, off = rad * 0.55f;
        drawArrow(c, cx, cy - off, 0, -1, s, dirOn[0]);
        drawArrow(c, cx, cy + off, 0, 1, s, dirOn[1]);
        drawArrow(c, cx - off, cy, -1, 0, s, dirOn[2]);
        drawArrow(c, cx + off, cy, 1, 0, s, dirOn[3]);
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

    private void drawGear(Canvas c) {
        RectF g = gearRect();
        float rr = g.height() / 2;
        c.drawRoundRect(g, rr, rr, panelP);
        textP.setTextSize(g.height() * 0.45f);
        drawLabel(c, "MENÚ", g.centerX(), g.centerY());
    }

    private void drawEditToolbar(Canvas c) {
        RectF l = listoRect(), rs = resetRect();
        float rl = l.height() / 2;
        c.drawRoundRect(l, rl, rl, panelP);
        c.drawRoundRect(rs, rl, rl, panelP);
        textP.setTextSize(l.height() * 0.42f);
        drawLabel(c, "Listo", l.centerX(), l.centerY());
        drawLabel(c, "Restablecer", rs.centerX(), rs.centerY());
    }

    private void drawLabel(Canvas c, String s, float cx, float cy) {
        Paint.FontMetrics fm = textP.getFontMetrics();
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, textP);
    }
}
