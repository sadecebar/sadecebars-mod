#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
uniform sampler2D ShadowMap;
uniform sampler2D DepthMap;
#moj_import <sadecebar_drills:nucleus_shadow.glsl>
in vec2 uv;
out vec4 frag;
// light in the dust of the air (rgb) and dark corners (a), at half size
void main() {
    float depth = texture(DepthMap, uv).r, turn = weave(gl_FragCoord.xy);
    bool open = depth <= 0.0;
    vec3 p = worldAt(uv, max(depth, 1e-5)), ray = p - Cam.xyz;
    float far = min(length(ray), 46.0);
    vec3 dir = normalize(ray), sum = vec3(0.0);
    int count = int(CamUp.w + 0.5);
    float step = far / float(STEPS), gone = 1.0;
    if (FogShape.w > 0.0) for (int i = 0; i < STEPS; i++) {
        vec3 q = dry(Cam.xyz + dir * step * (float(i) + turn));
        float thick = FogShape.w * exp(-max(q.y - FogShape.x, 0.0) * FogShape.y) * (0.45 + 1.1 * noise3(q * 0.55 + vec3(0.0, -Cam.w * 0.25, Cam.w * 0.18)));
        vec3 to = Key.xyz - q;
        float d = length(to), a = fall(d, Key.w);
        vec3 c = vec3(0.0);
        if (a > 0.0) {
            float s = 1.0;
            if (KeyShape.w > 0.5) { bool inside; vec3 l = lightUv(q, inside); s = inside ? shadowTap(l.xy, l.z - 0.05) : KeyColor.w; }
            c += KeyColor.rgb * a * s * (0.6 + 0.9 * pow(max(dot(dir, to / d), 0.0), 5.0));
        }
        for (int k = 0; k < count; k++) { float e = length(LightPos[k].xyz - q); c += LightCol[k].rgb * fall(e, LightPos[k].w) * 0.5; }
        if (InkMode.w > 0.5) c = ink(c, keepQuick(q));
        sum += c * thick * step * gone;
        gone *= exp(-thick * step * 0.35);
    }
    float corner = 1.0;
#ifdef CORNERS
    if (!open && Ground.w > 0.0) {
        vec3 n = normalize(cross(dFdx(p), dFdy(p)));
        if (dot(n, dir) > 0.0) n = -n;
        float hit = 0.0;
        for (int i = 0; i < 10; i++) {
            float t = (float(i) + 0.5) / 10.0, w = float(i) * 2.3999632 + turn * 6.2831853, z = 1.0 - t;
            vec3 o = vec3(cos(w) * sqrt(1.0 - z * z), sin(w) * sqrt(1.0 - z * z), z);
            if (dot(o, n) < 0.0) o = -o;
            vec3 s = p + n * 0.05 + o * 0.9 * (0.15 + 0.85 * fract(t * 7.0 + turn));
            vec4 c = ViewProj * vec4(s, 1.0);
            vec2 u = c.xy / c.w * 0.5 + 0.5;
            if (u.x <= 0.0 || u.x >= 1.0 || u.y <= 0.0 || u.y >= 1.0) continue;
            float there = length(worldAt(u, texture(DepthMap, u).r) - Cam.xyz), mine = length(s - Cam.xyz);
            if (there < mine - 0.02) hit += smoothstep(2.2, 0.4, mine - there);
        }
        corner = 1.0 - Ground.w * hit / 10.0;
    }
#endif
    frag = vec4(sum, corner);
}
