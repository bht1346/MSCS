package com.mscs.plugin;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 二进制分块下发器：不转 Base64，按 <=24KB 分块，单槽位覆盖。
 * 玩家收到新 PLAY / STOP 或退出时，立即取消旧传输，防止旧歌块污染新歌。
 */
public final class TransferManager {
    private static final int CHUNKS_PER_TICK = 4;

    private final MscsPlugin plugin;
    private final Map<UUID, TransferJob> active = new ConcurrentHashMap<>();

    public TransferManager(MscsPlugin plugin) {
        this.plugin = plugin;
    }

    public void cancel(UUID uuid) {
        TransferJob job = active.remove(uuid);
        if (job != null) job.cancelled = true;
    }

    public void cancelAll() {
        for (UUID uuid : active.keySet()) cancel(uuid);
    }

    public void start(Player player, String fileName, File file) {
        cancel(player.getUniqueId());
        TransferJob job = new TransferJob(player.getUniqueId(), fileName);
        active.put(player.getUniqueId(), job);

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            byte[] data;
            try {
                data = Files.readAllBytes(file.toPath());
            } catch (IOException e) {
                plugin.getLogger().warning("读取音乐文件失败: " + file + " -> " + e.getMessage());
                active.remove(player.getUniqueId(), job);
                return;
            }
            if (job.cancelled) return;
            String md5 = md5Hex(data);
            int totalChunks = Math.max(1, (data.length + Protocol.CHUNK_SIZE - 1) / Protocol.CHUNK_SIZE);
            job.data = data;
            job.md5 = md5;
            job.totalChunks = totalChunks;

            Bukkit.getScheduler().runTask(plugin, () -> sendChunks(player, job, 0));
        });
    }

    private void sendChunks(Player player, TransferJob job, int startIndex) {
        if (job.cancelled || !player.isOnline()) {
            active.remove(player.getUniqueId(), job);
            return;
        }
        int sent = 0;
        for (int i = startIndex; i < job.totalChunks && sent < CHUNKS_PER_TICK; i++, sent++) {
            int offset = i * Protocol.CHUNK_SIZE;
            int length = Math.min(Protocol.CHUNK_SIZE, job.data.length - offset);
            try {
                plugin.send(player, Protocol.dataChunk(job.fileName, job.totalChunks, i, job.data, offset, length));
            } catch (IOException e) {
                plugin.getLogger().warning("分块发送失败: " + e.getMessage());
                active.remove(player.getUniqueId(), job);
                return;
            }
        }
        int next = startIndex + sent;
        if (next < job.totalChunks) {
            Bukkit.getScheduler().runTask(plugin, () -> sendChunks(player, job, next));
        } else {
            try {
                plugin.send(player, Protocol.transferEnd(job.fileName, job.data.length, job.md5));
            } catch (IOException e) {
                plugin.getLogger().warning("传输结束包发送失败: " + e.getMessage());
            }
            active.remove(player.getUniqueId(), job);
        }
    }

    private static String md5Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    private static final class TransferJob {
        final UUID uuid;
        final String fileName;
        volatile boolean cancelled;
        byte[] data;
        String md5;
        int totalChunks;

        TransferJob(UUID uuid, String fileName) {
            this.uuid = uuid;
            this.fileName = fileName;
        }
    }
}
