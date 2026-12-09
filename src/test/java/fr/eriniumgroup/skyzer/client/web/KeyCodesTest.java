package fr.eriniumgroup.skyzer.client.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeyCodesTest {

    @Test
    void table() {
        int[][] pairs = {
                {32, 32}, {48, 48}, {57, 57}, {65, 65}, {90, 90}, {256, 27}, {257, 13}, {335, 13}, {258, 9}, {259, 8},
                {260, 45}, {261, 46}, {262, 39}, {263, 37}, {264, 40}, {265, 38}, {266, 33}, {267, 34}, {268, 36}, {269, 35},
                {290, 112}, {301, 123}, {320, 96}, {329, 105}, {330, 110}, {331, 111}, {332, 106}, {333, 109}, {334, 107},
                {340, 16}, {344, 16}, {341, 17}, {345, 17}, {342, 18}, {346, 18},
                {39, 222}, {44, 188}, {45, 189}, {46, 190}, {47, 191}, {59, 186}, {61, 187}, {91, 219}, {92, 220}, {93, 221}, {96, 192}
        };
        for (int[] p : pairs) {
            assertEquals(p[1], KeyCodes.toWindows(p[0]), "GLFW " + p[0]);
        }
    }

    @Test
    void inconnuDonneZero() {
        assertEquals(0, KeyCodes.toWindows(-1));
        assertEquals(0, KeyCodes.toWindows(999));
    }
}
