layout(std140) uniform Frame {
    mat4 ViewProj;
    mat4 InvViewProj;
    mat4 LightMat;
    vec4 Cam;        // position, time
    vec4 CamRight;   // w = 1 when depth goes 0..1
    vec4 CamUp;      // w = number of lights
    vec4 Sky;        // ambient from above, w = strength of the bump
    vec4 Ground;     // ambient from below, w = strength of the shade in corners
    vec4 Fog;        // color, density
    vec4 FogShape;   // floor height, falloff, start, scatter
    vec4 Key;        // position of the light with the shadow, range
    vec4 KeyColor;   // color, light outside of its picture
    vec4 KeyShape;   // softness, bias, size of the picture, on
    vec4 Rim;        // color, strength
    vec4 RimDir;     // direction to the rim light
    vec4 Shock;      // center, radius
    vec4 ShockColor; // color, width
    vec4 Look;       // exposure, bloom, vignette, grain
    vec4 Lens;       // color split, focus distance, blur, saturation
    vec4 Fade;       // color to fade to, amount
    vec4 Bend;       // center on the screen, radius, strength
    vec4 Size;       // w, h, 1/w, 1/h
    vec4 Mode;       // see-through, bars, contrast, spare
    vec4 Ink;        // where color comes back: middle of the ring, its radius
    vec4 InkMode;    // height down to which the color has run off, length of the streaks, color that is left everywhere, on
    vec4 Water;      // level, on, power of the waves, how clear
    vec4 WaterColor; // color of the depth, small waves
    vec4 Line;       // figure: height of the new look, height down to which its color has run off, on, light of the edge
    vec4 LineColor;  // color of the edge, width
    vec4 Foot;       // dark ground behind a title: how dark, what is nearer than this stays, height on the screen
    vec4 Move;       // how far the rock runs past the camera while the picture is taken, w = on
    vec4 StillA;     // the figure does not blur: x, z, radius, w = the ring runs over high and low ground
    vec4 StillB;     // the pet does not blur: x, y, z, radius
    vec4 Ease;       // softer light: strong red made deeper 0..1, by how much, most share of red, brightest light (0 = off)
    vec4 Gold;       // light of the gold in the place: color, how far it has come
    vec4 GoldWay;    // the wall it reaches first, how much later the opposite one, width of its edge, light of the gold before
    vec4 Frost;      // ice: in the place behind this z, on the figure (part 1, 2) up to this height, light of its edge, w = on
    vec4 FrostAt;    // where the ice on the figure cracks first, how far the cracks have run
    vec4 FrostGlow;  // color of the light in the cracks, how much the ice of the place shines where the light of the gold has come
    vec4 Ripple[6];  // x, z, radius, power
    vec4 LightPos[16];
    vec4 LightCol[16];
};

float hash13(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
float hash12(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash13(i), hash13(i + vec3(1, 0, 0)), f.x), mix(hash13(i + vec3(0, 1, 0)), hash13(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash13(i + vec3(0, 0, 1)), hash13(i + vec3(1, 0, 1)), f.x), mix(hash13(i + vec3(0, 1, 1)), hash13(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
// 1 = all its color, 0 = gray. The color runs down like water and leaves streaks, it comes back as a growing ball.
float keepColor(vec3 p, out float wet) {
    wet = 0.0;
    if (InkMode.w < 0.5) return 1.0;
    float n = noise3(vec3(p.x * 2.1 + p.z * 0.7, p.y * 0.16, p.z * 2.1 - p.x * 0.7)), f = noise3(p * vec3(7.0, 0.7, 7.0) + 9.0);
    float h = p.y - InkMode.y * (n * n * 1.7 + 0.25 * f - 0.3), gone = smoothstep(InkMode.x - 0.12, InkMode.x + 0.12, h);
    float r = length(p - Ink.xyz) + (noise3(p * 1.4) - 0.5) * 1.5 + (noise3(p * 5.0) - 0.5) * 0.35, back = Ink.w <= 0.0 ? 0.0 : 1.0 - smoothstep(Ink.w - 0.55, Ink.w, r);
    wet = exp(-pow((h - InkMode.x + 0.1) / 0.22, 2.0)) * (1.0 - back) + (Ink.w <= 0.0 ? 0.0 : exp(-pow((r - Ink.w + 0.45) / 0.35, 2.0)));
    return max(InkMode.z, max(1.0 - gone, back));
}
float keepQuick(vec3 p) {
    if (InkMode.w < 0.5) return 1.0;
    float back = Ink.w <= 0.0 ? 0.0 : 1.0 - smoothstep(Ink.w - 0.9, Ink.w + 0.2, length(p - Ink.xyz));
    return max(InkMode.z, max(1.0 - smoothstep(InkMode.x - 0.2, InkMode.x + 0.9, p.y), back));
}
vec3 ink(vec3 c, float keep) { return mix(vec3(dot(c, vec3(0.30, 0.55, 0.15))) * vec3(0.93, 0.98, 1.06), c, keep); }
vec3 dry(vec3 p) { return Water.y > 0.5 && p.y < Water.x ? vec3(p.x, 2.0 * Water.x - p.y, p.z) : p; } // what lies under the water is the mirror picture
float weave(vec2 p) { return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715)))); }
float fall(float d, float r) { float q = d / r; q = clamp(1.0 - q * q * q * q, 0.0, 1.0); return q * q / (d * d + 0.6); }
float ndcDepth(float d) { return CamRight.w > 0.5 ? d : d * 2.0 - 1.0; }
vec3 worldAt(vec2 uv, float depth) { vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, ndcDepth(depth), 1.0); return p.xyz / p.w; }
