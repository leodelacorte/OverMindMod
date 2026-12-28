package com.modtek.robotics.client;

/** GERADO por tools/robotica/gerar_androide.py: caixas do corpo robotico em meio pixel. Nao editar a mao. */
final class AndroidParts {
    record Part(String bone, char tint, int style, int u, int v, float x, float y, float z, int w, int h, int d) {}

    static final int TEX_W = 256, TEX_H = 256;
    static final Part[] ALL = {
            new Part("head", 'J', -1, 0, 0, -4f, -2f, -4f, 8, 4, 8),
            new Part("head", 'T', -1, 34, 0, -8f, -16f, -8f, 16, 14, 16),
            new Part("head", 'J', -1, 100, 0, -7f, -12f, -9f, 14, 7, 1),
            new Part("head", 'A', -1, 132, 0, -6f, -10f, -9.6f, 12, 3, 1),
            new Part("head", 'B', -1, 160, 0, -6f, -5f, -9.5f, 12, 4, 3),
            new Part("head", 'B', -1, 192, 0, -2f, -17.5f, -7f, 4, 2, 14),
            new Part("head", 'B', -1, 230, 0, 8f, -11f, -3f, 2, 6, 6),
            new Part("head", 'B', -1, 0, 32, -10f, -11f, -3f, 2, 6, 6),
            new Part("head", 'P', -1, 18, 32, 9.6f, -9f, -1f, 1, 2, 2),
            new Part("head", 'P', -1, 26, 32, -10.6f, -9f, -1f, 1, 2, 2),
            new Part("head", 'T', 3, 34, 32, -1f, -24f, -3f, 2, 8, 6),
            new Part("head", 'A', 3, 52, 32, -1.5f, -25f, -1f, 3, 1, 3),
            new Part("body", 'B', -1, 66, 32, -9f, 0f, -5f, 18, 12, 10),
            new Part("body", 'T', -1, 124, 32, -8.5f, 1f, -6.2f, 6, 8, 2),
            new Part("body", 'T', -1, 142, 32, 2.5f, 1f, -6.2f, 6, 8, 2),
            new Part("body", 'J', -1, 160, 32, -2.5f, 2f, -6.4f, 5, 6, 2),
            new Part("body", 'P', -1, 176, 32, -1.5f, 3f, -7f, 3, 4, 1),
            new Part("body", 'J', -1, 186, 32, -6f, 12f, -4f, 12, 6, 8),
            new Part("body", 'B', -1, 0, 56, -8f, 18f, -5f, 16, 6, 10),
            new Part("body", 'T', -1, 54, 56, -8.5f, 17f, -5.5f, 17, 2, 11),
            new Part("body", 'T', -1, 112, 56, -6f, 1f, 5f, 12, 11, 3),
            new Part("body", 'P', -1, 144, 56, -1f, 3f, 7.4f, 2, 7, 1),
            new Part("body", 'P', 2, 152, 56, -9.4f, 2f, -5.6f, 1, 14, 1),
            new Part("body", 'P', 2, 158, 56, 8.4f, 2f, -5.6f, 1, 14, 1),
            new Part("pack", 'B', -1, 164, 56, -7f, 2f, 6f, 14, 15, 7),
            new Part("arm", 'T', -1, 208, 56, -7f, -5f, -5f, 9, 8, 10),
            new Part("arm", 'J', -1, 0, 80, -5f, 3f, -3f, 6, 6, 6),
            new Part("arm", 'B', -1, 26, 80, -6.5f, 8f, -4.5f, 9, 9, 9),
            new Part("arm", 'P', -1, 64, 80, -7f, 12f, -5f, 10, 1, 10),
            new Part("arm", 'J', -1, 106, 80, -5f, 17f, -3.5f, 6, 4, 7),
            new Part("pauldron", 'T', -1, 134, 80, -9.5f, -7f, -6f, 11, 9, 12),
            new Part("leg", 'J', -1, 182, 80, -3f, 9f, -3f, 6, 5, 6),
            new Part("leg", 'B', -1, 208, 80, -4.2f, 0f, -4.5f, 8, 9, 9),
            new Part("leg", 'T', -1, 0, 103, -3f, 8f, -5.8f, 6, 5, 2),
            new Part("leg", 'B', -1, 18, 103, -4.2f, 13f, -4.5f, 8, 8, 9),
            new Part("leg", 'P', -1, 54, 103, -1f, 15f, -5.2f, 2, 4, 1),
            new Part("leg", 'T', -1, 62, 103, -4.5f, 20f, -7f, 9, 4, 12),
    };

    private AndroidParts() {}
}
