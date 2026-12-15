package com.vivanetpay.voice;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.ByteArrayInputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Reproduce audio en memoria (WAV o PCM) con javax.sound y espera a que termine. */
final class AudioPlayer {
    private AudioPlayer() {
    }

    /** Reproduce un archivo WAV completo (bytes). */
    static void playWav(byte[] wav, int volume) throws SpeechEngine.SpeechException {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
            play(in, volume);
        } catch (SpeechEngine.SpeechException e) {
            throw e;
        } catch (Exception e) {
            throw new SpeechEngine.SpeechException("No se pudo reproducir el audio: " + e.getClass().getSimpleName(), e);
        }
    }

    /** Reproduce PCM 16 bits mono con signo, little-endian. */
    static void playPcm(byte[] pcm, float sampleRate, int volume) throws SpeechEngine.SpeechException {
        AudioFormat f = new AudioFormat(sampleRate, 16, 1, true, false);
        try (AudioInputStream in = new AudioInputStream(new ByteArrayInputStream(pcm), f, pcm.length / 2)) {
            play(in, volume);
        } catch (SpeechEngine.SpeechException e) {
            throw e;
        } catch (Exception e) {
            throw new SpeechEngine.SpeechException("No se pudo reproducir el sonido: " + e.getClass().getSimpleName(), e);
        }
    }

    private static void play(AudioInputStream in, int volume) throws Exception {
        long frames = in.getFrameLength();
        float rate = in.getFormat().getFrameRate();
        long maxMs = frames > 0 && rate > 0 ? (long) (frames * 1000 / rate) + 3000 : 60_000;
        try (Clip clip = AudioSystem.getClip()) {
            clip.open(in);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float v = Math.max(1, Math.min(100, volume)) / 100f;
                float db = (float) (20 * Math.log10(v));
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
            }
            CountDownLatch done = new CountDownLatch(1);
            clip.addLineListener(e -> {
                if (e.getType() == LineEvent.Type.STOP) {
                    done.countDown();
                }
            });
            clip.start();
            if (!done.await(maxMs, TimeUnit.MILLISECONDS)) {
                clip.stop();
            }
        }
    }
}
