#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
uniform sampler2D In;
uniform sampler2D DepthMap;
in vec2 uv;
out vec4 frag;
float away(vec2 u) { return length(worldAt(u, max(texture(DepthMap, u).r, 1e-5)) - Cam.xyz); }
void main() {
    vec2 px = 1.0 / vec2(textureSize(In, 0));
    float d = away(uv), all = 0.0;
    vec4 sum = vec4(0.0);
    for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) {
        vec2 u = uv + vec2(x, y) * px;
        float w = exp(-abs(away(u) - d) * 1.5 / (0.3 + d * 0.06)) * (3.0 - 0.5 * float(abs(x) + abs(y)));
        sum += texture(In, u) * w;
        all += w;
    }
    frag = sum / max(all, 1e-4);
}
