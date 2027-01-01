package dev.sadecebar.drills.nucleus.stage;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQueryPool;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * A small 3D stage with its own pictures, lights and shaders. It never touches the picture of the world, so shader mods and Sodium are not involved.
 * Only the graphics layer of the game is used, no direct OpenGL, so it does not matter which backend is running.
 * <p>Order: shadow, solid things, light, dust in the air, glow around bright places, look, smooth edges.
 */
public final class Stage implements AutoCloseable {
    public static final VertexFormat FORMAT = VertexFormat.builder(0).addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("Normal", GpuFormat.RGBA8_SNORM).addAttribute("UV0", GpuFormat.RG32_FLOAT)
            .addAttribute("Color", GpuFormat.RGBA8_UNORM).addAttribute("Mat", GpuFormat.RGBA8_UNORM).build();
    private static final int USE = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_SRC;
    private static final GpuFormat HDR = GpuFormat.RGBA16_FLOAT;
    private static final int GLOW_LEVELS = 6;

    /** One thing to draw. picture null = the block pictures. corners null = still on its way to the graphics card. */
    public static final class Draw {
        private volatile GpuBufferSlice corners;
        private final int count; private final GpuTextureView picture; private final GpuSampler sampler; private final boolean shadow;
        private Draw(GpuBufferSlice corners, int count, GpuTextureView picture, GpuSampler sampler, boolean shadow) { this.corners = corners; this.count = count; this.picture = picture; this.sampler = sampler; this.shadow = shadow; }
        public boolean there() { return corners != null; }
    }
    /** Corners that were made on another thread and wait for their turn. */
    private static final class Load { final Draw to; final ByteBuffer from; GpuBuffer buffer; int sent; Load(Draw to, ByteBuffer from) { this.to = to; this.from = from; } }
    private final java.util.concurrent.ConcurrentLinkedQueue<Load> loads = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private int compiled;
    private boolean tilesThere;

    private final class Target implements AutoCloseable {
        final GpuTexture t; final GpuTextureView v; final int w, h;
        Target(String name, GpuFormat f, int w, int h) { this.w = Math.max(1, w); this.h = Math.max(1, h); t = device.createTexture("nucleus " + name, USE, f, this.w, this.h, 1, 1); v = device.createTextureView(t); }
        @Override public void close() { v.close(); t.close(); }
    }

    private final GpuDevice device = RenderSystem.getDevice();
    private final RenderPipeline shadowTiles, shadowPicture, litTiles, litPicture, glow, air, airLow, airBlur, downFirst, down, up, last, smooth, calm, smoothCalm, suck;
    private final List<RenderPipeline> all = new ArrayList<>();
    private final String suffix;
    private final ShaderSource source;
    public final Tiles tiles = new Tiles();
    private Target scene, depth, shadow, shadowDepth, airTo, airDone, look;
    private Target[] glows;
    private Target[] calms; // only made when less flashing is on: this picture and the one before
    private int width, height, quality = -1;
    private final List<GpuBuffer> buffers = new ArrayList<>();
    private final ByteBuffer frame = MemoryUtil.memAlloc(2048);
    private final boolean zeroToOne = device.getDeviceInfo().isZZeroToOne();
    private final GpuQueryPool clock = device.createTimestampQueryPool(2);
    private boolean clockUsed;
    public double gpuMillis = -1;
    public final Matrix4f viewProj = new Matrix4f();

