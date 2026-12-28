package com.modtek.ai.bench.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Camera de cinema da Bancada Neural: desenha a cena inteira com um renderizador proprio (sombra macia, metal de verdade, luz com
 * poeira, foco de lente, brilho) numa imagem a parte e copia para a tela por baixo da interface. Se a placa de video nao aceitar,
 * desliga sozinho e a bancada volta ao desenho comum. Tudo local: os efeitos e modelos estao em assets/modtek/cinema.
 */
@OnlyIn(Dist.CLIENT)
final class Cine {
    private static final int STRIDE = 20, SHADOW = 2048, MIPS = 6;
    private static final float NEAR = 1, FAR = 220, SNEAR = 8, SFAR = 90;

    /** Uma peca neste quadro. mesh null = trecho de forma livre (bracos, fios). */
    record Draw(String mesh, int first, int count, Matrix4f at, int rgb, float tint, float glow, float alpha, float[] pin) {}

    record Light(Vec3 at, float reach, float r, float g, float b, double power) {}

    private static boolean tried, broken;
    private static final Map<String, int[]> MESH = new HashMap<>();
    private static final Map<String, Integer> PROG = new HashMap<>();
    private static final Map<Integer, Map<String, Integer>> LOC = new HashMap<>();
    static int blank;
    private static int vao, vbo, freeVao, freeVbo, lightVao, lightVbo, shadowFbo, shadowTex, msFbo, msColor, msDepth, w, h;
    private static final int[] fbo = new int[4], tex = new int[4], mipFbo = new int[MIPS], mipTex = new int[MIPS];      // 0 cena, 1 ar, 2 junta, 3 foco
    private static int depthTex, samples, lastFx = -1;

    final List<Draw> solid = new ArrayList<>(), clear = new ArrayList<>();
    final List<Light> lights = new ArrayList<>();
    ByteBuffer free = BufferUtils.createByteBuffer(1 << 20);
    FloatBuffer glow = BufferUtils.createFloatBuffer(1 << 18);
    Vec3 focus = Vec3.ZERO;
    Vec3 day = Vec3.ZERO, gaze = Vec3.ZERO;
    double dim = 1, key = 1, eyePower, fade = 1, bars = .1, punch, soft, lens = 1;

    private static int worldZ;

