package com.mscs.server;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 二进制分块下发器：不转 Base64，按 <=24KB 分块，单槽位覆盖。
 * 玩家收到新 PLAY / STOP 或退出时，立即取消旧传输，防止旧歌块污染新歌。
 * 每 tick 每个玩家最多发 4 块，与 Bukkit 插件版节流策略一致。
 */
public final class TransferManager {
    private static final int CHUNKS_PER_TICK = 4;

    private final MscsServer server;
    private final Map<UUID, TransferJob> active = new ConcurrentHashMap<>();

    public TransferManager(MscsServer server) {
        this.server = server;
    }

    public void cancel(UUID uuid) {
        TransferJob job = active.remove(uuid);
        if (job != null) job.cancelled = true;
    }

    public void cancelAll() {
        for (UUID uuid : active.keySet()) cancel(uuid);
    }

    public void start(UUID uuid, String fileName, File file) {
        cancel(uuid);
        TransferJob job = new TransferJob(uuid, fileName);
        active.put(uuid, job);

        server.adapter().runAsync(() -> {
            byte[] data;
            try {
                data = Files.readAllBytes(file.toPath());
            } catch (IOException e) {
                server.warn("读取音乐文件失败: " + file + " -> " + e.getMessage());
                active.remove(uuid, job);
                return;
            }
            if (job.cancelled) return;
            job.data = data;
            job.md5 = md5Hex(data);
            job.totalChunks = Math.max(1, (data.length + Protocol.CHUNK_SIZE - 1) / Protocol.CHUNK_SIZE);
            job.ready = true;
        });
    }

    /** 每个服务端 tick 调用一次，推进所有待发送分块 */
    public void tick() {
        if (active.isEmpty()) return;
        for (TransferJob job : new ArrayList<>(active.values())) {
            if (job.cancelled || !job.ready) continue;
            if (!server.adapter().isOnline(job.uuid)) {
                active.remove(job.uuid, job);
                continue;
            }
            int sent = 0;
            for (int i = job.nextIndex; i < job.totalChunks && sent < CHUNKS_PER_TICK; i++, sent++) {
                int offset = i * Protocol.CHUNK_SIZE;
                int length = Math.min(Protocol.CHUNK_SIZE, job.data.length - offset);
                try {
                    server.send(job.uuid, Protocol.dataChunk(job.fileName, job.totalChunks, i, job.data, offset, length));
                } catch (IOException e) {
                    server.warn("分块发送失败: " + e.getMessage());
                    active.remove(job.uuid, job);
                    job.cancelled = true;
                    return;
                }
            }
            job.nextIndex += sent;
            if (job.nextIndex < job.totalChunks) continue;
            try {
                server.send(job.uuid, Protocol.transferEnd(job.fileName, job.data.length, job.md5));
            } catch (IOException e) {
                server.warn("传输结束包发送失败: " + e.getMessage());
            }
            active.remove(job.uuid, job);
        }
    }

    private static String md5Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    private static final class TransferJob {
        final UUID uuid;
        final String fileName;
        volatile boolean cancelled;
        volatile boolean ready;
        byte[] data;
        String md5;
        int totalChunks;
        int nextIndex;

        TransferJob(UUID uuid, String fileName) {
            this.uuid = uuid;
            this.fileName = fileName;
        }
    }
}
