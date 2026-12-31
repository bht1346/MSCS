package com.mscs.server;

import com.mscs.client.ClientProtocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.junit.jupiter.api.Assertions.*;

class ServerCoreTest {

    @TempDir Path temp;

    @Test
    void protocolMatchesClientAndPluginByteForByte() throws IOException {
        byte[] sample = new byte[64];
        for (int i = 0; i < sample.length; i++) sample[i] = (byte) (i * 7 + 3);

        assertArrayEquals(ClientProtocol.hello(), Protocol.hello(Protocol.VERSION));
        assertArrayEquals(ClientProtocol.needFile("潮汐.mp3"), Protocol.needFile("潮汐.mp3"));
        assertArrayEquals(ClientProtocol.ack("潮汐.mp3", 2), Protocol.ack("潮汐.mp3", 2));
        assertArrayEquals(com.mscs.plugin.Protocol.play("潮汐.mp3"), Protocol.play("潮汐.mp3"));
        assertArrayEquals(com.mscs.plugin.Protocol.dataChunk("潮汐.mp3", 3, 1, sample, 12, 40),
                Protocol.dataChunk("潮汐.mp3", 3, 1, sample, 12, 40));
        assertArrayEquals(com.mscs.plugin.Protocol.transferEnd("潮汐.mp3", 123456L, "abcdef"),
                Protocol.transferEnd("潮汐.mp3", 123456L, "abcdef"));
        assertArrayEquals(com.mscs.plugin.Protocol.control(Protocol.STOP), Protocol.control(Protocol.STOP));
        assertArrayEquals(com.mscs.plugin.Protocol.seek(true, 30000L), Protocol.seek(true, 30000L));

        assertEquals(ClientProtocol.CHANNEL, Protocol.CHANNEL);
        assertEquals(ClientProtocol.VERSION, Protocol.VERSION);
        assertEquals(ClientProtocol.CHUNK_SIZE, Protocol.CHUNK_SIZE);
    }

    @Test
    void songLibraryScansMp3Only() throws IOException {
        File dir = temp.resolve("songs").toFile();
        assertTrue(dir.mkdirs());
        Files.write(dir.toPath().resolve("潮汐.mp3"), new byte[10]);
        Files.write(dir.toPath().resolve("readme.txt"), new byte[10]);
        Files.write(dir.toPath().resolve("empty.mp3"), new byte[0]);

        SongLibrary lib = new SongLibrary(dir);
        assertTrue(lib.refreshIfChanged());
        assertEquals(Set.of("潮汐", "empty"), Set.copyOf(lib.names()));
        assertFalse(lib.refreshIfChanged());
        assertEquals(10, lib.get("潮汐").length());
    }

    @Test
    void permissionsPersistSwitchesAndOpLevel() {
        File cfg = temp.resolve("permissions.yml").toFile();
        FakeAdapter adapter = new FakeAdapter(temp.resolve("config-perm").toFile());
        Permissions p = new Permissions(cfg);
        assertEquals(4, p.getLevel(actor(adapter, "admin", true)));
        assertEquals(0, p.getLevel(actor(adapter, "guest", false)));
        assertTrue(p.isAllowed(0));

        assertTrue(p.setSwitch("player", false));
        assertFalse(p.isAllowed(0));
        assertTrue(p.canChangeSwitch(actor(adapter, "admin", true)));
        assertFalse(p.canChangeSwitch(actor(adapter, "guest", false)));

        Permissions reloaded = new Permissions(cfg);
        assertFalse(reloaded.isAllowed(0));
        assertTrue(reloaded.isAllowed(1));
    }

