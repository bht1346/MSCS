package com.mscs.client;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * 彩蛋音乐远程仓库。
 *
 * 音频不打包进模组 jar（体积会被放大数百倍），而是以 Base64 文本存放在
 * 公开仓库中。触发彩蛋时优先从镜像站拉取，镜像不可用时回退到源站。
 */
public final class RemoteTrack {
    /** 镜像站前缀，拼接后即为镜像下载地址 */
    public static final String MIRROR_PREFIX = "https://gh-proxy.org/";
    /** 源站：公开仓库中的 Base64 文本 */
    public static final String RAW_BASE = "https://raw.githubusercontent.com/bht1346/yuiy/main/site/easter_egg/";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(60);

    /** 已知的彩蛋曲目标识，与仓库中的 &lt;trackId&gt;.b64 一一对应 */
    public static final String[] TRACK_IDS = { "tide", "spring_newyear" };

    private static volatile HttpClient client;

    private RemoteTrack() { }

    private static HttpClient http() {
        HttpClient c = client;
        if (c == null) {
            synchronized (RemoteTrack.class) {
                c = client;
                if (c == null) {
                    c = HttpClient.newBuilder()
                            .connectTimeout(CONNECT_TIMEOUT)
                            .followRedirects(HttpClient.Redirect.NORMAL)
                            .build();
                    client = c;
                }
            }
        }
        return c;
    }

    /**
     * 拉取指定彩蛋曲目并解码为音频文件。
     *
     * @param trackId 曲目标识（对应仓库中的 &lt;trackId&gt;.b64）
     * @param target  解码后写入的文件
     * @return 异步结果，成功时为已写入的文件
     */
    public static CompletableFuture<File> fetch(String trackId, File target) {
        return fetchFromUrls(urls(trackId), target);
    }

    /** 按给定地址依次尝试，镜像优先、源站兜底 */
    public static CompletableFuture<File> fetchFromUrls(String[] urls, File target) {
        return CompletableFuture.supplyAsync(() -> {
            IOException last = null;
            for (String url : urls) {
                try {
                    byte[] text = download(url);
                    byte[] audio = Base64.getMimeDecoder().decode(text);
                    if (audio.length == 0) {
                        throw new IOException("解码结果为空");
                    }
                    File parent = target.getParentFile();
                    if (parent != null) parent.mkdirs();
                    Files.write(target.toPath(), audio);
                    return target;
                } catch (IOException e) {
                    last = e;
                }
            }
            throw new CompletionException(
                    new IOException("所有源均不可用: " + (last == null ? "未知原因" : last.getMessage())));
        });
    }

    /** 依次尝试的下载地址：镜像站优先，源站兜底 */
    public static String[] urls(String trackId) {
        String raw = RAW_BASE + trackId + ".b64";
        return new String[] { MIRROR_PREFIX + raw, raw };
    }

    private static byte[] download(String url) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", "MSCS-Client")
                .GET()
                .build();
        try {
            HttpResponse<byte[]> response = http().send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() / 100 != 2) {
                throw new IOException("HTTP " + response.statusCode());
            }
            byte[] body = response.body();
            if (body == null || body.length == 0) {
                throw new IOException("响应为空");
            }
            return body;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("下载被中断", e);
        }
    }

    /** 删除已解码的缓存文件 */
    public static void deleteQuietly(File file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException ignored) {
            // 缓存清理失败不影响游戏
        }
    }

    /** 供测试：把文本解码为字节 */
    public static byte[] decodeBase64(byte[] text) {
        return Base64.getMimeDecoder().decode(text);
    }
}
