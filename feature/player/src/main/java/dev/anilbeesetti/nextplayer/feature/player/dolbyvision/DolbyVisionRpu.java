package dev.anilbeesetti.nextplayer.feature.player.dolbyvision;

/*
 * Read-only Dolby Vision RPU parser adapted from JustPlayerDV (Unlicense),
 * based on dovi_tool by quietvoid (MIT). See NOTICE.md in this directory.
 */
final class DolbyVisionRpu {
    private static final int[] CRC_TABLE = new int[256];

    static {
        for (int index = 0; index < CRC_TABLE.length; index++) {
            int crc = index << 24;
            for (int bit = 0; bit < 8; bit++) {
                crc = (crc << 1) ^ (crc < 0 ? 0x04c11db7 : 0);
            }
            CRC_TABLE[index] = crc;
        }
    }

    final int[] level1;
    final int[] level6;

    private DolbyVisionRpu(int[] level1, int[] level6) {
        this.level1 = level1;
        this.level6 = level6;
    }

    static DolbyVisionRpu parse(byte[] data, int length) {
        // data starts with the unescaped RPU prefix, after the HEVC NAL header.
        while (length > 0 && data[length - 1] == 0) length--;
        if (length < 7 || data[0] != 0x19 || (data[length - 1] & 0xff) != 0x80) return null;

        int crcOffset = length - 5;
        int crc = -1;
        for (int index = 1; index < crcOffset; index++) {
            crc = (crc << 8) ^ CRC_TABLE[((crc >>> 24) ^ data[index]) & 0xff];
        }
        for (int index = 0; index < 4; index++) {
            if (((crc >>> (24 - index * 8)) & 0xff) != (data[crcOffset + index] & 0xff)) return null;
        }

        try {
            Bits bits = new Bits(data, crcOffset);
            bits.skip(8);
            if (bits.read(6) != 2 || (bits.read(11) & 0x700) != 0) return null;
            if (bits.read(4) != 1 || bits.read(4) != 0 || bits.read(1) == 0) return null;
            bits.skip(1); // chroma resampling flag
            int coefficientType = bits.read(2);
            if (coefficientType > 1) return null;
            int coefficientBits = coefficientType == 0 ? bits.ue() : 32;
            if (coefficientType == 0 && coefficientBits > 23) return null;
            bits.skip(3); // normalized_idc and full-range flag
            if (bits.ue() != 2 || (bits.ue() & 0xff) != 2 || bits.ue() > 6) return null;
            bits.skip(1); // spatial resampling flag
            boolean compressed = bits.read(3) == 1;
            bits.skip(1); // enhancement-layer spatial resampling flag
            boolean hasResidual = bits.read(1) == 0;
            boolean hasDisplayMetadata = bits.read(1) != 0;
            if (!hasDisplayMetadata) return null;

            if (bits.read(1) != 0) {
                bits.ue(); // ID of previous reshaping data
            } else {
                skipMapping(bits, hasResidual, coefficientType == 0, coefficientBits);
            }
            return readDisplayMetadata(bits, compressed);
        } catch (IllegalArgumentException invalidRpu) {
            return null;
        }
    }

    private static void skipMapping(Bits bits, boolean hasResidual, boolean integerCoefficients, int coefficientBits) {
        bits.ue(); // RPU ID
        bits.ue(); // mapping color space
        bits.ue(); // mapping chroma format
        int[] pieces = new int[3];
        for (int component = 0; component < pieces.length; component++) {
            int pivotsMinusTwo = bits.ue();
            if (pivotsMinusTwo >= 8) throw new IllegalArgumentException();
            pieces[component] = pivotsMinusTwo + 1;
            bits.skip(10 * (pivotsMinusTwo + 2));
        }
        if (hasResidual) {
            if (bits.read(3) != 0) throw new IllegalArgumentException(); // NLQ method
            bits.skip(20);
        }
        bits.ue(); // horizontal partitions
        bits.ue(); // vertical partitions
        for (int componentPieces : pieces) {
            for (int piece = 0; piece < componentPieces; piece++) {
                int method = bits.ue();
                int coefficients;
                if (method == 0) {
                    int order = bits.ue();
                    if (order > 1 || (order == 0 && bits.read(1) != 0)) throw new IllegalArgumentException();
                    coefficients = order + 2;
                } else if (method == 1) {
                    int order = bits.read(2);
                    if (order > 2) throw new IllegalArgumentException();
                    coefficients = 1 + (order + 1) * 7;
                } else {
                    throw new IllegalArgumentException();
                }
                skipCoefficients(bits, integerCoefficients, coefficientBits, coefficients);
            }
        }
        if (hasResidual) {
            for (int component = 0; component < 3; component++) {
                bits.skip(10); // NLQ offset
                skipCoefficients(bits, integerCoefficients, coefficientBits, 3);
            }
        }
    }

    private static void skipCoefficients(Bits bits, boolean integerCoefficients, int coefficientBits, int count) {
        for (int index = 0; index < count; index++) {
            if (integerCoefficients) bits.ue(); // Signed and unsigned Golomb codes have the same layout.
            bits.skip(coefficientBits);
        }
    }

    private static DolbyVisionRpu readDisplayMetadata(Bits bits, boolean compressed) {
        bits.ue(); // affected metadata ID
        bits.ue(); // current metadata ID
        bits.ue(); // scene refresh flag
        if (!compressed) {
            // Color matrices, offsets, signal parameters and mastering display fields.
            bits.skip(9 * 16 + 3 * 32 + 9 * 16 + 3 * 16 + 32 + 5 + 2 + 2 + 2 + 12 + 12 + 10);
        }

        int blocks = bits.ue();
        if (blocks > 255) throw new IllegalArgumentException();
        while ((bits.position & 7) != 0) {
            if (bits.read(1) != 0) throw new IllegalArgumentException();
        }
        int[] level1 = null;
        int[] level6 = null;
        for (int index = 0; index < blocks; index++) {
            int length = bits.ue();
            if (length < 1 || length > 1024) throw new IllegalArgumentException();
            int level = bits.read(8);
            if (level == 1 && length >= 5 && level1 == null) {
                level1 = new int[]{bits.read(12), bits.read(12), bits.read(12)};
                bits.skip(length * 8 - 36);
            } else if (level == 6 && length >= 8 && level6 == null) {
                bits.skip(32); // mastering display limits
                level6 = new int[]{bits.read(16), bits.read(16)};
                bits.skip(length * 8 - 64);
            } else {
                bits.skip(length * 8);
            }
        }
        return new DolbyVisionRpu(level1, level6);
    }

    private static final class Bits {
        private final byte[] data;
        private final int limit;
        private int position;

        private Bits(byte[] data, int length) {
            this.data = data;
            this.limit = length * 8;
        }

        private int read(int count) {
            int value = 0;
            int start = position;
            skip(count);
            for (int bit = start; bit < position; bit++) {
                value = (value << 1) | ((data[bit >>> 3] >>> (7 - (bit & 7))) & 1);
            }
            return value;
        }

        private void skip(int count) {
            if (count > limit - position) throw new IllegalArgumentException();
            position += count;
        }

        private int ue() {
            int zeros = 0;
            while (read(1) == 0) {
                if (++zeros > 30) throw new IllegalArgumentException();
            }
            return (1 << zeros) - 1 + read(zeros);
        }
    }
}
