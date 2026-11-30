package me.aidan.sydney.utils.font;

/** Applies the small Gaussian coverage softening used by FuturePlus' HD font renderer. */
final class TextSoften {
    private TextSoften() { }

    static int padFor(float sigma) {
        return sigma <= 0.0f ? 0 : (int) Math.ceil(sigma * 2.0f);
    }

    static float[] blur(float[] coverage, int width, int height, float sigma) {
        if (sigma <= 0.0f) return coverage;

        int radius = Math.max(1, padFor(sigma));
        float[] kernel = new float[radius * 2 + 1];
        float sum = 0.0f;
        for (int offset = -radius; offset <= radius; offset++) {
            float weight = (float) Math.exp(-(offset * offset) / (2.0f * sigma * sigma));
            kernel[offset + radius] = weight;
            sum += weight;
        }
        for (int i = 0; i < kernel.length; i++) kernel[i] /= sum;

        float[] horizontal = new float[coverage.length];
        float[] output = new float[coverage.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float value = 0.0f;
                for (int offset = -radius; offset <= radius; offset++) {
                    int sampleX = x + offset;
                    if (sampleX >= 0 && sampleX < width) value += coverage[y * width + sampleX] * kernel[offset + radius];
                }
                horizontal[y * width + x] = value;
            }
        }

        float gain = 1.0f + 0.6f * sigma;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float value = 0.0f;
                for (int offset = -radius; offset <= radius; offset++) {
                    int sampleY = y + offset;
                    if (sampleY >= 0 && sampleY < height) value += horizontal[sampleY * width + x] * kernel[offset + radius];
                }
                output[y * width + x] = Math.min(1.0f, value * gain);
            }
        }
        return output;
    }
}
