package com.hbisoft.hbrecorder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;

public class Mp4RotationTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private static byte[] box(String type, byte[]... contents) throws Exception {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (byte[] c : contents) body.write(c);
        return ByteBuffer.allocate(8 + body.size()).putInt(8 + body.size())
                .put(type.getBytes("US-ASCII")).put(body.toByteArray()).array();
    }

    private static byte[] tkhd(int width) {
        ByteBuffer b = ByteBuffer.allocate(84);
        b.putInt(40, 0x10000).putInt(56, 0x10000).putInt(72, 0x40000000).putInt(76, width << 16);
        return b.array();
    }

    @Test
    public void rotatesOnlyTheVideoTrack() throws Exception {
        byte[] audio = box("trak", box("tkhd", tkhd(0)));
        byte[] video = box("trak", box("tkhd", tkhd(720)));
        byte[] data = new byte[100];
        File f = folder.newFile();
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        all.write(box("ftyp", new byte[8]));
        all.write(box("mdat", data));
        all.write(box("moov", audio, video));
        Files.write(f.toPath(), all.toByteArray());

        try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
            assertTrue(Mp4Rotation.set(r.getChannel(), r.getChannel(), 270));
        }
        byte[] expected = all.toByteArray();
        int matrix = expected.length - 84 + 40;
        ByteBuffer.wrap(expected).putInt(matrix, 0).putInt(matrix + 4, -0x10000)
                .putInt(matrix + 12, 0x10000).putInt(matrix + 16, 0);
        assertArrayEquals(expected, Files.readAllBytes(f.toPath()));
    }

    @Test
    public void leavesUnfinishedFilesAlone() throws Exception {
        File f = folder.newFile();
        Files.write(f.toPath(), box("mdat", new byte[50]));
        try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
            assertFalse(Mp4Rotation.set(r.getChannel(), r.getChannel(), 90));
        }
    }
}
