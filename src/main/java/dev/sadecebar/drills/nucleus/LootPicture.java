package dev.sadecebar.drills.nucleus;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.util.List;

/**
 * Draws all items of the pop-up into one see-through picture: the real models with depth, seen by a real camera, with a light from the upper left.
 * The picture is made twice as large as it is shown, so the edges are smooth. The same picture in black, a little moved, is the soft shadow behind them.
 */
final class LootPicture extends PictureInPictureRenderer<LootPicture.State> {
    /** One model. x y = its middle in screen pixels, size in pixels, angles in degrees. */
    record Thing(LootModel model, double x, double y, double size, double turn, double tilt, double roll) {}
    /** x0 .. y1 in GUI pixels, all else in pixels of the screen. unit = see LootLayout. */
    record State(int x0, int y0, int x1, int y1, List<Thing> things, double unit, float alpha, int sharp) implements PictureInPictureRenderState {
        @Override public float scale() { return 1; }
        @Override public ScreenRectangle scissorArea() { return null; }
        @Override public ScreenRectangle bounds() { return PictureInPictureRenderState.getBounds(x0, y0, x1, y1, null); }
    }

    private static final Vector3f KEY = new Vector3f(-0.30f, 0.62f, 0.73f).normalize().mul(0.95f), FILL = new Vector3f(0.85f, -0.10f, 0.45f).normalize().mul(0.32f);
    private final Projection lens = new Projection();
    private final ProjectionMatrixBuffer lensBuffer = new ProjectionMatrixBuffer("Sadecebar's Mod loot");
    private SubmitNodeStorage storage = new SubmitNodeStorage();
    private GpuTexture color, depth;
    private GpuTextureView colorView, depthView;
    private GpuBuffer lights;
    /** how long the last picture took on the processor, for tests */
    static double millis;

    @Override public Class<State> getRenderStateClass() { return State.class; }
    @Override protected String getTextureLabel() { return "sadecebar loot"; }
    @Override protected void renderToTexture(State s, PoseStack p, SubmitNodeCollector c) {}

    @Override public void prepare(State s, GuiRenderState gui, FeatureRenderDispatcher features, int guiScale) {
        try {
            long t = System.nanoTime();
            picture(s, features, guiScale);
            show(s, gui, guiScale);
            millis = (System.nanoTime() - t) / 1e6;
        } catch (Throwable t) { storage = new SubmitNodeStorage(); if (GemFly.busy() && !LootShow.busy() && !ScathaCard.busy()) GemFly.fail(t); else LootShow.fail("drawing the models", t); }
    }

