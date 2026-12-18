package com.kidz.y1.utils;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Draws a track number as a numeral built from coloured LEGO-style bricks (with studs). */
public class BrickNumber {
    // 3x5 pixel font, one string per digit, rows separated by '/'
    private static final String[] FONT = {
            "111/101/101/101/111", // 0
            "010/110/010/010/111", // 1
            "111/001/111/100/111", // 2
            "111/001/111/001/111", // 3
            "101/101/111/001/001", // 4
            "111/100/111/001/111", // 5
            "111/100/111/101/111", // 6
            "111/001/001/010/010", // 7
            "111/101/111/101/111", // 8
            "111/101/111/001/111"  // 9
    };
    private static final int[] COLORS = {
            0xFFE3000B, 0xFFFFD500, 0xFF0057B8, 0xFF00A33A, 0xFFFF7F00
    };

    public static Bitmap render(int number, int size) {
        if (size < 8) {
            size = 8;
        }
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // transparent: the bricks sit directly on the studded base plate

        String s = String.valueOf(Math.max(0, number));
        int n = s.length();
        int cols = n * 3 + (n - 1);
        float cell = Math.min(size * 0.94f / cols, size * 0.94f / 5f);
        float x0 = (size - cols * cell) / 2f;
        float y0 = (size - 5 * cell) / 2f;

        for (int d = 0; d < n; d++) {
            String[] rows = FONT[s.charAt(d) - '0'].split("/");
            for (int row = 0; row < 5; row++) {
                for (int col = 0; col < 3; col++) {
                    if (rows[row].charAt(col) != '1') {
                        continue;
                    }
                    float x = x0 + (d * 4 + col) * cell;
                    float y = y0 + row * cell;
                    int color = COLORS[Math.abs(number * 7 + d * 3 + row * 5 + col * 11 + row * col) % COLORS.length];
                    drawBrick(c, p, x, y, cell, color);
                }
            }
        }
        return bmp;
    }

    private static void drawBrick(Canvas c, Paint p, float x, float y, float s, int color) {
        float g = s * 0.04f;
        float rr = s * 0.12f;
        // shadow side
        p.setColor(shade(color, 0.72f));
        c.drawRoundRect(new RectF(x + g, y + g, x + s - g, y + s - g), rr, rr, p);
        // top face
        p.setColor(color);
        c.drawRoundRect(new RectF(x + g, y + g, x + s - g, y + s - g * 3.5f), rr, rr, p);
        // stud
        float cx = x + s / 2f, cy = y + s / 2f - g;
        float sr = s * 0.27f;
        p.setColor(shade(color, 0.72f));
        c.drawCircle(cx, cy + g * 1.2f, sr, p);
        p.setColor(shade(color, 1.12f));
        c.drawCircle(cx, cy, sr, p);
    }

    private static int shade(int color, float f) {
        int r = Math.min(255, (int) (((color >> 16) & 0xFF) * f));
        int g = Math.min(255, (int) (((color >> 8) & 0xFF) * f));
        int b = Math.min(255, (int) ((color & 0xFF) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
