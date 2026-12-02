package io.github.ichumang.spectral.io;
 
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.File;

/** Reads 16-bit PCM mono WAV files (digital stethoscope export format). */
public final class Wav {

    public record Audio(double[] samples, double sampleRate) {
    }

    private Wav() {
    }

    public static Audio read(File f) throws Exception {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(f)) {
            AudioFormat fmt = in.getFormat();
            if (fmt.getSampleSizeInBits() != 16 || fmt.getChannels() != 1
                    || fmt.getEncoding() != AudioFormat.Encoding.PCM_SIGNED) {
                throw new IllegalArgumentException(f.getName() + ": need 16-bit signed PCM mono, got " + fmt);
            }
            byte[] b = in.readAllBytes();
            double[] x = new double[b.length / 2];
            boolean be = fmt.isBigEndian();
            for (int i = 0; i < x.length; i++) {
                int lo = b[2 * i + (be ? 1 : 0)] & 0xff;
                int hi = b[2 * i + (be ? 0 : 1)];
                x[i] = ((hi << 8) | lo) / 32768.0;
            }
            return new Audio(x, fmt.getSampleRate());
        }
    }
}
