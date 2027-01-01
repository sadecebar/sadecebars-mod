#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
// The "???" swallows the screen: everything runs into it and turns while it does, black follows from the edges.
// Bend = middle of the three letters and half of their size on the screen. Lens = how much has run in, how far it has turned, size of the letters, how much light is in them.
uniform sampler2D In;
uniform sampler2D Sign;
in vec2 uv;
out vec4 frag;
// the letters themselves, taken from the picture of the drops. p = place in them, -1..1. Foot = where that picture was on the screen: lower left corner and size
vec4 letters(vec2 p) {
    vec2 e = 1.0 - smoothstep(vec2(1.10, 1.36), vec2(1.16, 1.45), abs(p)); // nothing of the things beside them
    return texture(Sign, (Bend.xy + p * Bend.zw - Foot.xy) / max(Foot.zw, vec2(1e-5))) * e.x * e.y;
}
void main() {
    float wide = Size.x * Size.w, all = Lens.x, turn = Lens.y, big = Lens.z, open = Lens.w;
    vec2 s = vec2(wide, 1.0), d = (uv - Bend.xy) * s, hole = Bend.zw * vec2(1.25, 1.6);
    float r = length(d), jag = (hash12(floor(gl_FragCoord.xy / 3.0) + 5.0) - 0.5) * 0.06 * min(all, 1.0);
    vec3 c = vec3(0.0);
    for (int i = 0; i < 6; i++) { // smeared along its way
        float k = sqrt(r * r + all * (1.0 + jag) * (1.0 - 0.16 * float(i) / 5.0)), a = turn / (0.16 + k * k * 1.6) * (1.0 - 0.10 * float(i) / 5.0);
        vec2 q = d / max(r, 1e-4) * k;
        q = vec2(q.x * cos(a) - q.y * sin(a), q.x * sin(a) + q.y * cos(a));
        vec2 u = Bend.xy + q / s;
        vec2 e = smoothstep(vec2(0.0), vec2(0.04), u) * smoothstep(vec2(0.0), vec2(0.04), 1.0 - u), off = (u - Bend.xy) / hole;
        vec3 t = texture(In, clamp(u, 0.0, 1.0)).rgb;
        if (max(abs(off.x), abs(off.y)) < 1.0) { // what is behind the letters: filled from what is around them
            vec3 l = texture(In, vec2(Bend.x - hole.x, u.y)).rgb, m = texture(In, vec2(Bend.x + hole.x, u.y)).rgb, lo = texture(In, vec2(u.x, Bend.y - hole.y)).rgb, hi = texture(In, vec2(u.x, Bend.y + hole.y)).rgb;
            vec3 fill = 0.5 * (mix(l, m, off.x * 0.5 + 0.5) + mix(lo, hi, off.y * 0.5 + 0.5));
            vec2 w = 1.0 - smoothstep(vec2(0.84, 0.70), vec2(1.0), abs(off)); // no edge to be seen
            t = mix(t, fill, w.x * w.y * max(smoothstep(0.0, 0.02, all), smoothstep(0.0, 0.03, abs(big - 1.0))));
        }
        c += t * (all > 0.0 ? e.x * e.y : 1.0);
    }
    c /= 6.0;
    c *= 1.0 - smoothstep(0.0, 1.0, min(all, 1.0)) * 0.35;
    // dark around the hole, and a thin light where things fall in
    float near = Bend.z * wide * max(big, 0.05);
    c *= mix(1.0, smoothstep(near * 0.5, near * 2.4, r), min(all * 6.0, 1.0));
    c += vec3(0.9, 0.95, 1.0) * exp(-abs(r - near * 1.35) / (0.008 + 0.02 * open)) * 0.30 * min(all * 5.0, 1.0) * smoothstep(0.0, 0.25, big);
    // the letters on top of it
    if (big > 0.0) {
        vec2 p = (uv - Bend.xy) / big / Bend.zw; // -1..1
        float glow = exp(-dot(p * vec2(0.9, 0.62), p * vec2(0.9, 0.62)) * 1.3);
        c += vec3(0.95, 0.97, 1.0) * glow * open * 0.42;
        // the same soft shadow as in the picture of the drops, then the letters
        vec2 dot1 = vec2(2.0 / 17.0, 2.0 / 7.0);
        float dark = 0.0;
        for (int i = 0; i < 8; i++) { float a = float(i) * 0.785398; dark += letters(p + vec2(cos(a), sin(a) + 0.4) * dot1 * 0.24).a * 0.10; }
        for (int i = 0; i < 8; i++) { float a = float(i) * 0.785398 + 0.4; dark += letters(p + vec2(cos(a), sin(a) + 0.8) * dot1 * 0.75).a * 0.05; }
        c *= 1.0 - min(dark, 0.85);
        vec4 l = letters(p);
        c = c * (1.0 - l.a) + l.rgb * (1.0 + 0.06 * open);
    }
    float flash = Fade.a;
    c += flash * vec3(0.95, 0.97, 1.0) * exp(-r * r / 0.0012);
    c *= 1.0 - Mode.w;
    frag = vec4(clamp(c, 0.0, 1.0), 1.0);
}
