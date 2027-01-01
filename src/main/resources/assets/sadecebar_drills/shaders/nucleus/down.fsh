#version 330
uniform sampler2D In;
in vec2 uv;
out vec4 frag;
#ifdef FIRST
vec4 tap(vec2 u) { vec4 c = texture(In, u); return min(c, vec4(11.0)); }
float calm(vec4 c) { return 1.0 / (1.0 + max(c.r, max(c.g, c.b)) * 0.25); }
#else
vec4 tap(vec2 u) { return texture(In, u); }
#endif
void main() {
    vec2 p = 1.0 / vec2(textureSize(In, 0));
#ifdef FIRST
    float much = abs(dFdy(uv.y)) / p.y; // how many points of the picture fall into one of this one
    if (much > 2.5) p *= much / 3.0;
#endif
    vec4 a = tap(uv + p * vec2(-1, -1)), b = tap(uv + p * vec2(1, -1)), c = tap(uv + p * vec2(-1, 1)), d = tap(uv + p), e = tap(uv);
    vec4 f = tap(uv + p * vec2(-2, 0)), g = tap(uv + p * vec2(2, 0)), h = tap(uv + p * vec2(0, -2)), i = tap(uv + p * vec2(0, 2));
#ifdef FIRST
    float wa = calm(a), wb = calm(b), wc = calm(c), wd = calm(d), we = calm(e);
    frag = a * wa + b * wb + c * wc + d * wd + e * we;
    float all = wa + wb + wc + wd + we;
    if (much > 2.5) {
        f = tap(uv + p * vec2(-1, 0)); g = tap(uv + p * vec2(1, 0)); h = tap(uv + p * vec2(0, -1)); i = tap(uv + p * vec2(0, 1));
        float wf = calm(f), wg = calm(g), wh = calm(h), wi = calm(i);
        frag += f * wf + g * wg + h * wh + i * wi; all += wf + wg + wh + wi;
    }
    frag /= all;
#else
    frag = (a + b + c + d) * 0.155 + e * 0.14 + (f + g + h + i) * 0.06;
#endif
}
