float shadowTap(vec2 uv, float d) { return texture(ShadowMap, uv).r > d ? 1.0 : 0.0; }
vec3 lightUv(vec3 p, out bool inside) {
    vec4 q = LightMat * vec4(p, 1.0);
    vec2 uv = q.xy / q.w * 0.5 + 0.5;
    inside = q.w > 0.0 && uv.x > 0.004 && uv.x < 0.996 && uv.y > 0.004 && uv.y < 0.996;
    return vec3(uv, length(p - Key.xyz));
}
float shadowSoft(vec3 p, vec3 n, float turn) {
    if (KeyShape.w < 0.5) return 1.0;
    bool inside;
    float far = length(p - Key.xyz);
    vec3 s = lightUv(p + n * (0.03 + 0.006 * far), inside);
    if (!inside) return KeyColor.w;
    float d = s.z - KeyShape.y * (1.0 + 0.08 * far), sum = 0.0, r = KeyShape.x / KeyShape.z;
    float a = turn * 6.2831853, c = cos(a), z = sin(a);
    for (int i = 0; i < 12; i++) { // a spiral, turned differently for every pixel
        float t = (float(i) + 0.5) / 12.0, w = float(i) * 2.3999632;
        vec2 o = sqrt(t) * vec2(cos(w), sin(w));
        sum += shadowTap(s.xy + vec2(o.x * c - o.y * z, o.x * z + o.y * c) * r, d);
    }
    return sum / 12.0;
}
