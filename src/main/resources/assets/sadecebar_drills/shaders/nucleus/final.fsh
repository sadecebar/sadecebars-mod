#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
uniform sampler2D Scene;
uniform sampler2D Air;
uniform sampler2D Bloom;
uniform sampler2D Soft;
uniform sampler2D DepthMap;
in vec2 uv;
out vec4 frag;

float curve(float x) { return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0); }
vec3 film(vec3 x) { // keeps gold golden: bright light goes to white slowly instead of turning yellow-green
    float m = max(x.r, max(x.g, x.b));
    if (m <= 1e-5) return vec3(0.0);
    vec3 each = vec3(curve(x.r), curve(x.g), curve(x.b)), hue = x / m * curve(m);
    vec3 c = mix(hue, each, 0.30);
    return mix(c, vec3(1.0), smoothstep(7.0, 60.0, m) * 0.75);
}

float rush(vec3 p) { return min(max(smoothstep(0.0, 0.5, length(p.xz - StillA.xy) - StillA.z), max(step(p.y, 0.03), step(2.4, p.y))), max(smoothstep(0.0, 0.6, length(p - StillB.xyz) - StillB.w), step(p.y, 0.03))); } // 0 = stays sharp
// what rushes past gets smeared along its way, you and the pet stay sharp
vec3 rushing(vec2 u) {
    vec3 c = texture(Scene, u).rgb;
    if (Move.w < 0.5) return c;
    vec3 p = worldAt(u, max(texture(DepthMap, u).r, 1e-5));
    float much = rush(p);
    if (much <= 0.0) return c;
    c = min(c, texture(Soft, u).rgb * 3.0 + 0.1);
    float all = 1.0, turn = (hash12(gl_FragCoord.xy + 7.0) - 0.5) * 0.8;
    for (int i = 0; i < 16; i++) {
        vec4 q = ViewProj * vec4(p + Move.xyz * much * ((float(i) + 0.5 + turn) / 16.0 - 0.5), 1.0);
        if (q.w < 0.1) continue;
        vec2 t = q.xy / q.w * 0.5 + 0.5;
        if (t.x < 0.0 || t.x > 1.0 || t.y < 0.0 || t.y > 1.0 || rush(worldAt(t, max(texture(DepthMap, t).r, 1e-5))) <= 0.0) continue;
        c += min(texture(Scene, t).rgb, texture(Soft, t).rgb * 1.6 + 0.03); all += 1.0; // a tiny spark must not turn into a row of dots
    }
    return c / all;
}

vec3 scene(vec2 u) {
    vec3 c = rushing(u);
    float d = length(worldAt(u, max(texture(DepthMap, u).r, 1e-5)) - Cam.xyz);
    if (Lens.z > 0.0) { // things away from the focus get soft
        float s = clamp((abs(d - Lens.y) - Lens.y * 0.25) / (Lens.y * 1.2), 0.0, 1.0) * Lens.z;
        c = mix(c, texture(Soft, u).rgb, s);
    }
    vec4 air = texture(Air, u);
    return c * air.a + air.rgb;
}

float grain(vec2 p) { // as coarse on every screen as with a height of 720, round and without a grid
    float k = Size.y / 720.0;
    if (k < 1.1) return hash12(p) - 0.5;
    float sum = 0.0, all = 0.0, w = 2.2 / (k * k - 1.0 + 0.6);
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { float g = exp(-float(x * x + y * y) * w); sum += (hash12(p + vec2(x, y)) - 0.5) * g; all += g * g; }
    return sum / sqrt(all);
}

