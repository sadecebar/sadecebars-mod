#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
uniform sampler2D ShadowMap;
uniform sampler2D Sampler0;
#moj_import <sadecebar_drills:nucleus_shadow.glsl>
in vec3 world;
in vec3 normal;
in vec2 uv;
in vec4 tone;
flat in vec4 mat;   // tile, light of its own, metal
in float shade;
flat in float hero;
out vec4 frag;

#ifdef TILES
const int SIDE = 8, LAVA = 24, LIQUID = 29, LAMP = 32;
vec4 cell(int id, ivec2 p, int l) {
    int t = (textureSize(Sampler0, 0).x / SIDE) >> l;
    return texelFetch(Sampler0, ivec2(id % SIDE, id / SIDE) * t + ((p % t) + t) % t, l);
}
vec4 tile(int id, vec2 q, float lod, vec2 wide) {
    int l = clamp(int(floor(lod + 0.35)), 0, 4), t = (textureSize(Sampler0, 0).x / SIDE) >> l;
    vec2 p = q * float(t) - 0.5, f = fract(p), w = max(wide / float(1 << l), vec2(1e-4));
    ivec2 i = ivec2(floor(p));
    f = clamp((f - 0.5) / w + 0.5, 0.0, 1.0); // pixel art edges, but smooth on the screen
    return mix(mix(cell(id, i, l), cell(id, i + ivec2(1, 0), l), f.x), mix(cell(id, i + ivec2(0, 1), l), cell(id, i + ivec2(1, 1), l), f.x), f.y);
}
#endif

float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
// a figure keeps its own colors even in golden light
vec3 kind(vec3 c, float hero) { return hero > 0.5 ? mix(c, vec3(luma(c)) * vec3(1.05, 1.0, 0.94), 0.55) : c; }
vec3 around(vec3 r) { // what shiny metal mirrors: a dark hall, hot light low, soft light high
    float up = r.y * 0.5 + 0.5;
    vec3 c = mix(Ground.rgb * 5.0, Sky.rgb * 4.0, smoothstep(0.25, 0.8, up));
    c += Rim.rgb * pow(max(dot(r, RimDir.xyz), 0.0), 6.0) * 1.2;
    c += Sky.rgb * 14.0 * smoothstep(0.55, 0.6, up) * (1.0 - smoothstep(0.68, 0.75, up)) * step(0.0, sin(atan(r.z, r.x) * 3.0));
    return c;
}
vec3 shineOf(vec3 n, vec3 v, vec3 l, float rough, vec3 f0) {
    vec3 h = normalize(v + l);
    float a = rough * rough, a2 = a * a, nh = max(dot(n, h), 0.0), nv = max(dot(n, v), 0.02), nl = max(dot(n, l), 0.0), q = nh * nh * (a2 - 1.0) + 1.0;
    float d = a2 / (3.14159 * q * q), k = (rough + 1.0) * (rough + 1.0) / 8.0, g = 0.25 / ((nv * (1.0 - k) + k) * (nl * (1.0 - k) + k));
    return (f0 + (1.0 - f0) * pow(1.0 - max(dot(h, v), 0.0), 5.0)) * d * g * nl;
}