    /** source null = the shaders from the mod file. suffix makes the names new when shaders are tried out. */
    public Stage(ShaderSource source, String suffix) {
        this.source = source;
        this.suffix = suffix;
        BindGroupLayout frameOnly = BindGroupLayout.builder().withUniform("Frame", UniformType.UNIFORM_BUFFER).build();
        DepthStencilState solid = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true), seen = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
        ColorTargetState plain = new ColorTargetState(Optional.empty(), HDR, ColorTargetState.WRITE_ALL), add = new ColorTargetState(Optional.of(BlendFunction.ADDITIVE), HDR, ColorTargetState.WRITE_ALL);
        ColorTargetState far = new ColorTargetState(Optional.empty(), GpuFormat.R32_FLOAT, ColorTargetState.WRITE_ALL);
        shadowTiles = build(corners("shadow_tiles", "shadow", "shadow").withShaderDefine("TILES").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("Sampler0")).withColorTargetState(far).withDepthStencilState(solid).withCull(false));
        shadowPicture = build(corners("shadow_picture", "shadow", "shadow").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("Sampler0")).withColorTargetState(far).withDepthStencilState(solid).withCull(false));
        litTiles = build(corners("lit_tiles", "lit", "lit").withShaderDefine("TILES").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("ShadowMap", "Sampler0")).withColorTargetState(plain).withDepthStencilState(solid).withCull(true));
        litPicture = build(corners("lit_picture", "lit", "lit").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("ShadowMap", "Sampler0")).withColorTargetState(plain).withDepthStencilState(solid).withCull(false));
        glow = build(corners("glow", "glow", "glow").withBindGroupLayout(frameOnly).withColorTargetState(add).withDepthStencilState(seen).withCull(false));
        air = build(screen("air", "air").withShaderDefine("STEPS", 28).withShaderDefine("CORNERS").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("ShadowMap", "DepthMap")).withColorTargetState(plain));
        airLow = build(screen("air_low", "air").withShaderDefine("STEPS", 10).withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("ShadowMap", "DepthMap")).withColorTargetState(plain));
        airBlur = build(screen("air_blur", "airblur").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("In", "DepthMap")).withColorTargetState(plain));
        downFirst = build(screen("down_first", "down").withShaderDefine("FIRST").withBindGroupLayout(samplers("In")).withColorTargetState(plain));
        down = build(screen("down", "down").withBindGroupLayout(samplers("In")).withColorTargetState(plain));
        up = build(screen("up", "up").withBindGroupLayout(samplers("In")).withColorTargetState(add));
        last = build(screen("final", "final").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("Scene", "Air", "Bloom", "Soft", "DepthMap")).withColorTargetState(ColorTargetState.DEFAULT));
        smooth = build(screen("smooth", "smooth").withBindGroupLayout(samplers("In")).withColorTargetState(ColorTargetState.DEFAULT));
        calm = build(screen("calm", "calm").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("In", "Was")).withColorTargetState(plain));
        smoothCalm = build(screen("smooth_calm", "smooth").withShaderDefine("CALM").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("In", "Calm")).withColorTargetState(ColorTargetState.DEFAULT));
        suck = build(screen("suck", "suck").withBindGroupLayout(frameOnly).withBindGroupLayout(samplers("In", "Sign")).withColorTargetState(ColorTargetState.DEFAULT));
    }

    /** The "???" swallows this picture of the screen. What the numbers of the shot mean stands in suck.fsh. */
    public void suck(CommandEncoder e, Shot s, GpuTextureView screen, GpuTextureView sign, GpuTextureView out) {
        pass(e, suck, out, put(e, s), "In", screen, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), "Sign", sign, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
    }

    private static Identifier id(String s) { return Identifier.fromNamespaceAndPath("sadecebar_drills", s); }
    private static BindGroupLayout samplers(String... names) { var b = BindGroupLayout.builder(); for (String n : names) b.withSampler(n); return b.build(); }
    private RenderPipeline.Builder corners(String name, String v, String f) { return RenderPipeline.builder().withLocation(id("pipeline/nucleus_" + name + suffix)).withVertexShader(id("nucleus/" + v + suffix)).withFragmentShader(id("nucleus/" + f + suffix)).withVertexBinding(0, FORMAT).withPrimitiveTopology(PrimitiveTopology.QUADS); }
    private RenderPipeline.Builder screen(String name, String f) { return RenderPipeline.builder().withLocation(id("pipeline/nucleus_" + name + suffix)).withVertexShader(id("nucleus/screen" + suffix)).withFragmentShader(id("nucleus/" + f + suffix)).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false); }
    private RenderPipeline build(RenderPipeline.Builder b) { RenderPipeline p = b.build(); all.add(p); return p; }

    /** Compiles all shaders. Slow once, so it is done long before a scene starts. false = one of them does not work here. */
    public boolean prepare() {
        tiles.read();
        while (!step()) { }
        return works;
    }
    public boolean works = true;
    /** One small piece of prepare(), so no picture of the game takes long. tiles.read() has to be done before. true = finished, then look at {@link #works}. */
    public boolean step() {
        if (works && compiled < all.size()) {
            RenderPipeline p = all.get(compiled++);
            if (!(source == null ? device.precompilePipeline(p) : device.precompilePipeline(p, source)).isValid()) { System.err.println("[sadecebar_drills] stage shader does not work here: " + p.getLocation()); works = false; }
            return false;
        }
        if (works && !tilesThere) { tilesThere = tiles.send(); return false; }
        return true;
    }
    /** Sends waiting corners to the graphics card for about this long. true = nothing is waiting. */
    public boolean send(double millis) {
        long end = System.nanoTime() + (long) (millis * 1e6);
        for (Load l; (l = loads.peek()) != null; ) {
            int all = l.from.capacity(), n = Math.min(1 << 19, all - l.sent);
            if (l.buffer == null) { l.buffer = device.createBuffer(() -> "nucleus scene", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, (long) all); buffers.add(l.buffer); }
            device.createCommandEncoder().writeToBuffer(l.buffer.slice(l.sent, n), l.from.slice(l.sent, n).order(java.nio.ByteOrder.nativeOrder()));
            l.sent += n;
            if (l.sent == all) { l.to.corners = l.buffer.slice(); MemoryUtil.memFree(l.from); loads.poll(); }
            if (System.nanoTime() > end) break;
        }
        return loads.isEmpty();
    }
    /** Gives one thing of a finished scene back. */
    public void drop(Draw d) {
        for (Load l : loads) if (l.to == d) { loads.remove(l); MemoryUtil.memFree(l.from); if (l.buffer != null) { l.buffer.close(); buffers.remove(l.buffer); } }
        GpuBufferSlice c = d.corners; d.corners = null;
        if (c != null) { c.buffer().close(); buffers.remove(c.buffer()); }
    }
    private void empty() { for (Load l; (l = loads.poll()) != null; ) MemoryUtil.memFree(l.from); for (GpuBuffer b : buffers) b.close(); buffers.clear();
        for (int i = 0; i < turns.length; i++) if (turns[i] != null) { turns[i].close(); turns[i] = null; }
        used = need = 0; most = 1 << 20;
    }
    /** Gives the pictures it draws into back until the next size(). */
    public void shrink() { empty(); free(); width = height = 0; }
    /** Gives everything back except the shaders, which are tiny. After this, or when the game has loaded its packs again: tiles.read(), then step() until it is done. */
    public void rest(boolean shadersToo) { shrink(); tiles.close(); tilesThere = false; if (shadersToo) { compiled = 0; works = true; } }
    /** Bytes on the graphics card, for tests. */
    public long memory() {
        long n = 0;
        for (GpuBuffer b : buffers) n += b.size();
        for (GpuBuffer b : turns) if (b != null) n += b.size();
        for (Target t : new Target[]{scene, depth, shadow, shadowDepth, airTo, airDone, look}) if (t != null) n += (long) t.w * t.h * (t.t.getFormat() == HDR ? 8 : 4);
        if (glows != null) for (Target t : glows) n += (long) t.w * t.h * 8;
        if (calms != null) for (Target t : calms) n += (long) t.w * t.h * 8;
        return n + tiles.memory();
    }

    /** Things that never move keep their buffer on the graphics card. */
    public Draw still(Geo g, GpuTextureView picture, GpuSampler s, boolean shadow) {
        if (!RenderSystem.isOnRenderThread()) { // built on the side: only the numbers are kept, send() does the rest
            ByteBuffer from = g.data(), copy = MemoryUtil.memAlloc(Math.max(Geo.SIZE, from.remaining()));
            MemoryUtil.memCopy(from, copy);
            Draw d = new Draw(null, g.corners(), picture, s, shadow);
            loads.add(new Load(d, copy));
            return d;
        }
        GpuBuffer b = device.createBuffer(() -> "nucleus scene", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, g.data());
        buffers.add(b);
        return new Draw(b.slice(), g.corners(), picture, s, shadow);
    }
    /** Only for this frame. */
    public Draw moving(CommandEncoder e, Geo g, GpuTextureView picture, GpuSampler s, boolean shadow) {
        if (g.empty()) return null;
        return new Draw(lend(e, g.data()), g.corners(), picture, s, shadow);
    }
    /** Corners of moving things: a few buffers take turns. With new ones in every picture the graphics card had to find room for them, and with Sodium the game waited for that. */
    private final GpuBuffer[] turns = new GpuBuffer[4];
    private int turn;
    private long used, need, most = 1 << 20; // bytes: of this buffer, of this picture, of the biggest picture so far
    private GpuBufferSlice lend(CommandEncoder e, ByteBuffer b) {
        int n = b.remaining();
        if (need == 0 && (turns[turn] == null || turns[turn].size() < most)) {
            if (turns[turn] != null) turns[turn].close();
            turns[turn] = device.createBuffer(() -> "nucleus moving", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, most * 3 / 2);
        }
        need += n;
        GpuBuffer t = turns[turn];
        if (t == null || used + n > t.size()) return e.transientMemory().uploadGpu(b, Geo.SIZE, GpuBuffer.USAGE_VERTEX); // only until the next turn
        GpuBufferSlice to = t.slice(used, n);
        e.writeToBuffer(to, b);
        used += n;
        return to;
    }
    private void next() { most = Math.max(most, need); used = need = 0; turn = (turn + 1) % turns.length; }

    public void size(int w, int h, int quality) {
        if (w == width && h == height && quality == this.quality) return;
        free();
        width = w; height = h; this.quality = quality;
        double k = quality == 0 ? 0.6 : 1;
        int sw = (int) (w * k), sh = (int) (h * k), map = quality == 0 ? 768 : quality == 1 ? 1536 : 2048;
        scene = new Target("scene", HDR, sw, sh); depth = new Target("depth", GpuFormat.D32_FLOAT, sw, sh);
        shadow = new Target("shadow", GpuFormat.R32_FLOAT, map, map); shadowDepth = new Target("shadow depth", GpuFormat.D32_FLOAT, map, map);
        airTo = new Target("air", HDR, sw / 2, sh / 2); airDone = new Target("air done", HDR, sw / 2, sh / 2);
        look = new Target("look", GpuFormat.RGBA8_UNORM, w, h);
        glows = new Target[GLOW_LEVELS];
        int gh = Math.min(sh / 2, 360), gw = (int) Math.round(gh * (double) sw / sh); // always the same steps, so the glow is as wide on every screen
        for (int i = 0; i < GLOW_LEVELS; i++) glows[i] = new Target("glow " + i, HDR, gw >> i, gh >> i);
    }

    private void free() {
        for (Target t : new Target[]{scene, depth, shadow, shadowDepth, airTo, airDone, look}) if (t != null) t.close();
        if (glows != null) for (Target t : glows) t.close();
        scene = depth = shadow = shadowDepth = airTo = airDone = look = null;
        glows = null;
        if (calms != null) for (Target t : calms) t.close();
        calms = null;
    }

    @Override public void close() { free(); empty(); tiles.close(); clock.close(); MemoryUtil.memFree(frame); }

    private Matrix4f lens(double degrees, double wide, double near, double far) { return new Matrix4f().setPerspective((float) Math.toRadians(degrees), (float) wide, (float) far, (float) near, zeroToOne); }

    private GpuBufferSlice put(CommandEncoder e, Shot s) {
        double wide = width / (double) height, lens = s.lens;
        if (wide < 16 / 9.0) lens = 2 * Math.toDegrees(Math.atan(Math.tan(Math.toRadians(lens / 2)) * 16 / 9.0 / wide)); // a narrow window sees as much to the sides as a wide one
        Vector3f dir = new Vector3f(s.look).sub(s.cam).normalize(), side = new Vector3f(dir).cross(0, 1, 0);
        if (side.lengthSquared() < 1e-6) side.set(1, 0, 0);
        side.normalize();
        Vector3f top = new Vector3f(side).cross(dir).normalize();
        double c = Math.cos(Math.toRadians(s.roll)), z = Math.sin(Math.toRadians(s.roll));
        Vector3f right = new Vector3f(side).mul((float) c).add(new Vector3f(top).mul((float) z)), up = new Vector3f(top).mul((float) c).sub(new Vector3f(side).mul((float) z));
        viewProj.set(lens(lens, wide, 0.05, 160)).mul(new Matrix4f().setLookAt(s.cam, new Vector3f(s.cam).add(dir), up));
        Matrix4f light = new Matrix4f();
        if (s.shadow) {
            Vector3f d = new Vector3f(s.keyAt).sub(s.key).normalize();
            light.set(lens(s.keyLens, 1, 0.1, 120)).mul(new Matrix4f().setLookAt(s.key, new Vector3f(s.key).add(d), Math.abs(d.y) > 0.95 ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)));
        }
        ByteBuffer b = frame.clear();
        mat(b, viewProj); mat(b, new Matrix4f(viewProj).invert()); mat(b, light);
        v(b, s.cam, s.time); v(b, right, zeroToOne ? 1 : 0); v(b, up, s.lights.size());
        v(b, s.sky, s.bump); v(b, s.ground, s.corners); v(b, s.fog, s.fogThick);
        v(b, s.fogFloor, s.fogFall, s.fogStart, s.air);
        v(b, s.key, s.keyReach); v(b, s.keyColor, s.keyOutside); v(b, s.keySoft, s.keyBias, shadow.w, s.shadow ? 1 : 0);
        v(b, s.rim, s.rimPower); v(b, s.rimDir, s.fire); v(b, s.shock, s.shockRadius); v(b, s.shockColor, s.shockWide);
        v(b, s.exposure, s.bloom, s.vignette, s.grain); v(b, s.split, s.focus, s.blur, s.color);
        v(b, (s.fade >> 16 & 255) / 255.0, (s.fade >> 8 & 255) / 255.0, (s.fade & 255) / 255.0, s.fadeAmount);
        v(b, s.bendX, s.bendY, s.bendRadius, s.bendPower); v(b, width, height, 1.0 / width, 1.0 / height); v(b, s.seeThrough ? 1 : 0, s.bars, s.contrast, s.alpha);
        v(b, s.inkAt, s.inkRadius); v(b, s.inkHeight, s.inkStreaks, s.inkLeft, s.ink ? 1 : 0); v(b, s.waterLevel, s.water ? 1 : 0, s.waterWaves, s.waterClear); v(b, s.waterColor, s.waterSmall);
        v(b, s.lineAt, s.lineGray, s.line ? 1 : 0, s.lineLight); v(b, s.lineColor, s.lineWide);
        v(b, s.foot, s.footNear, s.footHigh, s.calm);
        v(b, s.move, s.move.lengthSquared() > 1e-6 ? 1 : 0); v(b, s.stillX, s.stillZ, s.stillWide, s.shockAll ? 1 : 0); v(b, s.stillAt, s.stillRadius); v(b, s.ruby, s.rubyDim, s.rubyShare, s.top); v(b, s.gold, s.goldFar); v(b, Math.toRadians(s.goldFirst), s.goldTurn, s.goldWide, s.goldIdle);
        v(b, s.frostZ, s.frostY, s.frostEdge, s.frost ? 1 : 0); v(b, s.crackAt, s.crackFar); v(b, s.crack, s.iceGlow);
        for (int i = 0; i < 6; i++) { Shot.Ripple r = i < s.ripples.size() ? s.ripples.get(i) : null; if (r == null) v(b, 0, 0, 0, 0); else v(b, r.x(), r.z(), r.radius(), r.power()); }
        for (int i = 0; i < 16; i++) { Shot.Light l = i < s.lights.size() ? s.lights.get(i) : null; if (l == null) v(b, 0, 0, 0, 0); else v(b, l.x(), l.y(), l.z(), l.reach()); }
        for (int i = 0; i < 16; i++) { Shot.Light l = i < s.lights.size() ? s.lights.get(i) : null; if (l == null) v(b, 0, 0, 0, 0); else v(b, l.r(), l.g(), l.b(), 0); }
        b.flip();
        return e.transientMemory().uploadGpu(b, 256, GpuBuffer.USAGE_UNIFORM);
    }
    private static void mat(ByteBuffer b, Matrix4f m) { m.get(b); b.position(b.position() + 64); }
    private static void v(ByteBuffer b, Vector3f a, double w) { v(b, a.x, a.y, a.z, w); }
    private static void v(ByteBuffer b, double x, double y, double z, double w) { b.putFloat((float) x).putFloat((float) y).putFloat((float) z).putFloat((float) w); }

    /** Draws one picture into out. solid = lit things, shine = additive light, both already in the world. */
    public void render(CommandEncoder e, Shot s, List<Draw> solid, Draw shine, GpuTextureView out) {
        if (clockUsed) { var a = clock.getValue(0); var b = clock.getValue(1); if (a.isPresent() && b.isPresent()) gpuMillis = (b.getAsLong() - a.getAsLong()) * (double) device.getDeviceInfo().timestampPeriod() / 1e6; }
        e.writeTimestamp(clock, 0);
        if (s.calm > 0 && calms == null) { calms = new Target[]{new Target("calm a", HDR, 32, 18), new Target("calm b", HDR, 32, 18)}; s.calm = 1; } // nothing to remember yet
        GpuBufferSlice f = put(e, s);
        GpuSampler near = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST), soft = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        int most = 0;
        for (Draw d : solid) if (d != null) most = Math.max(most, d.count);
        if (shine != null) most = Math.max(most, shine.count);
        var index = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer quads = most == 0 ? null : index.getBuffer(most / 4 * 6);

        try (RenderPass p = e.createRenderPass(() -> "nucleus shadow", shadow.v, Optional.<Vector4fc>of(new Vector4f(1e6f, 0, 0, 1)), shadowDepth.v, OptionalDouble.of(0))) {
            if (s.shadow) for (Draw d : solid) if (d != null && d.shadow && d.corners != null) {
                p.setPipeline(d.picture == null ? shadowTiles : shadowPicture);
                p.setUniform("Frame", f);
                p.bindTexture("Sampler0", d.picture == null ? tiles.view : d.picture, d.picture == null ? near : d.sampler);
                p.setVertexBuffer(0, d.corners); p.setIndexBuffer(quads, index.type());
                p.drawIndexed(d.count / 4 * 6, 1, 0, 0, 0);
            }
        }
        try (RenderPass p = e.createRenderPass(() -> "nucleus things", scene.v, Optional.<Vector4fc>of(new Vector4f(s.seeThrough ? 0 : s.fog.x, s.seeThrough ? 0 : s.fog.y, s.seeThrough ? 0 : s.fog.z, 1)), depth.v, OptionalDouble.of(0))) {
            for (Draw d : solid) if (d != null && d.corners != null) {
                p.setPipeline(d.picture == null ? litTiles : litPicture);
                p.setUniform("Frame", f);
                p.bindTexture("ShadowMap", shadow.v, near);
                p.bindTexture("Sampler0", d.picture == null ? tiles.view : d.picture, d.picture == null ? near : d.sampler);
                p.setVertexBuffer(0, d.corners); p.setIndexBuffer(quads, index.type());
                p.drawIndexed(d.count / 4 * 6, 1, 0, 0, 0);
            }
            if (shine != null) {
                p.setPipeline(glow);
                p.setUniform("Frame", f);
                p.setVertexBuffer(0, shine.corners); p.setIndexBuffer(quads, index.type());
                p.drawIndexed(shine.count / 4 * 6, 1, 0, 0, 0);
            }
        }
        pass(e, quality == 0 ? airLow : air, airTo.v, f, "ShadowMap", shadow.v, near, "DepthMap", depth.v, near);
        pass(e, airBlur, airDone.v, f, "In", airTo.v, near, "DepthMap", depth.v, near);
        pass(e, downFirst, glows[0].v, null, "In", scene.v, soft);
        for (int i = 1; i < GLOW_LEVELS; i++) pass(e, down, glows[i].v, null, "In", glows[i - 1].v, soft);
        for (int i = GLOW_LEVELS - 1; i > 0; i--) add(e, glows[i - 1].v, glows[i].v, soft);
        boolean slow = s.calm > 0 && !s.seeThrough, two = quality > 0 && !s.seeThrough || slow;
        pass(e, last, two ? look.v : out, f, "Scene", scene.v, soft, "Air", airDone.v, soft, "Bloom", glows[0].v, soft, "Soft", glows[1].v, soft, "DepthMap", depth.v, near);
        if (slow) {
            Target was = calms[0], now = calms[1];
            pass(e, calm, now.v, f, "In", look.v, soft, "Was", was.v, soft);
            pass(e, smoothCalm, out, f, "In", look.v, soft, "Calm", now.v, soft);
            calms[0] = now; calms[1] = was;
        } else if (two) pass(e, smooth, out, null, "In", look.v, soft);
        e.writeTimestamp(clock, 1);
        clockUsed = true;
        next();
    }

    private void pass(CommandEncoder e, RenderPipeline r, GpuTextureView to, GpuBufferSlice f, Object... textures) {
        try (RenderPass p = e.createRenderPass(() -> "nucleus " + r.getLocation().getPath(), to, Optional.<Vector4fc>of(new Vector4f(0, 0, 0, 0)))) { draw(p, r, f, textures); }
    }
    private void add(CommandEncoder e, GpuTextureView to, GpuTextureView from, GpuSampler s) {
        try (RenderPass p = e.createRenderPass(() -> "nucleus glow", to, Optional.<Vector4fc>empty())) { draw(p, up, null, "In", from, s); }
    }
    private static void draw(RenderPass p, RenderPipeline r, GpuBufferSlice f, Object... textures) {
        p.setPipeline(r);
        if (f != null) p.setUniform("Frame", f);
        for (int i = 0; i < textures.length; i += 3) p.bindTexture((String) textures[i], (GpuTextureView) textures[i + 1], (GpuSampler) textures[i + 2]);
        p.draw(3, 1, 0, 0);
    }
}
