package com.mscs.plugin;

import com.mscs.client.ClientProtocol;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 三端协议一致性测试。
 * 服务端 Protocol 与客户端 ClientProtocol 必须逐字节一致：
 * 任何一端改了包格式，这个测试就会红。
 */
class ProtocolTest {

    private static final String FILE_NAME = "过年歌曲 测试.mp3";

    @Test
    void 通道名三端一致() throws Exception {
        assertEquals("mscs:main", Protocol.CHANNEL);
        assertEquals(Protocol.CHANNEL, ClientProtocol.CHANNEL);
    }

    @Test
    void 服务端到客户端_播放包() throws Exception {
        ClientProtocol.Packet p = ClientProtocol.decode(Protocol.play(FILE_NAME));
        ClientProtocol.Play play = assertInstanceOf(ClientProtocol.Play.class, p);
        assertEquals(FILE_NAME, play.fileName());
    }

    @Test
    void 服务端到客户端_分块包() throws Exception {
        byte[] payload = new byte[100];
        for (int i = 0; i < payload.length; i++) {
            payload[i] = (byte) i;
        }
        ClientProtocol.Packet p = ClientProtocol.decode(Protocol.dataChunk(FILE_NAME, 3, 1, payload, 100));
        ClientProtocol.Chunk chunk = assertInstanceOf(ClientProtocol.Chunk.class, p);
        assertEquals(3, chunk.totalChunks());
        assertEquals(1, chunk.index());
        assertTrue(Arrays.equals(payload, chunk.data()));
    }

    @Test
    void 服务端到客户端_传输结束包() throws Exception {
        ClientProtocol.Packet p = ClientProtocol.decode(Protocol.transferEnd(FILE_NAME, 123456L, "abc123"));
        ClientProtocol.TransferEnd end = assertInstanceOf(ClientProtocol.TransferEnd.class, p);
        assertEquals(123456L, end.totalBytes());
        assertEquals("abc123", end.md5());
    }

    @Test
    void 服务端到客户端_跳转包() throws Exception {
        ClientProtocol.Packet p = ClientProtocol.decode(Protocol.seek(true, 30000L));
        ClientProtocol.SeekCmd seek = assertInstanceOf(ClientProtocol.SeekCmd.class, p);
        assertTrue(seek.absolute());
        assertEquals(30000L, seek.millis());
    }

    @Test
    void 服务端到客户端_控制包() throws Exception {
        assertInstanceOf(ClientProtocol.Pause.class,
                ClientProtocol.decode(Protocol.control(Protocol.PAUSE)));
        assertInstanceOf(ClientProtocol.Resume.class,
                ClientProtocol.decode(Protocol.control(Protocol.RESUME)));
        assertInstanceOf(ClientProtocol.Stop.class,
                ClientProtocol.decode(Protocol.control(Protocol.STOP)));
    }

    @Test
    void 客户端到服务端_握手包() throws Exception {
        DataInputStream in = Protocol.reader(ClientProtocol.hello());
        assertEquals(Protocol.HELLO, in.readInt());
        assertEquals(Protocol.VERSION, in.readInt());
    }

    @Test
    void 客户端到服务端_请求文件包() throws Exception {
        DataInputStream in = Protocol.reader(ClientProtocol.needFile(FILE_NAME));
        assertEquals(Protocol.NEED_FILE, in.readInt());
        assertEquals(FILE_NAME, in.readUTF());
    }

    @Test
    void 客户端到服务端_确认包() throws Exception {
        DataInputStream in = Protocol.reader(ClientProtocol.ack(FILE_NAME, ClientProtocol.ACK_OK));
        assertEquals(Protocol.ACK, in.readInt());
        assertEquals(FILE_NAME, in.readUTF());
        assertEquals(ClientProtocol.ACK_OK, in.readInt());
    }
}