    @Test
    void transferSplitsIntoChunksAndCancelsOnDisconnect() throws IOException {
        FakeAdapter adapter = new FakeAdapter(temp.resolve("config").toFile());
        MscsServer server = new MscsServer(adapter, adapter.configDir);
        server.init();
        UUID uuid = UUID.randomUUID();
        adapter.online.put(uuid, "Steve");
        server.handle(uuid, "Steve", Protocol.hello(Protocol.VERSION));
        assertTrue(server.isCapable(uuid));

        byte[] data = new byte[Protocol.CHUNK_SIZE * 2 + 100];
        for (int i = 0; i < data.length; i++) data[i] = (byte) (i % 251);
        Files.write(adapter.configDir.toPath().resolve("songs/big.mp3"), data);
        server.library().refreshIfChanged();

        server.handle(uuid, "Steve", Protocol.needFile("big"));
        adapter.drainAsync();
        // 3 块，每 tick 最多 4 块：1 tick 发完 3 块 + TRANSFER_END
        server.tick();
        List<byte[]> packets = adapter.sent.get(uuid);
        assertEquals(4, packets.size());
        for (int i = 0; i < 3; i++) {
            try (var dis = Protocol.reader(packets.get(i))) {
                assertEquals(Protocol.DATA_CHUNK, dis.readInt());
                assertEquals("big", dis.readUTF());
                assertEquals(3, dis.readInt());
                assertEquals(i, dis.readInt());
                int len = dis.readInt();
                byte[] chunk = new byte[len];
                dis.readFully(chunk);
                assertArrayEquals(java.util.Arrays.copyOfRange(data, i * Protocol.CHUNK_SIZE, i * Protocol.CHUNK_SIZE + len), chunk);
            }
        }
        try (var dis = Protocol.reader(packets.get(3))) {
            assertEquals(Protocol.TRANSFER_END, dis.readInt());
            assertEquals("big", dis.readUTF());
            assertEquals(data.length, dis.readLong());
            assertFalse(dis.readUTF().isEmpty());
        }

        server.onDisconnect(uuid);
        assertFalse(server.isCapable(uuid));
        server.shutdown();
    }

    @Test
    void commandsHonorOpAndLevelSwitches() throws IOException {
        FakeAdapter adapter = new FakeAdapter(temp.resolve("config").toFile());
        MscsServer server = new MscsServer(adapter, adapter.configDir);
        server.init();
        Files.write(adapter.configDir.toPath().resolve("songs/song.mp3"), new byte[8]);
        server.library().refreshIfChanged();

        UUID opUuid = UUID.randomUUID();
        UUID guestUuid = UUID.randomUUID();
        adapter.online.put(opUuid, "Admin");
        adapter.online.put(guestUuid, "Guest");
        server.handle(opUuid, "Admin", Protocol.hello(Protocol.VERSION));
        server.handle(guestUuid, "Guest", Protocol.hello(Protocol.VERSION));

        CommandCore cmd = new CommandCore(server);
        cmd.execute(actor(adapter, "Admin", true), new String[]{"play", "song", "@a"});
        adapter.drainAsync();
        server.tick();
        assertEquals(List.of("song"), server.library().names());
        assertEquals(1, adapter.sent.get(opUuid).size());   // PLAY（客户端未发 NEED_FILE 故无分块）
        assertEquals(1, adapter.sent.get(guestUuid).size());

        cmd.execute(actor(adapter, "Guest", false), new String[]{"st", "player", "false"});
        assertTrue(adapter.messages.stream().anyMatch(m -> m.contains("没有权限")));
        cmd.execute(actor(adapter, "Admin", true), new String[]{"st", "player", "false"});
        assertFalse(server.permissions().isAllowed(0));

        cmd.execute(actor(adapter, "Guest", false), new String[]{"play", "song"});
        assertTrue(adapter.messages.stream().anyMatch(m -> m.contains("没有音乐指令权限")));

        assertTrue(cmd.suggest(actor(adapter, "Admin", true), new String[]{"play", "so"}).contains("song"));
        assertTrue(cmd.suggest(actor(adapter, "Admin", true), new String[]{"play", "song", "@"}).contains("@a"));
        server.shutdown();
    }

    private static Actor actor(FakeAdapter adapter, String name, boolean isOp) {
        return new Actor() {
            @Override public UUID uuid() { return null; }
            @Override public String name() { return name; }
            @Override public boolean isOp() { return isOp; }
            @Override public void message(String text) { adapter.messages.add(text); }
        };
    }

    private static final class FakeAdapter implements ServerAdapter {
        final File configDir;
        final Map<UUID, String> online = new HashMap<>();
        final Map<UUID, List<byte[]>> sent = new HashMap<>();
        final List<String> messages = new ArrayList<>();
        final ConcurrentLinkedQueue<Runnable> pendingAsync = new ConcurrentLinkedQueue<>();

        FakeAdapter(File configDir) { this.configDir = configDir; }

        @Override public void send(UUID player, byte[] payload) {
            sent.computeIfAbsent(player, k -> new ArrayList<>()).add(payload);
        }
        @Override public boolean isOnline(UUID player) { return online.containsKey(player); }
        @Override public Collection<PlayerInfo> onlinePlayers() {
            List<PlayerInfo> out = new ArrayList<>();
            online.forEach((u, n) -> out.add(new PlayerInfo(u, n)));
            return out;
        }
        @Override public void runAsync(Runnable task) { pendingAsync.add(task); }
        void drainAsync() { Runnable r; while ((r = pendingAsync.poll()) != null) r.run(); }
        @Override public void log(String message) { messages.add(message); }
        @Override public void warn(String message) { messages.add("WARN:" + message); }
    }
}