    private void picture(State s, FeatureRenderDispatcher features, int gui) {
        int shownW = (s.x1 - s.x0) * gui, shownH = (s.y1 - s.y0) * gui, q = Math.max(1, Math.min(s.sharp, 8192 / Math.max(shownW, shownH)));
        target(shownW * q, shownH * q);
        left = s.x0 * gui; top = s.y0 * gui; right = s.x1 * gui; bottom = s.y1 * gui;
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, new Vector4f(0, 0, 0, 0), depth, 0.0);
        // the camera stands so far away that one unit at the place of the items is one pixel of the screen
        double far = 1700 * s.unit;
        lens.setupPerspective((float) (far * 0.4), (float) (far * 2), (float) Math.toDegrees(2 * Math.atan(shownH / 2.0 / far)), shownW, shownH);
        GpuBufferSlice before = RenderSystem.getShaderLights();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.outputColorTextureOverride = colorView;
        RenderSystem.outputDepthTextureOverride = depthView;
        try {
            RenderSystem.setProjectionMatrix(lensBuffer.getBuffer(lens), ProjectionType.PERSPECTIVE);
            RenderSystem.setShaderLights(lights());
            for (Thing i : s.things) {
                if (i.size < 1) continue;
                PoseStack p = new PoseStack();
                p.translate(i.x - s.x0 * (double) gui - shownW / 2.0, shownH / 2.0 - (i.y - s.y0 * (double) gui), -far);
                p.mulPose(new Quaternionf().rotationX((float) Math.toRadians(i.tilt)).rotateY((float) Math.toRadians(i.turn)).rotateZ((float) Math.toRadians(i.roll)));
                float k = (float) (i.size / i.model.size);
                p.scale(k, k, k * i.model.deep);
                p.translate(-i.model.x, -i.model.y, -i.model.z);
                i.model.submit(p, storage);
            }
            features.renderAllFeatures(storage);
        } finally {
            RenderSystem.outputColorTextureOverride = null;
            RenderSystem.outputDepthTextureOverride = null;
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.restoreProjectionMatrix();
            if (before != null) RenderSystem.setShaderLights(before);
        }
    }

    private void show(State s, GuiRenderState g, int gui) {
        double u = s.unit;
        for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; blit(s, g, gui, Math.cos(a) * 2.2 * u, Math.sin(a) * 2.2 * u + 1 * u, 0.12f * s.alpha, 0); }
        for (int i = 0; i < 10; i++) { double a = (i + 0.5) * Math.PI / 5; blit(s, g, gui, Math.cos(a) * 6.5 * u, Math.sin(a) * 6.5 * u + 6 * u, 0.055f * s.alpha, 0); }
        blit(s, g, gui, 0, 0, s.alpha, 255);
    }
    private void blit(State s, GuiRenderState g, int gui, double dx, double dy, float alpha, int light) {
        int a = Math.round(alpha * 255), c = Math.round(alpha * light);
        if (a <= 0) return;
        g.addBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, TextureSetup.singleTexture(colorView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
                new Matrix3x2f().translation((float) (dx / gui), (float) (dy / gui)), s.x0, s.y0, s.x1, s.y1, 0, 1, 1, 0, a << 24 | c << 16 | c << 8 | c, null));
    }

    private GpuBufferSlice lights() {
        if (lights == null) {
            lights = RenderSystem.getDevice().createBuffer(() -> "sadecebar loot lights", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, Lighting.UBO_SIZE);
            try (MemoryStack m = MemoryStack.stackPush()) { RenderSystem.getDevice().createCommandEncoder().writeToBuffer(lights.slice(), Std140Builder.onStack(m, Lighting.UBO_SIZE).putVec3(KEY).putVec3(FILL).get()); }
        }
        return lights.slice(0, Lighting.UBO_SIZE);
    }

    private void target(int w, int h) {
        if (color != null && color.getWidth(0) == w && color.getHeight(0) == h) return;
        free();
        last = this;
        GpuDevice d = RenderSystem.getDevice();
        color = d.createTexture("sadecebar loot", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        colorView = d.createTextureView(color);
        depth = d.createTexture("sadecebar loot depth", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST, GpuFormat.D32_FLOAT, w, h, 1, 1);
        depthView = d.createTextureView(depth);
    }
    private static LootPicture last;
    private int left, top, right, bottom; // where the last picture was on the screen

    /** A copy of the last picture, see-through where nothing is. place gets where it was: left, top, right, bottom in pixels of the screen. null = there is none. (The game can only copy whole pictures.) */
    static GpuTexture copy(double[] place) {
        LootPicture p = last;
        if (p == null || p.color == null) return null;
        int w = p.color.getWidth(0), h = p.color.getHeight(0);
        GpuTexture t = RenderSystem.getDevice().createTexture("sadecebar letters", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(p.color, t, 0, 0, 0, 0, 0, w, h);
        place[0] = p.left; place[1] = p.top; place[2] = p.right; place[3] = p.bottom;
        return t;
    }
    /** Gives the memory of the picture back until the next run. */
    static void release() { if (last != null) last.free(); last = null; }
    static boolean holds() { return last != null; }
    private void free() {
        if (colorView != null) colorView.close();
        if (color != null) color.close();
        if (depthView != null) depthView.close();
        if (depth != null) depth.close();
        color = depth = null; colorView = depthView = null;
    }
    @Override public void close() { free(); if (lights != null) lights.close(); lights = null; lensBuffer.close(); super.close(); }
}
