package com.mscs.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 彩蛋音乐远程拉取测试（本地起 HTTP 服务模拟仓库）。
 */
class RemoteTrackTest {

    private static final byte[] PAYLOAD = "fake-mp3-bytes-\u6f6e\u6c50".getBytes(StandardCharsets.UTF_8);

    private HttpServer server;
    private String base;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/tide.b64", exchange -> {
            byte[] out = Base64.getMimeEncoder(76, new byte[]{'\n'}).encode(PAYLOAD);
            exchange.sendResponseHeaders(200, out.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(out);
            }
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void 拉取并解码音频(@TempDir Path dir) throws Exception {
        File target = new File(dir.toFile(), "tide.mp3");
        File result = RemoteTrack.fetchFromUrls(new String[]{ base + "tide.b64" }, target).get();
        assertEquals(target.getAbsolutePath(), result.getAbsolutePath());
        assertArrayEquals(PAYLOAD, Files.readAllBytes(result.toPath()));
    }

    @Test
    void 首选源失败时回退到备用源(@TempDir Path dir) throws Exception {
        File target = new File(dir.toFile(), "tide.mp3");
        File result = RemoteTrack.fetchFromUrls(
                new String[]{ base + "missing.b64", base + "tide.b64" }, target).get();
        assertArrayEquals(PAYLOAD, Files.readAllBytes(result.toPath()));
    }

    @Test
    void 全部源不可用时抛出异常(@TempDir Path dir) {
        File target = new File(dir.toFile(), "tide.mp3");
        ExecutionException error = assertThrows(ExecutionException.class,
                () -> RemoteTrack.fetchFromUrls(new String[]{ base + "missing.b64" }, target).get());
        assertTrue(error.getCause().getMessage().contains("所有源均不可用"));
    }

    @Test
    void 地址顺序为镜像优先源站兜底() {
        String[] urls = RemoteTrack.urls("tide");
        assertEquals(2, urls.length);
        assertTrue(urls[0].startsWith(RemoteTrack.MIRROR_PREFIX));
        assertTrue(urls[0].contains("raw.githubusercontent.com"));
        assertTrue(urls[0].endsWith("/tide.b64"));
        assertTrue(urls[1].startsWith("https://raw.githubusercontent.com/"));
    }

    @Test
    void 带换行的Base64同样可以解码() {
        byte[] encoded = Base64.getMimeEncoder(76, new byte[]{'\n'}).encode(PAYLOAD);
        assertArrayEquals(PAYLOAD, RemoteTrack.decodeBase64(encoded));
    }
}
