package com.stilltune.tuner;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Process;

final class AudioInput {
    interface Listener { void onPitch(double hz); void onError(String message); }
    private final Listener listener;
    private volatile boolean active = true;
    private final Object lock = new Object();
    private AudioRecord recorder;
    AudioInput(Listener listener) { this.listener = listener; }
    void start() { new Thread(this::run, "StillTune-audio").start(); }
    void stop() {
        active = false;
        synchronized (lock) {
            if (recorder != null) try { recorder.stop(); } catch (RuntimeException ignored) {}
        }
    }
    private void run() {
        AudioRecord local = null;
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
            int rate = 44100;
            for (int candidate : new int[]{44100, 48000}) {
                int min = AudioRecord.getMinBufferSize(candidate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                if (min <= 0) continue;
                for (int source : new int[]{MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC}) {
                    try {
                        local = new AudioRecord(source, candidate, AudioFormat.CHANNEL_IN_MONO,
                                AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 2, PitchDetector.FRAME * 4));
                        if (local.getState() == AudioRecord.STATE_INITIALIZED) break;
                        local.release(); local = null;
                    } catch (RuntimeException ex) { if (local != null) local.release(); local = null; }
                }
                if (local != null) { rate = candidate; break; }
            }
            if (local == null) throw new IllegalStateException("No microphone input");
            synchronized (lock) {
                if (!active) return;
                recorder = local; local.startRecording();
                if (local.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException("Microphone unavailable");
            }
            PitchDetector detector = new PitchDetector(rate);
            short[] frame = new short[PitchDetector.FRAME];
            int hop = 2048, filled = 0;
            while (active) {
                int read = local.read(frame, filled, frame.length - filled);
                if (read < 0) { if (active) throw new IllegalStateException("Audio read failed"); break; }
                if (read == 0) continue;
                filled += read;
                if (filled == frame.length) {
                    double hz = detector.detect(frame);
                    if (active) listener.onPitch(hz);
                    System.arraycopy(frame, hop, frame, 0, frame.length - hop);
                    filled = frame.length - hop;
                }
            }
        } catch (Exception e) {
            if (active) listener.onError("Microphone unavailable. Tap to retry.");
        } finally {
            synchronized (lock) {
                if (local != null) {
                    try { local.stop(); } catch (RuntimeException ignored) {}
                    local.release();
                }
                recorder = null;
            }
        }
    }
}
