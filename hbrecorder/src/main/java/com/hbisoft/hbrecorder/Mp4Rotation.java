package com.hbisoft.hbrecorder;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;

/**
 * Sets the playback rotation of a finished MP4/3GP in place. MediaRecorder
 * wants the rotation before recording starts, but which way up suits the video
 * best is only known at the end.
 */
final class Mp4Rotation {
    private static final int MOOV = 0x6d6f6f76;
    private static final int TRAK = 0x7472616b;
    private static final int TKHD = 0x746b6864;

    private Mp4Rotation() {
    }

    /**
     * @param file    for reading
     * @param out     for writing the same file (may be the same channel)
     * @param degrees clockwise rotation players apply: 90 or 270
     * @return false if the file has no video track header (nothing is changed)
     */
    static boolean set(FileChannel file, FileChannel out, int degrees) throws IOException {
        long[] moov = find(file, MOOV, 0, file.size());
        if (moov == null) return false;
        long position = moov[0];
        long[] trak;
        while ((trak = find(file, TRAK, position, moov[1])) != null) {
            long[] tkhd = find(file, TKHD, trak[0], trak[1]);
            if (tkhd != null && patch(file, out, tkhd[0], degrees)) return true;
            position = trak[1];
        }
        return false;
    }

    private static boolean patch(FileChannel file, FileChannel out, long body, int degrees) throws IOException {
        int version = read(file, body, 4).get(0);
        // version/flags, times, id, duration, then reserved, layer, group, volume
        long matrix = body + 4 + (version == 1 ? 32 : 20) + 16;
        if (read(file, matrix + 36, 4).getInt() == 0) return false; // width 0: the audio track
        int one = 0x10000;
        ByteBuffer values = ByteBuffer.allocate(36);
        values.putInt(0).putInt(degrees == 90 ? one : -one).putInt(0);
        values.putInt(degrees == 90 ? -one : one).putInt(0).putInt(0);
        values.putInt(0).putInt(0).putInt(0x40000000);
        values.flip();
        while (values.hasRemaining()) {
            out.write(values, matrix + values.position());
        }
        return true;
    }

    /** {start of the contents, end} of the first box of this type in the range. */
    private static long[] find(FileChannel file, int type, long from, long to) throws IOException {
        long position = from;
        while (position + 8 <= to) {
            ByteBuffer header = read(file, position, 8);
            long size = header.getInt() & 0xFFFFFFFFL;
            int boxType = header.getInt();
            int headerSize = 8;
            if (size == 1) {
                size = read(file, position + 8, 8).getLong();
                headerSize = 16;
            } else if (size == 0) {
                size = to - position;
            }
            if (size < headerSize || position + size > to) return null; // damaged
            if (boxType == type) return new long[]{position + headerSize, position + size};
            position += size;
        }
        return null;
    }

    private static ByteBuffer read(FileChannel file, long position, int count) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(count);
        while (buffer.hasRemaining()) {
            if (file.read(buffer, position + buffer.position()) < 0) throw new IOException("Unexpected end of file");
        }
        buffer.flip();
        return buffer;
    }
}
