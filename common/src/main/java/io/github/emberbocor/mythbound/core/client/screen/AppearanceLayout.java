package io.github.emberbocor.mythbound.core.client.screen;

import java.util.function.IntBinaryOperator;

/** GUI units relative to the character window. Only the four rows scroll. */
final class AppearanceLayout {
    final int width;
    final int height;
    final int header;
    final int listY;
    final int listHeight;
    final int column;
    final int label;
    final int[] top = new int[4];
    final int[] rows = new int[4];
    final int maxScroll;

    AppearanceLayout(int width, int height, IntBinaryOperator lineCount) {
        this.width = width;
        this.height = height;
        header = width >= 340 && height >= 222 ? 39 : 28;
        listY = header + 22;
        listHeight = height - listY - 50;
        column = Math.max(50, Math.round((width - 24) * 0.22f));
        label = width - 24 - 2 * column;
        int base = Math.clamp(listHeight / 4, 26, 40);
        int total = 0;
        for (int i = 0; i < rows.length; i++) {
            rows[i] = Math.max(base, lineCount.applyAsInt(i, label - 28) * 10 + 6);
            total += rows[i];
        }
        maxScroll = Math.max(0, total - listHeight);
        int y = listY + Math.max(0, (listHeight - total) / 3);
        for (int i = 0; i < rows.length; i++) {
            top[i] = y;
            y += rows[i];
        }
    }

    int center(int side) {
        return 12 + label + column * side + (column + 1) / 2;
    }

    int controlWidth(int index) {
        return Math.min(index < 6 ? 32 : 64, column - 4);
    }

    int controlY(int index, int scroll) {
        int row = index / 2;
        return top[row] - scroll + (rows[row] - (index < 6 ? 16 : 20)) / 2 - 1;
    }

    int reveal(int index, int scroll) {
        int y = controlY(index, 0) - listY;
        return Math.clamp(scroll, Math.max(0, y + (index < 6 ? 16 : 20) - listHeight), Math.min(maxScroll, y));
    }
}
