package com.kidz.y1.utils;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads chapter marks from an MP4/M4A/M4B file (Nero "chpl" atom in moov/udta,
 * as written by ffmpeg). Only seeks into the file, never loads it entirely.
 */
public final class ChapterReader {

    public static final class Chapter {
        public final long startMs;
        public final String title;

        Chapter(long startMs, String title) {
            this.startMs = startMs;
            this.title = title;
        }
    }

    private ChapterReader() {
    }

    /** Returns the chapters sorted by start time, or an empty list (never null). */
    public static List<Chapter> read(File file) {
        List<Chapter> out = new ArrayList<>();
        RandomAccessFile f = null;
        try {
            f = new RandomAccessFile(file, "r");
            long len = f.length();
            long moovStart = -1;
            long moovEnd = -1;
            long pos = 0;
            while (pos + 8 <= len) {
                f.seek(pos);
                long size = readUInt32(f);
                String type = readType(f);
                long header = 8;
                if (size == 1) {
                    size = f.readLong();
                    header = 16;
                } else if (size == 0) {
                    size = len - pos;
                }
                if (size < header) {
                    break;
                }
                if ("moov".equals(type)) {
                    moovStart = pos + header;
                    moovEnd = Math.min(pos + size, len);
                    break;
                }
                pos += size;
            }
            if (moovStart < 0) {
                return out;
            }
            long udtaStart = -1;
            long udtaEnd = -1;
            pos = moovStart;
            while (pos + 8 <= moovEnd) {
                f.seek(pos);
                long size = readUInt32(f);
                String type = readType(f);
                if (size < 8) {
                    break;
                }
                if ("udta".equals(type)) {
                    udtaStart = pos + 8;
                    udtaEnd = Math.min(pos + size, moovEnd);
                    break;
                }
                pos += size;
            }
            if (udtaStart < 0) {
                return out;
            }
            pos = udtaStart;
            while (pos + 8 <= udtaEnd) {
                f.seek(pos);
                long size = readUInt32(f);
                String type = readType(f);
                if (size < 8) {
                    break;
                }
                if ("chpl".equals(type)) {
                    int payload = (int) Math.min(size - 8, 4L * 1024 * 1024);
                    byte[] buf = new byte[payload];
                    f.readFully(buf);
                    parseChpl(buf, out);
                    break;
                }
                pos += size;
            }
        } catch (IOException | RuntimeException e) {
            // unreadable or unusual file: no chapters, normal playback
        } finally {
            if (f != null) {
                try {
                    f.close();
                } catch (IOException ignored) {
                }
            }
        }
        java.util.Collections.sort(out, (a, b) -> Long.compare(a.startMs, b.startMs));
        return out;
    }

    private static void parseChpl(byte[] b, List<Chapter> out) {
        int p = 0;
        int version = b[p] & 0xFF;
        p += 4; // version + flags
        if (version == 1) {
            p += 4; // reserved
        }
        int count = b[p++] & 0xFF;
        for (int i = 0; i < count && p + 9 <= b.length; i++) {
            long start100ns = 0;
            for (int k = 0; k < 8; k++) {
                start100ns = (start100ns << 8) | (b[p++] & 0xFF);
            }
            int len = b[p++] & 0xFF;
            if (p + len > b.length) {
                break;
            }
            String title;
            try {
                title = new String(b, p, len, "UTF-8");
            } catch (java.io.UnsupportedEncodingException e) {
                title = "";
            }
            p += len;
            out.add(new Chapter(start100ns / 10000L, title));
        }
    }

    private static long readUInt32(RandomAccessFile f) throws IOException {
        return f.readInt() & 0xFFFFFFFFL;
    }

    private static String readType(RandomAccessFile f) throws IOException {
        byte[] t = new byte[4];
        f.readFully(t);
        return new String(t, "ISO-8859-1");
    }
}
