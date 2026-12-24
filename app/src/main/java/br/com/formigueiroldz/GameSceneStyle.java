package br.com.formigueiroldz;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Drawing primitives for the clay, petrol and lime surfaces in the mascot art. */
final class GameSceneStyle {
    static final int PETROL = 0xFF0C3542;
    static final int PETROL_LIGHT = 0xFF214B56;
    static final int PETROL_DARK = 0xFF082732;
    static final int CREAM = 0xFFF8E6D1;
    static final int MUTED = 0xFFC6D9D9;
    static final int LIME = 0xFFD7EC58;

    private final Resources resources;
    private final Paint surfacePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private Bitmap mascot;

    GameSceneStyle(Resources resources) {
        this.resources = resources;
    }

    void mascot(Canvas canvas, RectF rect) {
        if (mascot == null) mascot = BitmapFactory.decodeResource(resources, R.drawable.home_mascot);
        float radius = rect.height() * .064f;
        round(canvas, rect.left, rect.top + rect.height() * .023f, rect.right,
            rect.bottom + rect.height() * .023f, radius, PETROL_DARK);
        int saved = canvas.save();
        clip.rewind();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
        canvas.clipPath(clip);
        canvas.drawBitmap(mascot, null, rect, surfacePaint);
        canvas.restoreToCount(saved);
        outline(canvas, rect, radius, Math.max(1f, rect.height() * .006f), 0xFF648B93);
    }

    void mosaicStage(Canvas canvas, RectF rect, float radius) {
        float depth = radius * .36f;
        round(canvas, rect.left, rect.top + depth, rect.right, rect.bottom + depth, radius, 0xFFA37150);
        round(canvas, rect, radius, CREAM);
        outline(canvas, rect, radius, Math.max(1f, radius * .074f), 0xFFFFF5E6);
    }

    void dock(Canvas canvas, RectF rect, boolean occupied) {
        float radius = Math.min(rect.width(), rect.height()) * .20f;
        round(canvas, rect, radius, PETROL_DARK);
        outline(canvas, rect, radius, Math.max(1f, radius * .16f), occupied ? 0xFF699496 : 0xFF47737A);
    }

    void queueWell(Canvas canvas, RectF rect, boolean selectable, boolean focused) {
        float radius = Math.min(rect.width(), rect.height()) * .19f;
        if (selectable) {
            float depth = Math.max(2f, radius * .25f);
            round(canvas, rect.left, rect.top + depth, rect.right, rect.bottom + depth, radius, PETROL_DARK);
        }
        round(canvas, rect, radius, selectable ? 0xFF2C606A : 0xFF123D4A);
        outline(canvas, rect, radius, Math.max(1f, radius * .11f), selectable ? 0xFF71A1A5 : 0xFF365C67);
        if (focused) focus(canvas, rect, radius);
    }

    void control(Canvas canvas, RectF rect, int color, boolean raised, boolean focused) {
        float radius = rect.height() * .27f;
        float depth = Math.max(2f, rect.height() * .085f);
        round(canvas, rect.left, rect.top + depth, rect.right, rect.bottom + depth, radius, PETROL_DARK);
        round(canvas, rect, radius, raised ? color : PETROL_LIGHT);
        outline(canvas, rect, radius, Math.max(1f, rect.height() * .025f), raised ? 0x66FFFFFF : 0xFF648D94);
        if (focused) focus(canvas, rect, radius);
    }

    private void focus(Canvas canvas, RectF rect, float radius) {
        float stroke = Math.max(2f, Math.min(rect.width(), rect.height()) * .057f);
        // A dark border separates the focus from every possible tile color.
        outline(canvas, rect, radius, stroke * 1.7f, PETROL_DARK);
        outline(canvas, rect, radius, stroke, LIME);
    }

    private void round(Canvas canvas, RectF rect, float radius, int color) {
        round(canvas, rect.left, rect.top, rect.right, rect.bottom, radius, color);
    }

    private void round(Canvas canvas, float left, float top, float right, float bottom, float radius, int color) {
        surfacePaint.setColor(color);
        surfacePaint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, surfacePaint);
    }

    private void outline(Canvas canvas, RectF rect, float radius, float width, int color) {
        surfacePaint.setColor(color);
        surfacePaint.setStyle(Paint.Style.STROKE);
        surfacePaint.setStrokeWidth(width);
        canvas.drawRoundRect(rect, radius, radius, surfacePaint);
    }
}
