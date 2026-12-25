package com.mscs.client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * 三端共享通信契约（客户端实现）。
 * 必须与服务端 com.mscs.plugin.Protocol 逐字节一致。
 */
public final class ClientProtocol {
    public static final String CHANNEL = "mscs:main";
    public static final int VERSION = 1;
    public static final int CHUNK_SIZE = 24 * 1024;

    public static final int HELLO = 1;
    public static final int PLAY = 2;
    public static final int NEED_FILE = 3;
    public static final int DATA_CHUNK = 4;
    public static final int TRANSFER_END = 5;
    public static final int PAUSE = 6;
    public static final int RESUME = 7;
    public static final int STOP = 8;
    public static final int SEEK = 9;
    public static final int ACK = 10;

    public static final int ACK_OK = 0;
    public static final int ACK_NO_LOCAL_FILE = 1;
    public static final int ACK_TRANSFER_FAILED = 2;

    private ClientProtocol() {}

    public static byte[] hello() throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(16);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(HELLO);
        dos.writeInt(VERSION);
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

    public static DataInputStream reader(byte[] payload) {
        return new DataInputStream(new ByteArrayInputStream(payload));
    }

    /** 服务端下发包的解码结果 */
    public sealed interface Packet permits
            Play, Chunk, TransferEnd, Pause, Resume, Stop, SeekCmd, Unknown {
        int type();
    }

    public record Play(String fileName) implements Packet { public int type() { return PLAY; } }
    public record Chunk(String fileName, int totalChunks, int index, byte[] data) implements Packet { public int type() { return DATA_CHUNK; } }
    public record TransferEnd(String fileName, long totalBytes, String md5) implements Packet { public int type() { return TRANSFER_END; } }
    public record Pause() implements Packet { public int type() { return PAUSE; } }
    public record Resume() implements Packet { public int type() { return RESUME; } }
    public record Stop() implements Packet { public int type() { return STOP; } }
    public record SeekCmd(boolean absolute, long millis) implements Packet { public int type() { return SEEK; } }
    public record Unknown(int type) implements Packet {}

    public static Packet decode(byte[] payload) throws IOException {
        try (DataInputStream dis = reader(payload)) {
            int type = dis.readInt();
            return switch (type) {
                case PLAY -> new Play(dis.readUTF());
                case DATA_CHUNK -> {
                    String name = dis.readUTF();
                    int total = dis.readInt();
                    int index = dis.readInt();
                    int len = dis.readInt();
                    byte[] data = new byte[len];
                    dis.readFully(data);
                    yield new Chunk(name, total, index, data);
                }
                case TRANSFER_END -> new TransferEnd(dis.readUTF(), dis.readLong(), dis.readUTF());
                case PAUSE -> new Pause();
                case RESUME -> new Resume();
                case STOP -> new Stop();
                case SEEK -> {
                    byte mode = dis.readByte();
                    yield new SeekCmd(mode != 0, dis.readLong());
                }
                default -> new Unknown(type);
            };
        }
    }
}
