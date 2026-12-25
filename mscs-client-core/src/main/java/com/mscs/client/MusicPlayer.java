package com.mscs.client;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;

/**
 * JLayer MP3 解码 + Java Sound 播放（不走 MC 声音系统）。
 * 支持暂停/继续/停止/相对与绝对 seek；采样率与声道从解码帧动态获取。
 * seek 通过 RandomAccessFile 定位后重建解码链，不需要额外缓存文件。
 */
public final class MusicPlayer {
    private final Object lock = new Object();
    private volatile Thread worker;
    private volatile SourceDataLine line;
    private volatile boolean stopped = true;
    private volatile boolean paused = false;
    private volatile File currentFile;
    private volatile long elapsedMs = 0;
    private volatile int currentFreq = -1;
    private volatile int currentChannels = -1;
    private volatile String lastError = null;
    private volatile Runnable onFinished = null;

    public void setOnFinished(Runnable callback) { this.onFinished = callback; }

    public boolean isPlaying() { return worker != null && worker.isAlive() && !stopped; }
    public boolean isPaused() { return paused; }
    public long getElapsedMs() { return elapsedMs; }
    public File getCurrentFile() { return currentFile; }
    public String getLastError() { return lastError; }

    public void play(File file, long startMs) {
        stop();
        synchronized (lock) {
            stopped = false;
            paused = false;
            currentFile = file;
            elapsedMs = Math.max(0, startMs);
            lastError = null;
        }
        Thread t = new Thread(() -> decodeLoop(file, Math.max(0, startMs)), "MSCS-Decoder");
        t.setDaemon(true);
        worker = t;
        t.start();
    }

    public void pause() {
        synchronized (lock) {
            if (stopped || paused) return;
            paused = true;
            SourceDataLine l = line;
            if (l != null) {
                l.stop();
                l.flush();
            }
        }
    }

    public void resume() {
        synchronized (lock) {
            if (stopped || !paused) return;
            paused = false;
            SourceDataLine l = line;
            if (l != null) l.start();
            lock.notifyAll();
        }
    }

    public void stop() {
        Thread t;
        synchronized (lock) {
            stopped = true;
            paused = false;
            t = worker;
            SourceDataLine l = line;
            line = null;
            currentFreq = -1;
            currentChannels = -1;
            if (l != null) {
                try { l.stop(); l.flush(); l.close(); } catch (Exception ignored) {}
            }
            lock.notifyAll();
        }
        if (t != null && t != Thread.currentThread()) {
            try { t.join(2000); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
    }

    /** 相对或绝对跳转；通过重新定位文件并重启解码链实现 */
    public void seek(boolean absolute, long millis) {
        File file = currentFile;
        if (file == null || !file.isFile()) return;
        long target = absolute ? millis : Math.max(0, elapsedMs + millis);
        boolean wasPaused = paused;
        stop();
        synchronized (lock) {
            stopped = false;
            paused = wasPaused;
            currentFile = file;
            elapsedMs = target;
        }
        Thread t = new Thread(() -> decodeLoop(file, target), "MSCS-Decoder");
        t.setDaemon(true);
        worker = t;
        t.start();
    }

    private void decodeLoop(File file, long startMs) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            if (startMs > 0) {
                seekToFilePosition(raf, file, startMs);
            }
            Bitstream bitstream = new Bitstream(new RafInputStream(raf));
            Decoder decoder = new Decoder();
            long timeMs = startMs;

            while (!stopped) {
                synchronized (lock) {
                    while (paused && !stopped) lock.wait();
                }
                if (stopped) break;

                Header header = bitstream.readFrame();
                if (header == null) break; // 播放结束

                SampleBuffer sampleBuffer = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                short[] samples = sampleBuffer.getBuffer();
                int len = sampleBuffer.getBufferLength();
                int freq = sampleBuffer.getSampleFrequency();
                int channels = sampleBuffer.getChannelCount();
                bitstream.closeFrame();
                timeMs += header.ms_per_frame();
                elapsedMs = timeMs;

                if (len <= 0 || freq <= 0 || channels <= 0) continue;
                ensureLine(freq, channels);
                SourceDataLine l = line;
                if (l == null || stopped) break;

                byte[] pcm = toLittleEndian(samples, len);
                l.write(pcm, 0, pcm.length);
            }
            if (!stopped) {
                Runnable cb = onFinished;
                if (cb != null) cb.run();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            lastError = e.toString();
        } finally {
            SourceDataLine l;
            synchronized (lock) {
                l = line;
                line = null;
            }
            if (l != null) {
                try { l.stop(); l.flush(); l.close(); } catch (Exception ignored) {}
            }
        }
    }

    /** 按首帧码率估算字节偏移，再向前退一点由 Bitstream 自动同步到帧头 */
    private static void seekToFilePosition(RandomAccessFile raf, File file, long targetMs) throws IOException {
        long total = raf.length();
        if (total <= 0) return;
        long bitrate = 128000;
        try (InputStream is = new FileInputStream(file)) {
            Bitstream bs = new Bitstream(is);
            Header h = bs.readFrame();
            if (h != null) bitrate = h.bitrate() * 1000L;
            bs.close();
        } catch (Exception ignored) {
        }
        long estimatedDurationMs = total * 8L * 1000L / Math.max(1, bitrate);
        long offset = total * Math.min(targetMs, estimatedDurationMs) / Math.max(1, estimatedDurationMs);
        raf.seek(Math.max(0, offset - 4096));
    }

    private void ensureLine(int freq, int channels) throws LineUnavailableException {
        if (line != null && line.isOpen() && currentFreq == freq && currentChannels == channels) return;
        SourceDataLine old = line;
        if (old != null) {
            try { old.stop(); old.flush(); old.close(); } catch (Exception ignored) {}
        }
        AudioFormat fmt = new AudioFormat(freq, 16, channels, true, false);
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
        SourceDataLine next = (SourceDataLine) AudioSystem.getLine(info);
        next.open(fmt, Math.max(4096, freq * 2 * channels / 4)); // 0.25s 缓冲
        next.start();
        synchronized (lock) {
            line = next;
            currentFreq = freq;
            currentChannels = channels;
            if (paused) next.stop();
        }
    }

    /** JLayer 输出 short[] PCM；16bit 线性 PCM 要求小端 byte[] */
    private static byte[] toLittleEndian(short[] s, int len) {
        byte[] b = new byte[len * 2];
        for (int i = 0; i < len; i++) {
            int v = s[i] & 0xFFFF;
            b[i * 2] = (byte) (v & 0xFF);
            b[i * 2 + 1] = (byte) (v >> 8);
        }
        return b;
    }

    /** 把 RandomAccessFile 包装成 InputStream，供 Bitstream 读取 */
    private static final class RafInputStream extends InputStream {
        private final RandomAccessFile raf;
        RafInputStream(RandomAccessFile raf) { this.raf = raf; }
        @Override public int read() throws IOException { return raf.read(); }
        @Override public int read(byte[] b, int off, int len) throws IOException { return raf.read(b, off, len); }
        @Override public long skip(long n) throws IOException { return raf.skipBytes((int) Math.min(n, Integer.MAX_VALUE)); }
    }
}
