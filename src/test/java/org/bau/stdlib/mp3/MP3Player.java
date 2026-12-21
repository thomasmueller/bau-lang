package org.bau.stdlib.mp3;

import java.io.*;
import java.util.Arrays;
import javax.sound.sampled.*;

/**
 * Single-precision MPEG-1/2/2.5 Layer III decoder and command-line player.
 */
public class MP3Player {

    public static void main(String... args) {
        if (args.length == 0 || args.length == 1 && ("-h".equals(args[0]) || "--help".equals(args[0]))) {
            System.out.println("Usage: java ... <file.mp3> [file.mp3 ...]");
            return;
        }
        for (String file : args) {
            try {
                System.out.println("Playing: " + file);
                play(file);
            } catch (IOException | LineUnavailableException | IllegalArgumentException e) {
                System.err.println("Cannot play " + file + ": " + e.getMessage());
                System.exit(1);
            }
        }
    }

    public static void play(String file) throws IOException, LineUnavailableException {
        try (InputStream raw = new BufferedInputStream(new FileInputStream(file), 131072)) {
            InputStream in = input(raw);
            Frame f = Frame.read(in);
            if (f == null) {
                // no complete frame found
                throw new IOException("MP3 error");
            }
            Decoder decoder = new Decoder(f);
            AudioFormat format = new AudioFormat(f.rate, 16, f.channels, true, true);
            SourceDataLine line = (SourceDataLine) AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, format));
            try {
                line.open(format);
                line.start();
                do {
                    byte[] pcm = decoder.decode(f);
                    for (int p = 0; p < pcm.length;) {
                        int n = line.write(pcm, p, pcm.length - p);
                        if (n <= 0) {
                            throw new IOException("Audio output stopped");
                        }
                        p += n;
                    }
                } while ((f = Frame.read(in)) != null);
                line.drain();
            } finally {
                line.close();
            }
        }
    }

    static InputStream input(InputStream in) throws IOException {
        PushbackInputStream p = new PushbackInputStream(in, 10);
        byte[] tag = p.readNBytes(10);
        if (tag.length < 3 || tag[0] != 'I' || tag[1] != 'D' || tag[2] != '3') {
            p.unread(tag);
        } else {
            if (tag.length != 10) {
                // truncated header
                throw new EOFException("ID3v2 error");
            }
            int size = 0;
            for (int i = 6; i < 10; i++) {
                if (tag[i] < 0) {
                    // invalid tag size
                    throw new IOException("ID3v2 error");
                }
                size = size * 128 + tag[i];
            }
            p.skipNBytes(size + (tag[3] == 4 && (tag[5] & 16) != 0 ? 10 : 0));
        }
        return p;
    }

    static final class Frame {
        final int version, rate, channels, mode, extension, band, side, crc, length;
        byte[] data;
        Frame(int h) {
            version = h >>> 19 & 3;
            mode = h >>> 6 & 3;
            extension = h >>> 4 & 3;
            int index = h >>> 10 & 3, shift = version == 3 ? 0 : version == 2 ? 1 : 2;
            rate = new int[] { 44100, 48000, 32000 }[index] >> shift;
            channels = mode == 3 ? 1 : 2;
            band = index + (version == 3 ? 3 : version == 2 ? 0 : 6);
            side = version == 3 ? (channels == 1 ? 17 : 32) : (channels == 1 ? 9 : 17);
            crc = (h & 65536) == 0 ? 2 : 0;
            int kbps = BITRATE[version == 3 ? 1 : 0][h >>> 12 & 15];
            length = (version == 3 ? 144000 : 72000) * kbps / rate + (h >>> 9 & 1);
        }

        static Frame read(InputStream in) throws IOException {
            int h = 0, b;
            while ((b = in.read()) >= 0) {
                h = h << 8 | b;
                if ((h & 0xffe00000) != 0xffe00000 || (h >>> 19 & 3) == 1 || (h >>> 17 & 3) != 1 || (h >>> 10 & 3) == 3
                        || (h >>> 12 & 15) == 0 || (h >>> 12 & 15) == 15) {
                    continue;
                }
                Frame f = new Frame(h);
                if (f.length < 4 + f.crc + f.side) {
                    // invalid frame size
                    throw new IOException("MP3 error");
                }
                f.data = in.readNBytes(f.length - 4);
                if (f.data.length != f.length - 4) {
                    // truncated frame
                    throw new EOFException("MP3 error");
                }
                return f;
            }
            return null;
        }
    }

    static final class Bits {
        final byte[] data;
        int pos, limit;

        Bits(byte[] data) {
            this.data = data;
            limit = data.length * 8;
        }

        int get(int n) throws IOException {
            if (n < 0 || n > 24 || pos + n > limit) {
                // truncated data
                throw new EOFException("MP3 error");
            }
            int value = 0;
            while (n > 0) {
                int count = Math.min(n, 8 - pos % 8);
                value = value << count | (data[pos / 8] >>> (8 - pos % 8 - count) & (1 << count) - 1);
                pos += count;
                n -= count;
            }
            return value;
        }
    }

    static final class Granule {
        int length, pairs, gain, compress, block, mixed, r0, r1, pre, scale, count;
        final int[] table = new int[3], sub = new int[3], factors = new int[39], illegal = new int[39];

        Granule(Bits b, boolean mpeg1) throws IOException {
            length = b.get(12);
            pairs = b.get(9);
            gain = b.get(8);
            compress = b.get(mpeg1 ? 4 : 9);
            if (pairs > 288) {
                // invalid count
                throw new IOException("MP3 error");
            }
            if (b.get(1) != 0) {
                block = b.get(2);
                mixed = b.get(1);
                if (block == 0) {
                    // invalid switch block
                    throw new IOException("MP3 error");
                }
                for (int i = 0; i < 2; i++) {
                    table[i] = b.get(5);
                }
                for (int i = 0; i < 3; i++) {
                    sub[i] = b.get(3);
                }
                r0 = block == 2 && mixed == 0 ? 8 : 7;
                r1 = 20 - r0;
            } else {
                for (int i = 0; i < 3; i++) {
                    table[i] = b.get(5);
                }
                r0 = b.get(4);
                r1 = b.get(3);
            }
            pre = mpeg1 ? b.get(1) : 0;
            scale = b.get(1);
            count = b.get(1);
        }
    }

    static final class Decoder {
        final int channels, rate;
        final float[][] overlap = new float[2][576], history = new float[2][1024];
        final int[] phase = new int[2];
        byte[] reservoir = new byte[0];

        Decoder(Frame f) {
            channels = f.channels;
            rate = f.rate;
        }

        byte[] decode(Frame f) throws IOException {
            if (channels != f.channels || rate != f.rate) {
                // audio format changed
                throw new IOException("MP3 error");
            }
            boolean mpeg1 = f.version == 3;
            Bits side = new Bits(f.data);
            side.pos = f.crc * 8;
            int back = side.get(mpeg1 ? 9 : 8);
            side.get(mpeg1 ? (channels == 1 ? 5 : 3) : (channels == 1 ? 1 : 2));
            int[] scfsi = new int[2];
            if (mpeg1) {
                for (int ch = 0; ch < channels; ch++) {
                    scfsi[ch] = side.get(4);
                }
            }
            Granule[][] g = new Granule[mpeg1 ? 2 : 1][channels];
            for (Granule[] row : g) {
                for (int ch = 0; ch < channels; ch++) {
                    row[ch] = new Granule(side, mpeg1);
                }
            }
            byte[] main = Arrays.copyOf(reservoir, reservoir.length + f.data.length - f.crc - f.side);
            System.arraycopy(f.data, f.crc + f.side, main, reservoir.length, main.length - reservoir.length);
            int start = reservoir.length - back;
            reservoir = Arrays.copyOfRange(main, Math.max(0, main.length - 511), main.length);
            if (start < 0) {
                return new byte[0];
            }
            Bits bits = new Bits(main);
            bits.pos = start * 8;
            byte[] pcm = new byte[g.length * 576 * channels * 2];
            for (int gr = 0; gr < g.length; gr++) {
                float[][] x = new float[channels][];
                for (int ch = 0; ch < channels; ch++) {
                    Granule a = g[gr][ch];
                    int end = bits.pos + a.length, available = bits.limit;
                    if (end > available) {
                        throw new EOFException("MP3 error");
                    }
                    bits.limit = end;
                    scales(bits, a, f, ch, gr == 0 ? null : g[0][ch], scfsi[ch]);
                    x[ch] = spectrum(bits, a, f);
                    bits.pos = end;
                    bits.limit = available;
                }
                if (channels == 2 && f.mode == 1) {
                    stereo(x, g[gr], f);
                }
                for (int ch = 0; ch < channels; ch++) {
                    float[] hybrid = hybrid(x[ch], g[gr][ch], f, ch);
                    synthesize(hybrid, ch, pcm, gr * 576);
                }
            }
            return pcm;
        }

        float[] hybrid(float[] x, Granule g, Frame f, int ch) {
            int mixedEnd = g.mixed == 0 ? 0 : SHORT[f.band][3] * 3;
            if (g.block == 2) {
                float[] reordered = new float[576];
                System.arraycopy(x, 0, reordered, 0, mixedEnd);
                for (int b = g.mixed == 0 ? 0 : 3; b < 13; b++) {
                    int lo = SHORT[f.band][b], width = SHORT[f.band][b + 1] - lo;
                    for (int w = 0; w < 3; w++) {
                        for (int i = 0; i < width; i++) {
                            reordered[(lo + i) * 3 + w] = x[lo * 3 + w * width + i];
                        }
                    }
                }
                x = reordered;
            }
            int bands = g.block != 2 ? 32 : mixedEnd / 18;
            for (int sb = 1; sb < bands; sb++) {
                for (int i = 0; i < 8; i++) {
                    int a = sb * 18 - 1 - i, b = sb * 18 + i;
                    float left = x[a], right = x[b];
                    x[a] = left * CS[i] - right * CA[i];
                    x[b] = right * CS[i] + left * CA[i];
                }
            }
            float[] out = new float[576];
            for (int sb = 0; sb < 32; sb++) {
                float[][] kernel = MDCT[g.block == 2 && sb * 18 < mixedEnd ? 0 : g.block];
                for (int n = 0; n < 36; n++) {
                    float sum = 0;
                    for (int k = 0; k < 18; k++) {
                        sum += kernel[n][k] * x[sb * 18 + k];
                    }
                    int p = sb * 18 + n % 18;
                    if (n < 18) {
                        out[p] = (sum + overlap[ch][p]) * ((sb & n & 1) != 0 ? -1 : 1);
                    } else {
                        overlap[ch][p] = sum;
                    }
                }
            }
            return out;
        }

        void synthesize(float[] x, int ch, byte[] pcm, int offset) {
            float[] v = history[ch];
            for (int t = 0; t < 18; t++) {
                phase[ch] = (phase[ch] - 64) & 1023;
                v[(phase[ch] + 16) & 1023] = 0;
                for (int i = 0; i < 32; i++) {
                    float sum = 0;
                    for (int k = 0; k < 32; k++) {
                        sum += COS[i][k] * x[k * 18 + t];
                    }
                    int row = i < 16 ? i : i + 17;
                    v[(phase[ch] + row) & 1023] = sum;
                    v[(phase[ch] + (i < 16 ? 32 - row : 96 - row)) & 1023] = i < 16 ? -sum : sum;
                }
                for (int j = 0; j < 32; j++) {
                    float sum = 0;
                    for (int i = 0; i < 16; i++) {
                        sum += v[(phase[ch] + i * 64 + (i & 1) * 32 + j) & 1023] * WINDOW[i * 32 + j];
                    }
                    int sample = (int) Math.max(-32768, Math.min(32767, sum * 32700));
                    int p = ((offset + t * 32 + j) * channels + ch) * 2;
                    pcm[p] = (byte) (sample >> 8);
                    pcm[p + 1] = (byte) sample;
                }
            }
        }
    }

    static void scales(Bits b, Granule g, Frame f, int ch, Granule previous, int scfsi) throws IOException {
        Arrays.fill(g.illegal, 7);
        if (f.version == 3) {
            int a = SLEN0[g.compress], c = SLEN1[g.compress];
            if (g.block == 2) {
                if (g.mixed != 0) {
                    for (int i = 0; i < 8; i++) {
                        g.factors[i] = b.get(a);
                    }
                }
                for (int band = g.mixed == 0 ? 0 : 3; band < 12; band++) {
                    for (int w = 0; w < 3; w++) {
                        g.factors[band * 3 + w] = b.get(band < 6 ? a : c);
                    }
                }
            } else {
                int[] bounds = { 0, 6, 11, 16, 21 };
                for (int group = 0; group < 4; group++) {
                    for (int i = bounds[group]; i < bounds[group + 1]; i++) {
                        g.factors[i] = previous != null && (scfsi & (8 >> group)) != 0 ? previous.factors[i]
                                : b.get(group < 2 ? a : c);
                    }
                }
            }
            return;
        }
        boolean intensity = ch == 1 && f.mode == 1 && (f.extension & 1) != 0;
        int value = intensity ? g.compress / 2 : g.compress, partition;
        int[] widths;
        if (intensity) {
            if (value < 180) {
                widths = new int[] { value / 36, value / 6 % 6, value % 6, 0 };
                partition = 3;
            } else if (value < 244) {
                value -= 180;
                widths = new int[] { value / 16, value / 4 % 4, value % 4, 0 };
                partition = 4;
            } else {
                value -= 244;
                widths = new int[] { value / 3, value % 3, 0, 0 };
                partition = 5;
            }
        } else {
            if (value < 400) {
                widths = new int[] { value / 80, value / 16 % 5, value / 4 % 4, value % 4 };
                partition = 0;
            } else if (value < 500) {
                value -= 400;
                widths = new int[] { value / 20, value / 4 % 5, value % 4, 0 };
                partition = 1;
            } else {
                value -= 500;
                widths = new int[] { value / 3, value % 3, 0, 0 };
                partition = 2;
                g.pre = 1;
            }
        }
        int kind = g.block != 2 ? 0 : g.mixed == 0 ? 1 : 2, index = 0;
        for (int group = 0; group < 4; group++) {
            for (int i = 0; i < PARTITIONS[partition][kind][group]; i++) {
                int target = kind == 2 && index >= 6 ? index + 3 : index;
                g.factors[target] = b.get(widths[group]);
                g.illegal[target] = (1 << widths[group]) - 1;
                index++;
            }
        }
    }

    static float[] spectrum(Bits b, Granule g, Frame f) throws IOException {
        int[] raw = new int[576], bands = LONG[f.band];
        int r1 = g.block == 2 ? (f.band == 8 ? 72 : 36) : bands[g.r0 + 1];
        int r2 = g.block == 2 ? 576 : bands[Math.min(22, g.r0 + g.r1 + 2)];
        int p = 0;
        while (p < g.pairs * 2) {
            int table = g.table[p < r1 ? 0 : p < r2 ? 1 : 2];
            int symbol = symbol(b, table), extra = LINBITS[table];
            for (int shift = 4; shift >= 0; shift -= 4) {
                int value = symbol >> shift & 15;
                if (value == 15 && extra != 0) {
                    value += b.get(extra);
                }
                raw[p++] = value == 0 || b.get(1) == 0 ? value : -value;
            }
        }
        while (p <= 572 && b.pos < b.limit) {
            int saved = b.pos, first = p;
            try {
                int symbol = symbol(b, 32 + g.count);
                for (int shift = 3; shift >= 0; shift--) {
                    int value = symbol >> shift & 1;
                    raw[p++] = value == 0 || b.get(1) == 0 ? value : -value;
                }
            } catch (EOFException e) {
                Arrays.fill(raw, first, p, 0);
                b.pos = saved;
                break;
            }
        }
        float[] out = new float[576];
        float gain = (float) Math.pow(2, (g.gain - 210) * .25f), step = .5f * (1 << g.scale);
        int mixedEnd = g.block == 2 && g.mixed != 0 ? SHORT[f.band][3] * 3 : 0;
        if (g.block != 2 || mixedEnd != 0) {
            for (int band = 0; band < 22; band++) {
                float factor = gain * (float) Math.pow(2, -step * (g.factors[band] + (g.pre == 0 ? 0 : PRE[band])));
                int end = g.block == 2 ? Math.min(mixedEnd, bands[band + 1]) : bands[band + 1];
                for (int i = bands[band]; i < end; i++) {
                    out[i] = Math.copySign(POW43[Math.abs(raw[i])], raw[i]) * factor;
                }
                if (end == mixedEnd && g.block == 2) {
                    break;
                }
            }
        }
        if (g.block == 2) {
            for (int band = g.mixed == 0 ? 0 : 3; band < 13; band++) {
                int lo = SHORT[f.band][band], width = SHORT[f.band][band + 1] - lo;
                for (int w = 0; w < 3; w++) {
                    float factor = gain * (float) Math.pow(2, -step * g.factors[band * 3 + w] - 2 * g.sub[w]);
                    for (int i = lo * 3 + w * width, end = i + width; i < end; i++) {
                        out[i] = Math.copySign(POW43[Math.abs(raw[i])], raw[i]) * factor;
                    }
                }
            }
        }
        return out;
    }

    static void stereo(float[][] x, Granule[] g, Frame f) {
        boolean[] used = new boolean[576];
        if ((f.extension & 1) != 0) {
            Granule right = g[1];
            int mixedEnd = right.mixed == 0 ? 0 : SHORT[f.band][3] * 3;
            boolean highEmpty = empty(x[1], mixedEnd, 576);
            if (right.block == 2) {
                for (int w = 0; w < 3; w++) {
                    int first = right.mixed == 0 ? 0 : 3, last = first - 1;
                    for (int band = first; band < 13; band++) {
                        int lo = SHORT[f.band][band], width = SHORT[f.band][band + 1] - lo;
                        for (int i = lo * 3 + w * width; i < lo * 3 + (w + 1) * width; i++) {
                            if (x[1][i] != 0) {
                                last = band;
                            }
                        }
                    }
                    for (int band = last + 1; band < 13; band++) {
                        int lo = SHORT[f.band][band], width = SHORT[f.band][band + 1] - lo;
                        intensity(x, used, right, f, Math.min(band, 11) * 3 + w, lo * 3 + w * width, width);
                    }
                }
            }
            if (right.block != 2 || mixedEnd > 0 && highEmpty) {
                int end = right.block == 2 ? mixedEnd : 576, last = -1;
                for (int i = 0; i < end; i++) {
                    if (x[1][i] != 0) {
                        last = i;
                    }
                }
                for (int band = 0; band < 22 && LONG[f.band][band] < end; band++) {
                    if (LONG[f.band][band] > last) {
                        intensity(x, used, right, f, Math.min(band, 20), LONG[f.band][band],
                                Math.min(end, LONG[f.band][band + 1]) - LONG[f.band][band]);
                    }
                }
            }
        }
        if ((f.extension & 2) != 0) {
            for (int i = 0; i < 576; i++) {
                if (!used[i]) {
                    float a = x[0][i], b = x[1][i];
                    x[0][i] = (a + b) / (float) Math.sqrt(2);
                    x[1][i] = (a - b) / (float) Math.sqrt(2);
                }
            }
        }
    }

    static boolean empty(float[] x, int start, int end) {
        for (int i = start; i < end; i++) {
            if (x[i] != 0) {
                return false;
            }
        }
        return true;
    }

    static void intensity(float[][] x, boolean[] used, Granule g, Frame f, int index, int start, int count) {
        int pos = g.factors[index];
        if (pos == g.illegal[index] || f.version == 3 && pos >= 7) {
            return;
        }
        float left = 1, right = 1;
        if (f.version == 3) {
            float a = (float) Math.sin(pos * Math.PI / 12), b = (float) Math.cos(pos * Math.PI / 12);
            left = a / (a + b);
            right = b / (a + b);
        } else if (pos != 0) {
            float ratio = (float) Math.pow(2, -((pos + 1) / 2) * ((g.compress & 1) == 0 ? .25f : .5f));
            if ((pos & 1) != 0) {
                left = ratio;
            } else {
                right = ratio;
            }
        }
        for (int i = start; i < start + count; i++) {
            float value = x[0][i];
            x[0][i] = value * left;
            x[1][i] = value * right;
            used[i] = true;
        }
    }

    static int symbol(Bits bits, int table) throws IOException {
        if (table == 4 || table == 14) {
            throw new IOException("Reserved MP3 Huffman table");
        }
        int[][] tree = HUFFMAN[table];
        int p = 0;
        while (tree[p][0] >= 0) {
            p = tree[p][bits.get(1)];
        }
        return -tree[p][0] - 1;
    }

    static void trees(byte[] data) {
        Bits bits = new Bits(data);
        try {
            for (int i = 0; i < 34; i++) {
                if (i > 16 && i < 24) {
                    HUFFMAN[i] = HUFFMAN[16];
                } else if (i > 24 && i < 32) {
                    HUFFMAN[i] = HUFFMAN[24];
                } else {
                    HUFFMAN[i] = new int[bits.get(9) * 2 - 1][2];
                    branch(HUFFMAN[i], bits, new int[1]);
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static int branch(int[][] tree, Bits bits, int[] cursor) throws IOException {
        int node = cursor[0]++;
        if (bits.get(1) == 0) {
            tree[node][0] = -bits.get(8) - 1;
        } else {
            for (int bit = 0; bit < 2; bit++) {
                tree[node][bit] = branch(tree, bits, cursor);
            }
        }
        return node;
    }

    static final int[][] BITRATE = { { 0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160 },
            { 0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320 } };
    static final int[] LINBITS = { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 4, 6, 8, 10, 13, 4, 5, 6, 7,
            8, 9, 11, 13, 0, 0 };
    static final int[] SLEN0 = { 0, 0, 0, 0, 3, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4 },
            SLEN1 = { 0, 1, 2, 3, 0, 1, 2, 3, 1, 2, 3, 1, 2, 3, 2, 3 };
    static final int[] PRE = { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 3, 3, 3, 2, 0 };
    static final int[][][] PARTITIONS = { { { 6, 5, 5, 5 }, { 9, 9, 9, 9 }, { 6, 9, 9, 9 } },
            { { 6, 5, 7, 3 }, { 9, 9, 12, 6 }, { 6, 9, 12, 6 } },
            { { 11, 10, 0, 0 }, { 18, 18, 0, 0 }, { 15, 18, 0, 0 } },
            { { 7, 7, 7, 0 }, { 12, 12, 12, 0 }, { 6, 15, 12, 0 } },
            { { 6, 6, 6, 3 }, { 12, 9, 9, 6 }, { 6, 12, 9, 6 } },
            { { 8, 8, 5, 0 }, { 15, 12, 9, 0 }, { 6, 18, 9, 0 } } };
    static final int[][] LONG = new int[9][], SHORT = new int[9][];
    static final int[][][] HUFFMAN = new int[34][][];
    static final float[] WINDOW = new float[512], POW43 = new float[8207], CA = new float[8], CS = new float[8];
    static final float[][] COS = new float[32][32];
    static final float[][][] MDCT = new float[4][36][18];
    static {
        // MPEG scalefactor-band boundaries, Huffman trees and quantized prototype
        // window.
        LONG[0] = new int[] { 0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464,
                522, 576 };
        LONG[1] = new int[] { 0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 114, 136, 162, 194, 232, 278, 330, 394, 464,
                540, 576 };
        LONG[2] = LONG[6] = LONG[7] = LONG[0];
        LONG[3] = new int[] { 0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 52, 62, 74, 90, 110, 134, 162, 196, 238, 288, 342,
                418, 576 };
        LONG[4] = new int[] { 0, 4, 8, 12, 16, 20, 24, 30, 36, 42, 50, 60, 72, 88, 106, 128, 156, 190, 230, 276, 330,
                384, 576 };
        LONG[5] = new int[] { 0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 54, 66, 82, 102, 126, 156, 194, 240, 296, 364, 448,
                550, 576 };
        LONG[8] = new int[] { 0, 12, 24, 36, 48, 60, 72, 88, 108, 132, 160, 192, 232, 280, 336, 400, 476, 566, 568, 570,
                572, 574, 576 };
        SHORT[0] = new int[] { 0, 4, 8, 12, 18, 24, 32, 42, 56, 74, 100, 132, 174, 192 };
        SHORT[1] = new int[] { 0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 136, 180, 192 };
        SHORT[2] = new int[] { 0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 134, 174, 192 };
        SHORT[3] = new int[] { 0, 4, 8, 12, 16, 22, 30, 40, 52, 66, 84, 106, 136, 192 };
        SHORT[4] = new int[] { 0, 4, 8, 12, 16, 22, 28, 38, 50, 64, 80, 100, 126, 192 };
        SHORT[5] = new int[] { 0, 4, 8, 12, 16, 22, 30, 42, 58, 78, 104, 138, 180, 192 };
        SHORT[6] = SHORT[7] = SHORT[2];
        SHORT[8] = new int[] { 0, 8, 16, 24, 36, 52, 72, 96, 124, 160, 162, 164, 166, 192 };
        trees(new byte[] { 0, -128, 0, -100, 34, 1, 8, 0, 1, 63, -120, -128, 65, 40, -124, 64, 17, -128, 66, 0, 0, 79,
                -30, 32, 16, 74, 33, 16, 4, 2, 48, 8, 0, 2, 0, 8, 127, -116, -60, 99, 33, -114, 19, 1, -58, 2, 44, 36,
                33, -128, -124, 1, 24, 4, 32, 0, 8, 127, 25, -128, -60, 113, -112, -62, 19, 24, -30, 32, 16, 75, 16,
                -120, 0, 48, -116, 32, 0, 18, 127, -27, 82, 44, -88, 83, -115, 72, -104, -108, -92, 21, -54, 48, 40,
                -46, 80, -112, -58, 124, 72, 66, 10, 72, 36, 15, 2, 8, -29, 32, 28, 38, 49, -58, 2, 32, -106, 33, -128,
                -124, 1, 24, 4, 32, 0, 18, 127, -14, -87, 80, -118, 83, -58, -92, 65, 46, 82, 2, -123, 114, -116, 104,
                67, -54, 3, 49, 39, 33, 5, 8, 56, 16, -127, 17, -116, -68, 38, 49, -128, -58, 2, 40, 8, 65, 9, 8, 66,
                56, 4, 32, 0, 18, 127, -54, -92, 81, -84, -89, 42, 1, 114, 32, -106, 82, 10, -27, 17, -92, -121, 40, 1,
                56, -112, -123, 25, -112, 33, 66, 15, 17, -116, -126, 113, -116, 6, 48, -30, 32, 16, 74, 33, 16, 97, 16,
                12, 32, 0, 32, 127, -13, -71, -98, 118, 43, -25, 83, 49, 31, 58, 21, -90, 81, -65, 57, -111, -78, -87,
                80, -57, 19, -100, -68, -56, 7, 56, 76, 82, 40, -41, 3, 74, 100, 64, -65, 56, -58, -62, 110, 37, 41, 5,
                101, 24, -48, -121, -123, -116, 51, 4, 10, 80, -8, -112, -123, 25, -127, 33, 66, 14, 64, 17, -58, 64,
                60, 38, 49, -116, 4, 92, 36, 33, -128, -124, 1, 24, 4, 32, 0, 32, 127, -25, 115, 60, -20, 117, -52, -60,
                121, -46, 87, 42, -14, -79, -108, 111, 57, -111, -68, -118, 84, -115, 74, 98, 121, -54, 100, 3, -25, 24,
                92, -31, -115, -116, 115, 4, -120, 37, -7, 72, 10, 21, 49, 98, 96, 48, 91, 48, -54, 35, 76, -95, 33,
                -116, -30, 66, 23, -62, -124, 24, 16, -127, 17, -116, -95, 49, -113, 1, -116, 4, 66, 28, 37, 1, 8, 2,
                56, 4, 32, 0, 32, 127, -25, 115, 57, -38, 87, 58, -26, 98, 60, -24, 101, -54, -61, 124, -26, 85, 19,
                -13, -111, 26, 100, 11, -25, 24, 28, -31, 27, 24, -4, -118, 84, -111, 32, 96, 44, 76, 98, -52, 48, -79,
                -125, 26, -108, -30, 82, -105, -123, 74, 49, -95, 15, -108, 0, -126, 73, 8, 41, -116, -56, 49, 24, -53,
                -28, 0, 24, -64, 39, 24, -120, -95, 33, 15, -128, -124, 0, 0, -116, 2, 16, -128, 127, -1, -9, -13, -15,
                -6, -19, 127, -35, -19, -3, -36, -49, -73, -105, -3, -10, -50, -73, 42, -9, 77, -40, -35, -9, -45, 53,
                125, 117, -89, -9, -53, -86, -67, 109, -6, 61, -15, 102, 85, -55, -19, 29, 63, -97, -98, -5, 106, -83,
                94, 108, -73, -79, -65, -35, 5, -6, 117, -77, -67, 92, -11, 98, -17, -109, -34, -101, 41, -52, -13,
                -113, -24, -42, -57, -117, -34, 89, -71, 56, 15, -20, -110, -14, -81, 62, -75, -55, -34, -56, 107, 15,
                -85, -102, 109, 85, 15, -68, 125, -31, 93, 57, 119, 34, 50, 109, 113, -18, 40, -72, 29, 15, 56, 125,
                -64, 93, -75, 79, -101, 28, -101, 69, -82, 59, 81, 53, 84, -101, 44, 97, -17, -19, 51, -40, -74, -46,
                14, -21, 121, 113, -117, -90, 79, 76, 63, 83, -91, -55, 109, 28, 26, -48, -94, -107, 30, 76, 98, 77,
                107, 104, -16, 89, -80, -117, 122, -43, 18, 28, -5, 6, -104, 6, 88, 21, -95, -85, -87, -113, 35, -70,
                -50, -120, 45, 113, 93, 74, 105, -87, 39, -124, 62, -108, -99, -50, -53, 46, 27, 88, -32, -75, -123, 44,
                74, -29, -91, 28, -78, -107, -118, -108, 95, 13, 40, 112, 81, -95, 65, -48, -60, -108, -98, 57, 44, 80,
                -90, 126, 41, 73, 101, 115, -88, -29, 65, -52, -60, 124, -24, 86, -103, 78, 124, 50, -111, -63, 41, 9,
                33, 9, -50, 82, 49, -112, 81, 65, 6, 63, 27, -119, -62, -13, -116, -86, 7, -25, 1, -76, -58, 69, -54,
                -126, 105, -120, 107, -96, 96, -124, 6, 22, 48, -64, -58, 15, -108, -56, -126, 89, 72, 11, 10, -108,
                120, -48, -121, 40, 9, 50, 16, -52, 41, -28, 24, 16, -127, -120, -58, 65, 60, 98, 3, -116, 4, 88, 72,
                67, 1, 8, 48, -120, 4, 32, 0, 0, -128, 32, 31, -1, 127, -69, -17, -26, -3, -35, 126, -77, -5, -15, -67,
                118, -81, -17, -69, 57, -39, -37, -86, -5, -23, 125, -70, -39, -74, -30, 127, -33, 46, -86, -11, -73,
                -93, -33, 22, 98, 123, -70, 79, -9, -70, -73, 109, 47, 38, -6, -72, 31, -20, -73, -74, -114, 116, 75,
                -23, -35, -22, 126, -71, -43, -99, -108, -69, -37, 40, -46, 126, -12, 31, -34, 109, -113, -71, -123, -9,
                -108, -36, -16, -61, -17, 26, 113, -109, -53, -54, -70, -23, -53, -97, 90, -14, 115, -109, -47, -116,
                -120, -8, -37, -75, -100, 116, -38, -25, -117, -107, 87, 16, 123, 112, -63, -50, 9, 117, -85, -7, -15,
                -113, 38, -94, -19, 74, -31, 53, -43, 38, -53, 24, 123, 105, -76, -68, 90, 13, 14, -49, 107, 125, -93,
                46, 52, 44, 84, 87, -86, 9, -106, 33, -81, 91, 83, 32, -56, -15, -121, -49, 74, 122, -102, -64, 5, -40,
                81, 97, 111, -11, -88, 114, -119, 76, 108, 18, 93, 104, 106, -29, -77, -54, -49, 75, -94, 34, -78, -41,
                89, 84, -95, -70, -58, -80, 52, -12, -79, 42, -92, 60, 104, 113, -46, -113, -53, 41, 88, -87, 69, -122,
                -108, 56, 41, 64, 104, -24, 98, 77, 40, 57, -46, 115, -72, 38, 88, 66, -2, 41, 51, -50, -55, 42, 70, 25,
                72, 114, 66, 18, 87, 58, -29, -124, 28, -52, 71, -30, -124, 20, 48, -127, -25, 64, 69, 0, 86, -52, -93,
                121, -52, -115, -30, 115, -108, -56, 23, -54, -89, 28, 14, 112, 27, 115, 25, 22, 84, 19, 102, 32, -74,
                6, 48, 13, 126, 97, -108, -56, -111, 41, 75, 10, -108, 112, 41, 64, 105, -56, 98, 73, 8, 103, 32, -62,
                -128, 78, 35, 25, 100, 0, 24, 79, 24, -116, 4, 94, 18, 16, -64, 66, 0, -114, 1, 8, 0, 32, 31, -3, -34,
                -2, -73, -33, -69, 61, -7, 95, -66, -11, 125, -12, -97, -33, 47, -124, 127, 63, -67, -26, -9, -77, -1,
                -53, -17, 82, 125, -24, -13, -34, 17, -1, -20, -21, -79, -70, -34, -70, 110, -90, -51, -35, 118, -70,
                -11, -13, 55, 110, 54, -43, -35, -103, 86, -74, -77, -14, -79, -107, -39, 39, -46, -14, -11, -27, -30,
                -16, 120, 126, -15, -6, 122, -68, 101, -24, -25, 69, 58, -25, -21, -76, 109, -80, 110, -71, -109, -98,
                -85, 93, 92, -83, 121, 58, -28, 70, 108, -127, -12, -37, 107, 38, -2, -71, 85, 56, 109, 74, -31, 83,
                -98, -21, 118, -125, -113, -125, -100, 18, -21, 87, 62, 49, -28, -44, 95, -12, -47, -78, -58, 30, -27,
                -58, 40, 55, -94, -107, 20, -55, 51, 91, 30, -121, -98, 91, 68, -121, 44, 10, 96, -13, 113, 69, -63,
                -17, 105, -117, 109, 38, -114, 59, -91, -47, 1, -34, -60, 53, -40, 106, 120, -78, -62, 90, -3, -126, 12,
                -110, -42, -103, -87, 76, -77, -27, -91, 40, -82, -78, 13, -11, -116, 22, -80, -51, 41, 105, 41, 73,
                -49, 8, 117, 30, 58, 44, -118, -65, -46, -90, -123, 14, -122, 59, -91, 57, 36, -82, 103, 81, 97, -88,
                41, 65, -114, 82, 114, -62, 23, -118, 82, 89, -40, 18, 25, -46, 52, -127, 35, 66, 29, 99, -124, 31, -52,
                -62, -124, 22, 71, 58, 6, 52, 10, 3, 4, 21, -122, -4, -25, 50, -111, -94, 115, -105, 50, 21, 64, -31,
                127, 56, -50, 3, 108, -58, 69, -107, 4, -39, -120, 45, 48, -64, -58, 14, 83, -115, 72, -111, 41, 74, 81,
                -123, 64, -65, -115, 8, 114, -128, -109, 33, 12, -62, -103, 6, 4, 32, 68, 99, 44, 38, 49, -64, 99, 1,
                22, 18, 16, -64, 66, 12, 34, 1, 8, 0, 32, 31, -18, -9, -11, -66, -3, -39, -17, -54, -3, -9, -66, -86,
                -12, -3, -14, -8, -12, 121, -3, -17, 55, -67, -78, -5, -42, 79, 122, 120, -3, -25, 23, -68, -73, -116,
                62, -16, -32, -3, -36, -34, -69, 89, -35, -40, -35, -81, -99, 123, 53, -71, 87, 58, -67, 122, -37, -77,
                19, -37, -91, 91, 109, 47, 59, 45, 29, 116, 39, 118, -55, -6, -25, 86, 63, -1, -20, -91, -35, 26, -40,
                -32, -25, 0, 53, -51, -51, -55, -58, 76, -68, -70, -18, 90, -84, -5, 107, -71, 52, 99, 35, 39, 11, -121,
                -34, 109, 107, 92, 105, -67, 114, -86, -72, -125, -35, -62, 93, -75, 79, -101, 28, -101, 69, -82, 62,
                -44, 77, 85, 38, -51, -116, 61, -76, -59, -67, -92, 29, -98, -42, -5, 68, -71, 98, -94, -67, 80, -103,
                -109, 24, -103, -83, 109, -76, 1, -125, -50, -61, 61, 84, -30, -51, -124, 91, -83, 67, -97, -94, 83, 22,
                9, 47, -80, 1, 99, -67, 96, 10, 13, 107, 73, -87, 77, -98, 82, -6, -128, 18, -112, -21, 52, 70, 43, 45,
                44, -70, -108, 55, 88, -102, 105, 101, 39, -55, 71, -124, 60, 116, -93, -53, 41, 88, -87, 69, -44, 38,
                -118, 24, -17, -110, 82, -111, -54, 79, -14, -62, 22, 41, 51, -25, 100, -108, 50, -111, -28, -124, 36,
                -82, 117, -57, 8, 57, -104, 81, -24, 32, -60, -114, 116, -48, 48, 66, 2, 86, 50, -16, -68, 14, 112, 57,
                -29, 113, 57, -53, -56, -58, 73, 84, -29, -115, -116, 114, 41, 83, -119, -116, 80, -79, -121, -127,
                -116, 3, 89, 76, -119, -4, 74, 82, -123, 96, 82, -124, -93, 26, 16, -15, 33, 10, 51, 10, 114, 12, 8, 64,
                -120, -58, 80, -104, -57, -64, 99, 1, 16, 74, 33, -128, -124, 24, 68, 3, 8, 0, 2, 31, -126, -63, -16,
                104, 59, 3, -127, 65, 56, 24, 7, 5, 3, 48, 16, 6, 4, 4, 0, 2, 30, 15, 7, 65, -96, -52, 22, 10, -126, 65,
                28, 14, 6, -127, 64, -104, 12, 5, 0, -128, 0, });
        int[] window = { 0, -1, -1, -1, -1, -1, -1, -2, -2, -2, -2, -3, -3, -4, -4, -5, -5, -6, -7, -7, -8, -9, -10,
                -11, -13, -14, -16, -17, -19, -21, -24, -26, -29, -31, -35, -38, -41, -45, -49, -53, -58, -63, -68, -73,
                -79, -85, -91, -97, -104, -111, -117, -125, -132, -139, -147, -154, -161, -169, -176, -183, -190, -196,
                -202, -208, 213, 218, 222, 225, 227, 228, 228, 227, 224, 221, 215, 208, 200, 189, 177, 163, 146, 127,
                106, 83, 57, 29, -2, -36, -72, -111, -153, -197, -244, -294, -347, -401, -459, -519, -581, -645, -711,
                -779, -848, -919, -991, -1064, -1137, -1210, -1283, -1356, -1428, -1498, -1567, -1634, -1698, -1759,
                -1817, -1870, -1919, -1962, -2001, -2032, -2057, -2075, -2085, -2087, -2080, -2063, 2037, 2000, 1952,
                1893, 1822, 1739, 1644, 1535, 1414, 1280, 1131, 970, 794, 605, 402, 185, -45, -288, -545, -814, -1095,
                -1388, -1692, -2006, -2330, -2663, -3004, -3351, -3705, -4063, -4425, -4788, -5153, -5517, -5879, -6237,
                -6589, -6935, -7271, -7597, -7910, -8209, -8491, -8755, -8998, -9219, -9416, -9585, -9727, -9838, -9916,
                -9959, -9966, -9935, -9863, -9750, -9592, -9389, -9139, -8840, -8492, -8092, -7640, -7134, 6574, 5959,
                5288, 4561, 3776, 2935, 2037, 1082, 70, -998, -2122, -3300, -4533, -5818, -7154, -8540, -9975, -11455,
                -12980, -14548, -16155, -17799, -19478, -21189, -22929, -24694, -26482, -28289, -30112, -31947, -33791,
                -35640, -37489, -39336, -41176, -43006, -44821, -46617, -48390, -50137, -51853, -53534, -55178, -56778,
                -58333, -59838, -61289, -62684, -64019, -65290, -66494, -67629, -68692, -69679, -70590, -71420, -72169,
                -72835, -73415, -73908, -74313, -74630, -74856, -74992, 75038, };
        for (int i = 0; i <= 256; i++) {
            WINDOW[i] = window[i] / 65536.0f;
        }
        for (int i = 257; i < 512; i++) {
            WINDOW[i] = WINDOW[512 - i] * (i % 64 == 0 ? 1 : -1);
        }
        for (int i = 0; i < POW43.length; i++) {
            POW43[i] = (float) Math.pow(i, 4.0 / 3);
        }
        float[] alias = { -.6f, -.535f, -.33f, -.185f, -.095f, -.041f, -.0142f, -.0037f };
        for (int i = 0; i < 8; i++) {
            CS[i] = 1 / (float) Math.sqrt(1 + alias[i] * alias[i]);
            CA[i] = alias[i] * CS[i];
        }
        for (int i = 0; i < 32; i++) {
            for (int k = 0; k < 32; k++) {
                COS[i][k] = (float) Math.cos(Math.PI / 64 * (16 + (i < 16 ? i : i + 17)) * (2 * k + 1));
            }
        }
        for (int block = 0; block < 4; block++) {
            for (int n = 0; n < 36; n++) {
                for (int k = 0; k < 18; k++) {
                    float taper = (float) Math.sin(Math.PI / 36 * (n + .5f));
                    if (block == 1 && n >= 18) {
                        taper = n < 24 ? 1 : n < 30 ? (float) Math.sin(Math.PI / 12 * (n - 18 + .5f)) : 0;
                    }
                    if (block == 3 && n < 18) {
                        taper = n < 6 ? 0 : n < 12 ? (float) Math.sin(Math.PI / 12 * (n - 6 + .5f)) : 1;
                    }
                    if (block != 2) {
                        MDCT[block][n][k] = taper * (float) Math.cos(Math.PI / 72 * (2 * n + 19) * (2 * k + 1));
                    } else {
                        int m = n - 6 - 6 * (k % 3);
                        if (m >= 0 && m < 12) {
                            MDCT[block][n][k] = (float) Math.sin(Math.PI / 12 * (m + .5f))
                                    * (float) Math.cos(Math.PI / 24 * (2 * m + 7) * (2 * (k / 3) + 1));
                        }
                    }
                }
            }
        }
    }
}
