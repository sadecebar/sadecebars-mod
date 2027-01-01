package dev.sadecebar.drills.nucleus.scene;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.sadecebar.drills.nucleus.NucleusShow;
import dev.sadecebar.drills.nucleus.stage.K;
import dev.sadecebar.drills.nucleus.stage.Shot;
import dev.sadecebar.drills.nucleus.stage.Stage;
import net.minecraft.client.Minecraft;

/** How the scene of a dragon pet begins: the "???" does not open. It stands still, everything is silent, then it cracks and swallows the whole screen. It does not know which pet it is. */
final class Suck implements AutoCloseable {
    /** seconds: it cracks, it begins to pull, all is black, the scene may start */
    static final double CRACK = 0.55, PULL = 0.80, DARK = 1.60, END = 1.70;
    private final Shot shot = new Shot();
    /** middle and half size of the three letters, 0..1 of the screen from the lower left corner */
    private final double x, y, w, h;
    private final double[] place = new double[4]; // of the picture the letters are taken from
    private final double a, b;
    private GpuTexture picture, letters;
    private GpuTextureView view, sign;

    /** card = the letters: left, top, right, bottom in pixels of the window */
    Suck(double[] card) {
        var win = Minecraft.getInstance().getWindow();
        a = win.getWidth(); b = win.getHeight();
        x = (card[0] + card[2]) / 2 / a; y = 1 - (card[1] + card[3]) / 2 / b; w = (card[2] - card[0]) / 2 / a; h = (card[3] - card[1]) / 2 / b;
    }

    boolean has() { return view != null; }
    /** Between two pictures the last one still stands there complete, with everything the game wrote on it. Only kept on the graphics card, and only until the scene begins. */
    void take() {
        var from = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuTexture t = from.getColorTexture();
        if (t == null || view != null) return;
        int w = t.getWidth(0), h = t.getHeight(0);
        picture = RenderSystem.getDevice().createTexture("sadecebar screen", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, t.getFormat(), w, h, 1, 1);
        view = RenderSystem.getDevice().createTextureView(picture);
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(t, picture, 0, 0, 0, 0, 0, w, h);
        letters = NucleusShow.picture(place);
        if (letters == null) { // then it goes on without them
            letters = RenderSystem.getDevice().createTexture("sadecebar letters", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.RGBA8_UNORM, 1, 1, 1, 1);
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(letters, new org.joml.Vector4f(0, 0, 0, 0));
        }
        sign = RenderSystem.getDevice().createTextureView(letters);
    }

    void draw(CommandEncoder e, Stage stage, double q, boolean calm, GpuTextureView out) {
        shot.reset();
        double k = K.go(q, PULL, DARK - 0.02), pull = Math.pow(k, 2.3) * 5.2, gone = K.go(q, DARK - 0.30, DARK - 0.04);
        shot.time = q;
        shot.bendX = (float) x; shot.bendY = (float) y; shot.bendRadius = (float) w; shot.bendPower = (float) h;
        double jump = 1 + 0.10 * K.hit(q, CRACK, 0.05) + 0.06 * K.soft(k * 2), size = jump * (1 - K.in(gone));
        shot.split = (float) pull; shot.focus = (float) (0.55 * Math.pow(k, 1.6)); shot.blur = (float) size; shot.color = (float) K.soft(q, CRACK - 0.01, CRACK + 0.05);
        shot.fadeAmount = (float) ((calm ? 0.3 : 0.9) * (0.5 * K.hit(q, CRACK, 0.06) + K.soft(gone) * (1 - K.soft(q, DARK - 0.04, DARK))));
        shot.alpha = (float) K.soft(q, DARK - 0.03, DARK);
        shot.foot = (float) (place[0] / a); shot.footNear = (float) (1 - place[3] / b); shot.footHigh = (float) ((place[2] - place[0]) / a); shot.calm = (float) ((place[3] - place[1]) / b);
        stage.suck(e, shot, view, sign, out);
    }

    @Override public void close() { if (view != null) view.close(); if (picture != null) picture.close(); if (sign != null) sign.close(); if (letters != null) letters.close(); view = sign = null; picture = letters = null; }
}