void main() {
    vec2 u = uv, mid = uv - 0.5;
    float wide = Size.x * Size.w;
    if (Bend.w != 0.0) { // the shock bends the picture
        vec2 d = (uv - Bend.xy) * vec2(wide, 1.0);
        float r = length(d), w = (r - Bend.z) / 0.09;
        u -= normalize(d + 1e-5) / vec2(wide, 1.0) * exp(-w * w) * Bend.w * sign(w + 0.3);
    }
    float crest = 0.0;
    if (Water.y > 0.5) { // rings and small waves bend what the water mirrors
        float depth = texture(DepthMap, u).r;
        vec3 p = worldAt(u, max(depth, 1e-5)), ray = normalize(p - Cam.xyz);
        if (p.y < Water.x && ray.y < -1e-4) {
            vec3 at = Cam.xyz + ray * (Water.x - Cam.y) / ray.y;
            float far = length(at - Cam.xyz);
            vec2 slope = vec2(noise3(vec3(at.xz * 2.2, Cam.w * 0.5)) - 0.5, noise3(vec3(at.zx * 2.2 + 31.0, Cam.w * 0.5)) - 0.5) * WaterColor.w;
            for (int i = 0; i < 6; i++) if (Ripple[i].w > 0.0) {
                vec2 d = at.xz - Ripple[i].xy;
                float r = length(d), w = (r - Ripple[i].z) / (0.10 + 0.05 * Ripple[i].z), s = sin(w * 5.0) * exp(-w * w) * Ripple[i].w;
                slope += d / max(r, 1e-3) * s;
                crest += s;
            }
            vec3 e = vec3(slope.x, 0.0, slope.y);
            vec2 moved = u + vec2(dot(e, CamRight.xyz), dot(e, CamUp.xyz) * 0.6 + 0.35 * length(slope) * sign(crest)) * Water.z / (1.0 + far * 0.35);
            if (worldAt(moved, max(texture(DepthMap, moved).r, 1e-5)).y < Water.x) u = moved;
        }
    }
    vec3 c;
    if (Lens.x > 0.0) { vec2 s = mid * dot(mid, mid) * Lens.x; c = vec3(scene(u + s).r, scene(u).g, scene(u - s).b); }
    else c = scene(u);
    vec3 glow = texture(Bloom, u).rgb;
    c *= 1.0 + clamp(crest, -0.6, 1.0) * 1.6;
    c += max(crest, 0.0) * WaterColor.rgb * 6.0;
    c += glow * Look.y;
    c *= Look.x;
    if (Foot.x > 0.0) {
        float deep = dot(worldAt(uv, max(texture(DepthMap, uv).r, 1e-5)) - Cam.xyz, cross(CamUp.xyz, CamRight.xyz));
        c *= 1.0 - Foot.x * smoothstep(Foot.z, Foot.z * 0.45, uv.y) * smoothstep(Foot.y, Foot.y + 0.05, deep);
    }
    float cover = 1.0;
    if (Mode.x > 0.5) cover = texture(DepthMap, u).r > 0.0 ? 1.0 : 0.0;
    vec3 o = film(c);
    o = pow(o, vec3(1.0 / 2.2));
    float g = dot(o, vec3(0.299, 0.587, 0.114));
    o = mix(vec3(g), o, Lens.w);
    o = mix(o, o * o * (3.0 - 2.0 * o), Mode.z);
    float v = dot(mid * vec2(0.9, 1.1), mid * vec2(0.9, 1.1));
    o *= 1.0 - Look.z * smoothstep(0.08, 0.62, v);
    o += grain(gl_FragCoord.xy + fract(Cam.w) * 731.0) * Look.w * (1.0 - 0.5 * g);
    o = mix(o, Fade.rgb, Fade.a);
    if (Mode.x > 0.5) { // over the running game: only what shines or is solid
        float a = max(cover, clamp(max(o.r, max(o.g, o.b)) * 1.15, 0.0, 1.0));
        frag = vec4(clamp(o, 0.0, 1.0) * Mode.w, a * Mode.w);
        return;
    }
    float bar = step(Mode.y, uv.y) * step(uv.y, 1.0 - Mode.y);
    o = clamp(o, 0.0, 1.0) * bar;
    frag = vec4(o, 1.0) * Mode.w;
}
