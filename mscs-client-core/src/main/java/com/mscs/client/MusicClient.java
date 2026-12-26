package com.mscs.client;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;

/**
 * 客户端协调器：本地优先播放、分块重组、单槽位缓冲、控制指令执行。
 * 由 Forge / Fabric 模组提供发包回调与日志回调。
 */
public final class MusicClient {
    public interface Sender {
        void sendToServer(byte[] payload);
        default void log(String message) {}
        default void chat(String message) {}
        /** 把任务调度回客户端主线程（网络回调里播放音频必须走这里） */
        default void runOnClientThread(Runnable task) { task.run(); }
    }

    private final LocalLibrary library;
    private final MusicPlayer player;
    private final Sender sender;
    private Transfer transfer;

    public MusicClient(File gameDir, Sender sender) {
        this.library = new LocalLibrary(gameDir);
        this.player = new MusicPlayer();
        this.sender = sender;
        this.player.setOnFinished(this::cleanupBuffer);
    }

    public LocalLibrary library() { return library; }
    public MusicPlayer player() { return player; }

    /** 转发一条聊天提示（如彩蛋触发语）到玩家聊天栏 */
    public void notifyChat(String message) { sender.chat(message); }

    /** 转发一条日志（仅记录，不打扰玩家） */
    public void notifyLog(String message) { sender.log(message); }

    /**
     * 拉取并播放彩蛋音乐：音频存在公开仓库，运行时下载，不占用模组 jar 体积。
     * 下载在后台线程进行，播放回调切回客户端主线程。
     *
     * @param trackId 仓库中的曲目标识
     * @param hint    播放前给玩家的提示语
     */
    public void playRemoteTrack(String trackId, String hint) {
        File target = new File(library.getTmpDir(), trackId + ".mp3");
        sender.log("正在拉取彩蛋音乐: " + trackId);
        RemoteTrack.fetch(trackId, target).whenComplete((file, error) -> {
            if (error != null) {
                sender.log("拉取彩蛋音乐失败: " + error.getMessage());
                return;
            }
            sender.runOnClientThread(() -> {
                try {
                    if (hint != null && !hint.isEmpty()) sender.chat(hint);
                    player.play(file, 0);
                } catch (RuntimeException e) {
                    sender.log("播放彩蛋音乐失败: " + e.getMessage());
                }
            });
        });
    }

    public void sendHello() {
        try {
            sender.sendToServer(ClientProtocol.hello());
        } catch (IOException e) {
            sender.log("发送 HELLO 失败: " + e.getMessage());
        }
    }

    public void onServerPacket(byte[] payload) {
        ClientProtocol.Packet packet;
        try {
            packet = ClientProtocol.decode(payload);
        } catch (IOException e) {
            sender.log("解码服务端音乐包失败: " + e.getMessage());
            return;
        }
        if (packet instanceof ClientProtocol.Play play) {
            handlePlay(play.fileName());
        } else if (packet instanceof ClientProtocol.Chunk chunk) {
            handleChunk(chunk);
        } else if (packet instanceof ClientProtocol.TransferEnd end) {
            handleTransferEnd(end);
        } else if (packet instanceof ClientProtocol.Pause) {
            player.pause();
        } else if (packet instanceof ClientProtocol.Resume) {
            player.resume();
        } else if (packet instanceof ClientProtocol.Stop) {
            cancelTransfer();
            player.stop();
            cleanupBuffer();
        } else if (packet instanceof ClientProtocol.SeekCmd seek) {
            player.seek(seek.absolute(), seek.millis());
        }
    }

    private void handlePlay(String fileName) {
        cancelTransfer();
        player.stop();
        cleanupBuffer();
        File local = library.find(fileName);
        if (local != null) {
            player.play(local, 0);
            sendAck(fileName, ClientProtocol.ACK_OK);
            return;
        }
        // 本地没有该文件，向服务端请求分块下发
        transfer = new Transfer(fileName);
        sendAck(fileName, ClientProtocol.ACK_NO_LOCAL_FILE);
        try {
            sender.sendToServer(ClientProtocol.needFile(fileName));
            sender.chat("[MSCS] 本地无此曲，正在接收服务器音乐: " + fileName);
        } catch (IOException e) {
            cancelTransfer();
            sender.log("请求音乐文件失败: " + e.getMessage());
        }
    }

    private void handleChunk(ClientProtocol.Chunk chunk) {
        Transfer t = transfer;
        if (t == null || !t.fileName.equals(chunk.fileName())) return;
        if (chunk.index() < 0 || chunk.index() >= chunk.totalChunks()) return;
        if (t.totalChunks < 0) t.totalChunks = chunk.totalChunks();
        t.chunks.put(chunk.index(), chunk.data());
    }

    private void handleTransferEnd(ClientProtocol.TransferEnd end) {
        Transfer t = transfer;
        if (t == null || !t.fileName.equals(end.fileName())) return;
        transfer = null;
        File buffer = library.getBufferFile();
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream((int) Math.min(end.totalBytes(), Integer.MAX_VALUE));
            for (int i = 0; i < t.totalChunks; i++) {
                byte[] part = t.chunks.get(i);
                if (part == null) throw new IOException("缺失分块 " + i);
                bos.write(part);
            }
            byte[] data = bos.toByteArray();
            if (end.totalBytes() > 0 && data.length != end.totalBytes()) {
                throw new IOException("长度校验失败: 期望 " + end.totalBytes() + " 实际 " + data.length);
            }
            if (end.md5() != null && !end.md5().isEmpty()) {
                String md5 = md5Hex(data);
                if (!md5.equalsIgnoreCase(end.md5())) {
                    throw new IOException("MD5 校验失败");
                }
            }
            // 单槽位覆盖写入；tmp/ 可见且被扫描器排除
            library.getTmpDir().mkdirs();
            Files.write(buffer.toPath(), data);
            player.play(buffer, 0);
            sendAck(end.fileName(), ClientProtocol.ACK_OK);
        } catch (IOException e) {
            sender.log("音乐传输失败: " + e.getMessage());
            cleanupBuffer();
            sendAck(end.fileName(), ClientProtocol.ACK_TRANSFER_FAILED);
            sender.chat("[MSCS] 音乐接收失败: " + e.getMessage());
        }
    }

    public void cancelTransfer() {
        transfer = null;
    }

    /** 仅在播放器已停止或自然播完时调用；单槽位缓冲与彩蛋临时文件播完即删 */
    public void cleanupBuffer() {
        File buffer = library.getBufferFile();
        if (buffer.exists()) buffer.delete();
        for (String trackId : RemoteTrack.TRACK_IDS) {
            File egg = new File(library.getTmpDir(), trackId + ".mp3");
            if (egg.exists()) egg.delete();
        }
    }

    public void onDisconnect() {
        cancelTransfer();
        player.stop();
        cleanupBuffer();
    }

    private void sendAck(String fileName, int resultCode) {
        try {
            sender.sendToServer(ClientProtocol.ack(fileName, resultCode));
        } catch (IOException e) {
            sender.log("发送 ACK 失败: " + e.getMessage());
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

    private static final class Transfer {
        final String fileName;
        int totalChunks = -1;
        final Map<Integer, byte[]> chunks = new HashMap<>();

        Transfer(String fileName) {
            this.fileName = fileName;
        }
    }
}
