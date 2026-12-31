package com.mscs.server;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * 三端共享通信契约（模组服核心实现）。
 * 与 com.mscs.plugin.Protocol / com.mscs.client.ClientProtocol 逐字节一致。
 * 通道名: mscs:main，UTF 用 writeUTF，整数用 writeInt，不使用 FriendlyByteBuf 专有编码。
 */
public final class Protocol {
    public static final String CHANNEL = "mscs:main";
    public static final int VERSION = 1;

    /** 26.4 / 26.4.1 原版自定义载荷上限；仍按 <=24KB 分块保守设计 */
    public static final int MAX_PACKET = 1048576;
    public static final int CHUNK_SIZE = 24 * 1024;

    public static final int HELLO = 1;         // C -> S : int version
    public static final int PLAY = 2;          // S -> C : UTF fileName
    public static final int NEED_FILE = 3;     // C -> S : UTF fileName
    public static final int DATA_CHUNK = 4;    // S -> C : UTF fileName, int totalChunks, int index, int length, byte[]
    public static final int TRANSFER_END = 5;  // S -> C : UTF fileName, long totalBytes, UTF md5
    public static final int PAUSE = 6;         // S -> C : (empty)
    public static final int RESUME = 7;        // S -> C : (empty)
    public static final int STOP = 8;          // S -> C : (empty)
    public static final int SEEK = 9;          // S -> C : byte mode(0=相对,1=绝对), long millis
    public static final int ACK = 10;          // C -> S : UTF fileName, int resultCode

    public static final int ACK_OK = 0;
    public static final int ACK_NO_LOCAL_FILE = 1;
    public static final int ACK_TRANSFER_FAILED = 2;

    private Protocol() {}

    public static DataInputStream reader(byte[] payload) {
        return new DataInputStream(new ByteArrayInputStream(payload));
    }

    public static byte[] play(String fileName) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(256);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(PLAY);
        dos.writeUTF(fileName);
        dos.flush();
        return bos.toByteArray();
    }

    public static byte[] dataChunk(String fileName, int totalChunks, int index, byte[] data, int offset, int length) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(CHUNK_SIZE + 256);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(DATA_CHUNK);
        dos.writeUTF(fileName);
        dos.writeInt(totalChunks);
        dos.writeInt(index);
        dos.writeInt(length);
        dos.write(data, offset, length);
        dos.flush();
        return bos.toByteArray();
    }

    public static byte[] transferEnd(String fileName, long totalBytes, String md5) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(256);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(TRANSFER_END);
        dos.writeUTF(fileName);
        dos.writeLong(totalBytes);
        dos.writeUTF(md5 == null ? "" : md5);
        dos.flush();
        return bos.toByteArray();
    }

    public static byte[] control(int type) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(16);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(type);
        dos.flush();
        return bos.toByteArray();
    }

    public static byte[] seek(boolean absolute, long millis) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(32);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(SEEK);
        dos.writeByte(absolute ? 1 : 0);
        dos.writeLong(millis);
        dos.flush();
        return bos.toByteArray();
    }

    public static byte[] hello(int version) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(16);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(HELLO);
        dos.writeInt(version);
        dos.flush();
        return bos.toByteArray();
    }

    public static byte[] needFile(String fileName) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(256);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(NEED_FILE);
        dos.writeUTF(fileName);
        dos.flush();
        return bos.toByteArray();
    }

    public static byte[] ack(String fileName, int resultCode) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(256);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(ACK);
        dos.writeUTF(fileName);
        dos.writeInt(resultCode);
        dos.flush();
        return bos.toByteArray();
    }
}
