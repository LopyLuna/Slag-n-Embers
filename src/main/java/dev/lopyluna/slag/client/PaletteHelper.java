package dev.lopyluna.slag.client;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@SuppressWarnings("unused")
public class PaletteHelper {
    private static final int CUT_DARK = 3;
    private static final int CUT_LIGHT = 1;

    public static BufferedImage gradientToImage(int size, int... colors) {
        var list = new ArrayList<Integer>();
        for (int color : colors) list.add(color);
        return gradientToImage(size, list);
    }

    public static BufferedImage gradientToImage(int size, List<Integer> colors) {
        return paletteToImage(colorsToGradient(size, colors));
    }

    public static BufferedImage paletteToImage(int... colors) {
        var list = new ArrayList<Integer>();
        for (int color : colors) list.add(color);
        return paletteToImage(list);
    }

    public static BufferedImage paletteToImage(List<Integer> colors) {
        var width = colors.size();
        var height = 1;
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < colors.size(); i++) image.setRGB(i, 0, colors.get(i));
        return image;
    }

    public static List<Integer> colorsToGradient(int size, int... colors) {
        var list = new ArrayList<Integer>();
        for (int color : colors) list.add(color);
        return colorsToGradient(size, list);
    }
    
    public static List<Integer> colorsToGradient(int size, List<Integer> colors) {
        if (size == colors.size()) return new ArrayList<>(colors);
        var gradient = new ArrayList<Integer>();
        for (int i = 0; i < size; i++) {
            float position = (float) i / (size - 1);

            float scaledPosition = position * (colors.size() - 1);
            int segmentIndex = (int) scaledPosition;
            float segmentT = scaledPosition - segmentIndex;

            if (segmentIndex >= colors.size() - 1) {
                gradient.add(colors.getLast());
                continue;
            }

            int color = getColor(colors, segmentIndex, segmentT);
            gradient.add(color);
        }
        return gradient;
    }

    public static List<Integer> ramp(int... colors) {
        return Arrays.stream(colors).map(c -> c & 0xFFFFFF).distinct().boxed().sorted(Comparator.comparingInt(PaletteHelper::luma).thenComparing(Comparator.naturalOrder())).toList();
    }

    public static List<Integer> shades(int color) {
        return List.of(scale(color, 0.55f), color, scale(color, 1.4f));
    }

    public static int average(List<Integer> colors) {
        int r = 0, g = 0, b = 0;
        for (int color : colors) {
            r += (color >> 16) & 0xFF;
            g += (color >> 8) & 0xFF;
            b += color & 0xFF;
        }
        var count = colors.size();
        return (r / count << 16) | (g / count << 8) | b / count;
    }

    public static List<Integer> molten(int size, List<Integer> ramp) {
        return colorsToGradient(size + CUT_DARK + CUT_LIGHT, ramp).subList(CUT_DARK, CUT_DARK + size);
    }

    public static int swap(int color, List<Integer> from, List<Integer> to) {
        var luma = luma(color);
        for (int i = 1; i < from.size(); i++) {
            var low = luma(from.get(i - 1));
            var high = luma(from.get(i));
            if (luma <= high) return getColor(to, i - 1, high == low ? 0 : Math.max(0, luma - low) / (float) (high - low));
        }
        return to.getLast();
    }

    public static List<Integer> blend(int size, List<List<Integer>> palettes) {
        var resized = palettes.stream().map(palette -> colorsToGradient(size, palette)).toList();
        var blended = new ArrayList<Integer>();
        for (int i = 0; i < size; i++) {
            var index = i;
            blended.add(average(resized.stream().map(palette -> palette.get(index)).toList()));
        }
        return blended;
    }

    private static int scale(int color, float factor) {
        var r = Math.min(255, (int) (((color >> 16) & 0xFF) * factor));
        var g = Math.min(255, (int) (((color >> 8) & 0xFF) * factor));
        var b = Math.min(255, (int) ((color & 0xFF) * factor));
        return (r << 16) | (g << 8) | b;
    }

    private static int luma(int color) {
        return ((color >> 16) & 0xFF) * 299 + ((color >> 8) & 0xFF) * 587 + (color & 0xFF) * 114;
    }

    private static int getColor(List<Integer> colors, int segmentIndex, float segmentT) {
        var color1 = colors.get(segmentIndex);
        var color2 = colors.get(segmentIndex + 1);

        int r1 = (color1 >> 16) & 0xFF;
        int g1 = (color1 >> 8) & 0xFF;
        int b1 = color1 & 0xFF;

        int r2 = (color2 >> 16) & 0xFF;
        int g2 = (color2 >> 8) & 0xFF;
        int b2 = color2 & 0xFF;

        int r = (int) (r1 + (r2 - r1) * segmentT);
        int g = (int) (g1 + (g2 - g1) * segmentT);
        int b = (int) (b1 + (b2 - b1) * segmentT);

        return (r << 16) | (g << 8) | b;
    }

}
