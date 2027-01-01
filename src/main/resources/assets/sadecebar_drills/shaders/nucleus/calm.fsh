#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
uniform sampler2D In;
uniform sampler2D Was;
in vec2 uv;
out vec4 frag;
// less flashing: for every field of the picture, how bright it is (g) and how bright it may be by now (r)
void main() {
    vec2 field = 1.5 / vec2(textureSize(Was, 0));
    float n = 0.0;
    for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
        vec4 c = texture(In, uv + ((vec2(x, y) + 0.5) / 8.0 - 0.5) * field);
        n += dot(pow(c.rgb / max(c.a, 0.02), vec3(2.2)), vec3(0.2126, 0.7152, 0.0722));
    }
    n /= 64.0;
    n = clamp(n, 0.0, 1.0);
    float was = texture(Was, uv).r;
    if (Foot.w > 0.999 || !(was >= 0.0 && was <= 1.0)) was = n; // the first picture: the memory holds anything
    frag = vec4(mix(was, n, Foot.w), n, 0.0, 1.0);
}
