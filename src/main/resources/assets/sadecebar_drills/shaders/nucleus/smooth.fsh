#version 330
uniform sampler2D In;
#ifdef CALM
#moj_import <sadecebar_drills:nucleus_frame.glsl>
uniform sampler2D Calm;
#endif
in vec2 uv;
out vec4 frag;
float luma(vec4 c) { return dot(c.rgb, vec3(0.299, 0.587, 0.114)); }
void sharp() { // takes the stairs out of slanted edges
    vec2 p = 1.0 / vec2(textureSize(In, 0));
    vec4 m = texture(In, uv);
    float a = luma(texture(In, uv + p * vec2(-1, -1))), b = luma(texture(In, uv + p * vec2(1, -1))), c = luma(texture(In, uv + p * vec2(-1, 1))), d = luma(texture(In, uv + p)), e = luma(m);
    float lo = min(e, min(min(a, b), min(c, d))), hi = max(e, max(max(a, b), max(c, d)));
    if (hi - lo < max(0.035, hi * 0.11)) { frag = m; return; }
    vec2 dir = vec2(-((a + b) - (c + d)), (a + c) - (b + d));
    float cut = max((a + b + c + d) * 0.03125, 1.0 / 128.0), k = 1.0 / (min(abs(dir.x), abs(dir.y)) + cut);
    dir = clamp(dir * k, -8.0, 8.0) * p;
    vec4 x = 0.5 * (texture(In, uv + dir * (1.0 / 3.0 - 0.5)) + texture(In, uv + dir * (2.0 / 3.0 - 0.5)));
    vec4 y = x * 0.5 + 0.25 * (texture(In, uv - dir * 0.5) + texture(In, uv + dir * 0.5));
    float l = luma(y);
    frag = l < lo || l > hi ? x : y;
}
void main() {
    sharp();
#ifdef CALM
    vec2 c = texture(Calm, uv).rg + 0.004;
    float k = clamp(pow(c.x / c.y, 1.0 / 2.2), 0.12, 1.7), most = max(frag.r, 1e-3);
    float gold = smoothstep(0.10, 0.45, (min(frag.r, frag.g) - frag.b) / most) * smoothstep(-0.02, 0.10, (frag.r - frag.g) / most);
    vec3 dark = vec3(1.0, mix(1.0, pow(min(k, 1.0), 0.32), gold), mix(1.0, pow(min(k, 1.0), 0.30), gold)); // gold in the shade is brown, not olive
    frag.rgb = min(frag.rgb * k * dark, vec3(frag.a));
    vec3 a = pow(frag.rgb, vec3(2.2)); // real light
    if (Ease.x > 0.0) {
        float rest = a.g + a.b, red = smoothstep(0.70, 0.80, a.r / max(a.r + rest, 1e-5)) * Ease.x;
        a.r *= 1.0 - Ease.y * red;
        float more = max(a.r * (1.0 - Ease.z) / Ease.z - rest, 0.0) * red;
        float warm = (a.g + 0.0045) / (rest + 0.01); // lava stays orange, a ruby stays red
        a.g += more * warm; a.b += more * (1.0 - warm);
    }
    if (Ease.w > 0.0) a *= Ease.w / (Ease.w + dot(a, vec3(0.2126, 0.7152, 0.0722)));
    if (Ease.x > 0.0 || Ease.w > 0.0) frag.rgb = min(pow(a, vec3(1.0 / 2.2)), vec3(frag.a));
#endif
}