    /** Guarda a distancia do mundo na hora certa: o jogo apaga essa conta antes de desenhar a interface. */
    static void world() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        if (worldZ == 0) worldZ = texture(1, 1, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(worldZ);
        GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, 0, 0, main.width, main.height, 0);
        GlStateManager._bindTexture(0);
        main.bindWrite(false);
    }

    static boolean ready() {
        if (!tried) {
            tried = true;
            try {
                load();
            } catch (Exception | LinkageError e) {
                broken = true;
                ModTek.LOGGER.warn("Cena de cinema da Bancada Neural desligada: {}", e.toString());
            }
        }
        return !broken && ModClientConfig.cinema();
    }

    // ------------------------------------------------------------------ carregar
    private static java.io.InputStream open(String n) throws IOException { return Minecraft.getInstance().getResourceManager().open(ModTek.id("cinema/" + n)); }

    private static void load() throws IOException {
        program("cena", "cena.vsh", "cena.fsh");
        program("sombra", "cena.vsh", "sombra.fsh");
        program("luz", "luz.vsh", "luz.fsh");
        for (String s : new String[]{"ar", "junta", "foco", "desce", "sobe", "final"}) program(s, "tela.vsh", s + ".fsh");
        ByteBuffer all;
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(open("bancada.bin"), 1 << 16))) {
            int n = in.readInt(), at = 0;
            List<byte[]> parts = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                byte[] name = in.readNBytes(in.readUnsignedShort());
                int count = in.readInt();
                parts.add(in.readNBytes(count * STRIDE));
                MESH.put(new String(name, StandardCharsets.UTF_8), new int[]{at, count});
                at += count;
            }
            all = BufferUtils.createByteBuffer(at * STRIDE);
            parts.forEach(all::put);
            all.flip();
        }
        vbo = GL15.glGenBuffers();
        vao = vertices(vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, all, GL15.GL_STATIC_DRAW);
        freeVbo = GL15.glGenBuffers();
        freeVao = vertices(freeVbo);
        lightVbo = GL15.glGenBuffers();
        lightVao = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(lightVao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightVbo);
        int[] size = {3, 4, 4};
        for (int i = 0, off = 0; i < 3; off += size[i++] * 4) {
            GL20.glEnableVertexAttribArray(i);
            GL20.glVertexAttribPointer(i, size[i], GL11.GL_FLOAT, false, 44, off);
        }
        blank = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(0);
        BufferUploader.invalidate();
    }

    private static int vertices(int buffer) {
        int v = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(v);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        for (int i = 0; i < 3; i++) GL20.glEnableVertexAttribArray(i);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, STRIDE, 0);
        GL20.glVertexAttribPointer(1, 3, GL11.GL_BYTE, true, STRIDE, 12);
        GL20.glVertexAttribPointer(2, 4, GL11.GL_UNSIGNED_BYTE, false, STRIDE, 15);
        return v;
    }

    static void program(String name, String vs, String fs) throws IOException {
        int p = GL20.glCreateProgram();
        for (int k = 0; k < 2; k++) {
            int s = GL20.glCreateShader(k == 0 ? GL20.GL_VERTEX_SHADER : GL20.GL_FRAGMENT_SHADER);
            try (var in = open(k == 0 ? vs : fs)) {
                GL20.glShaderSource(s, new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
            GL20.glCompileShader(s);
            if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) throw new IOException((k == 0 ? vs : fs) + ": " + GL20.glGetShaderInfoLog(s, 2000));
            GL20.glAttachShader(p, s);
            GL20.glDeleteShader(s);
        }
        String[] in = name.equals("luz") ? new String[]{"aPos", "aUV", "aCol"} : new String[]{"aPos", "aNor", "aExt"};
        if (!vs.equals("tela.vsh")) for (int i = 0; i < 3; i++) GL20.glBindAttribLocation(p, i, in[i]);
        GL30.glBindFragDataLocation(p, 0, "oCol");
        GL20.glLinkProgram(p);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) throw new IOException(name + ": " + GL20.glGetProgramInfoLog(p, 2000));
        PROG.put(name, p);
        LOC.put(p, new HashMap<>());
    }

    private static int prog;

    static void use(String n) {
        prog = PROG.get(n);
        GL20.glUseProgram(prog);
    }

    private static int loc(String n) { return LOC.get(prog).computeIfAbsent(n, k -> GL20.glGetUniformLocation(prog, k)); }

    static void f(String n, double... v) {
        int l = loc(n);
        if (l < 0) return;
        switch (v.length) {
            case 1 -> GL20.glUniform1f(l, (float) v[0]);
            case 2 -> GL20.glUniform2f(l, (float) v[0], (float) v[1]);
            case 3 -> GL20.glUniform3f(l, (float) v[0], (float) v[1], (float) v[2]);
            default -> GL20.glUniform4f(l, (float) v[0], (float) v[1], (float) v[2], (float) v[3]);
        }
    }

    private static void f(String n, Vec3 v) { f(n, v.x, v.y, v.z); }

    private static final FloatBuffer MAT = BufferUtils.createFloatBuffer(16);

    private static void m(String n, Matrix4f v) {
        MAT.clear();
        GL20.glUniformMatrix4fv(loc(n), false, v.get(MAT));
    }

    static void t(String n, int unit, int id) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GlStateManager._bindTexture(id);
        GL20.glUniform1i(loc(n), unit);
    }

    // ------------------------------------------------------------------ telas internas
    static int texture(int ww, int hh, int format, int layout, int type, int filter) {
        int id = GlStateManager._genTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(id);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, format, ww, hh, 0, layout, type, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 0x813D, 0);
        return id;
    }

    private static final int GL12_CLAMP = 0x812F;

    static int target(int color, int depth) {
        int f = GL30.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, f);
        if (color != 0) GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
        else {
            GL11.glDrawBuffer(GL11.GL_NONE);
            GL11.glReadBuffer(GL11.GL_NONE);
        }
        if (depth != 0) GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depth, 0);
        check();
        return f;
    }

    private static void check() {
        int s = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (s != GL30.GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("framebuffer " + Integer.toHexString(s));
    }

    private static void resize(int ww, int hh, int fx) {
        if (ww == w && hh == h && fx == lastFx) return;
        release();
        w = ww;
        h = hh;
        lastFx = fx;
        samples = Math.min(fx == 2 ? 4 : fx == 1 ? 2 : 0, GL11.glGetInteger(GL30.GL_MAX_SAMPLES));
        if (shadowTex == 0) {
            shadowTex = texture(SHADOW, SHADOW, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST);
            shadowFbo = target(0, shadowTex);
        }
        depthTex = texture(w, h, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST);
        for (int i = 0; i < 4; i++) {
            int d = i == 1 ? 2 : 1;
            tex[i] = texture(Math.max(1, w / d), Math.max(1, h / d), GL30.GL_RGBA16F, GL11.GL_RGBA, GL11.GL_FLOAT, GL11.GL_LINEAR);
            fbo[i] = target(tex[i], i == 0 ? depthTex : 0);
        }
        for (int i = 0; i < MIPS; i++) {
            mipTex[i] = texture(Math.max(1, w >> i + 1), Math.max(1, h >> i + 1), GL30.GL_RGBA16F, GL11.GL_RGBA, GL11.GL_FLOAT, GL11.GL_LINEAR);
            mipFbo[i] = target(mipTex[i], 0);
        }
        msFbo = GL30.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, msFbo);
        msColor = GL30.glGenRenderbuffers();
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, msColor);
        GL30.glRenderbufferStorageMultisample(GL30.GL_RENDERBUFFER, samples, GL30.GL_RGBA16F, w, h);
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_RENDERBUFFER, msColor);
        msDepth = GL30.glGenRenderbuffers();
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, msDepth);
        GL30.glRenderbufferStorageMultisample(GL30.GL_RENDERBUFFER, samples, GL14.GL_DEPTH_COMPONENT24, w, h);
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, msDepth);
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);
        check();
    }

    /** Devolve a memoria de video; a proxima abertura cria de novo. */
    static void release() {
        if (w == 0) return;
        for (int i = 0; i < 4; i++) {
            GlStateManager._glDeleteFramebuffers(fbo[i]);
            GlStateManager._deleteTexture(tex[i]);
        }
        for (int i = 0; i < MIPS; i++) {
            GlStateManager._glDeleteFramebuffers(mipFbo[i]);
            GlStateManager._deleteTexture(mipTex[i]);
        }
        GlStateManager._deleteTexture(depthTex);
        GlStateManager._glDeleteFramebuffers(msFbo);
        GL30.glDeleteRenderbuffers(msColor);
        GL30.glDeleteRenderbuffers(msDepth);
        w = h = 0;
    }

    // ------------------------------------------------------------------ um quadro
    void begin() {
        solid.clear();
        clear.clear();
        lights.clear();
        free.clear();
        glow.clear();
    }

    private void draw(List<Draw> list, boolean shade) {
        for (Draw d : list) {
            int[] r = d.mesh == null ? new int[]{d.first, d.count} : MESH.get(d.mesh);
            if (r == null || r[1] == 0) continue;
            GL30.glBindVertexArray(d.mesh == null ? freeVao : vao);
            m("uModel", d.at);
            if (shade) {
                f("uTint", (d.rgb >> 16 & 255) / 255.0, (d.rgb >> 8 & 255) / 255.0, (d.rgb & 255) / 255.0, d.tint);
                f("uGlow", d.glow);
                f("uAlpha", d.alpha);
                f("uPin", d.pin == null ? new double[]{-1, 0, 0, 0} : new double[]{d.pin[0], d.pin[1], d.pin[2], d.pin[3]});
            }
            GL11.glDrawArrays(GL11.GL_TRIANGLES, r[0], r[1]);
        }
    }

    static void screen(int target, int ww, int hh) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target);
        GlStateManager._viewport(0, 0, ww, hh);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    private void lamps() {
        int n = Math.min(10, lights.size());
        GL20.glUniform1i(loc("uLights"), n);
        for (int i = 0; i < n; i++) {
            Light l = lights.get(i);
            f("uLightPos[" + i + "]", l.at.x, l.at.y, l.at.z, l.reach);
            f("uLightCol[" + i + "]", l.r * l.power, l.g * l.power, l.b * l.power);
        }
    }

    void render(Vec3 cam, Vec3 right, Vec3 up, Vec3 fwd, double fov, double time, ResourceLocation skin) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        try {
            frame(cam, right, up, fwd, fov, time, Minecraft.getInstance().getTextureManager().getTexture(skin).getId(), main.width, main.height, main.frameBufferId, main.getColorTextureId());
        } catch (RuntimeException e) {
            broken = true;
            ModTek.LOGGER.warn("Cena de cinema da Bancada Neural desligada: {}", e.toString());
        }
        // devolve o estado que o resto do jogo espera
        GL30.glBindVertexArray(0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        BufferUploader.invalidate();
        GL20.glUseProgram(0);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        main.bindWrite(true);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.clearColor(0, 0, 0, 0);
    }

    private void frame(Vec3 cam, Vec3 right, Vec3 up, Vec3 fwd, double fov, double time, int skin, int ww, int hh, int out, int world) {
        int fx = ModClientConfig.fxLevel();
        resize(ww, hh, fx);
        lights.sort((a, b) -> Double.compare(b.power, a.power));
        double ty = Math.tan(Math.toRadians(fov) / 2), tx = ty * w / h;
        Matrix4f view = new Matrix4f((float) right.x, (float) up.x, (float) -fwd.x, 0, (float) right.y, (float) up.y, (float) -fwd.y, 0, (float) right.z, (float) up.z, (float) -fwd.z, 0,
                (float) -cam.dot(right), (float) -cam.dot(up), (float) cam.dot(fwd), 1);
        Matrix4f vp = new Matrix4f().perspective((float) Math.toRadians(fov), (float) w / h, NEAR, FAR).mul(view);
        // luz principal: alta, um pouco atras e a esquerda, sempre em cima do trabalho
        Vec3 key = focus.add(-15, 40, 1.5), dir = focus.subtract(key).normalize();
        Matrix4f svp = new Matrix4f().perspective((float) Math.toRadians(72), 1, SNEAR, SFAR).lookAt((float) key.x, (float) key.y, (float) key.z, (float) focus.x, (float) focus.y, (float) focus.z, 0, 0, 1);
        double k = 7 * this.key;
        Vec3 col = new Vec3(k, k * .88, k * .72);

        free.flip();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, freeVbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, free, GL15.GL_STREAM_DRAW);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(true, true, true, true);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, shadowFbo);
        GlStateManager._viewport(0, 0, SHADOW, SHADOW);
        GL11.glClearDepth(1);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        use("sombra");
        m("uVP", svp);
        draw(solid, false);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, msFbo);
        GlStateManager._viewport(0, 0, w, h);
        GL11.glClearColor(0, 0, 0, 0);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        use("cena");
        m("uVP", vp);
        m("uShadowVP", svp);
        t("uShadow", 0, shadowTex);
        t("uSkin", 1, skin);
        f("uCam", cam);
        f("uKeyPos", key);
        f("uKeyDir", dir);
        f("uKeyCol", col);
        f("uTime", time);
        f("uSoft", soft);
        f("uEye", eyePower, gaze.x, gaze.y);
        f("uDay", day);
        lamps();
        draw(solid, true);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.depthMask(false);
        draw(clear, true);
        glow.flip();
        if (glow.hasRemaining()) {
            GL30.glBindVertexArray(lightVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightVbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, glow, GL15.GL_STREAM_DRAW);
            use("luz");
            m("uVP", vp);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, glow.remaining() / 11);
        }
        RenderSystem.disableBlend();
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, msFbo);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo[0]);
        RenderSystem.depthMask(true);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        GL30.glBindVertexArray(blank);
        use("ar");
        t("uDepth", 0, depthTex);
        t("uShadow", 1, shadowTex);
        m("uShadowVP", svp);
        m("uVP", vp);
        f("uCam", cam);
        f("uRight", right);
        f("uUp", up);
        f("uFwd", fwd);
        f("uTan", tx, ty);
        f("uKeyPos", key);
        f("uKeyDir", dir);
        f("uKeyCol", col);
        f("uTime", time);
        lamps();
        screen(fbo[1], Math.max(1, w / 2), Math.max(1, h / 2));
        use("junta");
        t("uColor", 0, tex[0]);
        t("uAir", 1, tex[1]);
        t("uDepth", 2, depthTex);
        t("uWorld", 3, world);
        t("uWorldZ", 4, worldZ);
        f("uWorldFar", Minecraft.getInstance().gameRenderer.getDepthFar());
        f("uDim", dim);
        f("uFocus", focus.subtract(cam).dot(fwd));
        screen(fbo[2], w, h);
        int now = tex[2];
        if (fx > 0) {
            use("foco");
            t("uColor", 0, now);
            f("uFocus", focus.subtract(cam).dot(fwd));
            f("uLens", lens);
            screen(fbo[3], w, h);
            now = tex[3];
        }
        use("desce");
        for (int i = 0; i < MIPS; i++) {
            t("uColor", 0, i == 0 ? now : mipTex[i - 1]);
            f("uFirst", i == 0 ? 1 : 0);
            screen(mipFbo[i], Math.max(1, w >> i + 1), Math.max(1, h >> i + 1));
        }
        use("sobe");
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        for (int i = MIPS - 1; i > 0; i--) {
            t("uColor", 0, mipTex[i]);
            screen(mipFbo[i - 1], Math.max(1, w >> i), Math.max(1, h >> i));
        }
        RenderSystem.disableBlend();
        use("final");
        t("uColor", 0, now);
        t("uBloom", 1, mipTex[0]);
        t("uStreak", 2, mipTex[3]);
        f("uTime", time);
        f("uFade", fade);
        f("uBars", bars);
        f("uPunch", punch);
        screen(out, w, h);
    }
}
