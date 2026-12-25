package de.nxclient.builder;

/** Packt die Blocknummern aus Bauplan-Dateien aus. */
final class Packed {
    private Packed() {
    }

    /** Litematica: feste Bitzahl, eine Nummer darf über zwei Longs gehen. */
    static int[] longs(long[] data, int palette, int count) {
        int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, palette) - 1));
        if (data.length < ((long) count * bits + 63) / 64) {
            throw new IllegalArgumentException("Blockdaten zu kurz");
        }
        long mask = (1L << bits) - 1;
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            long at = (long) i * bits;
            int cell = (int) (at >> 6);
            int shift = (int) (at & 63);
            long value = data[cell] >>> shift;
            if (shift + bits > 64) {
                value |= data[cell + 1] << 64 - shift;
            }
            out[i] = (int) (value & mask);
        }
        return out;
    }

    /** WorldEdit (.schem): Zahlen mit wechselnder Länge. */
    static int[] varints(byte[] data, int count) {
        int[] out = new int[count];
        int at = 0;
        for (int i = 0; i < count; i++) {
            int value = 0;
            int shift = 0;
            while (true) {
                if (at >= data.length || shift > 28) {
                    throw new IllegalArgumentException("Blockdaten zu kurz");
                }
                byte b = data[at++];
                value |= (b & 127) << shift;
                shift += 7;
                if (b >= 0) {
                    break;
                }
            }
            out[i] = value;
        }
        return out;
    }
}