void main() {
    vec3 n = normalize(normal), view = Cam.xyz - world;
    float dist = length(view);
    vec3 v = view / dist;
    if (dot(n, v) < 0.0 && hero > 0.25) n = -n;
    float figure = hero > 0.75 ? 1.0 : 0.0; // 0.5 = keeps its color in a gray world
    bool mirror = Water.y > 0.5 && world.y < Water.x;
    vec3 place = dry(world);
#ifndef TILES
    int part = int(mat.x * 255.0 + 0.5); // 1 = the figure as it was, 2 = its new look
    float high = 0.0;
    if ((part == 1 || part == 2) && Line.z > 0.5) { vec3 b = floor(place * 16.0) / 16.0; high = place.y + (noise3(b * vec3(9.0, 0.0, 9.0) + vec3(0.0, Cam.w * 1.7, 0.0)) - 0.5) * 0.13; if ((part == 1) == (high < Line.x)) discard; }
#endif
    vec3 px = dFdx(world), py = dFdy(world);
    vec2 ux = dFdx(uv), uy = dFdy(uv);
    vec4 tex;
    vec2 slope = vec2(0.0);
#ifdef TILES
    int id = int(mat.x * 255.0 + 0.5);
    float side = float(textureSize(Sampler0, 0).x / SIDE);
    vec2 wide = (abs(ux) + abs(uy)) * side;
    float lod = 0.5 * log2(max(max(dot(ux, ux), dot(uy, uy)) * side * side, 1e-8));
    vec2 at = uv;
    float heat = 1.0;
    if (id == LAVA) { // slow flowing, with dark crust
        at += abs(normal.y) > 0.5 ? vec2(sin(world.x * 0.7 + Cam.w * 0.5) * 0.2, Cam.w * 0.12) : vec2(0.0, -Cam.w * 0.9);
        vec3 q = abs(normal.y) > 0.5 ? world * 0.8 + vec3(0.0, Cam.w * 0.35, 0.0) : vec3(world.x * 1.6 + world.z * 1.6, world.y * 0.5 + Cam.w * 1.6, 0.0);
        q = floor(q * 6.0) / 6.0;
        heat = 0.12 + 3.4 * pow(noise3(q) * 0.65 + noise3(q * 2.3 + 7.0) * 0.35, 2.6);
    }
    if (id == LIQUID) { // molten gold: a dark crust that breaks open, more and more the hotter it is
        vec3 q = floor((world - normal * 0.03) * 10.0) / 10.0;
        float f = noise3(q * 1.7 + vec3(0.0, Cam.w * 0.9, Cam.w * 0.6)), f2 = noise3(q * 4.3 - vec3(Cam.w * 0.5, 0.0, 0.0));
        float vein = smoothstep(0.70 - mat.y * 3.2, 0.98 - mat.y * 2.0, (1.0 - abs(2.0 * f - 1.0)) * 0.82 + f2 * 0.24);
        vein *= 0.72 + 0.56 * noise3(q * 2.6 + vec3(Cam.w * 1.3, 0.0, 3.0));
        tex = vec4(mix(mix(vec3(0.42, 0.24, 0.17), vec3(1.0, 0.74, 0.40), smoothstep(0.0, 0.45, vein)), vec3(1.0), smoothstep(0.55, 1.05, vein)), 1.0); // brown crust, orange edge, yellow heart
        heat = 0.25 + 2.3 * vein * vein;
    }
    else tex = tile(id, at, lod, wide);
    float near = id == LIQUID || id == LAVA ? 0.0 : clamp(1.6 - lod, 0.0, 1.0);
    if (near > 0.0) {
        ivec2 i = ivec2(floor(uv * side));
        slope = vec2(luma(cell(id, i + ivec2(1, 0), 0).rgb) - luma(cell(id, i - ivec2(1, 0), 0).rgb), luma(cell(id, i + ivec2(0, 1), 0).rgb) - luma(cell(id, i - ivec2(0, 1), 0).rgb)) * near * Sky.w;
    }
#else
    tex = texture(Sampler0, uv);
    if (tex.a * (part == 6 ? 1.0 : tone.a) < 0.1) discard;
    if (part == 9) { frag = vec4(pow(max(tex.rgb * tone.rgb, vec3(0.0)), vec3(2.2)) * mat.y * 16.0, 1.0); return; } // the sky: no light, no fog
    ivec2 ts = textureSize(Sampler0, 0), i = ivec2(floor(uv * vec2(ts)));
    ivec2 lim = ts - 1;
    vec4 a = texelFetch(Sampler0, clamp(i + ivec2(1, 0), ivec2(0), lim), 0), b = texelFetch(Sampler0, clamp(i - ivec2(1, 0), ivec2(0), lim), 0), c = texelFetch(Sampler0, clamp(i + ivec2(0, 1), ivec2(0), lim), 0), d = texelFetch(Sampler0, clamp(i - ivec2(0, 1), ivec2(0), lim), 0);
    if (min(min(a.a, b.a), min(c.a, d.a)) > 0.5) slope = vec2(luma(a.rgb) - luma(b.rgb), luma(c.rgb) - luma(d.rgb)) * 0.5 * Sky.w;
#endif
    if (dot(slope, slope) > 0.0) { // the picture gives the surface some relief
        vec3 qx = cross(py, n), qy = cross(n, px), t = qx * ux.x + qy * uy.x, b = qx * ux.y + qy * uy.y;
        float m = inversesqrt(max(max(dot(t, t), dot(b, b)), 1e-20));
        n = normalize(n - (t * m * slope.x + b * m * slope.y));
    }
    if (mirror) { n.y = -n.y; v.y = -v.y; }
    vec3 base = tex.rgb * tone.rgb, baked = vec3(1.0);
#ifndef TILES
    float vein = 0.0, reached = 0.0, iced = 0.0, edge = 0.0, crack = 0.0;
    vec3 golden = vec3(0.0);
    if (part == 6) { // cold light, and the light of the gold that spreads over the floor and climbs up one wall after the other
        base = tex.rgb; baked = tone.rgb * tone.rgb * 9.6;
        float a = atan(place.x, place.z) - GoldWay.x, out_ = length(place.xz);
        float far = out_ + max(place.y, 0.0) * 0.8 + GoldWay.y * abs(atan(sin(a), cos(a))) / 3.14159 * smoothstep(8.0, 16.0, out_);
        float on = Gold.w < 0.0 ? 0.0 : 1.0 - smoothstep(Gold.w - GoldWay.z, Gold.w, far), first = on * exp(-max(Gold.w - far, 0.0) / (GoldWay.z * 1.6));
        golden = Gold.rgb * tone.a * tone.a * 4.0 * (on + 0.9 * first);
        base *= mix(vec3(1.0), mix(vec3(0.76, 0.76, 0.82), vec3(1.0), on), mat.z); // the gold sleeps until its light comes
        reached = on;
        vein = mat.z * (GoldWay.w + on * (0.13 + 0.25 * first) * step(0.001, Gold.r));
    }
    if (part == 8) { base = tex.rgb; baked = tone.rgb * tone.rgb * 9.6; } // the finished light of the place
    float glint = 1.0;
    if (part == 7) { // glass: a frame around every block and a few streaks, from far away only their middle
        vec3 c = fract(world + vec3(0.5, 0.0, 0.5));
        vec2 e = abs(normal.y) > 0.5 ? c.xz : abs(normal.x) > 0.5 ? c.zy : c.xy, q = floor(e * 16.0), w = fwidth(world.xz) + fwidth(world.yy);
        float edge = max(step(min(q.x, q.y), 0.5), step(14.5, max(q.x, q.y))), d = q.x - q.y, streak = (abs(d - 3.0) < 1.5 && q.y > 5.5 && q.y < 11.5) || (abs(d + 5.0) < 0.5 && q.x > 2.5 && q.x < 7.5) ? 1.0 : 0.0;
        glint = mix(0.42 + 1.55 * edge + 0.85 * streak, 0.92, smoothstep(0.05, 0.30, max(w.x, w.y)));
        base = tone.rgb * (0.28 + 0.42 * glint);
    }
#endif
    base = pow(max(base, vec3(0.0)), vec3(2.2)) * 1.25; // to light values, a little brighter than the pictures
#ifndef TILES
    if (part != 6)
#endif
    base *= mix(vec3(1.0), vec3(1.0, 0.80, 0.55), mat.z * step(tex.b, tex.r * 0.75)); // real gold is more orange than the picture
    float metal = mat.z, own = mat.y, l = luma(tex.rgb);
#ifndef TILES
    if (part == 6) { metal = 0.0; own = vein + mat.y * dot(baked, vec3(0.0009)); base = mix(base, base * 0.66 + vec3(0.20, 0.22, 0.24), mat.y); } // ice is pale and a little light goes through it
#endif
#ifndef TILES
    own *= glint;
#endif
#ifndef TILES
    if (Frost.w > 0.5) {
        vec3 b = floor(place * 16.0 + 0.01) / 16.0;
        if (part == 6) base = mix(base, vec3(0.16, 0.34, 0.50) * (0.5 + l), mat.z); // here the gold is ice too
        float fine = noise3(b * vec3(6.0, 2.6, 6.0));
        if (part == 1 || part == 2) { // it climbs up the figure
            float h = place.y - Frost.y + (noise3(b * vec3(9.0, 4.0, 9.0)) - 0.5) * 0.24;
            iced = step(h, 0.0); edge = exp(-pow(h / 0.045, 2.0)) * iced;
            base = mix(base, mix(vec3(0.05, 0.19, 0.42), vec3(0.40, 0.68, 0.94), clamp(0.55 * fine + 0.75 * l - 0.12, 0.0, 1.0)), iced * 0.93);
            vec3 c = floor(place * 32.0 + 0.01) / 32.0;
            float way = length(c - FrostAt.xyz) + 0.30 * (noise3(c * 5.0) - 0.5);
            crack = iced * (1.0 - smoothstep(0.016, 0.034, min(abs(noise3(c * vec3(4.3, 3.1, 4.3) + 3.0) - 0.5), abs(noise3(c * vec3(6.1, 8.3, 6.1) + 11.0) - 0.5) * 1.5))) * (1.0 - smoothstep(FrostAt.w - 0.05, FrostAt.w, way));
        } else { // it runs through the place
            float d = place.z - Frost.x - 1.5 + 1.7 * noise3(b * 0.7) + 0.6 * noise3(b * 2.6);
            iced = smoothstep(0.0, 0.35, d); edge = exp(-pow((d - 0.2) / 0.28, 2.0));
            vec3 white = figure > 0.5 ? mix(vec3(0.07, 0.20, 0.38), vec3(0.42, 0.62, 0.82), clamp(0.4 * fine + 0.9 * l - 0.1, 0.0, 1.0)) : vec3(0.44, 0.56, 0.70) * (0.45 + 0.75 * fine) * (0.7 + 0.5 * l);
            base = mix(base, white, iced * 0.86);
            baked = mix(baked, baked * 1.25 + vec3(0.10, 0.12, 0.15), iced * (part == 6 ? 1.0 : 0.0));
        }
        metal *= 1.0 - iced; own *= 1.0 - 0.8 * iced;
    }
#endif
    float rough = clamp(mix(0.62 - 0.25 * l, 0.42 - 0.22 * l, metal), 0.12, 1.0);
#ifndef TILES
    rough = mix(rough, 0.20, iced);
#endif
    vec3 f0 = mix(vec3(0.04), base * 1.1 + 0.03, metal), body = base * (1.0 - metal * 0.85);
    float corner = shade;
#ifdef TILES
    if (id == LAVA || id == LAMP) { body *= 0.05; f0 *= 0.3; }
    if (id == LIQUID) { body *= 0.35; f0 *= 0.4; }
#endif
    vec3 sum = mix(Ground.rgb, Sky.rgb, n.y * 0.5 + 0.5) * body * corner * baked;
#ifndef TILES
    sum += golden * body * mix(corner, 1.0, 0.25);
#endif
    if (metal > 0.05) { vec3 r = reflect(-v, n); sum += around(r) * f0 * corner * metal * 0.6; }

    // the light with the shadow
    vec3 to = Key.xyz - place;
    float kd = length(to);
    to /= kd;
    float turn = weave(gl_FragCoord.xy), lit = fall(kd, Key.w);
    if (lit > 0.0 && (dot(n, to) > 0.0 || own > 0.0)) {
        vec3 flat_n = normalize(normal); if (mirror) flat_n.y = -flat_n.y; float s = shadowSoft(place, flat_n, turn);
        vec3 c = kind(KeyColor.rgb, figure) * lit * s;
        sum += c * (body * max(dot(n, to), 0.0) + shineOf(n, v, to, rough, f0));
    }
    int count = int(CamUp.w + 0.5);
    for (int k = 0; k < count; k++) {
        vec3 q = LightPos[k].xyz - place;
        float d = length(q), a = fall(d, LightPos[k].w);
        if (a <= 0.0) continue;
        q /= d;
        float wrap = max((dot(n, q) + 0.15) / 1.15, 0.0);
        sum += kind(LightCol[k].rgb, figure) * a * mix(corner, 1.0, 0.4) * (body * wrap + shineOf(n, v, q, rough, f0));
    }
    if (figure > 0.5) { // light from behind, so the player stands out from the dark
        float edge = pow(1.0 - abs(dot(normalize(normal), view / dist)), 2.2), back = max(dot(n, RimDir.xyz), 0.0);
        sum += Rim.rgb * Rim.w * (edge * (0.25 + back) + 0.18 * back) * (0.35 + base);
    }
    // the ring that runs over the floor
    if (Shock.w > 0.0) {
        bool all = StillA.w > 0.5;
        float r = all ? length(place.xz - Shock.xz) : length(place - Shock.xyz), w = ShockColor.w;
        float ring = exp(-pow((r - Shock.w) / w, 2.0));
        if (all && r < Shock.w) ring = max(ring, 0.16 * exp((r - Shock.w) / (w * 7.0))); // light stays behind it for a moment
        sum += ShockColor.rgb * ring * (0.25 + base) * (0.5 + 0.5 * l) * (all ? 1.0 : exp(-max(world.y - Shock.y - 0.3, 0.0) * 0.9)) * (0.25 + 0.75 * max(n.y, 0.0));
    }
#ifdef TILES
    own *= heat;
    if (id == LAVA || id == LAMP) own *= RimDir.w;
#endif
    sum += base * own * 14.0;
#ifndef TILES
    if (Frost.w > 0.5) sum += vec3(0.42, 0.70, 1.0) * edge * Frost.z + (figure > 0.5 ? vec3(0.10, 0.26, 0.42) * iced * pow(1.0 - abs(dot(normalize(normal), view / dist)), 2.5) : vec3(0.0)) + FrostGlow.rgb * (crack * (FrostAt.w > 0.0 ? 5.0 : 0.0) + (part == 6 ? FrostGlow.w * (mat.y + mat.z) * reached * (0.12 + 0.9 * l * l) : 0.0));
#endif
    if (InkMode.w > 0.5) {
        float wet, keep = hero > 0.25 && hero < 0.75 ? 1.0 : keepColor(place, wet);
#ifndef TILES
        if (part == 1) { float n1 = noise3(vec3(place.x * 9.0, 0.0, place.z * 9.0)), e = place.y - 0.22 * n1; keep = 1.0 - smoothstep(Line.y - 0.05, Line.y + 0.05, e); wet = 0.0; }
        if (part == 2) { keep = 1.0; wet = 0.0; }
#endif
        sum = ink(sum, keep);
        if (figure < 0.5) sum = max(sum + (sum - vec3(luma(sum))) * wet * 0.8 * keep, vec3(0.0)) * (1.0 + 0.5 * wet * keep);
    }
#ifndef TILES
    if ((part == 1 || part == 2) && Line.z > 0.5) { // the edge of the new look is liquid light
        float e = (high - Line.x) / LineColor.w;
        sum += LineColor.rgb * Line.w * (part == 2 ? exp(-e * e * 1.2) : exp(-e * e * 30.0));
    }
#endif
    if (mirror) { // still water: a clear mirror when you look flat over it, dark and deep from above
        float f = mix(0.16, 0.86, pow(1.0 - abs(v.y), 1.7)) * Water.w;
        sum = sum * f + WaterColor.rgb * (1.0 - f) * mix(vec3(0.6), vec3(1.0), keepQuick(place));
    }

    float deep = max(dist - FogShape.z, 0.0), low = exp(-max(mix(place.y, Cam.y, 0.5) - FogShape.x, 0.0) * FogShape.y);
    float fog = 1.0 - exp(-deep * Fog.w * low);
    sum = mix(sum, Fog.rgb, fog);
    frag = vec4(min(sum, vec3(60.0)), 1.0);
}
